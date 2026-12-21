package ch.sbebe.boardgames.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelfLocationField(
    location: String,
    onChange: (String) -> Unit,
    loadShelves: suspend () -> List<String>,
    label: String = "Shelf location"
) {
    val shelves by produceState(initialValue = emptyList<String>()) { value = loadShelves() }
    var opened by remember { mutableStateOf(false) }
    var showAll by remember { mutableStateOf(false) }
    val choices = remember(location, shelves, showAll) {
        if (showAll) shelves else shelves.filter { it.contains(location.trim(), ignoreCase = true) }
    }
    val expanded = opened && choices.isNotEmpty()
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = {
        showAll = true
        opened = it
    }) {
        OutlinedTextField(
            value = location,
            onValueChange = {
                onChange(it.take(100))
                showAll = false
                opened = true
            },
            label = { Text(label) },
            placeholder = { Text("Kallax 2 · B3") },
            singleLine = true,
            trailingIcon = if (shelves.isEmpty()) null else {
                { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }
            },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { opened = false }) {
            choices.take(12).forEach { shelf ->
                DropdownMenuItem(
                    text = { Text(shelf) },
                    onClick = {
                        onChange(shelf)
                        opened = false
                    }
                )
            }
        }
    }
}
