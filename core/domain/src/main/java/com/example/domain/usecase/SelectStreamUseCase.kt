package com.example.domain.usecase

import com.example.domain.model.preferences.AudioQuality
import com.example.domain.model.preferences.VideoQuality
import com.example.domain.model.youtube.video_detail.VideoDetail
import org.schabi.newpipe.extractor.services.youtube.dashmanifestcreators.YoutubeProgressiveDashManifestCreator
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.VideoStream
import kotlin.math.abs

class SelectStreamUseCase {

    data class SelectedStreams(
        val videoUrl: String,
        val quality: VideoQuality,
        val separateAudio: SeparateAudio? = null
    )

    data class SeparateAudio(val url: String, val manifests: DashManifests?)
    data class DashManifests(val video: String, val audio: String)

    fun selectStreams(
        detail: VideoDetail,
        videoQuality: VideoQuality,
        audioQuality: AudioQuality
    ): SelectedStreams? {
        val combined = detail.videoStreams.orEmpty().filter { it.hasUrl() && !it.isVideoOnly }
        val progressive = closestVideo(combined, videoQuality)?.let {
            SelectedStreams(it.content, it.qualitySetting())
        }
        if (videoQuality.isAuto && progressive != null) return progressive

        // Match the usual combined stream resolution when AUTO only has split tracks.
        val target = if (videoQuality.isAuto) VideoQuality.P360 else videoQuality
        val videos = detail.videoOnlyStreams.orEmpty().filter { it.hasUrl() && it.isVideoOnly }
        val video = videos.find { it.itag == target.itag } ?: closestVideo(videos, target)
            ?: return progressive
        val audios = detail.audioOnlyStreams.orEmpty().filter { it.hasUrl() }
        val audio = audios.find { it.itag == audioQuality.itag }
            ?: audios.find { it.itag == AudioQuality.MEDIUM.itag }
            ?: audios.firstOrNull()
            ?: return progressive

        val manifests = try {
            DashManifests(video.manifest(detail.duration), audio.manifest(detail.duration))
        } catch (e: Exception) {
            // Without index metadata Media3 can still read the two direct URLs.
            if (progressive != null) return progressive
            null
        }
        return SelectedStreams(video.content, video.qualitySetting(), SeparateAudio(audio.content, manifests))
    }

    private fun Stream.hasUrl() = isUrl && content.isNotBlank()

    private fun Stream.manifest(duration: Long): String =
        YoutubeProgressiveDashManifestCreator.fromProgressiveStreamingUrl(
            content, requireNotNull(itagItem), duration
        )

    private fun closestVideo(streams: List<VideoStream>, quality: VideoQuality): VideoStream? {
        val target = quality.height ?: return streams.firstOrNull()
        return streams.minByOrNull { stream ->
            val height = stream.resolutionHeight()
            if (height > 0) abs(height - target) else Int.MAX_VALUE
        }
    }

    private fun VideoStream.resolutionHeight(): Int {
        if (height > 0) return height
        return resolutionPattern.find(getResolution().orEmpty())?.groupValues?.get(1)?.toIntOrNull()
            ?: resolutionPattern.find(getQuality().orEmpty())?.groupValues?.get(1)?.toIntOrNull()
            ?: 0
    }

    private fun VideoStream.qualitySetting(): VideoQuality {
        val pixels = resolutionHeight()
        return VideoQuality.entries.firstOrNull { it.height == pixels } ?: VideoQuality.AUTO
    }

    private val resolutionPattern = Regex("(\\d{3,4})p")
}
