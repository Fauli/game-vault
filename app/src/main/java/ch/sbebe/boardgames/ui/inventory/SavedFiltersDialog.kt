package ch.sbebe.boardgames.ui.inventory

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class FilterPreset(val filters: InventoryFilters, val order: SortOrder)

@Composable
fun SavedFiltersDialog(viewModel: InventoryViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { context.getSharedPreferences("collection_filters", Context.MODE_PRIVATE) }
    var entries by remember {
        mutableStateOf(store.all.mapNotNull { (name, raw) ->
            runCatching { name to Json.decodeFromString<FilterPreset>(raw as String) }.getOrNull()
        }.toMap())
    }
    val filters by viewModel.filters.collectAsState()
    val order by viewModel.sortOrder.collectAsState()
    var draft by remember { mutableStateOf("") }
    val name = draft.trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saved filters") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                entries.toSortedMap().forEach { (key, preset) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            viewModel.applyPreset(preset)
                            onDismiss()
                        }, modifier = Modifier.weight(1f)) { Text(key) }
                        IconButton(onClick = {
                            store.edit { remove(key) }
                            entries = entries - key
                        }) { Icon(Icons.Default.Delete, "Remove $key") }
                    }
                }
                Text("Save the current filters and sort order on this device. Applying a preset clears the search.")
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it.take(48) },
                    label = { Text("Name") }, placeholder = { Text("Two-player evenings") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotEmpty(), onClick = {
                store.edit { putString(name, Json.encodeToString(FilterPreset(filters, order))) }
                onDismiss()
            }) { Text(if (name in entries) "Replace" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
