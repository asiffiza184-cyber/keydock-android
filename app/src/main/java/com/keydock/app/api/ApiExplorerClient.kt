package com.keydock.app.api

import com.keydock.app.data.Credential
import com.keydock.app.data.Provider
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** A documented read-only endpoint exposed by the API Explorer. */
data class ApiEndpoint(
    val id: String,
    val provider: Provider,
    val title: String,
    val description: String,
    val pathTemplate: String,
    val needsRepository: Boolean = false,
    val needsOwnerLogin: Boolean = false,
    val needsServiceId: Boolean = false,
    val needsOwnerId: Boolean = false,
    val needsResourceId: Boolean = false,
    val isDetail: Boolean = false
)

data class ApiExplorerItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val searchText: String,
    val prettyJson: String
)

data class ApiExplorerResult(
    val endpointTitle: String,
    val requestPath: String,
    val httpStatus: Int,
    val elapsedMs: Long,
    val items: List<ApiExplorerItem>,
    val prettyJson: String,
    val nextUrl: String?,
    val message: String,
    val responseHeaders: String,
    val fetchedAt: Long = System.currentTimeMillis()
)

/**
 * Read-only provider API client. It only sends GET requests to the two official provider origins.
 * Redirects are disabled so Authorization headers cannot be forwarded to another host.
 * Sensitive response fields are redacted before they reach the UI.
 */
class ApiExplorerClient {
    fun endpoints(provider: Provider): List<ApiEndpoint> = catalog.filter { it.provider == provider }

    fun fetch(
        credential: Credential,
        endpoint: ApiEndpoint,
        repositoryOwner: String = "",
        repositoryName: String = "",
        serviceId: String = "",
        ownerId: String = "",
        resourceId: String = "",
        ownerLogin: String = "",
        nextUrl: String? = null
    ): ApiExplorerResult {
        require(endpoint.provider == credential.provider) { "Choose a credential for the selected provider." }
        if (credential.secret.isBlank()) throw IllegalArgumentException("The selected credential is empty.")

        val path = if (nextUrl != null) {
            validateNextUrl(nextUrl, credential.provider)
            nextUrl
        } else {
            buildPath(endpoint, repositoryOwner, repositoryName, serviceId, ownerId, resourceId, ownerLogin)
        }
        return requestAndParse(credential, endpoint.title, path, endpoint.provider)
    }

    /** API Lab custom requests are restricted to relative paths on the selected official API host. */
    fun fetchCustomGet(credential: Credential, relativePath: String): ApiExplorerResult {
        val path = relativePath.trim()
        if (!path.startsWith("/") || path.startsWith("//") || path.contains("..") ||
            path.contains('\\') || path.contains('#') || path.contains('\n') || path.contains('\r') ||
            path.contains('@') || path.contains("://") || path.length > MAX_PATH_LENGTH
        ) {
            throw IllegalArgumentException("Enter a relative API path beginning with /. Full URLs, fragments and path traversal are not allowed.")
        }
        val url = baseUrl(credential.provider) + path
        validateNextUrl(url, credential.provider)
        return requestAndParse(credential, "Custom GET", url, credential.provider)
    }

    private fun buildPath(
        endpoint: ApiEndpoint,
        repositoryOwner: String,
        repositoryName: String,
        serviceId: String,
        ownerId: String,
        resourceId: String,
        ownerLogin: String
    ): String {
        if (endpoint.needsRepository && (repositoryOwner.isBlank() || repositoryName.isBlank())) {
            throw IllegalArgumentException("Enter the repository owner and repository name.")
        }
        if (endpoint.needsOwnerLogin && ownerLogin.isBlank()) throw IllegalArgumentException("Enter the GitHub username.")
        if (endpoint.needsServiceId && serviceId.isBlank()) throw IllegalArgumentException("Enter the Render service ID.")
        if (endpoint.needsOwnerId && ownerId.isBlank()) throw IllegalArgumentException("Enter the Render workspace ID.")
        if (endpoint.needsResourceId && resourceId.isBlank()) throw IllegalArgumentException("Enter the Render resource ID.")
        return endpoint.pathTemplate
            .replace("{owner}", encodePath(if (endpoint.needsOwnerLogin) ownerLogin.trim() else repositoryOwner.trim()))
            .replace("{repo}", encodePath(repositoryName.trim()))
            .replace("{serviceId}", encodePath(serviceId.trim()))
            .replace("{ownerId}", encodePath(ownerId.trim()))
            .replace("{resourceId}", encodePath(resourceId.trim()))
    }

    private fun requestAndParse(credential: Credential, title: String, url: String, provider: Provider): ApiExplorerResult {
        validateNextUrl(url, provider)
        val started = System.nanoTime()
        val response = request(url, credential.secret.trim(), provider)
        val elapsed = (System.nanoTime() - started) / 1_000_000L
        if (response.code !in 200..299) {
            throw ApiExplorerException(response.code, safeError(provider, response.code))
        }
        val rawObject = runCatching { JSONObject(response.body) }.getOrNull()
        val rawArray = runCatching { JSONArray(response.body) }.getOrNull()
        val items = parseItems(rawArray, rawObject)
        val next = response.header("Link")?.let(::githubNextUrl)
            ?: renderNextUrl(url, rawArray, rawObject, provider)
        val safeJson = when {
            rawObject != null -> redact(rawObject).toString(2)
            rawArray != null -> redact(rawArray).toString(2)
            else -> if (response.body.isBlank()) "(empty response)" else "(Non-JSON response hidden for safety. HTTP status and response headers are available above.)"
        }
        val headerNames = listOf(
            "X-RateLimit-Limit", "X-RateLimit-Remaining", "X-RateLimit-Reset", "X-OAuth-Scopes",
            "RateLimit-Limit", "RateLimit-Remaining", "RateLimit-Reset", "X-Accepted-GitHub-Permissions"
        )
        val visibleHeaders = headerNames.mapNotNull { name -> response.header(name)?.let { "$name: $it" } }
            .joinToString("\n").ifBlank { "No rate-limit or permission headers were returned." }
        return ApiExplorerResult(
            endpointTitle = title,
            requestPath = url.removePrefix(baseUrl(provider)),
            httpStatus = response.code,
            elapsedMs = elapsed,
            items = items,
            prettyJson = safeJson,
            nextUrl = next,
            message = if (items.isEmpty()) "Request succeeded. The provider returned no list items or returned a single object." else "Loaded ${items.size} item(s). Sensitive response fields are masked in the viewer.",
            responseHeaders = visibleHeaders
        )
    }

    private fun request(url: String, token: String, provider: Provider): HttpResponse {
        validateNextUrl(url, provider)
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
            if (provider == Provider.GITHUB) {
                setRequestProperty("X-GitHub-Api-Version", "2026-03-10")
                setRequestProperty("User-Agent", "KEYDOCK-Android")
            }
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BODY_BYTES) throw IllegalStateException("The API response is larger than KEYDOCK's safe display limit. Narrow the request using provider filters.")
                    output.write(buffer, 0, read)
                }
                output.toString(StandardCharsets.UTF_8.name())
            }.orEmpty()
            val headers = connection.headerFields.mapNotNull { (key, value) ->
                if (key != null && value != null) key to value else null
            }.toMap()
            return HttpResponse(code, body, headers)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseItems(array: JSONArray?, obj: JSONObject?): List<ApiExplorerItem> {
        val objects = mutableListOf<JSONObject>()
        if (array != null) {
            for (index in 0 until array.length()) {
                val wrapper = array.optJSONObject(index) ?: continue
                objects += unwrap(wrapper)
            }
        } else if (obj != null) {
            val logs = obj.optJSONArray("logs")
            if (logs != null) {
                for (index in 0 until logs.length()) logs.optJSONObject(index)?.let(objects::add)
            } else objects += unwrap(obj)
        }
        return objects.mapIndexed { index, item ->
            val metricLabel = item.optJSONArray("labels")?.let { labels ->
                (0 until labels.length()).mapNotNull { labels.optJSONObject(it)?.let { label -> "${label.optString("field")}: ${label.optString("value")}" } }.joinToString(" · ")
            }.orEmpty()
            val title = firstText(item, "name", "full_name", "login", "title", "message", "databaseName", "slug", "id")
                .ifBlank { metricLabel.ifBlank { "Item ${index + 1}" } }
            val id = firstText(item, "id", "node_id", "full_name").ifBlank { "item-$index" }
            val subtitle = firstText(item, "description", "html_url", "dashboardUrl", "status", "state", "type", "unit", "createdAt", "created_at")
            val safe = redact(item)
            ApiExplorerItem(
                id = id,
                title = title,
                subtitle = subtitle,
                searchText = (title + " " + subtitle + " " + safe.toString()).lowercase(),
                prettyJson = safe.toString(2)
            )
        }
    }

    private fun unwrap(wrapper: JSONObject): JSONObject {
        val keys = listOf("repo", "repository", "service", "owner", "project", "postgres", "keyValue", "workflow", "deploy", "event", "instance", "envGroup", "customDomain", "gist", "issue", "pull_request", "release", "branch", "commit", "deployment")
        keys.forEach { key -> wrapper.optJSONObject(key)?.let { return it } }
        return wrapper
    }

    private fun redact(value: JSONObject, parentKey: String = ""): JSONObject {
        val result = JSONObject()
        val iterator = value.keys()
        val variableName = firstText(value, "key", "name").lowercase()
        val environmentContainer = parentKey.lowercase().contains("env") ||
            listOf("password", "token", "secret", "privatekey", "apikey").any { variableName.contains(it) }
        while (iterator.hasNext()) {
            val key = iterator.next()
            val raw = value.opt(key)
            val normal = key.lowercase().replace("_", "").replace("-", "")
            val sensitiveField = normal in SENSITIVE_KEYS || normal.endsWith("password") || normal.endsWith("token") || normal.endsWith("secret") || normal.contains("privatekey")
            val environmentValue = normal == "value" && environmentContainer
            result.put(key, if ((sensitiveField || environmentValue) && raw != JSONObject.NULL) "•••••• REDACTED ••••••" else redactValue(raw, key))
        }
        return result
    }

    private fun redactValue(value: Any?, parentKey: String): Any? = when (value) {
        is JSONObject -> redact(value, parentKey)
        is JSONArray -> redact(value, parentKey)
        else -> value
    }

    private fun redact(value: JSONArray, parentKey: String = ""): JSONArray {
        val result = JSONArray()
        for (index in 0 until value.length()) result.put(redactValue(value.opt(index), parentKey.ifBlank { "arrayItem" }))
        return result
    }

    private fun firstText(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = obj.opt(key)
            if (value != null && value != JSONObject.NULL && value !is JSONObject && value !is JSONArray) {
                val text = value.toString().trim()
                if (text.isNotBlank() && text != "null") return text.take(180)
            }
        }
        return ""
    }

    private fun githubNextUrl(header: String): String? {
        val part = header.split(',').firstOrNull { it.contains("rel=\"next\"") } ?: return null
        val candidate = Regex("<([^>]+)>").find(part)?.groupValues?.getOrNull(1) ?: return null
        return runCatching { candidate.also { validateNextUrl(it, Provider.GITHUB) } }.getOrNull()
    }

    private fun renderNextUrl(url: String, array: JSONArray?, obj: JSONObject?, provider: Provider): String? {
        if (provider != Provider.RENDER) return null
        if (obj != null && obj.optBoolean("hasMore", false)) {
            val start = obj.optString("nextStartTime")
            val end = obj.optString("nextEndTime")
            if (start.isNotBlank() && end.isNotBlank() && start != "null" && end != "null") {
                return replaceQuery(url, mapOf("startTime" to start, "endTime" to end))
            }
        }
        if (array == null || array.length() < 1) return null
        val last = array.optJSONObject(array.length() - 1) ?: return null
        val cursor = last.optString("cursor").takeIf { it.isNotBlank() && it != "null" } ?: return null
        return replaceQuery(url, mapOf("cursor" to cursor))
    }

    private fun replaceQuery(url: String, replacements: Map<String, String>): String {
        val base = url.substringBefore('?')
        val params = url.substringAfter('?', "").split('&').filter { it.isNotBlank() && it.substringBefore('=') !in replacements.keys }.toMutableList()
        replacements.forEach { (key, value) -> params += "$key=${encodeQuery(value)}" }
        return base + if (params.isEmpty()) "" else "?" + params.joinToString("&")
    }

    private fun validateNextUrl(candidate: String, provider: Provider) {
        val parsed = URL(candidate)
        val expected = URL(baseUrl(provider))
        require(parsed.protocol == "https" && parsed.host.equals(expected.host, ignoreCase = true) && parsed.port == -1 && parsed.userInfo == null) {
            "The request URL is outside the selected provider's official HTTPS API host."
        }
    }

    private fun baseUrl(provider: Provider): String = when (provider) {
        Provider.GITHUB -> "https://api.github.com"
        Provider.RENDER -> "https://api.render.com/v1"
    }

    private fun encodePath(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    private fun encodeQuery(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun safeError(provider: Provider, code: Int): String {
        val name = provider.displayName
        return when (code) {
            401 -> "$name rejected this credential. Verify that it is correct and has not been revoked."
            403 -> "$name denied this endpoint. The token may lack the required permission or scope."
            404 -> "$name could not find this resource, or it is outside this token's access."
            406 -> "$name rejected the requested response format."
            422 -> "$name could not process the request. Check required IDs and query parameters."
            429 -> "$name rate limit reached. Wait until the provider's reset window."
            in 500..599 -> "$name is temporarily unavailable. Try again later."
            else -> "$name returned HTTP $code."
        }
    }

    private data class HttpResponse(val code: Int, val body: String, val headers: Map<String, List<String>>) {
        fun header(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, true) }?.value?.firstOrNull()
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 25_000
        private const val MAX_BODY_BYTES = 2 * 1024 * 1024
        private const val MAX_PATH_LENGTH = 1_500
        private val SENSITIVE_KEYS = setOf(
            "password", "token", "accesstoken", "refreshtoken", "secret", "secretfile",
            "privatekey", "apikey", "accesskey", "secretkey", "signingkey", "clientkey",
            "credential", "credentials", "authorization", "connectionstring", "databaseurl"
        )

        private val catalog = listOf(
            // GitHub account resources
            ApiEndpoint("gh_profile", Provider.GITHUB, "Authenticated profile", "Authenticated user profile returned by GitHub", "/user", isDetail = true),
            ApiEndpoint("gh_rate", Provider.GITHUB, "Rate limits", "Current GitHub API rate-limit resources", "/rate_limit", isDetail = true),
            ApiEndpoint("gh_repos", Provider.GITHUB, "Repositories", "Repositories visible to this token", "/user/repos?per_page=50&sort=updated&affiliation=owner%2Ccollaborator%2Corganization_member"),
            ApiEndpoint("gh_orgs", Provider.GITHUB, "Organizations", "Organizations the authenticated user can access", "/user/orgs?per_page=50"),
            ApiEndpoint("gh_gists", Provider.GITHUB, "Gists", "Accessible public and private gists", "/gists?per_page=50"),
            ApiEndpoint("gh_events", Provider.GITHUB, "User events", "Recent public events for a GitHub username", "/users/{owner}/events?per_page=30", needsOwnerLogin = true),
            // GitHub repository resources
            ApiEndpoint("gh_repo_detail", Provider.GITHUB, "Repository details", "Metadata for one repository", "/repos/{owner}/{repo}", needsRepository = true, isDetail = true),
            ApiEndpoint("gh_branches", Provider.GITHUB, "Branches", "Branches for a repository", "/repos/{owner}/{repo}/branches?per_page=50", needsRepository = true),
            ApiEndpoint("gh_commits", Provider.GITHUB, "Commits", "Recent commit history", "/repos/{owner}/{repo}/commits?per_page=50", needsRepository = true),
            ApiEndpoint("gh_issues", Provider.GITHUB, "Issues", "Issues and issue metadata", "/repos/{owner}/{repo}/issues?state=all&per_page=50", needsRepository = true),
            ApiEndpoint("gh_pulls", Provider.GITHUB, "Pull requests", "Pull requests and their states", "/repos/{owner}/{repo}/pulls?state=all&per_page=50", needsRepository = true),
            ApiEndpoint("gh_releases", Provider.GITHUB, "Releases", "Published and draft releases visible to the token", "/repos/{owner}/{repo}/releases?per_page=50", needsRepository = true),
            ApiEndpoint("gh_deployments", Provider.GITHUB, "Deployments", "Deployment records for a repository", "/repos/{owner}/{repo}/deployments?per_page=50", needsRepository = true),
            ApiEndpoint("gh_workflows", Provider.GITHUB, "Actions workflows", "GitHub Actions workflow definitions", "/repos/{owner}/{repo}/actions/workflows?per_page=50", needsRepository = true),
            ApiEndpoint("gh_workflow_runs", Provider.GITHUB, "Workflow runs", "Recent GitHub Actions workflow runs", "/repos/{owner}/{repo}/actions/runs?per_page=50", needsRepository = true),
            ApiEndpoint("gh_tags", Provider.GITHUB, "Tags", "Repository tags", "/repos/{owner}/{repo}/tags?per_page=50", needsRepository = true),
            ApiEndpoint("gh_forks", Provider.GITHUB, "Forks", "Forks of a repository", "/repos/{owner}/{repo}/forks?per_page=50", needsRepository = true),
            ApiEndpoint("gh_contributors", Provider.GITHUB, "Contributors", "Contributor list and contribution counts", "/repos/{owner}/{repo}/contributors?per_page=50", needsRepository = true),
            ApiEndpoint("gh_languages", Provider.GITHUB, "Languages", "Language byte counts for a repository", "/repos/{owner}/{repo}/languages", needsRepository = true, isDetail = true),
            // Render workspace-level resources
            ApiEndpoint("rd_owners", Provider.RENDER, "Workspaces", "Workspaces the API key can access", "/owners?limit=50"),
            ApiEndpoint("rd_services", Provider.RENDER, "Services", "Web services, workers, cron jobs and static sites", "/services?limit=50&includePreviews=true"),
            ApiEndpoint("rd_projects", Provider.RENDER, "Projects", "Projects visible to this API key", "/projects?limit=50"),
            ApiEndpoint("rd_postgres", Provider.RENDER, "PostgreSQL", "PostgreSQL instances visible to this key", "/postgres?limit=50&includeReplicas=true"),
            ApiEndpoint("rd_keyvalue", Provider.RENDER, "Key Value", "Key Value instances visible to this key", "/key-value?limit=50"),
            ApiEndpoint("rd_env_groups", Provider.RENDER, "Environment groups", "Environment group metadata (secret values are not requested)", "/env-groups?limit=50"),
            ApiEndpoint("rd_workflows", Provider.RENDER, "Workflows", "Render workflows visible to this key", "/workflows?limit=50"),
            ApiEndpoint("rd_service_detail", Provider.RENDER, "Service details", "Metadata for one Render service", "/services/{serviceId}", needsServiceId = true, isDetail = true),
            ApiEndpoint("rd_deploys", Provider.RENDER, "Deployments", "Deployment history for one service", "/services/{serviceId}/deploys?limit=50", needsServiceId = true),
            ApiEndpoint("rd_events", Provider.RENDER, "Service events", "Recent events for one service", "/services/{serviceId}/events?limit=50", needsServiceId = true),
            ApiEndpoint("rd_instances", Provider.RENDER, "Service instances", "Instances for one service", "/services/{serviceId}/instances", needsServiceId = true),
            ApiEndpoint("rd_domains", Provider.RENDER, "Custom domains", "Custom domains attached to one service", "/services/{serviceId}/custom-domains?limit=50", needsServiceId = true),
            ApiEndpoint("rd_logs", Provider.RENDER, "Logs", "Recent logs for a workspace resource (last hour)", "/logs?ownerId={ownerId}&resource={resourceId}&direction=backward&limit=50", needsOwnerId = true, needsResourceId = true),
            ApiEndpoint("rd_cpu", Provider.RENDER, "CPU metrics", "CPU time series for one Render resource (last hour)", "/metrics/cpu?resource={resourceId}&resolutionSeconds=60", needsResourceId = true),
            ApiEndpoint("rd_memory", Provider.RENDER, "Memory metrics", "Memory time series for one Render resource (last hour)", "/metrics/memory?resource={resourceId}&resolutionSeconds=60", needsResourceId = true),
            ApiEndpoint("rd_disk", Provider.RENDER, "Disk metrics", "Persistent disk usage time series for one resource", "/metrics/disk-usage?resource={resourceId}&resolutionSeconds=60", needsResourceId = true),
            ApiEndpoint("rd_http_metrics", Provider.RENDER, "HTTP request metrics", "HTTP request counts for one Render resource", "/metrics/http-requests?resource={resourceId}&resolutionSeconds=60", needsResourceId = true),
            ApiEndpoint("rd_audit", Provider.RENDER, "Workspace audit logs", "Audit history for a workspace", "/owners/{ownerId}/audit-logs?direction=backward&limit=50", needsOwnerId = true),
            ApiEndpoint("rd_maintenance", Provider.RENDER, "Maintenance", "Scheduled and recent maintenance for accessible resources", "/maintenance")
        )
    }
}

class ApiExplorerException(val statusCode: Int, message: String) : Exception(message)
