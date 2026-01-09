# GameVault - Planned Improvements

A prioritized list of features and improvements for the GameVault board game inventory app.

---

## Quick Wins

### 1. "Suggest a Game" Button
**Effort:** Low | **Value:** High

Add a button that picks a random game from the current filtered list - perfect for "what should we play tonight?"

**Implementation:**
- [ ] Add a dice/shuffle FAB or button to `InventoryScreen`
- [ ] Create `SuggestionDialog` composable showing random game card
- [ ] Include "Try Another" and "Let's Play!" buttons
- [ ] "Let's Play!" navigates to game detail or marks as played
- [ ] Respect current filters (so "suggest a 2-player game under 1 hour" works)

**Files to modify:**
- `ui/inventory/InventoryScreen.kt`
- `ui/inventory/InventoryViewModel.kt` (add `suggestRandomGame()` function)

---

### 2. Game Count in Filter Chips
**Effort:** Low | **Value:** Medium

Show how many games match each filter option (e.g., "2 players (12)").

**Implementation:**
- [ ] Add `getGameCountForPlayerCount(count: Int): Flow<Int>` to `GameRepository`
- [ ] Expose counts in `InventoryViewModel`
- [ ] Update filter chip labels to include counts
- [ ] Consider caching counts to avoid performance issues

**Files to modify:**
- `data/repository/GameRepository.kt`
- `ui/inventory/InventoryViewModel.kt`
- `ui/inventory/InventoryScreen.kt`

---

### 3. Last Played Date
**Effort:** Low | **Value:** Medium

Track when each game was last played.

**Implementation:**
- [ ] Add `lastPlayedAt: Long?` to `GameEntity`
- [ ] Add database migration (version 7)
- [ ] Update `Game` domain model with `lastPlayedAt: Instant?`
- [ ] Add `lastPlayedDisplay` computed property (e.g., "3 days ago", "Never")
- [ ] Update "Mark as Played" to set `lastPlayedAt = now`
- [ ] Show last played in game list item and detail screen
- [ ] Add sort option "Recently Played"

**Files to modify:**
- `data/local/entity/GameEntity.kt`
- `data/local/AppDatabase.kt` (migration)
- `domain/model/Game.kt`
- `data/repository/GameRepository.kt`
- `ui/inventory/InventoryViewModel.kt` (new sort option)
- `ui/inventory/InventoryScreen.kt`
- `ui/detail/GameDetailScreen.kt`

---

### 4. Swipe Actions on Game List
**Effort:** Low | **Value:** Medium

Swipe gestures for quick actions on the inventory list.

**Implementation:**
- [ ] Add `SwipeToDismiss` to `GameListItem`
- [ ] Swipe right: Toggle played status
- [ ] Swipe left: Delete with confirmation
- [ ] Show appropriate background colors and icons during swipe
- [ ] Add haptic feedback

**Files to modify:**
- `ui/inventory/InventoryScreen.kt` (GameListItem composable)

---

## Medium Effort Features

### 5. Wishlist
**Effort:** Medium | **Value:** High

Separate list for games you want to buy.

**Implementation:**
- [ ] Add `isWishlist: Boolean` field to `GameEntity` (default false)
- [ ] Add database migration
- [ ] Create `WishlistScreen` (similar to InventoryScreen but filtered)
- [ ] Add bottom navigation or tab to switch between Inventory/Wishlist
- [ ] Add "Move to Inventory" action on wishlist items
- [ ] Add "Add to Wishlist" option in game detail
- [ ] BGG lookup works same as regular games
- [ ] Optional: Track desired price, priority, where to buy

**New files:**
- `ui/wishlist/WishlistScreen.kt`
- `ui/wishlist/WishlistViewModel.kt`

**Files to modify:**
- `data/local/entity/GameEntity.kt`
- `data/local/AppDatabase.kt`
- `domain/model/Game.kt`
- `navigation/NavGraph.kt`
- `data/repository/GameRepository.kt`

---

### 6. Tags / Categories
**Effort:** Medium | **Value:** High

Custom tags for organizing games (e.g., "Party", "Kids", "Date Night").

**Implementation:**
- [ ] Create `TagEntity` with `id`, `name`, `color`
- [ ] Create `GameTagCrossRef` junction table for many-to-many
- [ ] Add `TagDao` with CRUD operations
- [ ] Create `TagRepository`
- [ ] Add tag management UI in Settings
- [ ] Add tag picker in GameDetailScreen
- [ ] Display tags as chips in game list items
- [ ] Add tag filter to inventory filters
- [ ] Suggested default tags: "Party", "Strategy", "Family", "2-Player", "Quick", "Favorite"

**New files:**
- `data/local/entity/TagEntity.kt`
- `data/local/entity/GameTagCrossRef.kt`
- `data/local/TagDao.kt`
- `data/repository/TagRepository.kt`
- `ui/components/TagChip.kt`
- `ui/settings/TagManagementScreen.kt`

**Files to modify:**
- `data/local/AppDatabase.kt`
- `ui/detail/GameDetailScreen.kt`
- `ui/inventory/InventoryScreen.kt`
- `ui/inventory/InventoryViewModel.kt`

---

### 7. Play Log / Game Sessions
**Effort:** Medium | **Value:** High

Track individual play sessions with date, players, winner, notes.

**Implementation:**
- [ ] Create `PlaySessionEntity`:
  ```kotlin
  data class PlaySessionEntity(
      val id: String,
      val gameId: String,
      val playedAt: Long,
      val playerCount: Int?,
      val players: String?,        // Comma-separated names
      val winner: String?,
      val notes: String?,
      val durationMinutes: Int?
  )
  ```
- [ ] Create `PlaySessionDao`
- [ ] Create `PlaySession` domain model
- [ ] Add "Log Play" button to GameDetailScreen
- [ ] Create `LogPlayDialog` with form fields
- [ ] Show play history in GameDetailScreen (collapsible list)
- [ ] Update `lastPlayedAt` automatically when logging
- [ ] Add "Total Plays" count to game model
- [ ] Stats: Most played games, plays per month chart

**New files:**
- `data/local/entity/PlaySessionEntity.kt`
- `data/local/PlaySessionDao.kt`
- `domain/model/PlaySession.kt`
- `data/repository/PlaySessionRepository.kt`
- `ui/detail/LogPlayDialog.kt`
- `ui/detail/PlayHistorySection.kt`

**Files to modify:**
- `data/local/AppDatabase.kt`
- `ui/detail/GameDetailScreen.kt`
- `ui/detail/GameDetailViewModel.kt`

---

### 8. Collection Statistics Dashboard
**Effort:** Medium | **Value:** Medium

Overview screen with collection stats and insights.

**Implementation:**
- [ ] Create `StatsScreen` showing:
  - Total games count
  - Games by complexity (pie chart or bars)
  - Played vs unplayed ratio
  - Most played games (top 5)
  - Recently added
  - Games by player count range
  - Total estimated play time in collection
  - Average BGG rating of collection
- [ ] Add navigation to stats (from inventory or settings)
- [ ] Use simple Compose Canvas for charts or add charting library

**New files:**
- `ui/stats/StatsScreen.kt`
- `ui/stats/StatsViewModel.kt`
- `ui/components/SimpleBarChart.kt`
- `ui/components/SimplePieChart.kt`

**Files to modify:**
- `navigation/NavGraph.kt`
- `ui/inventory/InventoryScreen.kt` (add stats button)
- `data/repository/GameRepository.kt` (add aggregate queries)

---

### 9. Expansion Linking
**Effort:** Medium | **Value:** Medium

Link game expansions to their base games.

**Implementation:**
- [ ] Add `baseGameId: String?` field to `GameEntity`
- [ ] Add database migration
- [ ] In GameDetailScreen, add "Link to Base Game" picker
- [ ] Show expansions list in base game's detail screen
- [ ] In inventory, optionally group expansions under base game
- [ ] Filter option: "Hide expansions" / "Show all"
- [ ] BGG data includes expansion info - could auto-detect

**Files to modify:**
- `data/local/entity/GameEntity.kt`
- `data/local/AppDatabase.kt`
- `domain/model/Game.kt`
- `data/repository/GameRepository.kt`
- `ui/detail/GameDetailScreen.kt`
- `ui/detail/GameDetailViewModel.kt`
- `ui/inventory/InventoryViewModel.kt`

---

## Larger Features

### 10. Barcode / UPC Scanning
**Effort:** High | **Value:** High

Scan game barcodes to auto-identify and add games.

**Implementation:**
- [ ] Add ML Kit Barcode Scanning dependency
- [ ] Create `BarcodeScannerScreen` with camera preview
- [ ] Integrate UPC database API (e.g., UPCitemdb, Barcodelookup)
- [ ] Or: Use BGG's UPC search if available
- [ ] On scan success, search BGG for the game title
- [ ] Pre-fill game detail form with results
- [ ] Handle "not found" gracefully with manual entry option

**New files:**
- `ui/scan/BarcodeScannerScreen.kt`
- `ui/scan/BarcodeScannerViewModel.kt`
- `data/barcode/BarcodeRepository.kt`
- `data/barcode/UpcApi.kt`

**Dependencies to add:**
- `com.google.mlkit:barcode-scanning`

---

### 11. Loan Tracking
**Effort:** Medium | **Value:** Medium

Track who borrowed which games.

**Implementation:**
- [ ] Create `LoanEntity`:
  ```kotlin
  data class LoanEntity(
      val id: String,
      val gameId: String,
      val borrowerName: String,
      val loanedAt: Long,
      val returnedAt: Long?,
      val notes: String?
  )
  ```
- [ ] Create `LoanDao` and `LoanRepository`
- [ ] Add "Loan Out" button to GameDetailScreen
- [ ] Show loan status badge on game list item
- [ ] Create `LoansScreen` showing all active loans
- [ ] Add "Return" action to mark as returned
- [ ] Optional: Reminder notifications for long loans

**New files:**
- `data/local/entity/LoanEntity.kt`
- `data/local/LoanDao.kt`
- `data/repository/LoanRepository.kt`
- `ui/loans/LoansScreen.kt`
- `ui/loans/LoansViewModel.kt`
- `ui/detail/LoanDialog.kt`
- `ui/components/LoanBadge.kt`

---

### 12. Share Collection
**Effort:** Medium | **Value:** Low

Generate shareable image or text list of collection.

**Implementation:**
- [ ] Add "Share" button to inventory screen
- [ ] Options: Share as text list, share as image
- [ ] Text: Generate formatted list with game names, ratings
- [ ] Image: Render collection grid as bitmap
- [ ] Use Android Sharesheet for sharing
- [ ] Optional: Generate public link (requires backend)

**Files to modify:**
- `ui/inventory/InventoryScreen.kt`
- `ui/inventory/InventoryViewModel.kt`

**New files:**
- `util/ShareUtils.kt`
- `ui/inventory/ShareCollectionDialog.kt`

---

### 13. Location / Shelf Tracking
**Effort:** Low-Medium | **Value:** Low

Track where each game is stored.

**Implementation:**
- [ ] Add `location: String?` to `GameEntity`
- [ ] Add database migration
- [ ] Add location input field to GameDetailScreen
- [ ] Add location filter to inventory
- [ ] Autocomplete from previously used locations
- [ ] Show location in game list item (optional)

**Files to modify:**
- `data/local/entity/GameEntity.kt`
- `data/local/AppDatabase.kt`
- `domain/model/Game.kt`
- `ui/detail/GameDetailScreen.kt`
- `ui/inventory/InventoryViewModel.kt`

---

### 14. Home Screen Widget
**Effort:** High | **Value:** Medium

Quick access widget for home screen.

**Implementation:**
- [ ] Create `GameSuggestionWidget` using Glance (Jetpack)
- [ ] Show random game suggestion
- [ ] Tap to open app to that game
- [ ] Refresh button for new suggestion
- [ ] Optional: Show collection stats widget variant

**New files:**
- `widget/GameSuggestionWidget.kt`
- `widget/WidgetReceiver.kt`

**Dependencies to add:**
- `androidx.glance:glance-appwidget`

---

## Code Quality Improvements

### 15. Photo Cleanup
**Effort:** Low | **Value:** Medium

Delete orphaned photos when games are deleted.

**Implementation:**
- [ ] In `GameRepository.deleteGame()`, delete associated photo file
- [ ] Add cleanup job on app start to find orphaned photos
- [ ] Photos are stored in `context.filesDir`

**Files to modify:**
- `data/repository/GameRepository.kt`

---

### 16. Offline Handling & Caching
**Effort:** Medium | **Value:** Medium

Cache BGG data and handle offline gracefully.

**Implementation:**
- [ ] Cache BGG search results in Room (with TTL)
- [ ] Cache game details from BGG
- [ ] Show "offline" indicator when network unavailable
- [ ] Queue BGG lookups for when back online
- [ ] Show cached data with "last updated" timestamp

**New files:**
- `data/local/entity/BggCacheEntity.kt`
- `data/local/BggCacheDao.kt`

**Files to modify:**
- `bgg/BggRepository.kt`

---

### 17. Unit Tests
**Effort:** Medium | **Value:** High

Add test coverage for core logic.

**Implementation:**
- [ ] Add test dependencies (JUnit, Mockito/MockK, Turbine for Flow)
- [ ] Test `GameRepository` CRUD operations
- [ ] Test `InventoryViewModel` filtering logic
- [ ] Test `Game.supportsPlayerCount()` edge cases
- [ ] Test filter enums `matches()` functions
- [ ] Test BGG matching/scoring logic
- [ ] Test AI response parsing

**New files:**
- `test/repository/GameRepositoryTest.kt`
- `test/viewmodel/InventoryViewModelTest.kt`
- `test/model/GameTest.kt`
- `test/ai/ClaudeVisionProviderTest.kt`

---

## Priority Order (Suggested)

1. **"Suggest a Game"** - Quick win, high fun factor
2. **Last Played Date** - Foundation for play tracking
3. **Play Log** - Core feature for game night tracking
4. **Swipe Actions** - UX improvement
5. **Collection Stats** - Nice dashboard
6. **Tags/Categories** - Organization power users want
7. **Wishlist** - Common request
8. **Expansion Linking** - Cleaner collection management
9. **Game Count in Filters** - Polish
10. **Barcode Scanning** - Convenience feature
11. **Everything else** - As needed

---

## Completed Features

- [x] AI scanning with Claude + OpenAI
- [x] BGG integration
- [x] Advanced filtering (players, time, complexity, played)
- [x] Import/export backup
- [x] Theme support
- [x] Proper .gitignore
- [x] "Suggest a Game" button (random game picker with filters)

---

*Last updated: January 2025*
