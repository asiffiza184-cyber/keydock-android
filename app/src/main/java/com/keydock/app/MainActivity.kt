package com.keydock.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ClipDescription
import android.content.Context
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeveloperMode
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keydock.app.api.ProviderApiClient
import com.keydock.app.api.VerificationResult
import com.keydock.app.data.Credential
import com.keydock.app.data.Provider
import com.keydock.app.data.SecureVaultStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private val Ink = Color(0xFF080D17)
private val Panel = Color(0xFF111B2B)
private val PanelSoft = Color(0xFF17243A)
private val Blue = Color(0xFF8AB8FF)
private val Mint = Color(0xFF69D9B0)
private val Muted = Color(0xFF9AAAC0)
private val Line = Color(0xFF26364D)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 13, 23)
        window.navigationBarColor = android.graphics.Color.rgb(8, 13, 23)
        window.decorView.systemUiVisibility = 0
        // Protect credential screens and response views from screenshots / screen recording.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        setContent { KeydockTheme { KeydockApp() } }
    }
}

@Composable
private fun KeydockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue,
            secondary = Color(0xFFB5A5FF),
            tertiary = Mint,
            background = Ink,
            surface = Panel,
            surfaceVariant = PanelSoft,
            onPrimary = Color(0xFF07101F),
            onBackground = Color(0xFFEAF0F8),
            onSurface = Color(0xFFEAF0F8),
            onSurfaceVariant = Muted,
            outline = Line
        ),
        content = content
    )
}

private enum class AppScreen(val title: String) {
    DASHBOARD("Dashboard"), CONNECTIONS("Connections"), VAULT("Token Vault"),
    EXPLORER("Explorer"), API_LAB("API Lab"), ACTIVITY("Activity"),
    ANALYTICS("Analytics"), SETTINGS("Settings"), MORE("More")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeydockApp() {
    val context = LocalContext.current
    val store = remember { SecureVaultStore(context) }
    val apiClient = remember { ProviderApiClient() }
    val scope = rememberCoroutineScope()
    val snackbars = remember { SnackbarHostState() }
    var current by remember { mutableStateOf(AppScreen.DASHBOARD) }
    var credentials by remember { mutableStateOf(emptyList<Credential>()) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Credential?>(null) }
    var verifyingIds by remember { mutableStateOf(setOf<String>()) }
    var activityEntries by remember { mutableStateOf(emptyList<String>()) }

    LaunchedEffect(Unit) {
        try {
            credentials = withContext(Dispatchers.IO) { store.load() }
        } catch (_: Exception) {
            loadError = "The encrypted vault could not be opened. Your saved data has not been changed."
        } finally {
            isLoading = false
        }
    }

    fun applyVerification(original: Credential, result: VerificationResult): Credential = original.copy(
        verificationStatus = result.status,
        accountName = result.accountName ?: original.accountName,
        accountLogin = result.accountLogin ?: original.accountLogin,
        accountId = result.accountId ?: original.accountId,
        accountDetails = result.accountDetails ?: original.accountDetails,
        lastVerifiedAt = System.currentTimeMillis(),
        primaryCount = result.primaryCount ?: original.primaryCount,
        secondaryCount = result.secondaryCount ?: original.secondaryCount,
        tertiaryCount = result.tertiaryCount ?: original.tertiaryCount,
        primaryLabel = result.primaryLabel ?: original.primaryLabel,
        secondaryLabel = result.secondaryLabel ?: original.secondaryLabel,
        tertiaryLabel = result.tertiaryLabel ?: original.tertiaryLabel,
        permissions = result.permissions ?: original.permissions,
        rateLimitRemaining = result.rateLimitRemaining ?: original.rateLimitRemaining,
        rateLimitReset = result.rateLimitReset ?: original.rateLimitReset,
        lastMessage = result.message
    )

    fun verifyCredential(credential: Credential, showMessage: Boolean = true) {
        if (credential.id in verifyingIds) return
        verifyingIds = verifyingIds + credential.id
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { apiClient.verify(credential) }
                val updatedCredential = applyVerification(credential, result)
                val updated = credentials.map { if (it.id == credential.id) updatedCredential else it }
                withContext(Dispatchers.IO) { store.save(updated) }
                credentials = updated
                val stamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
                activityEntries = (listOf("$stamp • ${credential.provider.displayName} • ${credential.label} • ${result.status}") + activityEntries).take(60)
                if (showMessage) snackbars.showSnackbar(result.message)
            } catch (_: Exception) {
                val failed = credential.copy(
                    verificationStatus = "LOCAL_SAVE_ERROR",
                    lastVerifiedAt = System.currentTimeMillis(),
                    lastMessage = "The API response was received, but verification details could not be saved locally."
                )
                val updated = credentials.map { if (it.id == credential.id) failed else it }
                credentials = updated
                if (showMessage) snackbars.showSnackbar("Could not save verification details in the encrypted vault.")
            } finally {
                verifyingIds = verifyingIds - credential.id
            }
        }
    }

    fun addCredential(provider: Provider, label: String, secret: String) {
        val newCredential = Credential(
            id = UUID.randomUUID().toString(),
            provider = provider,
            label = label.trim(),
            secret = secret.trim(),
            createdAt = System.currentTimeMillis(),
            verificationStatus = "VERIFYING"
        )
        scope.launch {
            try {
                val updated = credentials + newCredential
                withContext(Dispatchers.IO) { store.save(updated) }
                credentials = updated
                snackbars.showSnackbar("Saved securely. Checking the provider now…")
                verifyCredential(newCredential, showMessage = true)
            } catch (_: Exception) {
                snackbars.showSnackbar("Could not save the credential. Existing vault data was kept.")
            }
        }
    }

    fun removeCredential(credential: Credential) {
        scope.launch {
            try {
                val updated = credentials.filterNot { it.id == credential.id }
                withContext(Dispatchers.IO) { store.save(updated) }
                credentials = updated
                snackbars.showSnackbar("Removed from this device. The provider token was not revoked.")
            } catch (_: Exception) {
                snackbars.showSnackbar("Could not update the vault.")
            }
        }
    }

    fun copyCredential(credential: Credential) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("KEYDOCK credential", credential.secret)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras?.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
        clipboard.setPrimaryClip(clip)
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                val copied = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                if (copied == credential.secret) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("KEYDOCK", ""))
                }
            } catch (_: Exception) {
                // Clipboard clearing is best-effort; Android may restrict background clipboard access.
            }
        }, 45_000L)
        scope.launch { snackbars.showSnackbar("Copied. Clipboard clearing is best-effort after 45 seconds.") }
    }

    Scaffold(
        containerColor = Ink,
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text("KEYDOCK", fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(current.title, color = Muted, fontSize = 11.sp)
                    }
                },
                actions = {
                    IconButton(onClick = { current = AppScreen.VAULT }) {
                        Icon(Icons.Outlined.Key, contentDescription = "Token Vault", tint = Blue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0D1523), contentColor = Blue) {
                val navItems = listOf(
                    Triple(AppScreen.DASHBOARD, "Home", Icons.Outlined.Home),
                    Triple(AppScreen.EXPLORER, "Explorer", Icons.Outlined.Layers),
                    Triple(AppScreen.VAULT, "Vault", Icons.Outlined.Key),
                    Triple(AppScreen.ACTIVITY, "Activity", Icons.Outlined.History),
                    Triple(AppScreen.MORE, "More", Icons.Outlined.MoreHoriz)
                )
                navItems.forEach { (screen, label, icon) ->
                    NavigationBarItem(
                        selected = current == screen || (current == AppScreen.SETTINGS && screen == AppScreen.MORE),
                        onClick = { current = screen },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 10.sp) }
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbars) }
    ) { padding ->
        when (current) {
            AppScreen.DASHBOARD -> DashboardScreen(
                credentials = credentials,
                isLoading = isLoading,
                loadError = loadError,
                onNavigate = { current = it },
                onAdd = { showAddDialog = true },
                modifier = Modifier.padding(padding)
            )
            AppScreen.CONNECTIONS -> ConnectionsScreen(
                credentials = credentials,
                onAdd = { showAddDialog = true },
                onOpenVault = { current = AppScreen.VAULT },
                onVerify = ::verifyCredential,
                verifyingIds = verifyingIds,
                modifier = Modifier.padding(padding)
            )
            AppScreen.VAULT -> VaultScreen(
                credentials = credentials,
                onAdd = { showAddDialog = true },
                onCopy = ::copyCredential,
                onDelete = { deleteTarget = it },
                onVerify = ::verifyCredential,
                verifyingIds = verifyingIds,
                modifier = Modifier.padding(padding)
            )
            AppScreen.EXPLORER -> ExplorerScreen(credentials, Modifier.padding(padding), onRequestCompleted = { entry -> activityEntries = (listOf(entry) + activityEntries).take(100) })
            AppScreen.API_LAB -> ApiLabScreen(credentials, Modifier.padding(padding), onRequestCompleted = { entry -> activityEntries = (listOf(entry) + activityEntries).take(100) })
            AppScreen.ACTIVITY -> ActivityScreen(activityEntries, Modifier.padding(padding))
            AppScreen.ANALYTICS -> AnalyticsScreen(credentials, activityEntries, Modifier.padding(padding))
            AppScreen.SETTINGS -> SettingsScreen(Modifier.padding(padding))
            AppScreen.MORE -> MoreScreen(onNavigate = { current = it }, modifier = Modifier.padding(padding))
        }
    }

    if (showAddDialog) {
        AddCredentialDialog(
            onDismiss = { showAddDialog = false },
            onSave = { provider, label, secret ->
                addCredential(provider, label, secret)
                showAddDialog = false
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Remove saved credential?") },
            text = { Text("This removes the encrypted copy from KEYDOCK on this device. It does not revoke or delete the credential at ${target.provider.displayName}.") },
            confirmButton = {
                TextButton(onClick = { removeCredential(target); deleteTarget = null }) {
                    Text("Remove", color = Color(0xFFFF9292))
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
            containerColor = Panel
        )
    }
}

@Composable
private fun DashboardScreen(
    credentials: List<Credential>,
    isLoading: Boolean,
    loadError: String?,
    onNavigate: (AppScreen) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val githubCount = credentials.count { it.provider == Provider.GITHUB }
    val renderCount = credentials.count { it.provider == Provider.RENDER }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(
                Brush.linearGradient(listOf(Color(0xFF1B3558), Color(0xFF111D31), Color(0xFF101725)))
            ).padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color(0xFF28466D), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Outlined.Key, null, tint = Blue, modifier = Modifier.padding(10.dp).size(22.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("PERSONAL CONTROL CENTER", color = Color(0xFFB9CDE8), fontSize = 10.sp, letterSpacing = 1.4.sp)
                }
                Text("Everything connected.", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("Manage credentials and explore your developer platforms from one secure place.", color = Color(0xFFB3C3D8), fontSize = 13.sp)
                Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Ink)) {
                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add credential", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (loadError != null) {
            InfoBanner(loadError, isWarning = true)
        }

        SectionHeading("Vault overview", "Encrypted credentials stored on this device")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Saved credentials", if (isLoading) "—" else credentials.size.toString(), Icons.Outlined.Key, Modifier.weight(1f))
            StatCard("Providers", if (credentials.isEmpty()) "0 / 2" else "${listOfNotNull(if (githubCount > 0) "GitHub" else null, if (renderCount > 0) "Render" else null).size} / 2", Icons.Outlined.Cloud, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProviderMiniCard("GitHub", githubCount, "Saved keys", Icons.Outlined.Code, Modifier.weight(1f)) { onNavigate(AppScreen.CONNECTIONS) }
            ProviderMiniCard("Render", renderCount, "Saved keys", Icons.Outlined.Cloud, Modifier.weight(1f)) { onNavigate(AppScreen.CONNECTIONS) }
        }
        SectionHeading("Quick access", "Jump straight to a workspace")
        ActionRow(Icons.Outlined.Code, "GitHub Explorer", "Repositories, activity and account data", Blue) { onNavigate(AppScreen.EXPLORER) }
        ActionRow(Icons.Outlined.Cloud, "Render Explorer", "Services, deploys and infrastructure", Mint) { onNavigate(AppScreen.EXPLORER) }
        ActionRow(Icons.Outlined.DeveloperMode, "API Lab", "Custom requests and JSON responses", Color(0xFFB6A6FF)) { onNavigate(AppScreen.API_LAB) }
        ActionRow(Icons.Outlined.Security, "Token Vault", "Review, copy or remove saved keys", Blue) { onNavigate(AppScreen.VAULT) }
        val verifiedCount = credentials.count { it.verificationStatus.startsWith("VERIFIED") }
        StatCard("Verified credentials", verifiedCount.toString(), Icons.Outlined.CheckCircle, Modifier.fillMaxWidth())
        InfoBanner("Credentials are stored locally in an AES-GCM encrypted file protected by Android Keystore. Verification calls only official provider HTTPS APIs.")
    }
}

@Composable
private fun ConnectionsScreen(
    credentials: List<Credential>,
    onAdd: () -> Unit,
    onOpenVault: () -> Unit,
    onVerify: (Credential, Boolean) -> Unit,
    verifyingIds: Set<String>,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PageIntro("Connections", "Connect multiple accounts and verify each credential against its provider.")
        ProviderConnectionCard("GitHub", "Source code, repositories, issues, actions and account resources.", Icons.Outlined.Code, credentials.count { it.provider == Provider.GITHUB }, credentials.count { it.provider == Provider.GITHUB && it.verificationStatus.startsWith("VERIFIED") })
        ProviderConnectionCard("Render", "Services, deployments, databases, logs and workspace resources.", Icons.Outlined.Cloud, credentials.count { it.provider == Provider.RENDER }, credentials.count { it.provider == Provider.RENDER && it.verificationStatus.startsWith("VERIFIED") })
        credentials.forEach { credential ->
            CredentialSummaryRow(credential, credential.id in verifyingIds) { onVerify(credential, true) }
        }
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Add new connection")
        }
        OutlinedButton(onClick = onOpenVault, modifier = Modifier.fillMaxWidth()) { Text("Manage all credentials") }
        InfoBanner("Verification uses read-only HTTPS requests to official provider APIs. Render keys are workspace-scoped; missing resource groups indicate permission limits, not missing account data.")
    }
}

@Composable
private fun VaultScreen(
    credentials: List<Credential>,
    onAdd: () -> Unit,
    onCopy: (Credential) -> Unit,
    onDelete: (Credential) -> Unit,
    onVerify: (Credential, Boolean) -> Unit,
    verifyingIds: Set<String>,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageIntro("Token Vault", "Your saved credentials. Secrets are hidden by default.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallCount("GitHub", credentials.count { it.provider == Provider.GITHUB })
            SmallCount("Render", credentials.count { it.provider == Provider.RENDER })
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onAdd) { Icon(Icons.Outlined.Add, "Add credential", tint = Blue) }
        }
        if (credentials.isEmpty()) {
            EmptyDataScreen(
                icon = Icons.Outlined.Lock,
                title = "Your vault is empty",
                body = "Add a GitHub token or Render API key. It will be encrypted before it is saved on this device."
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(credentials, key = { it.id }) { credential ->
                    CredentialCard(credential, isVerifying = credential.id in verifyingIds, onVerify = { onVerify(credential, true) }, onCopy = { onCopy(credential) }, onDelete = { onDelete(credential) })
                }
            }
        }
    }
}

@Composable
private fun CountLine(label: String?, count: Int?) {
    if (label != null && count != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Muted, fontSize = 11.sp)
            Text(count.toString(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StatusPill(status: String) {
    val color = when {
        status.startsWith("VERIFIED") -> Mint
        status == "VERIFYING" -> Blue
        status == "NOT_VERIFIED" -> Color(0xFFFFC875)
        else -> Color(0xFFFF9292)
    }
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, color.copy(alpha = 0.4f))) {
        Text(status.replace('_', ' '), color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
    }
}

@Composable
private fun ActivityScreen(entries: List<String>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageIntro("Activity", "Recent token checks and API requests. Secrets and authorization headers are never recorded.")
        if (entries.isEmpty()) {
            EmptyDataScreen(Icons.Outlined.History, "No activity yet", "When you verify a credential or run an API request, the outcome will appear here.")
        } else {
            entries.forEach { entry ->
                Card(colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Line)) {
                    Text(entry, Modifier.fillMaxWidth().padding(13.dp), fontSize = 11.sp, color = Muted)
                }
            }
        }
    }
}

@Composable
private fun AnalyticsScreen(credentials: List<Credential>, activityEntries: List<String>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PageIntro("Analytics", "Usage and performance reports based on actual API activity.")
        StatCard("Saved credentials", credentials.size.toString(), Icons.Outlined.Key, Modifier.fillMaxWidth())
        StatCard("Recorded API requests", activityEntries.size.toString(), Icons.Outlined.Assessment, Modifier.fillMaxWidth())
        val successfulRequests = activityEntries.count { "HTTP 2" in it }
        FeatureCard("Recent request outcomes", "$successfulRequests successful HTTP 2xx request(s) in the current app session. Failed calls are listed separately in Activity.", Icons.Outlined.Assessment, "SESSION DATA")
        FeatureCard("Provider resources", "Repository, project, service and database totals are shown in their live Explorer results. This page does not invent totals.", Icons.Outlined.Layers, "LIVE DATA")
        InfoBanner("Request analytics shown here are limited to the current app session. No provider usage or billing totals are inferred.")
    }
}

@Composable
private fun MoreScreen(onNavigate: (AppScreen) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PageIntro("More", "Additional tools and application controls.")
        ActionRow(Icons.Outlined.Code, "Connections", "Provider accounts and keys", Blue) { onNavigate(AppScreen.CONNECTIONS) }
        ActionRow(Icons.Outlined.DeveloperMode, "API Lab", "Custom requests and JSON", Color(0xFFB6A6FF)) { onNavigate(AppScreen.API_LAB) }
        ActionRow(Icons.Outlined.History, "Activity", "Request and credential history", Mint) { onNavigate(AppScreen.ACTIVITY) }
        ActionRow(Icons.Outlined.Assessment, "Analytics", "Usage and performance reports", Blue) { onNavigate(AppScreen.ANALYTICS) }
        ActionRow(Icons.Outlined.Settings, "Settings", "Security, storage and preferences", Muted) { onNavigate(AppScreen.SETTINGS) }
    }
}

@Composable
private fun SettingsScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageIntro("Settings", "Application preferences and local security information.")
        FeatureCard("Vault security", "Credentials are encrypted using AES-GCM. The encryption key is held by Android Keystore.", Icons.Outlined.Lock, "LOCAL")
        FeatureCard("Network privacy", "No KEYDOCK backend is required. Provider requests will go directly to official HTTPS APIs.", Icons.Outlined.Security, "LOCAL-FIRST")
        FeatureCard("Clipboard", "Copied credentials are cleared on a best-effort basis after 45 seconds.", Icons.Outlined.ContentCopy, "BEST-EFFORT")
        FeatureCard("Compatibility", "Minimum Android version: 8.1 (API 27).", Icons.Outlined.CheckCircle, "ANDROID")
        FeatureCard("Build", "KEYDOCK 0.8.0 · Phase 8 release candidate", Icons.Outlined.Dashboard, "SOURCE BUILD")
        InfoBanner("Removing a credential from KEYDOCK does not revoke it at GitHub or Render. Provider revocation must be a separate, clearly confirmed action in a later phase.")
    }
}

@Composable
fun EmptyDataScreen(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(color = PanelSoft, shape = CircleShape) {
            Icon(icon, null, tint = Blue, modifier = Modifier.padding(18.dp).size(34.dp))
        }
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(body, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun CredentialCard(credential: Credential, isVerifying: Boolean, onVerify: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = PanelSoft, shape = RoundedCornerShape(10.dp)) {
                    Icon(if (credential.provider == Provider.GITHUB) Icons.Outlined.Code else Icons.Outlined.Cloud, null, tint = Blue, modifier = Modifier.padding(9.dp).size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(credential.label, fontWeight = FontWeight.SemiBold)
                    Text(credential.provider.displayName, color = Muted, fontSize = 11.sp)
                }
                StatusPill(if (isVerifying) "VERIFYING" else credential.verificationStatus)
            }
            Text("••••••••••••${credential.secret.takeLast(4)}", color = Muted, fontSize = 12.sp, letterSpacing = 1.sp)
            if (credential.accountName != null) Text(credential.accountName, color = Color(0xFFEAF0F8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (credential.accountLogin != null) Text(credential.accountLogin, color = Blue, fontSize = 11.sp)
            if (credential.accountDetails != null) Text(credential.accountDetails, color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
            if (credential.accountId != null) Text("Account / resource ID: ${credential.accountId}", color = Muted, fontSize = 10.sp)
            if (credential.lastVerifiedAt != null) {
                val verifiedAt = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(credential.lastVerifiedAt))
                Text("Last verified: $verifiedAt", color = Muted, fontSize = 10.sp)
            }
            CountLine(credential.primaryLabel, credential.primaryCount)
            CountLine(credential.secondaryLabel, credential.secondaryCount)
            CountLine(credential.tertiaryLabel, credential.tertiaryCount)
            if (credential.lastMessage != null) Text(credential.lastMessage, color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onVerify, enabled = !isVerifying) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp)); Text(if (isVerifying) "Checking" else "Verify")
                }
                TextButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp)); Text("Copy")
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFFF9292), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp)); Text("Remove", color = Color(0xFFFF9292))
                }
            }
        }
    }
}

@Composable
private fun AddCredentialDialog(onDismiss: () -> Unit, onSave: (Provider, String, String) -> Unit) {
    var provider by remember { mutableStateOf(Provider.GITHUB) }
    var label by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add credential") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Choose provider", color = Muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = provider == Provider.GITHUB, onClick = { provider = Provider.GITHUB }, label = { Text("GitHub") }, leadingIcon = { Icon(Icons.Outlined.Code, null, modifier = Modifier.size(16.dp)) })
                    FilterChip(selected = provider == Provider.RENDER, onClick = { provider = Provider.RENDER }, label = { Text("Render") }, leadingIcon = { Icon(Icons.Outlined.Cloud, null, modifier = Modifier.size(16.dp)) })
                }
                OutlinedTextField(value = label, onValueChange = { label = it; error = null }, label = { Text("Credential name") }, placeholder = { Text("e.g. Main account") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it; error = null },
                    label = { Text(if (provider == Provider.GITHUB) "GitHub token" else "Render API key") },
                    placeholder = { Text("Paste credential") },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = "Toggle secret visibility")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, color = Color(0xFFFF9292), fontSize = 11.sp)
                Text("Saved encrypted on this device, then checked with the selected provider using read-only HTTPS requests. Never paste a token you do not own.", color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    label.isBlank() -> error = "Enter a name for this credential."
                    secret.isBlank() -> error = "Paste a token or API key."
                    else -> onSave(provider, label, secret)
                }
            }) { Text("Save & verify") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = Panel
    )
}

@Composable
private fun CredentialSummaryRow(credential: Credential, isVerifying: Boolean, onVerify: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Line)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (credential.provider == Provider.GITHUB) Icons.Outlined.Code else Icons.Outlined.Cloud, null, tint = Blue)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(credential.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(credential.accountLogin ?: credential.accountName ?: credential.provider.displayName, color = Muted, fontSize = 10.sp)
            }
            StatusPill(if (isVerifying) "VERIFYING" else credential.verificationStatus)
            IconButton(onClick = onVerify, enabled = !isVerifying) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Verify ${credential.label}", tint = Blue)
            }
        }
    }
}

@Composable
private fun ProviderConnectionCard(name: String, description: String, icon: ImageVector, count: Int, verifiedCount: Int) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Line)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Blue, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.weight(1f))
                Text("$count saved", color = Muted, fontSize = 11.sp)
            }
            Text(description, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            Text(if (count > 0) "$verifiedCount of $count credentials verified" else "Not connected yet", color = if (verifiedCount > 0) Mint else Color(0xFFFFC875), fontSize = 11.sp)
        }
    }
}

@Composable
private fun ProviderMiniCard(name: String, count: Int, label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Line)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, null, tint = Blue, modifier = Modifier.size(22.dp))
            Text(name, fontWeight = FontWeight.SemiBold)
            Text(count.toString(), fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text(label, color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, null, tint = Blue, modifier = Modifier.size(21.dp))
            Text(value, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Text(title, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String, accent: Color, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Line)) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = PanelSoft, shape = RoundedCornerShape(11.dp)) { Icon(icon, null, tint = accent, modifier = Modifier.padding(10.dp).size(21.dp)) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(subtitle, color = Muted, fontSize = 10.sp)
            }
            Icon(Icons.Outlined.ArrowForward, null, tint = Muted, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun FeatureCard(title: String, description: String, icon: ImageVector, tag: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), border = BorderStroke(1.dp, Line)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = PanelSoft, shape = RoundedCornerShape(11.dp)) { Icon(icon, null, tint = Blue, modifier = Modifier.padding(10.dp).size(22.dp)) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(description, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                Text(tag, color = Blue, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            }
        }
    }
}

@Composable
fun PageIntro(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(subtitle, color = Muted, fontSize = 11.sp)
    }
}

@Composable
fun InfoBanner(text: String, isWarning: Boolean = false) {
    Surface(color = if (isWarning) Color(0xFF342619) else Color(0xFF13263A), shape = RoundedCornerShape(13.dp), border = BorderStroke(1.dp, if (isWarning) Color(0xFF71502D) else Color(0xFF254362))) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(if (isWarning) Icons.Outlined.Security else Icons.Outlined.Lock, null, tint = if (isWarning) Color(0xFFFFC875) else Blue, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(9.dp))
            Text(text, color = Color(0xFFB9C9DB), fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun SmallCount(label: String, count: Int) {
    Surface(color = PanelSoft, shape = RoundedCornerShape(50)) {
        Text("$label  $count", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), fontSize = 11.sp, color = Muted)
    }
}
