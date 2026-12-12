package com.example.data.newpipe.repository.playlist

import com.example.data.di.IoDispatcher
import com.example.data.newpipe.extractor.playlist.PlaylistItemPager
import com.example.data.newpipe.extractor.playlist.PlaylistPager
import com.example.data.newpipe.mapper.InfoItemMapper
import com.example.data.newpipe.repository.base.NewPipeManager
import com.example.domain.model.youtube.playlist.Playlist
import com.example.domain.model.youtube.playlist.PlaylistItem
import com.example.domain.repository.PlaylistRepository
import com.example.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject

class PlaylistRepositoryImpl @Inject constructor(
    private val newPipeManager: NewPipeManager,
    private val charts: NationalPlaylistCache,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
): PlaylistRepository {

    private var playlistItemPager: PlaylistItemPager? = null

    override fun cachedPlaylistItems(playlistId: String) = charts.recentItems(playlistId)

    override suspend fun fetchPlaylistResult(playlistId: String): Result<Playlist> =
        withContext(ioDispatcher) {
            try {
                val page = firstPage(playlistId, forHome = true)
                Result.success(requireNotNull(page.playlist))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e("Error fetching playlist for playlistId: $playlistId", e)
                Result.failure(e)
            }
        }

    override suspend fun fetchPlaylistItemsResult(playlistId: String): Result<List<PlaylistItem>> =
        withContext(ioDispatcher) {
            try {
                val page = firstPage(playlistId, forHome = false)
                currentCoroutineContext().ensureActive()
                playlistItemPager = page.next
                Logger.i("PLAYLIST_ITEMS_FETCH playlistId=$playlistId mappedCount=${page.items.size} hasMore=${page.next != null}")
                Result.success(page.items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e("Error fetching playlist items for playlistId: $playlistId", e)
                Result.failure(e)
            }
        }

    private suspend fun firstPage(playlistId: String, forHome: Boolean): NationalPlaylistCache.FirstPage {
        // Home passes a URL, while navigation passes the canonical playlist ID.
        val handler = newPipeManager.getPlaylistHandler(playlistId)
        val id = handler.id
        val national = charts.containsId(id)
        return charts.getOrLoad(id) {
            val extractor = newPipeManager.youtubeService.getPlaylistExtractor(handler)
            extractor.fetchPage()
            Logger.d("PLAYLIST_PAGE_NETWORK playlistId=$id")
            val playlist = if (forHome || national) {
                InfoItemMapper.playlistExtractorToPlaylistData(extractor)
            } else null
            if (forHome && !national) {
                return@getOrLoad NationalPlaylistCache.FirstPage(playlist, emptyList())
            }
            val pager = PlaylistItemPager(newPipeManager.youtubeService, extractor, initialPageFetched = true)
            val items = try {
                pager.getNextPage()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A failed prefetch must not remove a usable card from Home.
                if (!forHome) throw e
                Logger.e("Playlist prefetch failed for $id", e)
                emptyList()
            }
            NationalPlaylistCache.FirstPage(playlist, items, pager.takeIf { it.isHasNextPage() })
        }
    }

    override suspend fun loadMorePlaylistItems(): Result<List<PlaylistItem>> {
        return withContext(ioDispatcher) {
            try {
                val pager = playlistItemPager
                    ?: throw IllegalStateException("No PlaylistItemData initiated")

                val items = pager.getNextPage()
                Logger.i(
                    "PLAYLIST_ITEMS_LOAD_MORE mappedCount=${items.size} " +
                        "hasMore=${pager.isHasNextPage()}"
                )
                if (items.isEmpty()) {
                    Logger.e("PLAYLIST_ITEMS_LOAD_MORE_EMPTY hasMore=${pager.isHasNextPage()}")
                }
                Result.success(items)
            } catch (e: Exception) {
                Logger.e("Error loading more playlist items", e)
                Result.failure(e)
            }
        }
    }

    override fun canLoadMorePlaylistItems(): Boolean {
        return playlistItemPager?.isHasNextPage() == true
    }

    override suspend fun fetchPlaylistWithChannelId(channelId: String): Result<List<Playlist>?> {
        return withContext(ioDispatcher) {
            try {
                val channelLinkHandler = newPipeManager.getChannelLinkHandler(channelId)
                val channelExtractor = newPipeManager.getChannelExtractor(channelLinkHandler)
                channelExtractor.fetchPage()

                val playlistsTabLinkHandler = channelExtractor.tabs.find {
                    it.contentFilters.contains("playlists")
                }

                if (playlistsTabLinkHandler != null) {
                    val channelTabExtractor = newPipeManager.getChannelTabExtractor(playlistsTabLinkHandler)
                    val pager = PlaylistPager(newPipeManager.youtubeService, channelTabExtractor)

                    val playlists = pager.getNextPage()
                    Result.success(playlists)
                } else {
                    Logger.d("No playlist tab found for channelId: $channelId")
                    Result.failure(Exception("No playlist in that channel Id"))
                }
            } catch (e: Exception) {
                Logger.e("Error fetching playlists for channelId: $channelId", e)
                Result.failure(e)
            }
        }
    }
}
