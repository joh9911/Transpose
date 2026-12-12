package com.example.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.DefaultDashChunkSource
import androidx.media3.exoplayer.dash.manifest.DashManifest
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.example.util.Logger
import java.io.File

@OptIn(UnstableApi::class)
class CustomMediaSourceFactory(
    private val context: Context,
    private val dataSourceFactory: CustomHttpDataSource.Factory
) : MediaSource.Factory {

    private val CACHE_FOLDER_NAME: String = "exoplayer"

    private var cache: SimpleCache? = null
    private var drmSessionManagerProvider: DrmSessionManagerProvider? = null
    private var loadErrorHandlingPolicy: LoadErrorHandlingPolicy? = null
    private var bandwidthMeter: DefaultBandwidthMeter? = null
    private var cacheFactory:
            CacheDataSource.Factory? = null
    private var defaultDashChunkSourceFactory: DefaultDashChunkSource.Factory? = null
    private var youtubeDashMediaSource: DashMediaSource.Factory? = null

    init {
        instantiateCacheIfNeeded(context)

        bandwidthMeter = DefaultBandwidthMeter.Builder(context).build()

        cacheFactory = CacheDataSource.Factory()
            .setUpstreamDataSourceFactory(DefaultHttpDataSource.Factory())
            .setCache(cache!!)

        defaultDashChunkSourceFactory = DefaultDashChunkSource.Factory(cacheFactory!!)

//        youtubeDashMediaSource = DashMediaSource.Factory(
//            defaultDashChunkSourceFactory!!,
//            cacheFactory
//        )
    }


    override fun setDrmSessionManagerProvider(
        drmSessionManagerProvider: DrmSessionManagerProvider
    ): MediaSource.Factory {
        this.drmSessionManagerProvider = drmSessionManagerProvider
        return this
    }

    override fun setLoadErrorHandlingPolicy(
        loadErrorHandlingPolicy: LoadErrorHandlingPolicy
    ): MediaSource.Factory {
        this.loadErrorHandlingPolicy = loadErrorHandlingPolicy
        return this
    }

    override fun getSupportedTypes(): IntArray {
        // 필요하면 TYPE_DASH, TYPE_HLS 등 추가
        return intArrayOf(C.TYPE_OTHER)
    }

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val uri = mediaItem.localConfiguration?.uri?.toString()

        if (uri?.startsWith("content://") == true || uri?.startsWith("file://") == true) {
            Logger.d("CustomMediaSourceFactory: Using local file source for URI: $uri")
            return ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context))
                .createMediaSource(mediaItem)
        }

        if (PendingMediaItemResolver.isPendingUri(mediaItem.localConfiguration?.uri)) {
            Logger.d("CustomMediaSourceFactory: Using pending source for mediaId=${mediaItem.mediaId}")
            return ProgressiveMediaSource.Factory(
                PendingMediaDataSource.Factory(DefaultHttpDataSource.Factory())
            ).createMediaSource(mediaItem)
        }

        if (uri?.startsWith("asset:///") == true) {
            return ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context))
                .createMediaSource(mediaItem)
        }

        val extras = mediaItem.mediaMetadata.extras
        val audioUrl = extras?.getString("audioUrl")
        if (audioUrl.isNullOrBlank()) {
            Logger.d("Using combined stream for ${mediaItem.mediaId}")
            return ProgressiveMediaSource.Factory(DefaultHttpDataSource.Factory())
                .createMediaSource(mediaItem)
        }

        val audioItem = mediaItem.buildUpon().setUri(audioUrl).build()
        val videoXml = extras.getString("videoManifestString")
        val audioXml = extras.getString("audioManifestString")
        if (!videoXml.isNullOrBlank() && !audioXml.isNullOrBlank()) {
            try {
                val videoManifest = parseManifest(videoXml)
                val audioManifest = parseManifest(audioXml)
                val factory = DashMediaSource.Factory(defaultDashChunkSourceFactory!!, cacheFactory)
                Logger.d("Using DASH for ${mediaItem.mediaId} quality=${extras.getString("videoQuality")}")
                return MergingMediaSource(
                    true,
                    factory.createMediaSource(videoManifest, mediaItem),
                    factory.createMediaSource(audioManifest, audioItem)
                )
            } catch (e: Exception) {
                Logger.e("Invalid DASH source for ${mediaItem.mediaId}: ${e.javaClass.simpleName}")
            }
        }

        Logger.d("Merging direct streams for ${mediaItem.mediaId}")
        val factory = ProgressiveMediaSource.Factory(cacheFactory!!)
        return MergingMediaSource(
            true,
            factory.createMediaSource(mediaItem),
            factory.createMediaSource(audioItem)
        )
    }

    private fun parseManifest(xml: String): DashManifest =
        xml.byteInputStream().use { DashManifestParser().parse(Uri.EMPTY, it) }

    private fun instantiateCacheIfNeeded(context: Context) {
        if (cache == null) {
            val cacheDir = File(
                context.externalCacheDir,
                CACHE_FOLDER_NAME
            )

            if (!cacheDir.exists() && !cacheDir.mkdir()) {
                Logger.d("CustomMediaSourceFactory Failed to create cache directory: ${cacheDir.absolutePath}")

            }

            val evictor =
                LeastRecentlyUsedCacheEvictor(64 * 1024 * 1024L)
            cache =
                SimpleCache(cacheDir, evictor, StandaloneDatabaseProvider(context))
        }
    } //endregion
}
