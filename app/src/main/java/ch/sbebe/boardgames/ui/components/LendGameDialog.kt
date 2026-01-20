package ch.sbebe.boardgames.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Dialog for marking a game as borrowed from someone.
 * @param gameTitle The title of the game being borrowed
 * @param onConfirm Called with the person's name when the user confirms
 * @param onDismiss Called when the user dismisses the dialog
 */
@Composable
fun BorrowGameDialog(
    gameTitle: String,
    onConfirm: (personName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var personName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark as Borrowed") },
        text = {
            Column {
                Text(
                    text = "Who did you borrow \"$gameTitle\" from?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Person's name") },
                    placeholder = { Text("Enter name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(personName.trim()) },
                enabled = personName.isNotBlank()
            ) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Dialog for lending a game to someone.
 * @param gameTitle The title of the game being lent
 * @param onConfirm Called with the person's name when the user confirms
 * @param onDismiss Called when the user dismisses the dialog
 */
@Composable
fun LendGameDialog(
    gameTitle: String,
    onConfirm: (personName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var personName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lend Game") },
        text = {
            Column {
                Text(
                    text = "Who are you lending \"$gameTitle\" to?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Person's name") },
                    placeholder = { Text("Enter name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(personName.trim()) },
                enabled = personName.isNotBlank()
            ) {
                Text("Lend")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Dialog shown when marking a borrowed game as returned.
 * Offers choices for what to do with the game after returning it.
 */
@Composable
fun ReturnBorrowedGameDialog(
    gameTitle: String,
    borrowedFrom: String,
    onKeepAsSeenElsewhere: () -> Unit,
    onMoveToWishlist: () -> Unit,
    onMoveToInventory: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Return Borrowed Game") },
        text = {
            Column {
                Text(
                    text = "You're returning \"$gameTitle\" to $borrowedFrom.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "What would you like to do with this game in your collection?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                Button(
                    onClick = onKeepAsSeenElsewhere,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Keep in Seen Elsewhere")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onMoveToWishlist,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Move to Wishlist")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onMoveToInventory,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Bought it! Add to Inventory")
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Delete from collection", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
