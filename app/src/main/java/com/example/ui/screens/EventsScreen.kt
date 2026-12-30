package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Doorbell
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CameraEvent
import com.example.data.model.EventFilter
import com.example.ui.components.TvSelectableSurface
import com.example.ui.state.MainUiState
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.MotionAmber
import com.example.ui.theme.SecurityBlueBright
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.TimeFormatter

@Composable
fun EventsScreen(
    uiState: MainUiState,
    onFilterSelected: (EventFilter) -> Unit,
    onRefreshEvents: () -> Unit,
    onPlayEvent: (CameraEvent) -> Unit,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Events & Clips",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Text(
                    text = if (uiState.isRingConnected) {
                        "Recent doorbell rings and motion recordings"
                    } else {
                        "Sign in to Ring to view event history and video clips"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }

            if (uiState.isRingConnected) {
                IconButton(
                    onClick = onRefreshEvents,
                    modifier = Modifier.testTag("refresh_events_button"),
                ) {
                    if (uiState.isLoadingEvents) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = SecurityBlueBright,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh events",
                            tint = TextPrimary,
                        )
                    }
                }
            }
        }

        if (!uiState.isRingConnected) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SlateSurface,
                    modifier = Modifier.padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SecurityBlueBright.copy(alpha = 0.16f),
                            modifier = Modifier.size(60.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = SecurityBlueBright,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Text(
                            text = "Connect Your Ring Account",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Event history and recorded MP4 playback load directly from Ring once signed in.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Button(
                            onClick = onSignInClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("events_signin_button"),
                        ) {
                            Icon(Icons.Filled.Lock, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign In to Ring")
                        }
                    }
                }
            }
            return
        }

        // Filter chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 12.dp),
        ) {
            items(EventFilter.entries) { filter ->
                FilterChip(
                    selected = uiState.eventFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        if (uiState.isLoadingClip) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateSurfaceHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = SecurityBlueBright,
                    )
                    Text(
                        text = "Loading recorded video clip…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                }
            }
        }

        val itemsList = uiState.filteredEvents
        if (itemsList.isEmpty() && !uiState.isLoadingEvents) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No matching events found.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(itemsList, key = { it.id }) { event ->
                    EventRowCard(
                        event = event,
                        onClick = { onPlayEvent(event) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EventRowCard(
    event: CameraEvent,
    onClick: () -> Unit,
) {
    val (icon, accentColor) = when {
        event.isDing -> Icons.Filled.Doorbell to SecurityBlueBright
        event.isMotion -> Icons.Filled.DirectionsRun to MotionAmber
        else -> Icons.Filled.Videocam to LiveGreen
    }

    TvSelectableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        containerColor = SlateSurface,
        focusedScale = 1.015f,
        testTag = "event_card_${event.dingId}",
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.16f),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.cameraName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                val meta = buildList {
                    add(event.displayKind)
                    if (event.answered) add("Answered")
                    val dur = TimeFormatter.formatDuration(event.durationSec)
                    if (dur.isNotBlank()) add(dur)
                }.joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = TimeFormatter.formatRelative(event.createdAtIso),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                )
                Text(
                    text = TimeFormatter.formatExact(event.createdAtIso),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }

            Surface(
                shape = CircleShape,
                color = SlateSurfaceHigh,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play event clip",
                        tint = SecurityBlueBright,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
