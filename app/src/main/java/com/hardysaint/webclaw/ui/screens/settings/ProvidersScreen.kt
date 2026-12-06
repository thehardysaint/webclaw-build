package com.hardysaint.webclaw.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.domain.model.ExternalPlatform
import com.hardysaint.webclaw.domain.model.ProviderId
import com.hardysaint.webclaw.domain.model.ProviderInfo
import com.hardysaint.webclaw.domain.model.ProviderStatus
import com.hardysaint.webclaw.domain.model.ServiceCredentials
import com.hardysaint.webclaw.ui.components.providerAccentColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvidersScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val providers by viewModel.providerInfos.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val testStates by viewModel.testStates.collectAsStateWithLifecycle()
    val userCreds by viewModel.userCredentials.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var configuringProvider by remember { mutableStateOf<ProviderId?>(null) }
    var showFrontendDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Sources & Sign-In") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val anyTesting = testStates.values.any { it is ProviderTestState.Testing }
                    TextButton(
                        onClick = viewModel::testAllActiveProviders,
                        enabled = !anyTesting
                    ) {
                        Icon(
                            Icons.Outlined.NetworkCheck,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (anyTesting) "Testing…" else "Test all")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "intro_banner") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f))
                        .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.LockOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "No registration required · Sign-in optional",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "11 sources work immediately with zero account (Wikimedia, NASA, Archive, Openverse, Cleveland Art, YouTube RSS, Dailymotion, PeerTube, Bluesky, Mastodon, Lemmy). Optional API keys, Bluesky App Password sign-in, and custom server hosts are saved strictly on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(providers, key = { it.id.id }) { info ->
                ProviderCard(
                    info = info,
                    enabled = info.id in prefs.enabledProviders && info.status != ProviderStatus.REQUIRES_API_KEY,
                    testState = testStates[info.id],
                    onToggle = { enabled -> viewModel.setProviderEnabled(info.id, enabled) },
                    onTest = { viewModel.testProvider(info.id) },
                    onConfigure = if (info.id.supportsOptionalAuth) {
                        { configuringProvider = info.id }
                    } else null,
                    onOpenDocs = { ExternalActions.openExternalUrl(context, info.id.apiDocsUrl) }
                )
            }

            item(key = "custom_frontends") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("External Clients & Custom Frontends", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "Direct launch shortcuts for YouTube, TikTok, X (Twitter), and Reddit open the official app or website without requiring a WebClaw account. Optionally override their base HTTPS URL with a self-hosted or alternative frontend.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val activeCount = listOf(
                        userCreds.customYouTubeFrontend,
                        userCreds.customXFrontend,
                        userCreds.customRedditFrontend,
                        userCreds.customTikTokFrontend
                    ).count { ExternalPlatform.normalizeCustomBase(it) != null }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { showFrontendDialog = true }) {
                            Text(if (activeCount > 0) "Edit frontends ($activeCount set)" else "Set custom URLs")
                        }
                        if (userCreds != ServiceCredentials()) {
                            TextButton(onClick = viewModel::clearAllCredentials) {
                                Text("Clear all saved")
                            }
                        }
                    }
                }
            }

            item(key = "key_note") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Privacy & Credential Storage", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        text = "Optional keys and revocable app passwords stay inside local Android app storage and are sent only to their matching official API over HTTPS. Never enter your primary account password — for Bluesky, generate a revocable App Password.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    configuringProvider?.let { providerId ->
        ProviderConfigDialog(
            providerId = providerId,
            current = userCreds,
            onDismiss = { configuringProvider = null },
            onSave = { updated, autoEnable, msg ->
                viewModel.updateCredentials(
                    autoEnableProvider = autoEnable,
                    message = msg
                ) { updated }
                configuringProvider = null
            }
        )
    }

    if (showFrontendDialog) {
        CustomFrontendsDialog(
            current = userCreds,
            onDismiss = { showFrontendDialog = false },
            onSave = { updated ->
                viewModel.updateCredentials(message = "Updated external frontend URLs") { updated }
                showFrontendDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderCard(
    info: ProviderInfo,
    enabled: Boolean,
    testState: ProviderTestState?,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onConfigure: (() -> Unit)?,
    onOpenDocs: () -> Unit
) {
    val needsKey = info.status == ProviderStatus.REQUIRES_API_KEY
    val statusBg = when (info.status) {
        ProviderStatus.AVAILABLE -> MaterialTheme.colorScheme.primaryContainer
        ProviderStatus.REQUIRES_API_KEY -> MaterialTheme.colorScheme.tertiaryContainer
        ProviderStatus.DISABLED -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val statusFg = when (info.status) {
        ProviderStatus.AVAILABLE -> MaterialTheme.colorScheme.onPrimaryContainer
        ProviderStatus.REQUIRES_API_KEY -> MaterialTheme.colorScheme.onTertiaryContainer
        ProviderStatus.DISABLED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(providerAccentColor(info.id))
                    )
                    Text(info.id.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                        Text(
                            text = info.authModeBadge ?: info.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Text(
                            text = info.id.categoryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    info.licenseSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                enabled = !needsKey,
                onCheckedChange = onToggle
            )
        }

        Text(
            info.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        info.playbackNote?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            info.supportedMediaTypes.forEach { type ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = type.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!needsKey) {
                OutlinedButton(
                    onClick = onTest,
                    enabled = testState !is ProviderTestState.Testing,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    if (testState is ProviderTestState.Testing) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Test", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (onConfigure != null) {
                val configLabel = when {
                    info.id == ProviderId.BLUESKY -> "Sign in / Config"
                    info.id == ProviderId.MASTODON || info.id == ProviderId.LEMMY -> "Instance"
                    info.id == ProviderId.YOUTUBE -> "Channels / Key"
                    needsKey -> "Add API key"
                    else -> "Edit key"
                }
                OutlinedButton(
                    onClick = onConfigure,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        if (info.id == ProviderId.MASTODON || info.id == ProviderId.LEMMY) Icons.Outlined.Tune else Icons.Outlined.Key,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(configLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
            OutlinedButton(
                onClick = onOpenDocs,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (needsKey) "Get key" else "Docs", style = MaterialTheme.typography.labelMedium)
            }
        }

        when (testState) {
            is ProviderTestState.Success -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                val latencySuffix = if (testState.latencyMs > 0L) " in ${testState.latencyMs} ms" else ""
                Text(
                    "Connected$latencySuffix — received ${testState.sampleCount} sample items.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            is ProviderTestState.Failure -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    testState.reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun ProviderConfigDialog(
    providerId: ProviderId,
    current: ServiceCredentials,
    onDismiss: () -> Unit,
    onSave: (ServiceCredentials, ProviderId?, String) -> Unit
) {
    var primaryField by remember(providerId, current) {
        mutableStateOf(
            when (providerId) {
                ProviderId.UNSPLASH -> current.unsplashAccessKey
                ProviderId.PIXABAY -> current.pixabayApiKey
                ProviderId.GIPHY -> current.giphyApiKey
                ProviderId.YOUTUBE -> current.youtubeApiKey
                ProviderId.BLUESKY -> current.blueskyIdentifier
                ProviderId.MASTODON -> current.mastodonInstance
                ProviderId.LEMMY -> current.lemmyInstance
                else -> ""
            }
        )
    }
    var secondaryField by remember(providerId, current) {
        mutableStateOf(
            when (providerId) {
                ProviderId.YOUTUBE -> current.youtubeChannelIds
                ProviderId.BLUESKY -> current.blueskyAppPassword
                ProviderId.MASTODON -> current.mastodonAccessToken
                else -> ""
            }
        )
    }
    var revealSecret by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure ${providerId.shortName}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (providerId) {
                    ProviderId.BLUESKY -> {
                        Text(
                            "Public Bluesky feeds work without sign-in. Optionally sign in with your handle and a revocable App Password (Settings → Privacy & security → App passwords) to enable full global keyword search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = primaryField,
                            onValueChange = { primaryField = it },
                            label = { Text("Handle or email (optional)") },
                            placeholder = { Text("name.bsky.social") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = secondaryField,
                            onValueChange = { secondaryField = it },
                            label = { Text("App Password (optional)") },
                            placeholder = { Text("xxxx-xxxx-xxxx-xxxx") },
                            singleLine = true,
                            visualTransformation = if (revealSecret) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { revealSecret = !revealSecret }) {
                                    Icon(
                                        if (revealSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ProviderId.YOUTUBE -> {
                        Text(
                            "YouTube public Atom channel feeds work with zero API key. Add custom UC… channel IDs (comma-separated) or an optional YouTube Data API v3 key for global search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = secondaryField,
                            onValueChange = { secondaryField = it },
                            label = { Text("Extra Channel IDs (UC…)") },
                            placeholder = { Text("UCBJycsmduvYEL83R_U4JriQ") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = primaryField,
                            onValueChange = { primaryField = it },
                            label = { Text("YouTube Data API v3 key (optional)") },
                            singleLine = true,
                            visualTransformation = if (revealSecret) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { revealSecret = !revealSecret }) {
                                    Icon(
                                        if (revealSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ProviderId.MASTODON -> {
                        Text(
                            "Choose any public Mastodon HTTPS server (default: mastodon.social). An access token is optional and only needed if your server disables public preview.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = primaryField,
                            onValueChange = { primaryField = it },
                            label = { Text("Mastodon server host") },
                            placeholder = { Text("mastodon.social") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = secondaryField,
                            onValueChange = { secondaryField = it },
                            label = { Text("Bearer access token (optional)") },
                            singleLine = true,
                            visualTransformation = if (revealSecret) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { revealSecret = !revealSecret }) {
                                    Icon(
                                        if (revealSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ProviderId.LEMMY -> {
                        Text(
                            "Browse any public Lemmy community server with zero login (default: lemmy.world, e.g. lemmy.ml or sh.itjust.works).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = primaryField,
                            onValueChange = { primaryField = it },
                            label = { Text("Lemmy server host") },
                            placeholder = { Text("lemmy.world") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> {
                        Text(
                            "Paste your free ${providerId.displayName} API key below to enable live results right inside WebClaw without rebuilding the app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = primaryField,
                            onValueChange = { primaryField = it },
                            label = { Text("${providerId.shortName} API key") },
                            singleLine = true,
                            visualTransformation = if (revealSecret) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { revealSecret = !revealSecret }) {
                                    Icon(
                                        if (revealSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    val cleared = when (providerId) {
                        ProviderId.UNSPLASH -> current.copy(unsplashAccessKey = "")
                        ProviderId.PIXABAY -> current.copy(pixabayApiKey = "")
                        ProviderId.GIPHY -> current.copy(giphyApiKey = "")
                        ProviderId.YOUTUBE -> current.copy(youtubeApiKey = "", youtubeChannelIds = "")
                        ProviderId.BLUESKY -> current.copy(blueskyIdentifier = "", blueskyAppPassword = "")
                        ProviderId.MASTODON -> current.copy(mastodonInstance = ServiceCredentials.DEFAULT_MASTODON_INSTANCE, mastodonAccessToken = "")
                        ProviderId.LEMMY -> current.copy(lemmyInstance = ServiceCredentials.DEFAULT_LEMMY_INSTANCE)
                        else -> current
                    }
                    onSave(cleared, null, "Reset ${providerId.shortName} settings")
                }) {
                    Text(if (providerId == ProviderId.BLUESKY) "Sign out" else "Reset")
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
        confirmButton = {
            Button(onClick = {
                val clean1 = primaryField.trim()
                val clean2 = secondaryField.trim()
                val updated = when (providerId) {
                    ProviderId.UNSPLASH -> current.copy(unsplashAccessKey = clean1)
                    ProviderId.PIXABAY -> current.copy(pixabayApiKey = clean1)
                    ProviderId.GIPHY -> current.copy(giphyApiKey = clean1)
                    ProviderId.YOUTUBE -> current.copy(youtubeApiKey = clean1, youtubeChannelIds = clean2)
                    ProviderId.BLUESKY -> current.copy(blueskyIdentifier = clean1, blueskyAppPassword = clean2)
                    ProviderId.MASTODON -> current.copy(
                        mastodonInstance = ServiceCredentials.normalizeHost(clean1, ServiceCredentials.DEFAULT_MASTODON_INSTANCE),
                        mastodonAccessToken = clean2
                    )
                    ProviderId.LEMMY -> current.copy(
                        lemmyInstance = ServiceCredentials.normalizeHost(clean1, ServiceCredentials.DEFAULT_LEMMY_INSTANCE)
                    )
                    else -> current
                }
                val autoEnable = if (providerId.requiresApiKey && clean1.isNotBlank()) providerId else null
                onSave(updated, autoEnable, "Saved ${providerId.shortName} settings locally")
            }) {
                Text("Save")
            }
        }
    )
}

@Composable
private fun CustomFrontendsDialog(
    current: ServiceCredentials,
    onDismiss: () -> Unit,
    onSave: (ServiceCredentials) -> Unit
) {
    var yt by remember(current) { mutableStateOf(current.customYouTubeFrontend) }
    var xUrl by remember(current) { mutableStateOf(current.customXFrontend) }
    var reddit by remember(current) { mutableStateOf(current.customRedditFrontend) }
    var tiktok by remember(current) { mutableStateOf(current.customTikTokFrontend) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Frontend URLs") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Leave blank to open the official app/site. Only valid https:// base URLs are applied.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = yt,
                    onValueChange = { yt = it },
                    label = { Text("YouTube base URL (optional)") },
                    placeholder = { Text("https://www.youtube.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = xUrl,
                    onValueChange = { xUrl = it },
                    label = { Text("X / Twitter base URL (optional)") },
                    placeholder = { Text("https://x.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reddit,
                    onValueChange = { reddit = it },
                    label = { Text("Reddit base URL (optional)") },
                    placeholder = { Text("https://www.reddit.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tiktok,
                    onValueChange = { tiktok = it },
                    label = { Text("TikTok base URL (optional)") },
                    placeholder = { Text("https://www.tiktok.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(onClick = {
                onSave(
                    current.copy(
                        customYouTubeFrontend = ExternalPlatform.normalizeCustomBase(yt).orEmpty(),
                        customXFrontend = ExternalPlatform.normalizeCustomBase(xUrl).orEmpty(),
                        customRedditFrontend = ExternalPlatform.normalizeCustomBase(reddit).orEmpty(),
                        customTikTokFrontend = ExternalPlatform.normalizeCustomBase(tiktok).orEmpty()
                    )
                )
            }) {
                Text("Save")
            }
        }
    )
}
