package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.CanvasStyle
import com.example.model.CustomThemeConfig
import com.example.model.FloatingButtonStyle
import com.example.model.HandwritingLanguageOption
import com.example.model.HomeWorkspaceModule
import com.example.model.InputDrawMode
import com.example.model.LinePattern
import com.example.model.MascotId
import com.example.model.PenStyle
import com.example.model.PersonalizationSettings
import com.example.model.SavedColorPalette
import com.example.model.SavedPenPreset
import com.example.model.StylusQuickMenuAction
import com.example.model.ToolbarDockEdge
import com.example.model.ToolbarItemId
import com.example.model.ToolbarSize
import com.example.model.defaultColorPalettes
import com.example.model.defaultCustomStickers
import com.example.model.defaultEnabledHomeModules
import com.example.model.defaultPenPresets
import com.example.model.defaultStylusQuickMenuActions
import com.example.model.defaultStylusQuickMenuColors
import com.example.model.defaultToolbarOrder
import com.example.platform.FeatureFlags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

class ScreenInkSettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private var isWritingSelf = false
    private val _settings = MutableStateFlow(loadPersonalization())
    val settings: StateFlow<PersonalizationSettings> = _settings.asStateFlow()

    private val prefChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (!isWritingSelf) {
            _settings.value = loadPersonalization()
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefChangeListener)
    }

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
    fun setCustomTheme(config: CustomThemeConfig) = updateAndPersist { it.copy(customTheme = config) }
    fun setLanguage(language: AppLanguage) = updateAndPersist { it.copy(language = language) }
    fun setInputDrawMode(mode: InputDrawMode) = updateAndPersist { it.copy(inputDrawMode = mode) }
    fun setPalmRejection(enabled: Boolean) = updateAndPersist { it.copy(palmRejectionEnabled = enabled) }
    fun setPenButtonEraser(enabled: Boolean) = updateAndPersist { it.copy(penButtonEraserEnabled = enabled) }
    fun setFingerScroll(enabled: Boolean) = updateAndPersist { it.copy(fingerScrollEnabled = enabled) }
    fun setPenShortcutRing(enabled: Boolean) = updateAndPersist { it.copy(penShortcutRingEnabled = enabled) }
    fun setToolbarSize(size: ToolbarSize) = updateAndPersist { it.copy(toolbarSize = size) }
    fun setToolbarDockEdge(edge: ToolbarDockEdge) = updateAndPersist { it.copy(toolbarDockEdge = edge) }
    fun setToolbarOpacity(opacity: Float) = updateAndPersist { it.copy(toolbarOpacity = opacity.coerceIn(0.32f, 0.98f)) }
    fun setSmartAutoFadeToolbar(enabled: Boolean) = updateAndPersist { it.copy(smartAutoFadeToolbar = enabled) }
    fun setShrinkToolbarToTwoTools(shrink: Boolean) = updateAndPersist { it.copy(shrinkToolbarToTwoTools = shrink) }
    fun setClearOnSwitchToHand(clear: Boolean) = updateAndPersist { it.copy(clearOnSwitchToHand = clear) }
    fun setSelectedMascot(mascot: MascotId) = updateAndPersist { it.copy(selectedMascot = mascot) }
    fun setShowMascotBubble(show: Boolean) = updateAndPersist { it.copy(showMascotBubble = show) }
    fun setAutoCorrectHandwriting(enabled: Boolean) = updateAndPersist { it.copy(autoCorrectHandwriting = enabled) }
    fun setHandwritingLanguageTag(tag: String) = updateAndPersist { it.copy(handwritingLanguageTag = tag) }
    fun setPenBoxLayoutEnabled(enabled: Boolean) = updateAndPersist { it.copy(penBoxLayoutEnabled = enabled) }
    fun setFeatureFlags(flags: FeatureFlags) = updateAndPersist { it.copy(featureFlags = flags) }

    fun setEnabledHomeModules(modules: List<HomeWorkspaceModule>) {
        val cleaned = modules.distinct().ifEmpty { listOf(HomeWorkspaceModule.WHITEBOARD) }
        updateAndPersist { it.copy(enabledHomeModules = cleaned) }
    }

    fun toggleHomeWorkspaceModule(module: HomeWorkspaceModule): Boolean {
        val current = _settings.value.enabledHomeModules
        return if (module in current) {
            if (current.size <= 1) return false
            updateAndPersist { cur -> cur.copy(enabledHomeModules = cur.enabledHomeModules - module) }
            true
        } else {
            updateAndPersist { cur -> cur.copy(enabledHomeModules = cur.enabledHomeModules + module) }
            true
        }
    }

    fun setOverlayPaperColorArgb(colorArgb: Int) = updateAndPersist {
        it.copy(overlayPaperColorArgb = colorArgb)
    }

    fun setOverlayPaperAlpha(alpha: Float) = updateAndPersist {
        it.copy(overlayPaperAlpha = alpha.coerceIn(0.45f, 1.0f))
    }

    fun setFloatingButtonStyle(style: FloatingButtonStyle) = updateAndPersist {
        it.copy(floatingButtonStyle = style)
    }

    fun setFloatingButtonSizeDp(sizeDp: Int) = updateAndPersist {
        it.copy(floatingButtonSizeDp = sizeDp.coerceIn(44, 78))
    }

    fun setFloatingButtonOpacity(opacity: Float) = updateAndPersist {
        it.copy(floatingButtonOpacity = opacity.coerceIn(0.35f, 1.0f))
    }

    fun setFloatingButtonAccentArgb(argb: Int) = updateAndPersist {
        it.copy(floatingButtonAccentArgb = argb)
    }

    fun setFloatingButtonShowLabel(show: Boolean) = updateAndPersist {
        it.copy(floatingButtonShowLabel = show)
    }

    fun setFloatingButtonEdgeSnap(snap: Boolean) = updateAndPersist {
        it.copy(floatingButtonEdgeSnap = snap)
    }

    fun setFloatingButtonDoubleTapToggle(enabled: Boolean) = updateAndPersist {
        it.copy(floatingButtonDoubleTapToggle = enabled)
    }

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

    /**
     * Toggle any of the 29 tools on/off on the floating toolbar freely.
     */
    fun toggleToolbarTool(item: ToolbarItemId, @Suppress("UNUSED_PARAMETER") isPremium: Boolean = true): Boolean {
        val curList = _settings.value.toolbarOrder
        if (item in curList) {
            if (curList.size <= 2) return false
            updateAndPersist { cur -> cur.copy(toolbarOrder = cur.toolbarOrder - item) }
            return true
        }
        if (curList.size >= ToolbarItemId.entries.size) return false
        updateAndPersist { cur -> cur.copy(toolbarOrder = cur.toolbarOrder + item) }
        return true
    }

    fun enableAllToolbarTools(@Suppress("UNUSED_PARAMETER") isPremium: Boolean = true) {
        updateAndPersist { cur ->
            val merged = (cur.toolbarOrder + ToolbarItemId.entries).distinct()
            cur.copy(toolbarOrder = merged)
        }
    }

    fun resetToolbarOrder() = updateAndPersist {
        it.copy(toolbarOrder = defaultToolbarOrder)
    }

    /** Toggle any of the 18 actions on/off in the Quick Point / Floating Menu (min 3). */
    fun toggleStylusQuickMenuAction(action: StylusQuickMenuAction): Boolean {
        val current = _settings.value.stylusQuickMenuActions
        if (action in current) {
            if (current.size <= 3) return false
            updateAndPersist { cur -> cur.copy(stylusQuickMenuActions = cur.stylusQuickMenuActions - action) }
            return true
        }
        updateAndPersist { cur -> cur.copy(stylusQuickMenuActions = cur.stylusQuickMenuActions + action) }
        return true
    }

    fun moveStylusQuickMenuAction(index: Int, delta: Int) {
        updateAndPersist { cur ->
            val list = cur.stylusQuickMenuActions.toMutableList()
            val target = index + delta
            if (index !in list.indices || target !in list.indices) return@updateAndPersist cur
            val item = list.removeAt(index)
            list.add(target, item)
            cur.copy(stylusQuickMenuActions = list)
        }
    }

    fun setStylusQuickMenuColors(colorsArgb: List<Int>) {
        val cleaned = colorsArgb.distinct().take(12).ifEmpty { defaultStylusQuickMenuColors }
        updateAndPersist { cur -> cur.copy(stylusQuickMenuColors = cleaned) }
    }

    fun resetStylusQuickMenuDefaults() = updateAndPersist {
        it.copy(
            stylusQuickMenuActions = defaultStylusQuickMenuActions,
            stylusQuickMenuColors = defaultStylusQuickMenuColors
        )
    }

    fun setStrokeStabilizerAmount(amount: Float) = updateAndPersist {
        it.copy(strokeStabilizerAmount = amount.coerceIn(0f, 1f))
    }

    fun setPressureCurveIntensity(intensity: Float) = updateAndPersist {
        it.copy(pressureCurveIntensity = intensity.coerceIn(0.4f, 1.8f))
    }

    fun setDefaultPenStyle(style: PenStyle) = updateAndPersist {
        it.copy(defaultPenStyle = style)
    }

    fun setDefaultPenColorArgb(colorArgb: Int) = updateAndPersist {
        it.copy(defaultPenColorArgb = colorArgb)
    }

    fun setDefaultPenThickness(thickness: Float) = updateAndPersist {
        it.copy(defaultPenThickness = thickness.coerceIn(1f, 36f))
    }

    fun setDefaultPaperTemplate(style: CanvasStyle) = updateAndPersist {
        it.copy(defaultPaperTemplate = style)
    }

    fun setAutosaveEnabled(enabled: Boolean) = updateAndPersist {
        it.copy(autosaveEnabled = enabled)
    }

    fun setExportScaleMultiplier(scale: Float) = updateAndPersist {
        it.copy(exportScaleMultiplier = scale.coerceIn(1f, 3f))
    }

    fun setExportDefaultFormat(format: String) = updateAndPersist {
        it.copy(exportDefaultFormat = if (format.equals("PDF", ignoreCase = true)) "PDF" else "PNG")
    }

    fun setDashboardGridView(grid: Boolean) = updateAndPersist {
        it.copy(dashboardGridView = grid)
    }

    fun applyWorkspaceProfile(profile: com.example.model.WorkspaceProfile) = updateAndPersist { cur ->
        when (profile) {
            com.example.model.WorkspaceProfile.FULL_STUDIO -> cur.copy(
                workspaceProfile = profile,
                enabledHomeModules = defaultEnabledHomeModules,
                shrinkToolbarToTwoTools = false,
            )
            com.example.model.WorkspaceProfile.TEACHER_MODE -> cur.copy(
                workspaceProfile = profile,
                enabledHomeModules = profile.modules,
                floatingButtonStyle = FloatingButtonStyle.SPLIT_CAPSULE,
                shrinkToolbarToTwoTools = false,
            )
            com.example.model.WorkspaceProfile.STUDENT_MODE -> cur.copy(
                workspaceProfile = profile,
                enabledHomeModules = profile.modules,
                floatingButtonStyle = FloatingButtonStyle.GLASS_PILL,
                shrinkToolbarToTwoTools = false,
            )
            com.example.model.WorkspaceProfile.MINIMAL_PEN -> cur.copy(
                workspaceProfile = profile,
                enabledHomeModules = profile.modules,
                floatingButtonStyle = FloatingButtonStyle.ORB_BUBBLE,
                shrinkToolbarToTwoTools = true,
            )
        }
    }

    /** Save unlimited custom pen presets. */
    fun addPenPreset(preset: SavedPenPreset, @Suppress("UNUSED_PARAMETER") isPremium: Boolean = true): Boolean {
        updateAndPersist { cur ->
            val updated = listOf(preset) + cur.myPens.filterNot { it.id == preset.id }
            cur.copy(myPens = updated)
        }
        return true
    }

    fun deletePenPreset(id: String) {
        updateAndPersist { cur ->
            val remaining = cur.myPens.filterNot { it.id == id }
            cur.copy(myPens = remaining.ifEmpty { defaultPenPresets() })
        }
    }

    /** Save custom color palettes without frustrating walls. */
    fun addColorPalette(name: String, colorsArgb: List<Int>, @Suppress("UNUSED_PARAMETER") isPremium: Boolean = true): Boolean {
        val cleanColors = colorsArgb.distinct().take(12)
        if (cleanColors.isEmpty()) return false
        val current = _settings.value.savedPalettes
        val palette = SavedColorPalette(
            id = "pal_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "Palette ${current.size + 1}" },
            colorsArgb = cleanColors
        )
        updateAndPersist { cur ->
            cur.copy(savedPalettes = listOf(palette) + cur.savedPalettes)
        }
        return true
    }

    fun deleteColorPalette(id: String) {
        updateAndPersist { cur ->
            val remaining = cur.savedPalettes.filterNot { it.id == id }
            cur.copy(savedPalettes = remaining.ifEmpty { defaultColorPalettes() })
        }
    }

    /** Save custom stickers freely. */
    fun addCustomSticker(glyph: String, @Suppress("UNUSED_PARAMETER") isPremium: Boolean = true): Boolean {
        val clean = glyph.trim()
        if (clean.isBlank()) return false
        updateAndPersist { cur ->
            cur.copy(customStickers = listOf(clean) + cur.customStickers.filterNot { it == clean })
        }
        return true
    }

    fun deleteCustomSticker(glyph: String) {
        updateAndPersist { cur ->
            val remaining = cur.customStickers.filterNot { it == glyph }
            cur.copy(customStickers = remaining.ifEmpty { defaultCustomStickers() })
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

        val palettesJson = JSONArray().apply {
            s.savedPalettes.forEach { pal ->
                put(
                    JSONObject().apply {
                        put("id", pal.id)
                        put("name", pal.name)
                        put("colors", JSONArray(pal.colorsArgb))
                    }
                )
            }
        }.toString()

        val stickersJson = JSONArray(s.customStickers).toString()

        val customThemeJson = JSONObject().apply {
            put("enabled", s.customTheme.enabled)
            put("name", s.customTheme.name)
            put("primaryArgb", s.customTheme.primaryArgb)
            put("backgroundArgb", s.customTheme.backgroundArgb)
            put("surfaceArgb", s.customTheme.surfaceArgb)
            put("isDark", s.customTheme.isDark)
        }.toString()

        val flagsJson = JSONObject().apply {
            put("strokeSmoothingEnabled", s.featureFlags.strokeSmoothingEnabled)
            put("pressureSensitivityEnabled", s.featureFlags.pressureSensitivityEnabled)
            put("autoShapeRecognitionEnabled", s.featureFlags.autoShapeRecognitionEnabled)
            put("gradientInkEnabled", s.featureFlags.gradientInkEnabled)
            put("penBoxToolbarEnabled", s.featureFlags.penBoxToolbarEnabled)
            put("offlineAiAssistantEnabled", s.featureFlags.offlineAiAssistantEnabled)
            put("autoVersionHistoryEnabled", s.featureFlags.autoVersionHistoryEnabled)
        }.toString()

        val stylusMenuCsv = s.stylusQuickMenuActions.joinToString(",") { it.name }
        val stylusColorsJson = JSONArray(s.stylusQuickMenuColors).toString()
        val enabledModulesCsv = s.enabledHomeModules.joinToString(",") { it.name }

        isWritingSelf = true
        try {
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
                .putFloat(KEY_TOOLBAR_OPACITY, s.toolbarOpacity)
                .putBoolean(KEY_TOOLBAR_AUTOFADE, s.smartAutoFadeToolbar)
                .putBoolean(KEY_TOOLBAR_SHRINK2, s.shrinkToolbarToTwoTools)
                .putBoolean(KEY_CLEAR_ON_HAND, s.clearOnSwitchToHand)
                .putString(KEY_MASCOT, s.selectedMascot.name)
                .putBoolean(KEY_SHOW_MASCOT, s.showMascotBubble)
                .putBoolean(KEY_AUTOCORRECT_HW, s.autoCorrectHandwriting)
                .putString(KEY_HW_LANG_TAG, s.handwritingLanguageTag)
                .putString(KEY_CUSTOM_THEME, customThemeJson)
                .putString(KEY_MY_PENS, pensJson)
                .putString(KEY_SAVED_PALETTES, palettesJson)
                .putString(KEY_CUSTOM_STICKERS, stickersJson)
                .putInt(KEY_SCHEMA_VERSION, s.schemaVersion)
                .putBoolean(KEY_PEN_BOX_ENABLED, s.penBoxLayoutEnabled)
                .putString(KEY_FEATURE_FLAGS, flagsJson)
                .putString(KEY_STYLUS_MENU_ACTIONS, stylusMenuCsv)
                .putString(KEY_STYLUS_MENU_COLORS, stylusColorsJson)
                .putString(KEY_ENABLED_HOME_MODULES, enabledModulesCsv)
                .putInt(KEY_OVERLAY_PAPER_COLOR, s.overlayPaperColorArgb)
                .putFloat(KEY_OVERLAY_PAPER_ALPHA, s.overlayPaperAlpha)
                .putString(KEY_FLOATING_BUTTON_STYLE, s.floatingButtonStyle.name)
                .putInt(KEY_FLOATING_BUTTON_SIZE_DP, s.floatingButtonSizeDp)
                .putFloat(KEY_FLOATING_BUTTON_OPACITY, s.floatingButtonOpacity)
                .putInt(KEY_FLOATING_BUTTON_ACCENT, s.floatingButtonAccentArgb)
                .putBoolean(KEY_FLOATING_BUTTON_LABEL, s.floatingButtonShowLabel)
                .putBoolean(KEY_FLOATING_BUTTON_EDGE_SNAP, s.floatingButtonEdgeSnap)
                .putBoolean(KEY_FLOATING_BUTTON_DBL_TAP, s.floatingButtonDoubleTapToggle)
                .putString(KEY_WORKSPACE_PROFILE, s.workspaceProfile.name)
                .putFloat(KEY_STROKE_STABILIZER, s.strokeStabilizerAmount)
                .putFloat(KEY_PRESSURE_CURVE, s.pressureCurveIntensity)
                .putString(KEY_DEFAULT_PEN_STYLE, s.defaultPenStyle.name)
                .putInt(KEY_DEFAULT_PEN_COLOR, s.defaultPenColorArgb)
                .putFloat(KEY_DEFAULT_PEN_THICKNESS, s.defaultPenThickness)
                .putString(KEY_DEFAULT_PAPER_TEMPLATE, s.defaultPaperTemplate.name)
                .putBoolean(KEY_AUTOSAVE_ENABLED, s.autosaveEnabled)
                .putFloat(KEY_EXPORT_SCALE, s.exportScaleMultiplier)
                .putString(KEY_EXPORT_FORMAT, s.exportDefaultFormat)
                .putBoolean(KEY_DASHBOARD_GRID_VIEW, s.dashboardGridView)
                .apply()
        } finally {
            isWritingSelf = false
        }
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
            ?.ifEmpty { null }
            ?: defaultToolbarOrder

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

        val rawPalettes = prefs.getString(KEY_SAVED_PALETTES, null)
        val parsedPalettes = if (!rawPalettes.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawPalettes)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.getJSONObject(idx)
                    val colsArr = obj.optJSONArray("colors")
                    val cols = if (colsArr != null) {
                        (0 until colsArr.length()).map { colsArr.optInt(it) }
                    } else emptyList()
                    SavedColorPalette(
                        id = obj.optString("id", "pal_$idx"),
                        name = obj.optString("name", "Palette ${idx + 1}"),
                        colorsArgb = cols
                    )
                }
            }.getOrNull()?.ifEmpty { null }
        } else null

        val rawStickers = prefs.getString(KEY_CUSTOM_STICKERS, null)
        val parsedStickers = if (!rawStickers.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawStickers)
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            }.getOrNull()?.ifEmpty { null }
        } else null

        val rawCustomTheme = prefs.getString(KEY_CUSTOM_THEME, null)
        val parsedCustomTheme = if (!rawCustomTheme.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(rawCustomTheme)
                CustomThemeConfig(
                    enabled = obj.optBoolean("enabled", false),
                    name = obj.optString("name", "Custom Teal"),
                    primaryArgb = obj.optInt("primaryArgb", 0xFF0B6E7A.toInt()),
                    backgroundArgb = obj.optInt("backgroundArgb", 0xFFEBF4FB.toInt()),
                    surfaceArgb = obj.optInt("surfaceArgb", 0xFFFFFFFF.toInt()),
                    isDark = obj.optBoolean("isDark", false)
                )
            }.getOrNull() ?: CustomThemeConfig()
        } else CustomThemeConfig()

        val rawFlags = prefs.getString(KEY_FEATURE_FLAGS, null)
        val parsedFlags = if (!rawFlags.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(rawFlags)
                FeatureFlags(
                    strokeSmoothingEnabled = obj.optBoolean("strokeSmoothingEnabled", true),
                    pressureSensitivityEnabled = obj.optBoolean("pressureSensitivityEnabled", true),
                    autoShapeRecognitionEnabled = obj.optBoolean("autoShapeRecognitionEnabled", true),
                    gradientInkEnabled = obj.optBoolean("gradientInkEnabled", true),
                    penBoxToolbarEnabled = obj.optBoolean("penBoxToolbarEnabled", true),
                    offlineAiAssistantEnabled = obj.optBoolean("offlineAiAssistantEnabled", true),
                    autoVersionHistoryEnabled = obj.optBoolean("autoVersionHistoryEnabled", true),
                )
            }.getOrNull() ?: FeatureFlags()
        } else FeatureFlags()

        val rawStylusMenu = prefs.getString(KEY_STYLUS_MENU_ACTIONS, null)
        val parsedStylusMenu = rawStylusMenu?.split(",")
            ?.mapNotNull { token -> runCatching { StylusQuickMenuAction.valueOf(token) }.getOrNull() }
            ?.distinct()
            ?.ifEmpty { null }
            ?: defaultStylusQuickMenuActions

        val rawStylusColors = prefs.getString(KEY_STYLUS_MENU_COLORS, null)
        val parsedStylusColors = if (!rawStylusColors.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawStylusColors)
                (0 until arr.length()).map { arr.optInt(it) }
            }.getOrNull()?.take(12)?.ifEmpty { null }
        } else null

        val rawEnabledModules = prefs.getString(KEY_ENABLED_HOME_MODULES, null)
        val parsedEnabledModules = rawEnabledModules?.split(",")
            ?.mapNotNull { token -> runCatching { HomeWorkspaceModule.valueOf(token) }.getOrNull() }
            ?.distinct()
            ?.ifEmpty { null }
            ?: defaultEnabledHomeModules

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
            toolbarOpacity = prefs.getFloat(KEY_TOOLBAR_OPACITY, 0.78f).coerceIn(0.32f, 0.98f),
            smartAutoFadeToolbar = prefs.getBoolean(KEY_TOOLBAR_AUTOFADE, true),
            shrinkToolbarToTwoTools = prefs.getBoolean(KEY_TOOLBAR_SHRINK2, false),
            clearOnSwitchToHand = prefs.getBoolean(KEY_CLEAR_ON_HAND, false),
            selectedMascot = mascot,
            showMascotBubble = prefs.getBoolean(KEY_SHOW_MASCOT, true),
            autoCorrectHandwriting = prefs.getBoolean(KEY_AUTOCORRECT_HW, false),
            handwritingLanguageTag = prefs.getString(KEY_HW_LANG_TAG, HandwritingLanguageOption.AUTO.tag)
                ?: HandwritingLanguageOption.AUTO.tag,
            customTheme = parsedCustomTheme,
            myPens = parsedPens ?: defaultPenPresets(),
            savedPalettes = parsedPalettes ?: defaultColorPalettes(),
            customStickers = parsedStickers ?: defaultCustomStickers(),
            schemaVersion = prefs.getInt(KEY_SCHEMA_VERSION, 4),
            penBoxLayoutEnabled = prefs.getBoolean(KEY_PEN_BOX_ENABLED, true),
            featureFlags = parsedFlags,
            stylusQuickMenuActions = parsedStylusMenu,
            stylusQuickMenuColors = parsedStylusColors ?: defaultStylusQuickMenuColors,
            enabledHomeModules = parsedEnabledModules,
            overlayPaperColorArgb = prefs.getInt(KEY_OVERLAY_PAPER_COLOR, 0xFFFAF8F2.toInt()),
            overlayPaperAlpha = prefs.getFloat(KEY_OVERLAY_PAPER_ALPHA, 0.92f).coerceIn(0.45f, 1.0f),
            floatingButtonStyle = prefs.getString(KEY_FLOATING_BUTTON_STYLE, FloatingButtonStyle.SPLIT_CAPSULE.name)
                ?.let { runCatching { FloatingButtonStyle.valueOf(it) }.getOrNull() }
                ?: FloatingButtonStyle.SPLIT_CAPSULE,
            floatingButtonSizeDp = prefs.getInt(KEY_FLOATING_BUTTON_SIZE_DP, 54).coerceIn(44, 78),
            floatingButtonOpacity = prefs.getFloat(KEY_FLOATING_BUTTON_OPACITY, 0.90f).coerceIn(0.35f, 1.0f),
            floatingButtonAccentArgb = prefs.getInt(KEY_FLOATING_BUTTON_ACCENT, 0xFF6D5BD0.toInt()),
            floatingButtonShowLabel = prefs.getBoolean(KEY_FLOATING_BUTTON_LABEL, true),
            floatingButtonEdgeSnap = prefs.getBoolean(KEY_FLOATING_BUTTON_EDGE_SNAP, true),
            floatingButtonDoubleTapToggle = prefs.getBoolean(KEY_FLOATING_BUTTON_DBL_TAP, true),
            workspaceProfile = prefs.getString(
                KEY_WORKSPACE_PROFILE,
                com.example.model.WorkspaceProfile.FULL_STUDIO.name
            )?.let {
                runCatching { com.example.model.WorkspaceProfile.valueOf(it) }.getOrNull()
            } ?: com.example.model.WorkspaceProfile.FULL_STUDIO,
            strokeStabilizerAmount = prefs.getFloat(KEY_STROKE_STABILIZER, 0.45f).coerceIn(0f, 1f),
            pressureCurveIntensity = prefs.getFloat(KEY_PRESSURE_CURVE, 1.0f).coerceIn(0.4f, 1.8f),
            defaultPenStyle = prefs.getString(KEY_DEFAULT_PEN_STYLE, PenStyle.NORMAL.name)
                ?.let { runCatching { PenStyle.valueOf(it) }.getOrNull() } ?: PenStyle.NORMAL,
            defaultPenColorArgb = prefs.getInt(KEY_DEFAULT_PEN_COLOR, 0xFF1D1C22.toInt()),
            defaultPenThickness = prefs.getFloat(KEY_DEFAULT_PEN_THICKNESS, 6f).coerceIn(1f, 36f),
            defaultPaperTemplate = prefs.getString(KEY_DEFAULT_PAPER_TEMPLATE, CanvasStyle.RULED.name)
                ?.let { runCatching { CanvasStyle.valueOf(it) }.getOrNull() } ?: CanvasStyle.RULED,
            autosaveEnabled = prefs.getBoolean(KEY_AUTOSAVE_ENABLED, true),
            exportScaleMultiplier = prefs.getFloat(KEY_EXPORT_SCALE, 2.0f).coerceIn(1f, 3f),
            exportDefaultFormat = prefs.getString(KEY_EXPORT_FORMAT, "PNG") ?: "PNG",
            dashboardGridView = prefs.getBoolean(KEY_DASHBOARD_GRID_VIEW, true),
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
        private const val KEY_TOOLBAR_OPACITY = "toolbar_opacity"
        private const val KEY_TOOLBAR_AUTOFADE = "toolbar_autofade"
        private const val KEY_TOOLBAR_SHRINK2 = "toolbar_shrink2"
        private const val KEY_CLEAR_ON_HAND = "clear_on_hand"
        private const val KEY_MASCOT = "selected_mascot"
        private const val KEY_SHOW_MASCOT = "show_mascot_bubble"
        private const val KEY_AUTOCORRECT_HW = "autocorrect_hw"
        private const val KEY_HW_LANG_TAG = "hw_lang_tag"
        private const val KEY_CUSTOM_THEME = "custom_theme_json"
        private const val KEY_MY_PENS = "my_pens_json"
        private const val KEY_SAVED_PALETTES = "saved_palettes_json"
        private const val KEY_CUSTOM_STICKERS = "custom_stickers_json"
        private const val KEY_SCHEMA_VERSION = "schema_version"
        private const val KEY_PEN_BOX_ENABLED = "pen_box_layout_enabled"
        private const val KEY_FEATURE_FLAGS = "feature_flags_json"
        private const val KEY_STYLUS_MENU_ACTIONS = "stylus_menu_actions"
        private const val KEY_STYLUS_MENU_COLORS = "stylus_menu_colors"
        private const val KEY_ENABLED_HOME_MODULES = "enabled_home_modules"
        private const val KEY_OVERLAY_PAPER_COLOR = "overlay_paper_color"
        private const val KEY_OVERLAY_PAPER_ALPHA = "overlay_paper_alpha"
        private const val KEY_FLOATING_BUTTON_STYLE = "floating_button_style"
        private const val KEY_FLOATING_BUTTON_SIZE_DP = "floating_button_size_dp"
        private const val KEY_FLOATING_BUTTON_OPACITY = "floating_button_opacity"
        private const val KEY_FLOATING_BUTTON_ACCENT = "floating_button_accent"
        private const val KEY_FLOATING_BUTTON_LABEL = "floating_button_label"
        private const val KEY_FLOATING_BUTTON_EDGE_SNAP = "floating_button_edge_snap"
        private const val KEY_FLOATING_BUTTON_DBL_TAP = "floating_button_dbl_tap"
        private const val KEY_WORKSPACE_PROFILE = "workspace_profile"
        private const val KEY_STROKE_STABILIZER = "stroke_stabilizer_amount"
        private const val KEY_PRESSURE_CURVE = "pressure_curve_intensity"
        private const val KEY_DEFAULT_PEN_STYLE = "default_pen_style"
        private const val KEY_DEFAULT_PEN_COLOR = "default_pen_color"
        private const val KEY_DEFAULT_PEN_THICKNESS = "default_pen_thickness"
        private const val KEY_DEFAULT_PAPER_TEMPLATE = "default_paper_template"
        private const val KEY_AUTOSAVE_ENABLED = "autosave_enabled"
        private const val KEY_EXPORT_SCALE = "export_scale_multiplier"
        private const val KEY_EXPORT_FORMAT = "export_default_format"
        private const val KEY_DASHBOARD_GRID_VIEW = "dashboard_grid_view"
    }
}
