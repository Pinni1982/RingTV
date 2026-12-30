package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.GridLayoutMode
import com.example.ui.components.CameraCard
import com.example.ui.components.TvSelectableSurface
import com.example.ui.state.MainUiState
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.MotionAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SecurityBlue
import com.example.ui.theme.SecurityBlueBright
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CamerasScreen(
    uiState: MainUiState,
    imageLoader: ImageLoader,
    onOpenCamera: (String) -> Unit,
    onSignInClick: () -> Unit,
    onAddStreamClick: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onRefreshClick: () -> Unit,
    onCycleLayout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.cameras.isEmpty() && !uiState.isRefreshingCameras) {
        OnboardingHub(
            isRingConnected = uiState.isRingConnected,
            connectedEmail = uiState.connectedEmail,
            statusBanner = uiState.statusBannerMessage,
            imageLoader = imageLoader,
            onSignInClick = onSignInClick,
            onAddStreamClick = onAddStreamClick,
            onOpenSetupGuide = onOpenSetupGuide,
            onRefreshClick = onRefreshClick,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        // Header strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Cameras",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val liveCount = uiState.cameras.count { it.hasLiveStream }
                    val ringCount = uiState.ringDevices.size
                    StatusTag(
                        text = "${uiState.cameras.size} camera${if (uiState.cameras.size == 1) "" else "s"}",
                        dotColor = SecurityBlueBright,
                    )
                    if (liveCount > 0) {
                        StatusTag(text = "$liveCount live", dotColor = LiveGreen)
                    }
                    if (uiState.isRingConnected && ringCount > 0) {
                        StatusTag(text = "Ring Connected", dotColor = LiveGreen)
                    }
                    if (uiState.settings.layoutMode == GridLayoutMode.QUAD_LIVE) {
                        StatusTag(text = "2×2 Quad Mode", dotColor = MotionAmber)
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onCycleLayout,
                    modifier = Modifier.testTag("toggle_layout_button"),
                ) {
                    Icon(
                        imageVector = when (uiState.settings.layoutMode) {
                            GridLayoutMode.AUTO_GRID -> Icons.Filled.GridView
                            GridLayoutMode.QUAD_LIVE -> Icons.Filled.ViewQuilt
                            GridLayoutMode.SINGLE_COLUMN -> Icons.Filled.ViewAgenda
                        },
                        contentDescription = stringResource(R.string.cd_toggle_layout),
                        tint = TextPrimary,
                    )
                }

                IconButton(
                    onClick = onRefreshClick,
                    modifier = Modifier.testTag("refresh_cameras_button"),
                ) {
                    if (uiState.isRefreshingCameras) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = SecurityBlueBright,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh),
                            tint = TextPrimary,
                        )
                    }
                }

                IconButton(
                    onClick = onAddStreamClick,
                    modifier = Modifier.testTag("header_add_stream_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.cd_add_stream),
                        tint = SecurityBlueBright,
                    )
                }
            }
        }

        if (!uiState.statusBannerMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MotionAmber.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = MotionAmber,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = uiState.statusBannerMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (uiState.cameras.isEmpty() && uiState.isRefreshingCameras) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = SecurityBlueBright)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Loading Ring cameras…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                    )
                }
            }
        } else {
            val isQuad = uiState.settings.layoutMode == GridLayoutMode.QUAD_LIVE
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = when (uiState.settings.layoutMode) {
                    GridLayoutMode.SINGLE_COLUMN -> 1
                    GridLayoutMode.QUAD_LIVE -> if (maxWidth >= 560.dp) 2 else 1
                    GridLayoutMode.AUTO_GRID -> when {
                        maxWidth >= 1150.dp -> 3
                        maxWidth >= 600.dp -> 2
                        else -> 1
                    }
                }
                val displayedCameras = if (isQuad) uiState.cameras.take(4) else uiState.cameras

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = displayedCameras,
                        key = { it.id },
                    ) { camera ->
                        CameraCard(
                            camera = camera,
                            imageLoader = imageLoader,
                            snapshotEpoch = uiState.snapshotEpoch,
                            embedLiveVideo = isQuad && camera.hasLiveStream,
                            forceRtspTcp = uiState.settings.forceRtspTcp,
                            onClick = { onOpenCamera(camera.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHub(
    isRingConnected: Boolean,
    connectedEmail: String,
    statusBanner: String?,
    imageLoader: ImageLoader,
    onSignInClick: () -> Unit,
    onAddStreamClick: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_cameras)
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1060.dp)
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp, max = 290.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SlateSurface),
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_cameras,
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    placeholder = previewPainter,
                    error = previewPainter,
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBg.copy(alpha = 0.94f),
                                    ObsidianBg.copy(alpha = 0.65f),
                                    Color.Transparent,
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(24.dp)
                        .widthIn(max = 540.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SecurityBlue.copy(alpha = 0.22f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = null,
                                tint = SecurityBlueBright,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "ANDROID TV READY",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SecurityBlueBright,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isRingConnected) {
                            "No Cameras Found Yet"
                        } else {
                            "Your Ring Cameras, on the Big Screen"
                        },
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isRingConnected) {
                            "Connected as $connectedEmail. Refresh to sync devices or add a local RTSP/HLS bridge stream."
                        } else {
                            "Connect your Ring account for snapshots, event clips, and controls — or stream 24/7 live video via ring-mqtt, go2rtc, or Scrypted."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                    )
                }
            }

            if (!statusBanner.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MotionAmber.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            // Two connection option cards (side by side on TV/tablet, stacked on phone)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 660.dp
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ConnectOptionCard(
                            icon = Icons.Filled.Lock,
                            title = if (isRingConnected) "Sync Ring Cameras" else "Connect Ring Account",
                            description = if (isRingConnected) {
                                "Signed in as $connectedEmail. Pull your Ring doorbells, cams, and recent motion events."
                            } else {
                                "Direct OAuth2 sign-in with 2FA or refresh token. Auto-refreshing snapshots, recorded MP4 clips, floodlight & siren."
                            },
                            buttonText = if (isRingConnected) "Refresh Devices" else "Sign In to Ring",
                            isPrimary = true,
                            onClick = if (isRingConnected) onRefreshClick else onSignInClick,
                            testTag = "onboarding_ring_button",
                            modifier = Modifier.weight(1f),
                        )
                        ConnectOptionCard(
                            icon = Icons.Filled.Link,
                            title = "Add Live Stream (RTSP / HLS)",
                            description = "Continuous low-latency TV video from ring-mqtt, go2rtc, Scrypted, Homebridge, or any IP camera feed.",
                            buttonText = "Add Stream URL",
                            isPrimary = false,
                            onClick = onAddStreamClick,
                            testTag = "onboarding_stream_button",
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ConnectOptionCard(
                            icon = Icons.Filled.Lock,
                            title = if (isRingConnected) "Sync Ring Cameras" else "Connect Ring Account",
                            description = if (isRingConnected) {
                                "Signed in as $connectedEmail. Pull your Ring doorbells, cams, and recent motion events."
                            } else {
                                "Direct OAuth2 sign-in with 2FA or refresh token. Auto-refreshing snapshots, recorded MP4 clips, floodlight & siren."
                            },
                            buttonText = if (isRingConnected) "Refresh Devices" else "Sign In to Ring",
                            isPrimary = true,
                            onClick = if (isRingConnected) onRefreshClick else onSignInClick,
                            testTag = "onboarding_ring_button",
                        )
                        ConnectOptionCard(
                            icon = Icons.Filled.Link,
                            title = "Add Live Stream (RTSP / HLS)",
                            description = "Continuous low-latency TV video from ring-mqtt, go2rtc, Scrypted, Homebridge, or any IP camera feed.",
                            buttonText = "Add Stream URL",
                            isPrimary = false,
                            onClick = onAddStreamClick,
                            testTag = "onboarding_stream_button",
                        )
                    }
                }
            }

            // Setup guide action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                OutlinedButton(
                    onClick = onOpenSetupGuide,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_guide_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("View Bridge & TV Remote Setup Guide")
                }
            }
        }
    }
}

@Composable
private fun ConnectOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    buttonText: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    TvSelectableSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        containerColor = SlateSurface,
        unfocusedBorderColor = if (isPrimary) SecurityBlue.copy(alpha = 0.45f) else SlateBorder,
        testTag = testTag,
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isPrimary) SecurityBlue.copy(alpha = 0.18f) else SlateSurfaceHigh,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isPrimary) SecurityBlueBright else TextPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            Spacer(Modifier.height(2.dp))
            if (isPrimary) {
                Button(
                    onClick = onClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(buttonText)
                }
            } else {
                OutlinedButton(
                    onClick = onClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(buttonText)
                }
            }
        }
    }
}

@Composable
private fun StatusTag(text: String, dotColor: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = SlateSurfaceHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
            )
        }
    }
}
