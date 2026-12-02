package com.jogatina.app.data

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
import com.jogatina.domain.DeuceMode
import com.jogatina.domain.MatchRules
import com.jogatina.domain.Sport
import com.jogatina.domain.Team
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore("settings")
private val Context.gameStore: DataStore<Preferences> by preferencesDataStore("game")

private const val SETTINGS_VERSION = 2

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore

    val settings: Flow<AppSettings> = store.data.map(::read)

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs -> write(prefs, transform(read(prefs))) }
    }

    private fun read(p: Preferences): AppSettings {
        val d = AppSettings()
        val st = SmartThingsConfig()
        return AppSettings(
            team1Name = p[K.team1] ?: d.team1Name,
            team2Name = p[K.team2] ?: d.team2Name,
            team1Color = p[K.color1] ?: d.team1Color,
            team2Color = p[K.color2] ?: d.team2Color,
            themeMode = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
            sidesInverted = p[K.inverted] ?: d.sidesInverted,
            autoInvertOnSetEnd = p[K.autoInvert] ?: d.autoInvertOnSetEnd,
            speechEnabled = p[K.speech] ?: d.speechEnabled,
            muted = p[K.muted] ?: d.muted,
            soundEnabled = p[K.sound] ?: d.soundEnabled,
            pointSoundEnabled = p[K.pointSound] ?: d.pointSoundEnabled,
            soundVolume = p[K.volume] ?: d.soundVolume,
            vibrationEnabled = p[K.vibration] ?: d.vibrationEnabled,
            debugMode = p[K.debug] ?: d.debugMode,
            lastSport = p[K.sport]?.let { runCatching { Sport.valueOf(it) }.getOrNull() } ?: d.lastSport,
            pickleballPoints = p[K.pbPoints] ?: d.pickleballPoints,
            pickleballBestOf = p[K.pbBestOf] ?: d.pickleballBestOf,
            pickleballSideSwitch = p[K.pbSide] ?: d.pickleballSideSwitch,
            beachDeuceMode = p[K.btDeuce]?.let { runCatching { DeuceMode.valueOf(it) }.getOrNull() } ?: d.beachDeuceMode,
            // Até a versão 2 das configurações o padrão era melhor de 3; migra para set único.
            beachBestOf = if ((p[K.version] ?: 1) < SETTINGS_VERSION) d.beachBestOf else p[K.btBestOf] ?: d.beachBestOf,
            smartThings = SmartThingsConfig(
                mode = p[K.stMode]?.let { runCatching { SmartThingsMode.valueOf(it) }.getOrNull() } ?: st.mode,
                acceptAnyApp = p[K.stAnyApp] ?: st.acceptAnyApp,
                token = p[K.stToken] ?: st.token,
                deviceTag1Click = p[K.st1c] ?: "",
                deviceTag1Hold = p[K.st1h] ?: "",
                deviceTag2Click = p[K.st2c] ?: "",
                deviceTag2Hold = p[K.st2h] ?: "",
                pollIntervalMs = p[K.stPoll] ?: st.pollIntervalMs,
            ),
        )
    }

    private fun write(p: androidx.datastore.preferences.core.MutablePreferences, s: AppSettings) {
        p[K.team1] = s.team1Name
        p[K.team2] = s.team2Name
        p[K.color1] = s.team1Color
        p[K.color2] = s.team2Color
        p[K.theme] = s.themeMode.name
        p[K.inverted] = s.sidesInverted
        p[K.autoInvert] = s.autoInvertOnSetEnd
        p[K.speech] = s.speechEnabled
        p[K.muted] = s.muted
        p[K.sound] = s.soundEnabled
        p[K.pointSound] = s.pointSoundEnabled
        p[K.volume] = s.soundVolume
        p[K.vibration] = s.vibrationEnabled
        p[K.debug] = s.debugMode
        p[K.sport] = s.lastSport.name
        p[K.pbPoints] = s.pickleballPoints
        p[K.pbBestOf] = s.pickleballBestOf
        p[K.pbSide] = s.pickleballSideSwitch
        p[K.btDeuce] = s.beachDeuceMode.name
        p[K.btBestOf] = s.beachBestOf
        p[K.version] = SETTINGS_VERSION
        p[K.stMode] = s.smartThings.mode.name
        p[K.stAnyApp] = s.smartThings.acceptAnyApp
        p[K.stToken] = s.smartThings.token
        p[K.st1c] = s.smartThings.deviceTag1Click
        p[K.st1h] = s.smartThings.deviceTag1Hold
        p[K.st2c] = s.smartThings.deviceTag2Click
        p[K.st2h] = s.smartThings.deviceTag2Hold
        p[K.stPoll] = s.smartThings.pollIntervalMs
    }

    private object K {
        val team1 = stringPreferencesKey("team1")
        val team2 = stringPreferencesKey("team2")
        val color1 = longPreferencesKey("team1_color")
        val color2 = longPreferencesKey("team2_color")
        val theme = stringPreferencesKey("theme")
        val inverted = booleanPreferencesKey("sides_inverted")
        val autoInvert = booleanPreferencesKey("auto_invert")
        val speech = booleanPreferencesKey("speech")
        val sound = booleanPreferencesKey("sound")
        val muted = booleanPreferencesKey("muted")
        val pointSound = booleanPreferencesKey("point_sound")
        val volume = floatPreferencesKey("volume")
        val vibration = booleanPreferencesKey("vibration")
        val debug = booleanPreferencesKey("debug")
        val sport = stringPreferencesKey("last_sport")
        val pbPoints = intPreferencesKey("pb_points")
        val pbBestOf = intPreferencesKey("pb_best_of")
        val pbSide = booleanPreferencesKey("pb_side_switch")
        val btDeuce = stringPreferencesKey("bt_deuce")
        val btBestOf = intPreferencesKey("bt_best_of")
        val version = intPreferencesKey("settings_version")
        val stMode = stringPreferencesKey("st_mode")
        val stAnyApp = booleanPreferencesKey("st_any_app")
        val stToken = stringPreferencesKey("st_token")
        val st1c = stringPreferencesKey("st_t1_click")
        val st1h = stringPreferencesKey("st_t1_hold")
        val st2c = stringPreferencesKey("st_t2_click")
        val st2h = stringPreferencesKey("st_t2_hold")
        val stPoll = longPreferencesKey("st_poll_ms")
    }
}

/** Partida salva: regras + sequência de pontos. Basta isso para reconstruir tudo. */
data class SavedGame(val rules: MatchRules, val points: List<Team>, val firstServer: Team? = null)

class GameRepository(context: Context) {
    private val store = context.applicationContext.gameStore
    private val rulesKey = stringPreferencesKey("rules")
    private val pointsKey = stringPreferencesKey("points")
    private val serverKey = stringPreferencesKey("first_server")

    suspend fun load(): SavedGame? {
        val p = store.data.first()
        val rules = p[rulesKey]?.let(RulesCodec::decodeRules) ?: return null
        val server = RulesCodec.decodePoints(p[serverKey].orEmpty()).firstOrNull()
        return SavedGame(rules, RulesCodec.decodePoints(p[pointsKey].orEmpty()), server)
    }

    suspend fun save(game: SavedGame?) {
        store.edit { p ->
            if (game == null) {
                p.remove(rulesKey)
                p.remove(pointsKey)
                p.remove(serverKey)
            } else {
                p[rulesKey] = RulesCodec.encodeRules(game.rules)
                p[pointsKey] = RulesCodec.encodePoints(game.points)
                if (game.firstServer != null) p[serverKey] = RulesCodec.encodePoints(listOf(game.firstServer)) else p.remove(serverKey)
            }
        }
    }
}
