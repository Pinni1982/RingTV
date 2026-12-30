package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CameraEvent
import com.example.data.model.StreamProtocol
import com.example.ui.components.VideoPlaybackStatus
import com.example.ui.components.VideoPlayerSurface
import com.example.ui.components.VideoResizeMode
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SecurityBlueBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.TimeFormatter

@Composable
fun ClipPlayerScreen(
    event: CameraEvent,
    videoUrl: String,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var status by remember(videoUrl) {
        mutableStateOf<VideoPlaybackStatus>(VideoPlaybackStatus.Connecting)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        VideoPlayerSurface(
            streamUrl = videoUrl,
            protocol = StreamProtocol.HTTP_VIDEO,
            isMuted = false,
            forceRtspTcp = true,
            resizeMode = VideoResizeMode.FIT,
            showNativeController = true,
            onStatusChanged = { status = it },
            modifier = Modifier.fillMaxSize(),
        )

        if (status is VideoPlaybackStatus.Connecting || status is VideoPlaybackStatus.Buffering) {
            CircularProgressIndicator(
                color = SecurityBlueBright,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp),
            )
        } else if (status is VideoPlaybackStatus.Error) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianBg.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            ) {
                Text(
                    text = (status as VideoPlaybackStatus.Error).message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AlertCrimson,
                    modifier = Modifier.padding(18.dp),
                )
            }
        }

        // Top info header with Back button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(ObsidianBg.copy(alpha = 0.85f), Color.Transparent)
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledTonalIconButton(
                onClick = onBack,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = ObsidianBg.copy(alpha = 0.72f),
                    contentColor = TextPrimary,
                ),
                modifier = Modifier.testTag("clip_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                )
            }
            Column {
                Text(
                    text = "${event.cameraName} — ${event.displayKind}",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Text(
                    text = TimeFormatter.formatExact(event.createdAtIso),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }
    }
}
