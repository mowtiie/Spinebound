package com.mowtiie.spinebound.ui.details

import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.TooltipIconButtonStyle
import com.mowtiie.spinebound.ui.components.toast
import java.io.File

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
private const val LIGHT_SURFACE_LUMINANCE = 0.5f

// The cover on its own, as large as the screen allows. Pinch to zoom, drag to move, double tap to zoom in and out.
// The stored cover shows at once; a sharper copy, when there is one, replaces it.
@Composable
internal fun CoverViewer(
    title: String,
    coverPath: String,
    sharpCover: ByteArray?,
    saveResult: Boolean?,
    onSaveClick: () -> Unit,
    onSaveResultShown: () -> Unit,
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        var zoom by remember { mutableFloatStateOf(MIN_ZOOM) }
        var pan by remember { mutableStateOf(Offset.Zero) }
        var size by remember { mutableStateOf(IntSize.Zero) }

        // The picture can be moved only as far as its edges reach the screen's, so it cannot be lost off it.
        fun clamped(offset: Offset, atZoom: Float): Offset {
            val reachX = size.width * (atZoom - 1f) / 2f
            val reachY = size.height * (atZoom - 1f) / 2f
            return Offset(offset.x.coerceIn(-reachX, reachX), offset.y.coerceIn(-reachY, reachY))
        }
        val transformState = rememberTransformableState { zoomChange, panChange, _ ->
            zoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
            pan = clamped(pan + panChange, zoom)
        }
        val description = stringResource(R.string.details_cover_viewer, title)
        // The viewer is a window of its own, over the screen's snackbars, so it says things itself.
        val snackbarHostState = remember { SnackbarHostState() }
        SaveResultNotice(saveResult, snackbarHostState, onSaveResultShown)
        BarIconsFollowTheme()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        zoom = if (zoom > MIN_ZOOM) MIN_ZOOM else DOUBLE_TAP_ZOOM
                        pan = Offset.Zero
                    })
                }
                .transformable(transformState)
        ) {
            val picture = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                }
            // The stored cover stays underneath, so nothing goes blank while the sharper one is decoded.
            AsyncImage(
                model = File(coverPath),
                contentDescription = description,
                modifier = picture,
                contentScale = ContentScale.Fit
            )
            if (sharpCover != null) {
                AsyncImage(
                    model = sharpCover,
                    contentDescription = null,
                    modifier = picture,
                    contentScale = ContentScale.Fit
                )
            }
            TooltipIconButton(
                icon = R.drawable.ic_close,
                label = stringResource(R.string.details_cover_close),
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(8.dp),
                style = TooltipIconButtonStyle.FILLED_TONAL
            )
            // In a box of its own, since the tooltip around a button does not take the alignment.
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(8.dp)
            ) {
                TooltipIconButton(
                    icon = R.drawable.ic_download,
                    label = stringResource(R.string.details_cover_save),
                    onClick = onSaveClick,
                    style = TooltipIconButtonStyle.FILLED_TONAL
                )
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }
    }
}

@Composable
private fun SaveResultNotice(result: Boolean?, hostState: SnackbarHostState, onShown: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(result) {
        if (result == null) return@LaunchedEffect
        if (result) {
            context.toast(R.string.details_cover_saved)
        } else {
            hostState.showSnackbar(resources.getString(R.string.details_cover_save_failed))
        }
        currentOnShown()
    }
}

// A dialog has a window of its own, whose status and navigation bar icons would otherwise stay light on a light page.
@Composable
private fun BarIconsFollowTheme() {
    val view = LocalView.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > LIGHT_SURFACE_LUMINANCE
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        // The page runs under the bars, which show through.
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }
    }
}
