# Application Improvements

This document tracks UX, architecture, and best practice improvements identified during a mobile app expert review. Items are organized by priority and can be tackled incrementally.

---

## High Priority

These items have immediate user impact and should be addressed first.

### 1. Add Content Descriptions to Icons
**Category:** Accessibility
**Files:** All screen files
**Effort:** Low

Many icons have `contentDescription = null`. Screen reader users cannot understand these controls.

**Current:**
```kotlin
Icon(Icons.Default.Delete, contentDescription = null)
```

**Fix:**
```kotlin
Icon(Icons.Default.Delete, contentDescription = "Delete game")
```

**Affected areas:**
- Inventory screen action icons
- Game detail screen buttons
- Filter chips and controls
- Navigation icons

---

### 2. Extract Large Screen Files
**Category:** Code Quality
**Files:** `InventoryScreen.kt` (1065 lines), `GameDetailScreen.kt` (1560 lines)
**Effort:** Medium

Large files are hard to maintain and test. Extract logical sections into separate composables.

**Proposed structure for GameDetailScreen:**
```
ui/detail/
├── GameDetailScreen.kt (orchestration, ~200 lines)
├── sections/
│   ├── GameInfoSection.kt
│   ├── PlayerCountSection.kt
│   ├── PhotoSection.kt
│   ├── RatingSection.kt
│   ├── PlayHistorySection.kt
│   ├── BggInfoSection.kt
│   ├── CategoriesSection.kt
│   ├── ExpansionsSection.kt
│   └── NotesSection.kt
└── dialogs/
    ├── BggSearchDialog.kt
    ├── LogPlayDialog.kt
    └── DeleteConfirmDialog.kt
```

---

### 3. Add Form Validation with Visual Feedback
**Category:** UX
**Files:** `GameDetailScreen.kt`, `GameDetailViewModel.kt`
**Effort:** Medium

Currently no validation feedback when users enter invalid data.

**Implementation:**
```kotlin
// In ViewModel
val titleError: String? = when {
    state.title.isBlank() -> "Title is required"
    state.title.length > 200 -> "Title too long"
    else -> null
}

// In Screen
OutlinedTextField(
    value = state.title,
    onValueChange = viewModel::onTitleChange,
    isError = state.titleError != null,
    supportingText = state.titleError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } }
)
```

**Fields to validate:**
- Title (required, max length)
- Player counts (min <= max, reasonable range)
- Playing time (positive number)

---

### 4. Add Save Confirmation Feedback
**Category:** UX
**Files:** `GameDetailScreen.kt`
**Effort:** Low

Users have no confirmation when a game is saved. The screen just navigates back.

**Options:**
1. Show brief Snackbar "Game saved" before navigating
2. Add explicit "Save" button instead of auto-save
3. Show toast confirmation

**Implementation (Option 1):**
```kotlin
LaunchedEffect(state.isSaved) {
    if (state.isSaved) {
        snackbarHostState.showSnackbar("Game saved")
        delay(500) // Brief pause to see message
        onNavigateBack()
    }
}
```

---

## Medium Priority

These items improve polish and performance.

### 5. Add Search Debouncing
**Category:** Performance
**Files:** `InventoryViewModel.kt`
**Effort:** Low

Currently every keystroke triggers a search. Add debounce for better performance.

**Implementation:**
```kotlin
private val _searchQuery = MutableStateFlow("")
val searchQuery = _searchQuery.asStateFlow()

val debouncedQuery = searchQuery
    .debounce(300)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

// Use debouncedQuery for filtering
val games = combine(debouncedQuery, sortOrder, filters) { query, sort, filters ->
    // filter logic
}
```

---

### 6. Add Batch Confirmation for Scan Results
**Category:** UX
**Files:** `ScanResultsScreen.kt`, `ScanResultsViewModel.kt`
**Effort:** Medium

Currently each detected game requires individual confirmation. For large scans, this is tedious.

**Add these actions:**
- "Confirm All High Confidence" (score >= 0.8)
- "Dismiss All Low Confidence" (score < 0.5)
- Multi-select mode with batch confirm/reject

**Implementation:**
```kotlin
fun confirmHighConfidence(threshold: Float = 0.8f) {
    viewModelScope.launch {
        val highConfidence = state.detections.filter { it.bggMatch?.matchScore ?: 0f >= threshold }
        highConfidence.forEach { confirmDetection(it) }
    }
}
```

---

### 7. Create Consistent Loading State Component
**Category:** UX / Code Quality
**Files:** New `ui/components/LoadingOverlay.kt`
**Effort:** Low

Different screens handle loading differently. Create a shared component.

**Implementation:**
```kotlin
@Composable
fun LoadingOverlay(
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        content()
        AnimatedVisibility(
            visible = isLoading,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }
}
```

---

### 8. Add Semantic Grouping for Accessibility
**Category:** Accessibility
**Files:** `InventoryScreen.kt` (GameListItem)
**Effort:** Low

Screen readers read each element separately. Group related content.

**Implementation:**
```kotlin
Row(
    modifier = Modifier.semantics(mergeDescendants = true) {
        contentDescription = buildString {
            append(game.title)
            game.playerCountDisplay?.let { append(", $it players") }
            append(if (game.played) ", played" else ", unplayed")
            game.myRating?.let { append(", rated $it out of 10") }
        }
    }
)
```

---

### 9. Reduce State Class Complexity
**Category:** Architecture
**Files:** `GameDetailViewModel.kt`
**Effort:** Medium

`GameDetailState` has ~145 properties in a flat structure. Break into nested domains.

**Current:**
```kotlin
data class GameDetailState(
    val isLoading: Boolean,
    val title: String,
    val myRating: Int?,
    val showBggSearchDialog: Boolean,
    val bggSearchResults: List<BggMatch>,
    // ... 140+ more properties
)
```

**Proposed:**
```kotlin
data class GameDetailState(
    val ui: UiState = UiState(),
    val game: GameFormData = GameFormData(),
    val bggSearch: BggSearchState = BggSearchState(),
    val playLog: PlayLogState = PlayLogState()
)

data class UiState(
    val isLoading: Boolean = true,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val error: String? = null
)

data class GameFormData(
    val title: String = "",
    val myRating: Int? = null,
    val minPlayers: Int? = null,
    // game-specific fields
)
```

---

## Low Priority

Future enhancements for polish.

### 10. Add Deep Link Support
**Category:** Feature
**Files:** `NavGraph.kt`, `AndroidManifest.xml`
**Effort:** Medium

Allow opening specific games via URL (useful for sharing, widgets).

**Implementation:**
```kotlin
composable(
    route = Screen.GameDetail.route,
    deepLinks = listOf(
        navDeepLink { uriPattern = "gamevault://game/{gameId}" },
        navDeepLink { uriPattern = "https://gamevault.app/game/{gameId}" }
    )
)
```

---

### 11. Support Predictive Back Gesture (Android 14+)
**Category:** Platform
**Files:** `MainActivity.kt`, theme
**Effort:** Low

Android 14 introduces predictive back animations. Opt-in for modern feel.

**Implementation:**
```xml
<!-- AndroidManifest.xml -->
<application
    android:enableOnBackInvokedCallback="true"
    ... >
```

---

### 12. Add Dynamic Color Support
**Category:** UI
**Files:** `Theme.kt`
**Effort:** Low

Use Material You dynamic colors on Android 12+.

**Implementation:**
```kotlin
@Composable
fun GameVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    // ...
}
```

---

### 13. Advanced Filter UI with Expandable Sections
**Category:** UX
**Files:** `InventoryScreen.kt`
**Effort:** Medium

Current horizontal filter chips may be hard to discover on small screens.

**Proposed changes:**
- Add filter icon with badge showing active filter count
- Expandable bottom sheet with all filter options
- "Clear all filters" quick action
- Recent/saved filter presets

---

### 14. Add Unified Error Handling
**Category:** Architecture
**Files:** New `domain/error/UiError.kt`, all ViewModels
**Effort:** Medium

Error handling is inconsistent. Create unified approach.

**Implementation:**
```kotlin
sealed class UiError {
    abstract val message: String

    data class Network(
        override val message: String,
        val retry: (() -> Unit)? = null
    ) : UiError()

    data class Validation(
        val field: String,
        override val message: String
    ) : UiError()

    data class Generic(override val message: String) : UiError()
}

// In ViewModel base or each ViewModel
fun handleError(error: Throwable): UiError = when (error) {
    is IOException -> UiError.Network("Network error", retry = { /* retry action */ })
    is ValidationException -> UiError.Validation(error.field, error.message)
    else -> UiError.Generic(error.message ?: "Unknown error")
}
```

---

### 15. Optimize LazyColumn for Large Collections
**Category:** Performance
**Files:** `InventoryScreen.kt`
**Effort:** Low

For 300+ games, add optimization hints.

**Implementation:**
```kotlin
LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
) {
    items(
        items = games,
        key = { it.id },
        contentType = { "game_item" } // Helps with item recycling
    ) { game ->
        // Use derivedStateOf for computed values
        val displayData by remember(game) {
            derivedStateOf {
                GameDisplayData(
                    title = game.title,
                    playerCount = game.playerCountDisplay,
                    // pre-compute display strings
                )
            }
        }
        GameListItem(displayData = displayData, ...)
    }
}
```

---

## Completed

Track completed items here by moving them from above.

- [x] **#4 Add Save Confirmation Feedback** - Shows "Game saved" snackbar before navigating back (2026-01-10)
- [x] **#5 Add Search Debouncing** - 300ms debounce on inventory search for better performance (2026-01-10)
- [x] **#2 Extract Large Screen Files** - Extracted BggSearchDialog to separate file (partial - dialogs extracted) (2026-01-10)
- [x] **#3 Add Form Validation with Visual Feedback** - Title required/max length, player count min<=max, playing time positive (2026-01-10)
- [x] **#14 Add Unified Error Handling** - Created UiError sealed class with Network/Validation/Api/Generic types plus toUserMessage() extension (2026-01-10)
- [x] **#15 Optimize LazyColumn for Large Collections** - Added contentType parameter for better item recycling (2026-01-10)
- [x] **#11 Support Predictive Back Gesture** - Added enableOnBackInvokedCallback for Android 14+ predictive back animation (2026-01-10)

---

## Review Summary

| Priority | Count | Estimated Total Effort |
|----------|-------|------------------------|
| High | 4 | ~2-3 days |
| Medium | 5 | ~3-4 days |
| Low | 6 | ~2-3 days |

**Overall app score: 8/10** - Solid foundation with clear improvement paths.

---

*Last reviewed: January 2026*
