package com.example.main.components.bottomsheet

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.util.trace
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.domain.model.playable.PlayerMode
import com.example.domain.model.playable.PlayableItem
import com.example.main.MainViewModel
import com.example.main.R
import com.example.main.components.bottomsheet.GraphicsLayerConstants.PEEK_HEIGHT
import com.example.main.components.bottomsheet.item.PlayerBottomSheetHeader
import com.example.main.components.bottomsheet.item.PlayerLoadingIndicator
import com.example.main.components.bottomsheet.item.PlayerThumbnailView
import com.example.main.components.bottomsheet.item.PlaylistFloatingButton
import com.example.main.components.bottomsheet.item.VideoDetailPanel
import com.example.main.components.bottomsheet.state.VideoDetailUiState
import com.example.util.constants.AppColors
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.pow
import kotlin.math.roundToInt


object GraphicsLayerConstants {
    const val FULLY_EXPANDED = 0f
    const val SCALE_THRESHOLD = 0.2f
    const val MIN_SCALE = 0.3f

    val PEEK_HEIGHT = 56.dp
    const val PLAYER_ASPECT_RATIO = 16f / 9f
}


@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun PlayerBottomSheet(
    mainViewModel: MainViewModel,
    bottomSheetState: SheetState,
    bottomSheetOffset: () -> Float,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onNavigateToChannelScreen: (String) -> Unit,
    onVideoDetailTouchActiveChanged: (Boolean) -> Unit,
) = trace("PlayerBottomSheet") {

    // ===== Collect all states here =====
    val mediaController by mainViewModel.mediaControllerFlow.collectAsStateWithLifecycle()
    val isPlaying by mainViewModel.isPlaying.collectAsStateWithLifecycle()
    val currentItem by mainViewModel.currentItem.collectAsStateWithLifecycle()
    val playerMode = PlayerMode.VIDEO

    if (currentItem == null && bottomSheetState.currentValue == SheetValue.Hidden) {
        return@trace
    }
    val videoDetailUiState by mainViewModel.videoDetailUiState.collectAsStateWithLifecycle()
    val pitchValue by mainViewModel.pitchValue.collectAsStateWithLifecycle()
    val tempoValue by mainViewModel.tempoValue.collectAsStateWithLifecycle()
    val myPlaylists by mainViewModel.myPlaylists.collectAsStateWithLifecycle()
    val currentPlaylist by mainViewModel.currentPlaylist.collectAsStateWithLifecycle()
    val currentPlaylistIndex by mainViewModel.currentPlaylistIndex.collectAsStateWithLifecycle()
    val currentPlaylistInfo by mainViewModel.currentPlaylistInfo.collectAsStateWithLifecycle()

    val coroutineScope = rememberCoroutineScope()
    var showPlaylistModal by remember { mutableStateOf(false) }
    var showQualityModal by remember(currentItem?.id) { mutableStateOf(false) }
    val playerHeight = LocalConfiguration.current.screenWidthDp.dp / GraphicsLayerConstants.PLAYER_ASPECT_RATIO
    val playerHeightPx = with(LocalDensity.current) { playerHeight.roundToPx() }
    val onVideoDetailTouchActiveChangedState by rememberUpdatedState(onVideoDetailTouchActiveChanged)

    val isSheetExpanded by remember(bottomSheetState) {
        derivedStateOf { bottomSheetState.currentValue == SheetValue.Expanded }
    }
    val isPlayerFullyExpanded by remember {
        derivedStateOf { isSheetExpanded && bottomSheetOffset() >= 0.999f }
    }
    var canShowPlayerOverlay by remember { mutableStateOf(false) }

    val detailListState = key(currentItem?.id) { rememberLazyListState() }
    var beforeFullscreen by remember(currentItem?.id) { mutableStateOf<DetailScrollAnchor?>(null) }
    LaunchedEffect(isFullscreen, detailListState) {
        if (!isFullscreen) {
            val anchor = beforeFullscreen ?: return@LaunchedEffect
            // Both the system bars and the sheet can resize the list during rotation.
            snapshotFlow { detailListState.layoutInfo }
                .filter { it.viewportSize.height > 0 }
                .debounce(200)
                .first()
            if (beforeFullscreen == anchor) {
                detailListState.requestScrollToItem(anchor.index, anchor.offset)
                beforeFullscreen = null
            }
        }
    }
    var isScrubbing by remember { mutableStateOf(false) }
    var isPlayerChromeVisible by remember { mutableStateOf(false) }
    val isVideoContentReady = currentItem is PlayableItem.Local ||
        videoDetailUiState is VideoDetailUiState.Success
    val canShowVideoControls = (isFullscreen || canShowPlayerOverlay) && isVideoContentReady

    LaunchedEffect(isPlayerFullyExpanded, isFullscreen) {
        if (isFullscreen) {
            canShowPlayerOverlay = true
        } else if (isPlayerFullyExpanded) {
            delay(120)
            canShowPlayerOverlay = true
        } else {
            canShowPlayerOverlay = false
            isPlayerChromeVisible = false
        }
    }
    LaunchedEffect(canShowVideoControls) {
        if (!canShowVideoControls) {
            isPlayerChromeVisible = false
        }
    }

    if (showPlaylistModal) {
        trace("PlaylistModalBottomSheet") {
            PlaylistModalBottomSheetContainer(
                onDismiss = { showPlaylistModal = false },
                mainViewModel = mainViewModel,
                playerViewHeight = playerHeightPx
            )
        }
    }

    val canChooseQuality = currentItem is PlayableItem.Remote && videoDetailUiState is VideoDetailUiState.Success
    if (showQualityModal && canChooseQuality) {
        val videoQuality by mainViewModel.videoQuality.collectAsStateWithLifecycle()
        VideoQualityBottomSheet(
            videoDetailUiState = videoDetailUiState,
            currentQuality = videoQuality,
            onSetVideoQuality = mainViewModel::setVideoQuality,
            onDismiss = { showQualityModal = false }
        )
    }


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else Color.Transparent)
    ) {
        trace("MainPlayerLayout") {
            Box(
                modifier = if (isFullscreen) {
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(playerHeight)
                        .graphicsLayer {
                            val progress = bottomSheetOffset()
                            scaleY = calculateScaleFactorY(progress, playerHeight)
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }
                        .background(AppColors.BlueBackground)
                        .clickable {
                            coroutineScope.launch {
                                bottomSheetState.expand()
                            }
                        }
                })
        }

        if (!isFullscreen) {
            PlayerBottomSheetHeader(
                bottomSheetOffset = bottomSheetOffset,
                bottomSheetState = bottomSheetState,
                isPlaying = isPlaying,
                displayTitle = currentItem?.title ?: "",
                onPlayPause = mainViewModel::playPause,
                onStop = mainViewModel::stopPlayback
            )
        }

        Box(
            modifier = if (isFullscreen) {
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(playerHeight)
                    .graphicsLayer {
                        val progress = bottomSheetOffset()
                        scaleX = when {
                            progress < 0f -> GraphicsLayerConstants.MIN_SCALE
                            progress < GraphicsLayerConstants.SCALE_THRESHOLD -> calculateDefaultScaleX(progress)
                            else -> 1f
                        }
                        scaleY = calculateScaleFactorY(progress, playerHeight)
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
            }
        ) {
            when (playerMode) {
                PlayerMode.VIDEO -> {
                    trace("PlayerView") {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    setBackgroundColor(android.graphics.Color.BLACK)
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                                    keepScreenOn = true
                                }
                            }, update = { view ->
                                val controller = mediaController
                                if (view.player != controller) {
                                    view.player = controller
                                }
                                if (view.useController) {
                                    view.useController = false
                                }
                            }, modifier = Modifier.fillMaxSize()
                        )
                    }
                    trace("PlayerThumbnailView") {
                        PlayerThumbnailView(
                            videoDetailUiState = videoDetailUiState,
                            currentItem = currentItem,
                            modifier = Modifier
                                .fillMaxSize()
                                .semantics { contentDescription = "PlayerThumbnailView" })
                    }
                    trace("PlayerLoadingIndicator") {
                        PlayerLoadingIndicator(
                            videoDetailUiState = videoDetailUiState,
                            currentItem = currentItem,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    if (canShowVideoControls) {
                        PlayerVideoChromeOverlay(
                            isPlaying = isPlaying,
                            isChromeVisible = isPlayerChromeVisible,
                            isScrubbing = isScrubbing,
                            onChromeVisibleChange = { isPlayerChromeVisible = it },
                            mediaPositionProvider = {
                                mediaController?.currentPosition ?: 0L
                            },
                            mediaDurationProvider = {
                                mediaController?.duration?.takeIf { it > 0 } ?: 0L
                            },
                            onCollapse = {
                                if (isFullscreen) {
                                    onFullscreenChange(false)
                                } else {
                                    coroutineScope.launch {
                                        bottomSheetState.partialExpand()
                                    }
                                }
                            },
                            onQualityClick = if (canChooseQuality) ({ showQualityModal = true }) else null,
                            onFullscreenClick = {
                                if (!isFullscreen) {
                                    beforeFullscreen = DetailScrollAnchor(
                                        detailListState.firstVisibleItemIndex,
                                        detailListState.firstVisibleItemScrollOffset
                                    )
                                }
                                onFullscreenChange(!isFullscreen)
                            },
                            onPlayPause = mainViewModel::playPause,
                            onSeekBy = mainViewModel::seekBy,
                            onPrevious = mainViewModel::seekToPreviousItem,
                            onNext = mainViewModel::seekToNextItem,
                            hasPrevious = currentPlaylistIndex > 0,
                            hasNext = currentPlaylistIndex >= 0 &&
                                currentPlaylistIndex < currentPlaylist.lastIndex,
                            isFullscreen = isFullscreen,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    val isProgressVisible = canShowVideoControls &&
                        (!isFullscreen || isPlayerChromeVisible)
                    PlayerVideoProgressTrack(
                        mediaPositionProvider = {
                            mediaController?.currentPosition ?: 0L
                        },
                        mediaDurationProvider = {
                            mediaController?.duration?.takeIf { it > 0 } ?: 0L
                        },
                        showThumb = isProgressVisible && isPlayerChromeVisible,
                        enabled = isProgressVisible,
                        isDragging = isScrubbing,
                        onDraggingChange = { isScrubbing = it },
                        onSeekTo = mainViewModel::seekTo,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .then(
                                if (isFullscreen) {
                                    Modifier.windowInsetsPadding(
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                                        )
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .height(if (isFullscreen) FULLSCREEN_SCRUBBER_HEIGHT else 14.dp)
                            .graphicsLayer {
                                alpha = if (isProgressVisible) 1f else 0f
                            }
                    )
                }

                PlayerMode.AUDIO -> {
                    AudioPlayerSurface(
                        currentItem = currentItem,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        if (!isFullscreen) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .offset {
                        val progress = bottomSheetOffset()
                        val visiblePlayerHeight = playerHeightPx * calculateScaleFactorY(
                            progress,
                            playerHeight
                        )
                        IntOffset(
                            x = 0,
                            y = (visiblePlayerHeight - playerHeightPx).roundToInt()
                        )
                    }
                    .padding(top = playerHeight)
            ) {
                VideoDetailPanel(
                    videoDetailUiState = videoDetailUiState,
                    currentItem = currentItem,
                    myPlaylists = myPlaylists,
                    pitchValue = pitchValue,
                    tempoValue = tempoValue,
                    onPlayVideo = mainViewModel::playVideo,
                    onPitchPlusOne = mainViewModel::pitchPlusOne,
                    onPitchMinusOne = mainViewModel::pitchMinusOne,
                    onPitchInit = mainViewModel::initPitchValue,
                    onTempoPlusOne = mainViewModel::tempoPlusOne,
                    onTempoMinusOne = mainViewModel::tempoMinusOne,
                    onTempoInit = mainViewModel::initTempoValue,
                    onAddItemToPlaylist = mainViewModel::addItemToPlaylist,
                    onNavigateToChannelScreen = onNavigateToChannelScreen,
                    bottomSheetState = bottomSheetState,
                    listState = detailListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                beforeFullscreen = null
                                onVideoDetailTouchActiveChangedState(true)
                                try {
                                    do {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                    } while (event.changes.any { it.pressed })
                                } finally {
                                    onVideoDetailTouchActiveChangedState(false)
                                }
                            }
                        }
                        .graphicsLayer {
                            val progress = bottomSheetOffset()
                            alpha = if (progress < 0) 1f else progress.pow(3).coerceAtLeast(0f)
                        }
                )
                PlaylistFloatingButton(
                    currentPlaylist = currentPlaylist,
                    playlistTitle = currentPlaylistInfo?.title,
                    bottomSheetState = bottomSheetState,
                    onClick = { showPlaylistModal = true },
                    bottomSheetOffset = bottomSheetOffset,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 24.dp)
                )
            }
        }

    }
}

@Composable
private fun PlayerVideoChromeOverlay(
    isPlaying: Boolean,
    isChromeVisible: Boolean,
    isScrubbing: Boolean,
    onChromeVisibleChange: (Boolean) -> Unit,
    mediaPositionProvider: () -> Long,
    mediaDurationProvider: () -> Long,
    onCollapse: () -> Unit,
    onQualityClick: (() -> Unit)?,
    onFullscreenClick: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    hasPrevious: Boolean,
    hasNext: Boolean,
    isFullscreen: Boolean,
    modifier: Modifier = Modifier
) {
    var displayedPositionMs by remember { mutableLongStateOf(mediaPositionProvider().coerceAtLeast(0L)) }
    var displayedDurationMs by remember { mutableLongStateOf(mediaDurationProvider().coerceAtLeast(0L)) }
    var seekFeedbackDirection by remember { mutableIntStateOf(0) }
    var seekFeedbackSequence by remember { mutableIntStateOf(0) }
    val isChromeVisibleState by rememberUpdatedState(isChromeVisible)
    val mediaPositionProviderState by rememberUpdatedState(mediaPositionProvider)
    val mediaDurationProviderState by rememberUpdatedState(mediaDurationProvider)

    LaunchedEffect(Unit) {
        while (true) {
            displayedPositionMs = mediaPositionProviderState().coerceAtLeast(0L)
            displayedDurationMs = mediaDurationProviderState().coerceAtLeast(0L)
            delay(300)
        }
    }

    LaunchedEffect(seekFeedbackDirection, seekFeedbackSequence) {
        if (seekFeedbackDirection != 0) {
            delay(650)
            seekFeedbackDirection = 0
        }
    }

    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(isChromeVisible, isScrubbing, accessibility) {
        if (isChromeVisible && !isScrubbing) {
            val timeout = accessibility?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = 3_000L,
                containsIcons = true,
                containsText = true,
                containsControls = true
            ) ?: 3_000L
            delay(timeout)
            onChromeVisibleChange(false)
        }
    }

    fun handleSingleTap() {
        seekFeedbackDirection = 0
        onChromeVisibleChange(!isChromeVisibleState)
    }
    fun handleDoubleTap(direction: Int) {
        onChromeVisibleChange(false)
        seekFeedbackDirection = direction
        seekFeedbackSequence++
        onSeekBy(direction * PLAYER_DOUBLE_TAP_SEEK_MS)
    }

    Box(
        modifier = modifier
    ) {
        if (isChromeVisible) {
            PlayerChromeScrim(modifier = Modifier.fillMaxSize())
        }
        val revealLabel = stringResource(R.string.player_show_controls)
        PlayerGestureLayer(
            isFullscreen = isFullscreen,
            onTap = ::handleSingleTap,
            onSeekBackward = { handleDoubleTap(-1) },
            onSeekForward = { handleDoubleTap(1) },
            modifier = Modifier.fillMaxSize().then(
                if (isChromeVisible) Modifier else Modifier.semantics {
                    role = Role.Button
                    contentDescription = revealLabel
                    onClick {
                        onChromeVisibleChange(true)
                        true
                    }
                }
            )
        )
        if (isChromeVisible) {
            PlayerChromeControls(
                isPlaying = isPlaying,
                displayedPositionMs = displayedPositionMs,
                displayedDurationMs = displayedDurationMs,
                onCollapse = onCollapse,
                onQualityClick = onQualityClick,
                onFullscreenClick = onFullscreenClick,
                onPlayPause = onPlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                hasPrevious = hasPrevious,
                hasNext = hasNext,
                isFullscreen = isFullscreen,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isFullscreen) {
                            Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                        } else {
                            Modifier
                        }
                    )
            )
        }
        if (seekFeedbackDirection != 0) {
            SeekFeedbackBadge(
                direction = seekFeedbackDirection,
                modifier = Modifier
                    .align(
                        if (seekFeedbackDirection < 0) {
                            Alignment.CenterStart
                        } else {
                            Alignment.CenterEnd
                        }
                    )
                    .padding(horizontal = 58.dp)
            )
        }
    }
}

private data class DetailScrollAnchor(val index: Int, val offset: Int)

private val FULLSCREEN_SCRUBBER_HEIGHT = 48.dp

private const val PLAYER_DOUBLE_TAP_SEEK_MS = 5_000L

@Composable
private fun PlayerChromeScrim(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color.Black.copy(alpha = 0.45f),
                    0.46f to Color.Black.copy(alpha = 0.18f),
                    1f to Color.Black.copy(alpha = 0.52f)
                )
            )
        )
    )
}

@Composable
private fun PlayerGestureLayer(
    isFullscreen: Boolean,
    onTap: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onTapState by rememberUpdatedState(onTap)
    val onSeekBackwardState by rememberUpdatedState(onSeekBackward)
    val onSeekForwardState by rememberUpdatedState(onSeekForward)

    Row(modifier = modifier) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(isFullscreen) {
                    detectPlayerTapGestures(
                        onTap = { onTapState() },
                        onDoubleTap = { onSeekBackwardState() }
                    )
                }
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(isFullscreen) {
                    detectPlayerTapGestures(
                        onTap = { onTapState() },
                        onDoubleTap = { onSeekForwardState() }
                    )
                }
        )
    }
}

@Composable
private fun PlayerChromeControls(
    isPlaying: Boolean,
    displayedPositionMs: Long,
    displayedDurationMs: Long,
    onCollapse: () -> Unit,
    onQualityClick: (() -> Unit)?,
    onFullscreenClick: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    hasPrevious: Boolean,
    hasNext: Boolean,
    isFullscreen: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChromeIconButton(
                iconRes = R.drawable.baseline_arrow_back_24,
                contentDescription = stringResource(R.string.player_collapse),
                onClick = onCollapse
            )
            Spacer(modifier = Modifier.weight(1f))
            if (onQualityClick != null) {
                ChromeIconButton(
                    iconRes = R.drawable.baseline_more_vert_24,
                    contentDescription = stringResource(R.string.player_quality_settings),
                    onClick = onQualityClick
                )
            }
        }
        Row(
            modifier = if (isFullscreen) {
                Modifier
                    .align(Alignment.Center)
                    .width(248.dp)
            } else {
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 98.dp)
            },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChromeIconButton(
                iconRes = R.drawable.baseline_skip_previous_24,
                contentDescription = stringResource(R.string.player_previous),
                onClick = onPrevious,
                enabled = hasPrevious,
                iconSize = 32.dp
            )
            ChromeIconButton(
                iconRes = if (isPlaying) {
                    R.drawable.baseline_pause_24
                } else {
                    R.drawable.baseline_play_arrow_24
                },
                contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                onClick = onPlayPause,
                iconSize = 40.dp
            )
            ChromeIconButton(
                iconRes = R.drawable.baseline_skip_next_24,
                contentDescription = stringResource(R.string.player_next),
                onClick = onNext,
                enabled = hasNext,
                iconSize = 32.dp
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = 18.dp,
                    end = 18.dp,
                    bottom = if (isFullscreen) FULLSCREEN_SCRUBBER_HEIGHT + 8.dp else 18.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${formatPlaybackTime(displayedPositionMs)} / ${formatPlaybackTime(displayedDurationMs)}",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Spacer(modifier = Modifier.weight(1f))
            ChromeIconButton(
                iconRes = if (isFullscreen) {
                    R.drawable.baseline_fullscreen_exit_24
                } else {
                    R.drawable.baseline_fullscreen_24
                },
                contentDescription = stringResource(if (isFullscreen) R.string.player_exit_fullscreen else R.string.player_fullscreen),
                onClick = onFullscreenClick
            )
        }
    }
}

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectPlayerTapGestures(
    onTap: () -> Unit,
    onDoubleTap: () -> Unit
) {
    awaitEachGesture {
        val firstDown = awaitFirstDown(requireUnconsumed = false)
        val firstPosition = firstDown.position
        var moved = false
        do {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull()
            if (change != null && (change.position - firstPosition).getDistance() > viewConfiguration.touchSlop) {
                moved = true
            }
        } while (event.changes.any { it.pressed })

        if (moved) {
            return@awaitEachGesture
        }

        // Wait for the second tap before revealing controls under the user's finger.
        val secondDown = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
            awaitFirstDown(requireUnconsumed = false)
        }
        if (secondDown == null) {
            onTap()
        } else {
            val secondPosition = secondDown.position
            var secondMoved = false
            do {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull()
                if (
                    change != null &&
                    (change.position - secondPosition).getDistance() > viewConfiguration.touchSlop
                ) {
                    secondMoved = true
                }
            } while (event.changes.any { it.pressed })
            if (!secondMoved) {
                onDoubleTap()
            }
        }
    }
}

private fun formatPlaybackTime(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

@Composable
private fun ChromeIconButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconSize: Dp = 24.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.34f),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun PlayerVideoProgressTrack(
    mediaPositionProvider: () -> Long,
    mediaDurationProvider: () -> Long,
    showThumb: Boolean,
    enabled: Boolean,
    isDragging: Boolean,
    onDraggingChange: (Boolean) -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var displayedPositionMs by remember { mutableLongStateOf(mediaPositionProvider().coerceAtLeast(0L)) }
    var displayedDurationMs by remember { mutableLongStateOf(mediaDurationProvider().coerceAtLeast(0L)) }
    var dragPositionMs by remember { mutableLongStateOf(0L) }
    val draggingNow by rememberUpdatedState(isDragging)
    val mediaPositionProviderState by rememberUpdatedState(mediaPositionProvider)
    val mediaDurationProviderState by rememberUpdatedState(mediaDurationProvider)

    LaunchedEffect(Unit) {
        while (true) {
            if (!draggingNow) {
                displayedPositionMs = mediaPositionProviderState().coerceAtLeast(0L)
                displayedDurationMs = mediaDurationProviderState().coerceAtLeast(0L)
            }
            delay(300)
        }
    }

    val seekLabel = stringResource(R.string.player_seek_position)
    val canSeek = enabled && displayedDurationMs > 0L
    PlaybackScrubber(
        positionMs = if (isDragging) dragPositionMs else displayedPositionMs,
        durationMs = displayedDurationMs.takeIf { it > 0 } ?: 1L,
        showThumb = showThumb || isDragging,
        enabled = canSeek,
        onPreviewPosition = { positionMs ->
            onDraggingChange(true)
            dragPositionMs = positionMs
        },
        onSeekTo = { positionMs ->
            onSeekTo(positionMs)
            dragPositionMs = positionMs
            displayedPositionMs = positionMs
            onDraggingChange(false)
        },
        onScrubCancel = {
            onDraggingChange(false)
        },
        modifier = modifier.then(
            if (canSeek) Modifier.semantics {
                contentDescription = seekLabel
                val duration = displayedDurationMs.toFloat()
                progressBarRangeInfo = ProgressBarRangeInfo(displayedPositionMs.toFloat().coerceIn(0f, duration), 0f..duration)
                setProgress { value ->
                    onSeekTo(value.coerceIn(0f, duration).toLong())
                    true
                }
            } else Modifier
        )
    )
}

@Composable
private fun SeekFeedbackBadge(
    direction: Int,
    modifier: Modifier = Modifier
) {
    // Keep the badge transparent to taps so repeated seeks reach the gesture layer.
    Box(
        modifier = modifier
            .size(74.dp)
            .background(Color.Black.copy(alpha = 0.38f), RoundedCornerShape(37.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(
                if (direction < 0) {
                    R.string.player_seek_backward_feedback
                } else {
                    R.string.player_seek_forward_feedback
                }
            ),
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlaybackScrubber(
    positionMs: Long,
    durationMs: Long,
    showThumb: Boolean,
    enabled: Boolean,
    onPreviewPosition: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onScrubCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var scrubberHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val trackHeightPx = with(density) { 2.dp.roundToPx() }
    val thumbDiameterPx = with(density) { 6.dp.roundToPx() }
    val thumbRadiusPx = thumbDiameterPx / 2
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val trackTopPx = (scrubberHeightPx - trackHeightPx).coerceAtLeast(0)
    val trackCenterYPx = trackTopPx + (trackHeightPx / 2f)
    val thumbTopPx = (trackCenterYPx - (thumbDiameterPx / 2f)).roundToInt()

    fun positionFromOffset(offset: Offset): Long {
        val width = trackWidthPx.coerceAtLeast(1)
        return ((offset.x.coerceIn(0f, width.toFloat()) / width.toFloat()) * safeDuration).toLong()
    }

    Box(
        modifier = modifier
            .onSizeChanged {
                trackWidthPx = it.width
                scrubberHeightPx = it.height
            }
            .then(
                if (enabled) {
                    Modifier.pointerInput(safeDuration) {
                        awaitEachGesture {
                            var latestPosition = 0L
                            var activeScrub = false
                            var commitScrub = false
                            try {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                down.consume()
                                activeScrub = true
                                latestPosition = positionFromOffset(down.position)
                                onPreviewPosition(latestPosition)
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull()
                                    event.changes.forEach { it.consume() }
                                    if (change != null) {
                                        latestPosition = positionFromOffset(change.position)
                                        onPreviewPosition(latestPosition)
                                    }
                                } while (event.changes.any { it.pressed })
                                commitScrub = true
                            } finally {
                                if (activeScrub) {
                                    if (commitScrub) {
                                        onSeekTo(latestPosition)
                                    } else {
                                        onScrubCancel()
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, trackTopPx) }
                .height(2.dp)
                .background(Color.White.copy(alpha = 0.42f))
            )
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .offset { IntOffset(0, trackTopPx) }
                .height(2.dp)
                .background(AppColors.BlueBackground)
        )
        if (showThumb) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (trackWidthPx * progress).roundToInt() - thumbRadiusPx,
                            y = thumbTopPx
                        )
                    }
                    .size(6.dp)
                    .background(AppColors.BlueBackground, RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun AudioPlayerSurface(
    currentItem: PlayableItem?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(AppColors.BlueBackground)
            .padding(horizontal = 28.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth(0.48f)
                    .height(150.dp)
            ) {}
            Text(
                text = currentItem?.title.orEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            val subtitle = (currentItem as? PlayableItem.Local)?.artist
                ?: (currentItem as? PlayableItem.Remote)?.video?.uploaderName
                ?: ""
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 6.dp),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.76f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun Modifier.changeMainBackgroundAlpha(bottomSheetOffset: Float): Modifier {
    if (bottomSheetOffset < 0) return this.graphicsLayer { alpha = 1f }
    return this.graphicsLayer { alpha = (bottomSheetOffset.pow(3)).coerceAtLeast(0f) }
}

private fun calculateDefaultScaleX(bottomSheetOffset: Float): Float {
    val t = (bottomSheetOffset / 0.2f).coerceIn(0f, 1f)
    val easedT = t * t * t
    return GraphicsLayerConstants.MIN_SCALE + (1f - GraphicsLayerConstants.MIN_SCALE) * easedT
}

private fun calculateScaleFactorY(bottomSheetOffset: Float, playerHeight: androidx.compose.ui.unit.Dp): Float {
    val minScale = PEEK_HEIGHT.value / playerHeight.value
    return when {
        bottomSheetOffset <= GraphicsLayerConstants.FULLY_EXPANDED -> minScale
        else -> lerp(start = minScale, stop = 1f, fraction = bottomSheetOffset)
    }
}
