# Game Vault

An Android app for managing your board game collection. Scan your game shelf with AI-powered detection, enrich with BoardGameGeek data, and track what you own and play.

## Features

### AI-Powered Shelf Scanning
- Photograph your board game shelf and let AI identify the games
- Supports multiple AI providers (Claude, OpenAI)
- Review and confirm detections before adding to your collection

### BoardGameGeek Integration
- Automatic matching against BGG's database
- Pulls ratings, player counts, playing time, weight, categories, and mechanics
- Downloads and caches box art images locally
- Shows title matches immediately with the publication year, BGG ID and any cached details
- Hold a match for a quick preview. Tap **Use this game** to fill the form or **Close** to keep browsing. A normal tap still selects a match.

When a BGG detail page returns HTTP 403, the app pauses detail page requests for five minutes. It can use cached metadata or the official API with a configured token. When access is blocked or the token needs attention, search and quick preview offer a settings shortcut.

### Discover
- **More picks** rotates three games at a time. Returning to Discover advances the list too.
- With an AI provider configured, opening Discover requests a mix of familiar styles, hidden gems and something different. Favorites and played games help guide the mix.
- **New AI picks** requests another set. Browsing the current set makes no further AI requests. The app keeps the last 30 suggested titles on the device and includes them with owned titles in the next request to limit repeats.
- Without an AI key, picks come from the BGG chart. Both modes skip titles already owned or wishlisted.

### Collection Management
- Track games you own, want (wishlist), or have played elsewhere
- Personal ratings (1-10)
- Mark games as played with play history logging
- Add custom notes
- Upload your own "nice photo" of the game box
- Tag games with custom labels

### Smart Filtering
- Search by title and hold a game in the collection, wishlist or Seen list to preview it
- Filter by player count, playing time, complexity, played status
- Filter by BGG categories and mechanics
- Sort by name, rating, recently added, or recently played

### Game Night and play history

- Tap the dice in Collection. Game Night uses the current search and filters, skips lent games and expansions, and favors player fit, ratings and time since the last play. Set a maximum duration, group size or complexity. Roll again to see the next group.
- Type a shelf address or pick a recent one when editing a game. After scanning a shelf, assign it to all new games in one step. Search for it in Collection or long-press a game to see the shelf. The sort menu includes **Saved filters**. Presets remember filters and sort order on this device.
- **Log Play** lets you pick a past date and record linked expansions. **Repeat last** copies that game's latest player names, count and available expansions. It leaves winner, duration, notes and photos empty.
- **Stats → Play History** searches titles, players, winners, notes and expansion names. The photo gallery follows the current search and sort order.

### Statistics
- Collection overview and play history
- Most played games
- Rating distributions

### Privacy-Focused
- Offline-first architecture
- All data stored locally on device
- API keys stored securely in Android Keystore
- No cloud sync or tracking

## Screenshots

*Coming soon*

## Tech Stack

| Category | Technology |
|----------|------------|
| UI | Jetpack Compose, Material 3 |
| Navigation | Navigation Compose |
| Database | Room (SQLite) |
| DI | Hilt |
| Networking | Ktor Client |
| Images | Coil, CameraX |
| Serialization | Kotlinx Serialization |
| Security | EncryptedSharedPreferences |

## Requirements

- Android 10 (API 29) or higher
- Camera permission for shelf scanning
- Internet for AI analysis and BGG lookups (optional after initial setup)

## Building

Use JDK 21 and the Android SDK with platform 37.1. The app targets API 36 and still runs on Android 10 and newer.

```bash
# Clone the repository
git clone https://github.com/Fauli/game-vault.git
cd game-vault

# Run tests and Android lint
./gradlew test lint

# Build debug APK
./gradlew assembleDebug

# Install on connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Signed releases

Use the original signing key to update an existing installation. Set `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD` in the untracked `local.properties` file. Relative keystore paths start at the repository root.

```bash
./gradlew assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Before updating, save a backup in Settings. Use **Export with Photos** on older versions to include your pictures. Version 1.9.2 imports older JSON and ZIP backups as well as version 5 archives with shelves and expansion names. If Android reports a signature mismatch, keep the existing app installed and check the signing key. Uninstalling clears local data.

### Publishing the download page

To create a public release, increment both version fields in `app/build.gradle.kts` and update the title, download filename, build badge, date and changelog in `assets/index.html`. Keep the target `gamevault.apk`. Then run the release command on the signing Mac.

```bash
./gradlew publishRelease
```

The task runs Android unit tests and lint, builds the APK and checks the application ID and signing certificate. It checks the version and build number against the page. It uploads the APK, page, logo and hidden `.htaccess` to a staging directory over FTPS, reads the files back, then replaces changed files with the page last. It verifies [sbebe.ch/boardgames/](https://sbebe.ch/boardgames/), the public APK and logo over HTTPS and checks cache headers. On a failed switch or verification it attempts to restore the previous files.

A successful release saves `Game-Vault-<version>.apk`, `Game-Vault-<version>-server.zip` and `assets/gamevault.apk` locally. A published build number cannot be reused for different bytes. Normal builds, Git pushes and device installs do not publish.

#### Publisher setup and checks

The publisher uses Python 3.9+ and a macOS Keychain password named `ch.sbebe.boardgames.publish`. On another signing Mac, use the FTP username for the account with access to `/sbebe.ch/boardgames`. The default is the macOS username. Enter the password at the prompt.

```bash
export GAMEVAULT_FTP_USER="$USER"
security add-generic-password -a "$GAMEVAULT_FTP_USER" -s ch.sbebe.boardgames.publish -w
```

The TLS certificate covers the provider hostname `quarz.metanet.ch`. Use `./gradlew publishRelease -PstageOnly` to test an upload and replacement in a temporary directory without switching the public files. Run `python3 -B -m unittest discover -s scripts` for offline publisher tests.

After an interrupted connection, check the public files and confirm no publisher is running before clearing a leftover `.gamevault-publishing` staging directory in FileZilla. Preserve the live `.htaccess` file, which makes browsers recheck the page and APK on each request.

### Library upgrades and recovery

Install the signed APK over your current app. The widget and app share a Room database and migration path for library schemas 4–23. Versions 1.7 through 1.9.2 share schema 23. Older upgrades check game IDs and preserve linked rows during table rebuilds. A failed migration rolls back. Keep the installation and data intact if an update fails.

Before changing the schema, Game Vault saves the library as a ZIP in private app storage and checks the contents. A failed write or verification stops the upgrade. Free space and tap **Try again**. Only the latest successful snapshot is kept. Installing a release with the same schema leaves it untouched. The snapshot includes the same records as manual library backups, with available photos. Already missing photos and individual files over 64 MiB are skipped. If the archive would exceed 2 GiB or 50,000 entries, the snapshot contains library data only. Settings shows how many personal photos are missing.

Use **Settings → Data & Backup → Save pre-upgrade ZIP** to copy the snapshot off the device. Use **Import** to merge missing records. Keep independent backups too, since clearing storage or uninstalling deletes the local snapshot.

### BoardGameGeek access

**Settings → Refresh All BGG Data** requests up to 20 games at once from the [BGG XML API](https://boardgamegeek.com/wiki/page/bgg_xml_api2) and waits five seconds between batches. Web Scraper loads individual pages. Game Vault saves the remaining IDs on this device after each batch. Use **Pause** and **Resume BGG Refresh** to finish later. During a countdown, keep Settings open to let the refresh continue automatically.

On a 429, 503 or 202 response the refresh follows BGG’s requested wait, or retries after 30, 60 and 120 seconds if no time was given. After three retries or a wait over five minutes, resume later. The first refresh after upgrading from 1.9.1 checks the entire library because older versions did not save progress.

**Web Scraper** uses public web requests. If a detail page returns 403, Game Vault can fall back to the official API with a saved token. In **Settings → API (Token)** save your own BGG token and tap **Test saved token**. The test requests a known game from the API without using cached results. API credentials stay out of library backups. For troubleshooting, share only the error message and the action that triggered it.

### Collection images

Collection stores 224 × 224 cover previews in Coil's bounded cache. Android can reclaim this space. Clearing the cache regenerates previews as you browse. Clearing **app data** removes the library. Full-size photos remain in app storage and are included in ZIP backups with photos.

## Configuration

### AI Provider Setup

The app supports two AI vision providers for shelf scanning:

1. **Claude (Anthropic)**
   - Get an API key from [Anthropic Console](https://console.anthropic.com/)
   - Enter in Settings > AI Provider > Claude API Key

2. **OpenAI**
   - Get an API key from [OpenAI Platform](https://platform.openai.com/)
   - Enter in Settings > AI Provider > OpenAI API Key

### Backup & Restore

- **Verify backup file** checks a ZIP or JSON file without importing. It validates record links, ZIP checksums and image headers, and reports missing personal photos. It cannot guarantee a cloud provider has finished syncing or that every pixel decodes.
- The app reads a new folder backup back and compares length and checksum before removing the previous copy. Allow free space for staging a complete archive and its images during verification or restore.

- Tap **Log Play** in game details. **Stats → Play History** lists your plays. Tap the camera count to view a session’s photos.
- **Settings → Data & Backup → Export ZIP with photos** includes linked game photos, available downloaded covers and session photos. Session photos are stored as compressed JPEGs. **Export JSON** includes games, tags, plays and loans. JSON alone cannot recover photos on a new phone.
- **Import** accepts either format. Existing games keep their details and gain missing plays and photos. **Restore** merges the newest folder backup. Backups exclude API keys and app preferences.
- Under **Auto-Backup**, choose a folder, enable **Include photos** if desired and tap **Backup Now** to save the first copy. Enable **Auto-backup on changes** for later edits. Changing folders resets both switches. ZIP and JSON files are unencrypted. Choose a private folder and keep an off-device copy.

## Architecture

The app follows Clean Architecture principles:

```
┌─────────────────────────────────────┐
│              UI Layer               │
│  (Compose Screens + ViewModels)     │
├─────────────────────────────────────┤
│           Domain Layer              │
│   (Models, Business Logic)          │
├─────────────────────────────────────┤
│            Data Layer               │
│  (Room, AI Providers, BGG Client)   │
└─────────────────────────────────────┘
```

### Project Structure

```
app/src/main/java/ch/sbebe/boardgames/
├── ai/                 # AI vision provider abstractions
├── bgg/                # BoardGameGeek API client
├── data/
│   ├── backup/         # Backup/restore functionality
│   ├── local/          # Room database, DAOs, entities
│   ├── repository/     # Data repositories
│   └── settings/       # App preferences
├── di/                 # Hilt dependency injection modules
├── domain/
│   └── model/          # Domain models
├── navigation/         # Navigation graph
├── ui/
│   ├── components/     # Reusable Compose components
│   ├── detail/         # Game detail screen
│   ├── inventory/      # Main inventory list
│   ├── scan/           # Camera and scan results
│   ├── settings/       # Settings screen
│   ├── stats/          # Statistics screen
│   └── theme/          # Material theme
└── util/               # Utilities and helpers
```

## Contributing

Contributions are welcome! 

## Acknowledgments

- [BoardGameGeek](https://boardgamegeek.com/) for the comprehensive board game database
- [Anthropic](https://anthropic.com/) and [OpenAI](https://openai.com/) for AI vision capabilities
