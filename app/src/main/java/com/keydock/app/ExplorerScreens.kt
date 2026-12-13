package com.keydock.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Database
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keydock.app.api.ApiEndpoint
import com.keydock.app.api.ApiExplorerClient
import com.keydock.app.api.ApiExplorerItem
import com.keydock.app.api.ApiExplorerResult
import com.keydock.app.data.Credential
import com.keydock.app.data.Provider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ExplorerInk = Color(0xFF080D17)
private val ExplorerPanel = Color(0xFF111B2B)
private val ExplorerSoft = Color(0xFF17243A)
private val ExplorerBlue = Color(0xFF8AB8FF)
private val ExplorerMint = Color(0xFF69D9B0)
private val ExplorerMuted = Color(0xFF9AAAC0)
private val ExplorerLine = Color(0xFF26364D)

@Composable
fun ExplorerScreen(credentials: List<Credential>, modifier: Modifier = Modifier, onRequestCompleted: (String) -> Unit = {}) {
    val client = remember { ApiExplorerClient() }
    val scope = rememberCoroutineScope()
    var provider by remember { mutableStateOf(Provider.GITHUB) }
    val providerCredentials = credentials.filter { it.provider == provider }
    var credentialId by remember { mutableStateOf("") }
    val selectedCredential = providerCredentials.firstOrNull { it.id == credentialId } ?: providerCredentials.firstOrNull()
    val endpoints = remember(provider) { client.endpoints(provider) }
    var endpointId by remember(provider) { mutableStateOf(endpoints.firstOrNull()?.id.orEmpty()) }
    val endpoint = endpoints.firstOrNull { it.id == endpointId } ?: endpoints.firstOrNull()
    var endpointMenu by remember { mutableStateOf(false) }
    var repositoryOwner by remember { mutableStateOf("") }
    var repositoryName by remember { mutableStateOf("") }
    var ownerLogin by remember { mutableStateOf("") }
    var serviceId by remember { mutableStateOf("") }
    var ownerId by remember { mutableStateOf("") }
    var resourceId by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<ApiExplorerResult?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(provider, providerCredentials) {
        if (providerCredentials.none { it.id == credentialId }) credentialId = providerCredentials.firstOrNull()?.id.orEmpty()
        result = null
        error = null
    }
    LaunchedEffect(endpointId, credentialId) {
        result = null
        error = null
    }
    LaunchedEffect(selectedCredential?.id) {
        if (provider == Provider.GITHUB) {
            selectedCredential?.accountLogin?.let { login ->
                if (repositoryOwner.isBlank()) repositoryOwner = login
                if (ownerLogin.isBlank()) ownerLogin = login
            }
        }
    }

    fun runRequest(nextUrl: String? = null) {
        val credential = selectedCredential
        val activeEndpoint = endpoint
        if (credential == null || activeEndpoint == null) {
            error = "Add a ${provider.displayName} credential in Token Vault first."
            return
        }
        isLoading = true
        error = null
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    client.fetch(
                        credential = credential,
                        endpoint = activeEndpoint,
                        repositoryOwner = repositoryOwner,
                        repositoryName = repositoryName,
                        serviceId = serviceId,
                        ownerId = ownerId,
                        resourceId = resourceId,
                        ownerLogin = ownerLogin,
                        nextUrl = nextUrl
                    )
                }
                result = response
                onRequestCompleted("${provider.displayName} • ${activeEndpoint.title} • HTTP ${response.httpStatus} • ${response.elapsedMs} ms")
            } catch (exception: Exception) {
                error = exception.message ?: "The request could not be completed."
                onRequestCompleted("${provider.displayName} • ${activeEndpoint.title} • FAILED")
            } finally {
                isLoading = false
            }
        }
    }

    Column(
        modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PageIntro("Explorer", "Browse live resources returned by the selected provider credential.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = provider == Provider.GITHUB, onClick = { provider = Provider.GITHUB }, label = { Text("GitHub") }, leadingIcon = { Icon(Icons.Outlined.Code, null, Modifier.size(16.dp)) })
            FilterChip(selected = provider == Provider.RENDER, onClick = { provider = Provider.RENDER }, label = { Text("Render") }, leadingIcon = { Icon(Icons.Outlined.Cloud, null, Modifier.size(16.dp)) })
        }
        if (providerCredentials.isEmpty()) {
            EmptyDataScreen(
                icon = if (provider == Provider.GITHUB) Icons.Outlined.Code else Icons.Outlined.Cloud,
                title = "No ${provider.displayName} credential saved",
                body = "Open Token Vault, add your own ${provider.displayName} credential, then return here to browse its permitted resources."
            )
        } else {
            SectionHeading("Choose credential", "Each request uses only the selected token's permissions.")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                providerCredentials.forEach { credential ->
                    FilterChip(
                        selected = selectedCredential?.id == credential.id,
                        onClick = { credentialId = credential.id },
                        label = { Text(credential.label, maxLines = 1) }
                    )
                }
            }
            selectedCredential?.let { credential ->
                Surface(color = ExplorerSoft, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, ExplorerLine)) {
                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(credential.accountLogin ?: credential.accountName ?: "Account not identified", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text("${credential.label} · ${credential.verificationStatus.replace('_', ' ')}", color = ExplorerMuted, fontSize = 10.sp)
                    }
                }
            }
            SectionHeading("Select data module", "The catalogue contains read-only endpoints from official API references.")
            OutlinedButton(onClick = { endpointMenu = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Database, null, Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(endpoint?.title ?: "Choose endpoint", modifier = Modifier.weight(1f))
                Text("⌄", color = ExplorerMuted)
            }
            DropdownMenu(expanded = endpointMenu, onDismissRequest = { endpointMenu = false }) {
                endpoints.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.title, fontWeight = FontWeight.SemiBold)
                                Text(item.description, color = ExplorerMuted, fontSize = 10.sp)
                            }
                        },
                        onClick = { endpointId = item.id; endpointMenu = false }
                    )
                }
            }
            endpoint?.let { active ->
                Text(active.description, color = ExplorerMuted, fontSize = 11.sp, lineHeight = 16.sp)
                when {
                    active.needsRepository -> {
                        OutlinedTextField(value = repositoryOwner, onValueChange = { repositoryOwner = it }, label = { Text("Repository owner") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = repositoryName, onValueChange = { repositoryName = it }, label = { Text("Repository name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    active.needsOwnerLogin -> OutlinedTextField(value = ownerLogin, onValueChange = { ownerLogin = it }, label = { Text("GitHub username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    active.needsServiceId -> OutlinedTextField(value = serviceId, onValueChange = { serviceId = it }, label = { Text("Render service ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    active.needsOwnerId && active.needsResourceId -> {
                        OutlinedTextField(value = ownerId, onValueChange = { ownerId = it }, label = { Text("Render workspace / owner ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = resourceId, onValueChange = { resourceId = it }, label = { Text("Service / resource ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    active.needsResourceId -> OutlinedTextField(value = resourceId, onValueChange = { resourceId = it }, label = { Text("Render resource ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    active.needsOwnerId -> OutlinedTextField(value = ownerId, onValueChange = { ownerId = it }, label = { Text("Render workspace / owner ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Button(onClick = { runRequest() }, enabled = !isLoading && selectedCredential != null, modifier = Modifier.fillMaxWidth()) {
                    if (isLoading) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp) else Icon(Icons.Outlined.Search, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isLoading) "Fetching data…" else "Fetch live data")
                }
            }
        }
        if (error != null) InfoBanner(error!!, isWarning = true)
        result?.let { response ->
            ApiResultPanel(
                result = response,
                search = search,
                onSearchChange = { search = it },
                onNext = { runRequest(response.nextUrl) }
            )
        }
        InfoBanner("KEYDOCK sends GET requests only in Explorer. It connects directly to api.github.com or api.render.com, does not use a KEYDOCK server, and masks known secret fields in displayed JSON.")
    }
}

@Composable
fun ApiLabScreen(credentials: List<Credential>, modifier: Modifier = Modifier, onRequestCompleted: (String) -> Unit = {}) {
    val client = remember { ApiExplorerClient() }
    val scope = rememberCoroutineScope()
    var provider by remember { mutableStateOf(Provider.GITHUB) }
    val providerCredentials = credentials.filter { it.provider == provider }
    var credentialId by remember { mutableStateOf("") }
    val selectedCredential = providerCredentials.firstOrNull { it.id == credentialId } ?: providerCredentials.firstOrNull()
    var path by remember(provider) { mutableStateOf(if (provider == Provider.GITHUB) "/user" else "/users") }
    var result by remember { mutableStateOf<ApiExplorerResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var showRaw by remember { mutableStateOf(true) }

    LaunchedEffect(provider, providerCredentials) {
        if (providerCredentials.none { it.id == credentialId }) credentialId = providerCredentials.firstOrNull()?.id.orEmpty()
        result = null
        error = null
    }
    LaunchedEffect(credentialId) {
        result = null
        error = null
    }

    Column(modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageIntro("API Lab", "Build a custom read-only request and inspect the real response.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = provider == Provider.GITHUB, onClick = { provider = Provider.GITHUB }, label = { Text("GitHub") })
            FilterChip(selected = provider == Provider.RENDER, onClick = { provider = Provider.RENDER }, label = { Text("Render") })
        }
        SectionHeading("Quick endpoint presets", "Choose a common read-only endpoint, or enter another documented path below.")
        val presets = if (provider == Provider.GITHUB) listOf("Profile" to "/user", "Repositories" to "/user/repos?per_page=20", "Organizations" to "/user/orgs?per_page=20", "Rate limits" to "/rate_limit") else listOf("User" to "/users", "Services" to "/services?limit=20", "Workspaces" to "/owners?limit=20", "Projects" to "/projects?limit=20")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            presets.forEach { (label, endpointPath) ->
                FilterChip(selected = path == endpointPath, onClick = { path = endpointPath; result = null; error = null }, label = { Text(label) })
            }
        }
        if (providerCredentials.isEmpty()) {
            EmptyDataScreen(Icons.Outlined.Terminal, "No credential available", "Add a credential for this provider in Token Vault before running a request.")
        } else {
            SectionHeading("Credential", "Authorization is added locally and never displayed in the request viewer.")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                providerCredentials.forEach { credential ->
                    FilterChip(selected = selectedCredential?.id == credential.id, onClick = { credentialId = credential.id }, label = { Text(credential.label) })
                }
            }
            OutlinedTextField(
                value = path,
                onValueChange = { path = it; result = null; error = null },
                label = { Text("Relative endpoint path") },
                placeholder = { Text(if (provider == Provider.GITHUB) "/user/repos?per_page=10" else "/services?limit=20") },
                singleLine = false,
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None)
            )
            Surface(color = ExplorerSoft, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, ExplorerLine)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("REQUEST SECURITY", color = ExplorerBlue, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
                    Text("GET only · HTTPS only · Fixed official API host · Redirects disabled · Response capped at 2 MB · Known secret fields masked", color = ExplorerMuted, fontSize = 11.sp, lineHeight = 16.sp)
                }
            }
            Button(
                onClick = {
                    val credential = selectedCredential
                    if (credential == null) {
                        error = "Select a saved credential first."
                    } else {
                        loading = true
                        error = null
                        result = null
                        scope.launch {
                            try {
                                val response = withContext(Dispatchers.IO) { client.fetchCustomGet(credential, path) }
                                result = response
                                onRequestCompleted("${provider.displayName} • Custom GET • HTTP ${response.httpStatus} • ${response.elapsedMs} ms")
                            } catch (exception: Exception) {
                                error = exception.message ?: "The request could not be completed."
                                onRequestCompleted("${provider.displayName} • Custom GET • FAILED")
                            } finally {
                                loading = false
                            }
                        }
                    }
                },
                enabled = !loading && selectedCredential != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (loading) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp) else Icon(Icons.Outlined.Terminal, null, Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (loading) "Running request…" else "Run GET request")
            }
        }
        if (error != null) InfoBanner(error!!, isWarning = true)
        result?.let { response ->
            ApiResultPanel(result = response, search = "", onSearchChange = {}, onNext = null, initialRawExpanded = showRaw)
        }
    }
}

@Composable
private fun ApiResultPanel(
    result: ApiExplorerResult,
    search: String,
    onSearchChange: (String) -> Unit,
    onNext: (() -> Unit)?,
    initialRawExpanded: Boolean = false
) {
    var rawExpanded by remember(result.fetchedAt) { mutableStateOf(initialRawExpanded) }
    val filteredItems = if (search.isBlank()) result.items else result.items.filter { it.searchText.contains(search.trim(), ignoreCase = true) }
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = ExplorerPanel), border = BorderStroke(1.dp, ExplorerLine)) {
            Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(result.endpointTitle, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Surface(color = ExplorerMint.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
                        Text("${result.httpStatus} SUCCESS", color = ExplorerMint, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                    }
                }
                Text(result.requestPath, color = ExplorerMuted, fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    MetricChip("${result.items.size}", "items")
                    MetricChip("${result.elapsedMs} ms", "response")
                }
                Text(result.message, color = ExplorerMuted, fontSize = 11.sp)
                Text("Response headers", color = ExplorerBlue, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                Text(result.responseHeaders, color = ExplorerMuted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }
        if (result.items.isNotEmpty()) {
            SectionHeading("Response items", "Tap an item to inspect its redacted JSON details.")
            OutlinedTextField(value = search, onValueChange = onSearchChange, singleLine = true, label = { Text("Search this response") }, modifier = Modifier.fillMaxWidth())
            filteredItems.take(100).forEach { item -> ApiItemCard(item) }
            if (filteredItems.size > 100) Text("Showing first 100 matching items. Use provider filters or pagination to narrow the result.", color = ExplorerMuted, fontSize = 10.sp)
            if (filteredItems.isEmpty()) Text("No matching response items.", color = ExplorerMuted, fontSize = 12.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Formatted JSON", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButtonLike("Copy CSV") {
                val csv = buildString {
                    appendLine("id,title,subtitle")
                    filteredItems.forEach { item ->
                        fun escapeCell(value: String) = "\"" + value.replace("\"", "\"\"").replace("\n", " ") + "\""
                        appendLine("${escapeCell(item.id)},${escapeCell(item.title)},${escapeCell(item.subtitle)}")
                    }
                }
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("KEYDOCK CSV export", csv))
            }
            IconButton(onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("KEYDOCK redacted API response", result.prettyJson))
            }) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy redacted JSON", tint = ExplorerBlue) }
            TextButtonLike("${if (rawExpanded) "Hide" else "Show"} JSON") { rawExpanded = !rawExpanded }
        }
        if (rawExpanded) JsonBlock(result.prettyJson)
        if (result.nextUrl != null && onNext != null) {
            OutlinedButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Download, null, Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text("Load next page")
            }
        }
    }
}

@Composable
private fun ApiItemCard(item: ApiExplorerItem) {
    var expanded by remember(item.id) { mutableStateOf(false) }
    Card(
        onClick = { expanded = !expanded },
        colors = CardDefaults.cardColors(containerColor = ExplorerPanel),
        border = BorderStroke(1.dp, ExplorerLine)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    if (item.subtitle.isNotBlank()) Text(item.subtitle, color = ExplorerMuted, fontSize = 10.sp, maxLines = 2)
                }
                Text(if (expanded) "−" else "+", color = ExplorerBlue, fontSize = 20.sp)
            }
            if (expanded) JsonBlock(item.prettyJson)
        }
    }
}

@Composable
private fun JsonBlock(json: String) {
    Surface(color = ExplorerInk, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ExplorerLine)) {
        Text(json, modifier = Modifier.fillMaxWidth().padding(11.dp), color = Color(0xFFB7D0F4), fontSize = 10.sp, lineHeight = 14.sp)
    }
}

@Composable
private fun MetricChip(value: String, label: String) {
    Surface(color = ExplorerSoft, shape = RoundedCornerShape(9.dp)) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Text(label, color = ExplorerMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun TextButtonLike(label: String, onClick: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onClick) { Text(label, color = ExplorerBlue, fontSize = 11.sp) }
}
