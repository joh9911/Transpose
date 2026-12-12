package com.example.data.newpipe.repository.playlist

import com.example.data.newpipe.extractor.playlist.PlaylistItemPager
import com.example.domain.constants.MusicCategoryConstants
import com.example.domain.model.youtube.playlist.Playlist
import com.example.domain.model.youtube.playlist.PlaylistItem
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Only completed national charts are shared. Pagination belongs to each repository. */
@Singleton
class NationalPlaylistCache internal constructor(private val nowMs: () -> Long) {
    @Inject constructor() : this({ android.os.SystemClock.elapsedRealtime() })

    internal data class FirstPage(
        val playlist: Playlist?,
        val items: List<PlaylistItem>,
        val next: PlaylistItemPager? = null
    )
    private data class Entry(val chart: FirstPage, val savedAt: Long)

    private class Slot {
        val mutex = Mutex()
        @Volatile var entry: Entry? = null
    }

    private val slots = MusicCategoryConstants().nationalPlaylistIds.associateWith { Slot() }

    internal fun recentItems(id: String): List<PlaylistItem>? =
        slots[id]?.entry?.takeIf { nowMs() - it.savedAt < MAX_AGE_MS }?.chart?.items

    internal fun containsId(id: String) = id in slots

    internal suspend fun getOrLoad(id: String, load: () -> FirstPage): FirstPage {
        val slot = slots[id] ?: return load()
        return slot.mutex.withLock {
            val entry = slot.entry
            if (entry != null && nowMs() - entry.savedAt < FRESH_MS) {
                return@withLock entry.chart
            }
            val chart = load()
            if (chart.next == null && chart.items.isNotEmpty()) {
                slot.entry = Entry(chart, nowMs())
            }
            chart
        }
    }

    private companion object {
        const val FRESH_MS = 15 * 60_000L
        const val MAX_AGE_MS = 60 * 60_000L
    }
}
