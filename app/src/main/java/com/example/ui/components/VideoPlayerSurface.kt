package com.example.ui.components

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.StreamProtocol

enum class VideoResizeMode(val label: String, val mode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM("Fill", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH("Stretch", AspectRatioFrameLayout.RESIZE_MODE_FILL),
}

sealed interface VideoPlaybackStatus {
    data object Connecting : VideoPlaybackStatus
    data object Playing : VideoPlaybackStatus
    data object Buffering : VideoPlaybackStatus
    data object Ended : VideoPlaybackStatus
    data class Error(val message: String) : VideoPlaybackStatus
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerSurface(
    streamUrl: String,
    protocol: StreamProtocol,
    modifier: Modifier = Modifier,
    isMuted: Boolean = true,
    forceRtspTcp: Boolean = true,
    resizeMode: VideoResizeMode = VideoResizeMode.FIT,
    showNativeController: Boolean = false,
    reconnectKey: Int = 0,
    onStatusChanged: (VideoPlaybackStatus) -> Unit = {},
) {
    val context = LocalContext.current

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context)
            .build()
            .apply {
                playWhenReady = true
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            }
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(streamUrl, protocol, forceRtspTcp, reconnectKey) {
        if (streamUrl.isBlank()) return@LaunchedEffect
        onStatusChanged(VideoPlaybackStatus.Connecting)
        val mediaItem = MediaItem.fromUri(streamUrl)
        val source: MediaSource = when (protocol) {
            StreamProtocol.RTSP, StreamProtocol.RTSPS -> {
                RtspMediaSource.Factory()
                    .setForceUseRtpTcp(forceRtspTcp)
                    .setTimeoutMs(8_000L)
                    .createMediaSource(mediaItem)
            }

            StreamProtocol.HLS -> {
                val dataSourceFactory = DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(10_000)
                    .setReadTimeoutMs(15_000)
                HlsMediaSource.Factory(dataSourceFactory)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(mediaItem)
            }

            else -> {
                val dataSourceFactory = DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(10_000)
                    .setReadTimeoutMs(15_000)
                ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(mediaItem)
            }
        }
        exoPlayer.stop()
        exoPlayer.setMediaSource(source)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val status = when (playbackState) {
                    Player.STATE_BUFFERING -> VideoPlaybackStatus.Buffering
                    Player.STATE_READY -> {
                        if (exoPlayer.isPlaying) VideoPlaybackStatus.Playing else VideoPlaybackStatus.Buffering
                    }
                    Player.STATE_ENDED -> VideoPlaybackStatus.Ended
                    else -> VideoPlaybackStatus.Connecting
                }
                onStatusChanged(status)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    onStatusChanged(VideoPlaybackStatus.Playing)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val friendly = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "Cannot reach stream host. Verify the IP, port, and Wi-Fi network."
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                        "Stream rejected connection (HTTP error). Check credentials or URL."
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                        "Unsupported stream format. Use H.264 RTSP, HLS (.m3u8), or MP4."
                    else -> error.localizedMessage ?: "Playback failed. Tap Retry to reconnect."
                }
                onStatusChanged(VideoPlaybackStatus.Error(friendly))
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                useController = showNativeController
                this.resizeMode = resizeMode.mode
                controllerAutoShow = showNativeController
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
            }
        },
        update = { view ->
            view.resizeMode = resizeMode.mode
            view.useController = showNativeController
        },
        modifier = modifier,
    )
}
