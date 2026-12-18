package com.example.data.preferences

import android.content.Context
import com.example.core.performance.PerformanceProfile
import com.example.data.maps.RouteAvoidance
import com.example.data.maps.RoutingPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AodStyle
import com.example.data.model.AutomotiveThemePreset
import com.example.data.model.DashboardSplitRatio
import com.example.data.model.DriveLayoutStyle
import com.example.data.model.HudAccentChoice
import com.example.data.model.HudConfig
import com.example.data.model.HudCockpitStyle
import com.example.data.model.HudLayoutMode
import com.example.data.model.HudPosition
import com.example.data.model.MediaAppSource
import com.example.data.model.SavedPlace
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.auvionyxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "auvionyx_preferences"
)

data class AuvionyxSettingsState(
    val useAdaptiveAlbumColors: Boolean = false,
    val daylightHighContrast: Boolean = false,
    val reducedMotion: Boolean = false,
    val dashboardRatio: DashboardSplitRatio = DashboardSplitRatio.RATIO_70_30,
    val hudConfig: HudConfig = HudConfig(),
    val aodStyle: AodStyle = AodStyle.MAP,
    val defaultMediaSource: MediaAppSource = MediaAppSource.LASTWAVE,
    val useMetricUnits: Boolean = true,
    val showTrafficOverlay: Boolean = true,
    val showSatelliteGrid: Boolean = false,
    val optionalCarLauncherEnabled: Boolean = false,
    val automotiveThemePreset: AutomotiveThemePreset = AutomotiveThemePreset.OEM_ELECTRIC_CYAN,
    val overspeedThresholdKmh: Int = 0,
    val performanceProfile: PerformanceProfile = PerformanceProfile.ADAPTIVE,
    val automaticDayNight: Boolean = false,
    val nightDimming: Boolean = false,
    val drivingFocus: Boolean = false,
    val routingPreferences: RoutingPreferences = RoutingPreferences(),
    val driveLayout: DriveLayoutStyle = DriveLayoutStyle.PRECISION,
)

class AuvionyxPreferencesRepository(private val context: Context) {

    private object Keys {
        val ADAPTIVE_ALBUM_COLORS = booleanPreferencesKey("adaptive_album_colors")
        val DAYLIGHT_HIGH_CONTRAST = booleanPreferencesKey("daylight_high_contrast")
        val AUTO_DAY_NIGHT = booleanPreferencesKey("auto_day_night")
        val NIGHT_DIMMING = booleanPreferencesKey("night_dimming")
        val DRIVING_FOCUS = booleanPreferencesKey("driving_focus")
        val AVOID_TOLLS = booleanPreferencesKey("route_avoid_tolls")
        val AVOID_HIGHWAYS = booleanPreferencesKey("route_avoid_highways")
        val AVOID_FERRIES = booleanPreferencesKey("route_avoid_ferries")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val PERFORMANCE_PROFILE = stringPreferencesKey("performance_profile")
        val DASHBOARD_RATIO = stringPreferencesKey("dashboard_ratio")
        val DRIVE_LAYOUT = stringPreferencesKey("drive_layout_style")
        val HUD_LAYOUT = stringPreferencesKey("hud_layout")
        val HUD_ACCENT = stringPreferencesKey("hud_accent")
        val HUD_FONT_SCALE = floatPreferencesKey("hud_font_scale")
        val HUD_POSITION = stringPreferencesKey("hud_position")
        val HUD_MIRROR = booleanPreferencesKey("hud_mirror")
        val HUD_BRIGHTNESS = floatPreferencesKey("hud_projection_brightness")
        val HUD_INTENSITY = floatPreferencesKey("hud_projection_intensity")
        val HUD_PROJECTION_SCALE = floatPreferencesKey("hud_projection_scale")
        val HUD_PROJECTION_TILT = floatPreferencesKey("hud_projection_tilt")
        val HUD_PROJECTION_X = floatPreferencesKey("hud_projection_x")
        val HUD_PROJECTION_Y = floatPreferencesKey("hud_projection_y")
        val HUD_PROJECTION_FLIP = booleanPreferencesKey("hud_projection_vertical_flip")
        val HUD_PORTRAIT_INSTRUMENTS = stringPreferencesKey("hud_portrait_instruments")
        val HUD_LANDSCAPE_INSTRUMENTS = stringPreferencesKey("hud_landscape_instruments")
        val HUD_SHOW_SPEED = booleanPreferencesKey("hud_show_speed")
        val HUD_SHOW_LIMIT = booleanPreferencesKey("hud_show_limit")
        val HUD_SHOW_TURN = booleanPreferencesKey("hud_show_turn")
        val HUD_SHOW_COMPASS = booleanPreferencesKey("hud_show_compass")
        val HUD_SHOW_PROGRESS = booleanPreferencesKey("hud_show_progress")
        val HUD_SHOW_ETA = booleanPreferencesKey("hud_show_eta")
        val HUD_SHOW_MEDIA = booleanPreferencesKey("hud_show_media")
        val HUD_SPEED_CALIBRATION = floatPreferencesKey("hud_speed_calibration")
        val HUD_LAY_FLAT_START = booleanPreferencesKey("hud_lay_flat_start")
        val HUD_COCKPIT_STYLE = stringPreferencesKey("hud_cockpit_style")
        val DRIVE_ANALOG_SPEED = booleanPreferencesKey("drive_analog_speedometer")
        val AOD_STYLE = stringPreferencesKey("aod_style")
        val MEDIA_SOURCE = stringPreferencesKey("media_source")
        val METRIC_UNITS = booleanPreferencesKey("metric_units")
        val TRAFFIC_OVERLAY = booleanPreferencesKey("traffic_overlay")
        val SATELLITE_GRID = booleanPreferencesKey("satellite_grid")
        val CAR_LAUNCHER = booleanPreferencesKey("car_launcher")
        val SAVED_PLACES = stringPreferencesKey("saved_places")
        val AUTOMOTIVE_THEME = stringPreferencesKey("automotive_theme")
        val OVERSPEED_THRESHOLD = androidx.datastore.preferences.core.intPreferencesKey("overspeed_threshold_kmh")
    }

    val savedPlacesFlow: Flow<List<SavedPlace>> = context.auvionyxDataStore.data.map { prefs ->
        val json = runCatching { JSONArray(prefs[Keys.SAVED_PLACES].orEmpty()) }.getOrNull() ?: JSONArray()
        buildList {
            for (index in 0 until json.length()) {
                val item = json.optJSONObject(index) ?: continue
                val lat = item.optDouble("latitude", Double.NaN)
                val lon = item.optDouble("longitude", Double.NaN)
                if (!lat.isFinite() || lat !in -90.0..90.0 || !lon.isFinite() || lon !in -180.0..180.0) continue
                val name = item.optString("name").trim()
                if (name.isBlank()) continue
                add(SavedPlace(
                    id = item.optString("id").ifBlank { "saved_$index" },
                    name = name,
                    addressSummary = item.optString("addressSummary"),
                    latitude = lat,
                    longitude = lon,
                    category = item.optString("category", "Saved place")
                ))
            }
        }
    }

    val settingsFlow: Flow<AuvionyxSettingsState> = context.auvionyxDataStore.data.map { prefs ->
        AuvionyxSettingsState(
            useAdaptiveAlbumColors = prefs[Keys.ADAPTIVE_ALBUM_COLORS] ?: false,
            daylightHighContrast = prefs[Keys.DAYLIGHT_HIGH_CONTRAST] ?: false,
            automaticDayNight = prefs[Keys.AUTO_DAY_NIGHT] ?: false,
            nightDimming = prefs[Keys.NIGHT_DIMMING] ?: false,
            drivingFocus = prefs[Keys.DRIVING_FOCUS] ?: false,
            routingPreferences = RoutingPreferences(
                avoidTolls = prefs[Keys.AVOID_TOLLS] ?: false,
                avoidHighways = prefs[Keys.AVOID_HIGHWAYS] ?: false,
                avoidFerries = prefs[Keys.AVOID_FERRIES] ?: false
            ),
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            performanceProfile = PerformanceProfile.fromStored(prefs[Keys.PERFORMANCE_PROFILE]),
            driveLayout = DriveLayoutStyle.fromStored(prefs[Keys.DRIVE_LAYOUT]),
            dashboardRatio = prefs[Keys.DASHBOARD_RATIO]?.let {
                runCatching { DashboardSplitRatio.valueOf(it) }.getOrNull()
            } ?: DashboardSplitRatio.RATIO_70_30,
            hudConfig = HudConfig(
                layoutMode = if (prefs[Keys.HUD_COCKPIT_STYLE] == "DIGITAL_MINIMAL") HudLayoutMode.ADVANCED else prefs[Keys.HUD_LAYOUT]?.let {
                    runCatching { HudLayoutMode.valueOf(it) }.getOrNull()
                } ?: HudLayoutMode.NAVIGATION,
                accentChoice = prefs[Keys.HUD_ACCENT]?.let {
                    runCatching { HudAccentChoice.valueOf(it) }.getOrNull()
                } ?: HudAccentChoice.ELECTRIC_CYAN,
                fontScale = com.example.core.cockpit.CockpitSizing.hudScale(prefs[Keys.HUD_FONT_SCALE] ?: 1.0f),
                speedPosition = prefs[Keys.HUD_POSITION]?.let {
                    runCatching { HudPosition.valueOf(it) }.getOrNull()
                } ?: HudPosition.LEFT,
                mirrorFlipForWindshield = prefs[Keys.HUD_MIRROR] ?: false,
                showSpeedometer = prefs[Keys.HUD_SHOW_SPEED] ?: true,
                showSpeedLimit = prefs[Keys.HUD_SHOW_LIMIT] ?: true,
                showNextTurn = prefs[Keys.HUD_SHOW_TURN] ?: true,
                showCompass = prefs[Keys.HUD_SHOW_COMPASS] ?: true,
                showJourneyProgress = prefs[Keys.HUD_SHOW_PROGRESS] ?: true,
                showEta = prefs[Keys.HUD_SHOW_ETA] ?: true,
                showMediaInfo = prefs[Keys.HUD_SHOW_MEDIA] ?: true,
                speedometerMatchPercent = (prefs[Keys.HUD_SPEED_CALIBRATION] ?: 4f).coerceIn(0f, 10f),
                layFlatToStartHud = prefs[Keys.HUD_LAY_FLAT_START] ?: false,
                cockpitStyle = prefs[Keys.HUD_COCKPIT_STYLE]?.let {
                    runCatching { HudCockpitStyle.valueOf(it) }.getOrNull()
                } ?: HudCockpitStyle.ARC_GAUGE,
                driveAnalogSpeedometer = prefs[Keys.DRIVE_ANALOG_SPEED] ?: true,
                projectionBrightness = com.example.core.cockpit.HudProjectionPolicy.brightness(prefs[Keys.HUD_BRIGHTNESS] ?: 0.75f),
                projectionIntensity = com.example.core.cockpit.HudProjectionPolicy.intensity(prefs[Keys.HUD_INTENSITY] ?: 0.85f),
                projectionScale = com.example.core.cockpit.HudProjectionPolicy.scale(prefs[Keys.HUD_PROJECTION_SCALE] ?: 1f),
                projectionTilt = com.example.core.cockpit.HudProjectionPolicy.tilt(prefs[Keys.HUD_PROJECTION_TILT] ?: 0f),
                projectionX = com.example.core.cockpit.HudProjectionPolicy.offset(prefs[Keys.HUD_PROJECTION_X] ?: 0f),
                projectionY = com.example.core.cockpit.HudProjectionPolicy.offset(prefs[Keys.HUD_PROJECTION_Y] ?: 0f),
                projectionVerticalFlip = prefs[Keys.HUD_PROJECTION_FLIP] ?: false,
                portraitInstruments = com.example.core.cockpit.CockpitSizing.decodeProfile(prefs[Keys.HUD_PORTRAIT_INSTRUMENTS]),
                landscapeInstruments = com.example.core.cockpit.CockpitSizing.decodeProfile(prefs[Keys.HUD_LANDSCAPE_INSTRUMENTS])
            ),
            aodStyle = prefs[Keys.AOD_STYLE]?.let {
                runCatching { AodStyle.valueOf(it) }.getOrNull()
            } ?: AodStyle.MAP,
            defaultMediaSource = prefs[Keys.MEDIA_SOURCE]?.let {
                runCatching { MediaAppSource.valueOf(it) }.getOrNull()
            } ?: MediaAppSource.LASTWAVE,
            useMetricUnits = prefs[Keys.METRIC_UNITS] ?: true,
            showTrafficOverlay = prefs[Keys.TRAFFIC_OVERLAY] ?: true,
            showSatelliteGrid = prefs[Keys.SATELLITE_GRID] ?: false,
            optionalCarLauncherEnabled = prefs[Keys.CAR_LAUNCHER] ?: false,
            automotiveThemePreset = prefs[Keys.AUTOMOTIVE_THEME]?.let {
                runCatching { AutomotiveThemePreset.valueOf(it) }.getOrNull()
            } ?: AutomotiveThemePreset.OEM_ELECTRIC_CYAN,
            overspeedThresholdKmh = (prefs[Keys.OVERSPEED_THRESHOLD] ?: 0).let {
                if (it in setOf(0, 80, 100, 120)) it else 0
            },
        )
    }

    suspend fun setAdaptiveAlbumColors(enabled: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.ADAPTIVE_ALBUM_COLORS] = enabled }
    }

    suspend fun setDaylightHighContrast(enabled: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.DAYLIGHT_HIGH_CONTRAST] = enabled }
    }

    suspend fun setAutomaticDayNight(enabled: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.AUTO_DAY_NIGHT] = enabled }
    }

    suspend fun setNightDimming(enabled: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.NIGHT_DIMMING] = enabled }
    }

    suspend fun setRouteAvoidance(option: RouteAvoidance, enabled: Boolean) {
        val key = when (option) {
            RouteAvoidance.TOLLS -> Keys.AVOID_TOLLS
            RouteAvoidance.HIGHWAYS -> Keys.AVOID_HIGHWAYS
            RouteAvoidance.FERRIES -> Keys.AVOID_FERRIES
        }
        context.auvionyxDataStore.edit { it[key] = enabled }
    }

    suspend fun setDrivingFocus(enabled: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.DRIVING_FOCUS] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setPerformanceProfile(profile: PerformanceProfile) {
        context.auvionyxDataStore.edit { it[Keys.PERFORMANCE_PROFILE] = profile.name }
    }

    suspend fun setDriveLayout(style: DriveLayoutStyle) {
        context.auvionyxDataStore.edit { it[Keys.DRIVE_LAYOUT] = style.name }
    }

    suspend fun setDashboardRatio(ratio: DashboardSplitRatio) {
        context.auvionyxDataStore.edit { it[Keys.DASHBOARD_RATIO] = ratio.name }
    }

    suspend fun updateHudConfig(config: HudConfig) {
        context.auvionyxDataStore.edit { prefs ->
            prefs[Keys.HUD_LAYOUT] = config.layoutMode.name
            prefs[Keys.HUD_ACCENT] = config.accentChoice.name
            prefs[Keys.HUD_FONT_SCALE] = com.example.core.cockpit.CockpitSizing.hudScale(config.fontScale)
            prefs[Keys.HUD_POSITION] = config.speedPosition.name
            prefs[Keys.HUD_MIRROR] = config.mirrorFlipForWindshield
            prefs[Keys.HUD_BRIGHTNESS] = com.example.core.cockpit.HudProjectionPolicy.brightness(config.projectionBrightness)
            prefs[Keys.HUD_INTENSITY] = com.example.core.cockpit.HudProjectionPolicy.intensity(config.projectionIntensity)
            prefs[Keys.HUD_PROJECTION_SCALE] = com.example.core.cockpit.HudProjectionPolicy.scale(config.projectionScale)
            prefs[Keys.HUD_PROJECTION_TILT] = com.example.core.cockpit.HudProjectionPolicy.tilt(config.projectionTilt)
            prefs[Keys.HUD_PROJECTION_X] = com.example.core.cockpit.HudProjectionPolicy.offset(config.projectionX)
            prefs[Keys.HUD_PROJECTION_Y] = com.example.core.cockpit.HudProjectionPolicy.offset(config.projectionY)
            prefs[Keys.HUD_PROJECTION_FLIP] = config.projectionVerticalFlip
            config.portraitInstruments?.let { prefs[Keys.HUD_PORTRAIT_INSTRUMENTS] = com.example.core.cockpit.CockpitSizing.encodeProfile(it) }
                ?: prefs.remove(Keys.HUD_PORTRAIT_INSTRUMENTS)
            config.landscapeInstruments?.let { prefs[Keys.HUD_LANDSCAPE_INSTRUMENTS] = com.example.core.cockpit.CockpitSizing.encodeProfile(it) }
                ?: prefs.remove(Keys.HUD_LANDSCAPE_INSTRUMENTS)
            prefs[Keys.HUD_SHOW_SPEED] = config.showSpeedometer
            prefs[Keys.HUD_SHOW_LIMIT] = config.showSpeedLimit
            prefs[Keys.HUD_SHOW_TURN] = config.showNextTurn
            prefs[Keys.HUD_SHOW_COMPASS] = config.showCompass
            prefs[Keys.HUD_SHOW_PROGRESS] = config.showJourneyProgress
            prefs[Keys.HUD_SHOW_ETA] = config.showEta
            prefs[Keys.HUD_SHOW_MEDIA] = config.showMediaInfo
            prefs[Keys.HUD_SPEED_CALIBRATION] = config.speedometerMatchPercent.coerceIn(0f, 10f)
            prefs[Keys.HUD_LAY_FLAT_START] = config.layFlatToStartHud
            prefs[Keys.HUD_COCKPIT_STYLE] = config.cockpitStyle.name
            prefs[Keys.DRIVE_ANALOG_SPEED] = config.driveAnalogSpeedometer
        }
    }

    suspend fun setAodStyle(style: AodStyle) {
        context.auvionyxDataStore.edit { it[Keys.AOD_STYLE] = style.name }
    }

    suspend fun setDefaultMediaSource(source: MediaAppSource) {
        context.auvionyxDataStore.edit { it[Keys.MEDIA_SOURCE] = source.name }
    }

    suspend fun setMetricUnits(metric: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.METRIC_UNITS] = metric }
    }

    suspend fun setTrafficOverlay(enabled: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.TRAFFIC_OVERLAY] = enabled }
    }

    suspend fun setSatelliteGrid(enabled: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.SATELLITE_GRID] = enabled }
    }

    suspend fun setOptionalCarLauncher(enabled: Boolean) {
        context.auvionyxDataStore.edit { it[Keys.CAR_LAUNCHER] = enabled }
    }

    suspend fun setAutomotiveThemePreset(preset: AutomotiveThemePreset) {
        context.auvionyxDataStore.edit { it[Keys.AUTOMOTIVE_THEME] = preset.name }
    }

    suspend fun setOverspeedThreshold(kmh: Int) {
        context.auvionyxDataStore.edit { it[Keys.OVERSPEED_THRESHOLD] = kmh.coerceIn(0, 120) }
    }

    suspend fun savePlace(place: SavedPlace) {
        context.auvionyxDataStore.edit { prefs ->
            val current = runCatching { JSONArray(prefs[Keys.SAVED_PLACES].orEmpty()) }.getOrNull() ?: JSONArray()
            val updated = JSONArray()
            for (index in 0 until current.length()) {
                val item = current.optJSONObject(index) ?: continue
                if (item.optString("id") != place.id) updated.put(item)
            }
            updated.put(JSONObject()
                .put("id", place.id)
                .put("name", place.name)
                .put("addressSummary", place.addressSummary)
                .put("latitude", place.latitude)
                .put("longitude", place.longitude)
                .put("category", place.category))
            prefs[Keys.SAVED_PLACES] = updated.toString()
        }
    }

    suspend fun removeSavedPlace(id: String) {
        context.auvionyxDataStore.edit { prefs ->
            val current = runCatching { JSONArray(prefs[Keys.SAVED_PLACES].orEmpty()) }.getOrNull() ?: JSONArray()
            val updated = JSONArray()
            for (index in 0 until current.length()) {
                val item = current.optJSONObject(index) ?: continue
                if (item.optString("id") != id) updated.put(item)
            }
            prefs[Keys.SAVED_PLACES] = updated.toString()
        }
    }
}
