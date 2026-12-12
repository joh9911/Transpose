package com.example.data.newpipe.repository.playlist

import com.example.data.newpipe.repository.playlist.NationalPlaylistCache.FirstPage
import com.example.domain.constants.MusicCategoryConstants
import com.example.domain.model.youtube.playlist.PlaylistItem
import com.example.domain.model.youtube.video.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class NationalPlaylistCacheTest {
    private var timeMs = 0L
    private val cache = NationalPlaylistCache { timeMs }
    private val id = MusicCategoryConstants().nationalPlaylistIds.first()
    private val items = listOf(PlaylistItem(Video(
        "id", "track", null, "", null, null, null, null, null,
        null, 120L, 0L, null, null, false
    )))
    private val page = FirstPage(null, items)

    @Test fun concurrentReadersReuseOneLoad() = runBlocking {
        var calls = 0
        val results = List(12) {
            async(Dispatchers.Default) { cache.getOrLoad(id) { calls++; page } }
        }.awaitAll()
        assertEquals(1, calls)
        results.forEach { assertSame(page, it) }
    }

    @Test fun failedRefreshPreservesStaleItemsOnlyUpToOneHour() = runBlocking {
        cache.getOrLoad(id) { page }
        timeMs = 15 * 60_000L
        val failure = runCatching { cache.getOrLoad(id) { error("offline") } }
        assertEquals("offline", failure.exceptionOrNull()?.message)
        assertEquals(items, cache.recentItems(id))
        timeMs = 60 * 60_000L
        assertNull(cache.recentItems(id))
    }

    @Test fun refreshReplacesExpiredItems() = runBlocking {
        cache.getOrLoad(id) { page }
        timeMs = 15 * 60_000L
        val fresh = FirstPage(null, items + items)
        assertSame(fresh, cache.getOrLoad(id) { fresh })
        assertEquals(fresh.items, cache.recentItems(id))
    }

    @Test fun emptyAndUnrelatedListsAreNotShared() = runBlocking {
        cache.getOrLoad(id) { FirstPage(null, emptyList()) }
        assertNull(cache.recentItems(id))
        cache.getOrLoad("other") { page }
        assertNull(cache.recentItems("other"))
        cache.getOrLoad(id) { page }
        assertNull(cache.recentItems(MusicCategoryConstants().nationalPlaylistIds[1]))
    }
}
