package com.example.data.network

import com.example.data.model.ActionResult
import com.example.data.model.AuthResult
import com.example.data.model.CameraEvent
import com.example.data.model.CameraItem
import com.example.data.model.CameraKind
import com.example.data.model.CameraSourceType
import com.example.data.model.RingAuthSession
import com.example.data.security.SecureSessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Direct client for Ring OAuth2 and client REST APIs.
 * Never logs passwords, 2FA codes, refresh tokens, or Authorization headers.
 */
class RingRepository(
    private val httpClient: OkHttpClient,
    private val sessionStore: SecureSessionStore,
) {
    private val tokenMutex = Mutex()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val emptyJsonBody = "{}".toRequestBody(jsonMediaType)

    @Volatile
    private var cachedSession: RingAuthSession? = sessionStore.loadSession()

    fun currentSession(): RingAuthSession? = cachedSession

    fun hasSession(): Boolean = cachedSession != null

    /**
     * Builds an OkHttpClient that attaches a fresh Ring Bearer token solely for Ring API requests.
     */
    fun createAuthenticatedImageOkHttpClient(): OkHttpClient {
        return httpClient.newBuilder()
            .addInterceptor { chain ->
                val original = chain.request()
                val host = original.url.host.lowercase()
                if (host.endsWith("ring.com")) {
                    val token = cachedSession?.accessToken
                    val builder = original.newBuilder()
                        .header("User-Agent", USER_AGENT)
                    if (!token.isNullOrBlank()) {
                        builder.header("Authorization", "Bearer $token")
                    }
                    chain.proceed(builder.build())
                } else {
                    chain.proceed(original)
                }
            }
            .build()
    }

    suspend fun loginWithPassword(
        email: String,
        password: String,
        twoFactorCode: String? = null,
    ): AuthResult = withContext(Dispatchers.IO) {
        val hardwareId = sessionStore.getOrCreateHardwareId()
        val payload = JSONObject()
            .put("client_id", CLIENT_ID)
            .put("grant_type", "password")
            .put("username", email.trim())
            .put("password", password)
            .put("scope", "client")

        val requestBuilder = Request.Builder()
            .url(OAUTH_TOKEN_URL)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("2fa-support", "true")
            .header("hardware_id", hardwareId)
            .header("User-Agent", USER_AGENT)

        if (!twoFactorCode.isNullOrBlank()) {
            requestBuilder.header("2fa-code", twoFactorCode.trim())
        }

        try {
            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                when (response.code) {
                    200 -> {
                        val session = parseTokenResponse(bodyText, email.trim(), hardwareId)
                            ?: return@withContext AuthResult.Error("Ring returned an unexpected token response.")
                        cachedSession = session
                        sessionStore.saveSession(session)
                        AuthResult.Success(session)
                    }

                    412 -> {
                        val json = runCatching { JSONObject(bodyText) }.getOrNull()
                        val serverPrompt = json?.optString("prompt")?.takeIf { it.isNotBlank() }
                        val phone = json?.optString("phone")?.takeIf { it.isNotBlank() }
                        val maskedEmail = json?.optString("email")?.takeIf { it.isNotBlank() }
                        val tsvState = json?.optString("tsv_state")?.takeIf { it.isNotBlank() }
                        val nextTime = json?.optInt("next_time_in_secs", 60)?.coerceIn(0, 300) ?: 60
                        AuthResult.TwoFactorRequired(
                            prompt = buildTwoFactorPrompt(tsvState, phone, maskedEmail, serverPrompt),
                            phoneMasked = phone,
                            tsvState = tsvState,
                            nextTimeInSecs = nextTime,
                            emailMasked = maskedEmail,
                        )
                    }

                    400, 401 -> {
                        val err = extractErrorMessage(bodyText)
                            ?: if (!twoFactorCode.isNullOrBlank()) {
                                "Invalid or expired verification code. Request a new code or generate one in the Ring app."
                            } else {
                                "Invalid email or password."
                            }
                        AuthResult.Error(err)
                    }

                    406 -> AuthResult.Error(
                        "Ring blocked this direct password sign-in from the current network or device (HTTP 406). Try again on your home Wi-Fi or sign in with a Refresh Token."
                    )

                    429 -> AuthResult.Error("Too many sign-in attempts. Please wait a minute before trying again.")
                    else -> AuthResult.Error(
                        extractErrorMessage(bodyText) ?: "Ring sign-in failed (HTTP ${response.code})."
                    )
                }
            }
        } catch (e: IOException) {
            AuthResult.Error("Network error while contacting Ring. Check your internet connection.")
        }
    }

    suspend fun loginWithRefreshToken(
        refreshToken: String,
        accountLabel: String = "",
    ): AuthResult = withContext(Dispatchers.IO) {
        val trimmed = refreshToken.trim()
        if (trimmed.isEmpty()) {
            return@withContext AuthResult.Error("Enter a Ring refresh token.")
        }
        val hardwareId = sessionStore.getOrCreateHardwareId()
        refreshAccessTokenInternal(
            refreshToken = trimmed,
            email = accountLabel.trim().ifBlank { "Ring Account" },
            hardwareId = hardwareId,
        )
    }

    suspend fun ensureFreshSession(): ActionResult<RingAuthSession> {
        val current = cachedSession ?: return ActionResult.Error("Not signed in to Ring.")
        if (!current.isAccessTokenExpired) {
            return ActionResult.Success(current)
        }
        return tokenMutex.withLock {
            val latest = cachedSession ?: return@withLock ActionResult.Error("Not signed in to Ring.")
            if (!latest.isAccessTokenExpired) {
                return@withLock ActionResult.Success(latest)
            }
            when (val result = refreshAccessTokenInternal(latest.refreshToken, latest.email, latest.hardwareId)) {
                is AuthResult.Success -> ActionResult.Success(result.session)
                is AuthResult.TwoFactorRequired -> ActionResult.Error("Session expired. Please sign in again.")
                is AuthResult.Error -> ActionResult.Error(result.message)
            }
        }
    }

    private suspend fun refreshAccessTokenInternal(
        refreshToken: String,
        email: String,
        hardwareId: String,
    ): AuthResult = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("client_id", CLIENT_ID)
            .put("grant_type", "refresh_token")
            .put("refresh_token", refreshToken)
            .put("scope", "client")

        val request = Request.Builder()
            .url(OAUTH_TOKEN_URL)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("2fa-support", "true")
            .header("hardware_id", hardwareId)
            .header("User-Agent", USER_AGENT)
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val session = parseTokenResponse(bodyText, email, hardwareId, fallbackRefresh = refreshToken)
                        ?: return@withContext AuthResult.Error("Unexpected token refresh response.")
                    cachedSession = session
                    sessionStore.saveSession(session)
                    AuthResult.Success(session)
                } else {
                    val msg = extractErrorMessage(bodyText)
                        ?: "Ring session expired or token invalid (HTTP ${response.code})."
                    AuthResult.Error(msg)
                }
            }
        } catch (e: IOException) {
            AuthResult.Error("Unable to reach Ring servers. Check your internet connection.")
        }
    }

    fun signOut() {
        cachedSession = null
        sessionStore.clearSession()
    }

    suspend fun fetchDevices(): ActionResult<List<CameraItem>> = executeAuthorizedGet(
        url = "$API_BASE_URL/ring_devices",
    ) { body ->
        parseDevicesResponse(body)
    }

    suspend fun requestSnapshotRefresh(): ActionResult<Unit> = executeAuthorizedRequest(
        method = "POST",
        url = "$API_BASE_URL/snapshots/update_all",
        body = emptyJsonBody,
    ) { Unit }

    suspend fun fetchEventHistory(limit: Int = 30): ActionResult<List<CameraEvent>> = executeAuthorizedGet(
        url = "$API_BASE_URL/doorbots/history?limit=$limit",
    ) { body ->
        parseHistoryResponse(body)
    }

    suspend fun fetchRecordingPlaybackUrl(dingId: Long): ActionResult<String> {
        val shareResult = executeAuthorizedGet(
            url = "$API_BASE_URL/dings/$dingId/share/play?disable_redirect=true",
        ) { body ->
            val json = runCatching { JSONObject(body) }.getOrNull()
            json?.optString("url")?.takeIf { it.startsWith("http") }
        }
        if (shareResult is ActionResult.Success && !shareResult.data.isNullOrBlank()) {
            return ActionResult.Success(shareResult.data)
        }

        val recordingResult = executeAuthorizedGet(
            url = "$API_BASE_URL/dings/$dingId/recording?disable_redirect=true",
        ) { body ->
            val json = runCatching { JSONObject(body) }.getOrNull()
            json?.optString("url")?.takeIf { it.startsWith("http") }
        }
        return when {
            recordingResult is ActionResult.Success && !recordingResult.data.isNullOrBlank() ->
                ActionResult.Success(recordingResult.data)
            recordingResult is ActionResult.Error -> recordingResult
            else -> ActionResult.Error("No recorded video is available for this event.")
        }
    }

    suspend fun setFloodlight(deviceId: Long, turnOn: Boolean): ActionResult<Boolean> {
        val action = if (turnOn) "floodlight_light_on" else "floodlight_light_off"
        return executeAuthorizedRequest(
            method = "PUT",
            url = "$API_BASE_URL/doorbots/$deviceId/$action",
            body = emptyJsonBody,
        ) { turnOn }
    }

    suspend fun setSiren(deviceId: Long, turnOn: Boolean): ActionResult<Boolean> {
        val action = if (turnOn) "siren_on" else "siren_off"
        return executeAuthorizedRequest(
            method = "PUT",
            url = "$API_BASE_URL/doorbots/$deviceId/$action",
            body = emptyJsonBody,
        ) { turnOn }
    }

    private suspend fun <T> executeAuthorizedGet(
        url: String,
        parser: (String) -> T,
    ): ActionResult<T> = executeAuthorizedRequest(method = "GET", url = url, body = null, parser = parser)

    private suspend fun <T> executeAuthorizedRequest(
        method: String,
        url: String,
        body: okhttp3.RequestBody?,
        parser: (String) -> T,
    ): ActionResult<T> = withContext(Dispatchers.IO) {
        val firstSession = when (val res = ensureFreshSession()) {
            is ActionResult.Success -> res.data
            is ActionResult.Error -> return@withContext res
        }

        val firstAttempt = performCall(method, url, body, firstSession)
        if (firstAttempt.code == 401) {
            val refreshed = tokenMutex.withLock {
                refreshAccessTokenInternal(
                    refreshToken = firstSession.refreshToken,
                    email = firstSession.email,
                    hardwareId = firstSession.hardwareId,
                )
            }
            if (refreshed is AuthResult.Success) {
                val retryAttempt = performCall(method, url, body, refreshed.session)
                return@withContext handleApiResponse(retryAttempt, parser)
            } else {
                return@withContext ActionResult.Error("Ring session expired. Please sign in again.")
            }
        }
        handleApiResponse(firstAttempt, parser)
    }

    private data class RawResponse(
        val code: Int,
        val body: String,
        val errorMessage: String? = null,
    )

    private fun performCall(
        method: String,
        url: String,
        body: okhttp3.RequestBody?,
        session: RingAuthSession,
    ): RawResponse {
        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${session.accessToken}")
            .header("hardware_id", session.hardwareId)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")

        when (method) {
            "PUT" -> builder.put(body ?: emptyJsonBody)
            "POST" -> builder.post(body ?: emptyJsonBody)
            else -> builder.get()
        }

        return try {
            httpClient.newCall(builder.build()).execute().use { response ->
                RawResponse(
                    code = response.code,
                    body = response.body?.string().orEmpty(),
                )
            }
        } catch (e: IOException) {
            RawResponse(code = -1, body = "", errorMessage = "Network error communicating with Ring.")
        }
    }

    private fun <T> handleApiResponse(
        response: RawResponse,
        parser: (String) -> T,
    ): ActionResult<T> {
        if (response.errorMessage != null) return ActionResult.Error(response.errorMessage)
        return when (response.code) {
            in 200..299 -> runCatching { parser(response.body) }
                .fold(
                    onSuccess = { ActionResult.Success(it) },
                    onFailure = { ActionResult.Error("Could not parse Ring response.") },
                )
            401 -> ActionResult.Error("Authentication required. Please sign in again.")
            403 -> ActionResult.Error("Access denied for this Ring device or feature.")
            404 -> ActionResult.Error("Requested Ring resource was not found.")
            429 -> ActionResult.Error("Ring rate limit reached. Try refreshing in a minute.")
            else -> ActionResult.Error("Ring request failed (HTTP ${response.code}).")
        }
    }

    private fun parseTokenResponse(
        bodyText: String,
        email: String,
        hardwareId: String,
        fallbackRefresh: String? = null,
    ): RingAuthSession? {
        val json = runCatching { JSONObject(bodyText) }.getOrNull() ?: return null
        val accessToken = json.optString("access_token").takeIf { it.isNotBlank() } ?: return null
        val refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() }
            ?: fallbackRefresh
            ?: return null
        val expiresIn = json.optLong("expires_in", 3600L).coerceAtLeast(120L)
        return RingAuthSession(
            email = email,
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + expiresIn,
            hardwareId = hardwareId,
        )
    }

    private fun parseDevicesResponse(bodyText: String): List<CameraItem> {
        val root = JSONObject(bodyText)
        val devices = mutableListOf<CameraItem>()
        val seenIds = mutableSetOf<Long>()

        fun addFromArray(arrayKey: String, isDoorbellArray: Boolean) {
            val array = root.optJSONArray(arrayKey) ?: return
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optLong("id", -1L)
                if (id <= 0L || !seenIds.add(id)) continue

                val description = obj.optString("description", "Ring Camera").ifBlank { "Ring Camera" }
                val rawKind = obj.optString("kind", "").lowercase()
                val health = obj.optJSONObject("health")
                val batteryVal = extractBatteryPercent(obj, health)
                val rssi = health?.optInt("latest_signal_strength", 0)?.takeIf { it != 0 }
                val online = obj.optString("alerts_enabled", "").let {
                    health?.optBoolean("connected", true) ?: true
                }
                val isFloodlight = rawKind.contains("floodlight") || obj.has("led_status")
                val isSpotlight = rawKind.contains("spotlight")
                val sirenStatus = obj.optJSONObject("siren_status")
                val sirenSecondsLeft = sirenStatus?.optInt("seconds_remaining", 0) ?: 0

                devices.add(
                    CameraItem(
                        id = "ring_$id",
                        name = description,
                        kind = mapKind(rawKind, isDoorbellArray),
                        sourceType = CameraSourceType.RING_ACCOUNT,
                        ringDeviceId = id,
                        isOnline = online,
                        batteryPercent = batteryVal,
                        isCharging = obj.optString("external_connection", "").equals("true", ignoreCase = true) ||
                            obj.optBoolean("external_connection", false),
                        wifiRssiDbm = rssi,
                        supportsLight = isFloodlight || isSpotlight || obj.has("led_status"),
                        lightOn = obj.optString("led_status", "off").equals("on", ignoreCase = true),
                        supportsSiren = obj.has("siren_status") || isFloodlight || isSpotlight,
                        sirenOn = sirenSecondsLeft > 0,
                        firmwareVersion = obj.optString("firmware_version").takeIf { it.isNotBlank() },
                        modelDescription = obj.optString("kind").takeIf { it.isNotBlank() },
                        lastEventAtIso = obj.optString("last_motion_at").takeIf { it.isNotBlank() }
                            ?: obj.optString("created_at").takeIf { it.isNotBlank() },
                    )
                )
            }
        }

        addFromArray("doorbots", isDoorbellArray = true)
        addFromArray("authorized_doorbots", isDoorbellArray = true)
        addFromArray("stickup_cams", isDoorbellArray = false)
        return devices
    }

    private fun parseHistoryResponse(bodyText: String): List<CameraEvent> {
        val array = JSONArray(bodyText)
        val events = mutableListOf<CameraEvent>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val dingId = obj.optLong("id", -1L)
            if (dingId <= 0L) continue
            val doorbot = obj.optJSONObject("doorbot")
            val doorbotId = doorbot?.optLong("id", -1L)?.takeIf { it > 0L }
            val doorbotName = doorbot?.optString("description")?.takeIf { it.isNotBlank() } ?: "Ring Camera"
            val recording = obj.optJSONObject("recording")
            val recordingStatus = recording?.optString("status", "").orEmpty()
            val hasRecording = recordingStatus.equals("ready", ignoreCase = true) ||
                obj.optBoolean("cv_properties", false) ||
                obj.optInt("duration", 0) > 0

            events.add(
                CameraEvent(
                    id = "ding_$dingId",
                    dingId = dingId,
                    cameraId = doorbotId?.let { "ring_$it" }.orEmpty(),
                    cameraName = doorbotName,
                    kind = obj.optString("kind", "motion"),
                    answered = obj.optBoolean("answered", false),
                    durationSec = obj.optInt("duration", 0),
                    createdAtIso = obj.optString("created_at", ""),
                    hasRecording = hasRecording,
                )
            )
        }
        return events
    }

    private fun extractBatteryPercent(obj: JSONObject, health: JSONObject?): Int? {
        val candidates = listOfNotNull(
            obj.opt("battery_life"),
            health?.opt("battery_percentage"),
            health?.opt("battery_percentage_category"),
        )
        for (raw in candidates) {
            val parsed = when (raw) {
                is Number -> raw.toInt()
                is String -> raw.toIntOrNull()
                else -> null
            }
            if (parsed != null && parsed in 0..100) return parsed
        }
        return null
    }

    private fun mapKind(rawKind: String, isDoorbellArray: Boolean): CameraKind {
        return when {
            isDoorbellArray || rawKind.contains("doorbot") || rawKind.contains("doorbell") || rawKind.contains("jbox") ->
                CameraKind.DOORBELL
            rawKind.contains("floodlight") -> CameraKind.FLOODLIGHT
            rawKind.contains("spotlight") -> CameraKind.SPOTLIGHT
            rawKind.contains("indoor") || rawKind.contains("mini") -> CameraKind.INDOOR
            else -> CameraKind.STICKUP
        }
    }

    private fun buildTwoFactorPrompt(
        tsvState: String?,
        phone: String?,
        emailMasked: String?,
        serverPrompt: String?,
    ): String {
        if (!serverPrompt.isNullOrBlank()) return serverPrompt
        val normalized = tsvState?.lowercase().orEmpty()
        return when {
            normalized == "totp" || normalized == "app" ->
                "Open your authenticator app and enter the 6-digit Ring code (no SMS is sent when an authenticator app is enabled)."
            normalized == "email" && !emailMasked.isNullOrBlank() ->
                "Ring sent a verification code to $emailMasked. Check your inbox and spam folder."
            normalized == "email" ->
                "Ring sent a verification code to your account email. Check your inbox and spam folder."
            !phone.isNullOrBlank() ->
                "Ring requested an SMS code for $phone. If it doesn't arrive, check your Ring app for an approval prompt or generate a code manually."
            else ->
                "Enter the Ring verification code from SMS, your authenticator app, or Control Center → Account Verification."
        }
    }

    private fun extractErrorMessage(bodyText: String): String? {
        val json = runCatching { JSONObject(bodyText) }.getOrNull() ?: return null
        return listOf("error_description", "error", "message")
            .firstNotNullOfOrNull { key ->
                json.optString(key).takeIf { it.isNotBlank() }
            }
    }

    private companion object {
        const val OAUTH_TOKEN_URL = "https://oauth.ring.com/oauth/token"
        const val API_BASE_URL = "https://api.ring.com/clients_api"
        const val CLIENT_ID = "ring_official_android"
        const val USER_AGENT = "android:com.ringapp"
    }
}
