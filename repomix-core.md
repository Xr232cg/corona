This file is a merged representation of a subset of the codebase, containing specifically included files and files not matching ignore patterns, combined into a single document by Repomix.
The content has been processed where empty lines have been removed.

# File Summary

## Purpose
This file contains a packed representation of a subset of the repository's contents that is considered the most important context.
It is designed to be easily consumable by AI systems for analysis, code review,
or other automated processes.

## File Format
The content is organized as follows:
1. This summary section
2. Repository information
3. Directory structure
4. Repository files (if enabled)
5. Multiple file entries, each consisting of:
  a. A header with the file path (## File: path/to/file)
  b. The full contents of the file in a code block

## Usage Guidelines
- This file should be treated as read-only. Any changes should be made to the
  original repository files, not this packed version.
- When processing this file, use the file path to distinguish
  between different files in the repository.
- Be aware that this file may contain sensitive information. Handle it with
  the same level of security as you would the original repository.

## Notes
- Some files may have been excluded based on .gitignore rules and Repomix's configuration
- Binary files are not included in this packed representation. Please refer to the Repository Structure section for a complete list of file paths, including binary files
- Only files matching these patterns are included: app/src/main/java/**/*.kt, app/src/main/AndroidManifest.xml, app/build.gradle.kts, docs/STATUS.md
- Files matching these patterns are excluded: **/build/**, repomix-output*.md, local.properties
- Files matching patterns in .gitignore are excluded
- Files matching default ignore patterns are excluded
- Empty lines have been removed from all files
- Files are sorted by Git change count (files with more changes are at the bottom)

# Directory Structure
```
app/
  src/
    main/
      java/
        com/
          xr232cg/
            corona/
              core/
                bus/
                  CoronaEventBus.kt
                data/
                  IslandConfigStore.kt
                  PieConfigStore.kt
                i18n/
                  CoronaLocale.kt
                model/
                  IslandActivity.kt
                  PieModels.kt
              island/
                ActivityParser.kt
                DynamicIslandView.kt
                EdgeLightingView.kt
                EnergyRingView.kt
                IslandEffectViews.kt
                MediaWaveSeekBar.kt
                MiniMediaStatusView.kt
                ReplyHandler.kt
              pie/
                ActionRegistry.kt
                EdgeHandleView.kt
                PieMenuView.kt
              services/
                OutputSwitcherActivity.kt
                PiePauseTileService.kt
                ShizukuBridge.kt
                SystemEventReceiver.kt
                UnifiedAccessibilityService.kt
                UnifiedMediaMonitor.kt
                UnifiedNotificationListener.kt
              ui/
                pie/
                  PieMenusEditor.kt
                  PieOuterRingEditor.kt
                  PieTab.kt
                  PieWheelEditor.kt
                AppearanceTab.kt
                Components.kt
                FeaturesTab.kt
                OverviewTab.kt
              MainActivity.kt
      AndroidManifest.xml
  build.gradle.kts
docs/
  STATUS.md
```

# Files

## File: app/src/main/java/com/xr232cg/corona/core/data/PieConfigStore.kt
```kotlin
package com.xr232cg.corona.core.data
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xr232cg.corona.core.model.Layer1ExpandBehavior
import com.xr232cg.corona.core.model.MenuTriggerMode
import com.xr232cg.corona.core.model.OuterSliderItem
import com.xr232cg.corona.core.model.OuterSliderType
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieGlobalSettings
import com.xr232cg.corona.core.model.PieImeMode
import com.xr232cg.corona.core.model.PieSlotItem
import com.xr232cg.corona.core.model.PieSlotType
import com.xr232cg.corona.core.model.PieSubMenu
import com.xr232cg.corona.core.model.SliderVisibilityMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
private val Context.pieDataStore by preferencesDataStore(name = "corona_pie_settings")
class PieConfigStore(private val context: Context) {
    private object Keys {
        val PIE_CONFIG_JSON = stringPreferencesKey("pie_config_json")
    }
    val configFlow: Flow<PieConfig> = context.pieDataStore.data.map { prefs ->
        val raw = prefs[Keys.PIE_CONFIG_JSON]
        if (raw.isNullOrBlank()) PieConfig.default() else decodeSafe(raw)
    }
    suspend fun update(transform: (PieConfig) -> PieConfig) {
        context.pieDataStore.edit { prefs ->
            val current = prefs[Keys.PIE_CONFIG_JSON]?.takeIf { it.isNotBlank() }?.let(::decodeSafe)
                ?: PieConfig.default()
            val updated = sanitize(transform(current))
            prefs[Keys.PIE_CONFIG_JSON] = encode(updated)
        }
    }
    suspend fun resetToDefault() {
        context.pieDataStore.edit { prefs ->
            prefs[Keys.PIE_CONFIG_JSON] = encode(PieConfig.default())
        }
    }
    private fun sanitize(config: PieConfig): PieConfig {
        val g = config.global
        return config.copy(
            global = g.copy(
                handleWidthDp = g.handleWidthDp.coerceIn(8f, 28f),
                handleHeightDp = g.handleHeightDp.coerceIn(80f, 200f),
                handleOffsetYPercent = g.handleOffsetYPercent.coerceIn(0.15f, 0.85f),
                handleAlpha = g.handleAlpha.coerceIn(0f, 0.8f),
                wheelRadiusDp = g.wheelRadiusDp.coerceIn(90f, 148f),
                deadZoneRadiusDp = g.deadZoneRadiusDp.coerceIn(24f, 56f),
                menuDwellMs = g.menuDwellMs.coerceIn(100, 450),
                outerRingMaxVisible = g.outerRingMaxVisible.coerceIn(1, 3)
            )
        )
    }
    private fun encode(config: PieConfig): String {
        val root = JSONObject()
        val g = config.global
        val gObj = JSONObject().apply {
            put("pieEnabled", g.pieEnabled)
            put("leftHandleEnabled", g.leftHandleEnabled)
            put("rightHandleEnabled", g.rightHandleEnabled)
            put("independentSideWheels", g.independentSideWheels)
            put("handleWidthDp", g.handleWidthDp.toDouble())
            put("handleHeightDp", g.handleHeightDp.toDouble())
            put("handleOffsetYPercent", g.handleOffsetYPercent.toDouble())
            put("handleAlpha", g.handleAlpha.toDouble())
            put("wheelRadiusDp", g.wheelRadiusDp.toDouble())
            put("deadZoneRadiusDp", g.deadZoneRadiusDp.toDouble())
            put("hapticEnabled", g.hapticEnabled)
            put("imeMode", g.imeMode.name)
            put("layer1ExpandBehavior", g.layer1ExpandBehavior.name)
            put("menuTriggerMode", g.menuTriggerMode.name)
            put("menuDwellMs", g.menuDwellMs)
            put("outerRingEnabled", g.outerRingEnabled)
            put("outerRingMaxVisible", g.outerRingMaxVisible)
        }
        root.put("global", gObj)
        root.put("rightWheelSlots", encodeSlots(config.rightWheelSlots))
        root.put("leftWheelSlots", encodeSlots(config.leftWheelSlots))
        val menusArr = JSONArray()
        config.menus.forEach { menu ->
            menusArr.put(
                JSONObject().apply {
                    put("id", menu.id)
                    put("name", menu.name)
                    put("iconKey", menu.iconKey)
                    put("enabled", menu.enabled)
                    put("items", encodeSlots(menu.items))
                }
            )
        }
        root.put("menus", menusArr)
        val slidersArr = JSONArray()
        config.outerSliders.forEach { s ->
            slidersArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("type", s.type.name)
                    put("enabled", s.enabled)
                    put("visibilityMode", s.visibilityMode.name)
                }
            )
        }
        root.put("outerSliders", slidersArr)
        return root.toString()
    }
    private fun encodeSlots(slots: List<PieSlotItem>): JSONArray {
        val arr = JSONArray()
        slots.forEach { slot ->
            arr.put(
                JSONObject().apply {
                    put("id", slot.id)
                    put("enabled", slot.enabled)
                    put("type", slot.type.name)
                    put("targetId", slot.targetId)
                    put("customLabel", slot.customLabel)
                }
            )
        }
        return arr
    }
    private fun decodeSafe(raw: String): PieConfig {
        val fallback = PieConfig.default()
        return runCatching {
            val root = JSONObject(raw)
            val gObj = root.optJSONObject("global")
            val fg = fallback.global
            val global = if (gObj != null) {
                PieGlobalSettings(
                    pieEnabled = gObj.optBoolean("pieEnabled", fg.pieEnabled),
                    leftHandleEnabled = gObj.optBoolean("leftHandleEnabled", fg.leftHandleEnabled),
                    rightHandleEnabled = gObj.optBoolean("rightHandleEnabled", fg.rightHandleEnabled),
                    independentSideWheels = gObj.optBoolean("independentSideWheels", fg.independentSideWheels),
                    handleWidthDp = gObj.optDouble("handleWidthDp", fg.handleWidthDp.toDouble()).toFloat().coerceIn(8f, 28f),
                    handleHeightDp = gObj.optDouble("handleHeightDp", fg.handleHeightDp.toDouble()).toFloat().coerceIn(80f, 200f),
                    handleOffsetYPercent = gObj.optDouble("handleOffsetYPercent", fg.handleOffsetYPercent.toDouble()).toFloat().coerceIn(0.15f, 0.85f),
                    handleAlpha = gObj.optDouble("handleAlpha", fg.handleAlpha.toDouble()).toFloat().coerceIn(0f, 0.8f),
                    wheelRadiusDp = gObj.optDouble("wheelRadiusDp", fg.wheelRadiusDp.toDouble()).toFloat().coerceIn(90f, 148f),
                    deadZoneRadiusDp = gObj.optDouble("deadZoneRadiusDp", fg.deadZoneRadiusDp.toDouble()).toFloat().coerceIn(24f, 56f),
                    hapticEnabled = gObj.optBoolean("hapticEnabled", fg.hapticEnabled),
                    imeMode = enumOrDefault(gObj.optString("imeMode"), fg.imeMode),
                    layer1ExpandBehavior = enumOrDefault(gObj.optString("layer1ExpandBehavior"), fg.layer1ExpandBehavior),
                    menuTriggerMode = enumOrDefault(gObj.optString("menuTriggerMode"), fg.menuTriggerMode),
                    menuDwellMs = gObj.optInt("menuDwellMs", fg.menuDwellMs).coerceIn(100, 450),
                    outerRingEnabled = gObj.optBoolean("outerRingEnabled", fg.outerRingEnabled),
                    outerRingMaxVisible = gObj.optInt("outerRingMaxVisible", fg.outerRingMaxVisible).coerceIn(1, 3)
                )
            } else fg
            val rightSlots = root.optJSONArray("rightWheelSlots")?.let(::decodeSlots) ?: fallback.rightWheelSlots
            val leftSlots = root.optJSONArray("leftWheelSlots")?.let(::decodeSlots) ?: fallback.leftWheelSlots
            val menusArr = root.optJSONArray("menus")
            val menus = if (menusArr != null) {
                buildList {
                    for (i in 0 until menusArr.length()) {
                        val obj = menusArr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        add(
                            PieSubMenu(
                                id = id,
                                name = obj.optString("name", id),
                                iconKey = obj.optString("iconKey", "GRID"),
                                enabled = obj.optBoolean("enabled", true),
                                items = obj.optJSONArray("items")?.let(::decodeSlots) ?: emptyList()
                            )
                        )
                    }
                }
            } else fallback.menus
            val slidersArr = root.optJSONArray("outerSliders")
            val sliders = if (slidersArr != null) {
                buildList {
                    for (i in 0 until slidersArr.length()) {
                        val obj = slidersArr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val type = enumOrNull<OuterSliderType>(obj.optString("type")) ?: continue
                        add(
                            OuterSliderItem(
                                id = id,
                                type = type,
                                enabled = obj.optBoolean("enabled", true),
                                visibilityMode = enumOrDefault(obj.optString("visibilityMode"), SliderVisibilityMode.ALWAYS)
                            )
                        )
                    }
                }
            } else fallback.outerSliders
            PieConfig(
                global = global,
                rightWheelSlots = rightSlots,
                leftWheelSlots = leftSlots,
                menus = menus,
                outerSliders = sliders.ifEmpty { fallback.outerSliders }
            )
        }.getOrDefault(fallback)
    }
    private fun decodeSlots(arr: JSONArray): List<PieSlotItem> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val targetId = obj.optString("targetId").takeIf { it.isNotBlank() } ?: continue
                add(
                    PieSlotItem(
                        id = id,
                        enabled = obj.optBoolean("enabled", true),
                        type = enumOrDefault(obj.optString("type"), PieSlotType.ACTION),
                        targetId = targetId,
                        customLabel = obj.optString("customLabel", "")
                    )
                )
            }
        }
    }
    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, default: T): T {
        return enumOrNull<T>(value) ?: default
    }
    private inline fun <reified T : Enum<T>> enumOrNull(value: String?): T? {
        if (value.isNullOrBlank()) return null
        return runCatching { enumValueOf<T>(value) }.getOrNull()
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/core/i18n/CoronaLocale.kt
```kotlin
package com.xr232cg.corona.core.i18n
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale
object CoronaLocale {
    const val MODE_SYSTEM = "SYSTEM"
    const val MODE_ZH_TW = "ZH_TW"
    const val MODE_EN = "EN"
    fun resolveLocale(appLanguage: String): Locale {
        return when (appLanguage) {
            MODE_ZH_TW -> Locale.TRADITIONAL_CHINESE
            MODE_EN -> Locale.ENGLISH
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    LocaleList.getDefault().get(0)
                } else {
                    Locale.getDefault()
                }
            }
        }
    }
    fun localizedContext(base: Context, appLanguage: String): Context {
        if (appLanguage == MODE_SYSTEM) return base
        val targetLocale = resolveLocale(appLanguage)
        val config = Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        return base.createConfigurationContext(config)
    }
    fun applyPerAppLocale(context: Context, appLanguage: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
        val targetList = when (appLanguage) {
            MODE_ZH_TW -> LocaleList.forLanguageTags("zh-TW")
            MODE_EN -> LocaleList.forLanguageTags("en")
            else -> LocaleList.getEmptyLocaleList()
        }
        runCatching {
            localeManager.applicationLocales = targetList
        }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/core/model/PieModels.kt
```kotlin
package com.xr232cg.corona.core.model
enum class PieSide { LEFT, RIGHT }
enum class PieImeMode { SHIFT_UP, HIDE, IGNORE }
enum class Layer1ExpandBehavior { DIM, HIDE }
enum class MenuTriggerMode { DWELL, RELEASE_TO_LOCK }
enum class PieSlotType { ACTION, MENU_REF }
enum class PieActionId {
    BACK,
    HOME,
    RECENTS,
    NOTIFICATIONS,
    QUICK_SETTINGS,
    LOCK_SCREEN,
    TAKE_SCREENSHOT,
    POWER_DIALOG,
    TORCH,
    MEDIA_PLAY_PAUSE,
    MEDIA_NEXT,
    MEDIA_PREV,
    VOLUME_UP,
    VOLUME_DOWN,
    SPLIT_SCREEN
}
enum class OuterSliderType {
    BRIGHTNESS,
    MEDIA_VOLUME,
    VOICE_CALL_VOLUME,
    RING_VOLUME,
    ALARM_VOLUME
}
enum class SliderVisibilityMode { ALWAYS, CONDITIONAL }
data class PieSlotItem(
    val id: String,
    val enabled: Boolean = true,
    val type: PieSlotType = PieSlotType.ACTION,
    val targetId: String,
    val customLabel: String = ""
)
data class PieSubMenu(
    val id: String,
    val name: String,
    val iconKey: String = "GRID",
    val enabled: Boolean = true,
    val items: List<PieSlotItem> = emptyList()
)
data class OuterSliderItem(
    val id: String,
    val type: OuterSliderType,
    val enabled: Boolean = true,
    val visibilityMode: SliderVisibilityMode = SliderVisibilityMode.ALWAYS
)
data class PieGlobalSettings(
    val pieEnabled: Boolean = false,
    val leftHandleEnabled: Boolean = false,
    val rightHandleEnabled: Boolean = true,
    val independentSideWheels: Boolean = false,
    val handleWidthDp: Float = 14f,
    val handleHeightDp: Float = 160f,
    val handleOffsetYPercent: Float = 0.62f,
    val handleAlpha: Float = 0.22f,
    val wheelRadiusDp: Float = 116f,
    val deadZoneRadiusDp: Float = 38f,
    val hapticEnabled: Boolean = true,
    val imeMode: PieImeMode = PieImeMode.SHIFT_UP,
    val layer1ExpandBehavior: Layer1ExpandBehavior = Layer1ExpandBehavior.DIM,
    val menuTriggerMode: MenuTriggerMode = MenuTriggerMode.DWELL,
    val menuDwellMs: Int = 200,
    val outerRingEnabled: Boolean = true,
    val outerRingMaxVisible: Int = 3
)
data class PieConfig(
    val global: PieGlobalSettings = PieGlobalSettings(),
    val rightWheelSlots: List<PieSlotItem> = emptyList(),
    val leftWheelSlots: List<PieSlotItem> = emptyList(),
    val menus: List<PieSubMenu> = emptyList(),
    val outerSliders: List<OuterSliderItem> = emptyList()
) {
    fun slotsForSide(side: PieSide): List<PieSlotItem> {
        return if (side == PieSide.LEFT && global.independentSideWheels) {
            leftWheelSlots
        } else {
            rightWheelSlots
        }
    }
    fun resolveVisibleSlots(side: PieSide): List<PieSlotItem> {
        return slotsForSide(side).filter { slot ->
            if (!slot.enabled) return@filter false
            when (slot.type) {
                PieSlotType.ACTION -> PieActionId.entries.any { it.name == slot.targetId }
                PieSlotType.MENU_REF -> {
                    val menu = menus.firstOrNull { it.id == slot.targetId }
                    menu != null && menu.enabled && menu.items.any { it.enabled }
                }
            }
        }
    }
    fun resolveVisibleMenuItems(menuId: String): List<PieSlotItem> {
        val menu = menus.firstOrNull { it.id == menuId && it.enabled } ?: return emptyList()
        return menu.items.filter { item ->
            item.enabled && item.type == PieSlotType.ACTION &&
                PieActionId.entries.any { it.name == item.targetId }
        }
    }
    companion object {
        const val DEFAULT_MENU_SYSTEM_ID = "menu_system"
        const val DEFAULT_MENU_MEDIA_ID = "menu_media"
        fun default(): PieConfig {
            val systemMenu = PieSubMenu(
                id = DEFAULT_MENU_SYSTEM_ID,
                name = "系統工具",
                iconKey = "GRID",
                enabled = true,
                items = listOf(
                    PieSlotItem("sys_shot", true, PieSlotType.ACTION, PieActionId.TAKE_SCREENSHOT.name),
                    PieSlotItem("sys_torch", true, PieSlotType.ACTION, PieActionId.TORCH.name),
                    PieSlotItem("sys_lock", true, PieSlotType.ACTION, PieActionId.LOCK_SCREEN.name),
                    PieSlotItem("sys_qs", true, PieSlotType.ACTION, PieActionId.QUICK_SETTINGS.name),
                    PieSlotItem("sys_split", true, PieSlotType.ACTION, PieActionId.SPLIT_SCREEN.name),
                    PieSlotItem("sys_power", true, PieSlotType.ACTION, PieActionId.POWER_DIALOG.name)
                )
            )
            val mediaMenu = PieSubMenu(
                id = DEFAULT_MENU_MEDIA_ID,
                name = "媒體控制",
                iconKey = "MEDIA",
                enabled = true,
                items = listOf(
                    PieSlotItem("med_pp", true, PieSlotType.ACTION, PieActionId.MEDIA_PLAY_PAUSE.name),
                    PieSlotItem("med_next", true, PieSlotType.ACTION, PieActionId.MEDIA_NEXT.name),
                    PieSlotItem("med_prev", true, PieSlotType.ACTION, PieActionId.MEDIA_PREV.name),
                    PieSlotItem("med_vol_up", true, PieSlotType.ACTION, PieActionId.VOLUME_UP.name),
                    PieSlotItem("med_vol_dn", true, PieSlotType.ACTION, PieActionId.VOLUME_DOWN.name)
                )
            )
            val defaultWheel = listOf(
                PieSlotItem("w_back", true, PieSlotType.ACTION, PieActionId.BACK.name),
                PieSlotItem("w_home", true, PieSlotType.ACTION, PieActionId.HOME.name),
                PieSlotItem("w_recents", true, PieSlotType.ACTION, PieActionId.RECENTS.name),
                PieSlotItem("w_notif", true, PieSlotType.ACTION, PieActionId.NOTIFICATIONS.name),
                PieSlotItem("w_menu_sys", true, PieSlotType.MENU_REF, DEFAULT_MENU_SYSTEM_ID)
            )
            val defaultSliders = listOf(
                OuterSliderItem("s_bright", OuterSliderType.BRIGHTNESS, true, SliderVisibilityMode.ALWAYS),
                OuterSliderItem("s_media", OuterSliderType.MEDIA_VOLUME, true, SliderVisibilityMode.ALWAYS),
                OuterSliderItem("s_call", OuterSliderType.VOICE_CALL_VOLUME, true, SliderVisibilityMode.ALWAYS),
                OuterSliderItem("s_ring", OuterSliderType.RING_VOLUME, false, SliderVisibilityMode.ALWAYS),
                OuterSliderItem("s_alarm", OuterSliderType.ALARM_VOLUME, false, SliderVisibilityMode.ALWAYS)
            )
            return PieConfig(
                global = PieGlobalSettings(),
                rightWheelSlots = defaultWheel,
                leftWheelSlots = defaultWheel.map { it.copy(id = "l_${it.id}") },
                menus = listOf(systemMenu, mediaMenu),
                outerSliders = defaultSliders
            )
        }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/island/EnergyRingView.kt
```kotlin
package com.xr232cg.corona.island
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.TypedValue
import android.view.View
import com.xr232cg.corona.core.bus.BatteryState
class EnergyRingView(context: Context) : View(context) {
    private var batteryState = BatteryState()
    private var thicknessPx = dpToPx(2.5f)
    private val arcRect = RectF()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#33FFFFFF")
        strokeWidth = thicknessPx
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#34C759")
        strokeWidth = thicknessPx
    }
    fun updateBatteryState(state: BatteryState) {
        if (batteryState == state) return
        batteryState = state
        ringPaint.color = resolveRingColor(state)
        invalidate()
    }
    fun updateThicknessDp(thicknessDp: Float) {
        val nextPx = dpToPx(thicknessDp.coerceIn(1f, 8f))
        if (thicknessPx != nextPx) {
            thicknessPx = nextPx
            trackPaint.strokeWidth = nextPx
            ringPaint.strokeWidth = nextPx
            updateArcRect(width, height)
            invalidate()
        }
    }
    private fun resolveRingColor(state: BatteryState): Int = when {
        state.isFastCharging -> Color.parseColor("#0A84FF")
        state.isCharging -> Color.parseColor("#30D158")
        state.levelPct <= 15 -> Color.parseColor("#FF453A")
        state.levelPct <= 30 -> Color.parseColor("#FF9F0A")
        else -> Color.parseColor("#34C759")
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateArcRect(w, h)
    }
    private fun updateArcRect(w: Int, h: Int) {
        val half = thicknessPx / 2f + dpToPx(0.5f)
        arcRect.set(half, half, (w - half).coerceAtLeast(half), (h - half).coerceAtLeast(half))
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        canvas.drawOval(arcRect, trackPaint)
        val sweep = (batteryState.levelPct.coerceIn(0, 100) / 100f) * 360f
        if (sweep > 0f) {
            canvas.drawArc(arcRect, -90f, sweep, false, ringPaint)
        }
    }
    private fun dpToPx(dp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)
}
```

## File: app/src/main/java/com/xr232cg/corona/island/MediaWaveSeekBar.kt
```kotlin
package com.xr232cg.corona.island
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.provider.Settings
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
class MediaWaveSeekBar(context: Context) : View(context) {
    interface OnSeekListener {
        fun onStartTracking(seekBar: MediaWaveSeekBar)
        fun onProgressChanged(seekBar: MediaWaveSeekBar, progress: Int, fromUser: Boolean)
        fun onStopTracking(seekBar: MediaWaveSeekBar, progress: Int)
    }
    companion object {
        const val STYLE_WAVE = "WAVE"
        const val STYLE_PILL = "PILL"
        private const val TWO_PI = (2.0 * PI).toFloat()
    }
    var onSeekListener: OnSeekListener? = null
    private var maxValue = 100
    private var progressValue = 0
    private var isPlayingState = false
    private var progressStyle = STYLE_WAVE
    private var accentColor = Color.WHITE
    private var isDragging = false
    private var wavePhase = 0f
    private var waveAmplitudeFraction = 0f
    private var thumbScale = 1f
    private var cachedAnimScale = 1f
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#47FFFFFF")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val wavePath = Path()
    private val wavePhaseAnimator = ValueAnimator.ofFloat(0f, TWO_PI).apply {
        duration = 1400L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            wavePhase = it.animatedValue as Float
            invalidate()
        }
    }
    private val ampAnimator = ValueAnimator().apply {
        duration = 260L
        addUpdateListener {
            waveAmplitudeFraction = it.animatedValue as Float
            invalidate()
        }
    }
    private val thumbAnimator = ValueAnimator().apply {
        duration = 160L
        addUpdateListener {
            thumbScale = it.animatedValue as Float
            invalidate()
        }
    }
    private val density = resources.displayMetrics.density
    private val waveStrokePx = 2.6f * density
    private val trackStrokePx = 2.6f * density
    private val pillStrokePx = 5.5f * density
    private val baseThumbRadiusPx = 5.2f * density
    private val baseGlowRadiusPx = 10.5f * density
    private val maxWaveAmpPx = 4.2f * density
    private val waveLengthPx = 22f * density
    private val horizontalInsetPx = 10f * density
    private val waveStepPx = 3f * density
    init {
        isClickable = true
        refreshAnimScale()
    }
    fun setMax(max: Int) {
        val safeMax = max.coerceAtLeast(1)
        if (maxValue != safeMax) {
            maxValue = safeMax
            if (progressValue > maxValue) progressValue = maxValue
            invalidate()
        }
    }
    fun getMax(): Int = maxValue
    fun setProgress(progress: Int) {
        val clamped = progress.coerceIn(0, maxValue)
        if (progressValue != clamped) {
            progressValue = clamped
            onSeekListener?.onProgressChanged(this, clamped, false)
            invalidate()
        }
    }
    fun getProgress(): Int = progressValue
    fun setAccentColor(color: Int) {
        if (accentColor != color) {
            accentColor = color
            activePaint.color = color
            glowPaint.color = color
            invalidate()
        }
    }
    fun setStyle(style: String) {
        val normalized = if (style == STYLE_PILL) STYLE_PILL else STYLE_WAVE
        if (progressStyle != normalized) {
            progressStyle = normalized
            syncAnimationState()
            invalidate()
        }
    }
    fun setPlaying(playing: Boolean) {
        if (isPlayingState != playing) {
            isPlayingState = playing
            refreshAnimScale()
            animateWaveAmplitude(if (playing && progressStyle == STYLE_WAVE) 1f else 0f)
            syncAnimationState()
            invalidate()
        }
    }
    private fun refreshAnimScale() {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }
    private fun animateWaveAmplitude(target: Float) {
        ampAnimator.cancel()
        if (cachedAnimScale <= 0f) {
            waveAmplitudeFraction = 0f
            return
        }
        ampAnimator.setFloatValues(waveAmplitudeFraction, target)
        ampAnimator.start()
    }
    private fun animateThumbScale(target: Float) {
        thumbAnimator.cancel()
        if (cachedAnimScale <= 0f) {
            thumbScale = target
            invalidate()
            return
        }
        thumbAnimator.setFloatValues(thumbScale, target)
        thumbAnimator.start()
    }
    private fun syncAnimationState() {
        refreshAnimScale()
        val shouldRunWave = isAttachedToWindow &&
            visibility == VISIBLE &&
            cachedAnimScale > 0f &&
            progressStyle == STYLE_WAVE &&
            isPlayingState
        if (shouldRunWave) {
            if (!wavePhaseAnimator.isStarted) {
                wavePhaseAnimator.start()
            }
            if (waveAmplitudeFraction < 0.01f && !ampAnimator.isRunning) {
                animateWaveAmplitude(1f)
            }
        } else {
            if (wavePhaseAnimator.isStarted) {
                wavePhaseAnimator.cancel()
            }
            if (cachedAnimScale <= 0f || progressStyle != STYLE_WAVE) {
                waveAmplitudeFraction = 0f
            }
        }
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimationState()
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        wavePhaseAnimator.cancel()
        ampAnimator.cancel()
        thumbAnimator.cancel()
    }
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncAnimationState()
    }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            160f,
            resources.displayMetrics
        ).toInt()
        val desiredH = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            26f,
            resources.displayMetrics
        ).toInt()
        setMeasuredDimension(
            resolveSize(desiredW, widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec)
        )
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                isDragging = true
                refreshAnimScale()
                animateThumbScale(1.38f)
                onSeekListener?.onStartTracking(this)
                updateProgressFromX(event.x)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    updateProgressFromX(event.x)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDragging) {
                    updateProgressFromX(event.x)
                    isDragging = false
                    animateThumbScale(1f)
                    onSeekListener?.onStopTracking(this, progressValue)
                }
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
    private fun updateProgressFromX(x: Float) {
        val usableW = (width - horizontalInsetPx * 2f).coerceAtLeast(1f)
        val fraction = ((x - horizontalInsetPx) / usableW).coerceIn(0f, 1f)
        val next = (fraction * maxValue).toInt().coerceIn(0, maxValue)
        if (next != progressValue) {
            progressValue = next
            onSeekListener?.onProgressChanged(this, next, true)
            invalidate()
        }
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= horizontalInsetPx * 2f || h <= 0f) return
        val startX = horizontalInsetPx
        val endX = w - horizontalInsetPx
        val cy = h * 0.5f
        val fraction = if (maxValue > 0) progressValue.toFloat() / maxValue.toFloat() else 0f
        val thumbX = startX + (endX - startX) * fraction
        val isPill = progressStyle == STYLE_PILL
        val stroke = if (isPill) pillStrokePx else trackStrokePx
        // Unplayed track
        trackPaint.strokeWidth = stroke
        if (thumbX < endX) {
            canvas.drawLine(thumbX, cy, endX, cy, trackPaint)
        }
        // Played segment
        activePaint.color = accentColor
        if (isPill || waveAmplitudeFraction <= 0.02f || cachedAnimScale <= 0f) {
            activePaint.strokeWidth = if (isPill) pillStrokePx else waveStrokePx
            if (thumbX > startX) {
                canvas.drawLine(startX, cy, thumbX, cy, activePaint)
            }
        } else {
            activePaint.strokeWidth = waveStrokePx
            val amp = maxWaveAmpPx * waveAmplitudeFraction
            val k = TWO_PI / waveLengthPx
            wavePath.rewind()
            var x = startX
            wavePath.moveTo(x, cy + sin((x * k - wavePhase).toDouble()).toFloat() * amp)
            x += waveStepPx
            while (x < thumbX) {
                val distToEnd = min(thumbX - x, x - startX)
                val edgeTaper = if (distToEnd < 10f * density) (distToEnd / (10f * density)).coerceIn(0f, 1f) else 1f
                val y = cy + sin((x * k - wavePhase).toDouble()).toFloat() * amp * edgeTaper
                wavePath.lineTo(x, y)
                x += waveStepPx
            }
            wavePath.lineTo(thumbX, cy)
            canvas.drawPath(wavePath, activePaint)
        }
        // Soft glow halo around thumb dot
        val glowR = baseGlowRadiusPx * thumbScale
        glowPaint.color = accentColor
        glowPaint.alpha = if (isDragging) 115 else 72
        canvas.drawCircle(thumbX, cy, glowR, glowPaint)
        // Thumb dot
        val thumbR = (if (isPill) baseThumbRadiusPx * 1.15f else baseThumbRadiusPx) * thumbScale
        thumbPaint.color = Color.WHITE
        thumbPaint.alpha = 255
        canvas.drawCircle(thumbX, cy, thumbR, thumbPaint)
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/island/ReplyHandler.kt
```kotlin
package com.xr232cg.corona.island
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.xr232cg.corona.core.bus.NotificationReplyAction
object ReplyHandler {
    fun sendReply(
        context: Context,
        replyAction: NotificationReplyAction,
        replyText: String
    ): Boolean {
        if (replyText.isBlank()) return false
        return try {
            val intent = Intent()
            val results = Bundle().apply {
                putCharSequence(replyAction.remoteInput.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(arrayOf(replyAction.remoteInput), intent, results)
            replyAction.actionIntent.send(context, 0, intent)
            true
        } catch (_: PendingIntent.CanceledException) {
            false
        } catch (_: Exception) {
            false
        }
    }
    fun triggerMarkRead(markReadIntent: PendingIntent): Boolean {
        return try {
            markReadIntent.send()
            true
        } catch (_: PendingIntent.CanceledException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/pie/ActionRegistry.kt
```kotlin
package com.xr232cg.corona.pie
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.OuterSliderType
import com.xr232cg.corona.core.model.PieActionId
object ActionRegistry {
    private var torchEnabled = false
    private var torchCallbackRegistered = false
    private val mainHandler = Handler(Looper.getMainLooper())
    fun labelRes(action: PieActionId): Int = when (action) {
        PieActionId.BACK -> R.string.pie_action_back
        PieActionId.HOME -> R.string.pie_action_home
        PieActionId.RECENTS -> R.string.pie_action_recents
        PieActionId.NOTIFICATIONS -> R.string.pie_action_notifications
        PieActionId.QUICK_SETTINGS -> R.string.pie_action_quick_settings
        PieActionId.LOCK_SCREEN -> R.string.pie_action_lock_screen
        PieActionId.TAKE_SCREENSHOT -> R.string.pie_action_screenshot
        PieActionId.POWER_DIALOG -> R.string.pie_action_power_dialog
        PieActionId.TORCH -> R.string.pie_action_torch
        PieActionId.MEDIA_PLAY_PAUSE -> R.string.pie_action_media_play_pause
        PieActionId.MEDIA_NEXT -> R.string.pie_action_media_next
        PieActionId.MEDIA_PREV -> R.string.pie_action_media_prev
        PieActionId.VOLUME_UP -> R.string.pie_action_volume_up
        PieActionId.VOLUME_DOWN -> R.string.pie_action_volume_down
        PieActionId.SPLIT_SCREEN -> R.string.pie_action_split_screen
    }
    fun shortGlyph(action: PieActionId): String = when (action) {
        PieActionId.BACK -> "‹"
        PieActionId.HOME -> "○"
        PieActionId.RECENTS -> "▢"
        PieActionId.NOTIFICATIONS -> "▾"
        PieActionId.QUICK_SETTINGS -> "⊞"
        PieActionId.LOCK_SCREEN -> "🔒"
        PieActionId.TAKE_SCREENSHOT -> "⌸"
        PieActionId.POWER_DIALOG -> "⏻"
        PieActionId.TORCH -> "☀"
        PieActionId.MEDIA_PLAY_PAUSE -> "⏯"
        PieActionId.MEDIA_NEXT -> "⏭"
        PieActionId.MEDIA_PREV -> "⏮"
        PieActionId.VOLUME_UP -> "＋"
        PieActionId.VOLUME_DOWN -> "－"
        PieActionId.SPLIT_SCREEN -> "◫"
    }
    fun actionByName(name: String): PieActionId? =
        PieActionId.entries.firstOrNull { it.name == name }
    fun execute(
        service: AccessibilityService,
        action: PieActionId,
        hideOverlayBeforeAction: () -> Unit
    ) {
        when (action) {
            PieActionId.BACK -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            PieActionId.HOME -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            PieActionId.RECENTS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
            PieActionId.NOTIFICATIONS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            PieActionId.QUICK_SETTINGS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            PieActionId.POWER_DIALOG -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            PieActionId.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                }
            }
            PieActionId.TAKE_SCREENSHOT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    hideOverlayBeforeAction()
                    mainHandler.postDelayed({
                        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                    }, 120L)
                }
            }
            PieActionId.SPLIT_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                } else {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
                }
            }
            PieActionId.TORCH -> toggleTorch(service)
            PieActionId.MEDIA_PLAY_PAUSE -> {
                val delegate = CoronaEventBus.mediaControlDelegate
                if (delegate != null) delegate.togglePlayPause()
                else dispatchMediaKey(service, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
            PieActionId.MEDIA_NEXT -> {
                val delegate = CoronaEventBus.mediaControlDelegate
                if (delegate != null) delegate.skipToNext()
                else dispatchMediaKey(service, KeyEvent.KEYCODE_MEDIA_NEXT)
            }
            PieActionId.MEDIA_PREV -> {
                val delegate = CoronaEventBus.mediaControlDelegate
                if (delegate != null) delegate.skipToPrevious()
                else dispatchMediaKey(service, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
            PieActionId.VOLUME_UP -> adjustMusicVolume(service, AudioManager.ADJUST_RAISE)
            PieActionId.VOLUME_DOWN -> adjustMusicVolume(service, AudioManager.ADJUST_LOWER)
        }
    }
    private fun toggleTorch(context: Context) {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        ensureTorchCallback(cm)
        runCatching {
            val camId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: return
            val next = !torchEnabled
            cm.setTorchMode(camId, next)
            torchEnabled = next
        }
    }
    private fun ensureTorchCallback(cm: CameraManager) {
        if (torchCallbackRegistered) return
        runCatching {
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    torchEnabled = enabled
                }
            }, mainHandler)
            torchCallbackRegistered = true
        }
    }
    private fun dispatchMediaKey(context: Context, keyCode: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
    private fun adjustMusicVolume(context: Context, direction: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }
}
object OuterSliderController {
    private var lastBrightnessToastMs = 0L
    fun labelRes(type: OuterSliderType): Int = when (type) {
        OuterSliderType.BRIGHTNESS -> R.string.pie_slider_brightness
        OuterSliderType.MEDIA_VOLUME -> R.string.pie_slider_media_volume
        OuterSliderType.VOICE_CALL_VOLUME -> R.string.pie_slider_voice_call_volume
        OuterSliderType.RING_VOLUME -> R.string.pie_slider_ring_volume
        OuterSliderType.ALARM_VOLUME -> R.string.pie_slider_alarm_volume
    }
    fun shortGlyph(type: OuterSliderType): String = when (type) {
        OuterSliderType.BRIGHTNESS -> "☀"
        OuterSliderType.MEDIA_VOLUME -> "♪"
        OuterSliderType.VOICE_CALL_VOLUME -> "☎"
        OuterSliderType.RING_VOLUME -> "◔"
        OuterSliderType.ALARM_VOLUME -> "⏰"
    }
    fun isSliderConditionallyVisible(context: Context, type: OuterSliderType): Boolean {
        if (type != OuterSliderType.VOICE_CALL_VOLUME) return true
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val mode = am?.mode ?: AudioManager.MODE_NORMAL
        val inCallMode = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
        val hasCallActivity = CoronaEventBus.ongoingActivities.value.any { it.type == ActivityType.CALL }
        return inCallMode || hasCallActivity
    }
    fun readFraction(context: Context, type: OuterSliderType): Float {
        return when (type) {
            OuterSliderType.BRIGHTNESS -> {
                val raw = runCatching {
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                }.getOrDefault(128)
                ((raw - 1).coerceIn(0, 254) / 254f)
            }
            OuterSliderType.MEDIA_VOLUME -> readStreamFraction(context, AudioManager.STREAM_MUSIC)
            OuterSliderType.VOICE_CALL_VOLUME -> readStreamFraction(context, AudioManager.STREAM_VOICE_CALL)
            OuterSliderType.RING_VOLUME -> readStreamFraction(context, AudioManager.STREAM_RING)
            OuterSliderType.ALARM_VOLUME -> readStreamFraction(context, AudioManager.STREAM_ALARM)
        }
    }
    fun writeFraction(context: Context, type: OuterSliderType, fraction: Float): Int {
        val clamped = fraction.coerceIn(0f, 1f)
        when (type) {
            OuterSliderType.BRIGHTNESS -> {
                if (!Settings.System.canWrite(context)) {
                    val now = System.currentTimeMillis()
                    if (now - lastBrightnessToastMs > 2500L) {
                        lastBrightnessToastMs = now
                        Toast.makeText(
                            context,
                            context.getString(R.string.pie_write_settings_required),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return (readFraction(context, type) * 100f).toInt()
                }
                val target = (1 + (clamped * 254f).toInt()).coerceIn(1, 255)
                runCatching {
                    val cr = context.contentResolver
                    val curMode = Settings.System.getInt(
                        cr,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                    )
                    if (curMode != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) {
                        Settings.System.putInt(
                            cr,
                            Settings.System.SCREEN_BRIGHTNESS_MODE,
                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                        )
                    }
                    val prev = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, -1)
                    if (prev != target) {
                        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, target)
                    }
                }
                return ((target - 1) * 100f / 254f).toInt().coerceIn(0, 100)
            }
            OuterSliderType.MEDIA_VOLUME -> writeStreamFraction(context, AudioManager.STREAM_MUSIC, clamped)
            OuterSliderType.VOICE_CALL_VOLUME -> writeStreamFraction(context, AudioManager.STREAM_VOICE_CALL, clamped)
            OuterSliderType.RING_VOLUME -> writeStreamFraction(context, AudioManager.STREAM_RING, clamped)
            OuterSliderType.ALARM_VOLUME -> writeStreamFraction(context, AudioManager.STREAM_ALARM, clamped)
        }
        return (clamped * 100f).toInt().coerceIn(0, 100)
    }
    private fun readStreamFraction(context: Context, stream: Int): Float {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0f
        val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) am.getStreamMinVolume(stream) else 0
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(min + 1)
        val cur = am.getStreamVolume(stream).coerceIn(min, max)
        return (cur - min).toFloat() / (max - min).toFloat()
    }
    private fun writeStreamFraction(context: Context, stream: Int, fraction: Float) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) am.getStreamMinVolume(stream) else 0
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(min + 1)
        val target = (min + kotlin.math.round(fraction * (max - min))).toInt().coerceIn(min, max)
        val cur = am.getStreamVolume(stream)
        if (cur != target) {
            runCatching { am.setStreamVolume(stream, target, 0) }
        }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/pie/EdgeHandleView.kt
```kotlin
package com.xr232cg.corona.pie
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.view.MotionEvent
import android.view.View
import com.xr232cg.corona.core.model.PieSide
import kotlin.math.abs
class EdgeHandleView(
    context: Context,
    private val side: PieSide,
    private val onOpenPie: (side: PieSide, anchorRawY: Float) -> Unit,
    private val onPointerMove: (rawX: Float, rawY: Float) -> Unit,
    private val onPointerUp: (rawX: Float, rawY: Float, cancelled: Boolean) -> Unit
) : View(context) {
    private var handleAlpha = 0.22f
    private var downRawX = 0f
    private var downRawY = 0f
    private var pieOpened = false
    private val triggerDistPx = 14f * resources.displayMetrics.density
    private val barWidthPx = 4f * resources.displayMetrics.density
    private val barRadiusPx = 2f * resources.displayMetrics.density
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val barRect = RectF()
    private val exclusionRect = Rect()
    private val exclusionList = listOf(exclusionRect)
    fun setHandleAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(0f, 0.8f)
        if (handleAlpha != clamped) {
            handleAlpha = clamped
            invalidate()
        }
    }
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && width > 0 && height > 0) {
            exclusionRect.set(0, 0, width, height)
            systemGestureExclusionRects = exclusionList
        }
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                pieOpened = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!pieOpened) {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    val inward = if (side == PieSide.LEFT) dx > 0f else dx < 0f
                    if (inward && abs(dx) >= triggerDistPx && abs(dx) > abs(dy) * 1.1f) {
                        pieOpened = true
                        onOpenPie(side, downRawY)
                        onPointerMove(event.rawX, event.rawY)
                    }
                } else {
                    onPointerMove(event.rawX, event.rawY)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (pieOpened) {
                    pieOpened = false
                    onPointerUp(event.rawX, event.rawY, false)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (pieOpened) {
                    pieOpened = false
                    onPointerUp(event.rawX, event.rawY, true)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (handleAlpha <= 0.01f) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val barH = h * 0.56f
        val top = (h - barH) * 0.5f
        val inset = 2f * resources.displayMetrics.density
        val left = if (side == PieSide.LEFT) inset else w - inset - barWidthPx
        barRect.set(left, top, left + barWidthPx, top + barH)
        barPaint.alpha = (handleAlpha * 255f).toInt().coerceIn(0, 204)
        canvas.drawRoundRect(barRect, barRadiusPx, barRadiusPx, barPaint)
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/pie/PieMenuView.kt
```kotlin
package com.xr232cg.corona.pie
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.Layer1ExpandBehavior
import com.xr232cg.corona.core.model.MenuTriggerMode
import com.xr232cg.corona.core.model.OuterSliderItem
import com.xr232cg.corona.core.model.PieActionId
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieSide
import com.xr232cg.corona.core.model.PieSlotItem
import com.xr232cg.corona.core.model.PieSlotType
import com.xr232cg.corona.core.model.SliderVisibilityMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
class PieMenuView(
    context: Context,
    private val onExecuteAction: (PieActionId) -> Unit,
    private val onClosed: () -> Unit
) : View(context) {
    private enum class UiState {
        CLOSED,
        LAYER1_ACTIVE,
        LAYER2_MENU_OPEN,
        OUTER_SLIDER_LOCKED
    }
    private companion object {
        const val TOTAL_SWEEP_DEG = 164f
        const val SLIDER_GAP_DEG = 8f
        const val SLIDER_END_BUFFER_DEG = 3f
        const val SLIDER_LOCK_ANGLE_DEG = 4f
        const val SLIDER_LOCK_DWELL_MS = 80L
        const val SLOT_GAP_DEG = 2.2f
    }
    private val density = resources.displayMetrics.density
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.US)
    private var config = PieConfig.default()
    private var state = UiState.CLOSED
    private var activeSide = PieSide.RIGHT
    private var centerX = 0f
    private var centerY = 0f
    private var cachedAnimScale = 1f
    private var layer1Slots: List<PieSlotItem> = emptyList()
    private var layer2Items: List<PieSlotItem> = emptyList()
    private var activeMenuId: String? = null
    private var visibleSliders: List<OuterSliderItem> = emptyList()
    private val sliderFractions = FloatArray(3)
    private var hoveredLayer1Index = -1
    private var hoveredLayer2Index = -1
    private var hoveredSliderIndex = -1
    private var lockedSliderIndex = -1
    private var sliderEnterAngleDeg = 0f
    private var sliderEnterTimeMs = 0L
    private var dwellTargetIndex = -1
    private var dwellProgress = 0f
    private var dwellStartMs = 0L
    private var openProgress = 0f
    private var layer2Progress = 0f
    private var tooltipText = ""
    private var cachedTimeText = "12:00"
    private var lastTouchRawX = 0f
    private var lastTouchRawY = 0f
    private var clickModeLocked = false
    private val screenLoc = IntArray(2)
    private val arcRect = RectF()
    private val innerArcRect = RectF()
    private val tooltipRect = RectF()
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#88000000")
        style = Paint.Style.FILL
    }
    private val ringBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6141418")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val ringHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF2F6BFF")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val ringBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#33FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
    }
    private val sliderTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC1C1C22")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val sliderFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF0A84FF")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dwellArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF30D158")
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val centerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EE111115")
        style = Paint.Style.FILL
    }
    private val menuDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF64D2FF")
        style = Paint.Style.FILL
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 13f * density
        typeface = Typeface.DEFAULT_BOLD
    }
    private val tooltipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F00A0A0D")
        style = Paint.Style.FILL
    }
    private val tooltipBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#33FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val tooltipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 13f * density
        typeface = Typeface.DEFAULT_BOLD
    }
    private val openAnimator = ValueAnimator().apply {
        duration = 180L
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            openProgress = it.animatedValue as Float
            invalidate()
        }
    }
    private val layer2Animator = ValueAnimator().apply {
        duration = 170L
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            layer2Progress = it.animatedValue as Float
            invalidate()
        }
    }
    private val dwellTickRunnable = object : Runnable {
        override fun run() {
            if (dwellTargetIndex < 0 || state != UiState.LAYER1_ACTIVE) return
            val elapsed = SystemClock.uptimeMillis() - dwellStartMs
            val targetMs = config.global.menuDwellMs.coerceIn(100, 450).toFloat()
            dwellProgress = (elapsed / targetMs).coerceIn(0f, 1f)
            invalidate()
            if (dwellProgress >= 1f) {
                val slot = layer1Slots.getOrNull(dwellTargetIndex)
                dwellTargetIndex = -1
                dwellProgress = 0f
                if (slot != null && slot.type == PieSlotType.MENU_REF) {
                    openLayer2Menu(slot.targetId)
                }
            } else {
                mainHandler.postDelayed(this, 16L)
            }
        }
    }
    fun applyConfig(newConfig: PieConfig) {
        config = newConfig
        if (state != UiState.CLOSED) {
            refreshDataForCurrentSide()
            invalidate()
        }
    }
    fun isOpen(): Boolean = state != UiState.CLOSED
    fun open(side: PieSide, anchorRawY: Float) {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        activeSide = side
        clickModeLocked = false
        cancelDwell()
        hoveredLayer1Index = -1
        hoveredLayer2Index = -1
        hoveredSliderIndex = -1
        lockedSliderIndex = -1
        activeMenuId = null
        layer2Items = emptyList()
        layer2Progress = 0f
        tooltipText = ""
        cachedTimeText = timeFormat.format(Date())
        val w = if (width > 0) width else resources.displayMetrics.widthPixels
        val h = if (height > 0) height else resources.displayMetrics.heightPixels
        val maxR = wheelRadiusPx() + 78f * density
        centerX = if (side == PieSide.RIGHT) w.toFloat() else 0f
        centerY = anchorRawY.coerceIn(maxR, (h - maxR).coerceAtLeast(maxR))
        refreshDataForCurrentSide()
        state = UiState.LAYER1_ACTIVE
        visibility = VISIBLE
        openAnimator.cancel()
        if (cachedAnimScale <= 0f) {
            openProgress = 1f
            invalidate()
        } else {
            openProgress = 0f
            openAnimator.setFloatValues(0f, 1f)
            openAnimator.start()
        }
        vibrateTick()
    }
    fun closeImmediately() {
        cancelDwell()
        openAnimator.cancel()
        layer2Animator.cancel()
        state = UiState.CLOSED
        clickModeLocked = false
        hoveredLayer1Index = -1
        hoveredLayer2Index = -1
        hoveredSliderIndex = -1
        lockedSliderIndex = -1
        activeMenuId = null
        layer2Items = emptyList()
        openProgress = 0f
        layer2Progress = 0f
        tooltipText = ""
        visibility = GONE
        onClosed()
    }
    private fun refreshDataForCurrentSide() {
        layer1Slots = config.resolveVisibleSlots(activeSide)
        visibleSliders = if (config.global.outerRingEnabled) {
            config.outerSliders.filter { s ->
                s.enabled && (s.visibilityMode == SliderVisibilityMode.ALWAYS ||
                    OuterSliderController.isSliderConditionallyVisible(context, s.type))
            }.take(config.global.outerRingMaxVisible.coerceIn(1, 3))
        } else {
            emptyList()
        }
        for (i in visibleSliders.indices) {
            sliderFractions[i] = OuterSliderController.readFraction(context, visibleSliders[i].type)
        }
    }
    private fun openLayer2Menu(menuId: String) {
        val items = config.resolveVisibleMenuItems(menuId)
        if (items.isEmpty()) return
        activeMenuId = menuId
        layer2Items = items
        hoveredLayer2Index = -1
        state = UiState.LAYER2_MENU_OPEN
        vibrateTick()
        layer2Animator.cancel()
        if (cachedAnimScale <= 0f) {
            layer2Progress = 1f
            invalidate()
        } else {
            layer2Progress = 0f
            layer2Animator.setFloatValues(0f, 1f)
            layer2Animator.start()
        }
    }
    private fun closeLayer2Menu() {
        activeMenuId = null
        layer2Items = emptyList()
        hoveredLayer2Index = -1
        state = UiState.LAYER1_ACTIVE
        layer2Animator.cancel()
        if (cachedAnimScale <= 0f) {
            layer2Progress = 0f
            invalidate()
        } else {
            layer2Animator.setFloatValues(layer2Progress, 0f)
            layer2Animator.start()
        }
    }
    private fun cancelDwell() {
        dwellTargetIndex = -1
        dwellProgress = 0f
        mainHandler.removeCallbacks(dwellTickRunnable)
    }
    fun onExternalPointerMove(rawX: Float, rawY: Float) {
        if (state == UiState.CLOSED) return
        lastTouchRawX = rawX
        lastTouchRawY = rawY
        handlePointerPosition(rawX, rawY)
    }
    fun onExternalPointerUp(rawX: Float, rawY: Float, cancelled: Boolean) {
        if (state == UiState.CLOSED) return
        if (cancelled) {
            closeImmediately()
            return
        }
        handlePointerPosition(rawX, rawY)
        if (state == UiState.OUTER_SLIDER_LOCKED) {
            lockedSliderIndex = -1
            closeImmediately()
            return
        }
        if (state == UiState.LAYER2_MENU_OPEN) {
            val item = layer2Items.getOrNull(hoveredLayer2Index)
            if (item != null) {
                ActionRegistry.actionByName(item.targetId)?.let { onExecuteAction(it) }
            }
            closeImmediately()
            return
        }
        // LAYER1_ACTIVE
        val slot = layer1Slots.getOrNull(hoveredLayer1Index)
        if (slot == null) {
            closeImmediately()
            return
        }
        if (slot.type == PieSlotType.MENU_REF) {
            if (config.global.menuTriggerMode == MenuTriggerMode.RELEASE_TO_LOCK) {
                clickModeLocked = true
                openLayer2Menu(slot.targetId)
                return
            }
            closeImmediately()
            return
        }
        ActionRegistry.actionByName(slot.targetId)?.let { onExecuteAction(it) }
        closeImmediately()
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (state == UiState.CLOSED) return false
        if (!clickModeLocked) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                handlePointerPosition(event.rawX, event.rawY)
                return true
            }
            MotionEvent.ACTION_UP -> {
                handlePointerPosition(event.rawX, event.rawY)
                val dist = distanceFromCenter(event.rawX, event.rawY)
                if (state == UiState.LAYER2_MENU_OPEN) {
                    val item = layer2Items.getOrNull(hoveredLayer2Index)
                    if (item != null) {
                        ActionRegistry.actionByName(item.targetId)?.let { onExecuteAction(it) }
                        closeImmediately()
                        return true
                    }
                    if (dist > deadZoneRadiusPx() && dist < wheelRadiusPx()) {
                        closeLayer2Menu()
                        return true
                    }
                    closeImmediately()
                    return true
                }
                closeImmediately()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                closeImmediately()
                return true
            }
        }
        return true
    }
    private fun handlePointerPosition(rawX: Float, rawY: Float) {
        getLocationOnScreen(screenLoc)
        val localX = rawX - screenLoc[0]
        val localY = rawY - screenLoc[1]
        val dx = localX - centerX
        val dy = localY - centerY
        val dist = hypot(dx, dy)
        val angleDeg = normalizeAngleForSide(Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat())
        val deadR = deadZoneRadiusPx()
        val wheelR = wheelRadiusPx()
        val outerInnerR = wheelR + 8f * density
        val outerOuterR = wheelR + 50f * density
        val l2OuterR = wheelR + 78f * density
        // Locked slider ignores radius drift until finger lifts
        if (state == UiState.OUTER_SLIDER_LOCKED && lockedSliderIndex in visibleSliders.indices) {
            updateLockedSlider(lockedSliderIndex, angleDeg)
            return
        }
        // In dead zone
        if (dist <= deadR) {
            cancelDwell()
            hoveredLayer1Index = -1
            hoveredLayer2Index = -1
            hoveredSliderIndex = -1
            tooltipText = context.getString(R.string.pie_cancel)
            invalidate()
            return
        }
        // Layer 2 open handling
        if (state == UiState.LAYER2_MENU_OPEN) {
            if (dist < wheelR && !clickModeLocked) {
                closeLayer2Menu()
            } else if (dist in outerInnerR..l2OuterR && layer2Items.isNotEmpty()) {
                val idx = angleToIndex(angleDeg, layer2Items.size)
                if (idx != hoveredLayer2Index) {
                    hoveredLayer2Index = idx
                    vibrateTick()
                }
                tooltipText = resolveSlotLabel(layer2Items[idx])
                invalidate()
                return
            } else {
                hoveredLayer2Index = -1
                tooltipText = ""
                invalidate()
                return
            }
        }
        // In outer slider ring — immediately cancel any Layer 1 menu dwell!
        if (visibleSliders.isNotEmpty() && dist in outerInnerR..outerOuterR) {
            cancelDwell()
            hoveredLayer1Index = -1
            val sIdx = angleToSliderIndex(angleDeg, visibleSliders.size)
            if (sIdx in visibleSliders.indices) {
                val now = SystemClock.uptimeMillis()
                if (sIdx != hoveredSliderIndex) {
                    hoveredSliderIndex = sIdx
                    sliderEnterAngleDeg = angleDeg
                    sliderEnterTimeMs = now
                }
                val movedDeg = kotlin.math.abs(angleDeg - sliderEnterAngleDeg)
                val dwelledMs = now - sliderEnterTimeMs
                if (movedDeg >= SLIDER_LOCK_ANGLE_DEG || dwelledMs >= SLIDER_LOCK_DWELL_MS) {
                    state = UiState.OUTER_SLIDER_LOCKED
                    lockedSliderIndex = sIdx
                    vibrateTick()
                    updateLockedSlider(sIdx, angleDeg)
                    return
                }
                val slider = visibleSliders[sIdx]
                val pct = (sliderFractions[sIdx] * 100f).toInt().coerceIn(0, 100)
                tooltipText = "${context.getString(OuterSliderController.labelRes(slider.type))} $pct%"
            } else {
                hoveredSliderIndex = -1
                tooltipText = ""
            }
            invalidate()
            return
        }
        // In Layer 1 wheel
        hoveredSliderIndex = -1
        if (dist in deadR..wheelR && layer1Slots.isNotEmpty()) {
            val idx = angleToIndex(angleDeg, layer1Slots.size)
            if (idx != hoveredLayer1Index) {
                hoveredLayer1Index = idx
                vibrateTick()
                cancelDwell()
                val slot = layer1Slots[idx]
                if (slot.type == PieSlotType.MENU_REF &&
                    config.global.menuTriggerMode == MenuTriggerMode.DWELL &&
                    !clickModeLocked
                ) {
                    dwellTargetIndex = idx
                    dwellStartMs = SystemClock.uptimeMillis()
                    dwellProgress = 0f
                    mainHandler.postDelayed(dwellTickRunnable, 16L)
                }
            }
            tooltipText = resolveSlotLabel(layer1Slots[idx])
        } else {
            cancelDwell()
            hoveredLayer1Index = -1
            tooltipText = ""
        }
        invalidate()
    }
    private fun updateLockedSlider(index: Int, angleDeg: Float) {
        val count = visibleSliders.size
        if (index !in 0 until count) return
        val totalGap = SLIDER_GAP_DEG * (count - 1)
        val segSweep = ((TOTAL_SWEEP_DEG - totalGap) / count).coerceAtLeast(10f)
        val segStart = startAngleOffset() + index * (segSweep + SLIDER_GAP_DEG) + SLIDER_END_BUFFER_DEG
        val segEnd = segStart + (segSweep - SLIDER_END_BUFFER_DEG * 2f).coerceAtLeast(4f)
        val fraction = ((angleDeg - segStart) / (segEnd - segStart)).coerceIn(0f, 1f)
        // Right side top-to-bottom reads more naturally inverted so top = 100%
        val oriented = if (activeSide == PieSide.RIGHT) fraction else 1f - fraction
        sliderFractions[index] = oriented
        val slider = visibleSliders[index]
        val pct = OuterSliderController.writeFraction(context, slider.type, oriented)
        tooltipText = "${context.getString(OuterSliderController.labelRes(slider.type))} $pct%"
        invalidate()
    }
    private fun distanceFromCenter(rawX: Float, rawY: Float): Float {
        getLocationOnScreen(screenLoc)
        return hypot(rawX - screenLoc[0] - centerX, rawY - screenLoc[1] - centerY)
    }
    private fun startAngleOffset(): Float = -TOTAL_SWEEP_DEG * 0.5f
    private fun normalizeAngleForSide(rawDeg: Float): Float {
        return if (activeSide == PieSide.LEFT) {
            rawDeg
        } else {
            // Mirror around 180 deg so [-82, +82] represents top..bottom symmetrically
            var shifted = rawDeg - 180f
            while (shifted > 180f) shifted -= 360f
            while (shifted < -180f) shifted += 360f
            shifted
        }
    }
    private fun localToCanvasAngle(symDeg: Float): Float {
        return if (activeSide == PieSide.LEFT) symDeg else 180f + symDeg
    }
    private fun angleToIndex(symDeg: Float, count: Int): Int {
        val start = startAngleOffset()
        val frac = ((symDeg - start) / TOTAL_SWEEP_DEG).coerceIn(0f, 0.9999f)
        return (frac * count).toInt().coerceIn(0, count - 1)
    }
    private fun angleToSliderIndex(symDeg: Float, count: Int): Int {
        val totalGap = SLIDER_GAP_DEG * (count - 1)
        val segSweep = (TOTAL_SWEEP_DEG - totalGap) / count
        val start = startAngleOffset()
        for (i in 0 until count) {
            val s = start + i * (segSweep + SLIDER_GAP_DEG)
            val e = s + segSweep
            if (symDeg in s..e) return i
        }
        return -1
    }
    private fun resolveSlotLabel(slot: PieSlotItem): String {
        if (slot.customLabel.isNotBlank()) return slot.customLabel
        return when (slot.type) {
            PieSlotType.ACTION -> {
                val act = ActionRegistry.actionByName(slot.targetId)
                if (act != null) context.getString(ActionRegistry.labelRes(act)) else slot.targetId
            }
            PieSlotType.MENU_REF -> {
                config.menus.firstOrNull { it.id == slot.targetId }?.name ?: slot.targetId
            }
        }
    }
    private fun resolveSlotGlyph(slot: PieSlotItem): String {
        return when (slot.type) {
            PieSlotType.ACTION -> {
                val act = ActionRegistry.actionByName(slot.targetId)
                if (act != null) ActionRegistry.shortGlyph(act) else "•"
            }
            PieSlotType.MENU_REF -> "⊞"
        }
    }
    private fun wheelRadiusPx(): Float = config.global.wheelRadiusDp * density
    private fun deadZoneRadiusPx(): Float = config.global.deadZoneRadiusDp * density
    private fun vibrateTick() {
        if (config.global.hapticEnabled) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (state == UiState.CLOSED) return
        val p = openProgress.coerceIn(0f, 1f)
        scrimPaint.alpha = (130 * p).toInt().coerceIn(0, 140)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
        val deadR = deadZoneRadiusPx() * p
        val wheelR = wheelRadiusPx() * p
        val l1Thickness = (wheelR - deadR).coerceAtLeast(1f)
        val l1MidR = deadR + l1Thickness * 0.5f
        val l1AlphaFactor = when {
            state == UiState.LAYER2_MENU_OPEN || layer2Progress > 0.01f -> {
                val target = if (config.global.layer1ExpandBehavior == Layer1ExpandBehavior.HIDE) 0f else 0.18f
                1f - (1f - target) * layer2Progress
            }
            else -> 1f
        }
        // 1. Layer 1 Wheel
        if (layer1Slots.isNotEmpty() && l1AlphaFactor > 0.02f) {
            val count = layer1Slots.size
            val slotSweep = TOTAL_SWEEP_DEG / count
            val drawSweep = (slotSweep - SLOT_GAP_DEG).coerceAtLeast(4f)
            ringBgPaint.strokeWidth = l1Thickness
            ringHighlightPaint.strokeWidth = l1Thickness
            arcRect.set(centerX - l1MidR, centerY - l1MidR, centerX + l1MidR, centerY + l1MidR)
            glyphPaint.textSize = 18f * density
            for (i in 0 until count) {
                val slot = layer1Slots[i]
                val symStart = startAngleOffset() + i * slotSweep + SLOT_GAP_DEG * 0.5f
                val canvasStart = localToCanvasAngle(symStart)
                val isHovered = i == hoveredLayer1Index && state == UiState.LAYER1_ACTIVE
                val paint = if (isHovered) ringHighlightPaint else ringBgPaint
                paint.alpha = ((if (isHovered) 245 else 225) * p * l1AlphaFactor).toInt().coerceIn(0, 255)
                canvas.drawArc(arcRect, canvasStart, drawSweep, false, paint)
                // Dwell progress arc for MENU_REF
                if (i == dwellTargetIndex && dwellProgress > 0.01f) {
                    innerArcRect.set(centerX - wheelR, centerY - wheelR, centerX + wheelR, centerY + wheelR)
                    dwellArcPaint.alpha = (255 * p).toInt()
                    canvas.drawArc(innerArcRect, canvasStart, drawSweep * dwellProgress, false, dwellArcPaint)
                }
                // Glyph
                val midAngleRad = Math.toRadians(localToCanvasAngle(symStart + drawSweep * 0.5f).toDouble())
                val gx = centerX + cos(midAngleRad).toFloat() * l1MidR
                val gy = centerY + sin(midAngleRad).toFloat() * l1MidR + 6f * density
                glyphPaint.alpha = (255 * p * l1AlphaFactor).toInt().coerceIn(0, 255)
                canvas.drawText(resolveSlotGlyph(slot), gx, gy, glyphPaint)
                // Small indicator dot for MENU_REF slots
                if (slot.type == PieSlotType.MENU_REF) {
                    val dotR = wheelR - 7f * density
                    val dx = centerX + cos(midAngleRad).toFloat() * dotR
                    val dy = centerY + sin(midAngleRad).toFloat() * dotR
                    menuDotPaint.alpha = (255 * p * l1AlphaFactor).toInt().coerceIn(0, 255)
                    canvas.drawCircle(dx, dy, 3.2f * density, menuDotPaint)
                }
            }
        }
        // 2. Outer Ring Sliders (faded out when Layer 2 menu is open)
        val sliderAlpha = (1f - layer2Progress).coerceIn(0f, 1f) * p
        if (visibleSliders.isNotEmpty() && sliderAlpha > 0.02f) {
            val count = visibleSliders.size
            val totalGap = SLIDER_GAP_DEG * (count - 1)
            val segSweep = (TOTAL_SWEEP_DEG - totalGap) / count
            val sliderMidR = wheelR + 28f * density
            val sliderStroke = 18f * density
            sliderTrackPaint.strokeWidth = sliderStroke
            sliderFillPaint.strokeWidth = sliderStroke
            arcRect.set(
                centerX - sliderMidR,
                centerY - sliderMidR,
                centerX + sliderMidR,
                centerY + sliderMidR
            )
            glyphPaint.textSize = 11f * density
            for (i in 0 until count) {
                val slider = visibleSliders[i]
                val symStart = startAngleOffset() + i * (segSweep + SLIDER_GAP_DEG)
                val canvasStart = localToCanvasAngle(symStart)
                val isLocked = state == UiState.OUTER_SLIDER_LOCKED && i == lockedSliderIndex
                val isHovered = i == hoveredSliderIndex || isLocked
                sliderTrackPaint.alpha = ((if (isHovered) 235 else 190) * sliderAlpha).toInt().coerceIn(0, 255)
                canvas.drawArc(arcRect, canvasStart, segSweep, false, sliderTrackPaint)
                val frac = sliderFractions[i].coerceIn(0f, 1f)
                val fillSweep = segSweep * frac
                val fillStart = if (activeSide == PieSide.RIGHT) canvasStart else canvasStart + segSweep - fillSweep
                sliderFillPaint.alpha = ((if (isLocked) 255 else 210) * sliderAlpha).toInt().coerceIn(0, 255)
                if (fillSweep > 0.5f) {
                    canvas.drawArc(arcRect, fillStart, fillSweep, false, sliderFillPaint)
                }
                val midRad = Math.toRadians(localToCanvasAngle(symStart + segSweep * 0.5f).toDouble())
                val gx = centerX + cos(midRad).toFloat() * sliderMidR
                val gy = centerY + sin(midRad).toFloat() * sliderMidR + 4f * density
                glyphPaint.alpha = (255 * sliderAlpha).toInt().coerceIn(0, 255)
                canvas.drawText(OuterSliderController.shortGlyph(slider.type), gx, gy, glyphPaint)
            }
        }
        // 3. Layer 2 Concentric Menu Ring
        if (layer2Items.isNotEmpty() && layer2Progress > 0.02f) {
            val l2InnerR = wheelR + 8f * density
            val l2OuterR = wheelR + 74f * density
            val l2Thickness = l2OuterR - l2InnerR
            val l2MidR = l2InnerR + l2Thickness * 0.5f
            val count = layer2Items.size
            val slotSweep = TOTAL_SWEEP_DEG / count
            val drawSweep = (slotSweep - SLOT_GAP_DEG).coerceAtLeast(4f)
            ringBgPaint.strokeWidth = l2Thickness
            ringHighlightPaint.strokeWidth = l2Thickness
            arcRect.set(centerX - l2MidR, centerY - l2MidR, centerX + l2MidR, centerY + l2MidR)
            glyphPaint.textSize = 19f * density
            for (i in 0 until count) {
                val item = layer2Items[i]
                val symStart = startAngleOffset() + i * slotSweep + SLOT_GAP_DEG * 0.5f
                val canvasStart = localToCanvasAngle(symStart)
                val isHovered = i == hoveredLayer2Index
                val paint = if (isHovered) ringHighlightPaint else ringBgPaint
                paint.alpha = ((if (isHovered) 245 else 230) * layer2Progress).toInt().coerceIn(0, 255)
                canvas.drawArc(arcRect, canvasStart, drawSweep, false, paint)
                val midRad = Math.toRadians(localToCanvasAngle(symStart + drawSweep * 0.5f).toDouble())
                val gx = centerX + cos(midRad).toFloat() * l2MidR
                val gy = centerY + sin(midRad).toFloat() * l2MidR + 6f * density
                glyphPaint.alpha = (255 * layer2Progress).toInt().coerceIn(0, 255)
                canvas.drawText(resolveSlotGlyph(item), gx, gy, glyphPaint)
            }
        }
        // 4. Center Core Circle + Time
        centerFillPaint.alpha = (240 * p).toInt()
        canvas.drawCircle(centerX, centerY, deadR, centerFillPaint)
        ringBorderPaint.alpha = (90 * p).toInt()
        canvas.drawCircle(centerX, centerY, deadR, ringBorderPaint)
        val timeOffset = if (activeSide == PieSide.RIGHT) -deadR * 0.45f else deadR * 0.45f
        timePaint.alpha = (240 * p).toInt()
        canvas.drawText(cachedTimeText, centerX + timeOffset, centerY + 4f * density, timePaint)
        // 5. Tooltip Pill above wheel
        if (tooltipText.isNotBlank() && p > 0.3f) {
            val textW = tooltipTextPaint.measureText(tooltipText)
            val pillW = textW + 28f * density
            val pillH = 34f * density
            val pillCx = width * 0.5f
            val pillTop = (centerY - wheelR - 116f * density).coerceAtLeast(48f * density)
            tooltipRect.set(pillCx - pillW * 0.5f, pillTop, pillCx + pillW * 0.5f, pillTop + pillH)
            val rad = pillH * 0.5f
            tooltipBgPaint.alpha = (240 * p).toInt()
            tooltipBorderPaint.alpha = (80 * p).toInt()
            tooltipTextPaint.alpha = (255 * p).toInt()
            canvas.drawRoundRect(tooltipRect, rad, rad, tooltipBgPaint)
            canvas.drawRoundRect(tooltipRect, rad, rad, tooltipBorderPaint)
            canvas.drawText(tooltipText, pillCx, pillTop + pillH * 0.5f + 4.5f * density, tooltipTextPaint)
        }
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelDwell()
        openAnimator.cancel()
        layer2Animator.cancel()
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/services/OutputSwitcherActivity.kt
```kotlin
package com.xr232cg.corona.services
import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.media.MediaRouter2
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
class OutputSwitcherActivity : Activity() {
    companion object {
        private const val TAG = "OutputSwitcher"
    }
    private val handler = Handler(Looper.getMainLooper())
    private var launchedOnce = false
    private val finishRunnable = Runnable {
        if (!isFinishing && !isDestroyed) {
            finish()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
    override fun onResume() {
        super.onResume()
        if (launchedOnce) return
        launchedOnce = true
        window.decorView.post {
            var shown = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                shown = runCatching {
                    val router = MediaRouter2.getInstance(this)
                    router.showSystemOutputSwitcher()
                }.onFailure {
                    Log.w(TAG, "MediaRouter2.showSystemOutputSwitcher() failed", it)
                }.getOrDefault(false)
            }
            Log.d(TAG, "OutputSwitcherActivity showSystemOutputSwitcher sdk=${Build.VERSION.SDK_INT} shown=$shown")
            if (shown) {
                handler.postDelayed(finishRunnable, 150L)
            } else {
                fallbackToVolumePanelOrSlider()
                finish()
            }
        }
    }
    private fun fallbackToVolumePanelOrSlider() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val started = runCatching {
                startActivity(Intent(Settings.Panel.ACTION_VOLUME))
                true
            }.getOrDefault(false)
            Log.d(TAG, "OutputSwitcherActivity fallback ACTION_VOLUME started=$started")
            if (started) return
        }
        val am = getSystemService(AUDIO_SERVICE) as? AudioManager
        am?.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_SAME,
            AudioManager.FLAG_SHOW_UI
        )
        Log.d(TAG, "OutputSwitcherActivity fallback adjustStreamVolume FLAG_SHOW_UI")
    }
    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(finishRunnable)
        if (!isFinishing && !isDestroyed) {
            finish()
        }
    }
    override fun onDestroy() {
        handler.removeCallbacks(finishRunnable)
        super.onDestroy()
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/services/PiePauseTileService.kt
```kotlin
package com.xr232cg.corona.services
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
class PiePauseTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }
    override fun onClick() {
        super.onClick()
        val nextPaused = !CoronaEventBus.piePaused.value
        CoronaEventBus.setPiePaused(nextPaused)
        syncTileState()
    }
    private fun syncTileState() {
        val tile = qsTile ?: return
        val paused = CoronaEventBus.piePaused.value
        tile.state = if (paused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = getString(
            if (paused) R.string.pie_tile_paused else R.string.pie_tile_active
        )
        tile.updateTile()
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/ui/pie/PieMenusEditor.kt
```kotlin
package com.xr232cg.corona.ui.pie
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieSlotItem
import com.xr232cg.corona.core.model.PieSlotType
import com.xr232cg.corona.core.model.PieSubMenu
import com.xr232cg.corona.pie.ActionRegistry
import java.util.UUID
@Composable
fun PieMenusEditor(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit
) {
    val context = LocalContext.current
    var editingMenuId by remember { mutableStateOf<String?>(null) }
    var renamingMenu by remember { mutableStateOf<PieSubMenu?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val referencedIds = remember(config.rightWheelSlots, config.leftWheelSlots) {
        (config.rightWheelSlots + config.leftWheelSlots)
            .filter { it.type == PieSlotType.MENU_REF }
            .mapTo(HashSet()) { it.targetId }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        config.menus.forEach { menu ->
            val isReferenced = menu.id in referencedIds
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(menu.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                context.getString(
                                    if (isReferenced) R.string.pie_menu_referenced else R.string.pie_menu_unreferenced
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = menu.enabled,
                            onCheckedChange = { checked ->
                                onUpdateConfig { cur ->
                                    cur.copy(menus = cur.menus.map { if (it.id == menu.id) it.copy(enabled = checked) else it })
                                }
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingMenuId = menu.id }) {
                            Text(context.getString(R.string.pie_menu_edit_items, menu.items.size))
                        }
                        TextButton(onClick = { renamingMenu = menu }) {
                            Text(context.getString(R.string.pie_menu_rename))
                        }
                        TextButton(onClick = {
                            onUpdateConfig { cur ->
                                cur.copy(menus = cur.menus.filterNot { it.id == menu.id })
                            }
                        }) {
                            Text(context.getString(R.string.pie_delete))
                        }
                    }
                }
            }
        }
        Button(onClick = { showCreateDialog = true }) {
            Text(context.getString(R.string.pie_add_menu))
        }
    }
    val editingMenu = config.menus.firstOrNull { it.id == editingMenuId }
    if (editingMenu != null) {
        MenuItemsEditorDialog(
            config = config,
            menu = editingMenu,
            onDismiss = { editingMenuId = null },
            onUpdateItems = { newItems ->
                onUpdateConfig { cur ->
                    cur.copy(menus = cur.menus.map { if (it.id == editingMenu.id) it.copy(items = newItems) else it })
                }
            }
        )
    }
    if (showCreateDialog || renamingMenu != null) {
        var text by remember(renamingMenu) { mutableStateOf(renamingMenu?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                renamingMenu = null
            },
            title = {
                Text(
                    context.getString(
                        if (renamingMenu != null) R.string.pie_menu_rename else R.string.pie_add_menu
                    )
                )
            },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val trimmed = text.trim()
                    if (trimmed.isNotEmpty()) {
                        val target = renamingMenu
                        if (target != null) {
                            onUpdateConfig { cur ->
                                cur.copy(menus = cur.menus.map { if (it.id == target.id) it.copy(name = trimmed) else it })
                            }
                        } else {
                            onUpdateConfig { cur ->
                                cur.copy(
                                    menus = cur.menus + PieSubMenu(
                                        id = "menu_${UUID.randomUUID().toString().take(8)}",
                                        name = trimmed
                                    )
                                )
                            }
                        }
                    }
                    showCreateDialog = false
                    renamingMenu = null
                }) { Text(context.getString(R.string.pie_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateDialog = false
                    renamingMenu = null
                }) { Text(context.getString(R.string.pie_close)) }
            }
        )
    }
}
@Composable
private fun MenuItemsEditorDialog(
    config: PieConfig,
    menu: PieSubMenu,
    onDismiss: () -> Unit,
    onUpdateItems: (List<PieSlotItem>) -> Unit
) {
    val context = LocalContext.current
    var showAddPicker by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(menu.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    itemsIndexed(menu.items, key = { _, item -> item.id }) { idx, item ->
                        val label = ActionRegistry.actionByName(item.targetId)
                            ?.let { context.getString(ActionRegistry.labelRes(it)) } ?: item.targetId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, modifier = Modifier.weight(1f))
                            TextButton(enabled = idx > 0, onClick = {
                                val list = menu.items.toMutableList()
                                val tmp = list[idx - 1]
                                list[idx - 1] = list[idx]
                                list[idx] = tmp
                                onUpdateItems(list)
                            }) { Text("↑") }
                            TextButton(enabled = idx < menu.items.lastIndex, onClick = {
                                val list = menu.items.toMutableList()
                                val tmp = list[idx + 1]
                                list[idx + 1] = list[idx]
                                list[idx] = tmp
                                onUpdateItems(list)
                            }) { Text("↓") }
                            Switch(
                                checked = item.enabled,
                                onCheckedChange = { checked ->
                                    onUpdateItems(menu.items.map { if (it.id == item.id) it.copy(enabled = checked) else it })
                                }
                            )
                            TextButton(onClick = {
                                onUpdateItems(menu.items.filterNot { it.id == item.id })
                            }) { Text("✕") }
                        }
                    }
                }
                OutlinedButton(onClick = { showAddPicker = true }) {
                    Text(context.getString(R.string.pie_menu_add_item))
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(context.getString(R.string.pie_close)) }
        }
    )
    if (showAddPicker) {
        SlotTargetPickerDialog(
            config = config,
            allowMenuRef = false,
            onDismiss = { showAddPicker = false },
            onSelected = { type, targetId ->
                onUpdateItems(
                    menu.items + PieSlotItem(
                        id = "mi_${UUID.randomUUID().toString().take(8)}",
                        enabled = true,
                        type = type,
                        targetId = targetId
                    )
                )
                showAddPicker = false
            }
        )
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/ui/pie/PieOuterRingEditor.kt
```kotlin
package com.xr232cg.corona.ui.pie
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.OuterSliderType
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.SliderVisibilityMode
import com.xr232cg.corona.pie.OuterSliderController
import com.xr232cg.corona.ui.ConfigSlider
import com.xr232cg.corona.ui.ToggleRow
@Composable
fun PieOuterRingEditor(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var canWriteSettings by remember { mutableStateOf(Settings.System.canWrite(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canWriteSettings = Settings.System.canWrite(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToggleRow(
                    title = context.getString(R.string.pie_outer_enable),
                    checked = config.global.outerRingEnabled,
                    onCheckedChange = { checked ->
                        onUpdateConfig { cur -> cur.copy(global = cur.global.copy(outerRingEnabled = checked)) }
                    }
                )
                ConfigSlider(
                    label = context.getString(R.string.pie_outer_max_visible, config.global.outerRingMaxVisible),
                    value = config.global.outerRingMaxVisible.toFloat(),
                    range = 1f..3f,
                    steps = 1
                ) { v ->
                    onUpdateConfig { cur -> cur.copy(global = cur.global.copy(outerRingMaxVisible = v.toInt().coerceIn(1, 3))) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val statusText = context.getString(
                        if (canWriteSettings) R.string.status_granted else R.string.status_not_granted
                    )
                    Text(
                        context.getString(R.string.pie_write_settings_status, statusText),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!canWriteSettings) {
                        OutlinedButton(onClick = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            runCatching { context.startActivity(intent) }
                        }) {
                            Text(context.getString(R.string.pie_grant_write_settings))
                        }
                    }
                }
            }
        }
        val sliders = config.outerSliders
        sliders.forEachIndexed { idx, slider ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "${OuterSliderController.shortGlyph(slider.type)}  ${context.getString(OuterSliderController.labelRes(slider.type))}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(enabled = idx > 0, onClick = {
                            val list = sliders.toMutableList()
                            val tmp = list[idx - 1]
                            list[idx - 1] = list[idx]
                            list[idx] = tmp
                            onUpdateConfig { it.copy(outerSliders = list) }
                        }) { Text("↑") }
                        TextButton(enabled = idx < sliders.lastIndex, onClick = {
                            val list = sliders.toMutableList()
                            val tmp = list[idx + 1]
                            list[idx + 1] = list[idx]
                            list[idx] = tmp
                            onUpdateConfig { it.copy(outerSliders = list) }
                        }) { Text("↓") }
                        Switch(
                            checked = slider.enabled,
                            onCheckedChange = { checked ->
                                onUpdateConfig { cur ->
                                    cur.copy(outerSliders = cur.outerSliders.map { if (it.id == slider.id) it.copy(enabled = checked) else it })
                                }
                            }
                        )
                    }
                    if (slider.type == OuterSliderType.VOICE_CALL_VOLUME) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PieChip(
                                label = context.getString(R.string.pie_vis_always),
                                selected = slider.visibilityMode == SliderVisibilityMode.ALWAYS,
                                onClick = {
                                    onUpdateConfig { cur ->
                                        cur.copy(outerSliders = cur.outerSliders.map { if (it.id == slider.id) it.copy(visibilityMode = SliderVisibilityMode.ALWAYS) else it })
                                    }
                                }
                            )
                            PieChip(
                                label = context.getString(R.string.pie_vis_conditional),
                                selected = slider.visibilityMode == SliderVisibilityMode.CONDITIONAL,
                                onClick = {
                                    onUpdateConfig { cur ->
                                        cur.copy(outerSliders = cur.outerSliders.map { if (it.id == slider.id) it.copy(visibilityMode = SliderVisibilityMode.CONDITIONAL) else it })
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/ui/pie/PieTab.kt
```kotlin
package com.xr232cg.corona.ui.pie
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.model.Layer1ExpandBehavior
import com.xr232cg.corona.core.model.MenuTriggerMode
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieImeMode
import com.xr232cg.corona.ui.ConfigSlider
import com.xr232cg.corona.ui.ToggleRow
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PieTab(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit,
    onResetDefault: () -> Unit
) {
    val context = LocalContext.current
    val piePaused by CoronaEventBus.piePaused.collectAsState()
    var subTab by rememberSaveable { mutableIntStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToggleRow(
                    title = context.getString(R.string.pie_enable_master),
                    checked = config.global.pieEnabled,
                    onCheckedChange = { checked ->
                        onUpdateConfig { cur -> cur.copy(global = cur.global.copy(pieEnabled = checked)) }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        context.getString(if (piePaused) R.string.pie_paused_banner else R.string.pie_tile_active),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (piePaused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(onClick = { CoronaEventBus.setPiePaused(!piePaused) }) {
                        Text(context.getString(if (piePaused) R.string.pie_resume_btn else R.string.pie_pause_btn))
                    }
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PieChip(context.getString(R.string.pie_subtab_handle), subTab == 0) { subTab = 0 }
            PieChip(context.getString(R.string.pie_subtab_wheel), subTab == 1) { subTab = 1 }
            PieChip(context.getString(R.string.pie_subtab_menus), subTab == 2) { subTab = 2 }
            PieChip(context.getString(R.string.pie_subtab_outer), subTab == 3) { subTab = 3 }
        }
        when (subTab) {
            0 -> PieHandlesAndInteractionSection(config, onUpdateConfig)
            1 -> PieWheelEditor(config, onUpdateConfig, onResetDefault)
            2 -> PieMenusEditor(config, onUpdateConfig)
            3 -> PieOuterRingEditor(config, onUpdateConfig)
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PieHandlesAndInteractionSection(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit
) {
    val context = LocalContext.current
    val g = config.global
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleRow(
                title = context.getString(R.string.pie_left_handle),
                checked = g.leftHandleEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(global = it.global.copy(leftHandleEnabled = c)) } }
            )
            ToggleRow(
                title = context.getString(R.string.pie_right_handle),
                checked = g.rightHandleEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(global = it.global.copy(rightHandleEnabled = c)) } }
            )
            ConfigSlider(
                label = context.getString(R.string.pie_handle_width, g.handleWidthDp.toInt()),
                value = g.handleWidthDp,
                range = 8f..28f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(handleWidthDp = v)) } }
            ConfigSlider(
                label = context.getString(R.string.pie_handle_height, g.handleHeightDp.toInt()),
                value = g.handleHeightDp,
                range = 80f..200f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(handleHeightDp = v)) } }
            ConfigSlider(
                label = context.getString(R.string.pie_handle_y, (g.handleOffsetYPercent * 100).toInt()),
                value = g.handleOffsetYPercent,
                range = 0.15f..0.85f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(handleOffsetYPercent = v)) } }
            Text(
                context.getString(R.string.pie_handle_y_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ConfigSlider(
                label = context.getString(R.string.pie_handle_alpha, (g.handleAlpha * 100).toInt()),
                value = g.handleAlpha,
                range = 0f..0.8f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(handleAlpha = v)) } }
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ConfigSlider(
                label = context.getString(R.string.pie_wheel_radius, g.wheelRadiusDp.toInt()),
                value = g.wheelRadiusDp,
                range = 90f..148f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(wheelRadiusDp = v)) } }
            ConfigSlider(
                label = context.getString(R.string.pie_dead_zone, g.deadZoneRadiusDp.toInt()),
                value = g.deadZoneRadiusDp,
                range = 24f..56f
            ) { v -> onUpdateConfig { it.copy(global = it.global.copy(deadZoneRadiusDp = v)) } }
            ToggleRow(
                title = context.getString(R.string.pie_haptics),
                checked = g.hapticEnabled,
                onCheckedChange = { c -> onUpdateConfig { it.copy(global = it.global.copy(hapticEnabled = c)) } }
            )
            Text(context.getString(R.string.pie_ime_mode_title), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PieChip(context.getString(R.string.pie_ime_shift), g.imeMode == PieImeMode.SHIFT_UP) {
                    onUpdateConfig { it.copy(global = it.global.copy(imeMode = PieImeMode.SHIFT_UP)) }
                }
                PieChip(context.getString(R.string.pie_ime_hide), g.imeMode == PieImeMode.HIDE) {
                    onUpdateConfig { it.copy(global = it.global.copy(imeMode = PieImeMode.HIDE)) }
                }
                PieChip(context.getString(R.string.pie_ime_ignore), g.imeMode == PieImeMode.IGNORE) {
                    onUpdateConfig { it.copy(global = it.global.copy(imeMode = PieImeMode.IGNORE)) }
                }
            }
            Text(context.getString(R.string.pie_layer1_behavior_title), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PieChip(context.getString(R.string.pie_layer1_dim), g.layer1ExpandBehavior == Layer1ExpandBehavior.DIM) {
                    onUpdateConfig { it.copy(global = it.global.copy(layer1ExpandBehavior = Layer1ExpandBehavior.DIM)) }
                }
                PieChip(context.getString(R.string.pie_layer1_hide), g.layer1ExpandBehavior == Layer1ExpandBehavior.HIDE) {
                    onUpdateConfig { it.copy(global = it.global.copy(layer1ExpandBehavior = Layer1ExpandBehavior.HIDE)) }
                }
            }
            Text(context.getString(R.string.pie_trigger_mode_title), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PieChip(context.getString(R.string.pie_trigger_dwell), g.menuTriggerMode == MenuTriggerMode.DWELL) {
                    onUpdateConfig { it.copy(global = it.global.copy(menuTriggerMode = MenuTriggerMode.DWELL)) }
                }
                PieChip(context.getString(R.string.pie_trigger_release), g.menuTriggerMode == MenuTriggerMode.RELEASE_TO_LOCK) {
                    onUpdateConfig { it.copy(global = it.global.copy(menuTriggerMode = MenuTriggerMode.RELEASE_TO_LOCK)) }
                }
            }
            if (g.menuTriggerMode == MenuTriggerMode.DWELL) {
                ConfigSlider(
                    label = context.getString(R.string.pie_dwell_ms, g.menuDwellMs),
                    value = g.menuDwellMs.toFloat(),
                    range = 100f..450f
                ) { v -> onUpdateConfig { it.copy(global = it.global.copy(menuDwellMs = v.toInt().coerceIn(100, 450))) } }
            }
        }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/ui/pie/PieWheelEditor.kt
```kotlin
package com.xr232cg.corona.ui.pie
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.PieActionId
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieSide
import com.xr232cg.corona.core.model.PieSlotItem
import com.xr232cg.corona.core.model.PieSlotType
import com.xr232cg.corona.pie.ActionRegistry
import com.xr232cg.corona.ui.ToggleRow
import java.util.UUID
@Composable
fun PieWheelEditor(
    config: PieConfig,
    onUpdateConfig: ((PieConfig) -> PieConfig) -> Unit,
    onResetDefault: () -> Unit
) {
    val context = LocalContext.current
    var editingSide by remember { mutableStateOf(PieSide.RIGHT) }
    var pickingForSlotId by remember { mutableStateOf<String?>(null) }
    var addingNewSlot by remember { mutableStateOf(false) }
    val activeSide = if (config.global.independentSideWheels) editingSide else PieSide.RIGHT
    val slots = if (activeSide == PieSide.LEFT) config.leftWheelSlots else config.rightWheelSlots
    fun replaceSlots(newSlots: List<PieSlotItem>) {
        onUpdateConfig { cur ->
            if (activeSide == PieSide.LEFT) cur.copy(leftWheelSlots = newSlots)
            else cur.copy(rightWheelSlots = newSlots)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToggleRow(
                    title = context.getString(R.string.pie_independent_wheels),
                    checked = config.global.independentSideWheels,
                    onCheckedChange = { checked ->
                        onUpdateConfig { cur -> cur.copy(global = cur.global.copy(independentSideWheels = checked)) }
                    }
                )
                if (config.global.independentSideWheels) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PieChip(
                            label = context.getString(R.string.pie_editing_right),
                            selected = editingSide == PieSide.RIGHT,
                            onClick = { editingSide = PieSide.RIGHT }
                        )
                        PieChip(
                            label = context.getString(R.string.pie_editing_left),
                            selected = editingSide == PieSide.LEFT,
                            onClick = { editingSide = PieSide.LEFT }
                        )
                    }
                }
                // Live orientation preview arc
                val enabledSlots = slots.filter { it.enabled }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .padding(top = 6.dp)
                ) {
                    val radius = size.minDimension * 0.72f
                    val cx = if (activeSide == PieSide.RIGHT) size.width - 12f else 12f
                    val cy = size.height * 0.5f
                    val strokeW = 28f
                    val topLeft = Offset(cx - radius, cy - radius)
                    val arcSize = Size(radius * 2f, radius * 2f)
                    val totalSweep = 164f
                    val startOffset = if (activeSide == PieSide.RIGHT) 180f - totalSweep * 0.5f else -totalSweep * 0.5f
                    if (enabledSlots.isNotEmpty()) {
                        val step = totalSweep / enabledSlots.size
                        enabledSlots.forEachIndexed { idx, slot ->
                            val color = if (slot.type == PieSlotType.MENU_REF) Color(0xFF0A84FF) else Color(0xFF2D2D36)
                            drawArc(
                                color = color,
                                startAngle = startOffset + idx * step + 1.5f,
                                sweepAngle = (step - 3f).coerceAtLeast(3f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW)
                            )
                        }
                    }
                    drawCircle(
                        color = Color(0x44FFFFFF),
                        radius = radius * 0.36f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2f)
                    )
                }
            }
        }
        slots.forEachIndexed { idx, slot ->
            val label = when (slot.type) {
                PieSlotType.ACTION -> ActionRegistry.actionByName(slot.targetId)
                    ?.let { context.getString(ActionRegistry.labelRes(it)) } ?: slot.targetId
                PieSlotType.MENU_REF -> config.menus.firstOrNull { it.id == slot.targetId }?.name ?: slot.targetId
            }
            val typeTag = if (slot.type == PieSlotType.MENU_REF) "MENU" else "ACTION"
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { pickingForSlotId = slot.id }
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            typeTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        enabled = idx > 0,
                        onClick = {
                            val list = slots.toMutableList()
                            val tmp = list[idx - 1]
                            list[idx - 1] = list[idx]
                            list[idx] = tmp
                            replaceSlots(list)
                        }
                    ) { Text("↑") }
                    TextButton(
                        enabled = idx < slots.lastIndex,
                        onClick = {
                            val list = slots.toMutableList()
                            val tmp = list[idx + 1]
                            list[idx + 1] = list[idx]
                            list[idx] = tmp
                            replaceSlots(list)
                        }
                    ) { Text("↓") }
                    Switch(
                        checked = slot.enabled,
                        onCheckedChange = { checked ->
                            replaceSlots(slots.map { if (it.id == slot.id) it.copy(enabled = checked) else it })
                        }
                    )
                    TextButton(onClick = { replaceSlots(slots.filterNot { it.id == slot.id }) }) {
                        Text("✕")
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { addingNewSlot = true }) {
                Text(context.getString(R.string.pie_add_slot))
            }
            OutlinedButton(onClick = onResetDefault) {
                Text(context.getString(R.string.pie_reset_default))
            }
        }
    }
    if (pickingForSlotId != null || addingNewSlot) {
        SlotTargetPickerDialog(
            config = config,
            allowMenuRef = true,
            onDismiss = {
                pickingForSlotId = null
                addingNewSlot = false
            },
            onSelected = { type, targetId ->
                val targetSlotId = pickingForSlotId
                if (addingNewSlot) {
                    replaceSlots(
                        slots + PieSlotItem(
                            id = "slot_${UUID.randomUUID().toString().take(8)}",
                            enabled = true,
                            type = type,
                            targetId = targetId
                        )
                    )
                } else if (targetSlotId != null) {
                    replaceSlots(
                        slots.map {
                            if (it.id == targetSlotId) it.copy(type = type, targetId = targetId) else it
                        }
                    )
                }
                pickingForSlotId = null
                addingNewSlot = false
            }
        )
    }
}
@Composable
fun SlotTargetPickerDialog(
    config: PieConfig,
    allowMenuRef: Boolean,
    onDismiss: () -> Unit,
    onSelected: (PieSlotType, String) -> Unit
) {
    val context = LocalContext.current
    var showMenusTab by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.pie_pick_slot_content)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (allowMenuRef) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PieChip(
                            label = context.getString(R.string.pie_slot_type_actions),
                            selected = !showMenusTab,
                            onClick = { showMenusTab = false }
                        )
                        PieChip(
                            label = context.getString(R.string.pie_slot_type_menus),
                            selected = showMenusTab,
                            onClick = { showMenusTab = true }
                        )
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    if (!showMenusTab || !allowMenuRef) {
                        items(PieActionId.entries) { act ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelected(PieSlotType.ACTION, act.name) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(ActionRegistry.shortGlyph(act), style = MaterialTheme.typography.titleMedium)
                                Text(context.getString(ActionRegistry.labelRes(act)))
                            }
                        }
                    } else {
                        items(config.menus, key = { it.id }) { menu ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelected(PieSlotType.MENU_REF, menu.id) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("⊞", style = MaterialTheme.typography.titleMedium)
                                Text(menu.name)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.pie_close))
            }
        }
    )
}
@Composable
fun PieChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    if (selected) {
        FilledTonalButton(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/ui/Components.kt
```kotlin
package com.xr232cg.corona.ui
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
@Composable
fun ConfigSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}
@Composable
fun ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/island/EdgeLightingView.kt
```kotlin
package com.xr232cg.corona.island
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.RoundedCorner
import android.view.View
import android.view.animation.LinearInterpolator
class EdgeLightingView(context: Context) : View(context) {
    private val strokePx = dpToPx(4f)
    private var cornerRadiusPx = dpToPx(42f)
    private val edgeRect = RectF()
    private val shaderMatrix = Matrix()
    private var currentColor = Color.parseColor("#0A84FF")
    private var sweepShader: SweepGradient? = null
    private var rotationDeg = 0f
    private var animator: ValueAnimator? = null
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
    }
    init {
        visibility = GONE
    }
    fun startEffect(color: Int, durationMs: Long, onFinished: () -> Unit) {
        animator?.cancel()
        val animScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        if (animScale == 0f) {
            visibility = GONE
            onFinished()
            return
        }
        currentColor = color
        resolveCornerRadius()
        rebuildShader(width, height)
        alpha = 0f
        visibility = VISIBLE
        val safeDuration = durationMs.coerceIn(1000L, 4000L)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = safeDuration
            interpolator = LinearInterpolator()
            addUpdateListener { va ->
                val fraction = va.animatedValue as Float
                rotationDeg = fraction * 360f
                alpha = when {
                    fraction < 0.15f -> (fraction / 0.15f).coerceIn(0f, 1f)
                    fraction > 0.80f -> ((1f - fraction) / 0.20f).coerceIn(0f, 1f)
                    else -> 1f
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: Animator) {
                    alpha = 0f
                    visibility = GONE
                    if (!cancelled) {
                        onFinished()
                    }
                }
            })
            start()
        }
    }
    fun stopEffect() {
        animator?.cancel()
        animator = null
        alpha = 0f
        visibility = GONE
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resolveCornerRadius()
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        resolveCornerRadius()
        val half = strokePx / 2f
        edgeRect.set(half, half, (w - half).coerceAtLeast(half), (h - half).coerceAtLeast(half))
        rebuildShader(w, h)
    }
    private fun resolveCornerRadius() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radius = rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius
            if (radius != null && radius > 0) {
                cornerRadiusPx = radius.toFloat()
                return
            }
        }
        cornerRadiusPx = dpToPx(42f)
    }
    private fun rebuildShader(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val transparent = Color.TRANSPARENT
        val glowMid = Color.argb(
            180,
            Color.red(currentColor),
            Color.green(currentColor),
            Color.blue(currentColor)
        )
        sweepShader = SweepGradient(
            w / 2f,
            h / 2f,
            intArrayOf(transparent, glowMid, currentColor, glowMid, transparent, transparent),
            floatArrayOf(0f, 0.12f, 0.25f, 0.38f, 0.50f, 1f)
        )
        edgePaint.shader = sweepShader
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (visibility != VISIBLE || width <= 0 || height <= 0) return
        val shader = sweepShader ?: return
        shaderMatrix.setRotate(rotationDeg, width / 2f, height / 2f)
        shader.setLocalMatrix(shaderMatrix)
        canvas.drawRoundRect(edgeRect, cornerRadiusPx, cornerRadiusPx, edgePaint)
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
    }
    private fun dpToPx(dp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)
}
```

## File: app/src/main/java/com/xr232cg/corona/island/IslandEffectViews.kt
```kotlin
package com.xr232cg.corona.island
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import com.xr232cg.corona.core.bus.AssistantWaveState
import com.xr232cg.corona.core.bus.UnlockAnimState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
/**
 * High-contrast Canvas view for Face / Fingerprint unlock feedback (SCANNING / UNLOCKED).
 * Strictly zero allocations inside onDraw().
 */
class UnlockAnimView(context: Context) : View(context) {
    private var state: UnlockAnimState = UnlockAnimState.NONE
    private var scanPhase = 0f
    private var unlockProgress = 0f
    private var cachedAnimScale = 1f
    private val density = resources.displayMetrics.density
    private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8CD6FF")
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5EC8FF")
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
    }
    private val circleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#34C759")
        style = Paint.Style.FILL
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val lockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D8F0FF")
        style = Paint.Style.STROKE
        strokeWidth = 2.1f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val lockRect = RectF()
    private val shackleRect = RectF()
    private val checkPath = Path()
    private val scanAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1350L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            scanPhase = it.animatedValue as Float
            invalidate()
        }
    }
    private val unlockAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 650L
        interpolator = LinearInterpolator()
        addUpdateListener {
            unlockProgress = it.animatedValue as Float
            invalidate()
        }
    }
    fun setState(nextState: UnlockAnimState) {
        val enteringUnlocked = nextState == UnlockAnimState.UNLOCKED
        if (state == nextState && !enteringUnlocked) return
        state = nextState
        refreshAnimScale()
        scanAnimator.cancel()
        unlockAnimator.cancel()
        when (nextState) {
            UnlockAnimState.SCANNING -> {
                if (cachedAnimScale > 0f && isAttachedToWindow && visibility == VISIBLE) {
                    scanAnimator.start()
                }
            }
            UnlockAnimState.UNLOCKED -> {
                if (cachedAnimScale > 0f) {
                    unlockProgress = 0f
                    if (isAttachedToWindow && visibility == VISIBLE) {
                        unlockAnimator.start()
                    } else {
                        unlockProgress = 1f
                    }
                } else {
                    unlockProgress = 1f
                }
            }
            UnlockAnimState.NONE -> {
                unlockProgress = 0f
            }
        }
        invalidate()
    }
    private fun refreshAnimScale() {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refreshAnimScale()
        when (state) {
            UnlockAnimState.SCANNING -> {
                if (cachedAnimScale > 0f && !scanAnimator.isStarted) scanAnimator.start()
            }
            UnlockAnimState.UNLOCKED -> {
                if (cachedAnimScale <= 0f) {
                    unlockProgress = 1f
                    invalidate()
                } else if (unlockProgress < 1f && !unlockAnimator.isStarted) {
                    unlockAnimator.start()
                }
            }
            UnlockAnimState.NONE -> Unit
        }
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scanAnimator.cancel()
        unlockAnimator.cancel()
    }
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility != VISIBLE) {
            scanAnimator.cancel()
            unlockAnimator.cancel()
        } else {
            refreshAnimScale()
            when (state) {
                UnlockAnimState.SCANNING -> {
                    if (cachedAnimScale > 0f && !scanAnimator.isStarted) scanAnimator.start()
                }
                UnlockAnimState.UNLOCKED -> {
                    if (cachedAnimScale <= 0f) {
                        unlockProgress = 1f
                        invalidate()
                    } else if (unlockProgress < 1f && !unlockAnimator.isStarted) {
                        unlockProgress = 0f
                        unlockAnimator.start()
                    }
                }
                UnlockAnimState.NONE -> Unit
            }
        }
    }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            34f,
            resources.displayMetrics
        ).toInt()
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec))
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = min(w, h) * 0.42f
        when (state) {
            UnlockAnimState.SCANNING -> {
                val pulse = if (cachedAnimScale > 0f) 0.5f + 0.5f * sin(scanPhase.toDouble()).toFloat() else 0.5f
                ringPaint.alpha = (80 + (120 * pulse).toInt()).coerceIn(60, 210)
                val ringR = r * (0.72f + 0.24f * pulse)
                canvas.drawCircle(cx, cy, ringR, ringPaint)
                // 4 corner scanner brackets
                val box = r * 0.88f
                val cornerLen = box * 0.44f
                val l = cx - box
                val t = cy - box
                val ri = cx + box
                val b = cy + box
                bracketPaint.alpha = 240
                canvas.drawLine(l, t, l + cornerLen, t, bracketPaint)
                canvas.drawLine(l, t, l, t + cornerLen, bracketPaint)
                canvas.drawLine(ri, t, ri - cornerLen, t, bracketPaint)
                canvas.drawLine(ri, t, ri, t + cornerLen, bracketPaint)
                canvas.drawLine(l, b, l + cornerLen, b, bracketPaint)
                canvas.drawLine(l, b, l, b - cornerLen, bracketPaint)
                canvas.drawLine(ri, b, ri - cornerLen, b, bracketPaint)
                canvas.drawLine(ri, b, ri, b - cornerLen, bracketPaint)
                // Subtle center lock icon
                val lockW = r * 0.52f
                val lockH = r * 0.40f
                lockRect.set(cx - lockW * 0.5f, cy - lockH * 0.2f, cx + lockW * 0.5f, cy + lockH * 0.8f)
                shackleRect.set(
                    cx - lockW * 0.30f,
                    cy - lockH * 0.72f,
                    cx + lockW * 0.30f,
                    cy - lockH * 0.1f
                )
                lockPaint.alpha = 215
                canvas.drawRoundRect(lockRect, 2.2f * density, 2.2f * density, lockPaint)
                canvas.drawArc(shackleRect, 180f, 180f, false, lockPaint)
            }
            UnlockAnimState.UNLOCKED -> {
                // Stage 1 (0.0..0.35): emerald circle expands with subtle overshoot
                val stage1 = (unlockProgress / 0.35f).coerceIn(0f, 1f)
                val bounceScale = if (stage1 < 1f) {
                    0.3f + 0.78f * stage1
                } else {
                    val settle = ((unlockProgress - 0.35f) / 0.2f).coerceIn(0f, 1f)
                    1.08f - 0.08f * settle
                }
                val circleR = r * 0.94f * bounceScale
                circleFillPaint.alpha = (180 + (75 * stage1).toInt()).coerceIn(180, 255)
                canvas.drawCircle(cx, cy, circleR, circleFillPaint)
                // Stage 2 (0.35..1.0): crisp white checkmark path drawn progressively
                val checkP = ((unlockProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                if (checkP > 0f) {
                    val x1 = cx - r * 0.40f
                    val y1 = cy + r * 0.02f
                    val x2 = cx - r * 0.12f
                    val y2 = cy + r * 0.30f
                    val x3 = cx + r * 0.42f
                    val y3 = cy - r * 0.28f
                    checkPath.rewind()
                    checkPath.moveTo(x1, y1)
                    if (checkP <= 0.42f) {
                        val f = checkP / 0.42f
                        checkPath.lineTo(x1 + (x2 - x1) * f, y1 + (y2 - y1) * f)
                    } else {
                        checkPath.lineTo(x2, y2)
                        val f = ((checkP - 0.42f) / 0.58f).coerceIn(0f, 1f)
                        checkPath.lineTo(x2 + (x3 - x2) * f, y2 + (y3 - y2) * f)
                    }
                    canvas.drawPath(checkPath, checkPaint)
                }
            }
            UnlockAnimState.NONE -> Unit
        }
    }
}
/**
 * Procedural multi-band colored waveform for Voice Assistant (LISTENING / SPEAKING).
 * Does NOT capture the microphone; strictly zero allocations inside onDraw().
 */
class AssistantWaveformView(context: Context) : View(context) {
    private var state: AssistantWaveState = AssistantWaveState.NONE
    private var animPhase = 0f
    private var cachedAnimScale = 1f
    private val barCount = 9
    private val barFractions = floatArrayOf(0.28f, 0.52f, 0.78f, 0.96f, 0.68f, 0.92f, 0.64f, 0.46f, 0.26f)
    private val barFreqs = floatArrayOf(1.0f, 1.35f, 1.75f, 1.2f, 1.9f, 1.45f, 1.6f, 1.25f, 1.1f)
    private val barPhases = floatArrayOf(0.0f, 0.8f, 1.7f, 2.4f, 3.1f, 3.9f, 4.6f, 5.2f, 5.9f)
    private val listeningColors = intArrayOf(
        Color.parseColor("#00E5FF"),
        Color.parseColor("#0A84FF"),
        Color.parseColor("#BF5AF2")
    )
    private val speakingColors = intArrayOf(
        Color.parseColor("#FF9F0A"),
        Color.parseColor("#FF375F"),
        Color.parseColor("#BF5AF2"),
        Color.WHITE
    )
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val barRect = RectF()
    private var currentShader: LinearGradient? = null
    private var shaderState: AssistantWaveState = AssistantWaveState.NONE
    private var shaderWidth = 0
    private val animator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1200L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            animPhase = it.animatedValue as Float
            invalidate()
        }
    }
    fun setState(nextState: AssistantWaveState) {
        if (state == nextState) return
        state = nextState
        rebuildShaderIfNeeded()
        syncAnimationState()
        invalidate()
    }
    private fun refreshAnimScale() {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }
    private fun rebuildShaderIfNeeded() {
        if (width <= 0 || state == AssistantWaveState.NONE) return
        if (shaderState == state && shaderWidth == width && currentShader != null) return
        val colors = if (state == AssistantWaveState.SPEAKING) speakingColors else listeningColors
        currentShader = LinearGradient(
            0f,
            0f,
            width.toFloat(),
            0f,
            colors,
            null,
            Shader.TileMode.CLAMP
        )
        barPaint.shader = currentShader
        shaderState = state
        shaderWidth = width
    }
    private fun syncAnimationState() {
        refreshAnimScale()
        val shouldRun = isAttachedToWindow &&
            visibility == VISIBLE &&
            cachedAnimScale > 0f &&
            state != AssistantWaveState.NONE
        if (shouldRun) {
            if (!animator.isStarted) animator.start()
        } else {
            if (animator.isStarted) animator.cancel()
        }
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShaderIfNeeded()
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimationState()
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator.cancel()
    }
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncAnimationState()
    }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            72f,
            resources.displayMetrics
        ).toInt()
        val desiredH = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            24f,
            resources.displayMetrics
        ).toInt()
        setMeasuredDimension(
            resolveSize(desiredW, widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec)
        )
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (state == AssistantWaveState.NONE) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val barW = w / (barCount * 1.9f)
        val gap = (w - barW * barCount) / (barCount + 1)
        val minBarH = h * 0.22f
        val maxBarH = h * 0.90f
        val radius = barW * 0.5f
        for (i in 0 until barCount) {
            val centerWeight = 1f - (kotlin.math.abs(i - (barCount - 1) * 0.5f) / (barCount * 0.55f))
            val frac = if (cachedAnimScale > 0f) {
                val primary = 0.5f + 0.5f * sin((animPhase * barFreqs[i] + barPhases[i]).toDouble()).toFloat()
                val secondary = if (state == AssistantWaveState.SPEAKING) {
                    0.5f + 0.5f * cos((animPhase * 2.1f + barPhases[i]).toDouble()).toFloat()
                } else {
                    primary
                }
                (0.22f + 0.78f * (primary * 0.65f + secondary * 0.35f) * centerWeight.coerceIn(0.45f, 1f))
            } else {
                barFractions[i]
            }
            val barH = minBarH + (maxBarH - minBarH) * frac
            val left = gap + i * (barW + gap)
            val top = (h - barH) * 0.5f
            barRect.set(left, top, left + barW, top + barH)
            canvas.drawRoundRect(barRect, radius, radius, barPaint)
        }
    }
}
/**
 * Lightweight pulsing red dot for ActivityType.RECORDING.
 * Strictly zero allocations inside onDraw().
 */
class RecordingDotView(context: Context) : View(context) {
    private var pulse = 1f
    private var cachedAnimScale = 1f
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF453A")
        style = Paint.Style.FILL
    }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF453A")
        style = Paint.Style.FILL
    }
    private val animator = ValueAnimator.ofFloat(0.45f, 1f).apply {
        duration = 750L
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            pulse = it.animatedValue as Float
            invalidate()
        }
    }
    private fun syncAnimationState() {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        val shouldRun = isAttachedToWindow && visibility == VISIBLE && cachedAnimScale > 0f
        if (shouldRun) {
            if (!animator.isStarted) animator.start()
        } else {
            animator.cancel()
            pulse = 0.9f
        }
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimationState()
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator.cancel()
    }
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncAnimationState()
    }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            14f,
            resources.displayMetrics
        ).toInt()
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec))
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width * 0.5f
        val cy = height * 0.5f
        val maxR = min(width, height) * 0.48f
        haloPaint.alpha = (95 * pulse).toInt().coerceIn(25, 110)
        canvas.drawCircle(cx, cy, maxR * (0.68f + 0.30f * pulse), haloPaint)
        corePaint.alpha = (180 + (75 * pulse).toInt()).coerceIn(170, 255)
        canvas.drawCircle(cx, cy, maxR * 0.52f, corePaint)
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/island/MiniMediaStatusView.kt
```kotlin
package com.xr232cg.corona.island
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.sin
class MiniMediaStatusView(context: Context) : View(context) {
    private var isPlayingState = false
    private var isBufferingState = false
    private var animPhase = 0f
    private var cachedAnimScale = 1f
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val animator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1100L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            animPhase = it.animatedValue as Float
            invalidate()
        }
    }
    private val staticBarFractions = floatArrayOf(0.45f, 0.9f, 0.6f, 0.78f)
    private val phaseOffsets = floatArrayOf(0f, 1.3f, 2.5f, 3.8f)
    fun setStatus(isPlaying: Boolean, isBuffering: Boolean, color: Int = Color.WHITE) {
        val changed = isPlayingState != isPlaying || isBufferingState != isBuffering || barPaint.color != color
        isPlayingState = isPlaying
        isBufferingState = isBuffering
        barPaint.color = color
        if (changed) {
            syncAnimationState()
            invalidate()
        }
    }
    private fun refreshAnimScale() {
        cachedAnimScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }
    private fun syncAnimationState() {
        refreshAnimScale()
        val shouldAnimate = isAttachedToWindow &&
            visibility == VISIBLE &&
            cachedAnimScale > 0f &&
            (isPlayingState || isBufferingState)
        if (shouldAnimate) {
            if (!animator.isStarted) animator.start()
        } else {
            if (animator.isStarted) animator.cancel()
        }
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimationState()
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator.cancel()
    }
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncAnimationState()
    }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = dpToPx(22f)
        val desiredH = dpToPx(18f)
        setMeasuredDimension(
            resolveSize(desiredW, widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec)
        )
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        when {
            isPlayingState -> {
                barPaint.alpha = 255
                val barCount = 4
                val barW = w * 0.14f
                val gap = (w - barW * barCount) / (barCount + 1)
                val maxBarH = h * 0.78f
                val minBarH = h * 0.24f
                val radius = barW / 2f
                for (i in 0 until barCount) {
                    val frac = if (cachedAnimScale > 0f) {
                        0.5f + 0.5f * sin((animPhase + phaseOffsets[i]).toDouble()).toFloat()
                    } else {
                        staticBarFractions[i]
                    }
                    val barH = minBarH + (maxBarH - minBarH) * frac
                    val left = gap + i * (barW + gap)
                    val top = (h - barH) / 2f
                    canvas.drawRoundRect(left, top, left + barW, top + barH, radius, radius, barPaint)
                }
            }
            isBufferingState -> {
                val dotCount = 3
                val dotR = w * 0.09f
                val gap = (w - dotR * 2f * dotCount) / (dotCount + 1)
                val cy = h / 2f
                for (i in 0 until dotCount) {
                    val alphaFrac = if (cachedAnimScale > 0f) {
                        0.35f + 0.65f * (0.5f + 0.5f * sin((animPhase + i * 1.4f).toDouble()).toFloat())
                    } else {
                        0.75f
                    }
                    barPaint.alpha = (255 * alphaFrac).toInt().coerceIn(60, 255)
                    val cx = gap + dotR + i * (dotR * 2f + gap)
                    canvas.drawCircle(cx, cy, dotR, barPaint)
                }
            }
            else -> {
                barPaint.alpha = 230
                val barW = w * 0.18f
                val barH = h * 0.58f
                val gap = w * 0.18f
                val totalW = barW * 2f + gap
                val startX = (w - totalW) / 2f
                val top = (h - barH) / 2f
                val radius = barW / 2f
                canvas.drawRoundRect(startX, top, startX + barW, top + barH, radius, radius, barPaint)
                canvas.drawRoundRect(
                    startX + barW + gap,
                    top,
                    startX + barW * 2f + gap,
                    top + barH,
                    radius,
                    radius,
                    barPaint
                )
            }
        }
    }
    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
```

## File: app/src/main/java/com/xr232cg/corona/services/UnifiedMediaMonitor.kt
```kotlin
package com.xr232cg.corona.services
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.MediaControlDelegate
import com.xr232cg.corona.core.bus.MediaState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
class UnifiedMediaMonitor(private val context: Context) : MediaControlDelegate {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerComponent = ComponentName(context, UnifiedNotificationListener::class.java)
    private var controllers: List<MediaController> = emptyList()
    private var currentIndex = 0
    private var currentController: MediaController? = null
    private val registeredCallbacks =
        HashMap<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private var tickerJob: Job? = null
    private var artLoadJob: Job? = null
    private var cachedArtUri: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var cachedAppIconPkg: String? = null
    private var cachedAppIconBitmap: Bitmap? = null
    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { newControllers ->
            updateControllers(newControllers.orEmpty())
        }
    fun start() {
        CoronaEventBus.mediaControlDelegate = this
        try {
            sessionManager.addOnActiveSessionsChangedListener(
                sessionsChangedListener,
                listenerComponent,
                mainHandler
            )
            refreshSessions()
        } catch (_: SecurityException) {
            // 尚未授予通知存取權時靜默略過
        }
    }
    fun stop() {
        tickerJob?.cancel()
        artLoadJob?.cancel()
        clearArtCache()
        unregisterAllCallbacks()
        currentController = null
        try {
            sessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        } catch (_: Exception) {
        }
        if (CoronaEventBus.mediaControlDelegate === this) {
            CoronaEventBus.mediaControlDelegate = null
        }
        CoronaEventBus.updateMediaState(MediaState())
        scope.cancel()
    }
    private fun clearArtCache() {
        cachedArtUri = null
        cachedArtBitmap = null
        cachedAppIconPkg = null
        cachedAppIconBitmap = null
    }
    private fun unregisterAllCallbacks() {
        registeredCallbacks.values.forEach { (controller, cb) ->
            runCatching { controller.unregisterCallback(cb) }
        }
        registeredCallbacks.clear()
    }
    private fun refreshSessions() {
        try {
            updateControllers(sessionManager.getActiveSessions(listenerComponent))
        } catch (_: SecurityException) {
        }
    }
    private fun isActivePlaybackState(state: Int?): Boolean {
        return state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_BUFFERING ||
            state == PlaybackState.STATE_CONNECTING
    }
    private fun syncCallbacks(newList: List<MediaController>) {
        val activeTokens = newList.map { it.sessionToken }.toSet()
        val iterator = registeredCallbacks.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in activeTokens) {
                runCatching { entry.value.first.unregisterCallback(entry.value.second) }
                iterator.remove()
            }
        }
        newList.forEach { controller ->
            val token = controller.sessionToken
            if (!registeredCallbacks.containsKey(token)) {
                val cb = createControllerCallback(controller)
                controller.registerCallback(cb, mainHandler)
                registeredCallbacks[token] = controller to cb
            }
        }
    }
    private fun createControllerCallback(controller: MediaController): MediaController.Callback {
        return object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                val isTargetActive = isActivePlaybackState(state?.state)
                val current = currentController
                if (isTargetActive && current?.sessionToken != controller.sessionToken) {
                    val idx = controllers.indexOfFirst { it.sessionToken == controller.sessionToken }
                    if (idx >= 0) {
                        currentIndex = idx
                    }
                    selectController(controller)
                    return
                }
                if (!isTargetActive && current?.sessionToken == controller.sessionToken) {
                    val otherActiveIdx = controllers.indexOfFirst {
                        it.sessionToken != controller.sessionToken &&
                            isActivePlaybackState(it.playbackState?.state)
                    }
                    if (otherActiveIdx >= 0) {
                        currentIndex = otherActiveIdx
                        selectController(controllers[otherActiveIdx])
                        return
                    }
                }
                if (current?.sessionToken == controller.sessionToken) {
                    publishCurrentState()
                }
            }
            override fun onMetadataChanged(metadata: MediaMetadata?) {
                if (currentController?.sessionToken == controller.sessionToken) {
                    publishCurrentState()
                }
            }
            override fun onSessionDestroyed() {
                refreshSessions()
            }
        }
    }
    private fun updateControllers(newList: List<MediaController>) {
        val previousToken = currentController?.sessionToken
        controllers = newList
        syncCallbacks(newList)
        if (controllers.isEmpty()) {
            currentController = null
            currentIndex = 0
            tickerJob?.cancel()
            artLoadJob?.cancel()
            clearArtCache()
            CoronaEventBus.updateMediaState(MediaState())
            return
        }
        val activeIdx = controllers.indexOfFirst {
            isActivePlaybackState(it.playbackState?.state)
        }
        val prevIdx = if (previousToken != null) {
            controllers.indexOfFirst { it.sessionToken == previousToken }
        } else -1
        currentIndex = when {
            activeIdx >= 0 -> activeIdx
            prevIdx >= 0 -> prevIdx
            else -> 0
        }
        selectController(controllers[currentIndex])
    }
    private fun selectController(controller: MediaController) {
        if (currentController?.sessionToken != controller.sessionToken) {
            currentController = controller
            artLoadJob?.cancel()
            cachedArtUri = null
            cachedArtBitmap = null
        }
        publishCurrentState()
    }
    private fun publishCurrentState() {
        val controller = currentController
        if (controller == null) {
            tickerJob?.cancel()
            artLoadJob?.cancel()
            CoronaEventBus.updateMediaState(MediaState())
            return
        }
        val playbackState = controller.playbackState
        val metadata = controller.metadata
        val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING
        val isBuffering = playbackState?.state == PlaybackState.STATE_BUFFERING ||
            playbackState?.state == PlaybackState.STATE_CONNECTING
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val pkg = controller.packageName
        val token = controller.sessionToken
        val directBitmap = (metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON))
            ?.let { scaleBitmapIfNeeded(it, 192) }
        var resolvedArt: Bitmap? = directBitmap
        if (resolvedArt == null) {
            val artUri = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            if (!artUri.isNullOrBlank()) {
                if (artUri == cachedArtUri && cachedArtBitmap != null) {
                    resolvedArt = cachedArtBitmap
                } else if (artUri != cachedArtUri) {
                    cachedArtUri = artUri
                    cachedArtBitmap = null
                    loadArtAsync(artUri, token, pkg)
                }
            } else {
                cachedArtUri = null
                cachedArtBitmap = null
                artLoadJob?.cancel()
            }
        } else {
            cachedArtUri = null
            cachedArtBitmap = null
            artLoadJob?.cancel()
        }
        if (resolvedArt == null) {
            resolvedArt = getAppIconBitmap(pkg)
        }
        val durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val positionMs = computePosition(playbackState, durationMs)
        CoronaEventBus.updateMediaState(
            MediaState(
                hasActiveSession = true,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                title = title,
                artist = artist,
                albumArt = resolvedArt,
                durationMs = durationMs,
                positionMs = positionMs,
                packageName = pkg,
                sessionCount = controllers.size,
                sessionActivity = controller.sessionActivity
            )
        )
        if (isPlaying) {
            startTicker()
        } else {
            tickerJob?.cancel()
        }
    }
    private fun loadArtAsync(uriString: String, token: MediaSession.Token, pkg: String) {
        artLoadJob?.cancel()
        artLoadJob = scope.launch(Dispatchers.IO) {
            val bmp = decodeBitmapFromUri(uriString)?.let { scaleBitmapIfNeeded(it, 192) } ?: return@launch
            withContext(Dispatchers.Main.immediate) {
                if (cachedArtUri == uriString && currentController?.sessionToken == token) {
                    cachedArtBitmap = bmp
                    val current = CoronaEventBus.mediaState.value
                    if (current.hasActiveSession && current.packageName == pkg) {
                        CoronaEventBus.updateMediaState(current.copy(albumArt = bmp))
                    }
                }
            }
        }
    }
    private fun decodeBitmapFromUri(uriString: String): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            when (uri.scheme?.lowercase()) {
                "http", "https" -> {
                    val conn = (URL(uriString).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 3000
                        readTimeout = 3000
                        doInput = true
                    }
                    try {
                        conn.connect()
                        if (conn.responseCode in 200..299) {
                            conn.inputStream.use { BitmapFactory.decodeStream(it) }
                        } else null
                    } finally {
                        conn.disconnect()
                    }
                }
                else -> {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }
    private fun getAppIconBitmap(pkg: String): Bitmap? {
        if (cachedAppIconPkg == pkg && cachedAppIconBitmap != null) {
            return cachedAppIconBitmap
        }
        val bmp = runCatching {
            val drawable = context.packageManager.getApplicationIcon(pkg)
            val size = 192
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
        cachedAppIconPkg = pkg
        cachedAppIconBitmap = bmp
        return bmp
    }
    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val controller = currentController ?: break
                val state = controller.playbackState ?: break
                if (state.state != PlaybackState.STATE_PLAYING) break
                val current = CoronaEventBus.mediaState.value
                val newPos = computePosition(state, current.durationMs)
                if (newPos != current.positionMs) {
                    CoronaEventBus.updateMediaState(current.copy(positionMs = newPos))
                }
            }
        }
    }
    private fun computePosition(state: PlaybackState?, durationMs: Long): Long {
        if (state == null) return 0L
        var pos = state.position
        if (state.state == PlaybackState.STATE_PLAYING && state.lastPositionUpdateTime > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
            pos += (elapsed * state.playbackSpeed).toLong()
        }
        return if (durationMs > 0L) pos.coerceIn(0L, durationMs) else pos.coerceAtLeast(0L)
    }
    private fun scaleBitmapIfNeeded(src: Bitmap, maxSize: Int): Bitmap {
        if (src.width <= maxSize && src.height <= maxSize) return src
        val ratio = minOf(maxSize.toFloat() / src.width, maxSize.toFloat() / src.height)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
    override fun togglePlayPause() {
        val controller = currentController ?: return
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        if (isPlaying) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }
    override fun skipToNext() {
        currentController?.transportControls?.skipToNext()
    }
    override fun skipToPrevious() {
        currentController?.transportControls?.skipToPrevious()
    }
    override fun seekTo(positionMs: Long) {
        currentController?.transportControls?.seekTo(positionMs)
    }
    override fun switchSession(delta: Int) {
        if (controllers.size <= 1) return
        currentIndex = ((currentIndex + delta) % controllers.size + controllers.size) % controllers.size
        selectController(controllers[currentIndex])
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/ui/OverviewTab.kt
```kotlin
package com.xr232cg.corona.ui
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.data.IslandConfig
@Composable
fun OverviewTab(
    config: IslandConfig,
    accessibilityEnabled: Boolean,
    notificationEnabled: Boolean,
    batteryUnrestricted: Boolean,
    onToggleIsland: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val statusText = when {
        !accessibilityEnabled -> context.getString(R.string.overview_status_no_a11y)
        !config.islandEnabled -> context.getString(R.string.overview_status_disabled)
        else -> context.getString(R.string.overview_status_running)
    }
    val enabledStr = context.getString(R.string.status_enabled)
    val disabledStr = context.getString(R.string.status_disabled)
    val notSetStr = context.getString(R.string.status_not_set)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    context.getString(R.string.overview_master_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.overview_enable_island),
                    subtitle = statusText,
                    checked = config.islandEnabled,
                    onCheckedChange = onToggleIsland
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.overview_permissions_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(
                        R.string.overview_a11y_status,
                        if (accessibilityEnabled) enabledStr else disabledStr
                    )
                )
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text(context.getString(R.string.overview_a11y_btn)) }
                HorizontalDivider()
                Text(
                    context.getString(
                        R.string.overview_notif_status,
                        if (notificationEnabled) enabledStr else disabledStr
                    )
                )
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }) { Text(context.getString(R.string.overview_notif_btn)) }
                HorizontalDivider()
                Text(
                    context.getString(
                        R.string.overview_battery_status,
                        if (batteryUnrestricted) enabledStr else notSetStr
                    )
                )
                Button(onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                }) { Text(context.getString(R.string.overview_battery_btn)) }
                Text(
                    context.getString(R.string.overview_oneui_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/core/model/IslandActivity.kt
```kotlin
package com.xr232cg.corona.core.model
import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import android.graphics.Color
import androidx.annotation.StringRes
import com.xr232cg.corona.R
enum class ActivityType(val priority: Int) {
    CALL(100),
    RECORDING(90),
    TIMER(80),
    NAVIGATION(70),
    DELIVERY(60),
    DOWNLOAD(50),
    MEDIA(40);
    companion object {
        fun defaultAccentColor(type: ActivityType): Int = when (type) {
            CALL -> Color.parseColor("#34C759")
            RECORDING -> Color.parseColor("#FF453A")
            TIMER -> Color.parseColor("#FF9500")
            NAVIGATION -> Color.parseColor("#0A84FF")
            DELIVERY -> Color.parseColor("#FF375F")
            DOWNLOAD -> Color.parseColor("#30D158")
            MEDIA -> Color.WHITE
        }
        @StringRes
        fun defaultTitleRes(type: ActivityType): Int = when (type) {
            CALL -> R.string.activity_call
            RECORDING -> R.string.activity_recording
            TIMER -> R.string.activity_timer
            NAVIGATION -> R.string.activity_navigation
            DELIVERY -> R.string.activity_delivery
            DOWNLOAD -> R.string.activity_download
            MEDIA -> R.string.activity_media
        }
    }
}
data class IslandAction(
    val title: String,
    val icon: Bitmap? = null,
    val actionIntent: PendingIntent,
    val remoteInput: RemoteInput? = null,
    val semanticAction: Int = 0,
    val isContextual: Boolean = false,
    val isAuthenticationRequired: Boolean = false
)
data class IslandActivity(
    val key: String,
    val packageName: String,
    val type: ActivityType,
    val title: String,
    @StringRes val titleResId: Int = 0,
    val subtitle: String = "",
    val badgeText: String = "",
    @StringRes val badgeResId: Int = 0,
    val icon: Bitmap? = null,
    val progress: Int = -1,
    val progressMax: Int = 0,
    val indeterminate: Boolean = false,
    val chronometerTargetEpochMs: Long = 0L,
    val isCountDown: Boolean = false,
    val isPaused: Boolean = false,
    val displayTimeText: String = "",
    val accentColor: Int = ActivityType.defaultAccentColor(type),
    val contentIntent: PendingIntent? = null,
    val actions: List<IslandAction> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)
data class SystemEventToast(
    val id: Long,
    @StringRes val titleRes: Int = 0,
    val titleText: String = "",
    @StringRes val subtitleRes: Int = 0,
    val subtitleText: String = "",
    val accentColor: Int,
    val iconRes: Int,
    val durationMs: Long = 2400L
)
```

## File: app/src/main/java/com/xr232cg/corona/services/ShizukuBridge.kt
```kotlin
package com.xr232cg.corona.services
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
enum class ShizukuStatus {
    NOT_INSTALLED,
    BINDER_DEAD,
    NOT_AUTHORIZED,
    AUTHORIZED
}
object ShizukuBridge {
    const val REQUEST_CODE_SHIZUKU = 1001
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val HEADS_UP_SETTING_KEY = "heads_up_notifications_enabled"
    private const val TAG_HEADS_UP = "CoronaHeadsUp"
    private const val TAG_SHIZUKU = "CoronaShizuku"
    private val _statusFlow = MutableStateFlow(ShizukuStatus.BINDER_DEAD)
    val statusFlow: StateFlow<ShizukuStatus> = _statusFlow.asStateFlow()
    @Volatile
    private var listenersRegistered = false
    @Volatile
    private var permissionRequestInFlight = false
    private var appContext: Context? = null
    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        permissionRequestInFlight = false
        val ctx = appContext
        val status = if (ctx != null) getShizukuStatus(ctx) else ShizukuStatus.BINDER_DEAD
        _statusFlow.value = status
        Log.d(TAG_SHIZUKU, "onBinderReceived -> status=$status")
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        permissionRequestInFlight = false
        val ctx = appContext
        val status = if (ctx != null && !isShizukuInstalled(ctx)) {
            ShizukuStatus.NOT_INSTALLED
        } else {
            ShizukuStatus.BINDER_DEAD
        }
        _statusFlow.value = status
        Log.d(TAG_SHIZUKU, "onBinderDead -> status=$status")
    }
    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode != REQUEST_CODE_SHIZUKU) return@OnRequestPermissionResultListener
            permissionRequestInFlight = false
            val ctx = appContext
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            val nextStatus = if (ctx != null) getShizukuStatus(ctx) else {
                if (granted) ShizukuStatus.AUTHORIZED else ShizukuStatus.NOT_AUTHORIZED
            }
            _statusFlow.value = nextStatus
            Log.d(TAG_SHIZUKU, "onRequestPermissionResult granted=$granted nextStatus=$nextStatus")
            onPermissionResultCallback?.invoke(granted)
        }
    @Volatile
    private var onPermissionResultCallback: ((Boolean) -> Unit)? = null
    fun ensureListenersRegistered(context: Context) {
        appContext = context.applicationContext
        if (!listenersRegistered) {
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
                listenersRegistered = true
            }.onFailure {
                Log.w(TAG_SHIZUKU, "Failed to register Shizuku listeners", it)
            }
        }
        refreshStatus(context)
    }
    fun setPermissionResultCallback(callback: ((Boolean) -> Unit)?) {
        onPermissionResultCallback = callback
    }
    fun isShizukuInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: Throwable) {
            false
        }
    }
    fun getShizukuStatus(context: Context): ShizukuStatus {
        appContext = context.applicationContext
        if (!isShizukuInstalled(context)) {
            return ShizukuStatus.NOT_INSTALLED
        }
        val alive = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
        if (!alive) {
            return ShizukuStatus.BINDER_DEAD
        }
        val granted = try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
        return if (granted) ShizukuStatus.AUTHORIZED else ShizukuStatus.NOT_AUTHORIZED
    }
    fun refreshStatus(context: Context): ShizukuStatus {
        val status = getShizukuStatus(context)
        _statusFlow.value = status
        return status
    }
    fun openShizukuApp(context: Context): Boolean {
        return runCatching {
            val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } ?: return false
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }
    fun hasWriteSecureSettingsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }
    /**
     * Actively tests WRITE_SECURE_SETTINGS by reading the current heads_up_notifications_enabled
     * value and writing the exact same value back (zero side effects).
     */
    fun verifyWriteSecureSettingsActive(context: Context): Pair<Boolean, String> {
        val hasPerm = hasWriteSecureSettingsPermission(context)
        if (!hasPerm) {
            return false to "checkSelfPermission=DENIED"
        }
        return runCatching {
            val cr = context.contentResolver
            val currentVal = Settings.Global.getInt(cr, HEADS_UP_SETTING_KEY, 1)
            val writeOk = Settings.Global.putInt(cr, HEADS_UP_SETTING_KEY, currentVal)
            if (writeOk) {
                true to "OK (value=$currentVal)"
            } else {
                false to "putInt returned false"
            }
        }.getOrElse { t ->
            Log.w(TAG_HEADS_UP, "verifyWriteSecureSettingsActive failed", t)
            false to (t.javaClass.simpleName + ": " + (t.message ?: "error"))
        }
    }
    fun isShizukuAvailable(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }
    fun isShizukuPermissionGranted(): Boolean {
        return try {
            isShizukuAvailable() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }
    /**
     * Always resets permissionRequestInFlight safely on failure / cancellation / binder death
     * so subsequent retries are never permanently blocked.
     */
    fun requestShizukuPermission(
        context: Context? = appContext,
        requestCode: Int = REQUEST_CODE_SHIZUKU
    ): Boolean {
        if (context != null) {
            ensureListenersRegistered(context)
        }
        return try {
            if (!isShizukuAvailable()) {
                permissionRequestInFlight = false
                if (context != null) refreshStatus(context)
                return false
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                permissionRequestInFlight = false
                _statusFlow.value = ShizukuStatus.AUTHORIZED
                onPermissionResultCallback?.invoke(true)
                return true
            }
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                Log.d(TAG_SHIZUKU, "shouldShowRequestPermissionRationale=true, allowing retry request")
            }
            // Allow retry even if a previous request was silently dropped by the system
            permissionRequestInFlight = true
            Shizuku.requestPermission(requestCode)
            true
        } catch (t: Throwable) {
            permissionRequestInFlight = false
            Log.w(TAG_SHIZUKU, "requestShizukuPermission failed", t)
            if (context != null) refreshStatus(context)
            false
        }
    }
    fun grantWriteSecureSettingsViaShizuku(context: Context): Boolean {
        if (hasWriteSecureSettingsPermission(context)) return true
        if (!isShizukuPermissionGranted()) {
            permissionRequestInFlight = false
            refreshStatus(context)
            return false
        }
        val ok = execViaShizuku(
            arrayOf(
                "pm",
                "grant",
                context.packageName,
                Manifest.permission.WRITE_SECURE_SETTINGS
            )
        )
        permissionRequestInFlight = false
        return ok && hasWriteSecureSettingsPermission(context)
    }
    fun launchMediaOutputViaShizuku(packageName: String): Boolean {
        if (!isShizukuPermissionGranted()) return false
        val args = mutableListOf(
            "am", "broadcast",
            "-a", "com.android.systemui.action.OPEN_MEDIA_OUTPUT",
            "-p", "com.android.systemui",
            "--ez", "extra_isOccluded", "false",
            "--ei", "extra_from", "60"
        )
        if (packageName.isNotBlank()) {
            args.addAll(listOf("--es", "extra_cp_package", packageName))
        }
        return execViaShizuku(args.toTypedArray())
    }
    private fun execViaShizuku(cmd: Array<String>): Boolean {
        var process: ShizukuRemoteProcess? = null
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
            process = method.invoke(null, cmd, null, null) as? ShizukuRemoteProcess ?: return false
            process.waitFor() == 0
        } catch (t: Throwable) {
            Log.w(TAG_SHIZUKU, "execViaShizuku failed: ${cmd.joinToString(" ")}", t)
            false
        } finally {
            process?.let { proc ->
                runCatching { proc.inputStream.close() }
                runCatching { proc.outputStream.close() }
                runCatching { proc.errorStream.close() }
                runCatching { proc.destroy() }
            }
        }
    }
    fun getHeadsUpEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getInt(context.contentResolver, HEADS_UP_SETTING_KEY, 1) == 1
        } catch (_: Throwable) {
            true
        }
    }
    fun setHeadsUpEnabled(context: Context, enabled: Boolean): Boolean {
        val hasPerm = hasWriteSecureSettingsPermission(context)
        val shizukuGranted = isShizukuPermissionGranted()
        val prevValue = getHeadsUpEnabled(context)
        val targetInt = if (enabled) 1 else 0
        var putOk = false
        if (hasPerm) {
            putOk = try {
                Settings.Global.putInt(
                    context.contentResolver,
                    HEADS_UP_SETTING_KEY,
                    targetInt
                )
            } catch (e: SecurityException) {
                Log.w(TAG_HEADS_UP, "Settings.Global.putInt SecurityException", e)
                false
            } catch (t: Throwable) {
                Log.w(TAG_HEADS_UP, "Settings.Global.putInt failed", t)
                false
            }
        }
        var usedShizukuFallback = false
        if (!putOk && shizukuGranted) {
            usedShizukuFallback = true
            putOk = execViaShizuku(
                arrayOf("settings", "put", "global", HEADS_UP_SETTING_KEY, targetInt.toString())
            )
        }
        val readBack = getHeadsUpEnabled(context)
        Log.d(
            TAG_HEADS_UP,
            "setHeadsUpEnabled($enabled): hasPerm=$hasPerm shizukuGranted=$shizukuGranted " +
                "prev=$prevValue putOk=$putOk shizukuFallback=$usedShizukuFallback readBack=$readBack"
        )
        return putOk && readBack == enabled
    }
    fun adbGrantCommand(context: Context): String {
        return "adb shell pm grant ${context.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}"
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/MainActivity.kt
```kotlin
package com.xr232cg.corona
import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.data.IslandConfigStore
import com.xr232cg.corona.core.data.PieConfigStore
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.services.ShizukuBridge
import com.xr232cg.corona.services.UnifiedAccessibilityService
import com.xr232cg.corona.services.UnifiedNotificationListener
import com.xr232cg.corona.ui.AppearanceTab
import com.xr232cg.corona.ui.FeaturesTab
import com.xr232cg.corona.ui.OverviewTab
import com.xr232cg.corona.ui.pie.PieTab
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val configStore = IslandConfigStore(this)
        val pieConfigStore = PieConfigStore(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CoronaSettingsScreen(configStore, pieConfigStore)
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CoronaSettingsScreen(
    configStore: IslandConfigStore,
    pieConfigStore: PieConfigStore
) {
    val baseContext = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val config by configStore.configFlow.collectAsState(initial = IslandConfig())
    val pieConfig by pieConfigStore.configFlow.collectAsState(initial = PieConfig.default())
    val localizedCtx = remember(baseContext, config.appLanguage) {
        CoronaLocale.localizedContext(baseContext, config.appLanguage)
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var accessibilityEnabled by remember { mutableStateOf(isAccessibilityEnabled(baseContext)) }
    var notificationEnabled by remember { mutableStateOf(isNotificationListenerEnabled(baseContext)) }
    var batteryUnrestricted by remember { mutableStateOf(isBatteryUnrestricted(baseContext)) }
    var writeSecureGranted by remember {
        mutableStateOf(ShizukuBridge.hasWriteSecureSettingsPermission(baseContext))
    }
    var shizukuAvailable by remember { mutableStateOf(ShizukuBridge.isShizukuAvailable()) }
    var bluetoothConnectGranted by remember { mutableStateOf(hasBluetoothConnectPermission(baseContext)) }
    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        bluetoothConnectGranted = granted
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = isAccessibilityEnabled(baseContext)
                notificationEnabled = isNotificationListenerEnabled(baseContext)
                batteryUnrestricted = isBatteryUnrestricted(baseContext)
                writeSecureGranted = ShizukuBridge.hasWriteSecureSettingsPermission(baseContext)
                shizukuAvailable = ShizukuBridge.isShizukuAvailable()
                bluetoothConnectGranted = hasBluetoothConnectPermission(baseContext)
            }
        }
        val shizukuListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuBridge.REQUEST_CODE_SHIZUKU &&
                grantResult == PackageManager.PERMISSION_GRANTED
            ) {
                val granted = ShizukuBridge.grantWriteSecureSettingsViaShizuku(baseContext)
                writeSecureGranted = granted
                val msg = localizedCtx.getString(
                    if (granted) R.string.features_shizuku_ok else R.string.features_shizuku_fail
                )
                Toast.makeText(baseContext, msg, Toast.LENGTH_SHORT).show()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        runCatching { Shizuku.addRequestPermissionResultListener(shizukuListener) }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { Shizuku.removeRequestPermissionResultListener(shizukuListener) }
        }
    }
    CompositionLocalProvider(LocalContext provides localizedCtx) {
        Scaffold(
            topBar = {
                TopAppBar(title = { Text(localizedCtx.getString(R.string.app_name)) })
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, contentDescription = localizedCtx.getString(R.string.tab_overview)) },
                        label = { Text(localizedCtx.getString(R.string.tab_overview)) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Build, contentDescription = localizedCtx.getString(R.string.tab_appearance)) },
                        label = { Text(localizedCtx.getString(R.string.tab_appearance)) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = localizedCtx.getString(R.string.tab_features)) },
                        label = { Text(localizedCtx.getString(R.string.tab_features)) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.Menu, contentDescription = localizedCtx.getString(R.string.tab_pie)) },
                        label = { Text(localizedCtx.getString(R.string.tab_pie)) }
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (selectedTab) {
                    0 -> OverviewTab(
                        config = config,
                        accessibilityEnabled = accessibilityEnabled,
                        notificationEnabled = notificationEnabled,
                        batteryUnrestricted = batteryUnrestricted,
                        onToggleIsland = { enabled ->
                            scope.launch { configStore.update(config.copy(islandEnabled = enabled)) }
                        }
                    )
                    1 -> AppearanceTab(
                        config = config,
                        onUpdateConfig = { updated ->
                            scope.launch { configStore.update(updated) }
                        }
                    )
                    2 -> FeaturesTab(
                        config = config,
                        writeSecureGranted = writeSecureGranted,
                        shizukuAvailable = shizukuAvailable,
                        bluetoothConnectGranted = bluetoothConnectGranted,
                        onShizukuGranted = { granted -> writeSecureGranted = granted },
                        onRequestBluetoothPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        },
                        onLanguageSelected = { lang ->
                            CoronaLocale.applyPerAppLocale(baseContext, lang)
                            scope.launch { configStore.update(config.copy(appLanguage = lang)) }
                        },
                        onUpdateConfig = { updated ->
                            scope.launch { configStore.update(updated) }
                        }
                    )
                    3 -> PieTab(
                        config = pieConfig,
                        onUpdateConfig = { transform ->
                            scope.launch { pieConfigStore.update(transform) }
                        },
                        onResetDefault = {
                            scope.launch { pieConfigStore.resetToDefault() }
                        }
                    )
                }
            }
        }
    }
}
private fun isAccessibilityEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val expected = ComponentName(context, UnifiedAccessibilityService::class.java)
    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabled)
    while (splitter.hasNext()) {
        val componentName = ComponentName.unflattenFromString(splitter.next())
        if (componentName == expected) return true
    }
    return false
}
private fun isNotificationListenerEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    val expected = ComponentName(context, UnifiedNotificationListener::class.java)
    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabled)
    while (splitter.hasNext()) {
        val componentName = ComponentName.unflattenFromString(splitter.next())
        if (componentName == expected) return true
    }
    return false
}
private fun isBatteryUnrestricted(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
private fun hasBluetoothConnectPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.BLUETOOTH_CONNECT
    ) == PackageManager.PERMISSION_GRANTED
}
```

## File: app/src/main/java/com/xr232cg/corona/services/SystemEventReceiver.kt
```kotlin
package com.xr232cg.corona.services
import android.Manifest
import android.app.NotificationManager
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.BatteryState
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.model.SystemEventToast
class SystemEventReceiver(
    private val isFeedbackEnabled: () -> Boolean,
    private val isUnlockAnimEnabled: () -> Boolean = { true },
    private val onUserUnlocked: () -> Unit = {},
    private val onScreenOff: () -> Unit = {}
) : BroadcastReceiver() {
    private var lastPowerConnected: Boolean? = null
    private var lastRingerMode: Int? = null
    private var lastInterruptionFilter: Int? = null
    private var lastAirplaneMode: Boolean? = null
    private var lastRingerTriggerMs = 0L
    private var lastDndTriggerMs = 0L
    private var lastAirplaneTriggerMs = 0L
    private var toastIdCounter = 0L
    fun initInitialStates(context: Context) {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        lastPowerConnected = batteryIntent?.let {
            it.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }
        publishBatteryState(batteryIntent)
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        lastRingerMode = am?.ringerMode
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        lastInterruptionFilter = nm?.currentInterruptionFilter
        lastAirplaneMode = Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.AIRPLANE_MODE_ON,
            0
        ) != 0
    }
    fun createIntentFilter(): IntentFilter = IntentFilter().apply {
        addAction(Intent.ACTION_POWER_CONNECTED)
        addAction(Intent.ACTION_POWER_DISCONNECTED)
        addAction(Intent.ACTION_BATTERY_CHANGED)
        addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
        addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
        addAction(Intent.ACTION_USER_PRESENT)
        addAction(Intent.ACTION_SCREEN_OFF)
    }
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> handlePowerChanged(context, connected = true, batteryIntent = null)
            Intent.ACTION_POWER_DISCONNECTED -> handlePowerChanged(context, connected = false, batteryIntent = null)
            Intent.ACTION_BATTERY_CHANGED -> {
                publishBatteryState(intent)
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                if (lastPowerConnected != null && lastPowerConnected != plugged) {
                    handlePowerChanged(context, connected = plugged, batteryIntent = intent)
                } else if (lastPowerConnected == null) {
                    lastPowerConnected = plugged
                }
            }
            AudioManager.RINGER_MODE_CHANGED_ACTION -> handleRingerMode(context)
            NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> handleInterruptionFilter(context)
            Intent.ACTION_AIRPLANE_MODE_CHANGED -> handleAirplaneMode(context, intent)
            BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetoothEvent(context, intent, connected = true)
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleBluetoothEvent(context, intent, connected = false)
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> handleBluetoothBattery(context, intent)
            Intent.ACTION_USER_PRESENT -> {
                if (isUnlockAnimEnabled()) {
                    onUserUnlocked()
                }
            }
            Intent.ACTION_SCREEN_OFF -> {
                onScreenOff()
            }
        }
    }
    private fun handlePowerChanged(context: Context, connected: Boolean, batteryIntent: Intent?) {
        lastPowerConnected = connected
        if (!isFeedbackEnabled()) return
        val bmIntent = batteryIntent ?: context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bmIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bmIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        if (connected) {
            val currentUa = bmIntent?.getIntExtra("max_charging_current", 0) ?: 0
            val voltageUv = bmIntent?.getIntExtra("max_charging_voltage", 0) ?: 0
            val watts = computeChargingWatts(currentUa, voltageUv)
            val titleRes = when {
                watts >= 25.0 -> R.string.toast_super_fast_charging
                watts >= 15.0 -> R.string.toast_fast_charging
                else -> R.string.toast_charging
            }
            val subtitle = if (pct >= 0) "$pct%" else ""
            postToast(
                titleRes = titleRes,
                subtitleText = subtitle,
                accentColor = Color.parseColor("#34C759"),
                iconRes = android.R.drawable.ic_lock_idle_charging
            )
        } else {
            postToast(
                titleRes = R.string.toast_charger_disconnected,
                subtitleText = if (pct >= 0) "$pct%" else "",
                accentColor = Color.parseColor("#FF9500"),
                iconRes = android.R.drawable.ic_lock_idle_low_battery
            )
        }
    }
    private fun publishBatteryState(bmIntent: Intent?) {
        bmIntent ?: return
        val level = bmIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = bmIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 100
        val plugged = bmIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val currentUa = bmIntent.getIntExtra("max_charging_current", 0)
        val voltageUv = bmIntent.getIntExtra("max_charging_voltage", 0)
        val watts = computeChargingWatts(currentUa, voltageUv)
        CoronaEventBus.updateBatteryState(
            BatteryState(
                levelPct = pct,
                isCharging = plugged,
                isFastCharging = plugged && watts >= 15.0
            )
        )
    }
    private fun computeChargingWatts(currentUa: Int, voltageRaw: Int): Double {
        if (currentUa <= 0 || voltageRaw <= 0) return 0.0
        val amps = currentUa / 1_000_000.0
        val volts = if (voltageRaw < 100_000) voltageRaw / 1_000.0 else voltageRaw / 1_000_000.0
        return amps * volts
    }
    private fun handleRingerMode(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val mode = am.ringerMode
        if (lastRingerMode == null) {
            lastRingerMode = mode
            return
        }
        if (mode == lastRingerMode) return
        val now = SystemClock.uptimeMillis()
        lastRingerMode = mode
        if (now - lastRingerTriggerMs < 500L) return
        lastRingerTriggerMs = now
        if (!isFeedbackEnabled()) return
        val (titleRes, color, icon) = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> Triple(
                R.string.toast_ringer_silent,
                Color.parseColor("#FF453A"),
                android.R.drawable.ic_lock_silent_mode
            )
            AudioManager.RINGER_MODE_VIBRATE -> Triple(
                R.string.toast_ringer_vibrate,
                Color.parseColor("#FF9F0A"),
                android.R.drawable.ic_lock_silent_mode
            )
            else -> Triple(
                R.string.toast_ringer_normal,
                Color.parseColor("#34C759"),
                android.R.drawable.ic_lock_silent_mode_off
            )
        }
        postToast(titleRes = titleRes, accentColor = color, iconRes = icon)
    }
    private fun handleInterruptionFilter(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val filter = nm.currentInterruptionFilter
        if (lastInterruptionFilter == null) {
            lastInterruptionFilter = filter
            return
        }
        val prevDndOn = lastInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        val dndOn = filter != NotificationManager.INTERRUPTION_FILTER_ALL
        if (filter == lastInterruptionFilter || prevDndOn == dndOn) {
            lastInterruptionFilter = filter
            return
        }
        val now = SystemClock.uptimeMillis()
        lastInterruptionFilter = filter
        if (now - lastDndTriggerMs < 500L) return
        lastDndTriggerMs = now
        if (!isFeedbackEnabled()) return
        postToast(
            titleRes = if (dndOn) R.string.toast_dnd_on else R.string.toast_dnd_off,
            accentColor = if (dndOn) Color.parseColor("#BF5AF2") else Color.parseColor("#8E8E93"),
            iconRes = android.R.drawable.ic_popup_reminder
        )
    }
    private fun handleAirplaneMode(context: Context, intent: Intent) {
        val enabled = intent.getBooleanExtra(
            "state",
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        )
        if (lastAirplaneMode == null) {
            lastAirplaneMode = enabled
            return
        }
        if (enabled == lastAirplaneMode) return
        val now = SystemClock.uptimeMillis()
        lastAirplaneMode = enabled
        if (now - lastAirplaneTriggerMs < 500L) return
        lastAirplaneTriggerMs = now
        if (!isFeedbackEnabled()) return
        postToast(
            titleRes = if (enabled) R.string.toast_airplane_on else R.string.toast_airplane_off,
            accentColor = if (enabled) Color.parseColor("#FF9F0A") else Color.parseColor("#0A84FF"),
            iconRes = android.R.drawable.ic_dialog_info
        )
    }
    private fun handleBluetoothEvent(context: Context, intent: Intent, connected: Boolean) {
        if (!isFeedbackEnabled()) return
        if (!hasBluetoothConnectPermission(context)) return
        val device = extractBluetoothDevice(intent) ?: return
        val name = runCatching { device.name }.getOrNull().orEmpty()
        val battery = if (connected) readBluetoothBattery(device, intent) else -1
        val subtitleText = when {
            name.isNotBlank() && connected && battery in 0..100 -> "$name · $battery%"
            name.isNotBlank() -> name
            connected && battery in 0..100 -> "$battery%"
            else -> ""
        }
        postToast(
            titleRes = if (connected) R.string.toast_bt_connected else R.string.toast_bt_disconnected,
            subtitleRes = if (subtitleText.isBlank()) R.string.toast_bt_device_default else 0,
            subtitleText = subtitleText,
            accentColor = if (connected) Color.parseColor("#0A84FF") else Color.parseColor("#8E8E93"),
            iconRes = android.R.drawable.stat_sys_data_bluetooth
        )
    }
    private fun handleBluetoothBattery(context: Context, intent: Intent) {
        if (!isFeedbackEnabled()) return
        if (!hasBluetoothConnectPermission(context)) return
        val device = extractBluetoothDevice(intent) ?: return
        val battery = readBluetoothBattery(device, intent)
        if (battery !in 0..100) return
        val name = runCatching { device.name }.getOrNull().orEmpty()
        val subtitleText = if (name.isNotBlank()) "$name · $battery%" else "$battery%"
        postToast(
            titleRes = R.string.toast_bt_battery,
            subtitleText = subtitleText,
            accentColor = Color.parseColor("#0A84FF"),
            iconRes = android.R.drawable.stat_sys_data_bluetooth
        )
    }
    private fun hasBluetoothConnectPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }
    @Suppress("DEPRECATION")
    private fun extractBluetoothDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }
    private fun readBluetoothBattery(device: BluetoothDevice, intent: Intent): Int {
        val extra = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
        if (extra in 0..100) return extra
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            (method.invoke(device) as? Int) ?: -1
        }.getOrDefault(-1)
    }
    private fun postToast(
        @StringRes titleRes: Int,
        @StringRes subtitleRes: Int = 0,
        subtitleText: String = "",
        accentColor: Int,
        iconRes: Int
    ) {
        toastIdCounter += 1L
        CoronaEventBus.postSystemToast(
            SystemEventToast(
                id = toastIdCounter,
                titleRes = titleRes,
                subtitleRes = subtitleRes,
                subtitleText = subtitleText,
                accentColor = accentColor,
                iconRes = iconRes
            )
        )
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/ui/AppearanceTab.kt
```kotlin
package com.xr232cg.corona.ui
import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.data.IslandConfig
private val ACCENT_SWATCHES = listOf(
    Color.parseColor("#0A84FF"), // Ice Blue
    Color.parseColor("#34C759"), // Emerald
    Color.parseColor("#FF9F0A"), // Amber
    Color.parseColor("#FF375F"), // Rose Red
    Color.parseColor("#BF5AF2"), // Violet
    Color.parseColor("#00E5FF"), // Cyan
    Color.parseColor("#FF453A"), // Coral Red
    Color.WHITE                  // Pure White
)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceTab(
    config: IslandConfig,
    onUpdateConfig: (IslandConfig) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!config.islandEnabled) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = context.getString(R.string.appearance_disabled_banner),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.appearance_card_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ConfigSlider(
                    context.getString(R.string.appearance_offset_x, config.offsetX.toInt()),
                    config.offsetX,
                    -60f..60f
                ) {
                    onUpdateConfig(config.copy(offsetX = it))
                }
                ConfigSlider(
                    context.getString(R.string.appearance_offset_y, config.offsetY.toInt()),
                    config.offsetY,
                    0f..60f
                ) {
                    onUpdateConfig(config.copy(offsetY = it))
                }
                ConfigSlider(
                    context.getString(R.string.appearance_width, config.widthDp.toInt()),
                    config.widthDp,
                    80f..220f
                ) {
                    onUpdateConfig(config.copy(widthDp = it))
                }
                ConfigSlider(
                    context.getString(R.string.appearance_height, config.heightDp.toInt()),
                    config.heightDp,
                    24f..56f
                ) {
                    onUpdateConfig(config.copy(heightDp = it))
                }
                ConfigSlider(
                    context.getString(R.string.appearance_corner, config.cornerRadiusDp.toInt()),
                    config.cornerRadiusDp,
                    8f..32f
                ) {
                    onUpdateConfig(config.copy(cornerRadiusDp = it))
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.appearance_accent_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.appearance_accent_mode),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StyleChip(
                        label = context.getString(R.string.appearance_accent_dynamic),
                        selected = config.accentColorMode == "DYNAMIC",
                        onClick = { onUpdateConfig(config.copy(accentColorMode = "DYNAMIC")) }
                    )
                    StyleChip(
                        label = context.getString(R.string.appearance_accent_custom),
                        selected = config.accentColorMode == "CUSTOM",
                        onClick = { onUpdateConfig(config.copy(accentColorMode = "CUSTOM")) }
                    )
                }
                if (config.accentColorMode == "CUSTOM") {
                    Text(
                        context.getString(R.string.appearance_custom_color_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ACCENT_SWATCHES.forEach { swatch ->
                            val selected = config.customAccentColor == swatch
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(ComposeColor(swatch))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else ComposeColor(0x44FFFFFF),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateConfig(config.copy(customAccentColor = swatch))
                                    }
                            )
                        }
                    }
                }
                ToggleRow(
                    title = context.getString(R.string.appearance_border_glow),
                    subtitle = context.getString(R.string.appearance_border_glow_sub),
                    checked = config.capsuleBorderGlowEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(capsuleBorderGlowEnabled = it)) }
                )
                Text(
                    context.getString(R.string.appearance_progress_style_title),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StyleChip(
                        label = context.getString(R.string.appearance_progress_wave),
                        selected = config.mediaProgressStyle == "WAVE",
                        onClick = { onUpdateConfig(config.copy(mediaProgressStyle = "WAVE")) }
                    )
                    StyleChip(
                        label = context.getString(R.string.appearance_progress_pill),
                        selected = config.mediaProgressStyle == "PILL",
                        onClick = { onUpdateConfig(config.copy(mediaProgressStyle = "PILL")) }
                    )
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.appearance_effects_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_idle_bounce),
                    subtitle = context.getString(R.string.appearance_idle_bounce_sub),
                    checked = config.idleTapBounceEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(idleTapBounceEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_unlock_anim),
                    subtitle = context.getString(R.string.appearance_unlock_anim_sub),
                    checked = config.unlockAnimEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(unlockAnimEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_assistant_wave),
                    subtitle = context.getString(R.string.appearance_assistant_wave_sub),
                    checked = config.assistantWaveformEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(assistantWaveformEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_compact_events),
                    subtitle = context.getString(R.string.appearance_compact_events_sub),
                    checked = config.compactSystemEventsEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(compactSystemEventsEnabled = it)) }
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.appearance_energy_ring_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_energy_ring_enable),
                    subtitle = context.getString(R.string.appearance_energy_ring_sub),
                    checked = config.energyRingEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(energyRingEnabled = it)) }
                )
                ConfigSlider(
                    label = context.getString(
                        R.string.appearance_energy_ring_thickness,
                        config.energyRingThicknessDp
                    ),
                    value = config.energyRingThicknessDp,
                    range = 1f..8f
                ) {
                    onUpdateConfig(config.copy(energyRingThicknessDp = it.coerceIn(1f, 8f)))
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.appearance_edge_lighting_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.appearance_edge_lighting_enable),
                    subtitle = context.getString(R.string.appearance_edge_lighting_sub),
                    checked = config.edgeLightingEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(edgeLightingEnabled = it)) }
                )
                ConfigSlider(
                    label = context.getString(
                        R.string.appearance_edge_lighting_duration,
                        config.edgeLightingDurationMs / 1000f
                    ),
                    value = config.edgeLightingDurationMs.toFloat(),
                    range = 1000f..4000f,
                    steps = 5
                ) {
                    onUpdateConfig(
                        config.copy(edgeLightingDurationMs = it.toLong().coerceIn(1000L, 4000L))
                    )
                }
                Button(
                    enabled = config.edgeLightingEnabled && config.islandEnabled,
                    onClick = {
                        CoronaEventBus.triggerEdgeLight(Color.parseColor("#0A84FF"))
                    }
                ) {
                    Text(context.getString(R.string.appearance_edge_lighting_test))
                }
            }
        }
    }
}
@Composable
private fun StyleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    if (selected) {
        FilledTonalButton(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/core/bus/CoronaEventBus.kt
```kotlin
package com.xr232cg.corona.core.bus
import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.model.IslandAction
import com.xr232cg.corona.core.model.IslandActivity
import com.xr232cg.corona.core.model.SystemEventToast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
data class MediaState(
    val hasActiveSession: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val packageName: String = "",
    val sessionCount: Int = 0,
    val sessionActivity: PendingIntent? = null
)
data class NotificationReplyAction(
    val label: String,
    val remoteInput: RemoteInput,
    val actionIntent: PendingIntent
)
data class NotificationPayload(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val appIcon: Bitmap? = null,
    val bigPicture: Bitmap? = null,
    val isScreenshot: Boolean = false,
    val isClearable: Boolean = true,
    val replyAction: NotificationReplyAction? = null,
    val markReadIntent: PendingIntent? = null,
    val contentIntent: PendingIntent? = null,
    val actions: List<IslandAction> = emptyList()
)
data class BatteryState(
    val levelPct: Int = 100,
    val isCharging: Boolean = false,
    val isFastCharging: Boolean = false
)
data class EdgeLightEvent(
    val id: Long,
    val color: Int
)
enum class UnlockAnimState {
    NONE,
    SCANNING,
    UNLOCKED
}
enum class AssistantWaveState {
    NONE,
    LISTENING,
    SPEAKING
}
interface MediaControlDelegate {
    fun togglePlayPause()
    fun skipToNext()
    fun skipToPrevious()
    fun seekTo(positionMs: Long)
    fun switchSession(delta: Int)
}
interface NotificationActionDelegate {
    fun dismissSystemNotification(key: String)
}
object CoronaEventBus {
    private val _mediaState = MutableStateFlow(MediaState())
    val mediaState: StateFlow<MediaState> = _mediaState.asStateFlow()
    private val _activeNotification = MutableStateFlow<NotificationPayload?>(null)
    val activeNotification: StateFlow<NotificationPayload?> = _activeNotification.asStateFlow()
    private val _ongoingActivities = MutableStateFlow<List<IslandActivity>>(emptyList())
    val ongoingActivities: StateFlow<List<IslandActivity>> = _ongoingActivities.asStateFlow()
    private val _systemEventToast = MutableStateFlow<SystemEventToast?>(null)
    val systemEventToast: StateFlow<SystemEventToast?> = _systemEventToast.asStateFlow()
    private val _isLandscapeOrFullscreen = MutableStateFlow(false)
    val isLandscapeOrFullscreen: StateFlow<Boolean> = _isLandscapeOrFullscreen.asStateFlow()
    private val _batteryState = MutableStateFlow(BatteryState())
    val batteryState: StateFlow<BatteryState> = _batteryState.asStateFlow()
    private val _edgeLightEvent = MutableStateFlow<EdgeLightEvent?>(null)
    val edgeLightEvent: StateFlow<EdgeLightEvent?> = _edgeLightEvent.asStateFlow()
    private val _unlockAnimState = MutableStateFlow(UnlockAnimState.NONE)
    val unlockAnimState: StateFlow<UnlockAnimState> = _unlockAnimState.asStateFlow()
    private val _assistantWaveState = MutableStateFlow(AssistantWaveState.NONE)
    val assistantWaveState: StateFlow<AssistantWaveState> = _assistantWaveState.asStateFlow()
    private val _systemRecordingActive = MutableStateFlow(false)
    val systemRecordingActive: StateFlow<Boolean> = _systemRecordingActive.asStateFlow()
    private val _piePaused = MutableStateFlow(false)
    val piePaused: StateFlow<Boolean> = _piePaused.asStateFlow()
    private val _imeVisible = MutableStateFlow(false)
    val imeVisible: StateFlow<Boolean> = _imeVisible.asStateFlow()
    private val _imeHeightPx = MutableStateFlow(0)
    val imeHeightPx: StateFlow<Int> = _imeHeightPx.asStateFlow()
    @Volatile
    var mediaControlDelegate: MediaControlDelegate? = null
    @Volatile
    var notificationActionDelegate: NotificationActionDelegate? = null
    @Volatile
    var latestConfig: IslandConfig = IslandConfig()
    fun updateMediaState(state: MediaState) {
        _mediaState.value = state
    }
    fun postNotification(payload: NotificationPayload) {
        _activeNotification.value = payload
    }
    fun dismissNotification(key: String? = null) {
        val current = _activeNotification.value ?: return
        if (key == null || current.key == key) {
            _activeNotification.value = null
        }
    }
    fun upsertActivity(activity: IslandActivity) {
        val current = _ongoingActivities.value.filterNot { it.key == activity.key }
        _ongoingActivities.value = (current + activity).sortedWith(
            compareByDescending<IslandActivity> { it.type.priority }
                .thenByDescending { it.updatedAt }
        )
    }
    fun removeActivity(key: String) {
        val current = _ongoingActivities.value
        if (current.any { it.key == key }) {
            _ongoingActivities.value = current.filterNot { it.key == key }
        }
    }
    fun clearActivities() {
        if (_ongoingActivities.value.isNotEmpty()) {
            _ongoingActivities.value = emptyList()
        }
    }
    fun postSystemToast(toast: SystemEventToast) {
        _systemEventToast.value = toast
    }
    fun clearSystemToast(id: Long? = null) {
        val current = _systemEventToast.value ?: return
        if (id == null || current.id == id) {
            _systemEventToast.value = null
        }
    }
    fun updateLandscapeOrFullscreen(hidden: Boolean) {
        _isLandscapeOrFullscreen.value = hidden
    }
    fun updateBatteryState(state: BatteryState) {
        _batteryState.value = state
    }
    fun triggerEdgeLight(color: Int) {
        _edgeLightEvent.value = EdgeLightEvent(
            id = System.nanoTime(),
            color = color
        )
    }
    fun clearEdgeLight(id: Long? = null) {
        val current = _edgeLightEvent.value ?: return
        if (id == null || current.id == id) {
            _edgeLightEvent.value = null
        }
    }
    fun updateUnlockAnimState(state: UnlockAnimState) {
        _unlockAnimState.value = state
    }
    fun updateAssistantWaveState(state: AssistantWaveState) {
        _assistantWaveState.value = state
    }
    fun updateSystemRecordingActive(active: Boolean) {
        _systemRecordingActive.value = active
    }
    fun setPiePaused(paused: Boolean) {
        _piePaused.value = paused
    }
    fun updateImeState(visible: Boolean, heightPx: Int) {
        _imeVisible.value = visible
        _imeHeightPx.value = heightPx.coerceAtLeast(0)
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/services/UnifiedNotificationListener.kt
```kotlin
package com.xr232cg.corona.services
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.os.BundleCompat
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.NotificationActionDelegate
import com.xr232cg.corona.core.bus.NotificationPayload
import com.xr232cg.corona.core.bus.NotificationReplyAction
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.island.ActivityParser
class UnifiedNotificationListener : NotificationListenerService(), NotificationActionDelegate {
    companion object {
        private const val TAG_NOTIF = "CoronaNotif"
        private const val TAG_SKIP = "CoronaNotifSkip"
    }
    private data class AlertFingerprint(
        val title: String,
        val text: String,
        val postTime: Long
    )
    private var mediaMonitor: UnifiedMediaMonitor? = null
    private val alertedNotifications = HashMap<String, AlertFingerprint>()
    override fun onListenerConnected() {
        super.onListenerConnected()
        CoronaEventBus.notificationActionDelegate = this
        mediaMonitor = UnifiedMediaMonitor(this).also { it.start() }
        runCatching {
            activeNotifications?.forEach { sbn ->
                if (sbn.packageName != packageName) {
                    ActivityParser.parse(this, sbn)?.let { CoronaEventBus.upsertActivity(it) }
                }
            }
        }
    }
    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        cleanup()
    }
    override fun onDestroy() {
        super.onDestroy()
        cleanup()
    }
    private fun cleanup() {
        mediaMonitor?.stop()
        mediaMonitor = null
        alertedNotifications.clear()
        CoronaEventBus.clearActivities()
        if (CoronaEventBus.notificationActionDelegate === this) {
            CoronaEventBus.notificationActionDelegate = null
        }
    }
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return
        val notification = sbn.notification ?: return
        val flags = notification.flags
        val extras = notification.extras ?: return
        val ch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) notification.channelId.orEmpty() else ""
        val cat = notification.category.orEmpty()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val displayText = text.ifEmpty { subText }
        val hasTitle = title.isNotEmpty()
        val hasText = displayText.isNotEmpty()
        val hasCI = notification.contentIntent != null
        fun logSkip(reason: String, actionsCount: Int = 0) {
            Log.d(
                TAG_SKIP,
                "pkg=${sbn.packageName} key=${sbn.key} flags=$flags cat=$cat ch=$ch " +
                    "hasTitle=$hasTitle hasText=$hasText hasCI=$hasCI actions=$actionsCount reason=$reason"
            )
        }
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            logSkip("group_summary")
            return
        }
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) {
            logSkip("media_session_handled_by_monitor")
            return
        }
        val cfg = CoronaEventBus.latestConfig
        val isScreenshot = ActivityParser.isScreenshotCandidate(sbn, title, displayText)
        fun isFilteredOutByUser(isCriticalActivity: Boolean): Boolean {
            if (isCriticalActivity && cfg.notifFilterProtectCritical) return false
            val pkg = sbn.packageName
            return when (cfg.notifFilterMode) {
                "BLACKLIST" -> pkg in cfg.notifFilterPackages
                "WHITELIST" -> pkg !in cfg.notifFilterPackages
                else -> false
            }
        }
        val isQuickShare = ActivityParser.isQuickShareCandidate(sbn.packageName, ch, title, displayText, subText)
        val parsedResult = if (!isScreenshot) {
            ActivityParser.parseWithActions(this, sbn)
        } else {
            ActivityParser.ParseWithActionsResult(null, ActivityParser.extractActions(this, notification, sbn.packageName))
        }
        val parsedActivity = parsedResult.activity
        val actions = parsedResult.actions
        if (!isScreenshot) {
            if (parsedActivity != null) {
                // Quick Share / progress / critical activities always update without dedup or importance blocking
                val isCritical = parsedActivity.type == ActivityType.CALL ||
                    parsedActivity.type == ActivityType.TIMER ||
                    parsedActivity.type == ActivityType.RECORDING
                val bypassFilter = isCritical || isQuickShare || parsedActivity.type == ActivityType.DOWNLOAD
                if (!bypassFilter && isFilteredOutByUser(isCriticalActivity = false)) {
                    logSkip("filtered_${cfg.notifFilterMode.lowercase()}", actions.size)
                    CoronaEventBus.removeActivity(sbn.key)
                    return
                }
                CoronaEventBus.upsertActivity(parsedActivity)
                return
            } else {
                CoronaEventBus.removeActivity(sbn.key)
            }
            if (isFilteredOutByUser(isCriticalActivity = false)) {
                logSkip("filtered_${cfg.notifFilterMode.lowercase()}", actions.size)
                return
            }
            val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
            val isFgs = (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
            val hasMeaningfulContent = hasTitle || hasText || hasCI || actions.isNotEmpty()
            val isSystemUsbOrActionable = sbn.packageName == "android" && hasMeaningfulContent
            if (extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ||
                extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0
            ) {
                logSkip("progress_handled_by_activity", actions.size)
                return
            }
            if ((isOngoing || isFgs) && !isSystemUsbOrActionable && !(hasMeaningfulContent && (hasCI || actions.isNotEmpty()))) {
                logSkip("ongoing_or_fgs_without_action", actions.size)
                return
            }
        } else if (isFilteredOutByUser(isCriticalActivity = false)) {
            logSkip("filtered_${cfg.notifFilterMode.lowercase()}", actions.size)
            return
        }
        val ranking = Ranking()
        val hasRanking = currentRanking?.getRanking(sbn.key, ranking) == true
        if (!isScreenshot && hasRanking) {
            val isSystemActionable = sbn.packageName == "android" && (hasCI || actions.isNotEmpty())
            if (!isSystemActionable && ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) {
                logSkip("low_importance_${ranking.importance}", actions.size)
                return
            }
            if (!isSystemActionable && ranking.isAmbient) {
                logSkip("ambient", actions.size)
                return
            }
        }
        // 過濾過期或服務重連重播的舊通知（系統即時 USB/硬體選項通知放寬至 30s）
        val maxAgeMs = if (sbn.packageName == "android") 30_000L else 10_000L
        if (sbn.postTime > 0L && (System.currentTimeMillis() - sbn.postTime) > maxAgeMs) {
            logSkip("stale_post_time", actions.size)
            return
        }
        if (!hasTitle && !hasText && !isScreenshot) {
            logSkip("empty_title_and_text", actions.size)
            return
        }
        val bigPicture = if (isScreenshot || extras.containsKey(Notification.EXTRA_PICTURE) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && extras.containsKey(Notification.EXTRA_PICTURE_ICON))
        ) {
            extractBigPicture(extras)
        } else {
            null
        }
        if (isScreenshot) {
            val imp = if (hasRanking) ranking.importance else -1
            Log.d(
                TAG_NOTIF,
                "Screenshot candidate pkg=${sbn.packageName} id=${sbn.id} ch=$ch " +
                    "flags=$flags imp=$imp hasBigPic=${bigPicture != null} title='$title'"
            )
        }
        // 去重與 FLAG_ONLY_ALERT_ONCE 防重複彈出（截圖通知允許連拍更新）
        val prev = alertedNotifications[sbn.key]
        if (prev != null) {
            if (isScreenshot) {
                val timeDiff = kotlin.math.abs(sbn.postTime - prev.postTime)
                if (timeDiff <= 1000L && bigPicture == null && prev.title == title && prev.text == displayText) {
                    logSkip("dedup_screenshot", actions.size)
                    return
                }
            } else {
                if ((flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0) {
                    logSkip("only_alert_once", actions.size)
                    return
                }
                if (prev.title == title && prev.text == displayText) {
                    logSkip("dedup_same_content", actions.size)
                    return
                }
            }
        }
        val appName = runCatching {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(sbn.packageName)
        val appIcon = runCatching {
            val drawable = notification.smallIcon?.loadDrawable(this)
                ?: packageManager.getApplicationIcon(sbn.packageName)
            drawableToBitmap(drawable, 72)
        }.getOrNull()
        var replyAction: NotificationReplyAction? = null
        var markReadIntent: PendingIntent? = null
        actions.forEach { action ->
            if (replyAction == null && action.remoteInput != null) {
                replyAction = NotificationReplyAction(
                    label = action.title.ifBlank { "Reply" },
                    remoteInput = action.remoteInput,
                    actionIntent = action.actionIntent
                )
            }
            if (markReadIntent == null && isMarkReadTitle(action.title)) {
                markReadIntent = action.actionIntent
            }
        }
        alertedNotifications[sbn.key] = AlertFingerprint(title, displayText, sbn.postTime)
        CoronaEventBus.postNotification(
            NotificationPayload(
                key = sbn.key,
                packageName = sbn.packageName,
                appName = appName,
                title = title.ifEmpty { appName },
                text = displayText,
                postTime = sbn.postTime,
                appIcon = appIcon,
                bigPicture = bigPicture,
                isScreenshot = isScreenshot,
                isClearable = sbn.isClearable,
                replyAction = replyAction,
                markReadIntent = markReadIntent,
                contentIntent = notification.contentIntent,
                actions = actions
            )
        )
    }
    private fun extractBigPicture(extras: Bundle): Bitmap? {
        val raw = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val icon = BundleCompat.getParcelable(extras, Notification.EXTRA_PICTURE_ICON, Icon::class.java)
                val drawable = icon?.loadDrawable(this)
                if (drawable != null) {
                    val w = drawable.intrinsicWidth.coerceIn(1, 640)
                    val h = drawable.intrinsicHeight.coerceIn(1, 640)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, w, h)
                    drawable.draw(canvas)
                    return@runCatching bmp
                }
            }
            @Suppress("DEPRECATION")
            BundleCompat.getParcelable(extras, Notification.EXTRA_PICTURE, Bitmap::class.java)
        }.getOrNull() ?: return null
        return scaleMaxSide(raw, 640)
    }
    private fun scaleMaxSide(src: Bitmap, maxSide: Int): Bitmap {
        if (src.width <= maxSide && src.height <= maxSide) return src
        val ratio = minOf(maxSide.toFloat() / src.width, maxSide.toFloat() / src.height)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null) {
            alertedNotifications.remove(sbn.key)
            CoronaEventBus.removeActivity(sbn.key)
            CoronaEventBus.dismissNotification(sbn.key)
        }
    }
    override fun dismissSystemNotification(key: String) {
        try {
            cancelNotification(key)
        } catch (_: Exception) {
        }
    }
    private fun isMarkReadTitle(title: String): Boolean {
        val lower = title.lowercase()
        return lower.contains("已讀") || lower.contains("read")
    }
    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/island/ActivityParser.kt
```kotlin
package com.xr232cg.corona.island
import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextClock
import android.widget.TextView
import com.xr232cg.corona.R
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandAction
import com.xr232cg.corona.core.model.IslandActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
object ActivityParser {
    private const val TAG_TIMER = "CoronaTimer"
    private const val TAG_CALL = "CoronaCall"
    private const val TAG_QUICK_SHARE = "CoronaQuickShare"
    private val CLOCK_PACKAGES = setOf(
        "com.sec.android.app.clockpackage",
        "com.google.android.deskclock",
        "com.android.deskclock"
    )
    val VOIP_PACKAGES = setOf(
        "com.discord",
        "jp.naver.line.android",
        "com.instagram.android"
    )
    private val DELIVERY_PACKAGES = setOf(
        "com.ubercab.eats",
        "com.global.foodpanda.android",
        "com.foodpanda.android"
    )
    private val RECORDING_PACKAGES = setOf(
        "com.sec.android.app.voicenote",
        "com.google.android.apps.recorder"
    )
    private val RECORDING_KEYWORDS = listOf(
        "錄音", "recording", "voice recorder", "錄製中", "voice note", "sound recorder"
    )
    private val QUICK_SHARE_PACKAGES = setOf(
        "com.samsung.android.app.sharelive",
        "com.samsung.android.aware.service",
        "com.samsung.android.allshare.service.fileshare"
    )
    private val QUICK_SHARE_KEYWORDS = listOf(
        "quick_share", "quick share", "快速分享", "nearby share", "nearby",
        "鄰近分享", "傳輸中", "傳送中", "接收中", "正在傳送", "正在接收",
        "sending", "receiving"
    )
    private val SKIPPED_TIME_RES_NAMES = setOf("time", "header_time", "when")
    private val CALL_KEYWORDS = listOf(
        "通話中", "來電", "ongoing call", "calling", "in call",
        "語音", "視訊", "通話", "voice", "video call", "audio call",
        "connected", "ringing", "響鈴", "正在通話"
    )
    private val CALL_ACTION_KEYWORDS = listOf(
        "掛斷", "結束", "靜音", "接聽", "拒接",
        "hang up", "decline", "answer", "leave", "disconnect", "mute"
    )
    private val DELIVERY_KEYWORDS = listOf("外送", "送達", "取餐", "外送員", "delivering", "arriving")
    private val TIMER_KEYWORDS = listOf("計時器", "timer", "碼表", "stopwatch", "倒數", "鬧鐘", "alarm")
    private val PAUSED_KEYWORDS = listOf("暫停", "paused", "pause")
    private val CLOCK_TIME_GUARD_KEYWORDS = listOf(
        "鬧鐘", "alarm", "響起", "結束", "ends", "until", "am", "pm", "上午", "下午"
    )
    private val TIME_REGEX = Regex("""\b(\d{1,2}):(\d{2})(?::(\d{2}))?\b""")
    private val HMS_REGEX = Regex("""\b(\d{1,2}):(\d{2}):(\d{2})\b""")
    private val PERCENT_REGEX = Regex("""\b(\d{1,3})\s*%""")
    private val FILE_COUNT_REGEX = Regex("""\b(\d{1,4})\s*/\s*(\d{1,4})\b""")
    private val SIZE_RATIO_REGEX = Regex(
        """(\d+(?:\.\d+)?)\s*(b|kb|mb|gb)\s*/\s*(\d+(?:\.\d+)?)\s*(b|kb|mb|gb)""",
        RegexOption.IGNORE_CASE
    )
    private data class ProgressTriple(
        val progress: Int,
        val max: Int,
        val indeterminate: Boolean,
        val source: String
    )
    private data class TimerParseResult(
        val targetEpochMs: Long = 0L,
        val isCountDown: Boolean = false,
        val isPaused: Boolean = false,
        val displayTimeText: String = "",
        val source: String = "REJECTED",
        val rawChronoBase: Long = 0L,
        val skippedTextClocks: Int = 0
    )
    data class ParseWithActionsResult(
        val activity: IslandActivity?,
        val actions: List<IslandAction>
    )
    private data class RemoteViewsCandidate(
        val label: String,
        val rv: android.widget.RemoteViews
    )
    fun isQuickShareCandidate(
        pkg: String,
        channelId: String,
        title: String,
        text: String,
        subText: String
    ): Boolean {
        if (pkg in QUICK_SHARE_PACKAGES) return true
        val combinedLower = "$channelId $title $text $subText".lowercase(Locale.ROOT)
        if (pkg == "com.google.android.gms") {
            return QUICK_SHARE_KEYWORDS.any { combinedLower.contains(it) } ||
                combinedLower.contains("share")
        }
        return QUICK_SHARE_KEYWORDS.any { combinedLower.contains(it) }
    }
    fun isScreenshotCandidate(sbn: StatusBarNotification, title: String, text: String): Boolean {
        val flags = sbn.notification?.flags ?: 0
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false
        val pkg = sbn.packageName.orEmpty()
        if (pkg == "com.samsung.android.app.smartcapture") return true
        if (pkg == "com.android.systemui") {
            val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                sbn.notification?.channelId.orEmpty()
            } else ""
            val tag = sbn.tag.orEmpty()
            val combined = "$channelId $tag $title $text".lowercase(Locale.ROOT)
            return combined.contains("screenshot") ||
                combined.contains("截圖") ||
                combined.contains("螢幕擷取")
        }
        return false
    }
    fun extractActions(context: Context, notification: Notification, pkg: String): List<IslandAction> {
        val rawActions = notification.actions ?: return emptyList()
        val pkgContext = runCatching {
            context.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
        }.getOrDefault(context)
        return rawActions.mapNotNull { action ->
            val pendingIntent = action.actionIntent ?: return@mapNotNull null
            val iconBitmap = runCatching {
                val drawable = action.getIcon()?.loadDrawable(pkgContext)
                    ?: action.getIcon()?.loadDrawable(context)
                drawable?.let { d ->
                    val size = 48
                    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    d.setBounds(0, 0, size, size)
                    d.draw(canvas)
                    bmp
                }
            }.getOrNull()
            val semantic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                action.semanticAction
            } else 0
            val contextual = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                action.isContextual
            } else false
            val authReq = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                action.isAuthenticationRequired
            } else false
            IslandAction(
                title = action.title?.toString()?.trim().orEmpty(),
                icon = iconBitmap,
                actionIntent = pendingIntent,
                remoteInput = action.remoteInputs?.firstOrNull(),
                semanticAction = semantic,
                isContextual = contextual,
                isAuthenticationRequired = authReq
            )
        }
    }
    fun parse(context: Context, sbn: StatusBarNotification): IslandActivity? =
        parseWithActions(context, sbn).activity
    fun parseWithActions(context: Context, sbn: StatusBarNotification): ParseWithActionsResult {
        val notification = sbn.notification ?: return ParseWithActionsResult(null, emptyList())
        val flags = notification.flags
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return ParseWithActionsResult(null, emptyList())
        val extras = notification.extras ?: return ParseWithActionsResult(null, emptyList())
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return ParseWithActionsResult(null, emptyList())
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val text = bigText.ifEmpty { normalText }
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()?.trim().orEmpty()
        val pkg = sbn.packageName.orEmpty()
        val actions = extractActions(context, notification, pkg)
        if (isScreenshotCandidate(sbn, title, text)) return ParseWithActionsResult(null, actions)
        val usesChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        val isCountDownExtra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        } else {
            false
        }
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification.channelId.orEmpty()
        } else ""
        val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        val isQuickSharePkgOrText = isQuickShareCandidate(pkg, channelId, title, text, subText)
        var progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        var progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        var indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        var progressSource = if (progressMax > 0 || indeterminate) "EXTRAS" else "NONE"
        if (progressMax <= 0 && !indeterminate) {
            val textProgress = parseProgressFromText("$title $text $subText $infoText")
            if (textProgress != null) {
                progress = textProgress.progress
                progressMax = textProgress.max
                indeterminate = textProgress.indeterminate
                progressSource = textProgress.source
            }
        }
        if (progressMax <= 0 && !indeterminate && isQuickSharePkgOrText) {
            val rvProgress = parseProgressFromRemoteViews(context, notification, pkg)
            if (rvProgress != null) {
                progress = rvProgress.progress
                progressMax = rvProgress.max
                indeterminate = rvProgress.indeterminate
                progressSource = rvProgress.source
            }
        }
        if (isQuickSharePkgOrText) {
            Log.d(
                TAG_QUICK_SHARE,
                "pkg=$pkg ch=$channelId flags=$flags prog=$progress/$progressMax indet=$indeterminate " +
                    "src=$progressSource title='$title' text='$text' sub='$subText'"
            )
        }
        val isOngoingOrFgs = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        if (pkg in VOIP_PACKAGES && isOngoingOrFgs) {
            val actionTitles = actions.map { it.title }
            Log.d(
                TAG_CALL,
                "pkg=$pkg ch=$channelId cat=${notification.category} template='$template' " +
                    "flags=$flags showChrono=$usesChronometer when=${notification.`when`} " +
                    "title='$title' text='$text' actions=$actionTitles"
            )
        }
        val type = classifyType(
            notification = notification,
            pkg = pkg,
            channelId = channelId,
            title = title,
            text = text,
            subText = subText,
            usesChronometer = usesChronometer,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate,
            template = template,
            actions = actions
        ) ?: return ParseWithActionsResult(null, actions)
        val timerResult = if (type == ActivityType.TIMER || type == ActivityType.CALL || type == ActivityType.RECORDING) {
            resolveTimerOrCallTiming(
                context = context,
                notification = notification,
                type = type,
                pkg = pkg,
                channelId = channelId,
                postTime = sbn.postTime,
                usesChronometer = usesChronometer,
                isCountDownExtra = isCountDownExtra,
                title = title,
                text = text,
                subText = subText,
                actions = actions
            )
        } else {
            TimerParseResult()
        }
        val icon = loadSmallIconBitmap(context, notification, pkg)
        val (badgeText, badgeResId) = buildBadge(
            type = type,
            title = title,
            text = text,
            subText = subText,
            timer = timerResult,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate
        )
        val resolvedTitle = when {
            title.isNotBlank() -> title
            isQuickSharePkgOrText -> subText.ifBlank { bigText.ifBlank { "Quick Share" } }
            else -> title
        }
        val titleResId = if (resolvedTitle.isEmpty()) ActivityType.defaultTitleRes(type) else 0
        val accentColor = if (isQuickSharePkgOrText && type == ActivityType.DOWNLOAD) {
            android.graphics.Color.parseColor("#0A84FF")
        } else {
            ActivityType.defaultAccentColor(type)
        }
        val activity = IslandActivity(
            key = sbn.key,
            packageName = pkg,
            type = type,
            title = resolvedTitle,
            titleResId = titleResId,
            subtitle = text.ifEmpty { subText },
            badgeText = badgeText,
            badgeResId = badgeResId,
            icon = icon,
            progress = progress,
            progressMax = progressMax,
            indeterminate = indeterminate,
            chronometerTargetEpochMs = timerResult.targetEpochMs,
            isCountDown = timerResult.isCountDown,
            isPaused = timerResult.isPaused,
            displayTimeText = timerResult.displayTimeText,
            accentColor = accentColor,
            contentIntent = notification.contentIntent,
            actions = actions,
            updatedAt = System.currentTimeMillis()
        )
        return ParseWithActionsResult(activity, actions)
    }
    private fun classifyType(
        notification: Notification,
        pkg: String,
        channelId: String,
        title: String,
        text: String,
        subText: String,
        usesChronometer: Boolean,
        progress: Int,
        progressMax: Int,
        indeterminate: Boolean,
        template: String,
        actions: List<IslandAction>
    ): ActivityType? {
        val category = notification.category
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isFgs = (notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        val isOngoingOrFgs = isOngoing || isFgs
        val combinedLower = "$channelId $title $text $subText".lowercase(Locale.ROOT)
        val hasCallSemanticAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            actions.any { it.semanticAction == Notification.Action.SEMANTIC_ACTION_CALL }
        } else false
        val hasCallActionKeyword = actions.any { act ->
            val t = act.title.lowercase(Locale.ROOT)
            CALL_ACTION_KEYWORDS.any { t.contains(it) }
        }
        // 1. 通話（含 Discord / LINE / Instagram VoIP 通話）
        if (category == Notification.CATEGORY_CALL ||
            template.contains("CallStyle", ignoreCase = true) ||
            hasCallSemanticAction ||
            (pkg in VOIP_PACKAGES && isOngoingOrFgs &&
                (CALL_KEYWORDS.any { combinedLower.contains(it) } || hasCallActionKeyword)) ||
            (usesChronometer && CALL_KEYWORDS.any { combinedLower.contains(it) })
        ) {
            return ActivityType.CALL
        }
        // 1.5 錄音狀態（三星語音錄製 / Google Recorder / 其他錄音 App）
        if (isOngoingOrFgs && (
                pkg in RECORDING_PACKAGES ||
                    RECORDING_KEYWORDS.any { combinedLower.contains(it) }
                ) &&
            !combinedLower.contains("已儲存") && !combinedLower.contains("saved")
        ) {
            return ActivityType.RECORDING
        }
        // 2. 計時器 / 碼表 / 鬧鐘
        if (category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_STOPWATCH ||
            (pkg in CLOCK_PACKAGES && (isOngoingOrFgs || usesChronometer || TIMER_KEYWORDS.any { combinedLower.contains(it) })) ||
            (usesChronometer && isOngoing)
        ) {
            return ActivityType.TIMER
        }
        // 3. 導航
        if (category == Notification.CATEGORY_NAVIGATION ||
            (pkg == "com.google.android.apps.maps" && isOngoing)
        ) {
            return ActivityType.NAVIGATION
        }
        // 4. 外送進度
        val hasProgress = (progressMax > 0 && progress in 0 until progressMax) || indeterminate
        if ((pkg in DELIVERY_PACKAGES && (isOngoing || hasProgress)) ||
            ((isOngoing || hasProgress) && DELIVERY_KEYWORDS.any { combinedLower.contains(it) })
        ) {
            return ActivityType.DELIVERY
        }
        // 5. Quick Share / 下載 / 傳輸進度
        val isQuickShare = isQuickShareCandidate(pkg, channelId, title, text, subText)
        if (hasProgress || (isOngoingOrFgs && isQuickShare) || (isQuickShare && progressMax > 0)) {
            return ActivityType.DOWNLOAD
        }
        return null
    }
    private fun resolveTimerOrCallTiming(
        context: Context,
        notification: Notification,
        type: ActivityType,
        pkg: String,
        channelId: String,
        postTime: Long,
        usesChronometer: Boolean,
        isCountDownExtra: Boolean,
        title: String,
        text: String,
        subText: String,
        actions: List<IslandAction>
    ): TimerParseResult {
        val combined = "$channelId $title $text $subText".lowercase(Locale.ROOT)
        val isPausedText = PAUSED_KEYWORDS.any { combined.contains(it) }
        val now = System.currentTimeMillis()
        val isClockPkg = pkg in CLOCK_PACKAGES
        val isAlarmCategory = notification.category == Notification.CATEGORY_ALARM
        val inferredCountDown = type == ActivityType.TIMER && !isAlarmCategory && (
            isCountDownExtra ||
                combined.contains("計時器") ||
                combined.contains("timer") ||
                combined.contains("倒數")
            )
        val whenMatchesPostTime = notification.`when` > 0L && postTime > 0L &&
            abs(notification.`when` - postTime) <= 1500L
        var targetEpochMs = 0L
        var source = "REJECTED"
        var rawChronoBase = 0L
        var skippedTextClocks = 0
        // Standard Extras only when EXTRA_SHOW_CHRONOMETER == true
        if (usesChronometer && notification.`when` > 0L) {
            if (isCountDownExtra) {
                if (notification.`when` > now - 60_000L && !whenMatchesPostTime) {
                    targetEpochMs = notification.`when`
                    source = "EXTRAS_CHRONO"
                }
            } else {
                targetEpochMs = notification.`when`
                source = "EXTRAS_CHRONO"
            }
        }
        var isCountDown = inferredCountDown
        var isPaused = isPausedText
        var displayTimeText = ""
        val needsRemoteFallback = isClockPkg && (
            targetEpochMs == 0L ||
                (isCountDown && targetEpochMs <= now) ||
                whenMatchesPostTime ||
                isPaused
            )
        if (needsRemoteFallback || ((type == ActivityType.CALL || type == ActivityType.RECORDING) && targetEpochMs == 0L)) {
            val rvResult = parseFromRemoteViews(
                context = context,
                notification = notification,
                pkg = pkg,
                defaultCountDown = isCountDown,
                logActions = isClockPkg && actions.isEmpty()
            )
            if (rvResult != null) {
                skippedTextClocks += rvResult.skippedTextClocks
                if (rvResult.rawChronoBase > 0L) rawChronoBase = rvResult.rawChronoBase
                if (rvResult.targetEpochMs > 0L) {
                    targetEpochMs = rvResult.targetEpochMs
                    source = rvResult.source
                } else if (rvResult.displayTimeText.isNotBlank() && source == "REJECTED") {
                    source = rvResult.source
                }
                if (rvResult.displayTimeText.isNotBlank()) displayTimeText = rvResult.displayTimeText
                isCountDown = rvResult.isCountDown || isCountDown
                isPaused = rvResult.isPaused || isPaused
            }
        }
        val isClockTimeGuarded = isAlarmCategory ||
            CLOCK_TIME_GUARD_KEYWORDS.any { combined.contains(it) }
        if (displayTimeText.isBlank() && !isClockTimeGuarded && (targetEpochMs == 0L || isPaused)) {
            val match = findSafeTimerTextMatch("$title $text $subText", isPaused)
            if (match != null) {
                val parsedMs = parseMatchedDurationMs(match)
                displayTimeText = match.value
                source = "RV_TEXT"
                if (!isPaused && parsedMs > 0L && isCountDown) {
                    targetEpochMs = now + parsedMs
                }
            }
        }
        // 倒數超時防呆：clamp 至 now 並顯示 00:00
        if (isCountDown && targetEpochMs > 0L && targetEpochMs <= now) {
            targetEpochMs = now
            displayTimeText = "00:00"
        }
        if (isClockPkg) {
            val elapsedNow = SystemClock.elapsedRealtime()
            val remainingSec = if (targetEpochMs > 0L && isCountDown) {
                ((targetEpochMs - now).coerceAtLeast(0L) / 1000L)
            } else {
                0L
            }
            Log.d(
                TAG_TIMER,
                "pkg=$pkg ch=$channelId source=$source showChrono=$usesChronometer isCountDown=$isCountDown " +
                    "postTime=$postTime notifWhen=${notification.`when`} nowEpoch=$now elapsedNow=$elapsedNow " +
                    "rawChronoBase=$rawChronoBase targetEpoch=$targetEpochMs remainingSec=$remainingSec " +
                    "skippedClockNodes=$skippedTextClocks paused=$isPaused disp='$displayTimeText'"
            )
        }
        return TimerParseResult(
            targetEpochMs = targetEpochMs,
            isCountDown = isCountDown,
            isPaused = isPaused,
            displayTimeText = displayTimeText,
            source = source,
            rawChronoBase = rawChronoBase,
            skippedTextClocks = skippedTextClocks
        )
    }
    @Suppress("DEPRECATION")
    private fun formatNonBitmapExtras(notification: Notification): String {
        val extras = notification.extras ?: return ""
        return extras.keySet().mapNotNull { key ->
            val value = extras.get(key)
            if (value is Bitmap) null else "$key=$value"
        }.joinToString(", ")
    }
    @Suppress("DEPRECATION")
    private fun parseFromRemoteViews(
        context: Context,
        notification: Notification,
        pkg: String,
        defaultCountDown: Boolean,
        logActions: Boolean
    ): TimerParseResult? {
        val pkgContext = runCatching {
            context.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
        }.onFailure {
            Log.w(TAG_TIMER, "createPackageContext failed for pkg=$pkg", it)
        }.getOrDefault(context)
        val candidates = mutableListOf<RemoteViewsCandidate>()
        notification.bigContentView?.let { candidates.add(RemoteViewsCandidate("bigContentView", it)) }
        notification.contentView?.let { candidates.add(RemoteViewsCandidate("contentView", it)) }
        notification.headsUpContentView?.let { candidates.add(RemoteViewsCandidate("headsUpContentView", it)) }
        if (candidates.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                val builder = Notification.Builder.recoverBuilder(pkgContext, notification)
                builder.createBigContentView()?.let { candidates.add(RemoteViewsCandidate("recoveredBig", it)) }
                builder.createContentView()?.let { candidates.add(RemoteViewsCandidate("recoveredContent", it)) }
                builder.createHeadsUpContentView()?.let { candidates.add(RemoteViewsCandidate("recoveredHeadsUp", it)) }
            }.onFailure {
                Log.w(TAG_TIMER, "recoverBuilder failed for pkg=$pkg", it)
            }
        }
        if (candidates.isEmpty()) return null
        val isClockTimeGuarded = notification.category == Notification.CATEGORY_ALARM
        var bestTextCandidate: TimerParseResult? = null
        for (candidate in candidates) {
            val result = runCatching {
                val host = FrameLayout(pkgContext)
                val inflated = try {
                    candidate.rv.apply(pkgContext, host)
                } catch (e: Throwable) {
                    Log.w(TAG_TIMER, "rv.apply with pkgContext failed (${candidate.label}), fallback to base context", e)
                    candidate.rv.apply(context, FrameLayout(context))
                }
                val chronos = mutableListOf<Chronometer>()
                val visibleTexts = mutableListOf<String>()
                val hiddenTexts = mutableListOf<String>()
                val rvButtonLabels = mutableListOf<String>()
                val skippedCount = intArrayOf(0)
                val nodeLogs = mutableListOf<String>()
                collectViews(inflated, chronos, visibleTexts, hiddenTexts, rvButtonLabels, skippedCount, nodeLogs)
                val skippedTextClocks = skippedCount[0]
                Log.d(
                    TAG_TIMER,
                    "RV[${candidate.label}] nodes=$nodeLogs skippedClockNodes=$skippedTextClocks"
                )
                if (logActions && rvButtonLabels.isNotEmpty()) {
                    Log.d(TAG_TIMER, "RV[${candidate.label}] buttons=$rvButtonLabels")
                }
                val now = System.currentTimeMillis()
                val elapsedNow = SystemClock.elapsedRealtime()
                val hasPositiveTimeText = visibleTexts.any { t ->
                    findSafeTimerTextMatch(t, isPaused = false) != null
                }
                // 優先掃描所有 Chronometer，不提早中斷，偏好 VISIBLE 且有效的正數時間
                var bestChrono: TimerParseResult? = null
                for (c in chronos) {
                    val isVisible = c.visibility == View.VISIBLE
                    val baseElapsed = c.base
                    val countDown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        c.isCountDown
                    } else {
                        defaultCountDown
                    }
                    val diffMs = baseElapsed - elapsedNow
                    val epochMs = now + diffMs
                    val textStr = c.text?.toString().orEmpty()
                    if (!isVisible) continue
                    if (baseElapsed <= 0L) continue
                    if (countDown && diffMs <= -60_000L) continue
                    if (textStr == "00:00" && hasPositiveTimeText) continue
                    val candidateRes = TimerParseResult(
                        targetEpochMs = epochMs,
                        isCountDown = countDown,
                        isPaused = false,
                        displayTimeText = if (textStr == "00:00") "" else textStr,
                        source = "RV_CHRONO",
                        rawChronoBase = baseElapsed,
                        skippedTextClocks = skippedTextClocks
                    )
                    if (textStr != "00:00") {
                        return@runCatching candidateRes
                    }
                    if (bestChrono == null) {
                        bestChrono = candidateRes
                    }
                }
                if (bestChrono != null) return@runCatching bestChrono
                // 次之掃描可見 TextView 中的時間格式（已跳過 TextClock / DateTimeView / time resId）
                val joinedLower = visibleTexts.joinToString(" ").lowercase(Locale.ROOT)
                val paused = PAUSED_KEYWORDS.any { joinedLower.contains(it) }
                val guarded = isClockTimeGuarded || CLOCK_TIME_GUARD_KEYWORDS.any { joinedLower.contains(it) }
                for (t in visibleTexts) {
                    val match = findSafeTimerTextMatch(t, isPaused = paused)
                    if (match != null) {
                        val parsedMs = parseMatchedDurationMs(match)
                        val target = if (!guarded && !paused && defaultCountDown && parsedMs > 0L) {
                            now + parsedMs
                        } else {
                            0L
                        }
                        val textRes = TimerParseResult(
                            targetEpochMs = target,
                            isCountDown = defaultCountDown,
                            isPaused = paused,
                            displayTimeText = match.value,
                            source = "RV_TEXT",
                            skippedTextClocks = skippedTextClocks
                        )
                        if (target > 0L) {
                            return@runCatching textRes
                        }
                        if (bestTextCandidate == null) {
                            bestTextCandidate = textRes
                        }
                    }
                }
                if (skippedTextClocks > 0 && bestTextCandidate == null) {
                    TimerParseResult(source = "REJECTED", skippedTextClocks = skippedTextClocks)
                } else {
                    null
                }
            }.onFailure {
                Log.w(TAG_TIMER, "RV[${candidate.label}] RemoteViews parse failed", it)
            }.getOrNull()
            if (result != null) return result
        }
        return bestTextCandidate
    }
    private fun findSafeTimerTextMatch(input: String, isPaused: Boolean): MatchResult? {
        if (input.isBlank()) return null
        val lower = input.lowercase(Locale.ROOT)
        // Prefer HH:MM:SS
        HMS_REGEX.find(input)?.let { hms ->
            if (hms.value != "00:00:00") return hms
        }
        // Fallback to MM:SS with wall-clock guards
        val mmss = TIME_REGEX.find(input) ?: return null
        if (mmss.value == "00:00") return null
        if (CLOCK_TIME_GUARD_KEYWORDS.any { lower.contains(it) }) return null
        if (!isPaused) {
            val nowHHmm = SimpleDateFormat("HH:mm", Locale.US).format(Date())
            val nowHmm = SimpleDateFormat("H:mm", Locale.US).format(Date())
            if (mmss.value == nowHHmm || mmss.value == nowHmm) {
                return null
            }
        }
        return mmss
    }
    private fun parseProgressFromText(combined: String): ProgressTriple? {
        if (combined.isBlank()) return null
        PERCENT_REGEX.find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { pct ->
            if (pct in 0..100) return ProgressTriple(pct, 100, false, "TEXT_PCT")
        }
        SIZE_RATIO_REGEX.find(combined)?.let { m ->
            val cur = toBytes(m.groupValues[1].toDoubleOrNull() ?: 0.0, m.groupValues[2])
            val tot = toBytes(m.groupValues[3].toDoubleOrNull() ?: 0.0, m.groupValues[4])
            if (tot > 0.0) {
                val pct = ((cur / tot) * 100.0).toInt().coerceIn(0, 100)
                return ProgressTriple(pct, 100, false, "TEXT_SIZE")
            }
        }
        FILE_COUNT_REGEX.find(combined)?.let { m ->
            val cur = m.groupValues[1].toIntOrNull() ?: 0
            val tot = m.groupValues[2].toIntOrNull() ?: 0
            if (tot in 1..1000 && cur in 0..tot) {
                return ProgressTriple(cur, tot, false, "TEXT_COUNT")
            }
        }
        return null
    }
    private fun toBytes(value: Double, unit: String): Double = when (unit.lowercase(Locale.ROOT)) {
        "kb" -> value * 1024.0
        "mb" -> value * 1024.0 * 1024.0
        "gb" -> value * 1024.0 * 1024.0 * 1024.0
        else -> value
    }
    @Suppress("DEPRECATION")
    private fun parseProgressFromRemoteViews(
        context: Context,
        notification: Notification,
        pkg: String
    ): ProgressTriple? {
        val pkgContext = runCatching {
            context.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY)
        }.getOrDefault(context)
        val rvList = listOfNotNull(notification.bigContentView, notification.contentView)
        for (rv in rvList) {
            val found = runCatching {
                val inflated = try {
                    rv.apply(pkgContext, FrameLayout(pkgContext))
                } catch (_: Throwable) {
                    rv.apply(context, FrameLayout(context))
                }
                findProgressBar(inflated)
            }.getOrNull()
            if (found != null) return found
        }
        return null
    }
    private fun findProgressBar(view: View): ProgressTriple? {
        if (view is ProgressBar && view.visibility == View.VISIBLE) {
            return if (view.isIndeterminate) {
                ProgressTriple(-1, 0, true, "RV_PROGRESSBAR_INDET")
            } else if (view.max > 0) {
                ProgressTriple(view.progress.coerceIn(0, view.max), view.max, false, "RV_PROGRESSBAR")
            } else null
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findProgressBar(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }
    private fun safeResEntryName(view: View): String {
        val id = view.id
        if (id == View.NO_ID) return ""
        return runCatching { view.resources.getResourceEntryName(id) }.getOrDefault("")
    }
    private fun collectViews(
        view: View,
        chronos: MutableList<Chronometer>,
        visibleTexts: MutableList<String>,
        hiddenTexts: MutableList<String>,
        buttonLabels: MutableList<String>,
        skippedTextClocks: IntArray,
        nodeLogs: MutableList<String>
    ) {
        val className = view.javaClass.name
        val resName = safeResEntryName(view)
        if (view is TextClock || className.contains("DateTimeView")) {
            skippedTextClocks[0] += 1
            if (nodeLogs.size < 16) nodeLogs.add("SKIP($className,$resName,vis=${view.visibility})")
            return
        }
        when (view) {
            is Chronometer -> {
                chronos.add(view)
                if (nodeLogs.size < 16) {
                    nodeLogs.add("Chrono($resName,vis=${view.visibility},base=${view.base},txt='${view.text}')")
                }
            }
            is Button -> {
                val str = view.text?.toString()?.trim().orEmpty()
                if (str.isNotEmpty() && view.visibility == View.VISIBLE) {
                    buttonLabels.add(str)
                    visibleTexts.add(str)
                }
            }
            is TextView -> {
                if (resName in SKIPPED_TIME_RES_NAMES) {
                    skippedTextClocks[0] += 1
                    if (nodeLogs.size < 16) nodeLogs.add("SKIP_TIME_ID($resName,txt='${view.text}')")
                    return
                }
                val str = view.text?.toString()?.trim().orEmpty()
                if (str.isNotEmpty()) {
                    if (view.visibility == View.VISIBLE) {
                        visibleTexts.add(str)
                        if (nodeLogs.size < 16) nodeLogs.add("TV($resName,txt='$str')")
                    } else {
                        hiddenTexts.add(str)
                    }
                }
            }
            is ViewGroup -> {
                for (i in 0 until view.childCount) {
                    collectViews(view.getChildAt(i), chronos, visibleTexts, hiddenTexts, buttonLabels, skippedTextClocks, nodeLogs)
                }
            }
        }
    }
    private fun parseMatchedDurationMs(match: MatchResult): Long {
        val g1 = match.groupValues[1].toLongOrNull() ?: 0L
        val g2 = match.groupValues[2].toLongOrNull() ?: 0L
        val g3 = match.groupValues[3].toLongOrNull()
        return if (g3 != null) {
            ((g1 * 3600L) + (g2 * 60L) + g3) * 1000L
        } else {
            ((g1 * 60L) + g2) * 1000L
        }
    }
    private fun buildBadge(
        type: ActivityType,
        title: String,
        text: String,
        subText: String,
        timer: TimerParseResult,
        progress: Int,
        progressMax: Int,
        indeterminate: Boolean
    ): Pair<String, Int> {
        return when (type) {
            ActivityType.CALL, ActivityType.RECORDING, ActivityType.TIMER -> {
                when {
                    timer.isPaused && timer.displayTimeText.isNotBlank() -> timer.displayTimeText to 0
                    timer.targetEpochMs > 0L ->
                        formatChronometer(timer.targetEpochMs, timer.isCountDown) to 0
                    timer.displayTimeText.isNotBlank() -> timer.displayTimeText to 0
                    timer.isPaused -> "" to R.string.activity_paused
                    else -> subText.ifEmpty { title }.take(8) to 0
                }
            }
            ActivityType.NAVIGATION -> {
                val candidate = "$title $text $subText"
                val found = Regex("""\d+\s*(?:m|km|公尺|公里|分鐘|min)""", RegexOption.IGNORE_CASE)
                    .find(candidate)?.value?.replace(" ", "")
                when {
                    !found.isNullOrBlank() -> found to 0
                    subText.isNotBlank() -> subText.take(8) to 0
                    else -> "" to R.string.activity_nav_short
                }
            }
            ActivityType.DELIVERY -> {
                when {
                    progressMax > 0 && progress in 0..progressMax -> "${(progress * 100 / progressMax)}%" to 0
                    subText.isNotBlank() -> subText.take(8) to 0
                    else -> "" to R.string.activity_delivery_short
                }
            }
            ActivityType.DOWNLOAD -> {
                when {
                    progressMax > 0 && progress in 0..progressMax -> "${(progress * 100 / progressMax)}%" to 0
                    indeterminate -> "" to R.string.activity_download_short
                    else -> "" to 0
                }
            }
            ActivityType.MEDIA -> "" to 0
        }
    }
    fun formatChronometer(targetEpochMs: Long, isCountDown: Boolean): String {
        val now = System.currentTimeMillis()
        val totalSec = if (isCountDown) {
            val remaining = (targetEpochMs - now).coerceAtLeast(0L)
            ceil(remaining / 1000.0).toLong().coerceAtLeast(0L)
        } else {
            val elapsed = (now - targetEpochMs).coerceAtLeast(0L)
            (elapsed / 1000L).coerceAtLeast(0L)
        }
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
    private fun loadSmallIconBitmap(context: Context, notification: Notification, pkg: String): Bitmap? {
        return runCatching {
            val drawable = notification.smallIcon?.loadDrawable(context)
                ?: context.packageManager.getApplicationIcon(pkg)
            val size = 72
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/core/data/IslandConfigStore.kt
```kotlin
package com.xr232cg.corona.core.data
import android.content.Context
import android.graphics.Color
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xr232cg.corona.core.i18n.CoronaLocale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
private val Context.dataStore by preferencesDataStore(name = "corona_settings")
data class IslandConfig(
    val offsetX: Float = 0f,
    val offsetY: Float = 10f,
    val widthDp: Float = 116f,
    val heightDp: Float = 32f,
    val cornerRadiusDp: Float = 24f,
    val suppressSystemHeadsUp: Boolean = false,
    val notificationDurationSec: Int = 5,
    val islandEnabled: Boolean = true,
    val mediaModuleEnabled: Boolean = true,
    val mediaOutputButtonEnabled: Boolean = true,
    val mediaBlurBackgroundEnabled: Boolean = true,
    val mediaBlurRadius: Float = 48f,
    val mediaRightTapPlayPauseEnabled: Boolean = true,
    val notificationModuleEnabled: Boolean = true,
    val notificationQuickReplyEnabled: Boolean = true,
    val ongoingActivitiesEnabled: Boolean = true,
    val splitIslandEnabled: Boolean = true,
    val splitPillSide: String = "LEFT",
    val hardwareFeedbackEnabled: Boolean = true,
    val hideInFullscreenEnabled: Boolean = true,
    val hideInLandscapeEnabled: Boolean = true,
    val appLanguage: String = CoronaLocale.MODE_SYSTEM,
    val energyRingEnabled: Boolean = false,
    val energyRingThicknessDp: Float = 2.5f,
    val edgeLightingEnabled: Boolean = false,
    val edgeLightingDurationMs: Long = 2000L,
    val islandLongPressAction: String = "OPEN_APP",
    val accentColorMode: String = "DYNAMIC",
    val customAccentColor: Int = Color.parseColor("#0A84FF"),
    val capsuleBorderGlowEnabled: Boolean = false,
    val mediaProgressStyle: String = "WAVE",
    val idleTapBounceEnabled: Boolean = true,
    val unlockAnimEnabled: Boolean = true,
    val assistantWaveformEnabled: Boolean = true,
    val mediaOutputMode: String = "SAMSUNG_DIRECT",
    val notifFilterMode: String = "ALL",
    val notifFilterPackages: Set<String> = emptySet(),
    val notifFilterIncludeSystem: Boolean = false,
    val notifFilterProtectCritical: Boolean = true,
    val notifTapAnywhereToClose: Boolean = true,
    val notifTapCloseScope: String = "CARD_AND_OUTSIDE",
    val notifSwipeUpCollapse: Boolean = true,
    val notifSwipeHorizontalDismiss: Boolean = true,
    val notifSwipeDismissFromSystem: Boolean = false,
    val compactSystemEventsEnabled: Boolean = true
)
class IslandConfigStore(private val context: Context) {
    private object Keys {
        val OFFSET_X = floatPreferencesKey("island_offset_x")
        val OFFSET_Y = floatPreferencesKey("island_offset_y")
        val WIDTH_DP = floatPreferencesKey("island_width_dp")
        val HEIGHT_DP = floatPreferencesKey("island_height_dp")
        val CORNER_DP = floatPreferencesKey("island_corner_dp")
        val SUPPRESS_HEADS_UP = booleanPreferencesKey("suppress_system_heads_up")
        val NOTIFICATION_DURATION_SEC = intPreferencesKey("island_notification_duration_sec")
        val ISLAND_ENABLED = booleanPreferencesKey("island_enabled")
        val MEDIA_MODULE_ENABLED = booleanPreferencesKey("media_module_enabled")
        val MEDIA_OUTPUT_BUTTON_ENABLED = booleanPreferencesKey("media_output_button_enabled")
        val MEDIA_BLUR_BG_ENABLED = booleanPreferencesKey("media_blur_background_enabled")
        val MEDIA_BLUR_RADIUS = floatPreferencesKey("media_blur_radius")
        val MEDIA_RIGHT_TAP_PLAY_PAUSE_ENABLED = booleanPreferencesKey("media_right_tap_play_pause_enabled")
        val NOTIFICATION_MODULE_ENABLED = booleanPreferencesKey("notification_module_enabled")
        val NOTIFICATION_QUICK_REPLY_ENABLED = booleanPreferencesKey("notification_quick_reply_enabled")
        val ONGOING_ACTIVITIES_ENABLED = booleanPreferencesKey("ongoing_activities_enabled")
        val SPLIT_ISLAND_ENABLED = booleanPreferencesKey("split_island_enabled")
        val SPLIT_PILL_SIDE = stringPreferencesKey("split_pill_side")
        val HARDWARE_FEEDBACK_ENABLED = booleanPreferencesKey("hardware_feedback_enabled")
        val HIDE_IN_FULLSCREEN_ENABLED = booleanPreferencesKey("hide_in_fullscreen_enabled")
        val HIDE_IN_LANDSCAPE_ENABLED = booleanPreferencesKey("hide_in_landscape_enabled")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val ENERGY_RING_ENABLED = booleanPreferencesKey("energy_ring_enabled")
        val ENERGY_RING_THICKNESS_DP = floatPreferencesKey("energy_ring_thickness_dp")
        val EDGE_LIGHTING_ENABLED = booleanPreferencesKey("edge_lighting_enabled")
        val EDGE_LIGHTING_DURATION_MS = longPreferencesKey("edge_lighting_duration_ms")
        val ISLAND_LONG_PRESS_ACTION = stringPreferencesKey("island_long_press_action")
        val ACCENT_COLOR_MODE = stringPreferencesKey("accent_color_mode")
        val CUSTOM_ACCENT_COLOR = intPreferencesKey("custom_accent_color")
        val CAPSULE_BORDER_GLOW_ENABLED = booleanPreferencesKey("capsule_border_glow_enabled")
        val MEDIA_PROGRESS_STYLE = stringPreferencesKey("media_progress_style")
        val IDLE_TAP_BOUNCE_ENABLED = booleanPreferencesKey("idle_tap_bounce_enabled")
        val UNLOCK_ANIM_ENABLED = booleanPreferencesKey("unlock_anim_enabled")
        val ASSISTANT_WAVEFORM_ENABLED = booleanPreferencesKey("assistant_waveform_enabled")
        val MEDIA_OUTPUT_MODE = stringPreferencesKey("media_output_mode")
        val NOTIF_FILTER_MODE = stringPreferencesKey("notif_filter_mode")
        val NOTIF_FILTER_PACKAGES = stringSetPreferencesKey("notif_filter_packages")
        val NOTIF_FILTER_INCLUDE_SYSTEM = booleanPreferencesKey("notif_filter_include_system")
        val NOTIF_FILTER_PROTECT_CRITICAL = booleanPreferencesKey("notif_filter_protect_critical")
        val NOTIF_TAP_ANYWHERE_TO_CLOSE = booleanPreferencesKey("notif_tap_anywhere_to_close")
        val NOTIF_TAP_CLOSE_SCOPE = stringPreferencesKey("notif_tap_close_scope")
        val NOTIF_SWIPE_UP_COLLAPSE = booleanPreferencesKey("notif_swipe_up_collapse")
        val NOTIF_SWIPE_HORIZONTAL_DISMISS = booleanPreferencesKey("notif_swipe_horizontal_dismiss")
        val NOTIF_SWIPE_DISMISS_FROM_SYSTEM = booleanPreferencesKey("notif_swipe_dismiss_from_system")
        val COMPACT_SYSTEM_EVENTS_ENABLED = booleanPreferencesKey("compact_system_events_enabled")
    }
    val configFlow: Flow<IslandConfig> = context.dataStore.data.map { prefs ->
        val side = prefs[Keys.SPLIT_PILL_SIDE]?.takeIf { it == "LEFT" || it == "RIGHT" } ?: "LEFT"
        val lang = prefs[Keys.APP_LANGUAGE]?.takeIf {
            it == CoronaLocale.MODE_SYSTEM || it == CoronaLocale.MODE_ZH_TW || it == CoronaLocale.MODE_EN
        } ?: CoronaLocale.MODE_SYSTEM
        IslandConfig(
            offsetX = prefs[Keys.OFFSET_X] ?: 0f,
            offsetY = prefs[Keys.OFFSET_Y] ?: 10f,
            widthDp = prefs[Keys.WIDTH_DP] ?: 116f,
            heightDp = prefs[Keys.HEIGHT_DP] ?: 32f,
            cornerRadiusDp = prefs[Keys.CORNER_DP] ?: 24f,
            suppressSystemHeadsUp = prefs[Keys.SUPPRESS_HEADS_UP] ?: false,
            notificationDurationSec = (prefs[Keys.NOTIFICATION_DURATION_SEC] ?: 5).coerceIn(2, 15),
            islandEnabled = prefs[Keys.ISLAND_ENABLED] ?: true,
            mediaModuleEnabled = prefs[Keys.MEDIA_MODULE_ENABLED] ?: true,
            mediaOutputButtonEnabled = prefs[Keys.MEDIA_OUTPUT_BUTTON_ENABLED] ?: true,
            mediaBlurBackgroundEnabled = prefs[Keys.MEDIA_BLUR_BG_ENABLED] ?: true,
            mediaBlurRadius = (prefs[Keys.MEDIA_BLUR_RADIUS] ?: 48f).coerceIn(0f, 100f),
            mediaRightTapPlayPauseEnabled = prefs[Keys.MEDIA_RIGHT_TAP_PLAY_PAUSE_ENABLED] ?: true,
            notificationModuleEnabled = prefs[Keys.NOTIFICATION_MODULE_ENABLED] ?: true,
            notificationQuickReplyEnabled = prefs[Keys.NOTIFICATION_QUICK_REPLY_ENABLED] ?: true,
            ongoingActivitiesEnabled = prefs[Keys.ONGOING_ACTIVITIES_ENABLED] ?: true,
            splitIslandEnabled = prefs[Keys.SPLIT_ISLAND_ENABLED] ?: true,
            splitPillSide = side,
            hardwareFeedbackEnabled = prefs[Keys.HARDWARE_FEEDBACK_ENABLED] ?: true,
            hideInFullscreenEnabled = prefs[Keys.HIDE_IN_FULLSCREEN_ENABLED] ?: true,
            hideInLandscapeEnabled = prefs[Keys.HIDE_IN_LANDSCAPE_ENABLED] ?: true,
            appLanguage = lang,
            energyRingEnabled = prefs[Keys.ENERGY_RING_ENABLED] ?: false,
            energyRingThicknessDp = (prefs[Keys.ENERGY_RING_THICKNESS_DP] ?: 2.5f).coerceIn(1f, 8f),
            edgeLightingEnabled = prefs[Keys.EDGE_LIGHTING_ENABLED] ?: false,
            edgeLightingDurationMs = (prefs[Keys.EDGE_LIGHTING_DURATION_MS] ?: 2000L).coerceIn(1000L, 4000L),
            islandLongPressAction = prefs[Keys.ISLAND_LONG_PRESS_ACTION]?.takeIf {
                it == "OPEN_APP" || it == "PRIMARY_ACTION" || it == "VOICE_ASSISTANT" || it == "NONE"
            } ?: "OPEN_APP",
            accentColorMode = prefs[Keys.ACCENT_COLOR_MODE]?.takeIf {
                it == "DYNAMIC" || it == "CUSTOM"
            } ?: "DYNAMIC",
            customAccentColor = prefs[Keys.CUSTOM_ACCENT_COLOR] ?: Color.parseColor("#0A84FF"),
            capsuleBorderGlowEnabled = prefs[Keys.CAPSULE_BORDER_GLOW_ENABLED] ?: false,
            mediaProgressStyle = prefs[Keys.MEDIA_PROGRESS_STYLE]?.takeIf {
                it == "WAVE" || it == "PILL"
            } ?: "WAVE",
            idleTapBounceEnabled = prefs[Keys.IDLE_TAP_BOUNCE_ENABLED] ?: true,
            unlockAnimEnabled = prefs[Keys.UNLOCK_ANIM_ENABLED] ?: true,
            assistantWaveformEnabled = prefs[Keys.ASSISTANT_WAVEFORM_ENABLED] ?: true,
            mediaOutputMode = prefs[Keys.MEDIA_OUTPUT_MODE]?.takeIf {
                it == "SAMSUNG_DIRECT" || it == "SYSTEM_SWITCHER" || it == "SAMSUNG_SHIZUKU"
            } ?: "SAMSUNG_DIRECT",
            notifFilterMode = prefs[Keys.NOTIF_FILTER_MODE]?.takeIf {
                it == "ALL" || it == "BLACKLIST" || it == "WHITELIST"
            } ?: "ALL",
            notifFilterPackages = prefs[Keys.NOTIF_FILTER_PACKAGES] ?: emptySet(),
            notifFilterIncludeSystem = prefs[Keys.NOTIF_FILTER_INCLUDE_SYSTEM] ?: false,
            notifFilterProtectCritical = prefs[Keys.NOTIF_FILTER_PROTECT_CRITICAL] ?: true,
            notifTapAnywhereToClose = prefs[Keys.NOTIF_TAP_ANYWHERE_TO_CLOSE] ?: true,
            notifTapCloseScope = prefs[Keys.NOTIF_TAP_CLOSE_SCOPE]?.takeIf {
                it == "CARD_AND_OUTSIDE" || it == "OUTSIDE_ONLY"
            } ?: "CARD_AND_OUTSIDE",
            notifSwipeUpCollapse = prefs[Keys.NOTIF_SWIPE_UP_COLLAPSE] ?: true,
            notifSwipeHorizontalDismiss = prefs[Keys.NOTIF_SWIPE_HORIZONTAL_DISMISS] ?: true,
            notifSwipeDismissFromSystem = prefs[Keys.NOTIF_SWIPE_DISMISS_FROM_SYSTEM] ?: false,
            compactSystemEventsEnabled = prefs[Keys.COMPACT_SYSTEM_EVENTS_ENABLED] ?: true
        )
    }
    suspend fun update(config: IslandConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OFFSET_X] = config.offsetX
            prefs[Keys.OFFSET_Y] = config.offsetY
            prefs[Keys.WIDTH_DP] = config.widthDp
            prefs[Keys.HEIGHT_DP] = config.heightDp
            prefs[Keys.CORNER_DP] = config.cornerRadiusDp
            prefs[Keys.SUPPRESS_HEADS_UP] = config.suppressSystemHeadsUp
            prefs[Keys.NOTIFICATION_DURATION_SEC] = config.notificationDurationSec.coerceIn(2, 15)
            prefs[Keys.ISLAND_ENABLED] = config.islandEnabled
            prefs[Keys.MEDIA_MODULE_ENABLED] = config.mediaModuleEnabled
            prefs[Keys.MEDIA_OUTPUT_BUTTON_ENABLED] = config.mediaOutputButtonEnabled
            prefs[Keys.MEDIA_BLUR_BG_ENABLED] = config.mediaBlurBackgroundEnabled
            prefs[Keys.MEDIA_BLUR_RADIUS] = config.mediaBlurRadius.coerceIn(0f, 100f)
            prefs[Keys.MEDIA_RIGHT_TAP_PLAY_PAUSE_ENABLED] = config.mediaRightTapPlayPauseEnabled
            prefs[Keys.NOTIFICATION_MODULE_ENABLED] = config.notificationModuleEnabled
            prefs[Keys.NOTIFICATION_QUICK_REPLY_ENABLED] = config.notificationQuickReplyEnabled
            prefs[Keys.ONGOING_ACTIVITIES_ENABLED] = config.ongoingActivitiesEnabled
            prefs[Keys.SPLIT_ISLAND_ENABLED] = config.splitIslandEnabled
            prefs[Keys.SPLIT_PILL_SIDE] = if (config.splitPillSide == "RIGHT") "RIGHT" else "LEFT"
            prefs[Keys.HARDWARE_FEEDBACK_ENABLED] = config.hardwareFeedbackEnabled
            prefs[Keys.HIDE_IN_FULLSCREEN_ENABLED] = config.hideInFullscreenEnabled
            prefs[Keys.HIDE_IN_LANDSCAPE_ENABLED] = config.hideInLandscapeEnabled
            prefs[Keys.APP_LANGUAGE] = config.appLanguage
            prefs[Keys.ENERGY_RING_ENABLED] = config.energyRingEnabled
            prefs[Keys.ENERGY_RING_THICKNESS_DP] = config.energyRingThicknessDp.coerceIn(1f, 8f)
            prefs[Keys.EDGE_LIGHTING_ENABLED] = config.edgeLightingEnabled
            prefs[Keys.EDGE_LIGHTING_DURATION_MS] = config.edgeLightingDurationMs.coerceIn(1000L, 4000L)
            prefs[Keys.ISLAND_LONG_PRESS_ACTION] = config.islandLongPressAction
            prefs[Keys.ACCENT_COLOR_MODE] = if (config.accentColorMode == "CUSTOM") "CUSTOM" else "DYNAMIC"
            prefs[Keys.CUSTOM_ACCENT_COLOR] = config.customAccentColor
            prefs[Keys.CAPSULE_BORDER_GLOW_ENABLED] = config.capsuleBorderGlowEnabled
            prefs[Keys.MEDIA_PROGRESS_STYLE] = if (config.mediaProgressStyle == "PILL") "PILL" else "WAVE"
            prefs[Keys.IDLE_TAP_BOUNCE_ENABLED] = config.idleTapBounceEnabled
            prefs[Keys.UNLOCK_ANIM_ENABLED] = config.unlockAnimEnabled
            prefs[Keys.ASSISTANT_WAVEFORM_ENABLED] = config.assistantWaveformEnabled
            prefs[Keys.MEDIA_OUTPUT_MODE] = when (config.mediaOutputMode) {
                "SYSTEM_SWITCHER", "SAMSUNG_SHIZUKU" -> config.mediaOutputMode
                else -> "SAMSUNG_DIRECT"
            }
            prefs[Keys.NOTIF_FILTER_MODE] = when (config.notifFilterMode) {
                "BLACKLIST", "WHITELIST" -> config.notifFilterMode
                else -> "ALL"
            }
            prefs[Keys.NOTIF_FILTER_PACKAGES] = config.notifFilterPackages
            prefs[Keys.NOTIF_FILTER_INCLUDE_SYSTEM] = config.notifFilterIncludeSystem
            prefs[Keys.NOTIF_FILTER_PROTECT_CRITICAL] = config.notifFilterProtectCritical
            prefs[Keys.NOTIF_TAP_ANYWHERE_TO_CLOSE] = config.notifTapAnywhereToClose
            prefs[Keys.NOTIF_TAP_CLOSE_SCOPE] = if (config.notifTapCloseScope == "OUTSIDE_ONLY") "OUTSIDE_ONLY" else "CARD_AND_OUTSIDE"
            prefs[Keys.NOTIF_SWIPE_UP_COLLAPSE] = config.notifSwipeUpCollapse
            prefs[Keys.NOTIF_SWIPE_HORIZONTAL_DISMISS] = config.notifSwipeHorizontalDismiss
            prefs[Keys.NOTIF_SWIPE_DISMISS_FROM_SYSTEM] = config.notifSwipeDismissFromSystem
            prefs[Keys.COMPACT_SYSTEM_EVENTS_ENABLED] = config.compactSystemEventsEnabled
        }
    }
}
```

## File: app/src/main/java/com/xr232cg/corona/island/DynamicIslandView.kt
```kotlin
package com.xr232cg.corona.island
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.xr232cg.corona.MainActivity
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.AssistantWaveState
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.MediaState
import com.xr232cg.corona.core.bus.NotificationPayload
import com.xr232cg.corona.core.bus.NotificationReplyAction
import com.xr232cg.corona.core.bus.UnlockAnimState
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.core.model.ActivityType
import com.xr232cg.corona.core.model.IslandAction
import com.xr232cg.corona.core.model.IslandActivity
import com.xr232cg.corona.core.model.SystemEventToast
import com.xr232cg.corona.services.OutputSwitcherActivity
import com.xr232cg.corona.services.ShizukuBridge
import java.util.Locale
import kotlin.math.abs
class DynamicIslandView(
    context: Context,
    private val onSizeChanged: (widthPx: Int, heightPx: Int, splitXOffsetPx: Int) -> Unit,
    private val onInputFocusChanged: (focusable: Boolean) -> Unit,
    private val onOpenNotificationShade: () -> Unit = {},
    private val onLaunchVoiceAssistant: () -> Unit = {},
    private val onDismissAssistantWave: () -> Unit = {},
    private val onOverlayCoveringCutoutChanged: (Boolean) -> Unit = {}
) : LinearLayout(context) {
    companion object {
        private const val MEDIA_KEY = "__MEDIA__"
        private const val FALLBACK_RECORDING_KEY = "__SYS_RECORDING__"
        private const val MEDIA_COLLAPSED_WIDTH_RATIO = 1.45f
        private const val MEDIA_COLLAPSED_MIN_EXTRA_DP = 56f
        private const val MEDIA_COLLAPSED_MIN_TOTAL_DP = 148f
        private const val MEDIA_COLLAPSED_MAX_SCREEN_RATIO = 0.62f
        private const val SPLIT_GAP_DP = 5f
    }
    private enum class DisplayMode {
        IDLE,
        MEDIA_COLLAPSED,
        MEDIA_EXPANDED,
        ACTIVITY_COLLAPSED,
        ACTIVITY_EXPANDED,
        NOTIFICATION,
        SYSTEM_TOAST,
        UNLOCK_ANIM,
        ASSISTANT_WAVE
    }
    private sealed class QueueItem(val key: String, val priority: Int, val updatedAt: Long) {
        class Media(val state: MediaState) : QueueItem(MEDIA_KEY, ActivityType.MEDIA.priority, 0L)
        class Activity(val activity: IslandActivity) :
            QueueItem(activity.key, activity.type.priority, activity.updatedAt)
    }
    private var currentConfig = IslandConfig()
    private var localizedContext: Context = CoronaLocale.localizedContext(context, currentConfig.appLanguage)
    private var mode = DisplayMode.IDLE
    private var mediaState = MediaState()
    private var ongoingActivities: List<IslandActivity> = emptyList()
    private var notificationPayload: NotificationPayload? = null
    private var activeToast: SystemEventToast? = null
    private var activeToastId: Long = -1L
    private var swappedSecondaryKey: String? = null
    private var primaryItem: QueueItem? = null
    private var secondaryItem: QueueItem? = null
    private var unlockAnimState: UnlockAnimState = UnlockAnimState.NONE
    private var assistantWaveState: AssistantWaveState = AssistantWaveState.NONE
    private var systemRecordingFallback = false
    private var sampledArtRef: Bitmap? = null
    private var dynamicAccentColor: Int = Color.parseColor("#0A84FF")
    private var effectiveAccentColor: Int = Color.parseColor("#0A84FF")
    private var borderFlashActive = false
    private var appliedMediaBlurRadius: Float = -1f
    private var cutoutWidthPx: Int = dpToPx(36f)
    private var cutoutBottomPx: Int = dpToPx(38f)
    private var windowTopYPx: Int = dpToPx(currentConfig.offsetY)
    private var isReplying = false
    private var activeReplyAction: NotificationReplyAction? = null
    private var pendingNotificationWhileReplying: NotificationPayload? = null
    private var replyKeyboardRunnable: Runnable? = null
    private var isSeeking = false
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var swipeTriggered = false
    private var horizontalDraggingNotif = false
    private var touchDownInNotifActions = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val tempRect = Rect()
    private val tempScreenLoc = IntArray(2)
    private val ignoredNotifSignatures = LinkedHashSet<String>()
    private var currentMainWidthPx = dpToPx(currentConfig.widthDp)
    private var currentHeightPx = dpToPx(currentConfig.heightDp)
    private val widthSpringHolder = FloatValueHolder(currentMainWidthPx.toFloat())
    private val heightSpringHolder = FloatValueHolder(currentHeightPx.toFloat())
    private val widthSpring = SpringAnimation(widthSpringHolder).apply {
        spring = SpringForce().apply {
            stiffness = SpringForce.STIFFNESS_MEDIUM
            dampingRatio = SpringForce.DAMPING_RATIO_LOW_BOUNCY
        }
        addUpdateListener { _, value, _ ->
            currentMainWidthPx = value.toInt().coerceAtLeast(1)
            dispatchLayoutSize()
        }
    }
    private val heightSpring = SpringAnimation(heightSpringHolder).apply {
        spring = SpringForce().apply {
            stiffness = SpringForce.STIFFNESS_MEDIUM
            dampingRatio = SpringForce.DAMPING_RATIO_LOW_BOUNCY
        }
        addUpdateListener { _, value, _ ->
            currentHeightPx = value.toInt().coerceAtLeast(1)
            dispatchLayoutSize()
        }
    }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoDismissRunnable = Runnable {
        if (!isReplying && mode == DisplayMode.NOTIFICATION) {
            dismissActiveNotificationPanel()
        }
    }
    private val toastDismissRunnable = Runnable {
        val targetId = activeToastId
        if (targetId != -1L) {
            CoronaEventBus.clearSystemToast(targetId)
            exitSystemToastIfActive(targetId)
        }
    }
    private val chronometerRunnable = object : Runnable {
        override fun run() {
            val act = (primaryItem as? QueueItem.Activity)?.activity
            if (act != null && !act.isPaused && act.chronometerTargetEpochMs > 0L &&
                (mode == DisplayMode.ACTIVITY_COLLAPSED || mode == DisplayMode.ACTIVITY_EXPANDED)
            ) {
                if (act.isCountDown && act.chronometerTargetEpochMs - System.currentTimeMillis() <= 0L) {
                    activityBadgeView.text = "00:00"
                    activityExpandedBadgeView.text = "00:00"
                    return
                }
                val formatted = ActivityParser.formatChronometer(act.chronometerTargetEpochMs, act.isCountDown)
                activityBadgeView.text = formatted
                activityExpandedBadgeView.text = formatted
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }
    private val bgDrawable = GradientDrawable().apply {
        setColor(Color.BLACK)
        cornerRadius = dpToPx(currentConfig.cornerRadiusDp).toFloat()
    }
    private val secondaryBgDrawable = GradientDrawable().apply {
        setColor(Color.BLACK)
        cornerRadius = dpToPx(currentConfig.heightDp / 2f).toFloat()
    }
    private val mainCapsuleContainer = FrameLayout(context).apply {
        background = bgDrawable
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, bgDrawable.cornerRadius)
            }
        }
    }
    private val bounceScaleXSpring = SpringAnimation(mainCapsuleContainer, DynamicAnimation.SCALE_X, 1f).apply {
        spring = SpringForce(1f).apply {
            stiffness = SpringForce.STIFFNESS_MEDIUM
            dampingRatio = 0.42f
        }
    }
    private val bounceScaleYSpring = SpringAnimation(mainCapsuleContainer, DynamicAnimation.SCALE_Y, 1f).apply {
        spring = SpringForce(1f).apply {
            stiffness = SpringForce.STIFFNESS_MEDIUM
            dampingRatio = 0.42f
        }
    }
    private val borderFlashResetRunnable = Runnable {
        borderFlashActive = false
        updateCapsuleBorderGlow()
    }
    private val secondaryPillContainer = FrameLayout(context).apply {
        background = secondaryBgDrawable
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        visibility = GONE
        setOnClickListener { handleSecondaryPillClick() }
    }
    private val secondaryIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(10f).toFloat())
    }
    // --- Media Blurred Background Layer ---
    private val mediaBgImageView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        visibility = GONE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setRenderEffect(RenderEffect.createBlurEffect(48f, 48f, Shader.TileMode.CLAMP))
        }
    }
    private val mediaBgScrimView = View(context).apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#E6000000"),
                Color.parseColor("#99000000"),
                Color.parseColor("#D9000000")
            )
        )
        visibility = GONE
    }
    // --- Top Safe Zone Tap-to-Collapse Overlay ---
    private val collapseTapZone = View(context).apply {
        visibility = GONE
        setOnClickListener { handleTopSafeZoneClick() }
    }
    // --- Collapsed Media 3-Column Views ---
    private val collapsedMediaRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(6f), 0, dpToPx(8f), 0)
        visibility = GONE
    }
    private val miniArtView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(6f).toFloat())
    }
    private val mediaCutoutGapView = View(context)
    private val miniMediaStatusView = MiniMediaStatusView(context)
    private val miniMediaTouchArea = FrameLayout(context).apply {
        setPadding(dpToPx(8f), 0, dpToPx(8f), 0)
        isClickable = currentConfig.mediaRightTapPlayPauseEnabled
        isFocusable = currentConfig.mediaRightTapPlayPauseEnabled
        setOnClickListener {
            if (currentConfig.mediaRightTapPlayPauseEnabled && mode == DisplayMode.MEDIA_COLLAPSED) {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                CoronaEventBus.mediaControlDelegate?.togglePlayPause()
            } else {
                handleRootClick()
            }
        }
    }
    // --- Collapsed Activity 3-Column Views ---
    private val collapsedActivityRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(6f), 0, dpToPx(8f), 0)
        visibility = GONE
    }
    private val activityMiniIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(6f).toFloat())
    }
    private val activityRecordingDotView = RecordingDotView(context).apply {
        visibility = GONE
    }
    private val activityCutoutGapView = View(context)
    private val activityBadgeView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 11f
        fontFeatureSettings = "tnum"
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }
    // --- Expanded Media Views ---
    private val mediaExpandedLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dpToPx(16f), topSafeZoneHeightPx(), dpToPx(16f), dpToPx(12f))
        visibility = GONE
        setOnClickListener { openActiveMediaApp() }
    }
    private val mediaArtView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(12f).toFloat())
    }
    private val mediaTitleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 15f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val mediaArtistView = TextView(context).apply {
        setTextColor(Color.parseColor("#B8FFFFFF"))
        textSize = 12.5f
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val mediaSeekBar = MediaWaveSeekBar(context).apply {
        setStyle(currentConfig.mediaProgressStyle)
        setAccentColor(effectiveAccentColor)
        onSeekListener = object : MediaWaveSeekBar.OnSeekListener {
            override fun onStartTracking(seekBar: MediaWaveSeekBar) {
                isSeeking = true
            }
            override fun onProgressChanged(seekBar: MediaWaveSeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    mediaElapsedView.text = formatMs(progress.toLong())
                }
            }
            override fun onStopTracking(seekBar: MediaWaveSeekBar, progress: Int) {
                isSeeking = false
                CoronaEventBus.mediaControlDelegate?.seekTo(progress.toLong())
            }
        }
    }
    private val mediaElapsedView = TextView(context).apply {
        setTextColor(Color.parseColor("#B3FFFFFF"))
        textSize = 11f
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        fontFeatureSettings = "tnum"
        minWidth = dpToPx(38f)
    }
    private val mediaDurationView = TextView(context).apply {
        setTextColor(Color.parseColor("#B3FFFFFF"))
        textSize = 11f
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        fontFeatureSettings = "tnum"
        minWidth = dpToPx(38f)
    }
    private val switchSessionBtn = makeCircleIconButton(R.drawable.ic_corona_switch) {
        CoronaEventBus.mediaControlDelegate?.switchSession(1)
    }
    private val prevBtn = makeCircleIconButton(R.drawable.ic_corona_prev) {
        CoronaEventBus.mediaControlDelegate?.skipToPrevious()
    }
    private val playPauseBtn = makeCircleIconButton(R.drawable.ic_corona_play, emphasized = true) {
        CoronaEventBus.mediaControlDelegate?.togglePlayPause()
    }
    private val nextBtn = makeCircleIconButton(R.drawable.ic_corona_next) {
        CoronaEventBus.mediaControlDelegate?.skipToNext()
    }
    private val audioOutputBtn = makeCircleIconButton(R.drawable.ic_corona_output) {
        openSystemAudioOutputPanel()
    }.apply {
        setOnLongClickListener {
            showMusicVolumeSlider()
            true
        }
    }
    // --- Expanded Activity Views ---
    private val activityExpandedLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dpToPx(16f), topSafeZoneHeightPx(), dpToPx(16f), dpToPx(12f))
        visibility = GONE
    }
    private val activityExpandedIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(8f).toFloat())
    }
    private val activityExpandedRecDotView = RecordingDotView(context).apply {
        visibility = GONE
    }
    private val activityExpandedTitleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val activityExpandedSubtitleView = TextView(context).apply {
        setTextColor(Color.parseColor("#B3FFFFFF"))
        textSize = 12f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    private val activityExpandedBadgeView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        fontFeatureSettings = "tnum"
    }
    private val activityProgressBar = ProgressBar(
        context,
        null,
        android.R.attr.progressBarStyleHorizontal
    ).apply {
        visibility = GONE
    }
    private val activityActionsContainer = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val activityActionsScroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        visibility = GONE
        addView(activityActionsContainer)
    }
    // --- System Event Toast Views (Below Safe Zone) ---
    private val systemToastLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(14f), topSafeZoneHeightPx(), dpToPx(14f), dpToPx(10f))
        visibility = GONE
    }
    private val toastIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_INSIDE
    }
    private val toastTitleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val toastSubtitleView = TextView(context).apply {
        setTextColor(Color.parseColor("#CCFFFFFF"))
        textSize = 12f
        fontFeatureSettings = "tnum"
        maxLines = 1
    }
    // --- Compact System Event Pill (3-Column centered on cutout) ---
    private val compactToastRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(8f), 0, dpToPx(8f), 0)
        visibility = GONE
    }
    private val compactToastIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_INSIDE
    }
    private val compactToastCutoutGap = View(context)
    private val compactToastBadgeView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 11f
        setTypeface(typeface, Typeface.BOLD)
        fontFeatureSettings = "tnum"
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }
    // --- Compact Unlock Pill (3-Column centered on cutout) ---
    private val compactUnlockRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(8f), 0, dpToPx(6f), 0)
        visibility = GONE
    }
    private val compactUnlockLabelView = TextView(context).apply {
        setTextColor(Color.parseColor("#B8E6FF"))
        textSize = 10.5f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
    }
    private val compactUnlockCutoutGap = View(context)
    private val compactUnlockAnimView = UnlockAnimView(context)
    // --- Notification Views ---
    private val notifLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(dpToPx(14f), topSafeZoneHeightPx(), dpToPx(14f), dpToPx(12f))
        visibility = GONE
    }
    private val notifIconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(10f).toFloat())
    }
    private val notifHeaderView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val notifCloseBtn = makeCircleTextButton("✕") { dismissActiveNotificationPanel() }
    private val notifBodyView = TextView(context).apply {
        setTextColor(Color.parseColor("#CCFFFFFF"))
        textSize = 12f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        setLineSpacing(dpToPx(2f).toFloat(), 1f)
    }
    private val notifBigPictureView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = roundedOutlineProvider(dpToPx(10f).toFloat())
        visibility = GONE
    }
    private val notifActionsRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }
    private val replyBtn = makePillActionButton(localizedContext.getString(R.string.island_reply)) { enterReplyMode() }
    private val markReadBtn = makePillActionButton(localizedContext.getString(R.string.island_mark_read)) {
        val payload = notificationPayload ?: return@makePillActionButton
        payload.markReadIntent?.let { ReplyHandler.triggerMarkRead(it) }
        CoronaEventBus.notificationActionDelegate?.dismissSystemNotification(payload.key)
        dismissActiveNotificationPanel()
    }
    private val replyInputRow = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = GONE
    }
    private val replyEditText = EditText(context).apply {
        hint = localizedContext.getString(R.string.island_reply_hint)
        setHintTextColor(Color.parseColor("#80FFFFFF"))
        setTextColor(Color.WHITE)
        textSize = 13f
        imeOptions = EditorInfo.IME_ACTION_SEND
        setSingleLine(true)
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#26FFFFFF"))
            setStroke(dpToPx(1f), Color.parseColor("#1FFFFFFF"))
            cornerRadius = dpToPx(14f).toFloat()
        }
        setPadding(dpToPx(12f), dpToPx(7f), dpToPx(12f), dpToPx(7f))
        setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submitReply()
                true
            } else false
        }
    }
    private val notifActionsContainer = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val notifActionsScroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        visibility = GONE
        addView(notifActionsContainer)
    }
    private val sendReplyBtn = makePillActionButton(localizedContext.getString(R.string.island_send)) { submitReply() }
    // --- Unlock Animation Overlay Views ---
    private val unlockAnimLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(dpToPx(14f), topSafeZoneHeightPx(), dpToPx(14f), dpToPx(10f))
        visibility = GONE
    }
    private val unlockAnimView = UnlockAnimView(context)
    private val unlockAnimLabelView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
    }
    // --- Voice Assistant Waveform Views ---
    private val assistantWaveLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(14f), topSafeZoneHeightPx(), dpToPx(14f), dpToPx(10f))
        visibility = GONE
    }
    private val assistantWaveView = AssistantWaveformView(context)
    private val assistantLabelView = TextView(context).apply {
        setTextColor(Color.parseColor("#E6FFFFFF"))
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
    }
    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = null
        buildCollapsedMediaRow()
        buildCollapsedActivityRow()
        buildMediaExpandedLayout()
        buildActivityExpandedLayout()
        buildSystemToastLayout()
        buildCompactToastRow()
        buildNotificationLayout()
        buildUnlockAnimLayout()
        buildCompactUnlockRow()
        buildAssistantWaveLayout()
        mainCapsuleContainer.addView(
            mediaBgImageView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            mediaBgScrimView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            collapsedMediaRow,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            collapsedActivityRow,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            mediaExpandedLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            activityExpandedLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            systemToastLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            compactToastRow,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            notifLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            unlockAnimLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            compactUnlockRow,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        mainCapsuleContainer.addView(
            assistantWaveLayout,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        mainCapsuleContainer.addView(
            collapseTapZone,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, topSafeZoneHeightPx())
        )
        val pillIconSize = dpToPx(18f)
        secondaryPillContainer.addView(
            secondaryIconView,
            FrameLayout.LayoutParams(pillIconSize, pillIconSize, Gravity.CENTER)
        )
        rebuildRootChildOrder()
        mainCapsuleContainer.setOnClickListener { handleRootClick() }
        mainCapsuleContainer.setOnLongClickListener { handleRootLongClick() }
    }
    private fun rebuildRootChildOrder() {
        removeAllViews()
        val pillSize = secondaryPillSizePx()
        val gap = dpToPx(SPLIT_GAP_DP)
        val mainLp = LayoutParams(currentMainWidthPx, currentHeightPx)
        val pillLp = LayoutParams(pillSize, pillSize).apply {
            if (currentConfig.splitPillSide == "RIGHT") {
                marginStart = gap
                marginEnd = 0
            } else {
                marginStart = 0
                marginEnd = gap
            }
        }
        if (currentConfig.splitPillSide == "RIGHT") {
            addView(mainCapsuleContainer, mainLp)
            addView(secondaryPillContainer, pillLp)
        } else {
            addView(secondaryPillContainer, pillLp)
            addView(mainCapsuleContainer, mainLp)
        }
    }
    private fun buildCollapsedMediaRow() {
        val leftWing = FrameLayout(context).apply {
            val artSize = dpToPx(20f)
            addView(
                miniArtView,
                FrameLayout.LayoutParams(artSize, artSize, Gravity.START or Gravity.CENTER_VERTICAL)
            )
        }
        miniMediaTouchArea.addView(
            miniMediaStatusView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        val rightWing = FrameLayout(context).apply {
            addView(
                miniMediaTouchArea,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.END or Gravity.CENTER_VERTICAL
                )
            )
        }
        collapsedMediaRow.addView(leftWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        collapsedMediaRow.addView(mediaCutoutGapView, LayoutParams(collapsedCenterGapPx(), 1))
        collapsedMediaRow.addView(rightWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }
    private fun buildCollapsedActivityRow() {
        val leftWing = FrameLayout(context).apply {
            val iconSize = dpToPx(18f)
            addView(
                activityMiniIconView,
                FrameLayout.LayoutParams(iconSize, iconSize, Gravity.START or Gravity.CENTER_VERTICAL)
            )
            addView(
                activityRecordingDotView,
                FrameLayout.LayoutParams(dpToPx(14f), dpToPx(14f), Gravity.START or Gravity.CENTER_VERTICAL).apply {
                    marginStart = dpToPx(2f)
                }
            )
        }
        val rightWing = FrameLayout(context).apply {
            addView(
                activityBadgeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.END or Gravity.CENTER_VERTICAL
                )
            )
        }
        collapsedActivityRow.addView(leftWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        collapsedActivityRow.addView(activityCutoutGapView, LayoutParams(collapsedCenterGapPx(), 1))
        collapsedActivityRow.addView(rightWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }
    private fun buildMediaExpandedLayout() {
        val topRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val artSize = dpToPx(52f)
        topRow.addView(mediaArtView, LayoutParams(artSize, artSize))
        val infoCol = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dpToPx(12f), 0, dpToPx(4f), 0)
        }
        infoCol.addView(mediaTitleView)
        infoCol.addView(mediaArtistView)
        topRow.addView(infoCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val seekRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dpToPx(8f), 0, dpToPx(4f))
        }
        seekRow.addView(mediaElapsedView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        seekRow.addView(
            mediaSeekBar,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(6f)
                marginEnd = dpToPx(6f)
            }
        )
        seekRow.addView(mediaDurationView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        val controlsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dpToPx(4f), 0, 0)
        }
        val sideBtnSize = dpToPx(36f)
        val skipBtnSize = dpToPx(40f)
        val playBtnSize = dpToPx(48f)
        controlsRow.addView(switchSessionBtn, LayoutParams(sideBtnSize, sideBtnSize))
        controlsRow.addView(View(context), LayoutParams(0, 1, 1f))
        controlsRow.addView(prevBtn, LayoutParams(skipBtnSize, skipBtnSize))
        controlsRow.addView(
            playPauseBtn,
            LayoutParams(playBtnSize, playBtnSize).apply {
                marginStart = dpToPx(14f)
                marginEnd = dpToPx(14f)
            }
        )
        controlsRow.addView(nextBtn, LayoutParams(skipBtnSize, skipBtnSize))
        controlsRow.addView(View(context), LayoutParams(0, 1, 1f))
        controlsRow.addView(audioOutputBtn, LayoutParams(sideBtnSize, sideBtnSize))
        mediaExpandedLayout.addView(topRow)
        mediaExpandedLayout.addView(seekRow)
        mediaExpandedLayout.addView(controlsRow)
    }
    private fun buildActivityExpandedLayout() {
        val topRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val iconWrap = FrameLayout(context)
        val iconSize = dpToPx(36f)
        iconWrap.addView(activityExpandedIconView, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
        iconWrap.addView(
            activityExpandedRecDotView,
            FrameLayout.LayoutParams(dpToPx(14f), dpToPx(14f), Gravity.BOTTOM or Gravity.END)
        )
        topRow.addView(iconWrap, LayoutParams(iconSize, iconSize))
        val infoCol = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dpToPx(10f), 0, dpToPx(8f), 0)
        }
        infoCol.addView(activityExpandedTitleView)
        infoCol.addView(activityExpandedSubtitleView)
        topRow.addView(infoCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        topRow.addView(activityExpandedBadgeView)
        activityExpandedLayout.addView(topRow)
        activityExpandedLayout.addView(
            activityProgressBar,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(8f)
            }
        )
        activityExpandedLayout.addView(
            activityActionsScroll,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(8f)
            }
        )
    }
    private fun buildSystemToastLayout() {
        val iconSize = dpToPx(18f)
        systemToastLayout.addView(toastIconView, LayoutParams(iconSize, iconSize))
        systemToastLayout.addView(
            toastTitleView,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(8f)
            }
        )
        systemToastLayout.addView(
            toastSubtitleView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dpToPx(6f)
            }
        )
    }
    private fun buildNotificationLayout() {
        val topRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.TOP
        }
        val iconSize = dpToPx(36f)
        topRow.addView(
            notifIconView,
            LayoutParams(iconSize, iconSize).apply {
                marginEnd = dpToPx(10f)
                topMargin = dpToPx(2f)
            }
        )
        val textCol = LinearLayout(context).apply {
            orientation = VERTICAL
        }
        val headerRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(
            notifHeaderView,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dpToPx(8f)
            }
        )
        val closeSize = dpToPx(28f)
        headerRow.addView(notifCloseBtn, LayoutParams(closeSize, closeSize))
        textCol.addView(headerRow)
        textCol.addView(
            notifBodyView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(3f)
            }
        )
        topRow.addView(textCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        notifLayout.addView(topRow)
        notifLayout.addView(
            notifBigPictureView,
            LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(132f)).apply {
                topMargin = dpToPx(10f)
            }
        )
        notifLayout.addView(
            notifActionsScroll,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(10f)
            }
        )
        notifActionsRow.addView(
            markReadBtn,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dpToPx(8f)
            }
        )
        notifActionsRow.addView(replyBtn)
        notifLayout.addView(
            notifActionsRow,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(10f)
            }
        )
        replyInputRow.addView(replyEditText, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        replyInputRow.addView(
            sendReplyBtn,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dpToPx(8f)
            }
        )
        notifLayout.addView(
            replyInputRow,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(10f)
            }
        )
    }
    private fun buildCompactToastRow() {
        val leftWing = FrameLayout(context).apply {
            val iconSize = dpToPx(16f)
            addView(
                compactToastIconView,
                FrameLayout.LayoutParams(iconSize, iconSize, Gravity.START or Gravity.CENTER_VERTICAL)
            )
        }
        val rightWing = FrameLayout(context).apply {
            addView(
                compactToastBadgeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.END or Gravity.CENTER_VERTICAL
                )
            )
        }
        compactToastRow.addView(leftWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        compactToastRow.addView(compactToastCutoutGap, LayoutParams(collapsedCenterGapPx(), 1))
        compactToastRow.addView(rightWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }
    private fun buildCompactUnlockRow() {
        val leftWing = FrameLayout(context).apply {
            addView(
                compactUnlockLabelView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.START or Gravity.CENTER_VERTICAL
                )
            )
        }
        val rightWing = FrameLayout(context).apply {
            val animSize = dpToPx(22f)
            addView(
                compactUnlockAnimView,
                FrameLayout.LayoutParams(animSize, animSize, Gravity.END or Gravity.CENTER_VERTICAL)
            )
        }
        compactUnlockRow.addView(leftWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        compactUnlockRow.addView(compactUnlockCutoutGap, LayoutParams(collapsedCenterGapPx(), 1))
        compactUnlockRow.addView(rightWing, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }
    private fun buildUnlockAnimLayout() {
        val animSize = dpToPx(34f)
        unlockAnimLayout.addView(unlockAnimView, LayoutParams(animSize, animSize))
        unlockAnimLayout.addView(
            unlockAnimLabelView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dpToPx(10f)
            }
        )
    }
    private fun buildAssistantWaveLayout() {
        assistantWaveLayout.addView(assistantWaveView, LayoutParams(dpToPx(72f), dpToPx(24f)))
        assistantWaveLayout.addView(
            assistantLabelView,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(12f)
            }
        )
    }
    fun updateCutoutMetrics(widthPx: Int, bottomPx: Int, windowTopY: Int) {
        val changed = cutoutWidthPx != widthPx || cutoutBottomPx != bottomPx || windowTopYPx != windowTopY
        cutoutWidthPx = widthPx
        cutoutBottomPx = bottomPx
        windowTopYPx = windowTopY
        if (changed) {
            applySafeZonePadding()
            if (mode != DisplayMode.IDLE) {
                transitionTo(mode)
            }
        }
    }
    private fun topSafeZoneHeightPx(): Int {
        val cutoutRelBottom = (cutoutBottomPx - windowTopYPx).coerceAtLeast(0)
        return maxOf(dpToPx(24f), cutoutRelBottom) + dpToPx(6f)
    }
    private fun collapsedCenterGapPx(): Int = cutoutWidthPx + dpToPx(12f)
    private fun secondaryPillSizePx(): Int = minOf(dpToPx(currentConfig.heightDp), dpToPx(32f))
    private fun applySafeZonePadding() {
        val topPad = topSafeZoneHeightPx()
        mediaExpandedLayout.setPadding(dpToPx(16f), topPad, dpToPx(16f), dpToPx(12f))
        activityExpandedLayout.setPadding(dpToPx(16f), topPad, dpToPx(16f), dpToPx(12f))
        systemToastLayout.setPadding(dpToPx(14f), topPad, dpToPx(14f), dpToPx(10f))
        notifLayout.setPadding(dpToPx(14f), topPad, dpToPx(14f), dpToPx(12f))
        unlockAnimLayout.setPadding(dpToPx(14f), topPad, dpToPx(14f), dpToPx(10f))
        assistantWaveLayout.setPadding(dpToPx(14f), topPad, dpToPx(14f), dpToPx(10f))
        (collapseTapZone.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
            lp.height = topPad
            collapseTapZone.layoutParams = lp
        }
        val gapW = collapsedCenterGapPx()
        (mediaCutoutGapView.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = gapW
            mediaCutoutGapView.layoutParams = lp
        }
        (activityCutoutGapView.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = gapW
            activityCutoutGapView.layoutParams = lp
        }
        (compactToastCutoutGap.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = gapW
            compactToastCutoutGap.layoutParams = lp
        }
        (compactUnlockCutoutGap.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = gapW
            compactUnlockCutoutGap.layoutParams = lp
        }
    }
    fun currentTotalWidthPxValue(): Int {
        return if (secondaryPillContainer.visibility == VISIBLE) {
            currentMainWidthPx + dpToPx(SPLIT_GAP_DP) + secondaryPillSizePx()
        } else {
            currentMainWidthPx
        }
    }
    fun currentHeightPxValue(): Int = currentHeightPx
    fun currentSplitXOffsetPxValue(): Int {
        if (secondaryPillContainer.visibility != VISIBLE) return 0
        val offset = (dpToPx(SPLIT_GAP_DP) + secondaryPillSizePx()) / 2
        return if (currentConfig.splitPillSide == "RIGHT") offset else -offset
    }
    fun applyConfig(config: IslandConfig, notifySizeChanged: Boolean = true) {
        val prevQuickReply = currentConfig.notificationQuickReplyEnabled
        val prevSplit = currentConfig.splitIslandEnabled
        val prevSide = currentConfig.splitPillSide
        val prevOngoing = currentConfig.ongoingActivitiesEnabled
        val prevMedia = currentConfig.mediaModuleEnabled
        val prevBlur = currentConfig.mediaBlurBackgroundEnabled
        val prevBlurRadius = currentConfig.mediaBlurRadius
        val prevRightTap = currentConfig.mediaRightTapPlayPauseEnabled
        val prevOutputBtn = currentConfig.mediaOutputButtonEnabled
        val prevLang = currentConfig.appLanguage
        val prevAccentMode = currentConfig.accentColorMode
        val prevCustomAccent = currentConfig.customAccentColor
        val prevGlow = currentConfig.capsuleBorderGlowEnabled
        val prevProgressStyle = currentConfig.mediaProgressStyle
        val prevUnlockEnabled = currentConfig.unlockAnimEnabled
        val prevAssistantEnabled = currentConfig.assistantWaveformEnabled
        val prevCompactEvents = currentConfig.compactSystemEventsEnabled
        currentConfig = config
        if (prevLang != config.appLanguage) {
            localizedContext = CoronaLocale.localizedContext(context, config.appLanguage)
            refreshLocalizedTexts()
        }
        if (prevAccentMode != config.accentColorMode || prevCustomAccent != config.customAccentColor) {
            recomputeEffectiveAccentColor()
        }
        if (prevGlow != config.capsuleBorderGlowEnabled) {
            updateCapsuleBorderGlow()
        }
        if (prevProgressStyle != config.mediaProgressStyle) {
            mediaSeekBar.setStyle(config.mediaProgressStyle)
        }
        if (!config.unlockAnimEnabled && prevUnlockEnabled && unlockAnimState != UnlockAnimState.NONE) {
            unlockAnimState = UnlockAnimState.NONE
            unlockAnimView.setState(UnlockAnimState.NONE)
            reconcileQueueAndDisplay(forceTransition = true)
        }
        if (!config.assistantWaveformEnabled && prevAssistantEnabled && assistantWaveState != AssistantWaveState.NONE) {
            assistantWaveState = AssistantWaveState.NONE
            assistantWaveView.setState(AssistantWaveState.NONE)
            reconcileQueueAndDisplay(forceTransition = true)
        }
        if (prevCompactEvents != config.compactSystemEventsEnabled &&
            (mode == DisplayMode.SYSTEM_TOAST || mode == DisplayMode.UNLOCK_ANIM)
        ) {
            transitionTo(mode)
            return
        }
        bgDrawable.cornerRadius = dpToPx(config.cornerRadiusDp).toFloat()
        mainCapsuleContainer.invalidateOutline()
        val pillSize = secondaryPillSizePx()
        secondaryBgDrawable.cornerRadius = pillSize / 2f
        secondaryPillContainer.invalidateOutline()
        if (prevSide != config.splitPillSide) {
            rebuildRootChildOrder()
        } else {
            (secondaryPillContainer.layoutParams as? LayoutParams)?.let { lp ->
                lp.width = pillSize
                lp.height = pillSize
            }
        }
        applySafeZonePadding()
        if (prevOutputBtn != config.mediaOutputButtonEnabled) {
            audioOutputBtn.visibility = if (config.mediaOutputButtonEnabled) VISIBLE else INVISIBLE
        }
        if (prevBlur != config.mediaBlurBackgroundEnabled || prevBlurRadius != config.mediaBlurRadius) {
            updateMediaBlurBackground()
        }
        if (prevRightTap != config.mediaRightTapPlayPauseEnabled) {
            miniMediaTouchArea.isClickable = config.mediaRightTapPlayPauseEnabled
            miniMediaTouchArea.isFocusable = config.mediaRightTapPlayPauseEnabled
        }
        if (!config.notificationModuleEnabled && mode == DisplayMode.NOTIFICATION) {
            dismissActiveNotificationPanel()
            return
        }
        if (mode == DisplayMode.NOTIFICATION && prevQuickReply != config.notificationQuickReplyEnabled) {
            notificationPayload?.let { bindNotificationViews(it) }
            transitionTo(DisplayMode.NOTIFICATION)
            return
        }
        if (prevSplit != config.splitIslandEnabled ||
            prevOngoing != config.ongoingActivitiesEnabled ||
            prevMedia != config.mediaModuleEnabled ||
            prevSide != config.splitPillSide
        ) {
            reconcileQueueAndDisplay(forceTransition = true)
            return
        }
        if (mode == DisplayMode.IDLE || mode == DisplayMode.MEDIA_COLLAPSED || mode == DisplayMode.ACTIVITY_COLLAPSED) {
            widthSpring.cancel()
            heightSpring.cancel()
            val (w, h) = targetSizeFor(mode)
            currentMainWidthPx = w
            currentHeightPx = h
            widthSpringHolder.value = w.toFloat()
            heightSpringHolder.value = h.toFloat()
            updateMainContainerLayoutParams()
            if (notifySizeChanged) {
                dispatchLayoutSize()
            }
        }
    }
    private fun refreshLocalizedTexts() {
        replyBtn.text = localizedContext.getString(R.string.island_reply)
        markReadBtn.text = localizedContext.getString(R.string.island_mark_read)
        sendReplyBtn.text = localizedContext.getString(R.string.island_send)
        replyEditText.hint = localizedContext.getString(R.string.island_reply_hint)
        if (mediaState.hasActiveSession) {
            bindMediaViews(mediaState)
        }
        (primaryItem as? QueueItem.Activity)?.let { bindActivityViews(it.activity) }
        activeToast?.let { bindSystemToastViews(it) }
    }
    fun forceIdleAndClose() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        mainHandler.removeCallbacks(toastDismissRunnable)
        mainHandler.removeCallbacks(chronometerRunnable)
        mainHandler.removeCallbacks(borderFlashResetRunnable)
        widthSpring.cancel()
        heightSpring.cancel()
        bounceScaleXSpring.cancel()
        bounceScaleYSpring.cancel()
        mainCapsuleContainer.scaleX = 1f
        mainCapsuleContainer.scaleY = 1f
        mainCapsuleContainer.translationX = 0f
        mainCapsuleContainer.alpha = 1f
        borderFlashActive = false
        updateCapsuleBorderGlow()
        cancelReplyKeyboardRetry()
        pendingNotificationWhileReplying = null
        exitReplyMode(retransition = false)
        notificationPayload = null
        activeToast = null
        activeToastId = -1L
        unlockAnimState = UnlockAnimState.NONE
        unlockAnimView.setState(UnlockAnimState.NONE)
        compactUnlockAnimView.setState(UnlockAnimState.NONE)
        assistantWaveState = AssistantWaveState.NONE
        assistantWaveView.setState(AssistantWaveState.NONE)
        swappedSecondaryKey = null
        secondaryPillContainer.visibility = GONE
        mode = DisplayMode.IDLE
        hideAllInnerLayouts()
        val (w, h) = targetSizeFor(DisplayMode.IDLE)
        currentMainWidthPx = w
        currentHeightPx = h
        widthSpringHolder.value = w.toFloat()
        heightSpringHolder.value = h.toFloat()
        updateMainContainerLayoutParams()
        dispatchLayoutSize()
    }
    fun updateMediaState(state: MediaState) {
        mediaState = state
        bindMediaViews(state)
        reconcileQueueAndDisplay()
    }
    fun updateOngoingActivities(activities: List<IslandActivity>) {
        ongoingActivities = activities
        reconcileQueueAndDisplay()
    }
    fun updateSystemRecordingFallback(active: Boolean) {
        if (systemRecordingFallback != active) {
            systemRecordingFallback = active
            reconcileQueueAndDisplay()
        }
    }
    fun updateUnlockAnimState(state: UnlockAnimState) {
        val isReTriggerUnlocked = state == UnlockAnimState.UNLOCKED
        if (unlockAnimState == state && !isReTriggerUnlocked) return
        if (!currentConfig.unlockAnimEnabled && state != UnlockAnimState.NONE) return
        // Do not interrupt active call, reply input, or notification popup
        val hasActiveCall = ongoingActivities.any { it.type == ActivityType.CALL }
        if (state != UnlockAnimState.NONE && (isReplying || hasActiveCall || mode == DisplayMode.NOTIFICATION)) return
        unlockAnimState = state
        when (state) {
            UnlockAnimState.SCANNING -> {
                val label = localizedContext.getString(R.string.unlock_scanning)
                unlockAnimLabelView.text = label
                unlockAnimLabelView.setTextColor(Color.parseColor("#B8E6FF"))
                compactUnlockLabelView.text = label
                compactUnlockLabelView.setTextColor(Color.parseColor("#B8E6FF"))
                transitionTo(DisplayMode.UNLOCK_ANIM)
                unlockAnimView.visibility = VISIBLE
                compactUnlockAnimView.visibility = VISIBLE
                unlockAnimView.setState(state)
                compactUnlockAnimView.setState(state)
            }
            UnlockAnimState.UNLOCKED -> {
                val label = localizedContext.getString(R.string.unlock_unlocked)
                unlockAnimLabelView.text = label
                unlockAnimLabelView.setTextColor(Color.parseColor("#34C759"))
                compactUnlockLabelView.text = label
                compactUnlockLabelView.setTextColor(Color.parseColor("#34C759"))
                transitionTo(DisplayMode.UNLOCK_ANIM)
                unlockAnimView.visibility = VISIBLE
                compactUnlockAnimView.visibility = VISIBLE
                unlockAnimView.setState(state)
                compactUnlockAnimView.setState(state)
            }
            UnlockAnimState.NONE -> {
                unlockAnimView.setState(state)
                compactUnlockAnimView.setState(state)
                if (mode == DisplayMode.UNLOCK_ANIM) {
                    reconcileQueueAndDisplay(forceTransition = true)
                }
            }
        }
    }
    fun updateAssistantWaveState(state: AssistantWaveState) {
        if (assistantWaveState == state) return
        if (!currentConfig.assistantWaveformEnabled && state != AssistantWaveState.NONE) return
        if (isReplying && state != AssistantWaveState.NONE) return
        assistantWaveState = state
        assistantWaveView.setState(state)
        when (state) {
            AssistantWaveState.LISTENING -> {
                assistantLabelView.text = localizedContext.getString(R.string.assistant_listening)
                transitionTo(DisplayMode.ASSISTANT_WAVE)
            }
            AssistantWaveState.SPEAKING -> {
                assistantLabelView.text = localizedContext.getString(R.string.assistant_speaking)
                transitionTo(DisplayMode.ASSISTANT_WAVE)
            }
            AssistantWaveState.NONE -> {
                if (mode == DisplayMode.ASSISTANT_WAVE) {
                    reconcileQueueAndDisplay(forceTransition = true)
                }
            }
        }
    }
    fun updateSystemToast(toast: SystemEventToast?) {
        if (toast == null) {
            activeToast = null
            activeToastId = -1L
            mainHandler.removeCallbacks(toastDismissRunnable)
            if (mode == DisplayMode.SYSTEM_TOAST || systemToastLayout.visibility == VISIBLE) {
                reconcileQueueAndDisplay(forceTransition = true)
            }
            return
        }
        if (toast.id == activeToastId) return
        if (mode == DisplayMode.NOTIFICATION) return
        activeToast = toast
        activeToastId = toast.id
        mainHandler.removeCallbacks(toastDismissRunnable)
        bindSystemToastViews(toast)
        transitionTo(DisplayMode.SYSTEM_TOAST)
        mainHandler.postDelayed(toastDismissRunnable, toast.durationMs.coerceIn(1200L, 4000L))
    }
    private fun exitSystemToastIfActive(targetId: Long) {
        mainHandler.removeCallbacks(toastDismissRunnable)
        if (activeToastId == targetId || mode == DisplayMode.SYSTEM_TOAST) {
            activeToast = null
            activeToastId = -1L
            reconcileQueueAndDisplay(forceTransition = true)
        }
    }
    fun updateNotification(payload: NotificationPayload?) {
        if (!currentConfig.notificationModuleEnabled && payload != null) return
        if (payload != null) {
            val sig = notifSignature(payload)
            if (sig in ignoredNotifSignatures) return
        }
        // Protect active reply input from being interrupted by incoming notifications
        if (isReplying && payload != null && payload.key != notificationPayload?.key) {
            pendingNotificationWhileReplying = payload
            return
        }
        mainHandler.removeCallbacks(autoDismissRunnable)
        if (payload == null) {
            pendingNotificationWhileReplying = null
            notificationPayload = null
            exitReplyMode(retransition = false)
            reconcileQueueAndDisplay(forceTransition = true)
            return
        }
        mainHandler.removeCallbacks(toastDismissRunnable)
        activeToast = null
        activeToastId = -1L
        val isNewNotification = notificationPayload?.key != payload.key
        notificationPayload = payload
        if (isNewNotification) {
            exitReplyMode(retransition = false)
        }
        mainCapsuleContainer.translationX = 0f
        mainCapsuleContainer.alpha = 1f
        bindNotificationViews(payload)
        transitionTo(DisplayMode.NOTIFICATION)
        mainHandler.postDelayed(autoDismissRunnable, notificationDurationMs())
    }
    private fun notifSignature(payload: NotificationPayload): String =
        "${payload.key}|${payload.postTime}"
    private fun markNotificationIgnoredLocally(payload: NotificationPayload) {
        if (ignoredNotifSignatures.size > 64) {
            val first = ignoredNotifSignatures.iterator().next()
            ignoredNotifSignatures.remove(first)
        }
        ignoredNotifSignatures.add(notifSignature(payload))
    }
    private fun reconcileQueueAndDisplay(forceTransition: Boolean = false) {
        val list = mutableListOf<QueueItem>()
        if (currentConfig.ongoingActivitiesEnabled) {
            ongoingActivities.forEach { list.add(QueueItem.Activity(it)) }
            val hasRecordingNotif = ongoingActivities.any { it.type == ActivityType.RECORDING }
            if (systemRecordingFallback && !hasRecordingNotif && assistantWaveState == AssistantWaveState.NONE) {
                list.add(
                    QueueItem.Activity(
                        IslandActivity(
                            key = FALLBACK_RECORDING_KEY,
                            packageName = "",
                            type = ActivityType.RECORDING,
                            title = "",
                            titleResId = R.string.activity_recording,
                            badgeResId = R.string.activity_recording_short
                        )
                    )
                )
            }
        }
        if (currentConfig.mediaModuleEnabled && mediaState.hasActiveSession) {
            list.add(QueueItem.Media(mediaState))
        }
        list.sortWith(
            compareByDescending<QueueItem> { it.priority }
                .thenByDescending { it.updatedAt }
        )
        val swapKey = swappedSecondaryKey
        if (swapKey != null && list.size >= 2) {
            val swapIdx = list.indexOfFirst { it.key == swapKey }
            if (swapIdx > 0) {
                val chosen = list.removeAt(swapIdx)
                list.add(0, chosen)
            } else if (swapIdx < 0) {
                swappedSecondaryKey = null
            }
        } else if (list.size < 2) {
            swappedSecondaryKey = null
        }
        primaryItem = list.getOrNull(0)
        secondaryItem = if (currentConfig.splitIslandEnabled) list.getOrNull(1) else null
        bindSecondaryPill(secondaryItem)
        (primaryItem as? QueueItem.Activity)?.let { bindActivityViews(it.activity) }
        if ((mode == DisplayMode.NOTIFICATION && notificationPayload != null) ||
            (mode == DisplayMode.SYSTEM_TOAST && activeToast != null) ||
            (mode == DisplayMode.UNLOCK_ANIM && unlockAnimState != UnlockAnimState.NONE) ||
            (mode == DisplayMode.ASSISTANT_WAVE && assistantWaveState != AssistantWaveState.NONE)
        ) return
        val nextMode = when (primaryItem) {
            null -> DisplayMode.IDLE
            is QueueItem.Media -> {
                if (mode == DisplayMode.MEDIA_EXPANDED) DisplayMode.MEDIA_EXPANDED
                else DisplayMode.MEDIA_COLLAPSED
            }
            is QueueItem.Activity -> {
                if (mode == DisplayMode.ACTIVITY_EXPANDED) DisplayMode.ACTIVITY_EXPANDED
                else DisplayMode.ACTIVITY_COLLAPSED
            }
        }
        if (forceTransition || nextMode != mode || nextMode == DisplayMode.ACTIVITY_COLLAPSED || nextMode == DisplayMode.ACTIVITY_EXPANDED) {
            transitionTo(nextMode)
        } else {
            updateSecondaryPillVisibility(nextMode)
            dispatchLayoutSize()
        }
    }
    private fun handleSecondaryPillClick() {
        val secondary = secondaryItem ?: return
        swappedSecondaryKey = secondary.key
        reconcileQueueAndDisplay(forceTransition = true)
        when (primaryItem) {
            is QueueItem.Media -> transitionTo(DisplayMode.MEDIA_EXPANDED)
            is QueueItem.Activity -> transitionTo(DisplayMode.ACTIVITY_EXPANDED)
            null -> Unit
        }
    }
    private fun handleTopSafeZoneClick() {
        when (mode) {
            DisplayMode.MEDIA_EXPANDED, DisplayMode.ACTIVITY_EXPANDED ->
                collapseExpandedPanel()
            DisplayMode.NOTIFICATION -> dismissActiveNotificationPanel()
            DisplayMode.SYSTEM_TOAST -> {
                val id = activeToastId
                CoronaEventBus.clearSystemToast(id)
                exitSystemToastIfActive(id)
            }
            else -> Unit
        }
    }
    private fun collapseExpandedPanel() {
        val fallback = when (primaryItem) {
            is QueueItem.Media -> DisplayMode.MEDIA_COLLAPSED
            is QueueItem.Activity -> DisplayMode.ACTIVITY_COLLAPSED
            null -> DisplayMode.IDLE
        }
        transitionTo(fallback)
    }
    private fun dismissActiveNotificationPanel(dismissFromSystemIfAllowed: Boolean = false) {
        mainHandler.removeCallbacks(autoDismissRunnable)
        exitReplyMode(retransition = false)
        val payload = notificationPayload
        val key = payload?.key
        if (payload != null) {
            markNotificationIgnoredLocally(payload)
            if (dismissFromSystemIfAllowed && currentConfig.notifSwipeDismissFromSystem) {
                if (payload.isClearable) {
                    CoronaEventBus.notificationActionDelegate?.dismissSystemNotification(payload.key)
                } else {
                    Log.d("CoronaNotifSkip", "swipe_dismiss_non_clearable key=${payload.key} pkg=${payload.packageName}")
                }
            }
        }
        notificationPayload = null
        mainCapsuleContainer.translationX = 0f
        mainCapsuleContainer.alpha = 1f
        CoronaEventBus.dismissNotification(key)
        val pending = pendingNotificationWhileReplying
        pendingNotificationWhileReplying = null
        if (pending != null) {
            updateNotification(pending)
        } else {
            reconcileQueueAndDisplay(forceTransition = true)
        }
    }
    private fun isPointInsideView(view: View, rawX: Float, rawY: Float): Boolean {
        if (view.visibility != VISIBLE || view.width <= 0 || view.height <= 0) return false
        view.getLocationOnScreen(tempScreenLoc)
        tempRect.set(
            tempScreenLoc[0],
            tempScreenLoc[1],
            tempScreenLoc[0] + view.width,
            tempScreenLoc[1] + view.height
        )
        return tempRect.contains(rawX.toInt(), rawY.toInt())
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_OUTSIDE) {
            when (mode) {
                DisplayMode.MEDIA_EXPANDED, DisplayMode.ACTIVITY_EXPANDED -> {
                    collapseExpandedPanel()
                    return true
                }
                DisplayMode.NOTIFICATION -> {
                    if (currentConfig.notifTapAnywhereToClose) {
                        dismissActiveNotificationPanel(dismissFromSystemIfAllowed = false)
                        return true
                    }
                    return false
                }
                DisplayMode.SYSTEM_TOAST -> {
                    val id = activeToastId
                    CoronaEventBus.clearSystemToast(id)
                    exitSystemToastIfActive(id)
                    return true
                }
                else -> return false
            }
        }
        return super.onTouchEvent(event)
    }
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val isCollapsedState = mode == DisplayMode.IDLE ||
            mode == DisplayMode.MEDIA_COLLAPSED ||
            mode == DisplayMode.ACTIVITY_COLLAPSED
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = event.rawX
                touchDownY = event.rawY
                swipeTriggered = false
                horizontalDraggingNotif = false
                touchDownInNotifActions = mode == DisplayMode.NOTIFICATION &&
                    isPointInsideView(notifActionsScroll, event.rawX, event.rawY)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isSeeking && !swipeTriggered) {
                    val deltaX = event.rawX - touchDownX
                    val deltaY = event.rawY - touchDownY
                    if (isCollapsedState) {
                        if (deltaY > dpToPx(24f) && abs(deltaY) > abs(deltaX) * 1.3f) {
                            swipeTriggered = true
                            mainCapsuleContainer.cancelLongPress()
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            onOpenNotificationShade()
                            return true
                        }
                    } else if (mode == DisplayMode.NOTIFICATION && !isReplying && !touchDownInNotifActions) {
                        if (currentConfig.notifSwipeHorizontalDismiss &&
                            (horizontalDraggingNotif || (abs(deltaX) > touchSlop && abs(deltaX) > abs(deltaY) * 1.3f))
                        ) {
                            horizontalDraggingNotif = true
                            mainCapsuleContainer.cancelLongPress()
                            mainCapsuleContainer.translationX = deltaX
                            val fadeDist = dpToPx(160f).toFloat().coerceAtLeast(1f)
                            mainCapsuleContainer.alpha = (1f - abs(deltaX) / fadeDist).coerceIn(0.25f, 1f)
                            return true
                        }
                        if (currentConfig.notifSwipeUpCollapse &&
                            deltaY < -dpToPx(24f) && abs(deltaY) > abs(deltaX) * 1.3f
                        ) {
                            swipeTriggered = true
                            dismissActiveNotificationPanel(dismissFromSystemIfAllowed = false)
                            return true
                        }
                    } else if (mode != DisplayMode.NOTIFICATION &&
                        deltaY < -dpToPx(24f) && abs(deltaY) > abs(deltaX) * 1.2f
                    ) {
                        swipeTriggered = true
                        when (mode) {
                            DisplayMode.SYSTEM_TOAST -> {
                                val id = activeToastId
                                CoronaEventBus.clearSystemToast(id)
                                exitSystemToastIfActive(id)
                            }
                            else -> collapseExpandedPanel()
                        }
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (horizontalDraggingNotif) {
                    val deltaX = event.rawX - touchDownX
                    horizontalDraggingNotif = false
                    val threshold = dpToPx(64f).toFloat()
                    if (event.actionMasked == MotionEvent.ACTION_UP && abs(deltaX) >= threshold) {
                        val animScale = Settings.Global.getFloat(
                            context.contentResolver,
                            Settings.Global.ANIMATOR_DURATION_SCALE,
                            1f
                        )
                        if (animScale > 0f) {
                            val dir = if (deltaX >= 0f) 1f else -1f
                            mainCapsuleContainer.animate()
                                .translationX(dir * resources.displayMetrics.widthPixels * 0.6f)
                                .alpha(0f)
                                .setDuration(140L)
                                .withEndAction {
                                    dismissActiveNotificationPanel(dismissFromSystemIfAllowed = true)
                                }
                                .start()
                        } else {
                            dismissActiveNotificationPanel(dismissFromSystemIfAllowed = true)
                        }
                    } else {
                        mainCapsuleContainer.animate()
                            .translationX(0f)
                            .alpha(1f)
                            .setDuration(160L)
                            .start()
                    }
                    return true
                }
                if (swipeTriggered) {
                    swipeTriggered = false
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isReplying && event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            exitReplyMode()
            mainHandler.removeCallbacks(autoDismissRunnable)
            mainHandler.postDelayed(autoDismissRunnable, notificationDurationMs())
            return true
        }
        return super.dispatchKeyEvent(event)
    }
    private fun handleRootClick() {
        when (mode) {
            DisplayMode.IDLE -> {
                if (currentConfig.idleTapBounceEnabled) {
                    triggerIdleTapBounce()
                }
            }
            DisplayMode.MEDIA_COLLAPSED -> transitionTo(DisplayMode.MEDIA_EXPANDED)
            DisplayMode.MEDIA_EXPANDED -> openActiveMediaApp()
            DisplayMode.ACTIVITY_COLLAPSED -> transitionTo(DisplayMode.ACTIVITY_EXPANDED)
            DisplayMode.ACTIVITY_EXPANDED -> {
                val intent = (primaryItem as? QueueItem.Activity)?.activity?.contentIntent
                if (intent != null) {
                    sendPendingIntent(intent)
                }
                collapseExpandedPanel()
            }
            DisplayMode.SYSTEM_TOAST -> {
                val id = activeToastId
                CoronaEventBus.clearSystemToast(id)
                exitSystemToastIfActive(id)
            }
            DisplayMode.UNLOCK_ANIM -> {
                unlockAnimState = UnlockAnimState.NONE
                unlockAnimView.setState(UnlockAnimState.NONE)
                CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
                reconcileQueueAndDisplay(forceTransition = true)
            }
            DisplayMode.ASSISTANT_WAVE -> {
                onDismissAssistantWave()
            }
            DisplayMode.NOTIFICATION -> {
                if (isReplying) return
                val contentIntent = notificationPayload?.contentIntent
                if (currentConfig.notifTapAnywhereToClose &&
                    currentConfig.notifTapCloseScope == "CARD_AND_OUTSIDE"
                ) {
                    dismissActiveNotificationPanel(dismissFromSystemIfAllowed = false)
                } else if (contentIntent != null) {
                    sendPendingIntent(contentIntent)
                    dismissActiveNotificationPanel(dismissFromSystemIfAllowed = false)
                }
            }
        }
    }
    private fun handleRootLongClick(): Boolean {
        if (swipeTriggered) return false
        return when (currentConfig.islandLongPressAction) {
            "NONE" -> false
            "PRIMARY_ACTION" -> performLongPressPrimaryAction()
            "VOICE_ASSISTANT" -> {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onLaunchVoiceAssistant()
                true
            }
            else -> performLongPressOpenApp()
        }
    }
    private fun performLongPressOpenApp(): Boolean {
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        when (mode) {
            DisplayMode.MEDIA_COLLAPSED, DisplayMode.MEDIA_EXPANDED -> openActiveMediaApp()
            DisplayMode.ACTIVITY_COLLAPSED, DisplayMode.ACTIVITY_EXPANDED -> {
                val act = (primaryItem as? QueueItem.Activity)?.activity ?: return false
                val intent = act.contentIntent
                if (intent != null) {
                    sendPendingIntent(intent)
                } else if (act.packageName.isNotBlank()) {
                    context.packageManager.getLaunchIntentForPackage(act.packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }?.let { runCatching { context.startActivity(it) } }
                }
                collapseExpandedPanel()
            }
            DisplayMode.NOTIFICATION -> {
                val payload = notificationPayload ?: return false
                val intent = payload.contentIntent
                if (intent != null) {
                    sendPendingIntent(intent)
                } else if (payload.packageName.isNotBlank()) {
                    context.packageManager.getLaunchIntentForPackage(payload.packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }?.let { runCatching { context.startActivity(it) } }
                }
                dismissActiveNotificationPanel()
            }
            DisplayMode.IDLE -> {
                val settingsIntent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(settingsIntent) }
            }
            DisplayMode.SYSTEM_TOAST, DisplayMode.UNLOCK_ANIM, DisplayMode.ASSISTANT_WAVE -> return false
        }
        return true
    }
    private fun performLongPressPrimaryAction(): Boolean {
        when (mode) {
            DisplayMode.MEDIA_COLLAPSED, DisplayMode.MEDIA_EXPANDED -> {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                CoronaEventBus.mediaControlDelegate?.togglePlayPause()
                return true
            }
            DisplayMode.ACTIVITY_COLLAPSED, DisplayMode.ACTIVITY_EXPANDED -> {
                val act = (primaryItem as? QueueItem.Activity)?.activity ?: return false
                val firstAction = act.actions.firstOrNull { it.remoteInput == null } ?: return false
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                sendPendingIntent(firstAction.actionIntent)
                return true
            }
            DisplayMode.NOTIFICATION -> {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                dismissActiveNotificationPanel()
                return true
            }
            else -> return false
        }
    }
    private fun openActiveMediaApp() {
        val sessionPending = mediaState.sessionActivity
        if (sessionPending != null) {
            sendPendingIntent(sessionPending)
            collapseExpandedPanel()
            return
        }
        val pkg = mediaState.packageName
        if (pkg.isNotBlank()) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null) {
                runCatching { context.startActivity(launchIntent) }
            }
        }
        collapseExpandedPanel()
    }
    private fun sendPendingIntent(pendingIntent: PendingIntent) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 36) {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                    )
                pendingIntent.send(context, 0, null, null, null, null, options.toBundle())
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                pendingIntent.send(context, 0, null, null, null, null, options.toBundle())
            } else {
                pendingIntent.send()
            }
        }
    }
    private fun notificationDurationMs(): Long =
        currentConfig.notificationDurationSec.coerceIn(2, 15) * 1000L
    private fun bindSystemToastViews(toast: SystemEventToast) {
        val titleStr = if (toast.titleRes != 0) {
            localizedContext.getString(toast.titleRes)
        } else {
            toast.titleText
        }
        val sub = if (toast.subtitleRes != 0) {
            localizedContext.getString(toast.subtitleRes)
        } else {
            toast.subtitleText
        }
        toastIconView.setImageResource(toast.iconRes)
        toastIconView.setColorFilter(toast.accentColor)
        toastTitleView.text = titleStr
        if (sub.isBlank()) {
            toastSubtitleView.visibility = GONE
        } else {
            toastSubtitleView.visibility = VISIBLE
            toastSubtitleView.text = sub
        }
        // Compact 3-column pill views
        compactToastIconView.setImageResource(toast.iconRes)
        compactToastIconView.setColorFilter(toast.accentColor)
        compactToastBadgeView.text = if (sub.isNotBlank()) sub.take(8) else titleStr.take(6)
        compactToastBadgeView.setTextColor(toast.accentColor)
    }
    private fun bindSecondaryPill(item: QueueItem?) {
        when (item) {
            is QueueItem.Media -> {
                if (item.state.albumArt != null) {
                    secondaryIconView.clearColorFilter()
                    secondaryIconView.setImageBitmap(item.state.albumArt)
                } else {
                    secondaryIconView.setColorFilter(Color.WHITE)
                    secondaryIconView.setImageResource(R.drawable.ic_corona_play)
                }
            }
            is QueueItem.Activity -> {
                if (item.activity.icon != null) {
                    secondaryIconView.setColorFilter(item.activity.accentColor)
                    secondaryIconView.setImageBitmap(item.activity.icon)
                } else {
                    secondaryIconView.setColorFilter(item.activity.accentColor)
                    secondaryIconView.setImageResource(android.R.drawable.ic_dialog_info)
                }
            }
            null -> Unit
        }
    }
    private fun bindActivityViews(act: IslandActivity) {
        val isRecording = act.type == ActivityType.RECORDING
        activityRecordingDotView.visibility = if (isRecording) VISIBLE else GONE
        activityMiniIconView.visibility = if (isRecording) GONE else VISIBLE
        activityExpandedRecDotView.visibility = if (isRecording) VISIBLE else GONE
        if (act.icon != null) {
            activityMiniIconView.setColorFilter(act.accentColor)
            activityMiniIconView.setImageBitmap(act.icon)
            activityExpandedIconView.setColorFilter(act.accentColor)
            activityExpandedIconView.setImageBitmap(act.icon)
        } else {
            activityMiniIconView.setColorFilter(act.accentColor)
            activityMiniIconView.setImageResource(android.R.drawable.ic_dialog_info)
            activityExpandedIconView.setColorFilter(act.accentColor)
            activityExpandedIconView.setImageResource(android.R.drawable.ic_dialog_info)
        }
        val badge = when {
            act.isPaused && act.displayTimeText.isNotBlank() -> act.displayTimeText
            !act.isPaused && act.chronometerTargetEpochMs > 0L ->
                ActivityParser.formatChronometer(act.chronometerTargetEpochMs, act.isCountDown)
            act.badgeResId != 0 -> localizedContext.getString(act.badgeResId)
            else -> act.badgeText
        }
        activityBadgeView.text = badge
        activityBadgeView.setTextColor(act.accentColor)
        activityExpandedBadgeView.text = badge
        activityExpandedBadgeView.setTextColor(act.accentColor)
        val resolvedTitle = if (act.titleResId != 0) {
            localizedContext.getString(act.titleResId)
        } else {
            act.title.ifBlank { localizedContext.getString(ActivityType.defaultTitleRes(act.type)) }
        }
        activityExpandedTitleView.text = resolvedTitle
        if (act.subtitle.isBlank() || act.subtitle == resolvedTitle) {
            activityExpandedSubtitleView.visibility = GONE
        } else {
            activityExpandedSubtitleView.visibility = VISIBLE
            activityExpandedSubtitleView.text = act.subtitle
        }
        if (act.progressMax > 0 || act.indeterminate) {
            activityProgressBar.visibility = VISIBLE
            activityProgressBar.isIndeterminate = act.indeterminate
            if (!act.indeterminate) {
                activityProgressBar.max = act.progressMax
                activityProgressBar.progress = act.progress.coerceIn(0, act.progressMax)
            }
            activityProgressBar.progressTintList = ColorStateList.valueOf(act.accentColor)
        } else {
            activityProgressBar.visibility = GONE
        }
        populateActionChips(
            container = activityActionsContainer,
            scroll = activityActionsScroll,
            actions = act.actions,
            isNotification = false
        )
    }
    private fun bindMediaViews(state: MediaState) {
        if (state.albumArt != null) {
            miniArtView.setImageBitmap(state.albumArt)
            mediaArtView.setImageBitmap(state.albumArt)
            if (state.albumArt !== sampledArtRef) {
                sampledArtRef = state.albumArt
                extractDynamicAccentColorAsync(state.albumArt)
            }
        } else {
            sampledArtRef = null
            dynamicAccentColor = Color.parseColor("#0A84FF")
            recomputeEffectiveAccentColor()
            miniArtView.setImageResource(R.drawable.ic_corona_play)
            mediaArtView.setImageResource(R.drawable.ic_corona_play)
        }
        miniMediaStatusView.setStatus(state.isPlaying, state.isBuffering, effectiveAccentColor)
        mediaSeekBar.setAccentColor(effectiveAccentColor)
        mediaSeekBar.setStyle(currentConfig.mediaProgressStyle)
        mediaSeekBar.setPlaying(state.isPlaying)
        mediaTitleView.text = state.title.ifEmpty { localizedContext.getString(R.string.island_unknown_track) }
        mediaArtistView.text = state.artist.ifEmpty { state.packageName }
        switchSessionBtn.visibility = if (state.sessionCount > 1) VISIBLE else INVISIBLE
        audioOutputBtn.visibility = if (currentConfig.mediaOutputButtonEnabled) VISIBLE else INVISIBLE
        playPauseBtn.setImageResource(
            if (state.isPlaying) R.drawable.ic_corona_pause else R.drawable.ic_corona_play
        )
        val maxDur = state.durationMs.coerceAtLeast(1L).toInt()
        if (!isSeeking) {
            mediaSeekBar.setMax(maxDur)
            mediaSeekBar.setProgress(state.positionMs.coerceIn(0L, maxDur.toLong()).toInt())
            mediaElapsedView.text = formatMs(state.positionMs)
            mediaDurationView.text = formatMs(state.durationMs)
        }
        updateMediaBlurBackground()
    }
    private fun extractDynamicAccentColorAsync(bitmap: Bitmap) {
        Thread {
            val color = sampleDominantAccentColor(bitmap)
            mainHandler.post {
                if (sampledArtRef === bitmap) {
                    dynamicAccentColor = color
                    recomputeEffectiveAccentColor()
                }
            }
        }.start()
    }
    private fun sampleDominantAccentColor(bitmap: Bitmap): Int {
        return runCatching {
            val scaled = Bitmap.createScaledBitmap(bitmap, 12, 12, true)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            for (y in 2 until 10) {
                for (x in 2 until 10) {
                    val px = scaled.getPixel(x, y)
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    val maxC = maxOf(r, g, b)
                    val minC = minOf(r, g, b)
                    val sat = if (maxC > 0) (maxC - minC).toFloat() / maxC else 0f
                    val weight = if (sat > 0.25f) 3L else 1L
                    rSum += r * weight
                    gSum += g * weight
                    bSum += b * weight
                    count += weight
                }
            }
            if (scaled !== bitmap) scaled.recycle()
            if (count == 0L) return@runCatching Color.parseColor("#0A84FF")
            val avg = Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
            val hsv = FloatArray(3)
            Color.colorToHSV(avg, hsv)
            hsv[1] = hsv[1].coerceAtLeast(0.42f).coerceAtMost(0.95f)
            hsv[2] = hsv[2].coerceAtLeast(0.78f).coerceAtMost(1.0f)
            Color.HSVToColor(hsv)
        }.getOrDefault(Color.parseColor("#0A84FF"))
    }
    private fun recomputeEffectiveAccentColor() {
        effectiveAccentColor = if (currentConfig.accentColorMode == "CUSTOM") {
            currentConfig.customAccentColor
        } else {
            dynamicAccentColor
        }
        mediaSeekBar.setAccentColor(effectiveAccentColor)
        miniMediaStatusView.setStatus(mediaState.isPlaying, mediaState.isBuffering, effectiveAccentColor)
        updateCapsuleBorderGlow()
    }
    private fun updateCapsuleBorderGlow() {
        when {
            borderFlashActive -> {
                val c = Color.argb(120, Color.red(effectiveAccentColor), Color.green(effectiveAccentColor), Color.blue(effectiveAccentColor))
                bgDrawable.setStroke(dpToPx(1.2f).coerceAtLeast(1), c)
            }
            currentConfig.capsuleBorderGlowEnabled -> {
                val c = Color.argb(150, Color.red(effectiveAccentColor), Color.green(effectiveAccentColor), Color.blue(effectiveAccentColor))
                bgDrawable.setStroke(dpToPx(1.2f).coerceAtLeast(1), c)
            }
            else -> {
                bgDrawable.setStroke(0, Color.TRANSPARENT)
            }
        }
    }
    private fun triggerIdleTapBounce() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        borderFlashActive = true
        updateCapsuleBorderGlow()
        mainHandler.removeCallbacks(borderFlashResetRunnable)
        mainHandler.postDelayed(borderFlashResetRunnable, 220L)
        val animScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        if (animScale == 0f) return
        bounceScaleXSpring.cancel()
        bounceScaleYSpring.cancel()
        mainCapsuleContainer.scaleX = 1.08f
        mainCapsuleContainer.scaleY = 0.94f
        bounceScaleXSpring.animateToFinalPosition(1f)
        bounceScaleYSpring.animateToFinalPosition(1f)
    }
    private fun updateMediaBlurBackground() {
        val showBlur = mode == DisplayMode.MEDIA_EXPANDED &&
            currentConfig.mediaBlurBackgroundEnabled &&
            mediaState.albumArt != null
        if (showBlur) {
            val radius = currentConfig.mediaBlurRadius.coerceIn(0f, 100f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && appliedMediaBlurRadius != radius) {
                appliedMediaBlurRadius = radius
                if (radius <= 1f) {
                    mediaBgImageView.setRenderEffect(null)
                } else {
                    mediaBgImageView.setRenderEffect(
                        RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
                    )
                }
            }
            mediaBgImageView.setImageBitmap(mediaState.albumArt)
            mediaBgImageView.visibility = VISIBLE
            mediaBgScrimView.visibility = VISIBLE
        } else {
            mediaBgImageView.visibility = GONE
            mediaBgScrimView.visibility = GONE
        }
    }
    private fun bindNotificationViews(payload: NotificationPayload) {
        if (payload.appIcon != null) {
            notifIconView.setImageBitmap(payload.appIcon)
        } else {
            notifIconView.setImageResource(android.R.drawable.ic_dialog_info)
        }
        notifHeaderView.text = "${payload.appName} · ${payload.title}"
        if (payload.text.isBlank() || payload.text == payload.title) {
            notifBodyView.visibility = GONE
        } else {
            notifBodyView.visibility = VISIBLE
            notifBodyView.text = payload.text
        }
        if (payload.bigPicture != null) {
            notifBigPictureView.setImageBitmap(payload.bigPicture)
            notifBigPictureView.visibility = VISIBLE
        } else {
            notifBigPictureView.setImageDrawable(null)
            notifBigPictureView.visibility = GONE
        }
        val mirrorActions = if (currentConfig.notificationQuickReplyEnabled) {
            payload.actions
        } else {
            payload.actions.filter { it.remoteInput == null && !isMarkReadTitle(it.title) }
        }
        val renderedMirror = if (!isReplying && mirrorActions.isNotEmpty()) {
            populateActionChips(
                container = notifActionsContainer,
                scroll = notifActionsScroll,
                actions = mirrorActions,
                isNotification = true
            )
            true
        } else {
            notifActionsContainer.removeAllViews()
            notifActionsScroll.visibility = GONE
            false
        }
        val showLegacyReply = !renderedMirror && currentConfig.notificationQuickReplyEnabled && payload.replyAction != null
        val showLegacyMarkRead = !renderedMirror && currentConfig.notificationQuickReplyEnabled && payload.markReadIntent != null
        replyBtn.visibility = if (showLegacyReply) VISIBLE else GONE
        markReadBtn.visibility = if (showLegacyMarkRead) VISIBLE else GONE
        if (!isReplying) {
            notifActionsRow.visibility = if (showLegacyReply || showLegacyMarkRead) VISIBLE else GONE
        }
    }
    private fun isMarkReadTitle(title: String): Boolean {
        val lower = title.lowercase(Locale.ROOT)
        return lower.contains("已讀") || lower.contains("read")
    }
    private fun populateActionChips(
        container: LinearLayout,
        scroll: HorizontalScrollView,
        actions: List<IslandAction>,
        isNotification: Boolean
    ) {
        container.removeAllViews()
        if (actions.isEmpty()) {
            scroll.visibility = GONE
            return
        }
        actions.forEachIndexed { idx, action ->
            val chip = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = createPillRippleDrawable(dpToPx(16f).toFloat())
                setPadding(dpToPx(12f), dpToPx(7f), dpToPx(14f), dpToPx(7f))
                attachPressScaleFeedback(this)
                setOnClickListener {
                    handleIslandActionClick(action, isNotification)
                }
            }
            if (action.icon != null) {
                val iconView = ImageView(context).apply {
                    setImageBitmap(action.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                val iconSize = dpToPx(14f)
                chip.addView(
                    iconView,
                    LayoutParams(iconSize, iconSize).apply { marginEnd = dpToPx(5f) }
                )
            }
            val labelText = TextView(context).apply {
                text = action.title.ifBlank { localizedContext.getString(R.string.island_reply) }
                setTextColor(Color.WHITE)
                textSize = 11.5f
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
            }
            chip.addView(labelText)
            container.addView(
                chip,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    if (idx < actions.lastIndex) marginEnd = dpToPx(6f)
                }
            )
        }
        scroll.visibility = VISIBLE
    }
    private fun handleIslandActionClick(action: IslandAction, isNotification: Boolean) {
        if (action.remoteInput != null && isNotification) {
            enterReplyMode(
                NotificationReplyAction(
                    label = action.title.ifBlank { localizedContext.getString(R.string.island_reply) },
                    remoteInput = action.remoteInput,
                    actionIntent = action.actionIntent
                )
            )
            return
        }
        sendPendingIntent(action.actionIntent)
        if (isNotification) {
            dismissActiveNotificationPanel()
        }
    }
    private fun cancelReplyKeyboardRetry() {
        replyKeyboardRunnable?.let { mainHandler.removeCallbacks(it) }
        replyKeyboardRunnable = null
    }
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus && isReplying) {
            requestReplyKeyboard(0)
        }
    }
    private fun requestReplyKeyboard(attempt: Int = 0) {
        cancelReplyKeyboardRetry()
        if (!isReplying) return
        val runnable = Runnable {
            if (!isReplying) return@Runnable
            if (replyEditText.visibility != VISIBLE || replyEditText.width <= 0 || replyEditText.height <= 0) {
                if (attempt < 6) requestReplyKeyboard(attempt + 1)
                return@Runnable
            }
            replyEditText.requestFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            var shown = false
            val winFocus = hasWindowFocus()
            if (winFocus) {
                ViewCompat.getWindowInsetsController(replyEditText)?.show(WindowInsetsCompat.Type.ime())
                if (imm.isActive(replyEditText)) {
                    shown = imm.showSoftInput(replyEditText, InputMethodManager.SHOW_IMPLICIT)
                }
            }
            Log.d(
                "CoronaIme",
                "attempt=$attempt winFocus=$winFocus viewFocus=${replyEditText.isFocused} immActive=${imm.isActive(replyEditText)} shown=$shown"
            )
            if (!shown && attempt < 6) {
                requestReplyKeyboard(attempt + 1)
            }
        }
        replyKeyboardRunnable = runnable
        mainHandler.postDelayed(runnable, if (attempt == 0) 0L else 50L)
    }
    private fun enterReplyMode(overrideAction: NotificationReplyAction? = null) {
        isReplying = true
        activeReplyAction = overrideAction ?: notificationPayload?.replyAction
        mainHandler.removeCallbacks(autoDismissRunnable)
        replyInputRow.visibility = VISIBLE
        notifActionsRow.visibility = GONE
        notifActionsScroll.visibility = GONE
        onInputFocusChanged(true)
        transitionTo(DisplayMode.NOTIFICATION)
        requestReplyKeyboard(0)
    }
    private fun exitReplyMode(retransition: Boolean = true) {
        if (!isReplying) return
        isReplying = false
        activeReplyAction = null
        cancelReplyKeyboardRetry()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(replyEditText.windowToken, 0)
        replyEditText.setText("")
        replyInputRow.visibility = GONE
        val hasMirror = notifActionsContainer.childCount > 0
        notifActionsScroll.visibility = if (hasMirror) VISIBLE else GONE
        val hasActions = !hasMirror && (replyBtn.visibility == VISIBLE || markReadBtn.visibility == VISIBLE)
        notifActionsRow.visibility = if (hasActions) VISIBLE else GONE
        onInputFocusChanged(false)
        if (retransition && mode == DisplayMode.NOTIFICATION) {
            transitionTo(DisplayMode.NOTIFICATION)
        }
    }
    private fun sendSamsungMediaOutputBroadcast(pkg: String): Boolean {
        return try {
            val intent = Intent("com.android.systemui.action.OPEN_MEDIA_OUTPUT").apply {
                setPackage("com.android.systemui")
                putExtra("extra_isOccluded", false)
                putExtra("extra_from", 60)
                if (pkg.isNotBlank()) {
                    putExtra("extra_cp_package", pkg)
                }
            }
            context.sendBroadcast(intent)
            Log.d("OutputSwitcher", "direct OPEN_MEDIA_OUTPUT sent=true pkg=$pkg")
            true
        } catch (t: Throwable) {
            Log.w("OutputSwitcher", "direct OPEN_MEDIA_OUTPUT sent=false pkg=$pkg", t)
            false
        }
    }
    private fun launchOutputSwitcherActivity() {
        val intent = Intent(context, OutputSwitcherActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        val optionsBundle = if (Build.VERSION.SDK_INT >= 36) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                ).toBundle()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                ).toBundle()
        } else {
            null
        }
        val started = runCatching {
            context.startActivity(intent, optionsBundle)
            true
        }.onFailure {
            Log.w("OutputSwitcher", "launchOutputSwitcherActivity failed", it)
        }.getOrDefault(false)
        if (!started) {
            openVolumePanelOrSlider()
        }
    }
    private fun openSystemAudioOutputPanel() {
        collapseExpandedPanel()
        val pkg = mediaState.packageName
        when (currentConfig.mediaOutputMode) {
            "SYSTEM_SWITCHER" -> {
                launchOutputSwitcherActivity()
            }
            "SAMSUNG_SHIZUKU" -> {
                if (ShizukuBridge.isShizukuPermissionGranted()) {
                    Thread {
                        val ok = ShizukuBridge.launchMediaOutputViaShizuku(pkg)
                        Log.d("OutputSwitcher", "shizuku OPEN_MEDIA_OUTPUT ok=$ok pkg=$pkg")
                        if (!ok) {
                            mainHandler.post {
                                if (!sendSamsungMediaOutputBroadcast(pkg)) {
                                    openVolumePanelOrSlider()
                                }
                            }
                        }
                    }.start()
                } else {
                    if (!sendSamsungMediaOutputBroadcast(pkg)) {
                        openVolumePanelOrSlider()
                    }
                }
            }
            else -> {
                if (!sendSamsungMediaOutputBroadcast(pkg)) {
                    openVolumePanelOrSlider()
                }
            }
        }
    }
    private fun openVolumePanelOrSlider() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val panelIntent = Intent(Settings.Panel.ACTION_VOLUME).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(panelIntent)
                true
            }.getOrDefault(false)
            if (started) return
        }
        showMusicVolumeSlider()
    }
    private fun showMusicVolumeSlider() {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_SAME,
            AudioManager.FLAG_SHOW_UI
        )
    }
    private fun submitReply() {
        val action = activeReplyAction ?: notificationPayload?.replyAction ?: return
        val text = replyEditText.text?.toString().orEmpty()
        if (ReplyHandler.sendReply(context, action, text)) {
            dismissActiveNotificationPanel()
        }
    }
    private fun hideAllInnerLayouts() {
        collapsedMediaRow.visibility = GONE
        collapsedActivityRow.visibility = GONE
        mediaExpandedLayout.visibility = GONE
        activityExpandedLayout.visibility = GONE
        systemToastLayout.visibility = GONE
        compactToastRow.visibility = GONE
        notifLayout.visibility = GONE
        unlockAnimLayout.visibility = GONE
        compactUnlockRow.visibility = GONE
        assistantWaveLayout.visibility = GONE
        collapseTapZone.visibility = GONE
        mediaBgImageView.visibility = GONE
        mediaBgScrimView.visibility = GONE
    }
    private fun updateSecondaryPillVisibility(targetMode: DisplayMode) {
        val showSplit = (targetMode == DisplayMode.MEDIA_COLLAPSED || targetMode == DisplayMode.ACTIVITY_COLLAPSED) &&
            secondaryItem != null &&
            currentConfig.splitIslandEnabled
        secondaryPillContainer.visibility = if (showSplit) VISIBLE else GONE
    }
    private fun transitionTo(nextMode: DisplayMode) {
        mode = nextMode
        hideAllInnerLayouts()
        when (nextMode) {
            DisplayMode.IDLE -> Unit
            DisplayMode.MEDIA_COLLAPSED -> collapsedMediaRow.visibility = VISIBLE
            DisplayMode.MEDIA_EXPANDED -> {
                mediaExpandedLayout.visibility = VISIBLE
                collapseTapZone.visibility = VISIBLE
            }
            DisplayMode.ACTIVITY_COLLAPSED -> collapsedActivityRow.visibility = VISIBLE
            DisplayMode.ACTIVITY_EXPANDED -> {
                activityExpandedLayout.visibility = VISIBLE
                collapseTapZone.visibility = VISIBLE
            }
            DisplayMode.SYSTEM_TOAST -> {
                if (currentConfig.compactSystemEventsEnabled) {
                    compactToastRow.visibility = VISIBLE
                } else {
                    systemToastLayout.visibility = VISIBLE
                    collapseTapZone.visibility = VISIBLE
                }
            }
            DisplayMode.NOTIFICATION -> {
                notifLayout.visibility = VISIBLE
                collapseTapZone.visibility = VISIBLE
            }
            DisplayMode.UNLOCK_ANIM -> {
                if (currentConfig.compactSystemEventsEnabled) {
                    compactUnlockRow.visibility = VISIBLE
                } else {
                    unlockAnimLayout.visibility = VISIBLE
                }
            }
            DisplayMode.ASSISTANT_WAVE -> {
                assistantWaveLayout.visibility = VISIBLE
            }
        }
        val coveringCutout = nextMode == DisplayMode.MEDIA_EXPANDED ||
            nextMode == DisplayMode.ACTIVITY_EXPANDED ||
            (nextMode == DisplayMode.SYSTEM_TOAST && !currentConfig.compactSystemEventsEnabled) ||
            nextMode == DisplayMode.NOTIFICATION ||
            (nextMode == DisplayMode.UNLOCK_ANIM && !currentConfig.compactSystemEventsEnabled) ||
            nextMode == DisplayMode.ASSISTANT_WAVE
        onOverlayCoveringCutoutChanged(coveringCutout)
        updateMediaBlurBackground()
        updateSecondaryPillVisibility(nextMode)
        mainHandler.removeCallbacks(chronometerRunnable)
        val act = (primaryItem as? QueueItem.Activity)?.activity
        if (act != null && !act.isPaused && act.chronometerTargetEpochMs > 0L &&
            (nextMode == DisplayMode.ACTIVITY_COLLAPSED || nextMode == DisplayMode.ACTIVITY_EXPANDED)
        ) {
            mainHandler.postDelayed(chronometerRunnable, 1000L)
        }
        val (targetW, targetH) = targetSizeFor(nextMode)
        animateSize(targetW, targetH)
    }
    private fun targetSizeFor(targetMode: DisplayMode): Pair<Int, Int> {
        return when (targetMode) {
            DisplayMode.IDLE -> dpToPx(currentConfig.widthDp) to dpToPx(currentConfig.heightDp)
            DisplayMode.MEDIA_COLLAPSED, DisplayMode.ACTIVITY_COLLAPSED ->
                computeCollapsedWidthPx() to dpToPx(currentConfig.heightDp)
            DisplayMode.SYSTEM_TOAST -> {
                if (currentConfig.compactSystemEventsEnabled) {
                    computeCompactEventWidthPx() to dpToPx(currentConfig.heightDp)
                } else {
                    val w = expandedWidthPx()
                    w to measureContentHeightPx(systemToastLayout, w, minHeightDp = 64f, maxHeightDp = 120f)
                }
            }
            DisplayMode.MEDIA_EXPANDED -> {
                val w = expandedWidthPx()
                w to measureContentHeightPx(mediaExpandedLayout, w, minHeightDp = 148f, maxHeightDp = 240f)
            }
            DisplayMode.ACTIVITY_EXPANDED -> {
                val w = expandedWidthPx()
                w to measureContentHeightPx(activityExpandedLayout, w, minHeightDp = 88f, maxHeightDp = 190f)
            }
            DisplayMode.NOTIFICATION -> {
                val w = expandedWidthPx()
                val maxNotifDp = (resources.displayMetrics.heightPixels * 0.45f) / resources.displayMetrics.density
                w to measureContentHeightPx(
                    notifLayout,
                    w,
                    minHeightDp = 80f,
                    maxHeightDp = maxOf(240f, maxNotifDp)
                )
            }
            DisplayMode.UNLOCK_ANIM -> {
                if (currentConfig.compactSystemEventsEnabled) {
                    computeCompactEventWidthPx() to dpToPx(currentConfig.heightDp)
                } else {
                    val w = minOf(dpToPx(196f), expandedWidthPx())
                    w to measureContentHeightPx(unlockAnimLayout, w, minHeightDp = 64f, maxHeightDp = 96f)
                }
            }
            DisplayMode.ASSISTANT_WAVE -> {
                val w = minOf(dpToPx(248f), expandedWidthPx())
                w to measureContentHeightPx(assistantWaveLayout, w, minHeightDp = 62f, maxHeightDp = 94f)
            }
        }
    }
    private fun expandedWidthPx(): Int {
        val screenWidthPx = resources.displayMetrics.widthPixels
        return minOf(dpToPx(336f), screenWidthPx - dpToPx(24f))
    }
    private fun measureContentHeightPx(
        targetView: View,
        widthPx: Int,
        minHeightDp: Float,
        maxHeightDp: Float
    ): Int {
        val wSpec = MeasureSpec.makeMeasureSpec(widthPx, MeasureSpec.EXACTLY)
        val hSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        targetView.measure(wSpec, hSpec)
        return targetView.measuredHeight.coerceIn(dpToPx(minHeightDp), dpToPx(maxHeightDp))
    }
    private fun computeCompactEventWidthPx(): Int {
        val dm = resources.displayMetrics
        val gapDp = collapsedCenterGapPx() / dm.density
        val wingDp = 64f
        val targetDp = maxOf(currentConfig.widthDp + 68f, gapDp + wingDp * 2f)
        val maxDp = (dm.widthPixels / dm.density) * 0.68f
        return dpToPx(targetDp.coerceAtMost(maxDp))
    }
    private fun computeCollapsedWidthPx(): Int {
        val baseWidthDp = currentConfig.widthDp
        val dm = resources.displayMetrics
        val screenWidthDp = dm.widthPixels / dm.density
        val splitActive = secondaryItem != null && currentConfig.splitIslandEnabled
        val maxScreenRatio = if (splitActive) 0.48f else MEDIA_COLLAPSED_MAX_SCREEN_RATIO
        val gapDp = collapsedCenterGapPx() / dm.density
        val minWingsTotalDp = gapDp + 64f
        val maxWidthDp = maxOf(baseWidthDp, screenWidthDp * maxScreenRatio)
        val scaledWidthDp = maxOf(
            baseWidthDp * MEDIA_COLLAPSED_WIDTH_RATIO,
            baseWidthDp + MEDIA_COLLAPSED_MIN_EXTRA_DP,
            minWingsTotalDp
        )
        val clampedWidthDp = scaledWidthDp.coerceIn(
            minOf(maxOf(MEDIA_COLLAPSED_MIN_TOTAL_DP, baseWidthDp), maxWidthDp),
            maxWidthDp
        )
        return dpToPx(clampedWidthDp)
    }
    private fun animateSize(targetW: Int, targetH: Int) {
        widthSpring.cancel()
        heightSpring.cancel()
        if (currentMainWidthPx == targetW && currentHeightPx == targetH) {
            updateMainContainerLayoutParams()
            dispatchLayoutSize()
            return
        }
        val animScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        if (animScale == 0f) {
            currentMainWidthPx = targetW
            currentHeightPx = targetH
            widthSpringHolder.value = targetW.toFloat()
            heightSpringHolder.value = targetH.toFloat()
            updateMainContainerLayoutParams()
            dispatchLayoutSize()
            return
        }
        widthSpringHolder.value = currentMainWidthPx.toFloat()
        heightSpringHolder.value = currentHeightPx.toFloat()
        widthSpring.animateToFinalPosition(targetW.toFloat())
        heightSpring.animateToFinalPosition(targetH.toFloat())
    }
    private fun updateMainContainerLayoutParams() {
        (mainCapsuleContainer.layoutParams as? LayoutParams)?.let { lp ->
            lp.width = currentMainWidthPx
            lp.height = currentHeightPx
            mainCapsuleContainer.layoutParams = lp
        }
    }
    private fun dispatchLayoutSize() {
        updateMainContainerLayoutParams()
        onSizeChanged(currentTotalWidthPxValue(), currentHeightPx, currentSplitXOffsetPxValue())
    }
    private fun createPillRippleDrawable(cornerRadiusPx: Float, fillColor: Int = Color.parseColor("#26FFFFFF")): RippleDrawable {
        val content = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(fillColor)
            setStroke(dpToPx(1f).coerceAtLeast(1), Color.parseColor("#1FFFFFFF"))
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#40FFFFFF")), content, mask)
    }
    private fun createCircleRippleDrawable(fillColor: Int = Color.parseColor("#26FFFFFF")): RippleDrawable {
        val content = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
            setStroke(dpToPx(1f).coerceAtLeast(1), Color.parseColor("#1FFFFFFF"))
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(Color.parseColor("#40FFFFFF")), content, mask)
    }
    private fun attachPressScaleFeedback(view: View) {
        view.setOnTouchListener { v, event ->
            val animScale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            if (animScale > 0f) {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80L).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                    }
                }
            }
            false
        }
    }
    private fun makePillActionButton(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = createPillRippleDrawable(dpToPx(16f).toFloat())
            setPadding(dpToPx(14f), dpToPx(7f), dpToPx(14f), dpToPx(7f))
            attachPressScaleFeedback(this)
            setOnClickListener { onClick() }
        }
    private fun makeCircleTextButton(label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = createCircleRippleDrawable()
            attachPressScaleFeedback(this)
            setOnClickListener { onClick() }
        }
    private fun makeCircleIconButton(
        resId: Int,
        emphasized: Boolean = false,
        onClick: () -> Unit
    ): ImageButton =
        ImageButton(context).apply {
            setImageResource(resId)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val fill = if (emphasized) Color.parseColor("#38FFFFFF") else Color.parseColor("#26FFFFFF")
            background = createCircleRippleDrawable(fill)
            attachPressScaleFeedback(this)
            setOnClickListener { onClick() }
        }
    private fun roundedOutlineProvider(radius: Float) = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
    }
    private fun formatMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", min, sec)
    }
    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
```

## File: app/src/main/java/com/xr232cg/corona/ui/FeaturesTab.kt
```kotlin
package com.xr232cg.corona.ui
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xr232cg.corona.R
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.services.ShizukuBridge
import com.xr232cg.corona.services.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean
)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeaturesTab(
    config: IslandConfig,
    writeSecureGranted: Boolean,
    shizukuAvailable: Boolean,
    bluetoothConnectGranted: Boolean,
    onShizukuGranted: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onLanguageSelected: (String) -> Unit,
    onUpdateConfig: (IslandConfig) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAppPickerDialog by remember { mutableStateOf(false) }
    val shizukuStatus by ShizukuBridge.statusFlow.collectAsState()
    var localWriteSecure by remember(writeSecureGranted) { mutableStateOf(writeSecureGranted) }
    var verifyMessage by remember { mutableStateOf("") }
    DisposableEffect(lifecycleOwner, context) {
        ShizukuBridge.ensureListenersRegistered(context)
        ShizukuBridge.setPermissionResultCallback { granted ->
            if (granted) {
                val ok = ShizukuBridge.grantWriteSecureSettingsViaShizuku(context)
                localWriteSecure = ok || ShizukuBridge.hasWriteSecureSettingsPermission(context)
                onShizukuGranted(localWriteSecure)
                val msg = context.getString(
                    if (localWriteSecure) R.string.features_shizuku_ok else R.string.features_shizuku_fail
                )
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } else {
                verifyMessage = context.getString(R.string.features_shizuku_hint_open)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ShizukuBridge.refreshStatus(context)
                val hasPerm = ShizukuBridge.hasWriteSecureSettingsPermission(context)
                localWriteSecure = hasPerm
                onShizukuGranted(hasPerm)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            ShizukuBridge.setPermissionResultCallback(null)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_media_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_media_enable),
                    subtitle = context.getString(R.string.features_media_enable_sub),
                    checked = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaModuleEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_media_blur),
                    subtitle = context.getString(R.string.features_media_blur_sub),
                    checked = config.mediaBlurBackgroundEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaBlurBackgroundEnabled = it)) }
                )
                if (config.mediaBlurBackgroundEnabled) {
                    ConfigSlider(
                        label = context.getString(
                            R.string.features_media_blur_radius,
                            config.mediaBlurRadius.toInt()
                        ),
                        value = config.mediaBlurRadius,
                        range = 0f..100f
                    ) {
                        onUpdateConfig(config.copy(mediaBlurRadius = it.coerceIn(0f, 100f)))
                    }
                }
                ToggleRow(
                    title = context.getString(R.string.features_media_right_tap),
                    subtitle = context.getString(R.string.features_media_right_tap_sub),
                    checked = config.mediaRightTapPlayPauseEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaRightTapPlayPauseEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_media_output),
                    subtitle = context.getString(R.string.features_media_output_sub),
                    checked = config.mediaOutputButtonEnabled,
                    enabled = config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(mediaOutputButtonEnabled = it)) }
                )
                Text(
                    context.getString(R.string.features_output_mode_title),
                    style = MaterialTheme.typography.bodyMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageChip(
                        label = context.getString(R.string.output_mode_samsung_direct),
                        selected = config.mediaOutputMode == "SAMSUNG_DIRECT",
                        onClick = { onUpdateConfig(config.copy(mediaOutputMode = "SAMSUNG_DIRECT")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.output_mode_system_switcher),
                        selected = config.mediaOutputMode == "SYSTEM_SWITCHER",
                        onClick = { onUpdateConfig(config.copy(mediaOutputMode = "SYSTEM_SWITCHER")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.output_mode_samsung_shizuku),
                        selected = config.mediaOutputMode == "SAMSUNG_SHIZUKU",
                        onClick = { onUpdateConfig(config.copy(mediaOutputMode = "SAMSUNG_SHIZUKU")) }
                    )
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_long_press_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.features_long_press_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageChip(
                        label = context.getString(R.string.long_press_open_app),
                        selected = config.islandLongPressAction == "OPEN_APP",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "OPEN_APP")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.long_press_primary_action),
                        selected = config.islandLongPressAction == "PRIMARY_ACTION",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "PRIMARY_ACTION")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.long_press_voice_assistant),
                        selected = config.islandLongPressAction == "VOICE_ASSISTANT",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "VOICE_ASSISTANT")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.long_press_none),
                        selected = config.islandLongPressAction == "NONE",
                        onClick = { onUpdateConfig(config.copy(islandLongPressAction = "NONE")) }
                    )
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_activities_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_activities_enable),
                    subtitle = context.getString(R.string.features_activities_enable_sub),
                    checked = config.ongoingActivitiesEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(ongoingActivitiesEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_split_enable),
                    subtitle = context.getString(R.string.features_split_enable_sub),
                    checked = config.splitIslandEnabled,
                    enabled = config.ongoingActivitiesEnabled || config.mediaModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(splitIslandEnabled = it)) }
                )
                Text(
                    context.getString(R.string.features_split_side),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isLeft = config.splitPillSide == "LEFT"
                    if (isLeft) {
                        Button(onClick = {}) { Text(context.getString(R.string.features_split_left)) }
                        OutlinedButton(
                            enabled = config.splitIslandEnabled,
                            onClick = { onUpdateConfig(config.copy(splitPillSide = "RIGHT")) }
                        ) { Text(context.getString(R.string.features_split_right)) }
                    } else {
                        OutlinedButton(
                            enabled = config.splitIslandEnabled,
                            onClick = { onUpdateConfig(config.copy(splitPillSide = "LEFT")) }
                        ) { Text(context.getString(R.string.features_split_left)) }
                        Button(onClick = {}) { Text(context.getString(R.string.features_split_right)) }
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_hardware_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_hardware_enable),
                    subtitle = context.getString(R.string.features_hardware_enable_sub),
                    checked = config.hardwareFeedbackEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(hardwareFeedbackEnabled = it)) }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Text(
                        context.getString(
                            if (bluetoothConnectGranted) R.string.features_bt_granted
                            else R.string.features_bt_denied
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!bluetoothConnectGranted) {
                        OutlinedButton(onClick = onRequestBluetoothPermission) {
                            Text(context.getString(R.string.features_bt_btn))
                        }
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_avoidance_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_hide_fullscreen),
                    subtitle = context.getString(R.string.features_hide_fullscreen_sub),
                    checked = config.hideInFullscreenEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(hideInFullscreenEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_hide_landscape),
                    subtitle = context.getString(R.string.features_hide_landscape_sub),
                    checked = config.hideInLandscapeEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(hideInLandscapeEnabled = it)) }
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    context.getString(R.string.features_notif_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.features_notif_enable),
                    subtitle = context.getString(R.string.features_notif_enable_sub),
                    checked = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notificationModuleEnabled = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.features_notif_reply),
                    subtitle = context.getString(R.string.features_notif_reply_sub),
                    checked = config.notificationQuickReplyEnabled,
                    enabled = config.notificationModuleEnabled,
                    onCheckedChange = { onUpdateConfig(config.copy(notificationQuickReplyEnabled = it)) }
                )
                ConfigSlider(
                    label = context.getString(
                        R.string.features_notif_duration,
                        config.notificationDurationSec
                    ),
                    value = config.notificationDurationSec.toFloat(),
                    range = 2f..15f,
                    steps = 12
                ) {
                    onUpdateConfig(config.copy(notificationDurationSec = it.toInt().coerceIn(2, 15)))
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_notif_filter_title),
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageChip(
                        label = context.getString(R.string.notif_filter_all),
                        selected = config.notifFilterMode == "ALL",
                        onClick = { onUpdateConfig(config.copy(notifFilterMode = "ALL")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.notif_filter_blacklist),
                        selected = config.notifFilterMode == "BLACKLIST",
                        onClick = { onUpdateConfig(config.copy(notifFilterMode = "BLACKLIST")) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.notif_filter_whitelist),
                        selected = config.notifFilterMode == "WHITELIST",
                        onClick = { onUpdateConfig(config.copy(notifFilterMode = "WHITELIST")) }
                    )
                }
                ToggleRow(
                    title = context.getString(R.string.notif_filter_protect_critical),
                    subtitle = context.getString(R.string.notif_filter_protect_critical_sub),
                    checked = config.notifFilterProtectCritical,
                    onCheckedChange = { onUpdateConfig(config.copy(notifFilterProtectCritical = it)) }
                )
                OutlinedButton(
                    enabled = config.notifFilterMode != "ALL",
                    onClick = { showAppPickerDialog = true }
                ) {
                    Text(context.getString(R.string.notif_filter_edit_btn, config.notifFilterPackages.size))
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_notif_gestures_title),
                    style = MaterialTheme.typography.titleMedium
                )
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_tap_close),
                    subtitle = context.getString(R.string.notif_gesture_tap_close_sub),
                    checked = config.notifTapAnywhereToClose,
                    onCheckedChange = { onUpdateConfig(config.copy(notifTapAnywhereToClose = it)) }
                )
                if (config.notifTapAnywhereToClose) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LanguageChip(
                            label = context.getString(R.string.notif_gesture_scope_both),
                            selected = config.notifTapCloseScope == "CARD_AND_OUTSIDE",
                            onClick = { onUpdateConfig(config.copy(notifTapCloseScope = "CARD_AND_OUTSIDE")) }
                        )
                        LanguageChip(
                            label = context.getString(R.string.notif_gesture_scope_outside),
                            selected = config.notifTapCloseScope == "OUTSIDE_ONLY",
                            onClick = { onUpdateConfig(config.copy(notifTapCloseScope = "OUTSIDE_ONLY")) }
                        )
                    }
                }
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_swipe_up),
                    subtitle = context.getString(R.string.notif_gesture_swipe_up_sub),
                    checked = config.notifSwipeUpCollapse,
                    onCheckedChange = { onUpdateConfig(config.copy(notifSwipeUpCollapse = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_swipe_horiz),
                    subtitle = context.getString(R.string.notif_gesture_swipe_horiz_sub),
                    checked = config.notifSwipeHorizontalDismiss,
                    onCheckedChange = { onUpdateConfig(config.copy(notifSwipeHorizontalDismiss = it)) }
                )
                ToggleRow(
                    title = context.getString(R.string.notif_gesture_dismiss_system),
                    subtitle = context.getString(R.string.notif_gesture_dismiss_system_sub),
                    checked = config.notifSwipeDismissFromSystem,
                    enabled = config.notifSwipeHorizontalDismiss,
                    onCheckedChange = { onUpdateConfig(config.copy(notifSwipeDismissFromSystem = it)) }
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_language_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.features_language_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguageChip(
                        label = context.getString(R.string.lang_system),
                        selected = config.appLanguage == CoronaLocale.MODE_SYSTEM,
                        onClick = { onLanguageSelected(CoronaLocale.MODE_SYSTEM) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.lang_zh_tw),
                        selected = config.appLanguage == CoronaLocale.MODE_ZH_TW,
                        onClick = { onLanguageSelected(CoronaLocale.MODE_ZH_TW) }
                    )
                    LanguageChip(
                        label = context.getString(R.string.lang_en),
                        selected = config.appLanguage == CoronaLocale.MODE_EN,
                        onClick = { onLanguageSelected(CoronaLocale.MODE_EN) }
                    )
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    context.getString(R.string.features_advanced_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    context.getString(R.string.features_advanced_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val secStatus = context.getString(
                    if (localWriteSecure) R.string.status_granted else R.string.status_not_granted
                )
                val shizukuStatusText = context.getString(
                    when (shizukuStatus) {
                        ShizukuStatus.NOT_INSTALLED -> R.string.shizuku_status_not_installed
                        ShizukuStatus.BINDER_DEAD -> R.string.shizuku_status_binder_dead
                        ShizukuStatus.NOT_AUTHORIZED -> R.string.shizuku_status_not_authorized
                        ShizukuStatus.AUTHORIZED -> R.string.shizuku_status_authorized
                    }
                )
                Text(
                    context.getString(R.string.features_adb_status_line, secStatus),
                    style = MaterialTheme.typography.bodySmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val (ok, detail) = ShizukuBridge.verifyWriteSecureSettingsActive(context)
                            localWriteSecure = ok
                            onShizukuGranted(ok)
                            val msg = context.getString(
                                if (ok) R.string.features_verify_ok else R.string.features_verify_fail,
                                detail
                            )
                            verifyMessage = msg
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    ) { Text(context.getString(R.string.features_verify_adb_btn)) }
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val cmd = ShizukuBridge.adbGrantCommand(context)
                            cm.setPrimaryClip(ClipData.newPlainText("ADB Command", cmd))
                            Toast.makeText(
                                context,
                                context.getString(R.string.features_adb_copied),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) { Text(context.getString(R.string.features_adb_btn)) }
                }
                Text(
                    context.getString(R.string.features_shizuku_status_line, shizukuStatusText),
                    style = MaterialTheme.typography.bodySmall
                )
                if (verifyMessage.isNotBlank()) {
                    Text(
                        verifyMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            val st = ShizukuBridge.refreshStatus(context)
                            when (st) {
                                ShizukuStatus.AUTHORIZED -> {
                                    val granted = ShizukuBridge.grantWriteSecureSettingsViaShizuku(context)
                                    localWriteSecure = granted || ShizukuBridge.hasWriteSecureSettingsPermission(context)
                                    onShizukuGranted(localWriteSecure)
                                    val msg = context.getString(
                                        if (localWriteSecure) R.string.features_shizuku_ok else R.string.features_shizuku_fail
                                    )
                                    verifyMessage = msg
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                                ShizukuStatus.NOT_AUTHORIZED -> {
                                    val started = ShizukuBridge.requestShizukuPermission(context)
                                    if (!started) {
                                        verifyMessage = context.getString(R.string.features_shizuku_hint_open)
                                    }
                                }
                                else -> {
                                    verifyMessage = context.getString(R.string.features_shizuku_hint_open)
                                }
                            }
                        }
                    ) { Text(context.getString(R.string.features_shizuku_retry_btn)) }
                    OutlinedButton(
                        onClick = {
                            val opened = ShizukuBridge.openShizukuApp(context)
                            if (!opened) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.shizuku_status_not_installed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    ) { Text(context.getString(R.string.features_open_shizuku_btn)) }
                    OutlinedButton(
                        onClick = {
                            ShizukuBridge.refreshStatus(context)
                            val hasPerm = ShizukuBridge.hasWriteSecureSettingsPermission(context)
                            localWriteSecure = hasPerm
                            onShizukuGranted(hasPerm)
                        }
                    ) { Text(context.getString(R.string.features_refresh_status_btn)) }
                }
                ToggleRow(
                    title = context.getString(R.string.features_suppress_headsup),
                    checked = config.suppressSystemHeadsUp,
                    enabled = localWriteSecure,
                    onCheckedChange = { onUpdateConfig(config.copy(suppressSystemHeadsUp = it)) }
                )
                Text(
                    context.getString(R.string.features_headsup_oneui_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        val allAppsIntent = Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)
                        val started = runCatching {
                            context.startActivity(allAppsIntent)
                            true
                        }.getOrDefault(false)
                        if (!started) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                )
                            }
                        }
                    }
                ) {
                    Text(context.getString(R.string.features_open_notif_settings))
                }
            }
        }
    }
    if (showAppPickerDialog) {
        AppFilterPickerDialog(
            initialSelected = config.notifFilterPackages,
            initialIncludeSystem = config.notifFilterIncludeSystem,
            onDismiss = { showAppPickerDialog = false },
            onSave = { selected, includeSystem ->
                showAppPickerDialog = false
                onUpdateConfig(
                    config.copy(
                        notifFilterPackages = selected,
                        notifFilterIncludeSystem = includeSystem
                    )
                )
            }
        )
    }
}
@Composable
private fun AppFilterPickerDialog(
    initialSelected: Set<String>,
    initialIncludeSystem: Boolean,
    onDismiss: () -> Unit,
    onSave: (Set<String>, Boolean) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var includeSystem by remember { mutableStateOf(initialIncludeSystem) }
    var selectedPackages by remember { mutableStateOf(initialSelected) }
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(includeSystem) {
        loading = true
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcherPkgs = pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                PackageManager.MATCH_ALL
            ).mapTo(HashSet()) { it.activityInfo.packageName }
            val allInfos = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            allInfos.mapNotNull { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isLauncher = info.packageName in launcherPkgs
                if (!includeSystem && !isLauncher) return@mapNotNull null
                if (info.packageName == context.packageName) return@mapNotNull null
                val label = runCatching { pm.getApplicationLabel(info).toString() }
                    .getOrDefault(info.packageName)
                InstalledAppEntry(info.packageName, label, isSystem)
            }.sortedWith(compareByDescending<InstalledAppEntry> { it.packageName in selectedPackages }.thenBy { it.label.lowercase() })
        }
        loading = false
    }
    val filtered = remember(apps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.notif_filter_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(context.getString(R.string.notif_filter_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { includeSystem = !includeSystem }
                ) {
                    Checkbox(
                        checked = includeSystem,
                        onCheckedChange = { includeSystem = it }
                    )
                    Text(context.getString(R.string.notif_filter_include_system))
                }
                if (loading) {
                    Text(
                        context.getString(R.string.notif_filter_loading),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            val checked = app.packageName in selectedPackages
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPackages = if (checked) {
                                            selectedPackages - app.packageName
                                        } else {
                                            selectedPackages + app.packageName
                                        }
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isNowChecked ->
                                        selectedPackages = if (isNowChecked) {
                                            selectedPackages + app.packageName
                                        } else {
                                            selectedPackages - app.packageName
                                        }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedPackages, includeSystem) }) {
                Text(context.getString(R.string.notif_filter_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(R.string.notif_filter_cancel))
            }
        }
    )
}
@Composable
private fun LanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    if (selected) {
        FilledTonalButton(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}
```

## File: app/src/main/AndroidManifest.xml
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
    <uses-permission
        android:name="android.permission.QUERY_ALL_PACKAGES"
        tools:ignore="QueryAllPackagesPermission" />
    <uses-permission
        android:name="android.permission.WRITE_SETTINGS"
        tools:ignore="ProtectedPermissions" />
    <uses-permission
        android:name="android.permission.WRITE_SECURE_SETTINGS"
        tools:ignore="ProtectedPermissions" />
    <application
        android:allowBackup="true"
        android:icon="@android:drawable/sym_def_app_icon"
        android:label="Corona Island"
        android:localeConfig="@xml/locale_config"
        android:theme="@android:style/Theme.Material.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <activity
            android:name=".services.OutputSwitcherActivity"
            android:excludeFromRecents="true"
            android:exported="false"
            android:launchMode="singleInstance"
            android:noHistory="true"
            android:taskAffinity=""
            android:theme="@android:style/Theme.Translucent.NoTitleBar" />
        <service
            android:name=".services.UnifiedAccessibilityService"
            android:exported="false"
            android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
            <intent-filter>
                <action android:name="android.accessibilityservice.AccessibilityService" />
            </intent-filter>
            <meta-data
                android:name="android.accessibilityservice"
                android:resource="@xml/accessibility_service_config" />
        </service>
        <service
            android:name=".services.UnifiedNotificationListener"
            android:exported="false"
            android:label="Corona Island 通知與媒體監聽"
            android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
            <intent-filter>
                <action android:name="android.service.notification.NotificationListenerService" />
            </intent-filter>
        </service>
        <service
            android:name=".services.PiePauseTileService"
            android:exported="true"
            android:icon="@android:drawable/ic_menu_compass"
            android:label="@string/pie_tile_label"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
        </service>
        <provider
            android:name="rikka.shizuku.ShizukuProvider"
            android:authorities="${applicationId}.shizuku"
            android:enabled="true"
            android:exported="true"
            android:multiprocess="false"
            android:permission="android.permission.INTERACT_ACROSS_USERS_FULL" />
    </application>
</manifest>
```

## File: app/src/main/java/com/xr232cg/corona/services/UnifiedAccessibilityService.kt
```kotlin
package com.xr232cg.corona.services
import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioRecordingConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import com.xr232cg.corona.core.bus.AssistantWaveState
import com.xr232cg.corona.core.bus.CoronaEventBus
import com.xr232cg.corona.core.bus.UnlockAnimState
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.data.IslandConfigStore
import com.xr232cg.corona.core.data.PieConfigStore
import com.xr232cg.corona.core.model.PieConfig
import com.xr232cg.corona.core.model.PieImeMode
import com.xr232cg.corona.core.model.PieSide
import com.xr232cg.corona.island.DynamicIslandView
import com.xr232cg.corona.island.EdgeLightingView
import com.xr232cg.corona.island.EnergyRingView
import com.xr232cg.corona.pie.ActionRegistry
import com.xr232cg.corona.pie.EdgeHandleView
import com.xr232cg.corona.pie.PieMenuView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
class UnifiedAccessibilityService : AccessibilityService() {
    private data class CutoutMetrics(val widthPx: Int, val topPx: Int, val bottomPx: Int)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var configStore: IslandConfigStore
    private lateinit var pieConfigStore: PieConfigStore
    private var leftHandleView: EdgeHandleView? = null
    private var leftHandleParams: WindowManager.LayoutParams? = null
    private var rightHandleView: EdgeHandleView? = null
    private var rightHandleParams: WindowManager.LayoutParams? = null
    private var pieMenuView: PieMenuView? = null
    private var pieMenuParams: WindowManager.LayoutParams? = null
    private var currentPieConfig = PieConfig.default()
    private var isPiePaused = false
    private var isImeVisible = false
    private var currentImeHeightPx = 0
    private var islandView: DynamicIslandView? = null
    private var islandParams: WindowManager.LayoutParams? = null
    private var energyRingView: EnergyRingView? = null
    private var energyRingParams: WindowManager.LayoutParams? = null
    private var edgeLightingView: EdgeLightingView? = null
    private var edgeLightingParams: WindowManager.LayoutParams? = null
    private var currentConfig = IslandConfig()
    private var didSuppressHeadsUp = false
    private var wasHeadsUpEnabledBeforeSuppress = true
    private var baseOffsetXPx = 0
    private var lastSplitXOffsetPx = 0
    private var isLandscape = false
    private var isFullscreen = false
    private var isIslandCoveringCutout = false
    private var lastFullscreenCheckMs = 0L
    private var systemEventReceiver: SystemEventReceiver? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioManager: AudioManager? = null
    private var isRecordingCallbackActive = false
    private var isAssistantPlaybackActive = false
    private var isAssistantWindowActive = false
    private var isBiometricWindowVisible = false
    private var biometricStartedWhileLocked = false
    private var biometricCancelClicked = false
    private var lastBiometricChangeMs = 0L
    private val biometricPackages = setOf(
        "com.samsung.android.biometrics.app.setting",
        "com.samsung.android.authfw",
        "com.samsung.android.samsungpass"
    )
    private val biometricKeywords = listOf(
        "biometric", "authcontainer", "authdialog", "fingerprint", "face", "credential"
    )
    private val unlockClearRunnable = Runnable {
        if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.UNLOCKED) {
            CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
            android.util.Log.d("CoronaBiometric", "unlockClear -> NONE")
        }
    }
    private val biometricTimeoutRunnable = Runnable {
        if (isBiometricWindowVisible) {
            isBiometricWindowVisible = false
            biometricStartedWhileLocked = false
            biometricCancelClicked = false
            if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.SCANNING) {
                CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
                android.util.Log.d("CoronaBiometric", "biometricTimeout(15s) -> NONE")
            }
        }
    }
    private val biometricGraceExitRunnable = Runnable {
        if (!isBiometricWindowVisible) return@Runnable
        val activeNow = isBiometricOverlayActive()
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        val lockedNow = km?.isKeyguardLocked == true
        if (activeNow) {
            android.util.Log.d("CoronaBiometric", "graceRecheck still active, keep SCANNING")
            return@Runnable
        }
        val wasLocked = biometricStartedWhileLocked
        val wasCancelled = biometricCancelClicked
        isBiometricWindowVisible = false
        biometricStartedWhileLocked = false
        biometricCancelClicked = false
        mainHandler.removeCallbacks(biometricTimeoutRunnable)
        if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.UNLOCKED) {
            // Protect active UNLOCKED animation from delayed SCANNING->NONE
            return@Runnable
        }
        if (wasLocked && !lockedNow) {
            triggerUnlockedAnim("keyguard_unlocked_after_bio")
        } else {
            if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.SCANNING) {
                CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
            }
            android.util.Log.d(
                "CoronaBiometric",
                "graceExit -> NONE wasLocked=$wasLocked lockedNow=$lockedNow cancelled=$wasCancelled"
            )
        }
    }
    private val assistantWindowTimeoutRunnable = Runnable {
        endAssistantWindow()
    }
    private val assistantIdleClearRunnable = Runnable {
        if (isAssistantWindowActive && !isRecordingCallbackActive && !isAssistantPlaybackActive) {
            endAssistantWindow()
        }
    }
    private val audioRecordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            val active = !configs.isNullOrEmpty()
            mainHandler.post {
                isRecordingCallbackActive = active
                reconcileAudioAndAssistantState()
            }
        }
    }
    private val audioPlaybackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            val assistantSpeaking = configs?.any { cfg ->
                val usage = cfg.audioAttributes?.usage ?: AudioAttributes.USAGE_UNKNOWN
                usage == AudioAttributes.USAGE_ASSISTANT ||
                    usage == AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY
            } == true
            mainHandler.post {
                isAssistantPlaybackActive = assistantSpeaking
                reconcileAudioAndAssistantState()
            }
        }
    }
    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
        configStore = IslandConfigStore(this)
        pieConfigStore = PieConfigStore(this)
        isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        // Strict Z-order: EdgeHandles (bottom) -> Island/Ring/EdgeLight -> PieMenu (top)
        mountEdgeHandles()
        mountDynamicIsland()
        mountEnergyRing()
        mountEdgeLighting()
        mountPieMenu()
        registerSystemReceiver()
        registerAudioCallbacks()
        observeConfig()
        observePieConfig()
        observeEventBus()
    }
    private fun mountEdgeHandles() {
        fun makeHandleParams(side: PieSide): WindowManager.LayoutParams {
            return WindowManager.LayoutParams(
                dpToPx(currentPieConfig.global.handleWidthDp),
                dpToPx(currentPieConfig.global.handleHeightDp),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or if (side == PieSide.LEFT) Gravity.START else Gravity.END
                y = computeHandleY(currentPieConfig.global.handleHeightDp)
            }
        }
        val leftView = EdgeHandleView(
            context = this,
            side = PieSide.LEFT,
            onOpenPie = { s, anchorY -> pieMenuView?.open(s, anchorY) },
            onPointerMove = { rx, ry -> pieMenuView?.onExternalPointerMove(rx, ry) },
            onPointerUp = { rx, ry, cancelled -> pieMenuView?.onExternalPointerUp(rx, ry, cancelled) }
        ).apply { visibility = View.GONE }
        val leftParams = makeHandleParams(PieSide.LEFT)
        leftHandleView = leftView
        leftHandleParams = leftParams
        windowManager.addView(leftView, leftParams)
        val rightView = EdgeHandleView(
            context = this,
            side = PieSide.RIGHT,
            onOpenPie = { s, anchorY -> pieMenuView?.open(s, anchorY) },
            onPointerMove = { rx, ry -> pieMenuView?.onExternalPointerMove(rx, ry) },
            onPointerUp = { rx, ry, cancelled -> pieMenuView?.onExternalPointerUp(rx, ry, cancelled) }
        ).apply { visibility = View.GONE }
        val rightParams = makeHandleParams(PieSide.RIGHT)
        rightHandleView = rightView
        rightHandleParams = rightParams
        windowManager.addView(rightView, rightParams)
    }
    private fun mountPieMenu() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val view = PieMenuView(
            context = this,
            onExecuteAction = { actionId ->
                ActionRegistry.execute(
                    service = this,
                    action = actionId,
                    hideOverlayBeforeAction = { pieMenuView?.closeImmediately() }
                )
            },
            onClosed = {}
        ).apply {
            visibility = View.GONE
            applyConfig(currentPieConfig)
        }
        pieMenuParams = params
        pieMenuView = view
        windowManager.addView(view, params)
    }
    private fun computeHandleY(heightDp: Float): Int {
        val screenH = resources.displayMetrics.heightPixels
        val handleH = dpToPx(heightDp)
        var targetY = ((screenH * currentPieConfig.global.handleOffsetYPercent) - handleH / 2f).toInt()
        if (isImeVisible && currentPieConfig.global.imeMode == PieImeMode.SHIFT_UP) {
            val imeTop = screenH - currentImeHeightPx
            val maxY = imeTop - handleH - dpToPx(12f)
            targetY = minOf(targetY, maxY)
        }
        return targetY.coerceIn(dpToPx(24f), (screenH - handleH).coerceAtLeast(dpToPx(24f)))
    }
    private fun observePieConfig() {
        serviceScope.launch {
            pieConfigStore.configFlow.collectLatest { cfg ->
                currentPieConfig = cfg
                pieMenuView?.applyConfig(cfg)
                updatePieHandlesLayoutAndVisibility()
            }
        }
        serviceScope.launch {
            CoronaEventBus.piePaused.collectLatest { paused ->
                isPiePaused = paused
                updatePieHandlesLayoutAndVisibility()
            }
        }
    }
    private fun updatePieHandlesLayoutAndVisibility() {
        val g = currentPieConfig.global
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        val locked = km?.isKeyguardLocked == true
        val blockedByIme = isImeVisible && g.imeMode == PieImeMode.HIDE
        val globalAllowed = g.pieEnabled && !isPiePaused && !isLandscape && !isFullscreen && !locked && !blockedByIme
        if (!globalAllowed && pieMenuView?.isOpen() == true) {
            pieMenuView?.closeImmediately()
        }
        val wPx = dpToPx(g.handleWidthDp)
        val hPx = dpToPx(g.handleHeightDp)
        val yPx = computeHandleY(g.handleHeightDp)
        leftHandleView?.let { v ->
            val p = leftHandleParams ?: return@let
            v.setHandleAlpha(g.handleAlpha)
            p.width = wPx
            p.height = hPx
            p.y = yPx
            v.visibility = if (globalAllowed && g.leftHandleEnabled) View.VISIBLE else View.GONE
            if (v.isAttachedToWindow) {
                runCatching { windowManager.updateViewLayout(v, p) }
            }
        }
        rightHandleView?.let { v ->
            val p = rightHandleParams ?: return@let
            v.setHandleAlpha(g.handleAlpha)
            p.width = wPx
            p.height = hPx
            p.y = yPx
            v.visibility = if (globalAllowed && g.rightHandleEnabled) View.VISIBLE else View.GONE
            if (v.isAttachedToWindow) {
                runCatching { windowManager.updateViewLayout(v, p) }
            }
        }
    }
    private fun mountDynamicIsland() {
        val params = WindowManager.LayoutParams(
            dpToPx(116f),
            dpToPx(32f),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val view = DynamicIslandView(
            context = this,
            onSizeChanged = { w, h, splitXOffsetPx ->
                lastSplitXOffsetPx = splitXOffsetPx
                params.width = w
                params.height = h
                params.x = computeClampedX(w, splitXOffsetPx)
                if (islandView?.isAttachedToWindow == true) {
                    windowManager.updateViewLayout(islandView, params)
                }
            },
            onInputFocusChanged = { focusable ->
                val curView = islandView ?: return@DynamicIslandView
                if (focusable) {
                    params.flags = params.flags and
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv() and
                        WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM.inv() and
                        WindowManager.LayoutParams.FLAG_LOCAL_FOCUS_MODE.inv()
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    params.softInputMode =
                        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
                } else {
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
                }
                if (curView.isAttachedToWindow) {
                    windowManager.updateViewLayout(curView, params)
                }
                android.util.Log.d(
                    "CoronaIme",
                    "onInputFocusChanged($focusable) flags=0x${Integer.toHexString(params.flags)} softInput=0x${Integer.toHexString(params.softInputMode)}"
                )
            },
            onOpenNotificationShade = {
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            },
            onLaunchVoiceAssistant = {
                launchSystemVoiceAssistant()
            },
            onDismissAssistantWave = {
                endAssistantWindow()
            },
            onOverlayCoveringCutoutChanged = { covering ->
                if (isIslandCoveringCutout != covering) {
                    isIslandCoveringCutout = covering
                    updateIslandVisibility()
                }
            }
        )
        islandParams = params
        islandView = view
        windowManager.addView(view, params)
        view.post {
            val metrics = resolveCutoutMetrics(view)
            view.updateCutoutMetrics(metrics.widthPx, metrics.bottomPx, params.y)
            updateEnergyRingLayout(metrics)
        }
    }
    private fun mountEnergyRing() {
        val ringSize = dpToPx(40f)
        val params = WindowManager.LayoutParams(
            ringSize,
            ringSize,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val view = EnergyRingView(this).apply {
            visibility = View.GONE
        }
        energyRingParams = params
        energyRingView = view
        windowManager.addView(view, params)
    }
    private fun mountEdgeLighting() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val view = EdgeLightingView(this)
        edgeLightingParams = params
        edgeLightingView = view
        windowManager.addView(view, params)
    }
    private fun updateEnergyRingLayout(metrics: CutoutMetrics) {
        val view = energyRingView ?: return
        val params = energyRingParams ?: return
        view.updateThicknessDp(currentConfig.energyRingThicknessDp)
        val extra = dpToPx(currentConfig.energyRingThicknessDp * 2f + 6f)
        val ringSize = maxOf(metrics.widthPx, dpToPx(28f)) + extra
        params.width = ringSize
        params.height = ringSize
        params.x = dpToPx(currentConfig.offsetX)
        params.y = if (metrics.topPx > 0) {
            ((metrics.topPx + metrics.bottomPx - ringSize) / 2).coerceAtLeast(0)
        } else {
            maxOf(dpToPx(currentConfig.offsetY), metrics.bottomPx - ringSize + dpToPx(2f)).coerceAtLeast(0)
        }
        if (view.isAttachedToWindow) {
            windowManager.updateViewLayout(view, params)
        }
    }
    private fun computeClampedX(totalWidthPx: Int, splitXOffsetPx: Int): Int {
        val targetX = baseOffsetXPx + splitXOffsetPx
        val screenWidthPx = resources.displayMetrics.widthPixels
        val maxAbsX = ((screenWidthPx - totalWidthPx) / 2).coerceAtLeast(0)
        return targetX.coerceIn(-maxAbsX, maxAbsX)
    }
    private fun resolveCutoutMetrics(view: View?): CutoutMetrics {
        val defaultWidth = dpToPx(36f)
        val defaultBottom = maxOf(statusBarHeightPx(), dpToPx(38f))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cutout = windowManager.currentWindowMetrics.windowInsets.displayCutout
            if (cutout != null) {
                val rect = cutout.boundingRectTop
                val w = if (rect.width() > 0) rect.width() else defaultWidth
                val t = rect.top.coerceAtLeast(0)
                val b = if (rect.bottom > 0) rect.bottom else maxOf(cutout.safeInsetTop, defaultBottom)
                return CutoutMetrics(w, t, b)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val cutout = view?.rootWindowInsets?.displayCutout
            if (cutout != null) {
                val rect = cutout.boundingRectTop
                val w = if (rect.width() > 0) rect.width() else defaultWidth
                val t = rect.top.coerceAtLeast(0)
                val b = if (rect.bottom > 0) rect.bottom else maxOf(cutout.safeInsetTop, defaultBottom)
                return CutoutMetrics(w, t, b)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val cutout = view?.rootWindowInsets?.displayCutout
            if (cutout != null) {
                val b = maxOf(cutout.safeInsetTop, defaultBottom)
                return CutoutMetrics(defaultWidth, 0, b)
            }
        }
        return CutoutMetrics(defaultWidth, 0, defaultBottom)
    }
    private fun statusBarHeightPx(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else 0
    }
    private fun registerSystemReceiver() {
        val receiver = SystemEventReceiver(
            isFeedbackEnabled = {
                currentConfig.islandEnabled && currentConfig.hardwareFeedbackEnabled
            },
            isUnlockAnimEnabled = {
                currentConfig.islandEnabled && currentConfig.unlockAnimEnabled
            },
            onUserUnlocked = {
                triggerUnlockedAnim("ACTION_USER_PRESENT")
            },
            onScreenOff = {
                mainHandler.removeCallbacks(biometricGraceExitRunnable)
                mainHandler.removeCallbacks(biometricTimeoutRunnable)
                isBiometricWindowVisible = false
                biometricStartedWhileLocked = false
                biometricCancelClicked = false
                if (CoronaEventBus.unlockAnimState.value == UnlockAnimState.SCANNING) {
                    CoronaEventBus.updateUnlockAnimState(UnlockAnimState.NONE)
                }
                android.util.Log.d("CoronaBiometric", "ACTION_SCREEN_OFF -> NONE")
            }
        ).apply {
            initInitialStates(this@UnifiedAccessibilityService)
        }
        systemEventReceiver = receiver
        ContextCompat.registerReceiver(
            this,
            receiver,
            receiver.createIntentFilter(),
            ContextCompat.RECEIVER_EXPORTED
        )
    }
    private fun unregisterSystemReceiver() {
        systemEventReceiver?.let { receiver ->
            runCatching { unregisterReceiver(receiver) }
        }
        systemEventReceiver = null
    }
    private fun registerAudioCallbacks() {
        val am = audioManager ?: return
        runCatching {
            am.registerAudioRecordingCallback(audioRecordingCallback, mainHandler)
        }
        runCatching {
            am.registerAudioPlaybackCallback(audioPlaybackCallback, mainHandler)
        }
    }
    private fun unregisterAudioCallbacks() {
        val am = audioManager ?: return
        runCatching { am.unregisterAudioRecordingCallback(audioRecordingCallback) }
        runCatching { am.unregisterAudioPlaybackCallback(audioPlaybackCallback) }
    }
    private fun launchSystemVoiceAssistant() {
        if (currentConfig.assistantWaveformEnabled) {
            isAssistantWindowActive = true
            mainHandler.removeCallbacks(assistantWindowTimeoutRunnable)
            mainHandler.removeCallbacks(assistantIdleClearRunnable)
            mainHandler.postDelayed(assistantWindowTimeoutRunnable, 25_000L)
            CoronaEventBus.updateAssistantWaveState(AssistantWaveState.LISTENING)
            mainHandler.postDelayed(assistantIdleClearRunnable, 4_500L)
        }
        val optionsBundle = if (Build.VERSION.SDK_INT >= 36) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                ).toBundle()
        } else {
            null
        }
        val primaryIntent = Intent(Intent.ACTION_VOICE_COMMAND).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Intent.ACTION_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            startActivity(primaryIntent, optionsBundle)
            true
        }.getOrDefault(false)
        if (!launched) {
            val fallbackOk = runCatching {
                startActivity(fallbackIntent, optionsBundle)
                true
            }.getOrDefault(false)
            if (!fallbackOk) {
                endAssistantWindow()
            }
        }
    }
    private fun endAssistantWindow() {
        isAssistantWindowActive = false
        mainHandler.removeCallbacks(assistantWindowTimeoutRunnable)
        mainHandler.removeCallbacks(assistantIdleClearRunnable)
        if (CoronaEventBus.assistantWaveState.value != AssistantWaveState.NONE) {
            CoronaEventBus.updateAssistantWaveState(AssistantWaveState.NONE)
        }
        CoronaEventBus.updateSystemRecordingActive(isRecordingCallbackActive)
    }
    private fun reconcileAudioAndAssistantState() {
        if (isAssistantWindowActive && currentConfig.assistantWaveformEnabled && currentConfig.islandEnabled) {
            when {
                isRecordingCallbackActive -> {
                    mainHandler.removeCallbacks(assistantIdleClearRunnable)
                    CoronaEventBus.updateAssistantWaveState(AssistantWaveState.LISTENING)
                }
                isAssistantPlaybackActive -> {
                    mainHandler.removeCallbacks(assistantIdleClearRunnable)
                    CoronaEventBus.updateAssistantWaveState(AssistantWaveState.SPEAKING)
                }
                else -> {
                    mainHandler.removeCallbacks(assistantIdleClearRunnable)
                    mainHandler.postDelayed(assistantIdleClearRunnable, 2_500L)
                }
            }
            CoronaEventBus.updateSystemRecordingActive(false)
        } else {
            CoronaEventBus.updateSystemRecordingActive(isRecordingCallbackActive && currentConfig.ongoingActivitiesEnabled)
        }
    }
    private fun isBiometricOverlayActive(): Boolean {
        val windowList = runCatching { windows }.getOrNull().orEmpty()
        for (w in windowList) {
            val rootPkg = runCatching { w.root?.packageName?.toString().orEmpty() }.getOrDefault("")
            val title = runCatching { w.title?.toString().orEmpty() }.getOrDefault("")
            if (rootPkg in biometricPackages) return true
            if (rootPkg == "com.android.systemui" &&
                biometricKeywords.any { title.contains(it, ignoreCase = true) }
            ) return true
        }
        val activePkg = runCatching { rootInActiveWindow?.packageName?.toString().orEmpty() }.getOrDefault("")
        return activePkg in biometricPackages
    }
    private fun triggerUnlockedAnim(reason: String = "unknown") {
        isBiometricWindowVisible = false
        biometricStartedWhileLocked = false
        biometricCancelClicked = false
        mainHandler.removeCallbacks(biometricGraceExitRunnable)
        mainHandler.removeCallbacks(biometricTimeoutRunnable)
        mainHandler.removeCallbacks(unlockClearRunnable)
        if (!currentConfig.islandEnabled || !currentConfig.unlockAnimEnabled) return
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        android.util.Log.d("CoronaBiometric", "triggerUnlockedAnim reason=$reason keyguardLocked=${km?.isKeyguardLocked}")
        CoronaEventBus.updateUnlockAnimState(UnlockAnimState.UNLOCKED)
        mainHandler.postDelayed(unlockClearRunnable, 1250L)
    }
    private fun observeConfig() {
        serviceScope.launch {
            configStore.configFlow.collectLatest { cfg ->
                currentConfig = cfg
                CoronaEventBus.latestConfig = cfg
                val params = islandParams ?: return@collectLatest
                val view = islandView ?: return@collectLatest
                baseOffsetXPx = dpToPx(cfg.offsetX)
                params.y = dpToPx(cfg.offsetY)
                if (!cfg.islandEnabled) {
                    view.forceIdleAndClose()
                    view.visibility = View.GONE
                    energyRingView?.visibility = View.GONE
                    edgeLightingView?.stopEffect()
                    restoreHeadsUpIfNeeded()
                    return@collectLatest
                }
                val metrics = resolveCutoutMetrics(view)
                view.updateCutoutMetrics(metrics.widthPx, metrics.bottomPx, params.y)
                view.applyConfig(cfg, notifySizeChanged = false)
                updateEnergyRingLayout(metrics)
                val totalW = view.currentTotalWidthPxValue()
                lastSplitXOffsetPx = view.currentSplitXOffsetPxValue()
                params.width = totalW
                params.height = view.currentHeightPxValue()
                params.x = computeClampedX(totalW, lastSplitXOffsetPx)
                updateIslandVisibility()
                if (view.isAttachedToWindow) {
                    windowManager.updateViewLayout(view, params)
                }
                syncHeadsUpSuppression(cfg.suppressSystemHeadsUp)
            }
        }
    }
    private fun isAvoidanceHidden(): Boolean {
        return !currentConfig.islandEnabled ||
            (currentConfig.hideInLandscapeEnabled && isLandscape) ||
            (currentConfig.hideInFullscreenEnabled && isFullscreen)
    }
    private fun updateIslandVisibility() {
        val view = islandView ?: return
        val shouldHide = isAvoidanceHidden()
        view.visibility = if (shouldHide) View.GONE else View.VISIBLE
        energyRingView?.visibility = if (!shouldHide && currentConfig.energyRingEnabled && !isIslandCoveringCutout) {
            View.VISIBLE
        } else {
            View.GONE
        }
        if (shouldHide || !currentConfig.edgeLightingEnabled) {
            edgeLightingView?.stopEffect()
        }
        CoronaEventBus.updateLandscapeOrFullscreen(shouldHide)
        updatePieHandlesLayoutAndVisibility()
    }
    private fun syncHeadsUpSuppression(suppress: Boolean) {
        if (suppress) {
            if (!didSuppressHeadsUp &&
                (ShizukuBridge.hasWriteSecureSettingsPermission(this) || ShizukuBridge.isShizukuPermissionGranted())
            ) {
                wasHeadsUpEnabledBeforeSuppress = ShizukuBridge.getHeadsUpEnabled(this)
                val ok = ShizukuBridge.setHeadsUpEnabled(this, false)
                android.util.Log.d(
                    "CoronaHeadsUp",
                    "syncHeadsUpSuppression(true): prev=$wasHeadsUpEnabledBeforeSuppress ok=$ok"
                )
                if (ok) {
                    didSuppressHeadsUp = true
                }
            }
        } else {
            restoreHeadsUpIfNeeded()
        }
    }
    private fun restoreHeadsUpIfNeeded() {
        if (!didSuppressHeadsUp) return
        if (wasHeadsUpEnabledBeforeSuppress) {
            val ok = ShizukuBridge.setHeadsUpEnabled(this, true)
            android.util.Log.d("CoronaHeadsUp", "restoreHeadsUpIfNeeded: ok=$ok")
        }
        didSuppressHeadsUp = false
    }
    private fun observeEventBus() {
        serviceScope.launch {
            CoronaEventBus.mediaState.collectLatest { state ->
                islandView?.updateMediaState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.ongoingActivities.collectLatest { activities ->
                islandView?.updateOngoingActivities(activities)
            }
        }
        serviceScope.launch {
            CoronaEventBus.systemEventToast.collectLatest { toast ->
                islandView?.updateSystemToast(toast)
                if (toast != null && currentConfig.edgeLightingEnabled && !isAvoidanceHidden()) {
                    CoronaEventBus.triggerEdgeLight(toast.accentColor)
                }
            }
        }
        serviceScope.launch {
            CoronaEventBus.activeNotification.collectLatest { payload ->
                islandView?.updateNotification(payload)
                if (payload != null && currentConfig.edgeLightingEnabled &&
                    currentConfig.notificationModuleEnabled && !isAvoidanceHidden()
                ) {
                    CoronaEventBus.triggerEdgeLight(Color.parseColor("#0A84FF"))
                }
            }
        }
        serviceScope.launch {
            CoronaEventBus.batteryState.collectLatest { state ->
                energyRingView?.updateBatteryState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.edgeLightEvent.collectLatest { event ->
                if (event != null && currentConfig.edgeLightingEnabled && !isAvoidanceHidden()) {
                    edgeLightingView?.startEffect(event.color, currentConfig.edgeLightingDurationMs) {
                        CoronaEventBus.clearEdgeLight(event.id)
                    }
                }
            }
        }
        serviceScope.launch {
            CoronaEventBus.unlockAnimState.collectLatest { state ->
                islandView?.updateUnlockAnimState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.assistantWaveState.collectLatest { state ->
                islandView?.updateAssistantWaveState(state)
            }
        }
        serviceScope.launch {
            CoronaEventBus.systemRecordingActive.collectLatest { active ->
                islandView?.updateSystemRecordingFallback(active)
            }
        }
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        val view = islandView
        val params = islandParams
        if (view != null && params != null) {
            val metrics = resolveCutoutMetrics(view)
            view.updateCutoutMetrics(metrics.widthPx, metrics.bottomPx, params.y)
            updateEnergyRingLayout(metrics)
        }
        updateIslandVisibility()
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val now = SystemClock.uptimeMillis()
        // Debounced biometric scan state machine
        if (event != null && currentConfig.islandEnabled && currentConfig.unlockAnimEnabled) {
            if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED && isBiometricWindowVisible) {
                val clickText = event.text?.joinToString(" ").orEmpty()
                if (clickText.contains("取消") || clickText.contains("cancel", ignoreCase = true)) {
                    biometricCancelClicked = true
                    android.util.Log.d("CoronaBiometric", "cancel button clicked: '$clickText'")
                }
            }
            val pkg = event.packageName?.toString().orEmpty()
            val cls = event.className?.toString().orEmpty()
            val isEventBio = pkg in biometricPackages ||
                (pkg == "com.android.systemui" && biometricKeywords.any { cls.contains(it, ignoreCase = true) })
            val overlayActive = isEventBio || isBiometricOverlayActive()
            val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
            val lockedNow = km?.isKeyguardLocked == true
            if (overlayActive) {
                mainHandler.removeCallbacks(biometricGraceExitRunnable)
                if (!isBiometricWindowVisible && CoronaEventBus.unlockAnimState.value != UnlockAnimState.UNLOCKED) {
                    isBiometricWindowVisible = true
                    biometricStartedWhileLocked = lockedNow
                    biometricCancelClicked = false
                    lastBiometricChangeMs = now
                    mainHandler.removeCallbacks(biometricTimeoutRunnable)
                    mainHandler.removeCallbacks(unlockClearRunnable)
                    CoronaEventBus.updateUnlockAnimState(UnlockAnimState.SCANNING)
                    mainHandler.postDelayed(biometricTimeoutRunnable, 15_000L)
                    android.util.Log.d(
                        "CoronaBiometric",
                        "enter SCANNING pkg=$pkg cls=$cls locked=$lockedNow"
                    )
                }
            } else if (isBiometricWindowVisible && now - lastBiometricChangeMs > 180L) {
                // Grace period 400ms to prevent focus jitter from cutting off SCANNING
                mainHandler.removeCallbacks(biometricGraceExitRunnable)
                mainHandler.postDelayed(biometricGraceExitRunnable, 400L)
            }
        }
        if (now - lastFullscreenCheckMs < 150L) return
        lastFullscreenCheckMs = now
        val windowList = runCatching { windows }.getOrNull() ?: return
        val rect = Rect()
        var hasStatusBar = false
        var hasAppWindow = false
        var imeDetected = false
        var imeHeight = 0
        val screenH = resources.displayMetrics.heightPixels
        val maxStatusBarHeight = dpToPx(64f)
        for (w in windowList) {
            when (w.type) {
                AccessibilityWindowInfo.TYPE_SYSTEM -> {
                    w.getBoundsInScreen(rect)
                    if (rect.top == 0 && rect.height() in 1..maxStatusBarHeight) {
                        hasStatusBar = true
                    }
                }
                AccessibilityWindowInfo.TYPE_APPLICATION -> {
                    hasAppWindow = true
                }
                AccessibilityWindowInfo.TYPE_INPUT_METHOD -> {
                    w.getBoundsInScreen(rect)
                    if (rect.height() > dpToPx(80f)) {
                        imeDetected = true
                        imeHeight = maxOf(imeHeight, (screenH - rect.top).coerceAtLeast(rect.height()))
                    }
                }
            }
        }
        if (imeDetected != isImeVisible || imeHeight != currentImeHeightPx) {
            isImeVisible = imeDetected
            currentImeHeightPx = imeHeight
            CoronaEventBus.updateImeState(imeDetected, imeHeight)
            updatePieHandlesLayoutAndVisibility()
        }
        val nextFullscreen = hasAppWindow && !hasStatusBar
        if (nextFullscreen != isFullscreen) {
            isFullscreen = nextFullscreen
            updateIslandVisibility()
        }
    }
    override fun onInterrupt() {}
    override fun onUnbind(intent: Intent?): Boolean {
        unregisterSystemReceiver()
        unregisterAudioCallbacks()
        mainHandler.removeCallbacksAndMessages(null)
        restoreHeadsUpIfNeeded()
        return super.onUnbind(intent)
    }
    override fun onDestroy() {
        super.onDestroy()
        unregisterSystemReceiver()
        unregisterAudioCallbacks()
        mainHandler.removeCallbacksAndMessages(null)
        restoreHeadsUpIfNeeded()
        serviceScope.cancel()
        islandView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        energyRingView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        edgeLightingView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        leftHandleView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        rightHandleView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        pieMenuView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
    }
    private fun dpToPx(dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics).toInt()
}
```

## File: app/build.gradle.kts
```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.xr232cg.corona"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.xr232cg.corona"
        minSdk = 26
        targetSdk = 36
        versionCode = 7
        versionName = "0.4.0-phase4a"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.datastore:datastore-preferences:1.1.2")
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")

    implementation(platform("androidx.compose:compose-bom:2025.01.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")

    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
```

## File: docs/STATUS.md
```markdown
<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# STATUS.md — 專案進度與交接紀錄

- **專案名稱 / 套件**：Corona Island（`com.xr232cg.corona`）
- **目前版本**：`0.4.0-phase4a`（`versionCode = 7`）
- **目前階段**：Phase 4A（三模組單手扇形選單：輪盤／第二層選單環／多條外圈調整環、`EdgeHandleView`、`PieMenuView`、`ActionRegistry`、`PiePauseTileService` 與 App 內四頁籤獨立編輯器已完成，`:app:assembleDebug` 編譯與打包成功）
- **最後驗證裝置**：Samsung Galaxy A56 5G（待實機驗證 Phase 4A）

## 已完成項目
- [x] Phase 1–3B.1 核心功能（動態島、媒體控制、通知與 `RemoteInput`、進行中活動解析、Priority Queue、Split Island、硬體回饋、`SpringAnimation`、智慧避讓、前相機孔安全區、模糊封面、中英雙語即時切換、Energy Ring、Edge Lighting）。
- [x] **任務 1：計時器深層解析補強**（`island/ActivityParser.kt`）：
  - `parseFromRemoteViews()` 優先使用 `createPackageContext(pkg, CONTEXT_IGNORE_SECURITY)` inflate（失敗退回本體 `context`），若 `bigContentView` / `contentView` / `headsUpContentView` 皆空則透過 `Notification.Builder.recoverBuilder()` 嘗試取得候選視圖。
  - 過濾隱藏佔位節點（`visibility != View.VISIBLE`），掃描全部 `Chronometer` 與可見 `TextView` 不提早中斷。
  - 補充 `CLOCK_PACKAGES` 在 `usesChronometer == false` 時對 `notification.when > now + 2000L` 的檢查。
  - 倒數超時安全防護，並於 `CoronaTimer` Log 清楚印出實際資料來源、`pkgContext`/`recoverBuilder` 例外與 `actions` 資訊。
- [x] **任務 2：Heads-up 抑制排查與補強**（`services/ShizukuBridge.kt`、`services/UnifiedAccessibilityService.kt`、`ui/FeaturesTab.kt`）：
  - `setHeadsUpEnabled()` 寫入後立即回讀驗證並記錄 `CoronaHeadsUp` Log；若 `Settings.Global.putInt` 失敗但已授權 Shizuku，自動 fallback 執行 `settings put global heads_up_notifications_enabled 0/1`。
  - `FeaturesTab.kt` 補上 One UI 精簡彈出與個別分類說明，以及跳轉系統通知設定的快捷按鈕。
- [x] **任務 3：支援 Discord / LINE / Instagram 通話中狀態**（`island/ActivityParser.kt`、`services/UnifiedNotificationListener.kt`）：
  - 鎖定 `com.discord`、`jp.naver.line.android`、`com.instagram.android`，擴充通話語意／動作關鍵字與 `SEMANTIC_ACTION_CALL` 判斷。
  - 通話類型若無 `Chronometer` 但有 `notification.when > 0L`，以 `when` 作為正計時起點。
  - 新增 `CoronaCall` 診斷 Log。
- [x] **任務 4：通用通知互動按鍵轉發（`notification.actions` 全量鏡像）**：
  - `core/model/IslandActivity.kt` 新增 `IslandAction`，並於 `IslandActivity` 與 `NotificationPayload` 新增 `actions: List<IslandAction>`。
  - `island/ActivityParser.kt` 新增 `extractActions()`，`UnifiedNotificationListener.kt` 與 `ActivityParser.kt` 共用全量轉換。
  - `island/DynamicIslandView.kt` 於 `notifLayout` 與 `activityExpandedLayout` 新增橫向可捲動膠囊按鈕列（有 `remoteInput` 時綁定回覆輸入列；否則以 `sendPendingIntent()` 觸發）。
- [x] **任務 5：移除快捷工具列並重設膠囊手勢**：
  - 刪除 `island/IslandQuickActions.kt`、`AndroidManifest.xml` 移除 `ACCESS_NOTIFICATION_POLICY`、移除 `quickActionsEnabled` 與 `DisplayMode.QUICK_ACTIONS`。
  - `DynamicIslandView.kt` 與 `UnifiedAccessibilityService.kt` 新增收合態垂直下拉（`deltaY > 24dp && abs(deltaY) > abs(deltaX) * 1.3f`）觸發 `GLOBAL_ACTION_NOTIFICATIONS` 開啟系統通知欄。
  - `IslandConfigStore.kt` 與 `FeaturesTab.kt` 新增 `islandLongPressAction`（`OPEN_APP` / `PRIMARY_ACTION` / `NONE`）。
- [x] 版本號更新為 `versionCode = 3`、`versionName = "0.3.4-phase3d"`，並更新 `docs/ARCHITECTURE.md`。
- [x] **Batch B / Phase 3E（`0.3.5-phase3e`，`versionCode = 4`）**：
  - **新增檔案**：
    - `island/MediaWaveSeekBar.kt`：支援 `WAVE`（動態正弦波形、暫停平滑拉平）與 `PILL`（加粗發光圓條）的可拖曳進度條，`onDraw()` 零配置且相容 `animator_duration_scale == 0`。
    - `island/IslandEffectViews.kt`：`UnlockAnimView`（四角掃描框／翠綠打勾微彈解鎖動畫）、`AssistantWaveformView`（`LISTENING` / `SPEAKING` 多波段彩條波形）、`RecordingDotView`（錄音紅點脈動）。
  - **修改檔案**：
    - `app/build.gradle.kts`：更新 `versionCode = 4`、`versionName = "0.3.5-phase3e"`。
    - `core/model/IslandActivity.kt`：新增 `ActivityType.RECORDING`（優先級 90，強調色 `#FF453A`）。
    - `core/bus/CoronaEventBus.kt`：新增 `UnlockAnimState`、`AssistantWaveState`、`systemRecordingActive`。
    - `core/data/IslandConfigStore.kt`：新增 `accentColorMode`、`customAccentColor`、`capsuleBorderGlowEnabled`、`mediaProgressStyle`、`idleTapBounceEnabled`、`unlockAnimEnabled`、`assistantWaveformEnabled`，並擴充 `islandLongPressAction` 支援 `VOICE_ASSISTANT`。
    - `island/ActivityParser.kt`：辨識三星語音錄製、Google Recorder 及其他進行中錄音通知，保留計時與動作按鍵。
    - `services/SystemEventReceiver.kt`：註冊 `Intent.ACTION_USER_PRESENT` 觸發 `UNLOCKED` 動畫。
    - `services/UnifiedAccessibilityService.kt`：監聽 `AudioRecordingCallback` / `AudioPlaybackCallback`（不搶佔麥克風）、長按啟動語音助理（含 `25s` 逾時與 `2.5s` 靜止收起）、生物辨識視窗防抖與逾時偵測。
    - `island/DynamicIslandView.kt`：修正通知展開排版（緊貼挖孔安全區、左 `36dp` 圓角圖示 + 右兩行排版與圓形關閉鈕）、統一 `makePillActionButton()` / `makeCircleIconButton()` / `makeCircleTextButton()` 半透明底圖與 Ripple/縮放微回饋、整合 `MediaWaveSeekBar`、背景輕量抽樣 `albumArt` 強調色與外框微光描邊、媒體收合右側獨立播放/暫停點擊、閒置點擊果凍回彈、`UNLOCK_ANIM` / `ASSISTANT_WAVE` 覆蓋態、`RecordingDotView` 與無通知系統錄音提示。
    - `ui/AppearanceTab.kt`、`ui/FeaturesTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增雙語設定介面（色彩來源與 8 色票、外框微光、進度條樣式、微互動與特效開關、長按 `VOICE_ASSISTANT` 選項）。
    - `docs/ARCHITECTURE.md`：補列 `MediaWaveSeekBar.kt`、`IslandEffectViews.kt`。

- [x] **Phase 3F（`0.3.6-phase3f`，`versionCode = 5`）**：
  - **新增檔案**：
    - `services/OutputSwitcherActivity.kt`：透明無轉場 Activity（API 34+ 使用 `overrideActivityTransition` 避開 deprecated），呼叫 `MediaRouter2.showSystemOutputSwitcher()`，失敗依序退回 `ACTION_VOLUME` → 浮動音量條。
  - **修改檔案**：
    - `app/build.gradle.kts`：更新 `versionCode = 5`、`versionName = "0.3.6-phase3f"`。
    - `AndroidManifest.xml`：註冊 `OutputSwitcherActivity` 並新增 `QUERY_ALL_PACKAGES`（僅供側載自用列出無啟動圖示之系統套件如 `android`，**若上架 Google Play 須改用 `<queries>`**）。
    - `core/data/IslandConfigStore.kt`：新增 `mediaOutputMode`、`notifFilterMode`、`notifFilterPackages`、`notifFilterIncludeSystem`、`notifFilterProtectCritical`、`notifTapAnywhereToClose`、`notifTapCloseScope`、`notifSwipeUpCollapse`、`notifSwipeHorizontalDismiss`、`notifSwipeDismissFromSystem`、`compactSystemEventsEnabled`。
    - `core/bus/CoronaEventBus.kt`：`NotificationPayload` 新增 `isClearable`，並新增 `@Volatile var latestConfig: IslandConfig` 供 `UnifiedNotificationListener` 同步讀取過濾設定。
    - `island/MiniMediaStatusView.kt`：移除 `onDraw()` 內每幀 `Settings.Global.getFloat(...)` IPC 查詢，改用 `cachedAnimScale`。
    - `island/ActivityParser.kt`：新增 `parseWithActions()` 避免重複呼叫 `extractActions()`；收緊 `notification.when` 回退（排除 `< 5000ms` 建立時間戳與未帶 `EXTRA_SHOW_CHRONOMETER` 之系統時間）；`RemoteViews` 掃描明確跳過 `TextClock`、忽略佔位 `"00:00"` `Chronometer`；加入 `com.samsung.android.app.sharelive` 與 Quick Share 關鍵字及下載百分比正則回退；強化 `CoronaTimer` Log（`EXTRAS_CHRONO` / `RV_CHRONO` / `RV_TEXT` / `WHEN_FALLBACK` / `REJECTED`）。
    - `services/UnifiedNotificationListener.kt`：套用黑白名單與 `CALL`/`TIMER`/`RECORDING` 保護、放行具實質內容或按鈕之 `android`/USB 通知、新增 `CoronaNotifSkip` 診斷 Log、帶入 `sbn.isClearable`。
    - `services/UnifiedAccessibilityService.kt`：修正回覆輸入視窗旗標（清除 `FLAG_NOT_FOCUSABLE` / `FLAG_ALT_FOCUSABLE_IM` / `FLAG_LOCAL_FOCUS_MODE`、保留 `FLAG_NOT_TOUCH_MODAL`、設定 `SOFT_INPUT_STATE_ALWAYS_VISIBLE | SOFT_INPUT_ADJUST_PAN`）；新增 `wasKeyguardLockedAtBioStart` 防止 App 內生物辨識取消誤觸解鎖綠勾；同步更新 `CoronaEventBus.latestConfig`。
    - `island/DynamicIslandView.kt`：
      - `openSystemAudioOutputPanel()` 支援 `SAMSUNG_DIRECT` / `SYSTEM_SWITCHER` / `SAMSUNG_SHIZUKU` 三模式。
      - 回覆模式改用 `requestReplyKeyboard()`（最多 6 次 `50ms` 重試）+ `onWindowFocusChanged()` + `WindowInsetsControllerCompat` / `SHOW_IMPLICIT` + `CoronaIme` Log；回覆期間暫存新通知不中斷輸入。
      - 通知展開互動手勢獨立開關（`notifTapAnywhereToClose`、`notifTapCloseScope`、`notifSwipeUpCollapse`、`notifSwipeHorizontalDismiss` + 水平按鈕列觸控仲裁、`notifSwipeDismissFromSystem` + `isClearable` 檢查）。
      - 新增精簡三欄式 `compactToastRow` 與 `compactUnlockRow`（`compactSystemEventsEnabled`）。
      - `updateUnlockAnimState()` 排除 `DisplayMode.NOTIFICATION`；`bindMediaViews()` 無封面時重設 `dynamicAccentColor = #0A84FF`。
    - `ui/FeaturesTab.kt`、`ui/AppearanceTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增媒體輸出模式、App 通知過濾（含搜尋／系統 App 勾選 Dialog，使用 `PackageManager.GET_META_DATA`）、通知互動手勢與精簡系統事件膠囊設定。
    - `docs/ARCHITECTURE.md`：補列 `OutputSwitcherActivity.kt`。

- [x] **Phase 3G（`0.3.7-phase3g`，`versionCode = 6`）**：
  - `app/build.gradle.kts`：更新 `versionCode = 6`、`versionName = "0.3.7-phase3g"`。
  - `services/ShizukuBridge.kt`：拆清 `WRITE_SECURE_SETTINGS`（新增零副作用主動寫回測試 `verifyWriteSecureSettingsActive()`）與 `ShizukuStatus`（`NOT_INSTALLED` / `BINDER_DEAD` / `NOT_AUTHORIZED` / `AUTHORIZED` + `statusFlow`）；統一管理 Binder / 權限監聽並於各種結果與例外確實重設請求旗標，支援隨時重試授權與 `openShizukuApp()`。
  - `core/data/IslandConfigStore.kt`：新增 `mediaRightTapPlayPauseEnabled`（預設 `true`）與 `mediaBlurRadius`（預設 `48f`，範圍 `0..100`）。
  - `island/ActivityParser.kt`：於 `collectViews()` 明確跳過 `DateTimeView`、`TextClock` 與資源 ID 為 `time`/`header_time`/`when` 之 `TextView`；嚴格限制僅 `EXTRA_SHOW_CHRONOMETER == true` 時才採用 `notification.when`；`Chronometer.base` 嚴格使用 `elapsedRealtime` 時基；文字正則優先匹配 `HH:MM:SS` 並排除目前系統時刻與時刻語境；補齊 Quick Share 多套件（`sharelive`、`aware.service`、`allshare.service.fileshare`、`gms`）與四層進度回退（Extras / 文字 `%`·容量比·檔案數 / `ProgressBar` / 標題回退 `#0A84FF`）及 `CoronaQuickShare`、`CoronaTimer` 詳細 Log。
  - `services/UnifiedNotificationListener.kt`：將 Quick Share / 進度條 / 關鍵活動前置放行於 `IMPORTANCE_DEFAULT`、`FLAG_ONLY_ALERT_ONCE`、黑名單與 `(title, text)` 去重之前，確保進度更新即時 `upsertActivity()`。
  - `res/xml/accessibility_service_config.xml`、`services/SystemEventReceiver.kt`、`services/UnifiedAccessibilityService.kt`：啟用 `typeWindowStateChanged|typeWindowsChanged|typeViewClicked` 與 `canRetrieveWindowContent="true"`；監聽 `ACTION_SCREEN_OFF`；建立生物辨識防抖狀態機（`15s` 逾時、`400ms` 寬限期、鎖屏僅認 `ACTION_USER_PRESENT`/解鎖轉換、App 內偵測取消點擊不誤播綠勾、保護 `UNLOCKED` 停留 `1250ms`）與 `CoronaBiometric` Log。
  - `island/IslandEffectViews.kt`：`UnlockAnimView` 重構 `650ms` 兩段式 `UNLOCKED` 動畫（先取消並歸零 `progress`，`0..0.35` 翠綠圓底微彈、`0.35..1.0` 白色打勾），關閉動畫時直接繪製完整綠勾。
  - `island/DynamicIslandView.kt`：支援 `mediaRightTapPlayPauseEnabled` 切換與 `mediaBlurRadius` 即時模糊（`<= 1f` 設為 `null`）；確保 `compactUnlockRow` 清楚顯示 `22dp × 22dp` `UnlockAnimView` 綠勾；`updateUnlockAnimState()` 允許重新觸發 `UNLOCKED`。
  - `ui/FeaturesTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增雙列權限狀態（驗證 ADB 權限 / 透過 Shizuku 授權可重試 / 開啟 Shizuku / 重新整理狀態）、收合右側點擊播放開關與封面模糊程度滑桿。

- [x] **Phase 4A（`0.4.0-phase4a`，`versionCode = 7`）**：
  - **新增檔案**：
    - `core/model/PieModels.kt`：三模組完整資料模型（`PieSide`、`PieImeMode`、`Layer1ExpandBehavior`、`MenuTriggerMode`、`PieSlotType`、`PieActionId`、`OuterSliderType`、`SliderVisibilityMode`、`PieSlotItem`、`PieSubMenu`、`OuterSliderItem`、`PieGlobalSettings`、`PieConfig.default()`）。
    - `core/data/PieConfigStore.kt`：獨立 DataStore（`corona_pie_settings`），使用 `org.json` 安全序列化／反序列化。
    - `pie/ActionRegistry.kt`：封裝 15 個核心系統／媒體動作執行與 `OuterSliderController`（亮度 `WRITE_SETTINGS`、媒體／通話／鈴聲／鬧鐘音量精準讀寫與情境可見性判斷）。
    - `pie/EdgeHandleView.kt`：左右邊緣觸控把手（API 29+ `systemGestureExclusionRects` 防 One UI 返回衝突、連續拖曳交接 `rawX`/`rawY`、`onDraw()` 零配置）。
    - `pie/PieMenuView.kt`：全螢幕 `TYPE_ACCESSIBILITY_OVERLAY`（平時 `View.GONE`）、164° 扇形三層幾何（死區／第一層輪盤／第二層同心選單環／最多 3 條外圈調整環）、`DIM`/`HIDE` 表現、`DWELL` 防誤觸與 `RELEASE_TO_LOCK` 鎖定點擊、外圈 `Slider Lock`（含 `3°` 緩衝）、黑底 Tooltip 膠囊、`cachedAnimScale` 與 `onDraw()` 零配置。
    - `services/PiePauseTileService.kt`：Quick Settings 一鍵暫停／恢復單手輪盤圖塊。
    - `ui/pie/PieTab.kt`、`ui/pie/PieWheelEditor.kt`、`ui/pie/PieMenusEditor.kt`、`ui/pie/PieOuterRingEditor.kt`：完整獨立編輯器（把手與互動／輪盤即時預覽與排序／選單庫 CRUD／外圈調整環排序與 `WRITE_SETTINGS` 授權引導）。
  - **修改檔案**：
    - `app/build.gradle.kts`：更新 `versionCode = 7`、`versionName = "0.4.0-phase4a"`。
    - `AndroidManifest.xml`：新增 `WRITE_SETTINGS` 與註冊 `PiePauseTileService`。
    - `core/bus/CoronaEventBus.kt`：新增 `piePaused`、`imeVisible`、`imeHeightPx`。
    - `services/UnifiedAccessibilityService.kt`：嚴格 Z-Order（`EdgeHandleView` L/R → 動態島層 → `PieMenuView`）、IME 偵測與 `SHIFT_UP`/`HIDE`/`IGNORE` 避讓、全域避讓同步與釋放。
    - `MainActivity.kt`：底部導覽列新增第 4 分頁「輪盤 / Pie」。
    - `res/values/strings.xml`、`res/values-zh-rTW/strings.xml`、`docs/ARCHITECTURE.md`：補齊全部雙語字串與專案結構說明。

## 驗證方式
- 執行 `.\gradlew.bat assembleDebug --no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx1024m -XX:+UseSerialGC -XX:TieredStopAtLevel=1" "-Pkotlin.compiler.execution.strategy=in-process"`（搭配 Android Studio JBR），`:app:assembleDebug` 成功完成（`BUILD SUCCESSFUL in 1m 18s`，17 executed, 19 up-to-date）。
- 新增之 Phase 4A 檔案**零編譯錯誤、零新增警告**；僅既有 `IslandActivity.kt` `@StringRes` 提示、`DynamicIslandView.kt` 第 2331 行 `ViewCompat.getWindowInsetsController` deprecation 提示與 AGP deprecation 警告。

## 下一步（實機驗證與進入 Phase 4）
1. 在 Galaxy A56 5G 實機驗證 Phase 3E：
   - 通知展開排版、圓角圖示、動作按鈕底圖與按壓回饋。
   - `MediaWaveSeekBar` 兩種風格（`WAVE` / `PILL`）拖曳與播放／暫停過渡、媒體收合右側點擊暫停／播放。
   - 動態封面取色、自選色票與膠囊外框微光描邊。
   - 閒置點擊回彈動畫、臉部／指紋掃描與 `ACTION_USER_PRESENT` 解鎖動畫（確認不打斷通話與回覆）。
   - 三星語音錄製 / Google Recorder 錄音紅點計時、長按膠囊叫出語音助理與 `LISTENING` / `SPEAKING` 波形切換。
2. 確認無誤後進入 **Phase 4**：單手扇形選單核心（`EdgeHandleView`、`PieMenuView`、`ActionRegistry`、`PiePauseTileService`）。

## 已知問題 / 待辦備忘
- Windows 開發機記憶體分頁檔偏小，若直接執行 `.\gradlew.bat assembleDebug` 發生 Kotlin daemon / Dex 記憶體不足（DOS error 1455），可加上 `--no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx768m" "-Pkotlin.compiler.execution.strategy=in-process"`。
- `EnergyRingView` 目前仍與動態島總開關（`islandEnabled`）及智慧避讓耦合。
```
