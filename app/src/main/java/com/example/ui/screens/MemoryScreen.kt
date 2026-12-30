package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.ui.components.GlassCard
import com.example.ui.components.GlowPillChip
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.NodeMemoryBlue
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun MemoryScreen(
    memoryEnabled: Boolean,
    memories: List<MemoryItem>,
    onBack: () -> Unit,
    onToggleMasterMemory: (Boolean) -> Unit,
    onAddMemory: (String, String, MemoryCategory) -> Unit,
    onUpdateMemory: (String, String, String, MemoryCategory, Boolean) -> Unit,
    onDeleteMemory: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterCat by remember { mutableStateOf<MemoryCategory?>(null) }
    var editingItem by remember { mutableStateOf<MemoryItem?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(memories, search, filterCat) {
        memories.filter { item ->
            val matchCat = filterCat == null || item.category == filterCat?.name
            val matchText = search.isBlank() ||
                item.title.contains(search, ignoreCase = true) ||
                item.content.contains(search, ignoreCase = true)
            matchCat && matchText
        }
    }

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = "Memory Core",
                subtitle = "${memories.count { it.enabled }} active personal context entries",
                accentColor = NodeMemoryBlue,
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(borderColor = NodeMemoryBlue.copy(alpha = 0.4f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Long-Term Memory", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "Allow FRIDAY to use approved memories in conversations.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = memoryEnabled,
                                onCheckedChange = onToggleMasterMemory,
                                modifier = Modifier.testTag("memory_master_switch")
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search memories...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_search_input")
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            GlowPillChip(
                                label = "All",
                                accent = NodeMemoryBlue,
                                selected = filterCat == null,
                                onClick = { filterCat = null }
                            )
                        }
                        items(MemoryCategory.entries) { cat ->
                            GlowPillChip(
                                label = cat.label,
                                accent = NodeMemoryBlue,
                                selected = filterCat == cat,
                                onClick = { filterCat = cat }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        GlassCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Memory,
                                    contentDescription = null,
                                    tint = NodeMemoryBlue.copy(alpha = 0.6f),
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No memories saved yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "Tap + to add a preference, instruction, or personal context note.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { mem ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    GlowPillChip(
                                        label = MemoryCategory.fromRaw(mem.category).label,
                                        accent = NodeMemoryBlue,
                                        selected = mem.enabled
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(mem.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(mem.content, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Switch(
                                    checked = mem.enabled,
                                    onCheckedChange = { checked ->
                                        onUpdateMemory(mem.id, mem.title, mem.content, MemoryCategory.fromRaw(mem.category), checked)
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = { editingItem = mem }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit memory", tint = NodeMemoryBlue)
                                }
                                IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = StatusError)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = NodeMemoryBlue,
            contentColor = VoidBlack,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_memory_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add memory")
        }
    }

    if (showAddDialog || editingItem != null) {
        val current = editingItem
        MemoryEditorDialog(
            initialTitle = current?.title.orEmpty(),
            initialContent = current?.content.orEmpty(),
            initialCategory = MemoryCategory.fromRaw(current?.category),
            onDismiss = {
                showAddDialog = false
                editingItem = null
            },
            onSave = { title, content, cat ->
                if (current == null) {
                    onAddMemory(title, content, cat)
                } else {
                    onUpdateMemory(current.id, title, content, cat, current.enabled)
                }
                showAddDialog = false
                editingItem = null
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    initialTitle: String,
    initialContent: String,
    initialCategory: MemoryCategory,
    onDismiss: () -> Unit,
    onSave: (String, String, MemoryCategory) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var content by remember { mutableStateOf(initialContent) }
    var category by remember { mutableStateOf(initialCategory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTitle.isEmpty()) "Add Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("What should FRIDAY remember?") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MemoryCategory.entries) { cat ->
                        GlowPillChip(
                            label = cat.label,
                            accent = NodeMemoryBlue,
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content, category) },
                enabled = title.isNotBlank() && content.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
