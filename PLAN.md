# Board Game Cabinet Inventory — PLAN.md

## 0) One-liner
Build an Android app that lets me photograph my board game cabinet, automatically detects the game titles (and ideally editions), deduplicates against my existing library, and maintains an inventory enriched with BoardGameGeek (BGG) data.

---

## 1) Goals (MVP)
- **Capture**: Take one or more photos of a shelf/cabinet section.
- **Detect & Extract**: Automatically identify board games visible in the image and extract:
  - Title (required)
  - Confidence score
  - Optional: edition / year / publisher hints
- **Deduplicate**:
  - If a game already exists in inventory, don’t create a duplicate entry.
  - If ambiguous, prompt the user to confirm the match.
- **Inventory**:
  - List of games with: name, my rating, BGG rating, “played yet” flag, added date, notes.
  - Ability to attach/replace a **nice box photo** later (gallery or camera).
- **BGG enrichment**:
  - Look up the game on BGG and show:
    - BGG average rating
    - BGG ID
    - Year published (nice-to-have in MVP)
- **Offline-first**:
  - Inventory works without internet; enrichment + AI analysis runs when online.

---

## 2) Non-goals (for MVP)
- Barcode scanning / NFC / RFID.
- Full collection management (expansions, sleeves, inserts, condition, price tracking).
- Multi-user cloud sync.
- On-device ML model training.
- Perfect edition-level matching in all cases (we’ll improve iteratively).

---

## 3) Key product decisions
### 3.1 AI service choice (pluggable)
Implement an **AI Provider interface** so we can swap between:
- **Anthropic Claude (vision)** as the default “first attempt” model (good general vision + structured extraction).
- **OpenAI (vision)** as an alternative provider.
- Optional later: specialized OCR + classical CV fallback.

**Why pluggable?**
- Costs, latency, accuracy, and policies evolve.
- You may prefer to run through a specific vendor or cloud.

### 3.2 Two-stage recognition pipeline (recommended)
1) **Text extraction / candidate titles**:
   - Use LLM-vision to extract likely titles + bounding boxes (if possible) + confidence.
   - Optionally also run on-device OCR (ML Kit) as a cheap assist.
2) **Normalization + BGG matching**:
   - Normalize titles (casefold, punctuation, common stopwords).
   - Search BGG for candidate IDs.
   - Pick best match with scoring; ask user when uncertain.

---

## 4) Architecture (Android-first)
### 4.1 Tech stack
- **Android**: Kotlin + Jetpack Compose
- **Local DB**: Room (SQLite)
- **Networking**: Ktor or Retrofit + OkHttp
- **Image handling**: CameraX, Coil
- **Dependency injection**: Hilt (or Koin if preferred)
- **Parsing**: Kotlinx Serialization (JSON), plus XML parser for BGG XML API

### 4.2 Modules (suggested)
- `app/` (UI + navigation)
- `data/` (Room entities/DAOs, repositories)
- `domain/` (use-cases, business rules)
- `ai/` (AI provider interface + implementations)
- `bgg/` (BGG client + mapping)
- `core/` (utils, logging, error handling)

---

## 5) Data model (Room)
### 5.1 Entities
**Game**
- `id` (UUID)
- `title` (string)
- `normalizedTitle` (string)
- `bggId` (int?, nullable)
- `bggRating` (double?, nullable)
- `myRating` (int 1..10?, nullable)
- `played` (bool)
- `nicePhotoUri` (string?, nullable)
- `createdAt`, `updatedAt`

**ScanSession**
- `id` (UUID)
- `createdAt`
- `status` (QUEUED / PROCESSING / DONE / FAILED)

**ScanImage**
- `id` (UUID)
- `scanSessionId`
- `imageUri` (string)
- `createdAt`

**ScanDetection**
- `id` (UUID)
- `scanImageId`
- `rawTitle` (string)
- `confidence` (double)
- `bbox` (optional: x,y,w,h normalized)
- `matchedGameId` (UUID?, nullable)
- `matchType` (AUTO / CONFIRMED / REJECTED / NEEDS_REVIEW)

### 5.2 Dedup key
- Primary: `bggId` (when known)
- Fallback: `normalizedTitle` (with fuzzy matching threshold)

---

## 6) BGG integration plan
### 6.1 Endpoints (typical flow)
- Search by name → get candidate BGG IDs
- Fetch details for chosen ID → extract average rating, year published, etc.

### 6.2 Caching
- Cache BGG responses locally to reduce API hits.
- Update BGG ratings on-demand (pull-to-refresh per game) + optional periodic refresh later.

---

## 7) AI extraction contract (structured output)
### 7.1 Output schema (JSON)
The AI provider must return:
```json
{
  "detections": [
    {
      "title": "Terraforming Mars",
      "confidence": 0.86,
      "bbox": { "x": 0.12, "y": 0.33, "w": 0.41, "h": 0.18 },
      "notes": "Spine text looks clear"
    }
  ],
  "image_quality": {
    "blurry": false,
    "glare": true,
    "too_dark": false
  },
  "suggestions": [
    "Try taking the photo straight-on to reduce perspective distortion."
  ]
}
```

### 7.2 Prompting approach

* Provide the model a clear instruction: “Extract board game box titles visible on spines/fronts.”
* Ask for **only valid JSON**.
* Encourage conservative behavior: if unsure, lower confidence rather than guessing.

---

## 8) UX / Screens (MVP)

1. **Home / Inventory List**

   * Search, sort (A–Z, recently added, played/unplayed)
   * Tap a game → details
2. **Scan**

   * Camera preview (CameraX)
   * Capture single image OR multi-shot session
   * “Analyze” button (uploads/requests)
3. **Scan Results**

   * List of detected titles with confidence
   * For each: auto-match status
   * Actions: Confirm match / Create new / Ignore
4. **Game Details**

   * Title, my rating (slider), played toggle
   * BGG rating display + link-out (optional)
   * Add/replace “nice photo”
5. **Settings**

   * AI provider selection
   * API keys (stored securely)
   * Privacy toggles (e.g., “never store scan images after processing”)

---

## 9) Privacy & security

* Store API keys using Android Keystore / EncryptedSharedPreferences.
* Offer “delete scan photos after analysis” (default ON).
* Clearly label that cabinet photos may contain personal background details.
* Add a redaction hint later (nice-to-have): crop to shelves before upload.

---

## 10) Milestones & tasks

### Milestone A — Project skeleton (1–2 days)

* [ ] Create Android app (Compose, navigation)
* [ ] Set up Room DB + repository pattern
* [ ] Add basic Inventory list + Game details screen
* [ ] CRUD for `Game` (manual add/edit)

### Milestone B — Camera + Scan sessions (2–4 days)

* [ ] CameraX capture
* [ ] Save image locally + create `ScanSession`, `ScanImage`
* [ ] Scan history screen (optional)
* [ ] Basic “Analyze” flow stub (fake results)

### Milestone C — AI provider integration (3–6 days)

* [ ] Define `AiProvider` interface:

  * `analyzeImages(images: List<Uri>): AiDetectionsResult`
* [ ] Implement Provider #1 (default):

  * Vision call + JSON schema validation + retries
* [ ] Robust parsing:

  * “JSON-only” enforcement
  * Fallback: attempt to repair malformed JSON
* [ ] UI for scan results + confirmation workflow

### Milestone D — BGG enrichment + matching (3–6 days)

* [ ] BGG client:

  * search by name
  * fetch details by id
* [ ] Title normalization + fuzzy matching
* [ ] Auto-match strategy:

  * If confidence high AND BGG match score high → auto create/update
  * Else → user confirmation

### Milestone E — Nice photo + ratings + played flag (2–4 days)

* [ ] Add “nice photo” picker + storage
* [ ] My rating control
* [ ] Played/unplayed toggle
* [ ] Show BGG rating on details + list

### Milestone F — Polish & release-ready MVP (3–7 days)

* [ ] Error states + retries
* [ ] Loading indicators + background work (WorkManager)
* [ ] Basic analytics (local only) for detection success rate
* [ ] Export/import inventory (JSON) (nice-to-have)
* [ ] Prepare release build + minimal onboarding

---

## 11) Matching & dedupe rules (initial)

### 11.1 Normalization

* Lowercase
* Remove punctuation
* Collapse whitespace
* Replace common separators (`:`, `-`) with spaces
* Keep numerals (e.g., “7 Wonders”)

### 11.2 Fuzzy match scoring (suggested)

* Token-based similarity (Jaccard / Sørensen–Dice)
* Bonus if BGG search returns exact title match
* Auto-accept if:

  * detection.confidence ≥ 0.80 AND matchScore ≥ 0.90
* Force review if:

  * multiple close matches
  * low image quality flags (blurry/glare)

---

## 12) Testing plan

* **Unit tests**

  * normalization + fuzzy scoring
  * dedupe logic
  * BGG parsing mapping
* **Integration tests**

  * AI provider JSON parsing/validation
  * DB upserts (bggId-based)
* **Golden tests**

  * Keep a small internal set of cabinet photos (local-only) and expected detections.

---

## 13) Observability (developer-friendly)

* Structured logs for:

  * scan session lifecycle
  * AI request/response metadata (no raw images in logs)
  * match decisions + confidence/matchScore
* In-app debug screen (dev builds only):

  * last AI JSON
  * last BGG candidates + scores

---

## 14) Open questions (answer later, don’t block MVP)

* Do we support expansions as separate entries or as tags?
* Do we allow multiple copies / versions?
* Should we support multi-language titles?
* Should we add a “shelf location” field (row/column/cabinet)?

---

## 15) Definition of Done (MVP)

* I can scan a cabinet photo, confirm detections, and my inventory updates without duplicates.
* Each game has: name, played flag, my rating, BGG rating (when matched), and optional nice photo.
* App is stable for a small personal collection (50–300 games) and handles partial scans gracefully.