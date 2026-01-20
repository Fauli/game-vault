package ch.sbebe.boardgames.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import ch.sbebe.boardgames.domain.model.Tag
import ch.sbebe.boardgames.ui.components.TagChip

/**
 * Displays selected tags as chips within a card.
 * Used in both edit and view modes for showing tags.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsDisplayCard(
    selectedTagIds: Set<String>,
    availableTags: List<Tag>,
    modifier: Modifier = Modifier
) {
    if (selectedTagIds.isEmpty()) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        availableTags
            .filter { it.id in selectedTagIds }
            .forEach { tag ->
                TagChip(tag = tag)
            }
    }
}

/**
 * Displays the tags section within a Card with header and edit button.
 * Used in edit mode.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsSectionCard(
    selectedTagIds: Set<String>,
    availableTags: List<Tag>,
    onEditTags: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.AutoMirrored.Filled.Label,
                        contentDescription = "Tags",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tags",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                TextButton(onClick = onEditTags) {
                    Text(if (selectedTagIds.isEmpty()) "Add Tags" else "Edit")
                }
            }

            if (selectedTagIds.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                TagsDisplayCard(
                    selectedTagIds = selectedTagIds,
                    availableTags = availableTags
                )
            } else {
                Text(
                    text = "No tags added",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Rating selection row with 1-10 buttons.
 * Reusable component for rating selection.
 */
@Composable
fun RatingButtonRow(
    myRating: Int?,
    onRatingChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        (1..10).forEach { rating ->
            val isSelected = myRating == rating
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.surfaceVariant
                    )
                    .clickable { onRatingChange(rating) }
            ) {
                Text(
                    text = rating.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected)
                        MaterialTheme.colorScheme.onPrimary
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * My Rating card for edit mode.
 * Shows 1-10 rating buttons with clear option.
 */
@Composable
fun MyRatingCard(
    myRating: Int?,
    onRatingChange: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "My Rating",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            RatingButtonRow(
                myRating = myRating,
                onRatingChange = { onRatingChange(it) }
            )
            if (myRating != null) {
                TextButton(onClick = { onRatingChange(null) }) {
                    Text("Clear rating")
                }
            }
        }
    }
}

/**
 * My Rating card for view mode with auto-save capability.
 * Shows 1-10 rating buttons with immediate save on selection.
 */
@Composable
fun MyRatingCardViewMode(
    myRating: Int?,
    onRatingChange: (Int?) -> Unit,
    onSaveRating: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "My Rating",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            RatingButtonRow(
                myRating = myRating,
                onRatingChange = { rating ->
                    onRatingChange(rating)
                    onSaveRating()
                }
            )
            if (myRating != null) {
                TextButton(
                    onClick = {
                        onRatingChange(null)
                        onSaveRating()
                    }
                ) {
                    Text("Clear rating")
                }
            }
        }
    }
}

/**
 * Played status card for edit mode.
 * Shows toggle, last played date, and log play button.
 */
@Composable
fun PlayedStatusCardEditMode(
    played: Boolean,
    lastPlayedDisplay: String,
    lastPlayedAt: java.time.Instant?,
    isNewGame: Boolean,
    onPlayedChange: (Boolean) -> Unit,
    onLogPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Played",
                    style = MaterialTheme.typography.titleSmall
                )
                Switch(
                    checked = played,
                    onCheckedChange = onPlayedChange
                )
            }
            if (played || lastPlayedAt != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Last played: $lastPlayedDisplay",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Log Play button (only for existing games)
            if (!isNewGame) {
                Spacer(modifier = Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onLogPlay,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Log play",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Log Play")
                }
            }
        }
    }
}

/**
 * Played status card for view mode.
 * Shows status, last played date, and log play button.
 */
@Composable
fun PlayedStatusCardViewMode(
    played: Boolean,
    lastPlayedDisplay: String,
    lastPlayedAt: java.time.Instant?,
    onLogPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (played) "Played" else "Not played yet",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (played || lastPlayedAt != null) {
                        Text(
                            text = "Last: $lastPlayedDisplay",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                // Log Play button in view mode
                FilledTonalButton(onClick = onLogPlay) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Log play",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Log Play")
                }
            }
        }
    }
}

/**
 * BGG Info card showing rating, year, complexity.
 * Used in both edit and view modes.
 */
@Composable
fun BggInfoCard(
    bggId: Int?,
    yearPublished: Int?,
    bggRating: Double?,
    playingTimeDisplay: String?,
    complexityLabel: String?,
    weight: Double?,
    showPlayingTime: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (bggId == null) return

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "BoardGameGeek",
                    style = MaterialTheme.typography.titleSmall
                )
                yearPublished?.let { year ->
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "($year)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // BGG Rating
                bggRating?.let { rating ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = "BGG rating",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "%.1f".format(rating),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                // Complexity
                complexityLabel?.let { complexity ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Scale,
                            contentDescription = "Complexity",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = complexity,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Weight value (edit mode shows more detail)
            weight?.let { w ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Complexity: %.2f / 5".format(w),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // BGG ID (shown in edit mode)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "BGG ID: $bggId",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Categories and Mechanics card.
 * Used in both edit and view modes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesMechanicsCard(
    categories: List<String>,
    mechanics: List<String>,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty() && mechanics.isEmpty()) return

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (categories.isNotEmpty()) {
                Text(
                    text = "Categories",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { category ->
                        AssistChip(
                            onClick = { },
                            label = { Text(category) }
                        )
                    }
                }
            }

            if (categories.isNotEmpty() && mechanics.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (mechanics.isNotEmpty()) {
                Text(
                    text = "Mechanics",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    mechanics.forEach { mechanic ->
                        AssistChip(
                            onClick = { },
                            label = { Text(mechanic) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Decodes HTML entities in description text.
 */
private fun decodeHtmlEntities(text: String): String {
    return text
        .replace("&#10;", "\n")
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
}

/**
 * Description card for edit mode with AI generation capability.
 */
@Composable
fun DescriptionCardEditMode(
    description: String?,
    isGeneratingDescription: Boolean,
    hasAiProvider: Boolean,
    title: String,
    onGenerateDescription: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "About This Game",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(12.dp))

            when {
                isGeneratingDescription -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Generating description...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                !description.isNullOrBlank() -> {
                    Text(
                        text = decodeHtmlEntities(description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (hasAiProvider && title.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onGenerateDescription) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Regenerate",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Regenerate")
                        }
                    }
                }
                hasAiProvider && title.isNotBlank() -> {
                    Text(
                        text = "No description yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onGenerateDescription,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Generate",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Description")
                    }
                }
                else -> {
                    Text(
                        text = if (title.isBlank()) {
                            "Add a game title to generate a description"
                        } else {
                            "Add an AI API key in Settings to generate descriptions"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Description card for view mode (read-only).
 */
@Composable
fun DescriptionCardViewMode(
    description: String?,
    modifier: Modifier = Modifier
) {
    if (description.isNullOrBlank()) return

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "About This Game",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = decodeHtmlEntities(description),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/**
 * Recommendations card for edit mode with AI generation capability.
 */
@Composable
fun RecommendationsCardEditMode(
    recommendations: List<String>,
    isGeneratingRecommendations: Boolean,
    hasAiProvider: Boolean,
    title: String,
    onGenerateRecommendations: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "If You Like This Game",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(12.dp))

            when {
                isGeneratingRecommendations -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Finding similar games...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                recommendations.isNotEmpty() -> {
                    Text(
                        text = "You might also like:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        recommendations.forEach { game ->
                            Text(
                                text = "• $game",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (hasAiProvider && title.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onGenerateRecommendations) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Find more",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Find More")
                        }
                    }
                }
                hasAiProvider && title.isNotBlank() -> {
                    Text(
                        text = "Discover similar board games",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onGenerateRecommendations,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Find similar",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Find Similar Games")
                    }
                }
                else -> {
                    Text(
                        text = if (title.isBlank()) {
                            "Add a game title to find similar games"
                        } else {
                            "Add an AI API key in Settings to get recommendations"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Recommendations card for view mode with AI generation capability.
 */
@Composable
fun RecommendationsCardViewMode(
    recommendations: List<String>,
    isGeneratingRecommendations: Boolean,
    hasAiProvider: Boolean,
    title: String,
    onGenerateRecommendations: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "If You Like This Game",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))

            when {
                isGeneratingRecommendations -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Finding similar games...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                recommendations.isNotEmpty() -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        recommendations.forEach { game ->
                            Text(
                                text = "• $game",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    if (hasAiProvider) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onGenerateRecommendations) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Find more",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Find More")
                        }
                    }
                }
                hasAiProvider && title.isNotBlank() -> {
                    FilledTonalButton(
                        onClick = onGenerateRecommendations,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Find similar",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Find Similar Games")
                    }
                }
                else -> {
                    Text(
                        text = "Add an AI API key in Settings to get recommendations",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Notes display card for view mode (read-only).
 */
@Composable
fun NotesDisplayCard(
    notes: String,
    modifier: Modifier = Modifier
) {
    if (notes.isBlank()) return

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Notes",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = notes,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
