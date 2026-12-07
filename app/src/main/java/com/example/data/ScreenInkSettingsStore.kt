package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.InputDrawMode
import com.example.model.LinePattern
import com.example.model.MascotId
import com.example.model.PenStyle
import com.example.model.PersonalizationSettings
import com.example.model.SavedPenPreset
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarItemId
import com.example.model.ToolbarSize
import com.example.model.defaultPenPresets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

class ScreenInkSettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadPersonalization())
    val settings: StateFlow<PersonalizationSettings> = _settings.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_DONE, false))
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _firstStartModeChosen = MutableStateFlow(prefs.getBoolean(KEY_FIRST_START_DONE, false))
    val firstStartModeChosen: StateFlow<Boolean> = _firstStartModeChosen.asStateFlow()

    private val _userRating = MutableStateFlow(prefs.getInt(KEY_USER_RATING, 0))
    val userRating: StateFlow<Int> = _userRating.asStateFlow()

    fun completeOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
        _onboardingCompleted.value = true
    }

    fun reopenOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, false).apply()
        _onboardingCompleted.value = false
    }

    fun confirmFirstStartInputMode(mode: InputDrawMode) {
        prefs.edit().putBoolean(KEY_FIRST_START_DONE, true).apply()
        _firstStartModeChosen.value = true
        setInputDrawMode(mode)
    }

    fun saveRating(stars: Int) {
        val clamped = stars.coerceIn(1, 5)
        prefs.edit().putInt(KEY_USER_RATING, clamped).apply()
        _userRating.value = clamped
    }

    fun setThemeMode(mode: AppThemeMode) = updateAndPersist { it.copy(themeMode = mode) }
    fun setLanguage(language: AppLanguage) = updateAndPersist { it.copy(language = language) }
    fun setInputDrawMode(mode: InputDrawMode) = updateAndPersist { it.copy(inputDrawMode = mode) }
    fun setPalmRejection(enabled: Boolean) = updateAndPersist { it.copy(palmRejectionEnabled = enabled) }
    fun setPenButtonEraser(enabled: Boolean) = updateAndPersist { it.copy(penButtonEraserEnabled = enabled) }
    fun setFingerScroll(enabled: Boolean) = updateAndPersist { it.copy(fingerScrollEnabled = enabled) }
    fun setPenShortcutRing(enabled: Boolean) = updateAndPersist { it.copy(penShortcutRingEnabled = enabled) }
    fun setToolbarSize(size: ToolbarSize) = updateAndPersist { it.copy(toolbarSize = size) }
    fun setToolbarDockEdge(edge: ToolbarDockEdge) = updateAndPersist { it.copy(toolbarDockEdge = edge) }
    fun setSelectedMascot(mascot: MascotId) = updateAndPersist { it.copy(selectedMascot = mascot) }
    fun setShowMascotBubble(show: Boolean) = updateAndPersist { it.copy(showMascotBubble = show) }

    fun moveToolbarItem(index: Int, delta: Int) {
        updateAndPersist { cur ->
            val list = cur.toolbarOrder.toMutableList()
            val target = index + delta
            if (index !in list.indices || target !in list.indices) return@updateAndPersist cur
            val item = list.removeAt(index)
            list.add(target, item)
            cur.copy(toolbarOrder = list)
        }
    }

    fun resetToolbarOrder() = updateAndPersist {
        it.copy(toolbarOrder = ToolbarItemId.entries.toList())
    }

    fun addPenPreset(preset: SavedPenPreset) {
        updateAndPersist { cur ->
            val updated = (listOf(preset) + cur.myPens.filterNot { it.id == preset.id }).take(10)
            cur.copy(myPens = updated)
        }
    }

    fun deletePenPreset(id: String) {
        updateAndPersist { cur ->
            val remaining = cur.myPens.filterNot { it.id == id }
            cur.copy(myPens = remaining.ifEmpty { defaultPenPresets() })
        }
    }

    private inline fun updateAndPersist(transform: (PersonalizationSettings) -> PersonalizationSettings) {
        _settings.update { cur ->
            val next = transform(cur)
            persistPersonalization(next)
            next
        }
    }

    private fun persistPersonalization(s: PersonalizationSettings) {
        val orderCsv = s.toolbarOrder.joinToString(",") { it.name }
        val pensJson = JSONArray().apply {
            s.myPens.forEach { p ->
                put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("colorArgb", p.colorArgb)
                        put("penStyle", p.penStyle.name)
                        put("linePattern", p.linePattern.name)
                        put("strokeWidth", p.strokeWidth.toDouble())
                    }
                )
            }
        }.toString()

        prefs.edit()
            .putString(KEY_THEME, s.themeMode.name)
            .putString(KEY_LANGUAGE, s.language.name)
            .putString(KEY_INPUT_MODE, s.inputDrawMode.name)
            .putBoolean(KEY_PALM_REJECTION, s.palmRejectionEnabled)
            .putBoolean(KEY_PEN_BTN_ERASER, s.penButtonEraserEnabled)
            .putBoolean(KEY_FINGER_SCROLL, s.fingerScrollEnabled)
            .putBoolean(KEY_SHORTCUT_RING, s.penShortcutRingEnabled)
            .putString(KEY_TOOLBAR_ORDER, orderCsv)
            .putString(KEY_TOOLBAR_SIZE, s.toolbarSize.name)
            .putString(KEY_TOOLBAR_DOCK, s.toolbarDockEdge.name)
            .putString(KEY_MASCOT, s.selectedMascot.name)
            .putBoolean(KEY_SHOW_MASCOT, s.showMascotBubble)
            .putString(KEY_MY_PENS, pensJson)
            .apply()
    }

    private fun loadPersonalization(): PersonalizationSettings {
        val theme = prefs.getString(KEY_THEME, AppThemeMode.LIGHT.name)
            ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() } ?: AppThemeMode.LIGHT
        val lang = prefs.getString(KEY_LANGUAGE, AppLanguage.EN.name)
            ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.EN
        val inputMode = prefs.getString(KEY_INPUT_MODE, InputDrawMode.FINGER_AND_PEN.name)
            ?.let { runCatching { InputDrawMode.valueOf(it) }.getOrNull() } ?: InputDrawMode.FINGER_AND_PEN
        val size = prefs.getString(KEY_TOOLBAR_SIZE, ToolbarSize.MEDIUM.name)
            ?.let { runCatching { ToolbarSize.valueOf(it) }.getOrNull() } ?: ToolbarSize.MEDIUM
        val dock = prefs.getString(KEY_TOOLBAR_DOCK, ToolbarDockEdge.FLOAT.name)
            ?.let { runCatching { ToolbarDockEdge.valueOf(it) }.getOrNull() } ?: ToolbarDockEdge.FLOAT
        val mascot = prefs.getString(KEY_MASCOT, MascotId.TEAL_FOX.name)
            ?.let { runCatching { MascotId.valueOf(it) }.getOrNull() } ?: MascotId.TEAL_FOX

        val rawOrder = prefs.getString(KEY_TOOLBAR_ORDER, null)
        val parsedOrder = rawOrder?.split(",")
            ?.mapNotNull { token -> runCatching { ToolbarItemId.valueOf(token) }.getOrNull() }
            ?.distinct()
            ?.let { existing ->
                existing + ToolbarItemId.entries.filter { it !in existing }
            }
            ?: ToolbarItemId.entries.toList()

        val rawPens = prefs.getString(KEY_MY_PENS, null)
        val parsedPens = if (!rawPens.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawPens)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.getJSONObject(idx)
                    SavedPenPreset(
                        id = obj.optString("id", "pen_$idx"),
                        name = obj.optString("name", "Custom Pen"),
                        colorArgb = obj.optInt("colorArgb"),
                        penStyle = runCatching { PenStyle.valueOf(obj.optString("penStyle")) }.getOrDefault(PenStyle.NORMAL),
                        linePattern = runCatching { LinePattern.valueOf(obj.optString("linePattern")) }.getOrDefault(LinePattern.SOLID),
                        strokeWidth = obj.optDouble("strokeWidth", 6.0).toFloat()
                    )
                }
            }.getOrNull()?.ifEmpty { null }
        } else null

        return PersonalizationSettings(
            themeMode = theme,
            language = lang,
            inputDrawMode = inputMode,
            palmRejectionEnabled = prefs.getBoolean(KEY_PALM_REJECTION, true),
            penButtonEraserEnabled = prefs.getBoolean(KEY_PEN_BTN_ERASER, true),
            fingerScrollEnabled = prefs.getBoolean(KEY_FINGER_SCROLL, true),
            penShortcutRingEnabled = prefs.getBoolean(KEY_SHORTCUT_RING, true),
            toolbarOrder = parsedOrder,
            toolbarSize = size,
            toolbarDockEdge = dock,
            selectedMascot = mascot,
            showMascotBubble = prefs.getBoolean(KEY_SHOW_MASCOT, true),
            myPens = parsedPens ?: defaultPenPresets()
        )
    }

    companion object {
        const val PREFS_NAME = "screenink_prefs"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_FIRST_START_DONE = "first_start_done"
        private const val KEY_USER_RATING = "user_rating"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_INPUT_MODE = "input_draw_mode"
        private const val KEY_PALM_REJECTION = "palm_rejection"
        private const val KEY_PEN_BTN_ERASER = "pen_button_eraser"
        private const val KEY_FINGER_SCROLL = "finger_scroll"
        private const val KEY_SHORTCUT_RING = "pen_shortcut_ring"
        private const val KEY_TOOLBAR_ORDER = "toolbar_order"
        private const val KEY_TOOLBAR_SIZE = "toolbar_size"
        private const val KEY_TOOLBAR_DOCK = "toolbar_dock"
        private const val KEY_MASCOT = "selected_mascot"
        private const val KEY_SHOW_MASCOT = "show_mascot_bubble"
        private const val KEY_MY_PENS = "my_pens_json"
    }
}
