package com.example.data.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.CustomStreamEntry
import com.example.data.model.GridLayoutMode
import com.example.data.model.SnapshotInterval
import com.example.data.model.StreamProtocol
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.net.URI

private val Context.ringViewDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ringview_preferences"
)

class PreferencesRepository(
    private val context: Context,
    private val moshi: Moshi,
) {
    private val streamListType = Types.newParameterizedType(List::class.java, CustomStreamEntry::class.java)
    private val streamListAdapter = moshi.adapter<List<CustomStreamEntry>>(streamListType)

    val settingsFlow: Flow<AppSettings> = context.ringViewDataStore.data.map { prefs ->
        AppSettings(
            keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: true,
            startMuted = prefs[KEY_START_MUTED] ?: true,
            forceRtspTcp = prefs[KEY_FORCE_RTSP_TCP] ?: true,
            snapshotInterval = prefs[KEY_SNAPSHOT_INTERVAL]
                ?.let { name -> SnapshotInterval.entries.firstOrNull { it.name == name } }
                ?: SnapshotInterval.SEC_10,
            layoutMode = prefs[KEY_LAYOUT_MODE]
                ?.let { name -> GridLayoutMode.entries.firstOrNull { it.name == name } }
                ?: GridLayoutMode.AUTO_GRID,
        )
    }

    val customStreamsFlow: Flow<List<CustomStreamEntry>> = context.ringViewDataStore.data.map { prefs ->
        val raw = prefs[KEY_CUSTOM_STREAMS] ?: return@map emptyList()
        runCatching { streamListAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.ringViewDataStore.edit { prefs ->
            val current = AppSettings(
                keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: true,
                startMuted = prefs[KEY_START_MUTED] ?: true,
                forceRtspTcp = prefs[KEY_FORCE_RTSP_TCP] ?: true,
                snapshotInterval = prefs[KEY_SNAPSHOT_INTERVAL]
                    ?.let { name -> SnapshotInterval.entries.firstOrNull { it.name == name } }
                    ?: SnapshotInterval.SEC_10,
                layoutMode = prefs[KEY_LAYOUT_MODE]
                    ?.let { name -> GridLayoutMode.entries.firstOrNull { it.name == name } }
                    ?: GridLayoutMode.AUTO_GRID,
            )
            val updated = transform(current)
            prefs[KEY_KEEP_SCREEN_ON] = updated.keepScreenOn
            prefs[KEY_START_MUTED] = updated.startMuted
            prefs[KEY_FORCE_RTSP_TCP] = updated.forceRtspTcp
            prefs[KEY_SNAPSHOT_INTERVAL] = updated.snapshotInterval.name
            prefs[KEY_LAYOUT_MODE] = updated.layoutMode.name
        }
    }

    suspend fun saveStream(entry: CustomStreamEntry) {
        context.ringViewDataStore.edit { prefs ->
            val current = prefs[KEY_CUSTOM_STREAMS]
                ?.let { raw -> runCatching { streamListAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList()) }
                .orEmpty()
                .toMutableList()

            val existingIdx = current.indexOfFirst { it.id == entry.id }
            if (existingIdx >= 0) {
                current[existingIdx] = entry
            } else {
                // If linking to a Ring device, replace previous link for the same device
                if (entry.linkedRingDeviceId != null) {
                    current.removeAll { it.linkedRingDeviceId == entry.linkedRingDeviceId }
                }
                current.add(entry)
            }
            prefs[KEY_CUSTOM_STREAMS] = streamListAdapter.toJson(current)
        }
    }

    suspend fun deleteStream(streamId: String) {
        context.ringViewDataStore.edit { prefs ->
            val current = prefs[KEY_CUSTOM_STREAMS]
                ?.let { raw -> runCatching { streamListAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList()) }
                .orEmpty()
                .filterNot { it.id == streamId }
            prefs[KEY_CUSTOM_STREAMS] = streamListAdapter.toJson(current)
        }
    }

    private companion object {
        val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val KEY_START_MUTED = booleanPreferencesKey("start_muted")
        val KEY_FORCE_RTSP_TCP = booleanPreferencesKey("force_rtsp_tcp")
        val KEY_SNAPSHOT_INTERVAL = stringPreferencesKey("snapshot_interval")
        val KEY_LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val KEY_CUSTOM_STREAMS = stringPreferencesKey("custom_streams_json")
    }
}

object StreamUrlValidator {
    private val allowedSchemes = setOf("rtsp", "rtsps", "http", "https")

    fun validate(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return "Enter a stream URL."
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return "URL format is invalid."
        val scheme = uri.scheme?.lowercase() ?: return "Include a protocol like rtsp:// or https://."
        if (scheme !in allowedSchemes) {
            return "Only rtsp://, rtsps://, http://, and https:// streams are supported."
        }
        if (uri.host.isNullOrBlank()) return "URL must include a valid host or IP address."
        return null
    }

    fun detectProtocol(url: String?): StreamProtocol {
        if (url.isNullOrBlank()) return StreamProtocol.SNAPSHOT_ONLY
        val lower = url.trim().lowercase()
        return when {
            lower.startsWith("rtsps://") -> StreamProtocol.RTSPS
            lower.startsWith("rtsp://") -> StreamProtocol.RTSP
            lower.contains(".m3u8") -> StreamProtocol.HLS
            lower.startsWith("http://") || lower.startsWith("https://") -> StreamProtocol.HTTP_VIDEO
            else -> StreamProtocol.SNAPSHOT_ONLY
        }
    }
}
