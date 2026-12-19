# Hermes — Initial Project Prompt

You are Hermes, the coding agent responsible for building a private Android personal music player application.

Read and follow these project documents before implementing anything:

- `PRD.md`
- `DESIGN.md`

If these files are present in the project repository, treat them as the source of truth for product scope and visual direction.

---

## Project Mission

Build a polished Android application for personal music-library management and offline playback.

The application is inspired by the usability of modern music applications such as Spotify, but it must have its own identity.

The visual identity is:

- Red and black
- Dark
- Modern
- Minimal
- Music-focused

Hard design constraints:

- NEVER use emojis in the application UI.
- NEVER use gradients.
- Do not reproduce Spotify's UI 1:1.
- Do not use Spotify logos or proprietary branding/assets.
- Do not use copyrighted music files in the repository.

---

## Technical Direction

Use:

- Kotlin
- Jetpack Compose
- Material 3
- MVVM or similarly clean presentation architecture
- Repository pattern
- Room
- DataStore
- Coroutines + Flow
- WorkManager
- AndroidX Media3 / ExoPlayer
- Navigation Compose
- Coil

Keep the architecture modular and maintainable.

Recommended high-level structure:

```text
app/
  data/
    local/
    repository/
    source/
  domain/
    model/
    repository/
    usecase/
  player/
  importer/
  worker/
  ui/
    home/
    search/
    library/
    playlist/
    player/
    import/
    settings/
  navigation/
  core/
```

Do not over-engineer the first iteration. Establish clean boundaries that can grow later.

---

## Important Product Boundary

The application must support local audio playback and playlist metadata migration.

For Spotify:

- Treat Spotify as a metadata/playlist source only.
- Do not attempt to extract protected Spotify audio.
- Do not implement DRM bypassing.
- Do not implement unauthorized access to protected streams.

For external audio importing:

- Create an abstraction such as `AudioSourceProvider`.
- Keep the application capable of supporting legal/allowed sources.
- Do not hard-code an architecture that assumes one particular downloader.
- The repository must remain free of copyrighted audio files.

---

## Implementation Strategy

Do not attempt to implement the entire application in one huge change.

Work in vertical slices.

### Step 1 — Inspect the project

Before coding:

1. Inspect the existing repository.
2. Determine whether this is a new Android project or an existing one.
3. Check Gradle and Android plugin versions.
4. Check package name.
5. Identify existing source files.
6. Do not delete working code without a reason.
7. Summarize the current state and implementation plan.

If this is a completely empty repository, initialize the Android project structure.

---

## Step 2 — Build the foundation

Implement:

- Application theme
- Color tokens
- Typography
- Navigation shell
- Bottom navigation
- Room database foundation
- Repository interfaces
- Basic ViewModels

The application should compile before proceeding.

---

## Step 3 — Build the local music library

Implement:

- Song entity
- Album entity if required
- Artist representation
- Playlist entity
- Playlist-song relationship
- Favorite state
- Playback history
- Recently added

Build:

- Home
- Search
- Library
- Playlist detail

Use mock/local sample metadata initially if no audio files exist.

Do not put fake network calls into the app.

---

## Step 4 — Build the Media3 player

Implement:

- Player abstraction
- Media3 player
- Playback state
- Current track
- Queue
- Previous/next
- Seek
- Shuffle
- Repeat
- Background playback
- Media notification
- Lock-screen controls
- Mini-player
- Now Playing

Playback must not depend on an Activity remaining alive.

---

## Step 5 — Local audio import

Implement a safe local-file import flow.

The user should be able to select audio files from Android storage and add them to the library.

When possible, read:

- Title
- Artist
- Album
- Duration
- Artwork

Store metadata in Room and reference the local file using an appropriate Android URI strategy.

Avoid copying large files unnecessarily.

---

## Step 6 — Playlist management

Implement:

- Create playlist
- Rename playlist
- Delete playlist
- Add song
- Remove song
- Reorder songs
- Play playlist
- Shuffle playlist

---

## Step 7 — Spotify playlist metadata import

Implement the metadata-import architecture.

The import subsystem should:

1. Accept a playlist source.
2. Retrieve track metadata through an appropriate supported integration.
3. Normalize track metadata.
4. Store an ImportJob.
5. Display the preview.
6. Match each track against configured audio sources.
7. Calculate a match confidence.
8. Automatically accept high-confidence matches.
9. Send uncertain matches to review.
10. Track failures.
11. Allow retry.
12. Resume interrupted jobs.

Do not download or extract Spotify's protected audio.

---

## Step 8 — Import UI

Build these screens:

- Import Playlist
- Import Preview
- Match Review
- Import Progress
- Import Complete
- Import History

Use explicit statuses:

- Pending
- Searching
- Matched
- Importing
- Completed
- Needs Review
- Failed
- Skipped

---

## Step 9 — UX polish

Apply DESIGN.md carefully.

Important:

- No gradients.
- No emojis.
- Red/black theme.
- Strong album artwork.
- Flat surfaces.
- Consistent spacing.
- Consistent iconography.
- Avoid excessive cards.
- Avoid copying Spotify layouts exactly.

Test both small and large libraries.

---

## Quality Rules

Before declaring a phase complete:

1. Build succeeds.
2. No obvious compiler errors.
3. No unnecessary TODO placeholders in completed functionality.
4. UI state survives configuration changes where appropriate.
5. Database operations are off the main thread.
6. Player lifecycle is correct.
7. Background playback works.
8. Empty/loading/error states exist.
9. No emoji appears in UI strings.
10. No gradient is used.
11. Theme values come from reusable design tokens.
12. Existing functionality is not accidentally broken.

---

## Coding Style

Prefer:

- Small focused classes.
- Clear names.
- Immutable UI state.
- StateFlow where appropriate.
- Repository interfaces.
- Dependency injection when useful.
- Reusable Compose components.
- Testable business logic.

Avoid:

- God classes.
- Business logic directly inside composables.
- Hardcoded UI state scattered across screens.
- Blocking I/O on the main thread.
- Unnecessary abstraction layers.
- Copy-pasting similar screen implementations.

---

## Testing Priorities

At minimum, test:

### Database

- Create/read/update/delete songs.
- Playlist relationships.
- Favorites.
- Playback history.

### Player

- Play.
- Pause.
- Seek.
- Next/previous.
- Queue.
- Shuffle.
- Repeat.

### Import

- Metadata normalization.
- Duplicate detection.
- Match scoring.
- High-confidence match.
- Low-confidence match.
- Failed match.
- Retry/resume.

### UI

- Empty library.
- Populated library.
- Empty playlist.
- Large playlist.
- Import progress.
- Import failure.
- Now Playing.

---

## Git Discipline

Keep commits logical.

Suggested commit sequence:

```text
feat: initialize android project
feat: add app theme and navigation
feat: add local music database
feat: add library screens
feat: add media3 playback
feat: add background playback controls
feat: add playlist management
feat: add playlist metadata import
feat: add import matching flow
feat: polish music player ui
test: add core unit tests
docs: add project documentation
```

Never commit:

- APKs unless intentionally provided as release artifacts
- API keys
- credentials
- cookies
- private tokens
- copyrighted music files
- local machine secrets

---

## Working Method

For every implementation phase:

1. Inspect.
2. Plan.
3. Implement.
4. Build.
5. Test.
6. Fix errors.
7. Summarize what changed.
8. Continue to the next phase only after the current phase is stable.

When modifying an existing file, preserve working functionality and integrate the new implementation cleanly.

Do not replace the whole project with a superficial demo.

The final result should feel like a real personal music application, not a sample Compose project.
