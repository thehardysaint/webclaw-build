package com.hardysaint.webclaw.ui.screens.search

import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.hardysaint.webclaw.core.util.ColorPaletteExtractor
import com.hardysaint.webclaw.core.util.ColorSwatch
import com.hardysaint.webclaw.core.util.ExternalActions
import com.hardysaint.webclaw.core.util.MediaClassifier
import com.hardysaint.webclaw.core.util.UrlValidator
import com.hardysaint.webclaw.domain.model.MediaOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VisualSearchScreen(
    onBack: () -> Unit,
    onSearchWithParameters: (query: String, orientation: MediaOrientation) -> Unit
) {
    val context = LocalContext.current
    var imageUrlInput by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var detectedInfo by remember { mutableStateOf<String?>(null) }
    var detectedOrientation by remember { mutableStateOf(MediaOrientation.ANY) }
    var keywordsInput by remember { mutableStateOf("") }
    var extractedPalette by remember { mutableStateOf<List<ColorSwatch>>(emptyList()) }

    LaunchedEffect(pickedUri) {
        val uri = pickedUri
        if (uri == null) {
            extractedPalette = emptyList()
            return@LaunchedEffect
        }
        extractedPalette = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sample = 1
                while (maxDim / sample > 128) sample *= 2
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@runCatching emptyList()
                try {
                    ColorPaletteExtractor.extractFromBitmap(bmp, maxColors = 5)
                } finally {
                    bmp.recycle()
                }
            }.getOrDefault(emptyList())
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            imageUrlInput = ""
            runCatching {
                var displayName: String? = null
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) displayName = c.getString(0)
                }
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
                val w = opts.outWidth.takeIf { it > 0 }
                val h = opts.outHeight.takeIf { it > 0 }
                detectedOrientation = MediaClassifier.orientationOf(w, h)
                detectedInfo = buildString {
                    if (displayName != null) append(displayName)
                    if (w != null && h != null) {
                        if (isNotEmpty()) append(" · ")
                        append("$w × $h (${detectedOrientation.label})")
                    }
                }.ifBlank { "Local image selected" }
                if (keywordsInput.isBlank() && !displayName.isNullOrBlank()) {
                    val guessed = displayName!!
                        .substringBeforeLast('.')
                        .replace(Regex("[_\\-]+"), " ")
                        .replace(Regex("\\b(IMG|DSC|PXL|Screenshot|\\d{4,})\\b", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (guessed.length >= 3) keywordsInput = guessed
                }
            }
        }
    }

    val safeImageUrl = UrlValidator.sanitizeHttpsUrl(imageUrlInput)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Image-Based Discovery") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Honest capability disclosure
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "WebClaw's built-in open providers (Wikimedia, NASA, Internet Archive, Openverse, Cleveland Museum of Art) do not expose pixel-matching reverse search APIs. Select a local photo to extract dimensions, orientation, and dominant color palette on-device for related keyword search, or pass a public HTTPS image URL to an external reverse-search engine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Pick from device
            OutlinedButton(
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Select image from device")
            }

            // Or paste image URL
            OutlinedTextField(
                value = imageUrlInput,
                onValueChange = {
                    imageUrlInput = it
                    if (it.isNotBlank()) {
                        pickedUri = null
                        detectedInfo = null
                        if (keywordsInput.isBlank()) {
                            val slug = it.substringBefore('?').substringAfterLast('/').substringBeforeLast('.')
                                .replace(Regex("[_\\-%20]+"), " ").trim()
                            if (slug.length in 3..48 && slug.any(Char::isLetter)) {
                                keywordsInput = slug
                            }
                        }
                    }
                },
                label = { Text("Or paste a public HTTPS image URL") },
                leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                supportingText = if (imageUrlInput.isNotBlank() && safeImageUrl == null) {
                    { Text("Enter a valid http:// or https:// image URL", color = MaterialTheme.colorScheme.error) }
                } else null
            )

            // Preview selected image
            val previewModel: Any? = pickedUri ?: safeImageUrl
            if (previewModel != null) {
                AsyncImage(
                    model = previewModel,
                    contentDescription = "Selected reference image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
                detectedInfo?.let { info ->
                    Text(
                        text = info,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (extractedPalette.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Extracted palette (tap a tone to add to keywords)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            extractedPalette.forEach { swatch ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .border(
                                            0.75.dp,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            val current = keywordsInput.trim()
                                            if (swatch.searchKeyword !in current.lowercase()) {
                                                keywordsInput = if (current.isBlank()) {
                                                    swatch.searchKeyword
                                                } else {
                                                    "$current ${swatch.searchKeyword}"
                                                }
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(Color(swatch.argb))
                                                .border(0.75.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                        )
                                        Text(
                                            text = "${swatch.label} · ${swatch.hex}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // In-app related discovery
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Find related media in WebClaw", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = keywordsInput,
                    onValueChange = { keywordsInput = it },
                    label = { Text("Subject keywords") },
                    placeholder = { Text("e.g., alpine lake sunset, gothic cathedral") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSearchWithParameters(keywordsInput.trim(), detectedOrientation) },
                    enabled = keywordsInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (detectedOrientation != MediaOrientation.ANY) {
                            "Search ${detectedOrientation.label.lowercase()} media"
                        } else {
                            "Search active providers"
                        }
                    )
                }
            }

            // External reverse image search (for public HTTPS URLs)
            if (safeImageUrl != null) {
                val encoded = URLEncoder.encode(safeImageUrl, "UTF-8")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "External reverse image search",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "Opens the selected external service in your default browser with the public image URL above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { ExternalActions.openExternalUrl(context, "https://lens.google.com/uploadbyurl?url=$encoded") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Look up on Google Lens")
                    }
                    OutlinedButton(
                        onClick = { ExternalActions.openExternalUrl(context, "https://tineye.com/search?url=$encoded") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Look up on TinEye")
                    }
                }
            }
        }
    }
}
