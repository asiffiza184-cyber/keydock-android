package com.keydock.app.api

import com.keydock.app.data.Credential
import com.keydock.app.data.Provider
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/** Result of a real, read-only provider verification. Never contains the supplied secret. */
data class VerificationResult(
    val success: Boolean,
    val status: String,
    val accountName: String? = null,
    val accountLogin: String? = null,
    val accountId: String? = null,
    val accountDetails: String? = null,
    val primaryCount: Int? = null,
    val secondaryCount: Int? = null,
    val tertiaryCount: Int? = null,
    val primaryLabel: String? = null,
    val secondaryLabel: String? = null,
    val tertiaryLabel: String? = null,
    val permissions: String? = null,
    val rateLimitRemaining: Int? = null,
    val rateLimitReset: Long? = null,
    val message: String
)

private data class HttpResult(
    val code: Int,
    val body: String,
    val headers: Map<String, List<String>>
) {
    fun header(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, true) }?.value?.firstOrNull()
}

private data class PagedResources(val items: List<JSONObject>, val truncated: Boolean)

/** Direct HTTPS requests to official GitHub and Render APIs. All operations in Phase 2 are GET-only. */
class ProviderApiClient {
    fun verify(credential: Credential): VerificationResult {
        val token = credential.secret.trim()
        if (token.isBlank() || token.any(Char::isWhitespace)) {
            return VerificationResult(false, "INVALID_FORMAT", message = "The credential is empty or contains whitespace. Paste the token exactly as issued by its provider.")
        }
        return when (credential.provider) {
            Provider.GITHUB -> verifyGitHub(token)
            Provider.RENDER -> verifyRender(token)
        }
    }

    private fun verifyGitHub(token: String): VerificationResult {
        return try {
            val profileResponse = request("https://api.github.com/user", token, Provider.GITHUB)
            if (profileResponse.code != 200) return failed(profileResponse.code, "GitHub")

            val profile = JSONObject(profileResponse.body)
            val login = profile.optString("login").takeIf { it.isNotBlank() }
            val name = profile.optString("name").takeIf { it.isNotBlank() } ?: login
            val id = profile.optLong("id").takeIf { it > 0 }?.toString()

            val repositories = try {
                fetchGitHubPages("https://api.github.com/user/repos?per_page=100&sort=updated&affiliation=owner%2Ccollaborator%2Corganization_member", token)
            } catch (error: ApiFailure) {
                if (error.code == 403 || error.code == 404) null else throw error
            }
            val organizations = fetchGitHubPages("https://api.github.com/user/orgs?per_page=100", token, allowForbidden = true)
            val rateResponse = request("https://api.github.com/rate_limit", token, Provider.GITHUB)
            val rate = if (rateResponse.code == 200) JSONObject(rateResponse.body).optJSONObject("resources")?.optJSONObject("core") else null

            val oauthScopes = profileResponse.header("X-OAuth-Scopes")?.takeIf { it.isNotBlank() }
            val endpointPermissionHint = profileResponse.header("X-Accepted-GitHub-Permissions")?.takeIf { it.isNotBlank() }
            val permissionText = when {
                oauthScopes != null -> "Classic token scopes: $oauthScopes"
                endpointPermissionHint != null -> "Granted fine-grained permissions are not returned here. Endpoint permission requirement hint: $endpointPermissionHint"
                else -> "Granted token permissions are not exposed by this response. Actual access is reflected by the successful resource requests."
            }

            VerificationResult(
                success = true,
                status = if (repositories == null || organizations == null || repositories?.truncated == true || organizations?.truncated == true) "VERIFIED_LIMITED" else "VERIFIED",
                accountName = name,
                accountLogin = login,
                accountId = id,
                accountDetails = buildString {
                    profile.optString("email").takeIf { it.isNotBlank() && it != "null" }?.let { append("Email: $it\n") }
                    profile.optString("bio").takeIf { it.isNotBlank() }?.let { append("Bio: $it\n") }
                    profile.optString("company").takeIf { it.isNotBlank() }?.let { append("Company: $it\n") }
                    profile.optString("location").takeIf { it.isNotBlank() }?.let { append("Location: $it\n") }
                    profile.optString("blog").takeIf { it.isNotBlank() }?.let { append("Website: $it\n") }
                    profile.optString("twitter_username").takeIf { it.isNotBlank() && it != "null" }?.let { append("Twitter username: $it\n") }
                    profile.optString("type").takeIf { it.isNotBlank() }?.let { append("Account type: $it\n") }
                    profile.optString("html_url").takeIf { it.isNotBlank() }?.let { append("Profile URL: $it\n") }
                    append("Public repositories: ${profile.optInt("public_repos")}\n")
                    append("Public gists: ${profile.optInt("public_gists")}\n")
                    append("Followers: ${profile.optInt("followers")}\n")
                    append("Following: ${profile.optInt("following")}\n")
                    if (profile.has("total_private_repos") && !profile.isNull("total_private_repos")) append("Total accessible private repositories: ${profile.optInt("total_private_repos")}\n")
                    if (profile.has("owned_private_repos") && !profile.isNull("owned_private_repos")) append("Owned private repositories: ${profile.optInt("owned_private_repos")}\n")
                    if (profile.has("private_gists") && !profile.isNull("private_gists")) append("Private gists: ${profile.optInt("private_gists")}\n")
                    if (profile.has("disk_usage") && !profile.isNull("disk_usage")) append("Git disk usage: ${profile.optInt("disk_usage")} KB\n")
                    if (profile.has("collaborators") && !profile.isNull("collaborators")) append("Collaborator allowance: ${profile.optInt("collaborators")}\n")
                    if (profile.has("two_factor_authentication") && !profile.isNull("two_factor_authentication")) append("Two-factor authentication: ${if (profile.optBoolean("two_factor_authentication")) "enabled" else "disabled"}\n")
                    profile.optString("created_at").takeIf { it.isNotBlank() }?.let { append("Account created: $it\n") }
                    profile.optString("updated_at").takeIf { it.isNotBlank() }?.let { append("Profile updated: $it\n") }
                    if (repositories?.truncated == true || organizations?.truncated == true) append("Pagination safety cap reached; some list results may remain unfetched.")
                }.trim(),
                primaryCount = repositories?.items?.size,
                secondaryCount = organizations?.items?.size,
                primaryLabel = "Accessible repositories",
                secondaryLabel = if (organizations == null) "Organizations (permission-limited)" else "Accessible organizations",
                permissions = permissionText,
                rateLimitRemaining = rate?.optInt("remaining"),
                rateLimitReset = rate?.optLong("reset"),
                message = when {
                    repositories == null || organizations == null -> "GitHub authenticated this token, but one or more resource lists were not available. Other returned profile information is still available."
                    repositories?.truncated == true || organizations?.truncated == true -> "GitHub authenticated this token. A pagination safety cap was reached, so the listed totals may be incomplete."
                    else -> "GitHub token verified. Counts include resources accessible to this token."
                }
            )
        } catch (error: ApiFailure) {
            VerificationResult(false, error.status, message = error.safeMessage)
        } catch (_: Exception) {
            VerificationResult(false, "NETWORK_ERROR", message = "Could not reach GitHub. Check your internet connection and try again.")
        }
    }

    private fun verifyRender(token: String): VerificationResult {
        return try {
            // Render API keys are workspace-scoped. Fetch identity and only resources the key can read.
            val userResponse = request("https://api.render.com/v1/users", token, Provider.RENDER)
            if (userResponse.code == 401) return failed(401, "Render")
            val user = if (userResponse.code == 200) JSONObject(userResponse.body) else null

            val owners = fetchRenderPages("https://api.render.com/v1/owners?limit=100", token, "owner")
            val services = fetchRenderPages("https://api.render.com/v1/services?limit=100", token, "service")
            val projects = fetchRenderPages("https://api.render.com/v1/projects?limit=100", token, "project")

            if (user == null && owners.code != 200 && services.code != 200 && projects.code != 200) {
                val code = listOf(owners.code, services.code, projects.code).firstOrNull { it == 401 }
                    ?: listOf(owners.code, services.code, projects.code).firstOrNull { it in 400..499 }
                    ?: userResponse.code.takeIf { it in 400..499 }
                    ?: 503
                return failed(code, "Render")
            }

            val ownerItems = owners.items
            val workspaceNames = ownerItems.mapNotNull { it.optJSONObject("owner")?.optString("name")?.takeIf(String::isNotBlank) }.distinct()
            val firstOwner = ownerItems.firstOrNull()?.optJSONObject("owner")
            val workspaceSummary = workspaceNames.take(3).joinToString(", ").ifBlank { "Accessible Render resources" }
            val authenticatedName = user?.optString("name")?.takeIf { it.isNotBlank() }
            val authenticatedEmail = user?.optString("email")?.takeIf { it.isNotBlank() }
            val authenticatedId = user?.optString("id")?.takeIf { it.isNotBlank() }
            val projectCount = projects.items.size.takeIf { projects.code == 200 || projects.items.isNotEmpty() }
            val serviceCount = services.items.size.takeIf { services.code == 200 || services.items.isNotEmpty() }
            val ownerCount = ownerItems.size.takeIf { owners.code == 200 || ownerItems.isNotEmpty() }
            val isPartial = user == null || owners.code != 200 || services.code != 200 || projects.code != 200 || owners.truncated || services.truncated || projects.truncated
            val renderRateRemaining = listOfNotNull(userResponse.header("RateLimit-Remaining")?.toIntOrNull(), owners.rateLimitRemaining, services.rateLimitRemaining, projects.rateLimitRemaining).minOrNull()
            val renderRateReset = listOfNotNull(userResponse.header("RateLimit-Reset")?.toLongOrNull(), owners.rateLimitReset, services.rateLimitReset, projects.rateLimitReset).maxOrNull()

            VerificationResult(
                success = true,
                status = if (isPartial) "VERIFIED_LIMITED" else "VERIFIED",
                accountName = authenticatedName ?: workspaceSummary,
                accountLogin = authenticatedEmail,
                accountId = authenticatedId,
                accountDetails = buildString {
                    if (authenticatedEmail != null) append("Authenticated email: $authenticatedEmail\n")
                    if (authenticatedId != null) append("Authenticated user ID: $authenticatedId\n")
                    firstOwner?.optString("type")?.takeIf { it.isNotBlank() }?.let { append("Workspace type: $it\n") }
                    firstOwner?.optBoolean("twoFactorAuthEnabled")?.let { append("Workspace two-factor authentication: ${if (it) "enabled" else "not reported as enabled"}\n") }
                    if (workspaceNames.isNotEmpty()) append("Accessible workspaces: ${workspaceNames.joinToString(", ")}")
                }.trim(),
                primaryCount = ownerCount,
                secondaryCount = serviceCount,
                tertiaryCount = projectCount,
                primaryLabel = "Accessible workspaces",
                secondaryLabel = "Accessible services",
                tertiaryLabel = "Accessible projects",
                permissions = buildString {
                    append("Workspace-scoped API key. ")
                    append("User: ${statusLabel(userResponse.code)}, workspaces: ${statusLabel(owners.code)}, services: ${statusLabel(services.code)}, projects: ${statusLabel(projects.code)}.")
                    if (owners.truncated || services.truncated || projects.truncated) append(" Pagination safety cap reached.")
                },
                rateLimitRemaining = renderRateRemaining,
                rateLimitReset = renderRateReset,
                message = if (isPartial) "Render authenticated this key, but one or more resource groups were unavailable or pagination reached its safety cap. See the per-resource status." else "Render API key verified. User profile and resources are limited to this key's permitted workspace scope."
            )
        } catch (error: ApiFailure) {
            VerificationResult(false, error.status, message = error.safeMessage)
        } catch (_: Exception) {
            VerificationResult(false, "NETWORK_ERROR", message = "Could not reach Render. Check your internet connection and try again.")
        }
    }

    private fun fetchGitHubPages(firstUrl: String, token: String, allowForbidden: Boolean = false): PagedResources? {
        val collected = mutableListOf<JSONObject>()
        var nextUrl: String? = firstUrl
        var pageCount = 0
        while (nextUrl != null && pageCount < MAX_PAGES) {
            val response = request(nextUrl, token, Provider.GITHUB)
            if (allowForbidden && response.code == 403) return null
            if (response.code != 200) throw ApiFailure(response.code, safeError(response.code, "GitHub"))
            val array = JSONArray(response.body)
            for (index in 0 until array.length()) collected += array.getJSONObject(index)
            nextUrl = response.header("Link")?.let(::nextLink)
            pageCount++
        }
        return PagedResources(collected, nextUrl != null)
    }

    private data class RenderPage(
        val code: Int,
        val items: List<JSONObject>,
        val truncated: Boolean = false,
        val rateLimitRemaining: Int? = null,
        val rateLimitReset: Long? = null
    )

    private fun fetchRenderPages(firstUrl: String, token: String, itemKey: String): RenderPage {
        val collected = mutableListOf<JSONObject>()
        var url: String? = firstUrl
        var pageCount = 0
        var lastCode = 200
        var remaining: Int? = null
        var reset: Long? = null
        while (url != null && pageCount < MAX_PAGES) {
            val response = request(url, token, Provider.RENDER)
            lastCode = response.code
            remaining = response.header("RateLimit-Remaining")?.toIntOrNull() ?: remaining
            reset = response.header("RateLimit-Reset")?.toLongOrNull() ?: reset
            if (response.code != 200) return RenderPage(response.code, collected, rateLimitRemaining = remaining, rateLimitReset = reset)
            val array = JSONArray(response.body)
            var lastCursor: String? = null
            for (index in 0 until array.length()) {
                val wrapper = array.getJSONObject(index)
                wrapper.optJSONObject(itemKey)?.let { collected += it }
                wrapper.optString("cursor").takeIf { it.isNotBlank() }?.let { lastCursor = it }
            }
            url = if (array.length() >= 100 && lastCursor != null) {
                firstUrl.substringBefore('?') + "?limit=100&cursor=" + encode(lastCursor!!)
            } else null
            pageCount++
        }
        return RenderPage(lastCode, collected, truncated = url != null, rateLimitRemaining = remaining, rateLimitReset = reset)
    }

    private fun request(url: String, token: String, provider: Provider): HttpResult {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            // Do not forward Authorization headers across unexpected redirects.
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
            if (provider == Provider.GITHUB) {
                setRequestProperty("X-GitHub-Api-Version", GITHUB_API_VERSION)
                setRequestProperty("User-Agent", "KEYDOCK-Android")
            }
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BODY_BYTES) {
                        throw ApiFailure(413, "The provider response exceeded KEYDOCK's 2 MB safety limit. Narrow the requested resource list and try again.")
                    }
                    output.write(buffer, 0, read)
                }
                output.toString(StandardCharsets.UTF_8.name())
            }.orEmpty()
            val safeHeaders = connection.headerFields.mapNotNull { (key, value) ->
                if (key != null && value != null) key to value else null
            }.toMap()
            return HttpResult(code, body, safeHeaders)
        } finally {
            connection.disconnect()
        }
    }

    private fun nextLink(linkHeader: String): String? {
        val nextPart = linkHeader.split(',').firstOrNull { it.contains("rel=\"next\"") } ?: return null
        val candidate = Regex("<([^>]+)>").find(nextPart)?.groupValues?.getOrNull(1) ?: return null
        return try {
            val parsed = URL(candidate)
            candidate.takeIf {
                parsed.protocol == "https" &&
                    parsed.host.equals("api.github.com", ignoreCase = true) &&
                    (parsed.port == -1 || parsed.port == 443) &&
                    parsed.userInfo == null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun failed(code: Int, providerName: String): VerificationResult = VerificationResult(
        success = false,
        status = when (code) {
            401 -> "INVALID_CREDENTIAL"
            403 -> "FORBIDDEN_OR_RATE_LIMITED"
            404 -> "ENDPOINT_NOT_AVAILABLE"
            429 -> "RATE_LIMITED"
            else -> "HTTP_$code"
        },
        message = safeError(code, providerName)
    )

    private fun safeError(code: Int, providerName: String): String = when (code) {
        401 -> "$providerName rejected this credential. Check that it is correct and has not been revoked."
        403 -> "$providerName denied this request. The credential may lack permission or the API rate limit may have been reached."
        404 -> "$providerName did not expose this resource to the credential. It may be unavailable or outside its access scope."
        406 -> "$providerName rejected the requested response format."
        422 -> "$providerName could not process this request."
        429 -> "$providerName rate limit reached. Try again after the provider's reset window."
        in 500..599 -> "$providerName is temporarily unavailable. Try again later."
        else -> "$providerName returned HTTP $code."
    }

    private fun statusLabel(code: Int): String = if (code == 200) "readable" else "restricted ($code)"
    private fun encode(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

    private class ApiFailure(val code: Int, val safeMessage: String) : Exception(safeMessage) {
        val status: String = when (code) {
            401 -> "INVALID_CREDENTIAL"
            403 -> "FORBIDDEN_OR_RATE_LIMITED"
            429 -> "RATE_LIMITED"
            else -> "HTTP_$code"
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MAX_PAGES = 100
        private const val MAX_BODY_BYTES = 2 * 1024 * 1024
        private const val GITHUB_API_VERSION = "2026-03-10"
    }
}
