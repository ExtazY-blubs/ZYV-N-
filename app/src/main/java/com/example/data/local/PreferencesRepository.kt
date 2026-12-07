package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zyvenDataStore: DataStore<Preferences> by preferencesDataStore(name = "zyven_prefs")

enum class ThemeMode { DAY, NIGHT, SYSTEM }

enum class AudioOutputProfile(val label: String) {
    SPEAKER("Speaker"),
    WIRED("Wired DAC"),
    BLUETOOTH("Bluetooth LDAC")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DAY,
    val cacheCapMb: Long = 2048L, // 500, 2048, 5120
    val eqEnabled: Boolean = true,
    val eqBandsDb: List<Float> = listOf(1.5f, 2.0f, 1.0f, 0.0f, -0.5f, 0.5f, 1.2f, 2.0f, 1.5f, 1.0f),
    val autoEqPreset: String = "Harman 2019 Over-Ear",
    val outputProfile: AudioOutputProfile = AudioOutputProfile.WIRED,
    val replayGainEnabled: Boolean = true,
    val replayGainPreampDb: Float = 0.0f,
    val smartCrossfadeEnabled: Boolean = true,
    val smartCrossfadeSec: Float = 3.5f,
    val silenceTrimEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val strideSyncEnabled: Boolean = false,
    val faceDownSleepEnabled: Boolean = false,
    val pocketChordEnabled: Boolean = false,
    val scrobbleListenBrainz: Boolean = false,
    val connectedSourceLabel: String = "Connect Spotify",
    val activePluginJson: String = "",
    val offlineFirstMode: Boolean = false
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CACHE_CAP_MB = longPreferencesKey("cache_cap_mb")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val AUTO_EQ_PRESET = stringPreferencesKey("auto_eq_preset")
        val OUTPUT_PROFILE = stringPreferencesKey("output_profile")
        val REPLAY_GAIN = booleanPreferencesKey("replay_gain")
        val REPLAY_GAIN_PREAMP = floatPreferencesKey("replay_gain_preamp")
        val SMART_CROSSFADE = booleanPreferencesKey("smart_crossfade")
        val SMART_CROSSFADE_SEC = floatPreferencesKey("smart_crossfade_sec")
        val SILENCE_TRIM = booleanPreferencesKey("silence_trim")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val PLAYBACK_PITCH = floatPreferencesKey("playback_pitch")
        val STRIDE_SYNC = booleanPreferencesKey("stride_sync")
        val FACE_DOWN_SLEEP = booleanPreferencesKey("face_down_sleep")
        val POCKET_CHORD = booleanPreferencesKey("pocket_chord")
        val SCROBBLE_LB = booleanPreferencesKey("scrobble_lb")
        val CONNECTED_SOURCE = stringPreferencesKey("connected_source")
        val PLUGIN_JSON = stringPreferencesKey("plugin_json")
        val OFFLINE_FIRST = booleanPreferencesKey("offline_first")
        val GRAVITY_X = floatPreferencesKey("gravity_x")
        val GRAVITY_Y = floatPreferencesKey("gravity_y")
    }

    val preferencesFlow: Flow<UserPreferences> = context.zyvenDataStore.data.map { prefs ->
        val bands = prefs[Keys.EQ_BANDS_CSV]
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 }
            ?: UserPreferences().eqBandsDb

        UserPreferences(
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "DAY") }
                .getOrDefault(ThemeMode.DAY),
            cacheCapMb = prefs[Keys.CACHE_CAP_MB] ?: 2048L,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            eqBandsDb = bands,
            autoEqPreset = prefs[Keys.AUTO_EQ_PRESET] ?: "Harman 2019 Over-Ear",
            outputProfile = runCatching {
                AudioOutputProfile.valueOf(prefs[Keys.OUTPUT_PROFILE] ?: "WIRED")
            }.getOrDefault(AudioOutputProfile.WIRED),
            replayGainEnabled = prefs[Keys.REPLAY_GAIN] ?: true,
            replayGainPreampDb = prefs[Keys.REPLAY_GAIN_PREAMP] ?: 0.0f,
            smartCrossfadeEnabled = prefs[Keys.SMART_CROSSFADE] ?: true,
            smartCrossfadeSec = prefs[Keys.SMART_CROSSFADE_SEC] ?: 3.5f,
            silenceTrimEnabled = prefs[Keys.SILENCE_TRIM] ?: true,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            playbackPitch = prefs[Keys.PLAYBACK_PITCH] ?: 1.0f,
            strideSyncEnabled = prefs[Keys.STRIDE_SYNC] ?: false,
            faceDownSleepEnabled = prefs[Keys.FACE_DOWN_SLEEP] ?: false,
            pocketChordEnabled = prefs[Keys.POCKET_CHORD] ?: false,
            scrobbleListenBrainz = prefs[Keys.SCROBBLE_LB] ?: false,
            connectedSourceLabel = prefs[Keys.CONNECTED_SOURCE] ?: "Connect Spotify",
            activePluginJson = prefs[Keys.PLUGIN_JSON] ?: "",
            offlineFirstMode = prefs[Keys.OFFLINE_FIRST] ?: false
        )
    }

    val gravityCoordsFlow: Flow<Pair<Float, Float>> = context.zyvenDataStore.data.map { prefs ->
        (prefs[Keys.GRAVITY_X] ?: 0.5f) to (prefs[Keys.GRAVITY_Y] ?: 0.5f)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.zyvenDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun toggleDayNight(currentlyDark: Boolean) {
        setThemeMode(if (currentlyDark) ThemeMode.DAY else ThemeMode.NIGHT)
    }

    suspend fun setCacheCapMb(capMb: Long) {
        context.zyvenDataStore.edit { it[Keys.CACHE_CAP_MB] = capMb }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.zyvenDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqBands(bands: List<Float>) {
        context.zyvenDataStore.edit { it[Keys.EQ_BANDS_CSV] = bands.joinToString(",") }
    }

    suspend fun setAutoEqPreset(preset: String, bands: List<Float>) {
        context.zyvenDataStore.edit {
            it[Keys.AUTO_EQ_PRESET] = preset
            it[Keys.EQ_BANDS_CSV] = bands.joinToString(",")
        }
    }

    suspend fun setOutputProfile(profile: AudioOutputProfile) {
        context.zyvenDataStore.edit { it[Keys.OUTPUT_PROFILE] = profile.name }
    }

    suspend fun setReplayGain(enabled: Boolean, preampDb: Float) {
        context.zyvenDataStore.edit {
            it[Keys.REPLAY_GAIN] = enabled
            it[Keys.REPLAY_GAIN_PREAMP] = preampDb.coerceIn(-6f, 6f)
        }
    }

    suspend fun setSmartCrossfade(enabled: Boolean, seconds: Float, silenceTrim: Boolean) {
        context.zyvenDataStore.edit {
            it[Keys.SMART_CROSSFADE] = enabled
            it[Keys.SMART_CROSSFADE_SEC] = seconds.coerceIn(0f, 12f)
            it[Keys.SILENCE_TRIM] = silenceTrim
        }
    }

    suspend fun setSpeedPitch(speed: Float, pitch: Float) {
        context.zyvenDataStore.edit {
            it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f)
            it[Keys.PLAYBACK_PITCH] = pitch.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun setSensorFlags(
        strideSync: Boolean? = null,
        faceDownSleep: Boolean? = null,
        pocketChord: Boolean? = null
    ) {
        context.zyvenDataStore.edit {
            strideSync?.let { v -> it[Keys.STRIDE_SYNC] = v }
            faceDownSleep?.let { v -> it[Keys.FACE_DOWN_SLEEP] = v }
            pocketChord?.let { v -> it[Keys.POCKET_CHORD] = v }
        }
    }

    suspend fun setScrobbleListenBrainz(enabled: Boolean) {
        context.zyvenDataStore.edit { it[Keys.SCROBBLE_LB] = enabled }
    }

    suspend fun setConnectedSourceLabel(label: String) {
        context.zyvenDataStore.edit { it[Keys.CONNECTED_SOURCE] = label }
    }

    suspend fun setPluginJson(json: String) {
        context.zyvenDataStore.edit { it[Keys.PLUGIN_JSON] = json }
    }

    suspend fun setOfflineFirstMode(enabled: Boolean) {
        context.zyvenDataStore.edit { it[Keys.OFFLINE_FIRST] = enabled }
    }

    suspend fun setGravityCoords(x: Float, y: Float) {
        context.zyvenDataStore.edit {
            it[Keys.GRAVITY_X] = x.coerceIn(0f, 1f)
            it[Keys.GRAVITY_Y] = y.coerceIn(0f, 1f)
        }
    }
}
