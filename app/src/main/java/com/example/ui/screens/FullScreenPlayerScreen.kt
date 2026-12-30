package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import android.app.Activity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.CameraItem
import com.example.ui.components.VideoPlaybackStatus
import com.example.ui.components.VideoPlayerSurface
import com.example.ui.components.VideoResizeMode
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.MotionAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SecurityBlueBright
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.TimeFormatter
import kotlinx.coroutines.delay

@Composable
fun FullScreenPlayerScreen(
    camera: CameraItem,
    totalCameras: Int,
    imageLoader: ImageLoader,
    snapshotEpoch: Long,
    startMuted: Boolean,
    forceRtspTcp: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onPrevCamera: () -> Unit,
    onNextCamera: () -> Unit,
    onRefreshSnapshot: () -> Unit,
    onToggleLight: () -> Unit,
    onToggleSiren: () -> Unit,
    onLinkStream: () -> Unit,
    onPlayLatestClip: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(view) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    var showOverlay by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isMuted by remember(camera.id) { mutableStateOf(startMuted) }
    var resizeMode by remember { mutableStateOf(VideoResizeMode.FIT) }
    var reconnectKey by remember { mutableIntStateOf(0) }
    var status by remember(camera.id) {
        mutableStateOf<VideoPlaybackStatus>(VideoPlaybackStatus.Connecting)
    }
    var clockText by remember { mutableStateOf(TimeFormatter.formatClockNow()) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = TimeFormatter.formatClockNow()
            delay(30_000L)
        }
    }

    // Auto-hide TV OSD after 6 seconds of inactivity when live stream is playing
    LaunchedEffect(showOverlay, interactionTick, status, camera.hasLiveStream) {
        if (showOverlay && camera.hasLiveStream && status is VideoPlaybackStatus.Playing) {
            delay(6_000L)
            showOverlay = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    if (!showOverlay && totalCameras > 1 && event.key == Key.DirectionLeft) {
                        onPrevCamera()
                        true
                    } else if (!showOverlay && totalCameras > 1 && event.key == Key.DirectionRight) {
                        onNextCamera()
                        true
                    } else if (!showOverlay &&
                        (event.key == Key.DirectionCenter ||
                            event.key == Key.Enter ||
                            event.key == Key.DirectionUp ||
                            event.key == Key.DirectionDown)
                    ) {
                        showOverlay = true
                        interactionTick++
                        true
                    } else {
                        interactionTick++
                        false
                    }
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                showOverlay = !showOverlay
                interactionTick++
            }
            .focusable(),
    ) {
        if (camera.hasLiveStream && !camera.liveStreamUrl.isNullOrBlank()) {
            VideoPlayerSurface(
                streamUrl = camera.liveStreamUrl,
                protocol = camera.streamProtocol,
                isMuted = isMuted,
                forceRtspTcp = forceRtspTcp,
                resizeMode = resizeMode,
                showNativeController = false,
                reconnectKey = reconnectKey,
                onStatusChanged = { status = it },
                modifier = Modifier.fillMaxSize(),
            )

            when (val s = status) {
                VideoPlaybackStatus.Connecting, VideoPlaybackStatus.Buffering -> {
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = SecurityBlueBright,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "Connecting to ${camera.streamProtocol.badge} stream…",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                        }
                    }
                }

                is VideoPlaybackStatus.Error -> {
                    Surface(
                        color = SlateSurface.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Live Stream Unavailable",
                                style = MaterialTheme.typography.titleLarge,
                                color = AlertCrimson,
                            )
                            Text(
                                text = s.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = { reconnectKey++ },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Retry")
                                }
                                OutlinedButton(
                                    onClick = onLinkStream,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Edit URL")
                                }
                            }
                        }
                    }
                }

                else -> Unit
            }
        } else {
            // High-res authenticated Ring snapshot viewer with live refresh
            AsyncImage(
                model = R.drawable.img_camera_standby,
                contentDescription = stringResource(R.string.cd_camera_standby),
                imageLoader = imageLoader,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (camera.snapshotUrl != null) {
                val request = remember(camera.snapshotUrl, snapshotEpoch) {
                    ImageRequest.Builder(context)
                        .data("${camera.snapshotUrl}?t=$snapshotEpoch")
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = "${camera.name} live snapshot",
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Auto-hiding OSD Overlay
        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                // Top gradient bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.88f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = onBack,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = ObsidianBg.copy(alpha = 0.7f),
                                contentColor = TextPrimary,
                            ),
                            modifier = Modifier.testTag("player_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                            )
                        }
                        Column {
                            Text(
                                text = camera.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (camera.hasLiveStream) LiveGreen else SecurityBlueBright)
                                )
                                Text(
                                    text = if (camera.hasLiveStream) {
                                        "LIVE • ${camera.streamProtocol.badge}"
                                    } else {
                                        "RING SNAPSHOT FEED"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }

                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = TextPrimary,
                    )
                }

                // Bottom controls bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.92f))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!camera.hasLiveStream && camera.ringDeviceId != null) {
                        Surface(
                            color = SlateSurface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Showing auto-refreshing Ring snapshots. Link an RTSP/HLS bridge URL for 24/7 live video.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(12.dp))
                                Button(
                                    onClick = onLinkStream,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("player_link_stream_button"),
                                ) {
                                    Icon(Icons.Filled.Link, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Link Live")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (camera.hasLiveStream) {
                                PlayerControlButton(
                                    icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = stringResource(if (isMuted) R.string.cd_unmute else R.string.cd_mute),
                                    onClick = {
                                        isMuted = !isMuted
                                        interactionTick++
                                    },
                                    active = !isMuted,
                                )
                                PlayerControlButton(
                                    icon = Icons.Filled.AspectRatio,
                                    contentDescription = stringResource(R.string.cd_aspect_ratio),
                                    onClick = {
                                        val all = VideoResizeMode.entries
                                        resizeMode = all[(resizeMode.ordinal + 1) % all.size]
                                        interactionTick++
                                    },
                                )
                                PlayerControlButton(
                                    icon = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh),
                                    onClick = {
                                        reconnectKey++
                                        interactionTick++
                                    },
                                )
                            } else {
                                PlayerControlButton(
                                    icon = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh),
                                    onClick = {
                                        onRefreshSnapshot()
                                        interactionTick++
                                    },
                                )
                            }

                            if (camera.ringDeviceId != null) {
                                PlayerControlButton(
                                    icon = Icons.Filled.PlayCircleOutline,
                                    contentDescription = "Play latest event clip",
                                    onClick = onPlayLatestClip,
                                )
                            }

                            if (camera.supportsLight) {
                                PlayerControlButton(
                                    icon = if (camera.lightOn) Icons.Filled.LightMode else Icons.Outlined.WbSunny,
                                    contentDescription = stringResource(R.string.cd_floodlight),
                                    onClick = onToggleLight,
                                    active = camera.lightOn,
                                    activeColor = MotionAmber,
                                    enabled = !isBusy,
                                )
                            }

                            if (camera.supportsSiren) {
                                PlayerControlButton(
                                    icon = Icons.Filled.NotificationsActive,
                                    contentDescription = stringResource(R.string.cd_siren),
                                    onClick = onToggleSiren,
                                    active = camera.sirenOn,
                                    activeColor = AlertCrimson,
                                    enabled = !isBusy,
                                )
                            }
                        }

                        if (totalCameras > 1) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlayerControlButton(
                                    icon = Icons.Filled.ChevronLeft,
                                    contentDescription = stringResource(R.string.cd_prev_camera),
                                    onClick = onPrevCamera,
                                )
                                PlayerControlButton(
                                    icon = Icons.Filled.ChevronRight,
                                    contentDescription = stringResource(R.string.cd_next_camera),
                                    onClick = onNextCamera,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    activeColor: Color = SecurityBlueBright,
    enabled: Boolean = true,
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) activeColor.copy(alpha = 0.9f) else SlateSurface.copy(alpha = 0.85f),
            contentColor = if (active) ObsidianBg else TextPrimary,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(22.dp),
        )
    }
}
