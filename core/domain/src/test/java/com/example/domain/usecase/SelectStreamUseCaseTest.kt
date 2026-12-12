package com.example.domain.usecase

import com.example.domain.model.preferences.AudioQuality
import com.example.domain.model.preferences.VideoQuality
import com.example.domain.model.youtube.video_detail.VideoDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.schabi.newpipe.extractor.services.youtube.ItagItem
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.VideoStream

class SelectStreamUseCaseTest {
    private val selector = SelectStreamUseCase()

    private fun video(itag: Int, height: Int) = VideoStream.Builder()
        .setId(itag.toString())
        .setIsVideoOnly(itag != 18)
        .setResolution("${height}p")
        .setContent("https://example.com/$itag", true)
        .setItagItem(ItagItem.getItag(itag).apply { setHeight(height) })
        .build()

    private val audio = AudioStream.Builder()
        .setId("140")
        .setContent("https://example.com/140", true)
        .setItagItem(ItagItem.getItag(140))
        .setAverageBitrate(128)
        .build()

    private val split = VideoDetail(
        id = "test", title = "test", videoStreams = emptyList(), videoStreamContent = null,
        videoOnlyStreams = listOf(video(136, 720), video(134, 360)), audioOnlyStreams = listOf(audio),
        duration = 90, description = "", thumbnailUrl = null, uploaderName = null,
        uploaderId = null, uploaderAvatarUrl = null, uploaderSubscriberCount = null,
        publishTimestamp = null, publishedTimeText = null, viewCount = null,
        likeCount = null, dislikeCount = null, relatedVideos = emptyList()
    )
    private val both = split.copy(
        videoStreams = listOf(video(18, 360)), videoStreamContent = "https://example.com/18"
    )

    @Test fun autoUsesBothTracksWhenCombinedStreamIsMissing() {
        val source = selector.selectStreams(split, VideoQuality.AUTO, AudioQuality.HIGH)
        assertEquals("https://example.com/134", source?.videoUrl)
        assertEquals(audio.content, source?.separateAudio?.url)
    }

    @Test fun autoPrefersCombinedStream() {
        val source = selector.selectStreams(both, VideoQuality.AUTO, AudioQuality.MEDIUM)
        assertEquals(both.videoStreamContent, source?.videoUrl)
        assertNull(source?.separateAudio)
    }

    @Test fun manualQualityUsesClosestAvailableVideoWithAudio() {
        val source = selector.selectStreams(split, VideoQuality.P1080, AudioQuality.MEDIUM)
        assertEquals(VideoQuality.P720, source?.quality)
        assertEquals(audio.content, source?.separateAudio?.url)
    }

    @Test fun manualQualityFallsBackToCombinedWhenAudioIsMissing() {
        val source = selector.selectStreams(both.copy(audioOnlyStreams = null), VideoQuality.P720, AudioQuality.MEDIUM)
        assertEquals(both.videoStreamContent, source?.videoUrl)
        assertNull(source?.separateAudio)
    }

    @Test fun incompletePairsCannotStartPlayback() {
        assertNull(selector.selectStreams(split.copy(audioOnlyStreams = null), VideoQuality.AUTO, AudioQuality.LOW))
        assertNull(selector.selectStreams(split.copy(videoOnlyStreams = null), VideoQuality.P360, AudioQuality.MEDIUM))
    }
}
