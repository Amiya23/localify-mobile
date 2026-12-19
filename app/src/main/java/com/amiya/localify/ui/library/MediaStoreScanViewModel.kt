package com.amiya.localify.ui.library

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.R
import com.amiya.localify.importer.MediaStoreScanner
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives MediaStore device scan.
 * Exposes a single [state] StateFlow consumed by LibraryScreen.
 * Uses the shared repository — no direct Room access from UI layer.
 */
class MediaStoreScanViewModel(application: Application) : AndroidViewModel(application) {

    private val app: Application = application
    private val scanner: MediaStoreScanner by lazy {
        MediaStoreScanner(app, app.localifyApp.songRepository)
    }

    private val _state = MutableStateFlow<MediaStoreScanner.ScanState>(MediaStoreScanner.ScanState.Idle)
    val state: StateFlow<MediaStoreScanner.ScanState> = _state.asStateFlow()

    val hasPermission: Boolean get() = MediaStoreScanner.hasPermission(app)

    /** True while a scan owns the scanner; both entry points share it to avoid overlap. */
    private var scanInFlight = false

    fun startScan() {
        if (scanInFlight) return
        if (!hasPermission) {
            _state.value = MediaStoreScanner.ScanState.Failed(
                getApplication<Application>().getString(R.string.err_storage_permission),
                permissionIssue = true
            )
            return
        }
        viewModelScope.launch {
            scanInFlight = true
            try {
                // Scanning(0, 0) is published immediately so the banner appears at once; the
                // scanner then reports (processed, total) so the bar actually advances.
                // Previously nothing ever updated the count and the user saw "0 of 0" for
                // the whole import.
                _state.value = MediaStoreScanner.ScanState.Scanning(found = 0, processed = 0)
                val result = scanner.scan { processed, total ->
                    val current = _state.value
                    if (current is MediaStoreScanner.ScanState.Scanning) {
                        _state.value = MediaStoreScanner.ScanState.Scanning(
                            found = total,
                            processed = processed
                        )
                    }
                }
                _state.value = MediaStoreScanner.ScanState.Completed(result)
            } catch (e: SecurityException) {
                _state.value = MediaStoreScanner.ScanState.Failed(
                    getApplication<Application>().getString(
                        R.string.err_permission_denied,
                        e.message ?: getApplication<Application>().getString(R.string.err_cannot_access_mediastore)
                    ),
                    permissionIssue = true
                )
            } catch (e: Exception) {
                _state.value = MediaStoreScanner.ScanState.Failed(
                    getApplication<Application>().getString(
                        R.string.err_scan_failed,
                        e.message ?: getApplication<Application>().getString(R.string.err_unknown)
                    )
                )
            } finally {
                scanInFlight = false
            }
        }
    }

    /**
     * Pick up songs added outside the app (downloads, transfers) when the library is opened.
     *
     * Silent by design: it publishes nothing unless the library actually changed, because a
     * no-op Completed state renders a "Scan complete" card over the list every time.
     * Throttled for the process lifetime — a MediaStore walk costs a cursor pass plus one
     * DB lookup per row, which is not something to repeat on every tab switch.
     */
    fun autoScanIfStale() {
        if (!hasPermission || scanInFlight) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastAutoScanAt < AUTO_SCAN_INTERVAL_MS) return
        lastAutoScanAt = now
        viewModelScope.launch {
            if (scanInFlight) return@launch
            scanInFlight = true
            try {
                val result = scanner.scan()
                if (result.added > 0 || result.missing > 0 || result.updated > 0 || result.failed > 0) {
                    _state.value = MediaStoreScanner.ScanState.Completed(result)
                }
            } catch (_: Exception) {
                // Best-effort: a failed refresh keeps the library exactly as it was.
            } finally {
                scanInFlight = false
            }
        }
    }

    private companion object {
        /** Long enough that opening Library repeatedly never re-walks the device. */
        const val AUTO_SCAN_INTERVAL_MS = 10 * 60 * 1000L

        /** Process-wide, so a recreated ViewModel does not restart the clock. */
        var lastAutoScanAt = 0L
    }

    fun onPermissionDenied() {
        _state.value = MediaStoreScanner.ScanState.Failed(
            getApplication<Application>().getString(R.string.perm_required),
            permissionIssue = true
        )
    }

    fun reset() {
        _state.value = MediaStoreScanner.ScanState.Idle
    }
}
