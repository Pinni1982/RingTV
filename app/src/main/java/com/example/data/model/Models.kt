package com.example.data.model

import androidx.compose.runtime.Immutable
import com.squareup.moshi.JsonClass

enum class MainTab {
    CAMERAS,
    EVENTS,
    SETTINGS,
}

sealed interface AppScreen {
    data object Home : AppScreen
    data class LivePlayer(val cameraId: String) : AppScreen
    data class ClipPlayer(val event: CameraEvent, val videoUrl: String) : AppScreen
}

enum class CameraSourceType {
    RING_ACCOUNT,
    CUSTOM_STREAM,
}

enum class CameraKind(val label: String) {
    DOORBELL("Doorbell"),
    FLOODLIGHT("Floodlight Cam"),
    SPOTLIGHT("Spotlight Cam"),
    STICKUP("Stick Up Cam"),
    INDOOR("Indoor Cam"),
    RTSP_BRIDGE("Live Stream"),
}

enum class StreamProtocol(val badge: String) {
    RTSP("RTSP"),
    RTSPS("RTSPS"),
    HLS("HLS"),
    HTTP_VIDEO("VIDEO"),
    SNAPSHOT_ONLY("SNAPSHOT"),
}

enum class GridLayoutMode(val label: String) {
    AUTO_GRID("Auto Grid"),
    QUAD_LIVE("2×2 Quad"),
    SINGLE_COLUMN("Full Width"),
}

enum class SnapshotInterval(val label: String, val seconds: Int) {
    SEC_5("5s", 5),
    SEC_10("10s", 10),
    SEC_30("30s", 30),
    SEC_60("60s", 60),
    MANUAL("Manual", 0),
}

enum class EventFilter(val label: String) {
    ALL("All"),
    MOTION("Motion"),
    DING("Doorbell"),
    ANSWERED("Answered"),
}

@Immutable
data class CameraItem(
    val id: String,
    val name: String,
    val kind: CameraKind,
    val sourceType: CameraSourceType,
    val ringDeviceId: Long? = null,
    val roomLabel: String = "",
    val liveStreamUrl: String? = null,
    val streamProtocol: StreamProtocol = StreamProtocol.SNAPSHOT_ONLY,
    val isOnline: Boolean = true,
    val batteryPercent: Int? = null,
    val isCharging: Boolean = false,
    val wifiRssiDbm: Int? = null,
    val supportsLight: Boolean = false,
    val lightOn: Boolean = false,
    val supportsSiren: Boolean = false,
    val sirenOn: Boolean = false,
    val firmwareVersion: String? = null,
    val modelDescription: String? = null,
    val lastEventAtIso: String? = null,
) {
    val hasLiveStream: Boolean
        get() = !liveStreamUrl.isNullOrBlank() && streamProtocol != StreamProtocol.SNAPSHOT_ONLY

    val snapshotUrl: String?
        get() = ringDeviceId?.let { "https://api.ring.com/clients_api/snapshots/image/$it" }

    val signalQualityLabel: String?
        get() = wifiRssiDbm?.let { rssi ->
            when {
                rssi >= -55 -> "Strong"
                rssi >= -68 -> "Good"
                rssi >= -78 -> "Fair"
                else -> "Weak"
            }
        }
}

@Immutable
data class CameraEvent(
    val id: String,
    val dingId: Long,
    val cameraId: String,
    val cameraName: String,
    val kind: String,
    val answered: Boolean,
    val durationSec: Int,
    val createdAtIso: String,
    val hasRecording: Boolean,
) {
    val displayKind: String
        get() = when (kind.lowercase()) {
            "ding" -> "Doorbell Ring"
            "motion" -> "Motion Detected"
            "on_demand" -> "Live View"
            else -> kind.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }

    val isDing: Boolean get() = kind.equals("ding", ignoreCase = true)
    val isMotion: Boolean get() = kind.equals("motion", ignoreCase = true)
}

@Immutable
data class AppSettings(
    val keepScreenOn: Boolean = true,
    val startMuted: Boolean = true,
    val forceRtspTcp: Boolean = true,
    val snapshotInterval: SnapshotInterval = SnapshotInterval.SEC_10,
    val layoutMode: GridLayoutMode = GridLayoutMode.AUTO_GRID,
)

@Immutable
data class RingAuthSession(
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val hardwareId: String,
) {
    val isAccessTokenExpired: Boolean
        get() = System.currentTimeMillis() / 1000L >= (expiresAtEpochSec - 60L)
}

@JsonClass(generateAdapter = true)
data class CustomStreamEntry(
    val id: String,
    val name: String,
    val streamUrl: String,
    val roomLabel: String = "",
    val linkedRingDeviceId: Long? = null,
)

sealed interface AuthResult {
    data class Success(val session: RingAuthSession) : AuthResult
    data class TwoFactorRequired(
        val prompt: String,
        val phoneMasked: String?,
        val tsvState: String?,
        val nextTimeInSecs: Int = 60,
        val emailMasked: String? = null,
    ) : AuthResult
    data class Error(val message: String) : AuthResult
}

sealed interface ActionResult<out T> {
    data class Success<T>(val data: T) : ActionResult<T>
    data class Error(val message: String) : ActionResult<Nothing>
}
