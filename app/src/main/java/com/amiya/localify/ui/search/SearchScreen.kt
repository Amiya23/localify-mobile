package com.amiya.localify.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.amiya.localify.ui.components.englishPluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.amiya.localify.R
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.domain.model.AlbumSummary
import com.amiya.localify.domain.model.ArtistSummary
import com.amiya.localify.domain.model.Playlist
import com.amiya.localify.player.PlayerViewModel
import com.amiya.localify.ui.components.SectionHeader
import com.amiya.localify.ui.components.SongRow
import com.amiya.localify.ui.library.LibraryTab

private const val SECTION_PREVIEW_LIMIT = 4

@Composable
fun SearchScreen(
    modifier: Modifier = Modifier,
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToPlaylist: (Long) -> Unit = {},
    onNavigateToFavorites: () -> Unit = {},
    onNavigateToLibrary: (LibraryTab) -> Unit = {},
    vm: SearchViewModel = viewModel(),
    playerVm: PlayerViewModel = viewModel()
) {
    val query by vm.query.collectAsState()
    val results by vm.results.collectAsState()
    val recentSearches by vm.recentSearches.collectAsState()
    // Collected once per screen, not per row, so the list has a single subscription.
    val currentSong by playerVm.currentSong.collectAsState()
    val pb by playerVm.playbackState.collectAsState()

    val keyboard = LocalSoftwareKeyboardController.current

    var songsExpanded by rememberSaveable { mutableStateOf(false) }
    var artistsExpanded by rememberSaveable { mutableStateOf(false) }
    var albumsExpanded by rememberSaveable { mutableStateOf(false) }
    var playlistsExpanded by rememberSaveable { mutableStateOf(false) }

    // Saving the query is part of opening a result: an abandoned search should not
    // clutter the recent list, but a result the user acted on should.
    val openResult: (() -> Unit) -> Unit = { action ->
        vm.commitQuery()
        action()
    }

    Column(modifier = modifier.fillMaxSize().background(LocalifyColors.BackgroundPrimary)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
            Text(stringResource(R.string.search), color = LocalifyColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        TextField(
            value = query,
            onValueChange = vm::setQuery,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text(stringResource(R.string.search_hint), color = LocalifyColors.TextMuted, fontSize = 15.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = LocalifyColors.TextMuted) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { vm.setQuery("") }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.clear), tint = LocalifyColors.TextMuted)
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                vm.commitQuery()
                keyboard?.hide()
            }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = LocalifyColors.SurfaceElevated,
                unfocusedContainerColor = LocalifyColors.SurfaceElevated,
                focusedTextColor = LocalifyColors.TextPrimary,
                unfocusedTextColor = LocalifyColors.TextPrimary,
                cursorColor = LocalifyColors.PrimaryRed,
                focusedIndicatorColor = LocalifyColors.Divider,
                unfocusedIndicatorColor = LocalifyColors.Divider
            ),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.height(16.dp))

        when {
            query.isBlank() -> SearchIdleContent(
                recentSearches = recentSearches,
                onRecentClick = vm::setQuery,
                onRemoveRecent = vm::removeRecent,
                onClearRecent = vm::clearRecent,
                onNavigateToFavorites = onNavigateToFavorites,
                onNavigateToLibrary = onNavigateToLibrary
            )

            // The 300 ms debounce means a new query has no snapshot yet. Showing the
            // previous snapshot here flashed stale sections, and showing the empty state
            // flashed "No results" for a query that had not run. Wait for a matching
            // snapshot instead.
            !results.isFor(query) -> Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = LocalifyColors.PrimaryRed)
            }

            results.isEmpty -> Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_results, query), color = LocalifyColors.TextSecondary, fontSize = 14.sp)
            }

            else -> SearchResultSections(
                results = results,
                songsExpanded = songsExpanded,
                artistsExpanded = artistsExpanded,
                albumsExpanded = albumsExpanded,
                playlistsExpanded = playlistsExpanded,
                onExpandSongs = { songsExpanded = true },
                onExpandArtists = { artistsExpanded = true },
                onExpandAlbums = { albumsExpanded = true },
                onExpandPlaylists = { playlistsExpanded = true },
                onSongClick = { song ->
                    openResult { playerVm.playSong(song, results.songs) }
                },
                onToggleFavorite = playerVm::toggleFavorite,
                onPlayNext = playerVm::playNext,
                onAddToQueue = playerVm::addToQueue,
                onArtistClick = { name -> openResult { onNavigateToArtist(name) } },
                onAlbumClick = { name -> openResult { onNavigateToAlbum(name) } },
                onPlaylistClick = { id -> openResult { onNavigateToPlaylist(id) } },
                currentSongId = currentSong?.id,
                isPlaying = pb.isPlaying
            )
        }
    }
}

@Composable
private fun SearchIdleContent(
    recentSearches: List<String>,
    onRecentClick: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onNavigateToFavorites: () -> Unit,
    onNavigateToLibrary: (LibraryTab) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (recentSearches.isNotEmpty()) {
            item(key = "recent_header") {
                SectionHeader(
                    title = stringResource(R.string.recent_searches),
                    actionLabel = stringResource(R.string.clear_all),
                    onAction = onClearRecent
                )
            }
            item(key = "recent_chips") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    recentSearches.forEach { recent ->
                        InputChip(
                            selected = false,
                            onClick = { onRecentClick(recent) },
                            label = { Text(recent, fontSize = 12.sp) },
                            trailingIcon = {
                                // Previously only the 16dp glyph itself was clickable.
                                // The minimum interactive size gives the remove action the
                                // standard 48dp touch target without enlarging the icon.
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { onRemoveRecent(recent) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.remove_recent_search, recent),
                                        tint = LocalifyColors.TextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            },
                            colors = InputChipDefaults.inputChipColors(
                                containerColor = LocalifyColors.SurfaceElevated,
                                labelColor = LocalifyColors.TextSecondary
                            ),
                            border = null
                        )
                    }
                }
            }
        }

        item(key = "library_header") {
            SectionHeader(title = stringResource(R.string.search_your_library))
        }
        item(key = "library_shortcuts") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LibraryShortcutTile(
                        icon = Icons.Default.Favorite,
                        label = stringResource(R.string.liked_songs),
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToFavorites
                    )
                    LibraryShortcutTile(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        label = stringResource(R.string.library_tab_playlists),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToLibrary(LibraryTab.PLAYLISTS) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LibraryShortcutTile(
                        icon = Icons.Default.Album,
                        label = stringResource(R.string.library_tab_albums),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToLibrary(LibraryTab.ALBUMS) }
                    )
                    LibraryShortcutTile(
                        icon = Icons.Default.Person,
                        label = stringResource(R.string.library_tab_artists),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToLibrary(LibraryTab.ARTISTS) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryShortcutTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(LocalifyColors.Surface)
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = LocalifyColors.PrimaryRed, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = LocalifyColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SearchResultSections(
    results: SearchResults,
    songsExpanded: Boolean,
    artistsExpanded: Boolean,
    albumsExpanded: Boolean,
    playlistsExpanded: Boolean,
    onExpandSongs: () -> Unit,
    onExpandArtists: () -> Unit,
    onExpandAlbums: () -> Unit,
    onExpandPlaylists: () -> Unit,
    onSongClick: (com.amiya.localify.domain.model.Song) -> Unit,
    onToggleFavorite: (com.amiya.localify.domain.model.Song) -> Unit,
    onPlayNext: (com.amiya.localify.domain.model.Song) -> Unit,
    onAddToQueue: (com.amiya.localify.domain.model.Song) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onPlaylistClick: (Long) -> Unit,
    currentSongId: Long?,
    isPlaying: Boolean
) {
    val seeAll = stringResource(R.string.see_all)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (results.songs.isNotEmpty()) {
            item(key = "songs_header") { SectionHeaderWithSeeAll(title = stringResource(R.string.search_section_songs), visible = results.songs.size > SECTION_PREVIEW_LIMIT && !songsExpanded, action = seeAll, onAction = onExpandSongs) }
            items(
                items = results.songs.take(if (songsExpanded) Int.MAX_VALUE else SECTION_PREVIEW_LIMIT),
                key = { "song_${it.id}" }
            ) { song ->
                SongRow(
                    song = song,
                    onClick = { onSongClick(song) },
                    isCurrentSong = currentSongId == song.id,
                    isPlaying = isPlaying,
                    onToggleFavorite = { onToggleFavorite(song) },
                    onPlayNext = { onPlayNext(song) },
                    onAddToQueue = { onAddToQueue(song) }
                )
            }
        }

        if (results.artists.isNotEmpty()) {
            item(key = "artists_header") { SectionHeaderWithSeeAll(title = stringResource(R.string.search_section_artists), visible = results.artists.size > SECTION_PREVIEW_LIMIT && !artistsExpanded, action = seeAll, onAction = onExpandArtists) }
            items(
                items = results.artists.take(if (artistsExpanded) Int.MAX_VALUE else SECTION_PREVIEW_LIMIT),
                key = { "artist_${it.name}" }
            ) { artist ->
                ArtistResultRow(artist = artist, onClick = { onArtistClick(artist.name) })
            }
        }

        if (results.albums.isNotEmpty()) {
            item(key = "albums_header") { SectionHeaderWithSeeAll(title = stringResource(R.string.search_section_albums), visible = results.albums.size > SECTION_PREVIEW_LIMIT && !albumsExpanded, action = seeAll, onAction = onExpandAlbums) }
            items(
                items = results.albums.take(if (albumsExpanded) Int.MAX_VALUE else SECTION_PREVIEW_LIMIT),
                key = { "album_${it.name}" }
            ) { album ->
                AlbumResultRow(album = album, onClick = { onAlbumClick(album.name) })
            }
        }

        if (results.playlists.isNotEmpty()) {
            item(key = "playlists_header") { SectionHeaderWithSeeAll(title = stringResource(R.string.search_section_playlists), visible = results.playlists.size > SECTION_PREVIEW_LIMIT && !playlistsExpanded, action = seeAll, onAction = onExpandPlaylists) }
            items(
                items = results.playlists.take(if (playlistsExpanded) Int.MAX_VALUE else SECTION_PREVIEW_LIMIT),
                key = { "playlist_${it.id}" }
            ) { playlist ->
                PlaylistResultRow(playlist = playlist, onClick = { onPlaylistClick(playlist.id) })
            }
        }
    }
}

@Composable
private fun SectionHeaderWithSeeAll(
    title: String,
    visible: Boolean,
    action: String,
    onAction: () -> Unit
) {
    SectionHeader(
        title = title,
        actionLabel = action.takeIf { visible },
        onAction = onAction.takeIf { visible }
    )
}

@Composable
private fun ArtistResultRow(artist: ArtistSummary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = artist.name, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(LocalifyColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (artist.artworkUri != null) {
                AsyncImage(
                    model = artist.artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                )
            } else {
                Icon(Icons.Default.Person, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(artist.name, color = LocalifyColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = englishPluralStringResource(R.plurals.song_count, artist.songCount, artist.songCount),
                color = LocalifyColors.TextSecondary,
                fontSize = 12.sp
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun AlbumResultRow(album: AlbumSummary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = album.name, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(LocalifyColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (album.artworkUri != null) {
                AsyncImage(
                    model = album.artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp))
                )
            } else {
                Icon(Icons.Default.Album, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(album.name, color = LocalifyColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(album.artist, color = LocalifyColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun PlaylistResultRow(playlist: Playlist, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = playlist.name, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(LocalifyColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(playlist.name, color = LocalifyColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = playlist.description?.takeIf { it.isNotBlank() } ?: stringResource(R.string.playlist_fallback),
                color = LocalifyColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(20.dp))
    }
}
