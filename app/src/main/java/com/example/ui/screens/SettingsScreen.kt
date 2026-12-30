package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomStreamEntry
import com.example.data.model.GridLayoutMode
import com.example.data.model.SnapshotInterval
import com.example.data.storage.StreamUrlValidator
import com.example.ui.state.MainUiState
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.SecurityBlueBright
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onSignInClick: () -> Unit,
    onDisconnectRing: () -> Unit,
    onRefreshDevices: () -> Unit,
    onAddStreamClick: () -> Unit,
    onEditStreamClick: (CustomStreamEntry) -> Unit,
    onDeleteStreamClick: (String) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onStartMutedChange: (Boolean) -> Unit,
    onForceRtspTcpChange: (Boolean) -> Unit,
    onSnapshotIntervalChange: (SnapshotInterval) -> Unit,
    onLayoutModeChange: (GridLayoutMode) -> Unit,
    onOpenSetupGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Settings & Connections",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
            )
        }

        // Ring Account section
        item {
            SettingsCard(
                icon = Icons.Filled.Lock,
                title = "Ring Account",
            ) {
                if (uiState.isRingConnected) {
                    Text(
                        text = "Connected as ${uiState.connectedEmail}",
                        style = MaterialTheme.typography.titleMedium,
                        color = LiveGreen,
                    )
                    Text(
                        text = "${uiState.ringDevices.size} Ring camera${if (uiState.ringDevices.size == 1) "" else "s"} synced • Session encrypted with Android Keystore",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onRefreshDevices,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Now")
                        }
                        OutlinedButton(
                            onClick = onDisconnectRing,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_disconnect_ring_button"),
                        ) {
                            Icon(Icons.Filled.Logout, null, Modifier.size(18.dp), tint = AlertCrimson)
                            Spacer(Modifier.width(6.dp))
                            Text("Disconnect", color = AlertCrimson)
                        }
                    }
                } else {
                    Text(
                        text = "Sign in to discover your Ring doorbells and cameras, view auto-refreshing snapshots, watch event clips, and control floodlights or sirens.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onSignInClick,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_signin_button"),
                    ) {
                        Icon(Icons.Filled.Lock, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Connect Ring Account")
                    }
                }
            }
        }

        // Custom RTSP / HLS streams section
        item {
            SettingsCard(
                icon = Icons.Filled.Link,
                title = "Live Stream URLs (RTSP / HLS)",
                action = {
                    Button(
                        onClick = onAddStreamClick,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_add_stream_button"),
                    ) {
                        Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add")
                    }
                },
            ) {
                if (uiState.customStreams.isEmpty()) {
                    Text(
                        text = "No live bridge streams added yet. Add RTSP or HLS URLs from ring-mqtt, go2rtc, Scrypted, or Homebridge for continuous live TV video.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.customStreams.forEachIndexed { idx, entry ->
                            val protocol = StreamUrlValidator.detectProtocol(entry.streamUrl)
                            val linkedCam = uiState.ringDevices.firstOrNull {
                                it.ringDeviceId == entry.linkedRingDeviceId
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SlateSurfaceHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = entry.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = LiveGreen.copy(alpha = 0.16f),
                                            ) {
                                                Text(
                                                    text = protocol.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = LiveGreen,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = entry.streamUrl,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (linkedCam != null) {
                                            Text(
                                                text = "Linked to Ring device: ${linkedCam.name}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SecurityBlueBright,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onEditStreamClick(entry) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit stream ${entry.name}",
                                            tint = TextSecondary,
                                        )
                                    }
                                    IconButton(onClick = { onDeleteStreamClick(entry.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete stream ${entry.name}",
                                            tint = AlertCrimson,
                                        )
                                    }
                                }
                            }
                            if (idx < uiState.customStreams.lastIndex) {
                                Spacer(Modifier.height(2.dp))
                            }
                        }
                    }
                }
            }
        }

        // TV & Playback Preferences
        item {
            SettingsCard(
                icon = Icons.Filled.Tv,
                title = "TV & Playback Preferences",
            ) {
                ToggleRow(
                    title = "Keep screen awake while viewing",
                    subtitle = "Prevents Android TV screensaver during live monitoring",
                    checked = uiState.settings.keepScreenOn,
                    onCheckedChange = onKeepScreenOnChange,
                )
                HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))
                ToggleRow(
                    title = "Start live streams muted",
                    subtitle = "Avoids sudden audio spikes when surfing cameras on TV",
                    checked = uiState.settings.startMuted,
                    onCheckedChange = onStartMutedChange,
                )
                HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))
                ToggleRow(
                    title = "Force RTSP over TCP",
                    subtitle = "More reliable than UDP behind home routers and Wi-Fi",
                    checked = uiState.settings.forceRtspTcp,
                    onCheckedChange = onForceRtspTcpChange,
                )
                HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Default camera layout",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GridLayoutMode.entries) { mode ->
                            FilterChip(
                                selected = uiState.settings.layoutMode == mode,
                                onClick = { onLayoutModeChange(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
                HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ring snapshot refresh interval",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SnapshotInterval.entries) { interval ->
                            FilterChip(
                                selected = uiState.settings.snapshotInterval == interval,
                                onClick = { onSnapshotIntervalChange(interval) },
                                label = { Text(interval.label) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        }

        // Privacy & Setup Guide
        item {
            SettingsCard(
                icon = Icons.Filled.Shield,
                title = "Privacy & Setup Guide",
            ) {
                Text(
                    text = "RingView TV connects directly from this device to Ring's HTTPS APIs and any RTSP/HLS stream URL you add. OAuth tokens are encrypted locally via Android Keystore and excluded from cloud backups.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenSetupGuide,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.HelpOutline, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Bridge & TV Setup Guide")
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Not affiliated with or endorsed by Ring LLC or Amazon.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SlateSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = SecurityBlueBright,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                    )
                }
                action?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
