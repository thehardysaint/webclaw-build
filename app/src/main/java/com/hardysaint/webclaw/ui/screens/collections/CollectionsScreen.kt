package com.hardysaint.webclaw.ui.screens.collections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.hardysaint.webclaw.domain.model.MediaCollection
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.ui.components.BrandHeader
import com.hardysaint.webclaw.ui.components.EmptyState
import com.hardysaint.webclaw.ui.components.MediaResultsGrid

@Composable
fun CollectionsScreen(
    savedIds: Set<String>,
    gridColumns: Int,
    onOpenMedia: (MediaItem) -> Unit,
    onToggleSaved: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val selectedId by viewModel.selectedCollectionId.collectAsStateWithLifecycle()
    val selectedItems by viewModel.selectedItems.collectAsStateWithLifecycle()
    val selectedCollection = collections.firstOrNull { it.id == selectedId }
    var showCreate by remember { mutableStateOf(false) }
    var editCollection by remember { mutableStateOf<MediaCollection?>(null) }
    var deleteCollection by remember { mutableStateOf<MediaCollection?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        if (selectedCollection != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 18.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = viewModel::closeCollection) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Back to collections")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(selectedCollection.name, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Text(
                        "${selectedCollection.mediaCount} saved ${if (selectedCollection.mediaCount == 1) "item" else "items"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { editCollection = selectedCollection }) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Rename collection")
                }
            }
            selectedCollection.description?.takeIf(String::isNotBlank)?.let { description ->
                Text(
                    description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                )
            }
            if (selectedItems.isEmpty()) {
                EmptyState(
                    title = "This collection is ready",
                    message = "Open any media item and choose Add to collection to keep it here.",
                    modifier = Modifier.weight(1f),
                )
            } else {
                MediaResultsGrid(
                    items = selectedItems,
                    savedIds = savedIds,
                    columns = gridColumns,
                    onOpen = onOpenMedia,
                    onToggleSaved = onToggleSaved,
                    onRemoveFromCollection = { viewModel.removeItem(selectedCollection.id, it) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandHeader(
                    title = "Collections",
                    subtitle = "YOUR HAND-PICKED CORNERS",
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { showCreate = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("New")
                }
            }
            Text(
                "Organize links to public media. WebClaw saves references and metadata—not a duplicate of the file.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
            if (collections.isEmpty()) {
                EmptyState(
                    title = "Make a collection",
                    message = "Create a place for images and videos you want to find again.",
                    actionLabel = "Create collection",
                    onAction = { showCreate = true },
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(collections, key = MediaCollection::id) { collection ->
                        CollectionRow(
                            collection = collection,
                            onOpen = { viewModel.openCollection(collection) },
                            onRename = { editCollection = collection },
                            onDelete = { deleteCollection = collection },
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        CollectionEditorDialog(
            title = "New collection",
            initialName = "",
            initialDescription = "",
            onDismiss = { showCreate = false },
            onSave = { name, description ->
                viewModel.create(name, description)
                showCreate = false
            },
        )
    }
    editCollection?.let { collection ->
        CollectionEditorDialog(
            title = "Edit collection",
            initialName = collection.name,
            initialDescription = collection.description.orEmpty(),
            onDismiss = { editCollection = null },
            onSave = { name, description ->
                viewModel.rename(collection, name, description)
                editCollection = null
            },
        )
    }
    deleteCollection?.let { collection ->
        AlertDialog(
            onDismissRequest = { deleteCollection = null },
            title = { Text("Delete collection?") },
            text = { Text("“${collection.name}” will be removed. Saved media itself stays in your library.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(collection)
                    deleteCollection = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteCollection = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CollectionRow(
    collection: MediaCollection,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.CollectionsBookmark,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(collection.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    collection.description?.takeIf(String::isNotBlank) ?: "${collection.mediaCount} saved items",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Collection options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { menuExpanded = false; onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                        onClick = { menuExpanded = false; onDelete() },
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionEditorDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember(title, initialName) { mutableStateOf(initialName) }
    var description by remember(title, initialDescription) { mutableStateOf(initialDescription) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(240) },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, description) }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
