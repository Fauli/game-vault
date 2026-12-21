package ch.sbebe.boardgames.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ch.sbebe.boardgames.domain.model.Game
import ch.sbebe.boardgames.ui.inventory.ComplexityFilter
import ch.sbebe.boardgames.ui.inventory.gameNight
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameNightSheet(
    games: List<Game>,
    onDismiss: () -> Unit,
    onGameClick: (String) -> Unit
) {
    var players by remember { mutableStateOf<Int?>(null) }
    var minutes by remember { mutableStateOf<Int?>(null) }
    var complexity by remember { mutableStateOf(ComplexityFilter.ANY) }
    var round by remember(games, players, minutes, complexity) { mutableIntStateOf(0) }
    val ranked = remember(games, players, minutes, complexity, round) {
        gameNight(games, players, minutes, complexity)
    }
    var offset by remember(ranked) { mutableIntStateOf(0) }
    val picks = ranked.subList(offset, minOf(offset + 3, ranked.size))
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Game Night", style = MaterialTheme.typography.headlineSmall)
            Text("From your current results, excluding lent games and expansions.", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NightMenu(players?.let { if (it == 1) "1 player" else "$it players" } ?: "Players", listOf("Any") + (1..12).map { "$it" }) {
                    players = it.toIntOrNull()
                }
                NightMenu(
                    minutes?.let { "≤ $it min" } ?: "Time limit",
                    listOf("Any", "15", "30", "45", "60", "90", "120", "180"),
                    optionLabel = { if (it == "Any") it else "≤ $it min" }
                ) {
                    minutes = it.toIntOrNull()
                }
                NightMenu(if (complexity == ComplexityFilter.ANY) "Complexity" else complexity.label, ComplexityFilter.entries.map { it.label }) { label ->
                    complexity = ComplexityFilter.entries.first { it.label == label }
                }
            }
            if (picks.isEmpty()) {
                Text("No matching games at home. Try a wider time limit or clear your collection filters.")
            }
            picks.forEach { (game, reason) ->
                Card(onClick = { onDismiss(); onGameClick(game.id) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val cover = game.nicePhotoUri ?: game.localBggImagePath ?: game.bggImageUrl
                        if (cover != null) {
                            AsyncImage(cover, null, Modifier.size(60.dp))
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(game.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            val facts = listOfNotNull(game.playerCountDisplay, game.playingTimeDisplay, game.shelfLocation)
                            if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onDismiss) { Text("Close") }
                if (ranked.size > 3) {
                    val next = offset + 3
                    Button(onClick = {
                        if (next >= ranked.size) {
                            offset = 0
                            round++
                        } else offset = next
                    }) { Text(if (next >= ranked.size) "Start over" else "Roll again") }
                }
            }
        }
    }
}

@Composable
private fun RowScope.NightMenu(
    label: String,
    options: List<String>,
    optionLabel: (String) -> String = { it },
    select: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.weight(1f)) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
        ) { Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = { select(option); expanded = false })
            }
        }
    }
}
