# Personal Music Player — Design Specification

> **Implementation status:** the colour system, typography and the dark-only theme are
> implemented. Several sections below are still aspirational: §7 grouped search, §10/§12
> drag reorder, §13 playlist import, §20 motion and most of the §21 component list.
> `README.md` lists what is actually in the build.

## 1. Design Direction

The application takes inspiration from the usability and information hierarchy of modern music applications, with Spotify as one reference point.

It must **not** reproduce Spotify's interface 1:1.

The visual identity is intentionally different:

- Dominant black/dark surfaces
- Red accent system
- White primary text
- Gray secondary text
- No gradients
- No emojis
- Strong album artwork
- Clean typography
- Compact but comfortable controls

The design should communicate:

> Personal. Dark. Fast. Focused on music.

---

## 2. Color System

Use a flat color system. Do not use gradients.

Suggested tokens:

```text
Background Primary:     #0B0B0B
Background Secondary:   #121212
Surface:                #181818
Surface Elevated:       #202020

Primary Red:            #E5092F
Primary Red Pressed:    #B80724
Primary Red Soft:       #7F0A20

Text Primary:           #FFFFFF
Text Secondary:         #B3B3B3
Text Muted:             #777777

Divider:                #2A2A2A
Success:                #4CAF50
Warning:                #FFB020
Error:                  #E5484D
```

These are starting tokens, not rigid requirements. Keep the overall palette red/black and maintain sufficient contrast.

Do not introduce blue/purple gradients or rainbow accent systems.

---

## 3. Typography

Use a modern sans-serif typeface available through the Android system/design stack.

Hierarchy:

```text
Screen Title       28–32sp / Bold
Section Title      20–24sp / Bold
Track Title        15–17sp / Medium
Artist/Subtitle    13–15sp / Regular
Metadata           12–13sp / Regular
Button Label       14–15sp / Medium
```

Typography should be expressive through weight and spacing rather than decorative effects.

---

## 4. Iconography

Use one consistent icon family.

Preferred characteristics:

- Simple
- Geometric
- Familiar
- Mostly outlined or clean filled forms
- Consistent stroke weight

Do not use emoji characters as UI icons.

Examples:

- Search icon
- Play
- Pause
- Skip next
- Skip previous
- Shuffle
- Repeat
- Favorite
- More
- Queue
- Download/import
- Settings
- Back

---

## 5. Global Layout

### Bottom navigation

Three primary destinations:

```text
┌──────────────────────────────────────┐
│                                      │
│             Screen content           │
│                                      │
├──────────────────────────────────────┤
│     Home      Search      Library    │
└──────────────────────────────────────┘
```

Use the red accent for the active destination.

The bar persists on every browsing surface, including the detail screens reached from a
tab (playlist, album, artist, favorites). The active item is the tab the user came from, so
opening a playlist from Library keeps Library lit and gives a one-tap way back to Home or
Search. The bar is hidden only on full-screen playback (Now Playing, Queue) and on the
"add songs" picker, which is a focused task with its own Add action.

Avoid a permanent oversized navigation bar.

---

# 6. Home Screen

## Purpose

The Home screen is a personalized launch point, not a dashboard full of statistics.

### Structure

```text
┌──────────────────────────────────────┐
│ Good evening                         │
│                                      │
│ Recently Played                      │
│                                      │
│ [cover] Track A       [cover] Track B│
│        Artist A              Artist B│
│                                      │
│ Recently Added                       │
│ ┌──────────────────────────────────┐ │
│ │ cover  Track Name          3:42 │ │
│ │        Artist Name              │ │
│ ├──────────────────────────────────┤ │
│ │ cover  Another Track       4:01 │ │
│ │        Artist Name              │ │
│ └──────────────────────────────────┘ │
│                                      │
│ Favorites                            │
│ [cover] Track                       │
│                                      │
├──────────────────────────────────────┤
│ Home       Search        Library     │
└──────────────────────────────────────┘
```

### Notes

- Use horizontal sections only when they improve discovery.
- Avoid excessive carousels.
- Recent tracks should be immediately playable.
- The mini-player sits above bottom navigation when active.

---

# 7. Search Screen

### Initial state

```text
┌──────────────────────────────────────┐
│ Search                               │
│                                      │
│ ┌──────────────────────────────────┐ │
│ │ Search songs, artists, albums    │ │
│ └──────────────────────────────────┘ │
│                                      │
│ Your Library                         │
│                                      │
│ Recently searched / suggested items  │
│                                      │
├──────────────────────────────────────┤
│ Home       Search        Library     │
└──────────────────────────────────────┘
```

### Search result state

Group results:

1. Songs
2. Artists
3. Albums
4. Playlists

Keep the local-library search fast and separate from network/import searches.

---

# 8. Library Screen

The Library is the central collection-management area.

### Header

```text
Library                         [Search]
```

### Filters

```text
All     Playlists     Artists     Albums
```

### Song list

```text
[cover] Track Name
        Artist Name                  ⋮

[cover] Track Name
        Artist Name                  ⋮
```

Use artwork at approximately 48–56dp in compact lists.

Do not place every list item inside a large rounded card.

---

# 9. Playlist Detail

```text
┌──────────────────────────────────────┐
│ ←                                    │
│                                      │
│             [Playlist Cover]         │
│                                      │
│             My Playlist              │
│             230 songs                │
│                                      │
│       [Play]        [Shuffle]        │
│                                      │
│ [cover] Song A                 ⋮     │
│        Artist A                      │
│                                      │
│ [cover] Song B                 ⋮     │
│        Artist B                      │
└──────────────────────────────────────┘
```

The playlist header should be visually strong without becoming a copy of Spotify's playlist page.

---

# 10. Now Playing

Now Playing should be the strongest visual screen.

### Layout

```text
┌──────────────────────────────────────┐
│ ←                              ⋮     │
│                                      │
│                                      │
│          ┌──────────────────┐        │
│          │                  │        │
│          │   ALBUM ART      │        │
│          │                  │        │
│          └──────────────────┘        │
│                                      │
│ Track Name                      ♡    │
│ Artist Name                          │
│                                      │
│ ─────────────●─────────────────────  │
│ 1:32                         3:45    │
│                                      │
│       ◀        ▶        ▶            │
│                                      │
│     shuffle                 repeat   │
│                                      │
│ ──────────────────────────────────── │
│ Queue                                │
└──────────────────────────────────────┘
```

### Artwork

- Large.
- Square.
- Strong visual focus.
- No gradient overlays.
- Use subtle elevation/shadow only if needed.

---

# 11. Mini Player

When audio is active:

```text
┌──────────────────────────────────────┐
│ [cover] Track Name          ▶    ⋮  │
│         Artist Name                 │
├──────────────────────────────────────┤
│ Home       Search        Library     │
└──────────────────────────────────────┘
```

The mini-player must remain compact and never obscure the main navigation.

---

# 12. Queue

Queue should feel like a practical control surface.

```text
Queue

Now Playing
[cover] Current Track
        Artist

Next

[cover] Track A                 ⋮
[cover] Track B                 ⋮
[cover] Track C                 ⋮
```

Support:

- Drag reorder
- Remove
- Play next
- Clear queue

---

# 13. Spotify Playlist Import

This is a key differentiating feature.

## Import entry

```text
Library
   ↓
Import Playlist
```

## Import screen

```text
Import Playlist

Playlist source
┌────────────────────────────────────┐
│ Paste playlist link or source      │
└────────────────────────────────────┘

[Continue]
```

## Preview

```text
My Playlist
230 songs

217 ready
9 review
4 unavailable

[Import Ready Tracks]

Track list

✓ Song A       Artist A
✓ Song B       Artist B
? Song C       Artist C
× Song D       Artist D
```

Use iconography and text states rather than color alone.

---

# 14. Match Review

For uncertain results:

```text
Review Match

Original
Song Name
Artist Name

Possible match

Song Name (Live)
Artist Name

Confidence: 72%

[Use This Match]
[Search Again]
[Skip]
```

The review interface should make the decision obvious.

---

# 15. Import Progress

```text
Importing My Playlist

217 of 230

████████████████░░░░

Completed       183
In progress       1
Needs review      9
Failed            4

Track Name
Artist Name

[Run in Background]
```

Use a solid progress indicator. Do not use gradient progress bars.

---

# 16. Import Complete

```text
Import Complete

217 songs added to your library.

217 completed
9 need review
4 unavailable

[Review 9 Tracks]
[Done]
```

---

# 17. Empty States

Empty states should be informative and minimal.

Example:

```text
Your library is empty

Import your first playlist or
add local audio files to get started.

[Import Playlist]
[Add Local Music]
```

Do not use emoji or decorative illustrations unless a custom visual system is later introduced.

---

# 18. Loading States

Prefer skeleton placeholders for content-heavy screens.

Avoid large generic spinners when the loading operation has meaningful progress.

For import operations, always show actual progress when available.

---

# 19. Interaction Principles

### Tap

Primary interaction.

### Long press

Use sparingly for:

- Add to queue
- Add to playlist
- Multi-select

### Swipe

Use only when discoverable and useful, such as queue management.

### Bottom sheets

Appropriate for:

- Song actions
- Playlist actions
- Queue actions

Do not turn every interaction into a bottom sheet.

---

# 20. Motion

Motion should be subtle.

Use animation for:

- Mini-player expansion
- Screen transitions
- Play/pause state
- Queue changes
- Import progress updates

Avoid:

- Bouncy animations everywhere
- Large parallax effects
- Excessive motion
- Decorative animations

No animation should prevent immediate interaction.

---

# 21. Component System

Create reusable Compose components:

```text
AppTopBar
BottomNavigationBar
SongRow
CompactSongRow
AlbumCard
ArtistRow
PlaylistCard
MiniPlayer
PrimaryButton
SecondaryButton
IconButton
SectionHeader
SearchField
ProgressIndicator
EmptyState
ErrorState
LoadingState
QueueItem
ImportStatusBadge
```

Components should use theme tokens rather than hardcoded colors wherever practical.

---

# 22. Design Rules for Hermes

Hermes must follow these rules throughout implementation:

1. Do not introduce emojis into UI text.
2. Do not use gradients.
3. Do not copy Spotify screens directly.
4. Do not copy Spotify logos, proprietary assets, or branding.
5. Use the red/black design system consistently.
6. Prefer flat surfaces.
7. Keep red as an accent, not the entire background.
8. Use album artwork as the primary visual element.
9. Keep lists dense enough for practical music browsing.
10. Keep controls discoverable and thumb-friendly.
11. Maintain consistent spacing and typography.
12. Build reusable Compose components rather than duplicating UI code.
13. Keep business logic out of composables.
14. Preserve offline-first behavior.
