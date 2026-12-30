package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Doorbell
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.CameraItem
import com.example.data.model.CameraKind
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.MotionAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SecurityBlue
import com.example.ui.theme.SecurityBlueBright
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.TimeFormatter

@Composable
fun CameraCard(
    camera: CameraItem,
    imageLoader: ImageLoader,
    snapshotEpoch: Long,
    embedLiveVideo: Boolean,
    forceRtspTcp: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_camera_standby)
    } else {
        null
    }

    var liveStatus by remember(camera.id, embedLiveVideo) {
        mutableStateOf<VideoPlaybackStatus>(VideoPlaybackStatus.Connecting)
    }

    TvSelectableSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        containerColor = SlateSurface,
        testTag = "camera_card_${camera.id}",
    ) { isFocused ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp))
                .background(ObsidianBg)
        ) {
            // Standby backdrop underneath snapshot or live stream
            AsyncImage(
                model = R.drawable.img_camera_standby,
                contentDescription = stringResource(R.string.cd_camera_standby),
                placeholder = previewPainter,
                error = previewPainter,
                imageLoader = imageLoader,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.85f,
            )

            // Embedded live stream (Quad mode) OR Ring authenticated snapshot
            if (embedLiveVideo && camera.hasLiveStream && !camera.liveStreamUrl.isNullOrBlank()) {
                VideoPlayerSurface(
                    streamUrl = camera.liveStreamUrl,
                    protocol = camera.streamProtocol,
                    isMuted = true,
                    forceRtspTcp = forceRtspTcp,
                    resizeMode = VideoResizeMode.ZOOM,
                    showNativeController = false,
                    useTextureView = true,
                    onStatusChanged = { liveStatus = it },
                    modifier = Modifier.fillMaxSize(),
                )
                if (liveStatus is VideoPlaybackStatus.Connecting || liveStatus is VideoPlaybackStatus.Buffering) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = SecurityBlueBright,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            } else if (camera.snapshotUrl != null) {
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
                    contentDescription = "${camera.name} camera snapshot",
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // Custom RTSP/HLS card in grid mode (not auto-playing all streams)
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = SecurityBlue.copy(alpha = 0.18f),
                        modifier = Modifier.size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = SecurityBlueBright,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "Select to open ${camera.streamProtocol.badge} live feed",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }

            // Bottom gradient scrim for crisp 10-foot legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                ObsidianBg.copy(alpha = 0.72f),
                                ObsidianBg.copy(alpha = 0.94f),
                            )
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = camera.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = buildList {
                            add(camera.roomLabel.ifBlank { camera.kind.label })
                            camera.lastEventAtIso?.let { iso ->
                                val rel = TimeFormatter.formatRelative(iso)
                                if (rel.isNotBlank()) add("Motion $rel")
                            }
                        }.joinToString(" • ")
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (camera.batteryPercent != null) {
                            TelemetryChip(
                                icon = if (camera.isCharging) {
                                    Icons.Filled.BatteryChargingFull
                                } else {
                                    Icons.Filled.BatteryStd
                                },
                                text = "${camera.batteryPercent}%",
                                tint = when {
                                    camera.batteryPercent <= 15 -> AlertCrimson
                                    camera.batteryPercent <= 30 -> MotionAmber
                                    else -> LiveGreen
                                },
                            )
                        }
                        if (camera.wifiRssiDbm != null) {
                            TelemetryChip(
                                icon = Icons.Filled.Wifi,
                                text = camera.signalQualityLabel ?: "${camera.wifiRssiDbm}",
                                tint = TextSecondary,
                            )
                        }
                    }
                }
            }

            // Top overlay row: Status badge + camera kind / light indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(camera = camera, embedLiveVideo = embedLiveVideo, liveStatus = liveStatus)

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (camera.supportsLight) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (camera.lightOn) {
                                MotionAmber.copy(alpha = 0.9f)
                            } else {
                                ObsidianBg.copy(alpha = 0.72f)
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (camera.lightOn) Icons.Filled.LightMode else Icons.Outlined.WbSunny,
                                    contentDescription = if (camera.lightOn) "Floodlight on" else "Floodlight off",
                                    tint = if (camera.lightOn) ObsidianBg else TextSecondary,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ObsidianBg.copy(alpha = 0.72f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (camera.kind == CameraKind.DOORBELL) {
                                    Icons.Filled.Doorbell
                                } else if (!camera.isOnline) {
                                    Icons.Filled.WifiOff
                                } else {
                                    Icons.Filled.Videocam
                                },
                                contentDescription = null,
                                tint = SecurityBlueBright,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    camera: CameraItem,
    embedLiveVideo: Boolean,
    liveStatus: VideoPlaybackStatus,
) {
    val (label, dotColor) = when {
        !camera.isOnline -> "OFFLINE" to AlertCrimson
        embedLiveVideo && camera.hasLiveStream && liveStatus is VideoPlaybackStatus.Error ->
            "STREAM ERR" to AlertCrimson
        camera.hasLiveStream -> "LIVE ${camera.streamProtocol.badge}" to LiveGreen
        else -> "SNAPSHOT" to SecurityBlueBright
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ObsidianBg.copy(alpha = 0.78f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
            )
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ObsidianBg.copy(alpha = 0.75f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
            )
        }
    }
}
