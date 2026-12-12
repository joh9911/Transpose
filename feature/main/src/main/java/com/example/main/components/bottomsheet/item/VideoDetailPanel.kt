package com.example.main.components.bottomsheet.item

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.domain.model.library.MyPlaylist
import com.example.domain.model.playable.PlayableItem
import com.example.domain.model.youtube.video.Video
import com.example.main.components.bottomsheet.state.VideoDetailUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDetailPanel(
    videoDetailUiState: VideoDetailUiState,
    currentItem: PlayableItem?,
    myPlaylists: List<MyPlaylist>,
    pitchValue: Int,
    tempoValue: Int,
    onPlayVideo: (Video) -> Unit,
    onPitchPlusOne: () -> Unit,
    onPitchMinusOne: () -> Unit,
    onPitchInit: () -> Unit,
    onTempoPlusOne: () -> Unit,
    onTempoMinusOne: () -> Unit,
    onTempoInit: () -> Unit,
    onAddItemToPlaylist: (PlayableItem, Long) -> Unit,
    onNavigateToChannelScreen: (String) -> Unit,
    bottomSheetState: SheetState,
    listState: LazyListState,
    modifier: Modifier,
) {

    val coroutineScope = rememberCoroutineScope()

    val isLocalFile = currentItem is PlayableItem.Local

    LazyColumn(
        modifier = modifier.background(Color(0xFFF6F7FA)),
        state = listState
    ) {
        item(key = "video_info", contentType = "video_info") {
            VideoInfoCardItem(currentItem = currentItem)
        }

        item(key = "channel", contentType = "channel") {
            ChannelCardItem(
                currentItem = currentItem,
                videoDetailUiState = videoDetailUiState,
                myPlaylists = myPlaylists,
                onAddItemToPlaylist = onAddItemToPlaylist,
                onNavigateToChannelScreen = onNavigateToChannelScreen,
                bottomSheetState = bottomSheetState
            )
        }

        item(key = "audio_adjust", contentType = "audio_adjust") {
            AudioAdjustCardItem(
                pitchValue = pitchValue,
                tempoValue = tempoValue,
                onPitchPlusOne = onPitchPlusOne,
                onPitchMinusOne = onPitchMinusOne,
                onPitchInit = onPitchInit,
                onTempoPlusOne = onTempoPlusOne,
                onTempoMinusOne = onTempoMinusOne,
                onTempoInit = onTempoInit
            )
        }

        if (!isLocalFile) {
            when (val state = videoDetailUiState) {
                is VideoDetailUiState.Loading -> {
                    items(5, key = { "shimmer_$it" }) {
                        RelatedVideoShimmerItem()
                    }
                }

                is VideoDetailUiState.Success -> {
                    val items = state.videoDetail?.relatedVideos
                    items?.let { videoList ->
                        items(
                            count = videoList.size,
                            key = { index -> "${videoList[index].id}-$index" },
                            contentType = { "related_video" }
                        ) { index ->
                            val item = videoList[index]
                            PlayerRelatedVideoCard(
                                video = item,
                                onClick = {
                                    onPlayVideo(item)
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(0)
                                    }
                                }
                            )
                        }
                    }
                }
                else -> {

                }
            }
        }
    }
}
