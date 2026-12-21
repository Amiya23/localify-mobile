package com.amiya.localify.ui.library

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.domain.model.MusicPlaceholders
import com.amiya.localify.domain.model.Playlist
import com.amiya.localify.domain.model.PlaylistValidation
import com.amiya.localify.domain.model.Song
import com.amiya.localify.importer.LocalAudioImporter
import com.amiya.localify.importer.MediaStoreScanner
import com.amiya.localify.player.PlayerViewModel
import com.amiya.localify.ui.album.AlbumIndexGrid
import com.amiya.localify.ui.album.AlbumIndexViewModel
import com.amiya.localify.ui.artist.ArtistIndexList
import com.amiya.localify.ui.artist.ArtistIndexViewModel
import com.amiya.localify.ui.components.SongRow
import com.amiya.localify.ui.favorites.LikedSongsCard
import com.amiya.localify.ui.import.LocalImportViewModel
import com.amiya.localify.ui.components.englishPluralStringResource
import androidx.compose.ui.res.stringResource
import com.amiya.localify.R

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    onNavigateToSearch: () -> Unit = {},
    onNavigateToPlaylist: (Long) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToFavorites: () -> Unit = {},
    tabArg: String = LibraryTab.ALL.arg,
    vm: LibraryViewModel = viewModel(),
    playerVm: PlayerViewModel = viewModel(),
    importVm: LocalImportViewModel = viewModel(),
    scanVm: MediaStoreScanViewModel = viewModel(),
    folderVm: FolderScanViewModel = viewModel(),
    artistVm: ArtistIndexViewModel = viewModel(),
    albumVm: AlbumIndexViewModel = viewModel()
) {
    val songs by vm.songs.collectAsState()
    val sort by vm.sort.collectAsState()
    val filterQuery by vm.query.collectAsState()
    val playlists by vm.playlists.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val artists by artistVm.artists.collectAsState()
    val albums by albumVm.albums.collectAsState()
    // Tab is UI state: it must survive rotation, but the data flows keep running.
    // [appliedTabArg] prevents the deep-link argument from overwriting a tab the user
    // picked manually every time the screen is recreated (e.g. on rotation).
    var selectedTab by rememberSaveable { mutableStateOf(LibraryTab.fromArg(tabArg)) }
    var appliedTabArg by rememberSaveable { mutableStateOf(tabArg) }
    LaunchedEffect(tabArg) {
        if (tabArg != appliedTabArg) {
            appliedTabArg = tabArg
            selectedTab = LibraryTab.fromArg(tabArg)
        }
    }
    // Collected once for the whole screen: collecting inside a LazyColumn item would
    // subscribe the same flow once per row.
    val currentSong by playerVm.currentSong.collectAsState()
    val pb by playerVm.playbackState.collectAsState()
    val importState by importVm.state.collectAsState()
    val scanState by scanVm.state.collectAsState()
    val folderScanState by folderVm.state.collectAsState()
    val folderNeedsAuth by folderVm.needsAuthorization.collectAsState()

    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) scanVm.startScan()
        else scanVm.onPermissionDenied()
    }
    // Permission denied with "don't ask again" → send the user to app settings.
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* returning from settings: the user can tap Scan again */ }
    val openAppSettings = {
        settingsLauncher.launch(
            android.content.Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.fromParts("package", context.packageName, null)
            )
        )
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) importVm.importUris(uris)
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        folderVm.onFolderAuthorized(uri)
    }

    // Phase 6.1: authorize a music folder on demand when a scan was requested first.
    LaunchedEffect(folderNeedsAuth) {
        if (folderNeedsAuth) {
            folderPicker.launch(null)
            folderVm.consumeAuthorizationRequest()
        }
    }

    // Phase 6.1 onward: a lightweight, idempotent rescan whenever the Library is opened.
    // Folder access is checked first (it prompts when the grant is gone); MediaStore is
    // refreshed silently and throttled so new downloads show up without the device scan menu.
    LaunchedEffect(Unit) {
        folderVm.rescanIfAuthorized()
        scanVm.autoScanIfStale()
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showCrashLog by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<String?>(null) }
    // Hoisted: stringResource() cannot be called from the non-composable
    // createPlaylist result callback below.
    val failedToCreateText = stringResource(R.string.failed_to_create)
    // Song pending "Add to playlist" choice (dialog is defined below but was never wired).
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }
    // Song pending delete confirmation. Removing a library song also drops every playlist
    // membership through the FK cascade, so it must not happen on a single stray tap.
    var deleteTarget by remember { mutableStateOf<Song?>(null) }
    val lastDeleted by vm.lastDeleted.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.undo)
    val deletedLabel = stringResource(R.string.song_deleted)
    val snackbarScope = rememberCoroutineScope()

    // Undo window: the snackbar stays up long enough to be noticed and acted on.
    LaunchedEffect(lastDeleted) {
        val song = lastDeleted ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = deletedLabel,
            actionLabel = undoLabel,
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) vm.restore(song) else vm.clearLastDeleted()
    }

    Box(modifier = modifier.fillMaxSize().background(LocalifyColors.BackgroundPrimary)) {
    Column(modifier = Modifier.fillMaxSize()) {
        LibraryHeader(
            onSearchClick = onNavigateToSearch,
            onAddMusicClick = { picker.launch(arrayOf("audio/*")) },
            onScanClick = {
                if (scanVm.hasPermission) {
                    scanVm.startScan()
                } else {
                    // Request the permission that actually gates MediaStore on this
                    // OS version: READ_MEDIA_AUDIO on 13+, READ_EXTERNAL_STORAGE below.
                    permissionLauncher.launch(MediaStoreScanner.requiredPermission())
                }
            },
            onScanFolderClick = { folderVm.requestScan() },
            onViewCrashLog = { showCrashLog = true },
            scanInProgress = scanState is MediaStoreScanner.ScanState.Scanning
        )
        LikedSongsCard(
            favoriteCount = favorites.size,
            onClick = onNavigateToFavorites
        )
        LibraryTabRow(selected = selectedTab, onSelect = { selectedTab = it })
        if (selectedTab == LibraryTab.ALL) {
            // In-library filter. The header's magnifier opens the full search screen
            // (songs, artists, albums, playlists across the app); this narrows the list
            // you are already looking at without leaving it or losing your sort order.
            LibraryFilterField(
                query = filterQuery,
                onQueryChange = vm::setQuery,
                resultCount = songs.size
            )
            LibrarySortChips(sort, onSortChange = vm::setSort)
        }
        // Import progress banner
        when (val s = importState) {
            is LocalAudioImporter.ImportState.Running -> {
                ImportProgressBanner(progress = s.progress, onDismiss = { importVm.reset() })
            }
            is LocalAudioImporter.ImportState.Completed -> {
                ImportResultBanner(result = s.result, onDismiss = importVm::reset)
            }
            else -> {}
        }

        // Scan state banner
        when (val s = scanState) {
            is MediaStoreScanner.ScanState.Scanning -> {
                // Determinate once the scanner has walked the cursor and knows the total,
                // indeterminate before that. A device scan cannot know the count up front.
                val determinate = s.found > 0
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp)).background(LocalifyColors.SurfaceElevated).padding(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.importing_music), color = LocalifyColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        if (!determinate) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalifyColors.PrimaryRed)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (determinate) {
                        LinearProgressIndicator(
                            progress = { (s.processed.toFloat() / s.found).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = LocalifyColors.PrimaryRed,
                            trackColor = LocalifyColors.Divider
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = LocalifyColors.PrimaryRed,
                            trackColor = LocalifyColors.Divider
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (determinate) {
                            stringResource(R.string.scan_progress, s.processed, s.found)
                        } else {
                            stringResource(R.string.scanning_device_starting)
                        },
                        color = LocalifyColors.TextSecondary, fontSize = 12.sp
                    )
                }
            }
            is MediaStoreScanner.ScanState.Completed -> {
                val r = s.result
                // A scan that only hid dead rows or refreshed tags is still worth reporting:
                // the library visibly changed even though nothing was added.
                if (r.added > 0 || r.duplicates > 0 || r.failed > 0 || r.missing > 0 || r.updated > 0) {
                    ScanResultBanner(result = r, onDismiss = scanVm::reset)
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = LocalifyColors.SurfaceElevated),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.scan_complete), color = LocalifyColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Text(stringResource(R.string.dismiss), color = LocalifyColors.PrimaryRed, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { scanVm.reset() }.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(stringResource(R.string.no_new_music), color = LocalifyColors.TextSecondary, fontSize = 12.sp)
                            Text(stringResource(R.string.no_new_music_desc), color = LocalifyColors.TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
            is MediaStoreScanner.ScanState.Failed -> {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = LocalifyColors.SurfaceElevated),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(stringResource(R.string.scan_failed), color = LocalifyColors.Error, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(s.error, color = LocalifyColors.TextSecondary, fontSize = 12.sp)
                        if (s.permissionIssue) {
                            // s.error already says why (perm_required for a denied prompt,
                            // "Permission denied: …" for a SecurityException); repeating
                            // perm_required here printed the same sentence twice.
                            Spacer(Modifier.height(6.dp))
                            Text(stringResource(R.string.perm_grant_hint), color = LocalifyColors.TextMuted, fontSize = 11.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(R.string.open_settings),
                                color = LocalifyColors.PrimaryRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { openAppSettings() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.dismiss), color = LocalifyColors.PrimaryRed, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { scanVm.reset() }.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
            else -> {}
        }

        // Phase 6.1: music-folder rescan banner
        when (val fs = folderScanState) {
            is FolderScanViewModel.FolderScanState.Running -> {
                ImportProgressBanner(progress = fs.progress, onDismiss = { folderVm.reset() })
            }
            is FolderScanViewModel.FolderScanState.Completed -> {
                // Manual scans always report; background rescans only surface actual findings.
                if (fs.manual || fs.result.added > 0 || fs.result.failed > 0) {
                    ImportResultBanner(result = fs.result, onDismiss = { folderVm.reset() })
                }
            }
            is FolderScanViewModel.FolderScanState.Failed -> {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = LocalifyColors.SurfaceElevated),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(stringResource(R.string.folder_scan_failed), color = LocalifyColors.Error, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(fs.error, color = LocalifyColors.TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.dismiss), color = LocalifyColors.PrimaryRed, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { folderVm.reset() }.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
            else -> {}
        }

        when (selectedTab) {
        LibraryTab.ALL -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- Playlists section (contextual New Playlist, no duplicate +) ---
            item(key = "playlists_header") {
                PlaylistsSection(
                    playlists = playlists,
                    onCreateClick = { showCreateDialog = true },
                    onPlaylistClick = onNavigateToPlaylist,
                    onRename = { id, newName -> vm.renamePlaylist(id, newName) {} },
                    onDelete = { id -> vm.deletePlaylist(id) }
                )
            }

            // --- Songs section ---
            if (songs.isEmpty()) {
                item(key = "empty_songs") {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(LocalifyColors.SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(32.dp))
                            }
                            // A filter that matches nothing is not an empty library: telling
                            // the user to import music here would be wrong and unhelpful.
                            if (filterQuery.isNotBlank()) {
                                Text(stringResource(R.string.filter_no_matches), color = LocalifyColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.filter_no_matches_hint, filterQuery), color = LocalifyColors.TextSecondary, fontSize = 13.sp)
                            } else {
                                Text(stringResource(R.string.no_music_yet), color = LocalifyColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.no_music_hint), color = LocalifyColors.TextSecondary, fontSize = 13.sp)
                            }
                        }
                    }
                }
            } else {
                item(key = "play_all") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.play_all),
                            color = LocalifyColors.PrimaryRed, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                            // clickable must come before padding, otherwise the padding is
                            // outside the touch target and the chip responds only on the text.
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(LocalifyColors.PrimaryRedSoft.copy(alpha = 0.15f))
                                .clickable(onClickLabel = stringResource(R.string.play_all)) {
                                    playerVm.playAll(songs, 0)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                        Spacer(Modifier.size(12.dp))
                        Text(englishPluralStringResource(R.plurals.song_count, songs.size, songs.size), color = LocalifyColors.TextSecondary, fontSize = 13.sp)
                    }
                }
                items(songs, key = { it.id }) { song ->
                    SongRow(
                        song = song,
                        onClick = { playerVm.playSong(song, songs) },
                        onToggleFavorite = { vm.toggleFavorite(song) },
                        onPlayNext = { playerVm.playNext(song) },
                        onAddToQueue = { playerVm.addToQueue(song) },
                        onAddToPlaylist = { playlistPickerSong = song },
                        onRemove = { deleteTarget = song },
                        isCurrentSong = currentSong?.id == song.id,
                        isPlaying = pb.isPlaying,
                        onGoToArtist = if (!MusicPlaceholders.isUnknownArtist(song.artist)) {
                            { onNavigateToArtist(song.artist) }
                        } else null,
                        onGoToAlbum = if (!MusicPlaceholders.isUnknownAlbum(song.album)) {
                            { onNavigateToAlbum(song.album!!) }
                        } else null
                    )
                }
            }
        }
            LibraryTab.PLAYLISTS -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                item(key = "playlists") {
                    PlaylistsSection(
                        playlists = playlists,
                        onCreateClick = { showCreateDialog = true },
                        onPlaylistClick = onNavigateToPlaylist,
                        onRename = { id, newName -> vm.renamePlaylist(id, newName) {} },
                        onDelete = { id -> vm.deletePlaylist(id) }
                    )
                }
            }
            LibraryTab.ARTISTS -> ArtistIndexList(
                artists = artists,
                onArtistClick = onNavigateToArtist
            )
            LibraryTab.ALBUMS -> AlbumIndexGrid(
                albums = albums,
                onAlbumClick = onNavigateToAlbum
            )
        }
    }
    // Undo snackbar floats over the list; it must not push the content up.
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter)
    )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.remove_song_title)) },
            text = { Text(stringResource(R.string.remove_song_message, target.title)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    vm.delete(target)
                }) { Text(stringResource(R.string.remove), color = LocalifyColors.Error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    // "Add to playlist" picker — previously the dialog existed but was never shown.
    playlistPickerSong?.let { target ->
        PlaylistPickerDialog(
            songTitle = target.title,
            playlists = playlists,
            onDismiss = { playlistPickerSong = null },
            onPick = { pl ->
                vm.addSongToPlaylist(pl.id, target) { result ->
                    val message = context.getString(
                        if (result.added > 0) R.string.added_to_playlist else R.string.already_in_playlist,
                        pl.name
                    )
                    snackbarScope.launch { snackbarHostState.showSnackbar(message) }
                }
                playlistPickerSong = null
            }
        )
    }

    if (showCreateDialog) {
        NewPlaylistDialog(
            onDismiss = { showCreateDialog = false; createError = null },
            onConfirm = { name ->
                when (val v = PlaylistValidation.validateName(name)) {
                    is PlaylistValidation.Result.Invalid -> createError = v.reason
                    PlaylistValidation.Result.Valid -> {
                        vm.createPlaylist(name) { r ->
                            if (r.isFailure) createError = r.exceptionOrNull()?.message ?: failedToCreateText
                            else { showCreateDialog = false; createError = null }
                        }
                    }
                }
            },
            error = createError,
            onNameChange = { createError = null }
        )
    }

    if (showCrashLog) {
        CrashLogDialog(onDismiss = { showCrashLog = false })
    }
}

/**
 * Shows the last uncaught exception, if one was recorded.
 *
 * Deliberately read-only plus a delete: the point is that the user can see what went wrong
 * and copy it, without the app gaining a network permission to send it anywhere.
 */
@Composable
private fun CrashLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val crashLog = remember { com.amiya.localify.core.crash.CrashLog(context.applicationContext) }
    var text by remember { mutableStateOf(crashLog.read()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.crash_log_title), color = LocalifyColors.TextPrimary) },
        text = {
            if (text == null) {
                Text(stringResource(R.string.crash_log_empty), color = LocalifyColors.TextSecondary, fontSize = 13.sp)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = text!!,
                        color = LocalifyColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        },
        confirmButton = {
            if (text != null) {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                    clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText("Localify crash log", text)
                    )
                    onDismiss()
                }) { Text(stringResource(R.string.copy), color = LocalifyColors.PrimaryRed) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close), color = LocalifyColors.TextSecondary) }
        },
        containerColor = LocalifyColors.SurfaceElevated
    )
}

@Composable
private fun PlaylistsSection(
    playlists: List<Playlist>,
    onCreateClick: () -> Unit,
    onPlaylistClick: (Long) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit
) {
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var deleteTarget by remember { mutableStateOf<Playlist?>(null) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.playlists_title), color = LocalifyColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.new_playlist),
                color = LocalifyColors.PrimaryRed, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onCreateClick() }.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        if (playlists.isEmpty()) {
            Text(stringResource(R.string.no_playlists), color = LocalifyColors.TextMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
            Text(stringResource(R.string.no_playlists_hint), color = LocalifyColors.TextMuted, fontSize = 11.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                playlists.forEach { pl ->
                    PlaylistRow(
                        playlist = pl,
                        onClick = { onPlaylistClick(pl.id) },
                        onRename = { renameTarget = pl },
                        onDelete = { deleteTarget = pl }
                    )
                }
            }
        }
    }

    renameTarget?.let { pl ->
        RenamePlaylistDialog(
            currentName = pl.name,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRename(pl.id, newName)
                renameTarget = null
            }
        )
    }
    deleteTarget?.let { pl ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete_playlist), color = LocalifyColors.TextPrimary) },
            text = { Text(stringResource(R.string.delete_playlist_confirm, pl.name), color = LocalifyColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = { onDelete(pl.id); deleteTarget = null }) { Text(stringResource(R.string.delete), color = LocalifyColors.Error) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel), color = LocalifyColors.TextSecondary) } },
            containerColor = LocalifyColors.SurfaceElevated
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LocalifyColors.Surface).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(LocalifyColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(playlist.name, color = LocalifyColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                playlist.description?.takeIf { it.isNotBlank() } ?: stringResource(R.string.playlist_fallback),
                color = LocalifyColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.cd_more), tint = LocalifyColors.TextMuted, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun NewPlaylistDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    error: String?,
    // The error is hoisted, so the dialog cannot clear it itself; without this a
    // "cannot be blank" message stayed on screen after a valid name was typed.
    onNameChange: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_playlist_lower), color = LocalifyColors.TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; onNameChange() },
                    placeholder = { Text(stringResource(R.string.playlist_name), color = LocalifyColors.TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = LocalifyColors.Surface,
                        unfocusedContainerColor = LocalifyColors.Surface,
                        focusedTextColor = LocalifyColors.TextPrimary,
                        unfocusedTextColor = LocalifyColors.TextPrimary,
                        cursorColor = LocalifyColors.PrimaryRed,
                        focusedBorderColor = LocalifyColors.PrimaryRed,
                        unfocusedBorderColor = LocalifyColors.Divider
                    ),
                    shape = RoundedCornerShape(10.dp)
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error, color = LocalifyColors.Error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name) }) { Text(stringResource(R.string.create), color = LocalifyColors.PrimaryRed) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = LocalifyColors.TextSecondary) } },
        containerColor = LocalifyColors.SurfaceElevated
    )
}

/** Also used by the playlist detail screen, so rename behaves the same from both places. */
@Composable
internal fun RenamePlaylistDialog(currentName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(currentName) }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_playlist), color = LocalifyColors.TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; err = null },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = LocalifyColors.Surface,
                        unfocusedContainerColor = LocalifyColors.Surface,
                        focusedTextColor = LocalifyColors.TextPrimary,
                        unfocusedTextColor = LocalifyColors.TextPrimary,
                        cursorColor = LocalifyColors.PrimaryRed,
                        focusedBorderColor = LocalifyColors.PrimaryRed,
                        unfocusedBorderColor = LocalifyColors.Divider
                    ),
                    shape = RoundedCornerShape(10.dp)
                )
                if (err != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(err!!, color = LocalifyColors.Error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (val v = PlaylistValidation.validateName(name)) {
                    is PlaylistValidation.Result.Invalid -> err = v.reason
                    PlaylistValidation.Result.Valid -> onConfirm(PlaylistValidation.sanitizeName(name))
                }
            }) { Text(stringResource(R.string.rename), color = LocalifyColors.PrimaryRed) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = LocalifyColors.TextSecondary) } },
        containerColor = LocalifyColors.SurfaceElevated
    )
}

@Composable
private fun PlaylistPickerDialog(songTitle: String, playlists: List<Playlist>, onDismiss: () -> Unit, onPick: (Playlist) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_to_playlist), color = LocalifyColors.TextPrimary, fontSize = 16.sp) },
        text = {
            Column {
                Text("\"$songTitle\"", color = LocalifyColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                if (playlists.isEmpty()) {
                    Text(stringResource(R.string.no_playlists_first), color = LocalifyColors.TextMuted, fontSize = 12.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        playlists.forEach { pl ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(LocalifyColors.Surface).clickable { onPick(pl) }.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(pl.name, color = LocalifyColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close), color = LocalifyColors.TextSecondary) } },
        containerColor = LocalifyColors.SurfaceElevated
    )
}

@Composable
private fun LibraryHeader(
    onSearchClick: () -> Unit,
    onAddMusicClick: () -> Unit,
    onScanClick: () -> Unit,
    onScanFolderClick: () -> Unit,
    onViewCrashLog: () -> Unit,
    scanInProgress: Boolean
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.library), color = LocalifyColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSearchClick) { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search), tint = LocalifyColors.TextPrimary) }
            Box {
                IconButton(onClick = { menuExpanded = true }, enabled = !scanInProgress) {
                    if (scanInProgress) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalifyColors.PrimaryRed)
                    } else {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cd_add_music), tint = LocalifyColors.PrimaryRed)
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(LocalifyColors.SurfaceElevated)
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.add_music), color = LocalifyColors.TextPrimary, fontSize = 14.sp) },
                        onClick = { menuExpanded = false; onAddMusicClick() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.scan_device), color = LocalifyColors.TextPrimary, fontSize = 14.sp) },
                        onClick = { menuExpanded = false; onScanClick() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.scan_folder), color = LocalifyColors.TextPrimary, fontSize = 14.sp) },
                        onClick = { menuExpanded = false; onScanFolderClick() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.view_crash_log), color = LocalifyColors.TextPrimary, fontSize = 14.sp) },
                        onClick = { menuExpanded = false; onViewCrashLog() }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibrarySortChips(current: LibrarySort, onSortChange: (LibrarySort) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LibrarySort.values().forEach { s ->
            val selected = s == current
            AssistChip(
                onClick = { onSortChange(s) },
                label = { Text(when (s) { LibrarySort.DATE_ADDED -> stringResource(R.string.sort_recent); LibrarySort.TITLE -> stringResource(R.string.sort_title); LibrarySort.ARTIST -> stringResource(R.string.sort_artist) }, fontSize = 12.sp) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (selected) LocalifyColors.PrimaryRed else LocalifyColors.SurfaceElevated,
                    labelColor = if (selected) LocalifyColors.TextPrimary else LocalifyColors.TextSecondary
                ),
                border = null
            )
        }
    }
}

@Composable
private fun LibraryFilterField(
    query: String,
    onQueryChange: (String) -> Unit,
    resultCount: Int
) {
    // Local state mirrors the ViewModel so the caret does not jump, but the ViewModel is
    // the source of truth: it survives tab switches and rotation.
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(stringResource(R.string.filter_hint), color = LocalifyColors.TextMuted, fontSize = 13.sp) },
        singleLine = true,
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(18.dp))
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_clear_filter), tint = LocalifyColors.TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        },
        supportingText = if (query.isNotBlank()) {
            {
                Text(
                    stringResource(R.string.filter_result_count, resultCount),
                    color = LocalifyColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        } else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = LocalifyColors.Surface,
            unfocusedContainerColor = LocalifyColors.Surface,
            focusedTextColor = LocalifyColors.TextPrimary,
            unfocusedTextColor = LocalifyColors.TextPrimary,
            cursorColor = LocalifyColors.PrimaryRed,
            focusedBorderColor = LocalifyColors.PrimaryRed,
            unfocusedBorderColor = LocalifyColors.Divider
        ),
        shape = RoundedCornerShape(10.dp)
    )
}

@Composable
private fun ImportProgressBanner(progress: LocalAudioImporter.ImportProgress, onDismiss: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(12.dp)).background(LocalifyColors.SurfaceElevated).padding(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.importing_music), color = LocalifyColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalifyColors.PrimaryRed)
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(progress = { if (progress.total > 0) progress.processed / progress.total.toFloat() else 0f }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)), color = LocalifyColors.PrimaryRed, trackColor = LocalifyColors.Divider)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.import_progress, progress.processed, progress.total, progress.added, progress.duplicates, progress.failed), color = LocalifyColors.TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun ImportResultBanner(result: LocalAudioImporter.ImportResult, onDismiss: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(12.dp)).background(LocalifyColors.SurfaceElevated).padding(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.import_complete), color = LocalifyColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(stringResource(R.string.dismiss), color = LocalifyColors.PrimaryRed, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onDismiss() }.padding(horizontal = 8.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.import_result, result.added, result.duplicates, result.failed, result.total), color = LocalifyColors.TextSecondary, fontSize = 12.sp)
        if (result.failures.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            result.failures.take(3).forEach { msg ->
                Text(msg, color = LocalifyColors.Error, fontSize = 11.sp, maxLines = 2)
            }
        }
    }
}

@Composable
private fun ScanResultBanner(result: MediaStoreScanner.ScanResult, onDismiss: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(12.dp)).background(LocalifyColors.SurfaceElevated).padding(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.scan_complete), color = LocalifyColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(stringResource(R.string.dismiss), color = LocalifyColors.PrimaryRed, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onDismiss() }.padding(horizontal = 8.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.scan_result, result.discovered, result.added, result.duplicates, result.failed), color = LocalifyColors.TextSecondary, fontSize = 12.sp)
        // Only shown when the scan actually changed the library beyond adding songs, so the
        // everyday "nothing happened" banner does not grow a line of zeroes.
        if (result.missing > 0 || result.updated > 0) {
            Text(
                stringResource(R.string.scan_result_extra, result.missing, result.updated),
                color = LocalifyColors.TextSecondary,
                fontSize = 12.sp
            )
        }
        if (result.failures.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            result.failures.take(3).forEach { msg ->
                Text(msg, color = LocalifyColors.Error, fontSize = 11.sp, maxLines = 2)
            }
        }
    }
}
