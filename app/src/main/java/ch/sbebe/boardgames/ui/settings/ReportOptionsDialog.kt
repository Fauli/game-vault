package ch.sbebe.boardgames.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ch.sbebe.boardgames.data.report.ReportFormat
import ch.sbebe.boardgames.data.report.ReportOptions
import ch.sbebe.boardgames.data.report.ReportSortOrder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportOptionsDialog(
    inventoryCount: Int,
    wishlistCount: Int,
    onGenerate: (ReportOptions) -> Unit,
    onDismiss: () -> Unit
) {
    var includeInventory by remember { mutableStateOf(true) }
    var includeWishlist by remember { mutableStateOf(false) }
    var includeStats by remember { mutableStateOf(true) }
    var includePersonalStats by remember { mutableStateOf(false) }
    var selectedFormat by remember { mutableStateOf(ReportFormat.PNG) }
    var selectedSortOrder by remember { mutableStateOf(ReportSortOrder.MY_RATING) }

    val hasGames = (includeInventory && inventoryCount > 0) || (includeWishlist && wishlistCount > 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Generate Report")
        },
        text = {
            Column {
                // Format selector
                Text(
                    text = "Format",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedFormat == ReportFormat.PNG,
                        onClick = { selectedFormat = ReportFormat.PNG },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Image")
                    }
                    SegmentedButton(
                        selected = selectedFormat == ReportFormat.PDF,
                        onClick = { selectedFormat = ReportFormat.PDF },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("PDF")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Sort order selector
                Text(
                    text = "Sort by",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ReportSortOrder.entries.forEachIndexed { index, sortOrder ->
                        SegmentedButton(
                            selected = selectedSortOrder == sortOrder,
                            onClick = { selectedSortOrder = sortOrder },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ReportSortOrder.entries.size
                            )
                        ) {
                            Text(sortOrder.displayName)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Include",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Inventory checkbox
                CheckboxOption(
                    checked = includeInventory,
                    onCheckedChange = { includeInventory = it },
                    label = "My Collection",
                    count = inventoryCount,
                    enabled = inventoryCount > 0
                )

                // Wishlist checkbox
                CheckboxOption(
                    checked = includeWishlist,
                    onCheckedChange = { includeWishlist = it },
                    label = "Wishlist",
                    count = wishlistCount,
                    enabled = wishlistCount > 0
                )

                // Stats checkbox
                CheckboxOption(
                    checked = includeStats,
                    onCheckedChange = { includeStats = it },
                    label = "Collection Stats",
                    count = null,
                    enabled = true
                )

                // Personal stats checkbox
                CheckboxOption(
                    checked = includePersonalStats,
                    onCheckedChange = { includePersonalStats = it },
                    label = "Personal Stats",
                    count = null,
                    enabled = true
                )

                if (!hasGames) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Select at least one collection with games",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Format description
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (selectedFormat == ReportFormat.PNG) {
                        "Image: Single shareable infographic"
                    } else {
                        "PDF: Multi-page detailed report"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onGenerate(
                        ReportOptions(
                            includeInventory = includeInventory,
                            includeWishlist = includeWishlist,
                            includeStats = includeStats,
                            includePersonalStats = includePersonalStats,
                            format = selectedFormat,
                            sortOrder = selectedSortOrder
                        )
                    )
                },
                enabled = hasGames
            ) {
                Text("Generate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CheckboxOption(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    count: Int?,
    enabled: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Checkbox(
            checked = checked && enabled,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            enabled = enabled
        )
        Text(
            text = if (count != null) "$label ($count games)" else label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            }
        )
    }
}
