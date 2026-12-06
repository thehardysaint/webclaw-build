package com.hardysaint.webclaw.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.hardysaint.webclaw.domain.model.MediaType

@Composable
fun MediaTypeFilterRow(
    selected: MediaType?,
    onSelect: (MediaType?) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp)
) {
    val chipShape = RoundedCornerShape(20.dp)
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
    val chipBorder = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = false,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        borderWidth = 0.75.dp
    )

    LazyRow(
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "all") {
            val isSelected = selected == null
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(null) },
                label = { Text("All") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                shape = chipShape,
                colors = chipColors,
                border = if (isSelected) null else chipBorder
            )
        }
        items(MediaType.entries, key = { it.name }) { type ->
            val isSelected = selected == type
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) null else type) },
                label = { Text(type.label) },
                leadingIcon = {
                    Icon(
                        imageVector = mediaTypeIcon(type),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                shape = chipShape,
                colors = chipColors,
                border = if (isSelected) null else chipBorder
            )
        }
    }
}

private fun mediaTypeIcon(type: MediaType): ImageVector = when (type) {
    MediaType.IMAGE -> Icons.Outlined.Image
    MediaType.VIDEO -> Icons.Outlined.Videocam
    MediaType.GIF -> Icons.Outlined.Gif
    MediaType.ANIMATION -> Icons.Outlined.Animation
    MediaType.ILLUSTRATION -> Icons.Outlined.Brush
    MediaType.WALLPAPER -> Icons.Outlined.Wallpaper
    MediaType.OTHER -> Icons.Outlined.InsertDriveFile
}
