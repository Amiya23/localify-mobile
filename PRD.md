# Personal Music Player — Product Requirements Document (PRD)

> **Implementation status:** this document describes the intended product. The shipped
> app implements the local library, playback, playlists, favorites and sleep timer only.
> Spotify import, the import review flow, settings and grouped search are not built.
> See `README.md` for what actually exists.

**Project status:** Initial planning  
**Target platform:** Android  
**Primary development approach:** Kotlin + Jetpack Compose  
**Development assistant:** Hermes  
**Distribution:** Private APK / personal use; no Play Store release planned

---

## 1. Product Overview

Personal Music Player is a private, offline-first music application inspired by the usability patterns of modern streaming applications, especially Spotify, but with its own visual identity and interaction design.

The application is intended for personal use. Its main purpose is to give the user a clean library and playback experience for audio files that the user already owns or is legally permitted to download/use.

A major convenience feature is playlist migration: the application should be designed so that a Spotify playlist can be imported as a list of track metadata, after which each track can be matched to an available, legally usable audio source and imported into the local library.

The application must **not** attempt to extract or bypass Spotify's protected audio streams.

---

## 2. Product Goals

### Primary goals

1. Provide a polished personal music-player experience.
2. Support fully offline playback after audio has been imported.
3. Organize a large personal music collection.
4. Make playlist migration practical for large playlists such as 230 tracks.
5. Provide background playback and lock-screen/media notification controls.
6. Establish a clean architecture that is easy to extend.
7. Produce a portfolio-quality Android project.

### Non-goals

- Recreating Spotify's backend or streaming service.
- Circumventing DRM or protected media systems.
- Redistributing copyrighted music.
- Publishing the application through Google Play.
- Building social features such as followers, comments, or public profiles in the first version.
- Copying Spotify's UI 1:1.

---

## 3. Target User

The primary user is the developer/project owner using the application as a private personal music library.

Typical scenario:

> The user has a large Spotify playlist, for example 230 songs, and wants to maintain a local music library containing audio files that the user legally owns or is permitted to use.

---

## 4. Core User Stories

### Library

- As a user, I want to see all imported songs in one library.
- As a user, I want to browse songs by artist and album.
- As a user, I want to favorite songs.
- As a user, I want to search my local library.
- As a user, I want recently added and recently played content to be easy to access.

### Playback

- As a user, I want to play, pause, seek, skip, and go back.
- As a user, I want background playback.
- As a user, I want playback controls from the notification/lock screen.
- As a user, I want shuffle and repeat.
- As a user, I want a playback queue.
- As a user, I want the application to remember playback position where appropriate.

### Playlists

- As a user, I want to create playlists.
- As a user, I want to add/remove songs from playlists.
- As a user, I want to reorder playlist tracks.
- As a user, I want to import a playlist's metadata from Spotify.

### Import

- As a user, I want to paste or select a supported playlist source.
- As a user, I want the application to show the imported track list before processing.
- As a user, I want tracks to be matched against an allowed audio source.
- As a user, I want to review uncertain matches.
- As a user, I want batch processing rather than manually processing every track.
- As a user, I want failed/unavailable tracks clearly identified.

---

## 5. MVP Scope

### P0 — Must Have

#### Home

- Greeting/header area.
- Recently played.
- Recently added.
- Favorite songs shortcut.
- Current mini-player.

#### Library

- All Songs.
- Artists.
- Albums.
- Playlists.
- Search/filter.
- Sort options.

#### Music Player

- Album artwork.
- Track title.
- Artist.
- Seek bar.
- Play/pause.
- Previous/next.
- Shuffle.
- Repeat.
- Queue.
- Background playback.

#### Local Storage

- Local audio files.
- Local metadata database.
- Favorites.
- Playlists.
- Playback history.
- Recently added.

#### Playlist Import

- Import Spotify playlist metadata.
- Display total imported tracks.
- Match status per track.
- Batch processing UI.
- Review uncertain matches.
- Retry failed tracks.
- Import successful tracks into local library.

---

## 6. P1 — Should Have

- Automatic metadata cleanup.
- Duplicate detection.
- Album artwork retrieval where legally/technically appropriate.
- Smart sorting.
- Recently downloaded section.
- Download/import history.
- Storage usage indicator.
- Playlist cover generation.
- "Play all" and "Shuffle all" actions.
- Resume interrupted batch processing.

---

## 7. P2 — Future

- Equalizer integration.
- Crossfade.
- Gapless playback improvements.
- Multiple audio quality options when the source supports them.
- Local backup/export.
- Import/export application database.
- Desktop companion.
- Additional legal audio sources.

---

## 8. Navigation

Primary bottom navigation:

1. Home
2. Search
3. Library

Secondary destinations:

- Now Playing
- Queue
- Artist
- Album
- Playlist
- Import Playlist
- Settings
- Import History

The navigation should remain simple and should not attempt to reproduce Spotify's exact navigation structure.

---

## 9. Playlist Migration Flow

### Step 1 — Select source

User chooses:

`Library → Import Playlist`

### Step 2 — Read playlist metadata

The application obtains track metadata such as:

- Track title
- Artist
- Album
- Duration when available
- Artwork reference when available

### Step 3 — Preview

Show:

- Playlist name
- Track count
- Track list
- Existing local matches
- Matchable tracks
- Uncertain tracks
- Unavailable tracks

### Step 4 — Match

For each track, normalize:

- Case
- Punctuation
- Featuring/remix notation
- Artist naming
- Common title variants

Then search the configured legal/allowed source.

### Step 5 — Review

Example:

| Track | Match | Confidence | Action |
|---|---|---:|---|
| Song A | Song A — Artist A | 99% | Auto |
| Song B | Song B (Live) | 72% | Review |
| Song C | Not found | — | Skip |

### Step 6 — Import

The application processes approved tracks and stores:

- Audio file
- Metadata
- Artwork reference/file where permitted
- Source information
- Import timestamp

### Step 7 — Result

Example:

- 217 imported
- 9 need review
- 4 unavailable

The user can retry or review unresolved tracks.

---

## 10. Data Model

### Song

- id
- title
- artist
- album
- albumArtist
- duration
- localUri
- artworkUri
- sourceType
- sourceReference
- dateAdded
- lastPlayed
- playCount
- isFavorite

### Playlist

- id
- name
- description
- artworkUri
- dateCreated
- dateModified

### PlaylistSong

- playlistId
- songId
- position

### PlaybackState

- currentSongId
- positionMs
- shuffleEnabled
- repeatMode
- queue
- lastUpdated

### ImportJob

- id
- playlistName
- totalTracks
- processedTracks
- successfulTracks
- failedTracks
- pendingReviewTracks
- status
- createdAt
- updatedAt

### ImportTrack

- importJobId
- originalTitle
- originalArtist
- originalAlbum
- matchedTitle
- matchedArtist
- matchedSource
- confidence
- status
- errorMessage

---

## 11. Technical Requirements

### Android

- Kotlin
- Jetpack Compose
- Material 3
- Coroutines
- Flow
- ViewModel
- Navigation
- Room
- DataStore
- WorkManager
- Media3 / ExoPlayer
- Coil

### Architecture

Use a clean, maintainable layered architecture:

- UI
- ViewModel/presentation
- Domain
- Data
- Local database
- Media/player
- Import subsystem

Prefer dependency inversion and repository interfaces.

---

## 12. Offline-First Requirements

The core library and playback experience must work without an internet connection after content has been imported.

Offline functionality:

- Browse library
- Search library
- Play songs
- Play playlists
- Favorites
- Queue
- Playback history
- Metadata

Network should only be necessary for operations that actually require it, such as importing playlist metadata or resolving a new external source.

---

## 13. Background Playback

The player must continue when:

- The application is minimized.
- The screen is locked.
- The user switches applications.

Use Android's media playback architecture rather than keeping playback tied to an Activity.

The player should expose standard media actions through the notification/lock screen.

---

## 14. Design Requirements

### Visual identity

Primary visual direction:

- Red
- Black
- Dark neutral surfaces
- White/light text
- Muted gray secondary text

### Explicit constraints

- **No emojis anywhere in the application UI.**
- **No gradients.**
- Do not copy Spotify's interface 100%.
- Spotify is a reference for usability and information hierarchy, not a visual template to duplicate.
- Prefer a distinct red/black visual identity.
- Use restrained use of red for primary actions, active states, progress, and important accents.
- Avoid making every element red.

### Design character

The app should feel:

- Modern
- Dark
- Premium
- Focused
- Fast
- Minimal
- Music-oriented

Avoid:

- Excessive cards
- Excessive rounded containers
- Decorative gradients
- Visual clutter
- Giant typography everywhere
- Unnecessary animations

---

## 15. Accessibility

- Adequate text contrast.
- Touch targets appropriate for mobile.
- Content descriptions for meaningful images/icons.
- Do not rely only on color to communicate state.
- Scalable text should remain usable.

---

## 16. Performance

The app should remain responsive with at least:

- 1,000+ songs
- 100+ playlists
- Large artwork collections

Large lists should use lazy rendering.

Database operations should not run on the main thread.

Artwork should be cached.

Batch imports should be resumable.

---

## 17. Error Handling

Every import operation should have explicit states:

- Pending
- Searching
- Matched
- Downloading/importing
- Completed
- Needs review
- Failed
- Skipped

Errors should be actionable and human-readable.

Do not expose raw stack traces to the user.

---

## 18. Security and Legal Boundaries

The application is private-use software.

It must not:

- Circumvent DRM.
- Extract protected Spotify audio.
- Bypass access controls.
- Redistribute copyrighted files.

External-source integration should be implemented only for sources and content that permit the intended use.

The GitHub repository should contain source code and documentation, not copyrighted music files.

---

## 19. Acceptance Criteria — MVP

### Playback

- [ ] User can play a locally imported song.
- [ ] Pause/resume works.
- [ ] Seek works.
- [ ] Previous/next works.
- [ ] Shuffle works.
- [ ] Repeat works.
- [ ] Queue works.
- [ ] Background playback works.
- [ ] Notification media controls work.

### Library

- [ ] Songs appear automatically after import.
- [ ] Search works.
- [ ] Favorites work.
- [ ] Artists and albums can be browsed.
- [ ] Playlists can be created and edited.

### Import

- [ ] Playlist metadata can be imported.
- [ ] Large playlists can be processed in batches.
- [ ] Progress is visible.
- [ ] Match confidence is displayed.
- [ ] Uncertain matches can be reviewed.
- [ ] Failed tracks can be retried.
- [ ] Completed tracks appear in the local library.

### UX

- [ ] No emoji in UI.
- [ ] No gradients.
- [ ] Red/black visual identity is consistent.
- [ ] UI is inspired by modern music apps without being a Spotify clone.
- [ ] App remains usable with a large library.

---

## 20. Development Phases

### Phase 1 — Foundation

- Create Android project.
- Configure Compose.
- Configure architecture.
- Create theme.
- Create navigation.
- Create Room schema.

### Phase 2 — Local Player

- Import local audio.
- Build Media3 player.
- Background service.
- Notification controls.
- Mini-player.
- Now Playing.

### Phase 3 — Library

- Songs.
- Artists.
- Albums.
- Favorites.
- Search.
- Recently played.

### Phase 4 — Playlists

- Create/edit/delete playlist.
- Add/remove songs.
- Reorder tracks.
- Playlist playback.

### Phase 5 — Playlist Import

- Spotify metadata import.
- Import preview.
- Matching engine abstraction.
- Batch processing.
- Review flow.
- Import history.

### Phase 6 — Polish

- Animation refinement.
- Loading/error states.
- Empty states.
- Accessibility.
- Performance.
- Testing.

### Phase 7 — Release

- Signed APK.
- GitHub repository.
- README.
- Screenshots.
- Architecture documentation.
- Changelog.
