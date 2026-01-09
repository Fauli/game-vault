# GameVault - Planned Improvements

A prioritized list of features and improvements for the GameVault board game inventory app.

---

## Quick Wins

### 1. "Suggest a Game" Button ✅ COMPLETED
**Effort:** Low | **Value:** High

Add a button that picks a random game from the current filtered list - perfect for "what should we play tonight?"

**Implementation:**
- [x] Add a dice/shuffle FAB or button to `InventoryScreen`
- [x] Create `SuggestionDialog` composable showing random game card
- [x] Include "Try Another" and "Let's Play!" buttons
- [x] "Let's Play!" navigates to game detail or marks as played
- [x] Respect current filters (so "suggest a 2-player game under 1 hour" works)

**Files modified:**
- `ui/inventory/InventoryScreen.kt`
- `ui/inventory/InventoryViewModel.kt`
- `ui/components/GameSuggestionDialog.kt` (new)

---

### 2. Game Count in Filter Chips ✅ COMPLETED
**Effort:** Low | **Value:** Medium

Show how many games match each filter option (e.g., "2 players (12)").

**Implementation:**
- [x] Add filter count queries to `GameDao`
- [x] Add `getCountForPlayerCount(count: Int): Flow<Int>` and other count methods to `GameRepository`
- [x] Expose `FilterCounts` in `InventoryViewModel`
- [x] Update filter chip dropdown menus to include counts

**Files modified:**
- `data/local/GameDao.kt` - Added count queries for all filter types
- `data/repository/GameRepository.kt` - Added count methods
- `ui/inventory/InventoryViewModel.kt` - Added `FilterCounts` data class and `filterCounts` StateFlow
- `ui/inventory/InventoryScreen.kt` - Updated dropdown menus to show counts

---

### 3. Last Played Date ✅ COMPLETED
**Effort:** Low | **Value:** Medium

Track when each game was last played.

**Implementation:**
- [x] Add `lastPlayedAt: Long?` to `GameEntity`
- [x] Add database migration (version 7)
- [x] Update `Game` domain model with `lastPlayedAt: Instant?`
- [x] Add `lastPlayedDisplay` computed property (e.g., "3 days ago", "Never")
- [x] Update "Mark as Played" to set `lastPlayedAt = now`
- [x] Show last played in game list item and detail screen
- [x] Add sort option "Recently Played"

**Files modified:**
- `data/local/entity/GameEntity.kt`
- `data/local/AppDatabase.kt` (version 7)
- `domain/model/Game.kt`
- `data/repository/GameRepository.kt`
- `data/local/GameDao.kt`
- `ui/inventory/InventoryViewModel.kt`
- `ui/inventory/InventoryScreen.kt`
- `ui/detail/GameDetailScreen.kt`
- `ui/detail/GameDetailViewModel.kt`

---

### 4. Swipe Actions on Game List ✅ COMPLETED
**Effort:** Low | **Value:** Medium

Swipe gestures for quick actions on the inventory list.

**Implementation:**
- [x] Add `SwipeToDismissBox` to `GameListItem`
- [x] Swipe right: Toggle played status (green for mark played, orange for unmark)
- [x] Swipe left: Delete with confirmation dialog
- [x] Show appropriate background colors and icons during swipe
- [x] Add haptic feedback

**Files modified:**
- `ui/inventory/InventoryScreen.kt` - Added SwipeableGameListItem composable, delete confirmation dialog
- `ui/inventory/InventoryViewModel.kt` - Added togglePlayedStatus() and deleteGame() methods

---

## Medium Effort Features

### 5. Wishlist ✅ COMPLETED
**Effort:** Medium | **Value:** High

Separate list for games you want to buy.

**Implementation:**
- [x] Add `isWishlist: Boolean` field to `GameEntity` (default false)
- [x] Add database migration (version 9)
- [x] Create `WishlistScreen` with game list and empty state
- [x] Add wishlist navigation button to inventory top bar
- [x] Add "Move to Inventory" action on wishlist items
- [x] BGG lookup works same as regular games
- [ ] Optional: Track desired price, priority, where to buy (future enhancement)

**Files created:**
- `ui/wishlist/WishlistScreen.kt`
- `ui/wishlist/WishlistViewModel.kt`

**Files modified:**
- `data/local/entity/GameEntity.kt`
- `data/local/AppDatabase.kt` (version 9)
- `data/local/GameDao.kt`
- `domain/model/Game.kt`
- `navigation/NavGraph.kt`
- `data/repository/GameRepository.kt`
- `ui/inventory/InventoryScreen.kt`

---

### 6. Tags / Categories ✅ COMPLETED
**Effort:** Medium | **Value:** High

Custom tags for organizing games (e.g., "Party", "Kids", "Date Night").

**Implementation:**
- [x] Create `TagEntity` with `id`, `name`, `color`
- [x] Create `GameTagCrossRef` junction table for many-to-many
- [x] Add `TagDao` with CRUD operations
- [x] Create `TagRepository`
- [x] Add tag management UI in Settings
- [x] Add tag picker in GameDetailScreen
- [x] Display tags as chips in game list items
- [x] Add tag filter to inventory filters
- [x] Default tags: "Party", "Strategy", "Family", "2-Player", "Quick", "Favorite"

**Files created:**
- `data/local/entity/TagEntity.kt`
- `data/local/entity/GameTagCrossRef.kt`
- `data/local/TagDao.kt`
- `data/repository/TagRepository.kt`
- `ui/components/TagChip.kt`

**Files modified:**
- `data/local/AppDatabase.kt`
- `ui/detail/GameDetailScreen.kt`
- `ui/inventory/InventoryScreen.kt`
- `ui/inventory/InventoryViewModel.kt`
- `ui/settings/SettingsScreen.kt` (tag management)

---

### 7. Play Log / Game Sessions ✅ COMPLETED
**Effort:** Medium | **Value:** High

Track individual play sessions with date, players, winner, notes.

**Implementation:**
- [x] Create `PlaySessionEntity` with id, gameId, playedAt, playerCount, players, winner, notes, durationMinutes
- [x] Create `PlaySessionDao`
- [x] Create `PlaySession` domain model
- [x] Add "Log Play" button to GameDetailScreen
- [x] Create `LogPlayDialog` with form fields
- [x] Show play history in GameDetailScreen (collapsible list)
- [x] Update `lastPlayedAt` automatically when logging
- [x] Add "Total Plays" count display
- [ ] Stats: Most played games, plays per month chart (future enhancement)

**Files created:**
- `data/local/entity/PlaySessionEntity.kt`
- `data/local/PlaySessionDao.kt`
- `domain/model/PlaySession.kt`
- `data/repository/PlaySessionRepository.kt`
- `ui/detail/LogPlayDialog.kt`
- `ui/detail/PlayHistorySection.kt`

**Files modified:**
- `data/local/AppDatabase.kt` (version 8)
- `di/DatabaseModule.kt`
- `ui/detail/GameDetailScreen.kt`
- `ui/detail/GameDetailViewModel.kt`

---

### 8. Collection Statistics Dashboard ✅ COMPLETED
**Effort:** Medium | **Value:** Medium

Overview screen with collection stats and insights.

**Implementation:**
- [x] Create `StatsScreen` showing:
  - Total games count
  - Games by complexity (bar chart)
  - Played vs unplayed ratio (pie chart)
  - Most played games (top 5)
  - Recently added (top 5)
  - Total estimated play time in collection
  - Average BGG rating of collection
- [x] Add navigation to stats from inventory top bar
- [x] Use simple Compose Canvas for charts

**Files created:**
- `ui/stats/StatsScreen.kt`
- `ui/stats/StatsViewModel.kt`
- `ui/components/SimpleCharts.kt` (includes pie chart, bar chart, stat card)

**Files modified:**
- `navigation/NavGraph.kt`
- `ui/inventory/InventoryScreen.kt`
- `data/local/GameDao.kt` (added aggregate queries)
- `data/local/PlaySessionDao.kt` (added most played query)
- `data/repository/GameRepository.kt`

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

### 15. Photo Cleanup ✅ COMPLETED
**Effort:** Low | **Value:** Medium

Delete orphaned photos when games are deleted.

**Implementation:**
- [x] In `GameRepository.deleteGame()`, delete associated photo file
- [x] Add cleanup job on app start to find orphaned photos
- [x] Photos are stored in `context.filesDir`

**Files modified:**
- `data/repository/GameRepository.kt` - Added `deletePhotoFile()` and `cleanupOrphanedPhotos()`
- `MainActivity.kt` - Calls cleanup on app start

---

### 16. Offline Handling & Caching ✅ COMPLETED
**Effort:** Medium | **Value:** Medium

Cache BGG data and handle offline gracefully.

**Implementation:**
- [x] Cache BGG search results in Room (with TTL - 1 day for search, 7 days for game details)
- [x] Cache game details from BGG
- [x] Show "offline" indicator when network unavailable
- [x] Return cached data when offline (expired cache used as fallback)
- [ ] Queue BGG lookups for when back online (future enhancement)

**Files created:**
- `data/local/entity/BggCacheEntity.kt` - Cache entities with TTL support
- `data/local/BggCacheDao.kt` - DAO for cache operations
- `util/NetworkMonitor.kt` - Network connectivity monitor
- `ui/components/OfflineBanner.kt` - Offline indicator component

**Files modified:**
- `bgg/BggRepository.kt` - Cache-first data fetching
- `data/local/AppDatabase.kt` - Version 10 with cache entities
- `di/DatabaseModule.kt` - BggCacheDao provider
- `ui/inventory/InventoryViewModel.kt` - Network state exposure
- `ui/inventory/InventoryScreen.kt` - Offline banner display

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

## Priority Order (Suggested Next Steps)

1. **Expansion Linking** - Cleaner collection management
2. **Barcode Scanning** - Convenience feature for quick adds
3. **Loan Tracking** - Track borrowed games
4. **Location/Shelf Tracking** - Know where games are stored
5. **Home Screen Widget** - Quick access
6. **Share Collection** - Social feature
7. **Unit Tests** - Code quality
8. **Photo Cleanup** - Maintenance

---

## Completed Features

- [x] AI scanning with Claude + OpenAI (dual provider support)
- [x] BGG integration with web scraper fallback (no API token needed)
- [x] Advanced filtering (players, time, complexity, played, tags)
- [x] Import/export backup
- [x] Theme support (light/dark/system)
- [x] Proper .gitignore
- [x] "Suggest a Game" button (random game picker with filters)
- [x] Last Played Date tracking with "Recently Played" sort option
- [x] Play Log / Game Sessions with play history and logging
- [x] Collection Statistics Dashboard with charts and insights
- [x] Wishlist for tracking games you want to buy
- [x] Offline Handling & Caching for BGG data with offline indicator
- [x] Game Count in Filter Chips showing matching games per filter option
- [x] Tags / Categories for custom game organization
- [x] Custom app icon (GameVault)
- [x] BGG Web Scraper (works without API token while waiting for approval)
- [x] OpenAI/ChatGPT Vision as alternative to Claude for game detection
- [x] Swipe Actions on game list (swipe right: toggle played, swipe left: delete with confirmation)
- [x] Auto-Backup to user-selected folder (supports cloud-synced folders like Google Drive/Dropbox)
- [x] Photo Cleanup (deletes orphaned photos when games are deleted, cleans up on app start)
- [x] AI-Generated Game Descriptions (Claude Haiku or GPT-5.2 selectable)
- [x] AI-Generated Game Recommendations ("If you like this game, you might also like...")

---

*Last updated: January 2025*
