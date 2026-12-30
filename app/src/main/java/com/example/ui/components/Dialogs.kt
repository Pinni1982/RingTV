package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.CameraItem
import com.example.data.model.StreamProtocol
import com.example.data.storage.StreamUrlValidator
import com.example.ui.state.AuthDialogState
import com.example.ui.state.StreamEditorState
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SecurityBlue
import com.example.ui.theme.SecurityBlueBright
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextSecondary

@Composable
fun RingSignInDialog(
    state: AuthDialogState,
    onDismiss: () -> Unit,
    onModeChange: (Int) -> Unit,
    onSubmitPassword: (email: String, password: String) -> Unit,
    onSubmitTwoFactor: (code: String) -> Unit,
    onResendTwoFactor: () -> Unit,
    onBackToCredentials: () -> Unit,
    onSwitchToRefreshToken: () -> Unit,
    onSubmitRefreshToken: (token: String, label: String) -> Unit,
) {
    if (!state.isVisible) return

    var email by remember(state.pendingEmail) { mutableStateOf(state.pendingEmail) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var twoFactorCode by remember(state.requiresTwoFactor) { mutableStateOf("") }
    var refreshToken by remember { mutableStateOf("") }
    var tokenLabel by remember { mutableStateOf("") }
    val mode = state.preferredMode

    AlertDialog(
        onDismissRequest = { if (!state.isLoading) onDismiss() },
        containerColor = SlateSurface,
        icon = {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = SecurityBlueBright,
            )
        },
        title = {
            Text(
                text = if (state.requiresTwoFactor) "Two-Factor Verification" else "Connect Ring Account",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.requiresTwoFactor) {
                    val methodBadge = when (state.tsvState?.lowercase()) {
                        "totp", "app" -> "AUTHENTICATOR APP"
                        "email" -> "EMAIL VERIFICATION"
                        "sms" -> "SMS VERIFICATION"
                        else -> "VERIFICATION REQUIRED"
                    }
                    Surface(
                        color = SecurityBlue.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = methodBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SecurityBlueBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }

                    Text(
                        text = state.twoFactorPrompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )

                    OutlinedTextField(
                        value = twoFactorCode,
                        onValueChange = { twoFactorCode = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("Verification code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ring_2fa_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = onResendTwoFactor,
                            enabled = !state.isLoading && !state.isResendingCode && state.resendCooldownSecs <= 0,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ring_resend_2fa_button"),
                        ) {
                            if (state.isResendingCode) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = SecurityBlueBright,
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = if (state.resendCooldownSecs > 0) {
                                    "Resend in ${state.resendCooldownSecs}s"
                                } else {
                                    "Resend Code"
                                }
                            )
                        }

                        TextButton(
                            onClick = onBackToCredentials,
                            enabled = !state.isLoading,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Edit Email")
                        }
                    }

                    if (!state.statusNote.isNullOrBlank()) {
                        Surface(
                            color = LiveGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = state.statusNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LiveGreen,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    Surface(
                        color = SlateSurfaceHigh,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Not receiving the code?",
                                style = MaterialTheme.typography.labelLarge,
                                color = SecurityBlueBright,
                            )
                            Text(
                                text = "• Open the Ring app on your phone and check for a sign-in approval notification or authenticator app code.\n• Or generate a code manually: Ring app → Control Center → Account Verification → Generate a Code.\n• If SMS is still blocked, use a Refresh Token instead.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            TextButton(
                                onClick = onSwitchToRefreshToken,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ring_switch_to_token_button"),
                            ) {
                                Icon(Icons.Filled.Key, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Use Refresh Token Instead")
                            }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = mode == 0,
                            onClick = { onModeChange(0) },
                            label = { Text("Email Sign-In") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                        FilterChip(
                            selected = mode == 1,
                            onClick = { onModeChange(1) },
                            label = { Text("Refresh Token") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }

                    if (mode == 0) {
                        Text(
                            text = "Signs in directly with Ring to load cameras, auto-refresh snapshots, event clips, and light/siren controls. Stored encrypted on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Ring email") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ring_email_input"),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Filled.VisibilityOff
                                        } else {
                                            Icons.Filled.Visibility
                                        },
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ring_password_input"),
                        )
                    } else {
                        Text(
                            text = "Paste a Ring refresh token generated by ring-client-api, Homebridge, or ring-mqtt to connect without SMS verification on TV.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        OutlinedTextField(
                            value = tokenLabel,
                            onValueChange = { tokenLabel = it },
                            label = { Text("Account label (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = refreshToken,
                            onValueChange = { refreshToken = it },
                            label = { Text("Refresh token") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ring_token_input"),
                        )
                    }
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = AlertCrimson.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertCrimson,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        state.requiresTwoFactor -> onSubmitTwoFactor(twoFactorCode)
                        mode == 0 -> onSubmitPassword(email, password)
                        else -> onSubmitRefreshToken(refreshToken, tokenLabel)
                    }
                },
                enabled = !state.isLoading && !state.isResendingCode,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("ring_signin_submit_button"),
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (state.requiresTwoFactor) "Verify & Connect" else "Connect")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isLoading,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamEditorDialog(
    state: StreamEditorState,
    ringDevices: List<CameraItem>,
    onDismiss: () -> Unit,
    onSave: (name: String, url: String, room: String, linkedRingDeviceId: Long?) -> Unit,
) {
    if (!state.isVisible) return

    var name by remember(state) { mutableStateOf(state.initialName) }
    var url by remember(state) { mutableStateOf(state.initialUrl) }
    var room by remember(state) { mutableStateOf(state.initialRoom) }
    var selectedRingId by remember(state) { mutableStateOf(state.linkedRingDeviceId) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val detectedProtocol = StreamUrlValidator.detectProtocol(url)
    val selectedRingCamera = ringDevices.firstOrNull { it.ringDeviceId == selectedRingId }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        icon = {
            Icon(
                imageVector = Icons.Filled.Link,
                contentDescription = null,
                tint = SecurityBlueBright,
            )
        },
        title = {
            Text(
                text = when {
                    selectedRingCamera != null -> "Link Live Stream"
                    state.editingId != null -> "Edit Camera Stream"
                    else -> "Add Live Stream"
                },
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Connect an RTSP, RTSPS, HLS (.m3u8), or MP4 URL from ring-mqtt, go2rtc, Scrypted, or Homebridge for continuous live TV video.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Camera name") },
                    placeholder = { Text("Front Door") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stream_name_input"),
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        errorMsg = null
                    },
                    label = { Text("Stream URL") },
                    placeholder = { Text("rtsp://192.168.1.50:8554/front_door_live") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stream_url_input"),
                )

                if (url.isNotBlank() && detectedProtocol != StreamProtocol.SNAPSHOT_ONLY) {
                    Surface(
                        color = LiveGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "Detected protocol: ${detectedProtocol.badge}",
                            style = MaterialTheme.typography.labelMedium,
                            color = LiveGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Zone / room (optional)") },
                    placeholder = { Text("Entrance, Driveway, Backyard") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (ringDevices.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = selectedRingCamera?.name ?: "Standalone stream (not linked)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Link to Ring device") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Standalone stream") },
                                onClick = {
                                    selectedRingId = null
                                    dropdownExpanded = false
                                },
                            )
                            ringDevices.forEach { device ->
                                DropdownMenuItem(
                                    text = { Text(device.name) },
                                    onClick = {
                                        selectedRingId = device.ringDeviceId
                                        if (name.isBlank()) name = device.name
                                        dropdownExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlertCrimson,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val urlError = StreamUrlValidator.validate(url)
                    when {
                        trimmedName.isEmpty() -> errorMsg = "Enter a name for this camera."
                        urlError != null -> errorMsg = urlError
                        else -> onSave(trimmedName, url.trim(), room.trim(), selectedRingId)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("stream_save_button"),
            ) {
                Text("Save Stream")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun SetupGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        icon = {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = SecurityBlueBright,
            )
        },
        title = {
            Text("How to View Ring Cameras on TV", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GuideStepCard(
                    title = "Option 1 — Direct Ring Sign-In",
                    body = "Sign in with your Ring email, password, and 2FA (or paste a refresh token). Loads your cameras, auto-refreshing snapshots, motion/doorbell event history, recorded MP4 clips, floodlight, and siren controls.",
                )
                GuideStepCard(
                    title = "Option 2 — 24/7 Live Video Bridge",
                    body = "Ring's native live stream requires a local WebRTC/SIP bridge. Run ring-mqtt, go2rtc, Scrypted, or Homebridge on your home network, then add or link each camera's RTSP or HLS URL (for example rtsp://192.168.1.50:8554/front_door_live).",
                )
                GuideStepCard(
                    title = "TV Remote Tips",
                    body = "Use D-pad arrows to focus any camera, OK/Select to open full-screen view, Left/Right inside full-screen view to switch cameras, and Back to return to the grid.",
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Got It")
            }
        },
    )
}

@Composable
private fun GuideStepCard(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SlateSurfaceHigh,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = SecurityBlueBright,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
    }
}

@Composable
fun SirenConfirmDialog(
    cameraName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        icon = {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = AlertCrimson,
            )
        },
        title = {
            Text("Activate Siren?", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(
                text = "This will sound the physical alarm siren on $cameraName immediately.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("siren_confirm_button"),
            ) {
                Text("Sound Siren")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
    )
}
