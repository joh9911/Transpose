package com.example.main.components.bottomsheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.trace
import com.example.main.MainViewModel
import com.example.main.components.appbar.SearchBarState

private fun Modifier.scrimOverlay(bottomSheetOffset: () -> Float): Modifier = this.drawBehind {
    trace("PlayerBottomSheetScaffold.scrimOverlay.draw") {
        val offset = bottomSheetOffset()
        if (offset > 0f) {
            val alpha = 0.7f * offset.coerceIn(0f, 1f)
            drawRect(Color.Black.copy(alpha = alpha))
        }
    }
}

@OptIn(
    ExperimentalMaterial3Api::class
)
@Composable
fun PlayerBottomSheetScaffold(
    updateIsSheetLayoutComplete: (Boolean) -> Unit,
    topAppBar: @Composable() (() -> Unit)? = null,
    bottomSheetState: SheetState,
    innerPadding: PaddingValues,
    mainViewModel: MainViewModel,
    searchBarState: SearchBarState,
    bottomSheetOffset: () -> Float,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onNavigateToChannelScreen: (String) -> Unit,
    isLocalSearchActive: Boolean,
    onStopPlayback: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val density = LocalDensity.current


    val searchBarClosedSheetPeekHeight = remember(innerPadding) {
        innerPadding.calculateBottomPadding() + 56.dp
    }

    val navigationBarHeight = with(density) {
        WindowInsets.navigationBars.getBottom(density).toDp()
    }
    val searchBarOpenedSheetPeekHeight = remember(navigationBarHeight) {
        navigationBarHeight + 56.dp
    }

    val scaffoldState = rememberBottomSheetScaffoldState(
        bottomSheetState = bottomSheetState
    )
    var isSheetSwipeEnabled by remember { mutableStateOf(true) }

    val sheetPeekHeight = remember(
        bottomSheetState.currentValue,
        searchBarState,
        isLocalSearchActive,
        isFullscreen,
        searchBarClosedSheetPeekHeight,
        searchBarOpenedSheetPeekHeight
    ) {
        if (isFullscreen) {
            1.dp
        } else {
            when (bottomSheetState.currentValue) {
                SheetValue.Hidden -> 1.dp
                else -> if (searchBarState == SearchBarState.CLOSED && !isLocalSearchActive) {
                    searchBarClosedSheetPeekHeight
                } else {
                    searchBarOpenedSheetPeekHeight
                }
            }
        }
    }

    val scaffoldBottomPadding by remember(isFullscreen, isLocalSearchActive, bottomSheetOffset) {
        derivedStateOf {
            val currentOffset = bottomSheetOffset()
            if (isFullscreen || isLocalSearchActive) {
                0.dp
            } else {
                when {
                    currentOffset <= 0.0f -> {
                        val progress = (currentOffset * 25).coerceIn(-1f, 0f)
                        (56 * (1 + progress)).coerceAtLeast(0f).dp
                    }
                    currentOffset >= 1.0f -> 56.dp
                    else -> {
                        val progress = currentOffset.coerceIn(0f, 1f)
                        (56 * progress).dp
                    }
                }
            }
        }
    }

    LaunchedEffect(bottomSheetState) {
        snapshotFlow { bottomSheetState.currentValue }.collect {
            when (it) {
                SheetValue.Hidden -> {
                    onStopPlayback()
                }

                SheetValue.Expanded -> {}
                SheetValue.PartiallyExpanded -> {}
            }
        }
    }

    BottomSheetScaffold(
        sheetContainerColor = if (isFullscreen) Color.Black else Color.White,
        sheetMaxWidth = if (isFullscreen) Dp.Unspecified else BottomSheetDefaults.SheetMaxWidth,
        scaffoldState = scaffoldState,
        modifier = Modifier
            .onGloballyPositioned { coordinates ->
                if (coordinates.size.height > 0) {
                    updateIsSheetLayoutComplete(true)
                }
            }
            .padding(bottom = scaffoldBottomPadding),
        sheetContent = {
            PlayerBottomSheet(
                mainViewModel = mainViewModel,
                bottomSheetState = bottomSheetState,
                bottomSheetOffset = bottomSheetOffset,
                isFullscreen = isFullscreen,
                onFullscreenChange = onFullscreenChange,
                onNavigateToChannelScreen = onNavigateToChannelScreen,
                onVideoDetailTouchActiveChanged = { isActive ->
                    isSheetSwipeEnabled = !isActive
                },
            )
        },
        sheetShape = RectangleShape,
        sheetPeekHeight = sheetPeekHeight,
        topBar = {
            if (!isFullscreen) {
                Box {
                    topAppBar?.invoke()
                    Box(modifier = Modifier.matchParentSize().scrimOverlay(bottomSheetOffset))
                }
            }
        },
        sheetSwipeEnabled = !isFullscreen && isSheetSwipeEnabled,
        sheetDragHandle = null,
    ) { playerBottomSheetInnerPadding ->
        Box {
            content(playerBottomSheetInnerPadding)
            if (!isFullscreen) {
                Box(modifier = Modifier.fillMaxSize().scrimOverlay(bottomSheetOffset))
            }
        }
    }
}
