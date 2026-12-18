package de.notizen.app.ui.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.notizen.core.export.ExportFormat
import de.notizen.core.model.Note

@Composable
fun NotesScreen(controller: NotesController) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wideLayout = maxWidth >= 860.dp
        when {
            wideLayout -> Row(Modifier.fillMaxSize()) {
                NotesListPane(
                    controller = controller,
                    modifier = Modifier.width(340.dp).fillMaxHeight(),
                )
                VerticalDivider()
                NotesEditorPane(
                    controller = controller,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    showBack = false,
                )
            }

            controller.selected == null -> NotesListPane(
                controller = controller,
                modifier = Modifier.fillMaxSize(),
            )

            else -> NotesEditorPane(
                controller = controller,
                modifier = Modifier.fillMaxSize(),
                showBack = true,
            )
        }
    }

    controller.pendingDelete?.let { note ->
        DeleteNoteDialog(note = note, controller = controller)
    }
    if (controller.showExportDialog) {
        ExportNoteDialog(controller = controller)
    }
}

@Composable
private fun NotesListPane(controller: NotesController, modifier: Modifier) {
    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Notizen",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${controller.notes.size} lokal verschlüsselt",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (controller.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = controller.searchQuery,
                    onValueChange = controller::onSearchChange,
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (controller.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { controller.onSearchChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Suche löschen")
                            }
                        }
                    },
                    placeholder = { Text("Titel und Inhalt durchsuchen") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            when {
                controller.isLoading && controller.notes.isEmpty() -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                controller.visibleNotes.isEmpty() -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (controller.notes.isEmpty()) {
                        NotesEmptyState(
                            icon = Icons.Outlined.Description,
                            title = "Noch keine Notizen",
                            body = "Erstelle deine erste Notiz mit „Neue Notiz“.",
                        )
                    } else {
                        NotesEmptyState(
                            icon = Icons.Outlined.Search,
                            title = "Keine Treffer",
                            body = "Keine Notiz enthält „${controller.searchQuery.trim()}“.",
                        )
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(controller.visibleNotes, key = { it.id }) { note ->
                        NoteListItem(
                            note = note,
                            selected = controller.selected?.id == note.id,
                            onClick = { controller.select(note) },
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = controller::createNote,
            icon = { Icon(Icons.Outlined.Add, contentDescription = "Neue Notiz") },
            text = { Text("Neue Notiz") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
        )
    }
}

@Composable
private fun NoteListItem(
    note: Note,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = note.title.ifBlank { "Ohne Titel" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (note.pinned) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = "Angepinnt",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val preview = note.markdown
                .lineSequence()
                .firstOrNull { it.isNotBlank() }
                ?.trim()
                .orEmpty()
            Text(
                text = preview.ifEmpty { "Keine Vorschau" },
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NotesEditorPane(
    controller: NotesController,
    modifier: Modifier,
    showBack: Boolean,
) {
    val note = controller.selected
    if (note == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            NotesEmptyState(
                icon = Icons.Outlined.Description,
                title = "Keine Notiz ausgewählt",
                body = "Wähle eine Notiz aus der Liste oder erstelle eine neue.",
            )
        }
        return
    }

    Column(modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showBack) {
                IconButton(onClick = controller::closeEditor) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Zurück zur Liste",
                    )
                }
            }
            Text(
                text = "Notiz",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (controller.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            if (controller.isExporting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            IconButton(onClick = controller::togglePreview) {
                Icon(
                    imageVector = if (controller.isPreview) {
                        Icons.Outlined.Edit
                    } else {
                        Icons.Outlined.Visibility
                    },
                    contentDescription = if (controller.isPreview) {
                        "Editor anzeigen"
                    } else {
                        "Markdown-Vorschau anzeigen"
                    },
                )
            }
            IconButton(onClick = controller::togglePinned) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = if (controller.pinned) {
                        "Notiz lösen"
                    } else {
                        "Notiz anpinnen"
                    },
                    tint = if (controller.pinned) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(
                onClick = controller::requestExport,
                enabled = !controller.isExporting,
                modifier = Modifier.testTag("note-export-action"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.FileDownload,
                    contentDescription = "Notiz exportieren",
                )
            }
            IconButton(onClick = controller::requestDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Notiz löschen",
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = controller.title,
            onValueChange = controller::onTitleChange,
            singleLine = true,
            placeholder = { Text("Ohne Titel") },
            textStyle = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        if (controller.isPreview) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                MarkdownPreview(
                    markdown = controller.markdown,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            OutlinedTextField(
                value = controller.markdown,
                onValueChange = controller::onMarkdownChange,
                placeholder = { Text("Schreibe in Markdown…") },
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (controller.isSaving) {
                    Icons.Outlined.Sync
                } else {
                    Icons.Outlined.CheckCircle
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (controller.isSaving) "Speichert…" else "Autosave aktiv",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${controller.markdown.length} Zeichen",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DeleteNoteDialog(note: Note, controller: NotesController) {
    AlertDialog(
        onDismissRequest = controller::cancelDelete,
        icon = {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
        },
        title = { Text("Notiz endgültig löschen?") },
        text = {
            Text(
                "„${note.title.ifBlank { "Ohne Titel" }}“ wird ohne Papierkorb " +
                    "gelöscht. Das kann nicht rückgängig gemacht werden.",
            )
        },
        confirmButton = {
            TextButton(onClick = controller::confirmDelete) {
                Text(
                    text = "Endgültig löschen",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = controller::cancelDelete) {
                Text("Abbrechen")
            }
        },
    )
}

@Composable
private fun ExportNoteDialog(controller: NotesController) {
    AlertDialog(
        onDismissRequest = controller::cancelExport,
        icon = {
            Icon(Icons.Outlined.FileDownload, contentDescription = null)
        },
        title = { Text("Notiz exportieren") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Die aktuelle Editorfassung wird exportiert. " +
                        "Wähle ein Format:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExportFormat.entries.forEach { format ->
                    OutlinedButton(
                        onClick = { controller.export(format) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export-format-${format.name}"),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Text(
                                text = format.displayName,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = ".${format.extension}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = controller::cancelExport) {
                Text("Abbrechen")
            }
        },
    )
}

@Composable
private fun NotesEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Column(
        modifier = Modifier.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
