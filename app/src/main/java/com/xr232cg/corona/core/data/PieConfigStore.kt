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
import com.xr232cg.corona.core.model.SurfaceStyle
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
        val wheelR = g.wheelRadiusDp.coerceIn(90f, 190f)
        val maxDead = (wheelR - 36f).coerceAtLeast(24f)
        return config.copy(
            global = g.copy(
                handleWidthDp = g.handleWidthDp.coerceIn(8f, 28f),
                handleBarThicknessDp = g.handleBarThicknessDp.coerceIn(2f, 12f),
                handleHeightDp = g.handleHeightDp.coerceIn(80f, 200f),
                handleOffsetYPercent = g.handleOffsetYPercent.coerceIn(0.15f, 0.85f),
                handleAlpha = g.handleAlpha.coerceIn(0f, 0.8f),
                glassBlurRadiusDp = g.glassBlurRadiusDp.coerceIn(8f, 32f),
                retroBevelDepthDp = g.retroBevelDepthDp.coerceIn(1.5f, 5f),
                wheelRadiusDp = wheelR,
                deadZoneRadiusDp = g.deadZoneRadiusDp.coerceIn(24f, minOf(72f, maxDead)),
                layer1ThicknessDp = g.layer1ThicknessDp.coerceIn(36f, 96f),
                layer2ThicknessDp = g.layer2ThicknessDp.coerceIn(36f, 84f),
                outerSliderThicknessDp = g.outerSliderThicknessDp.coerceIn(10f, 28f),
                ringGapDp = g.ringGapDp.coerceIn(4f, 20f),
                slotGapDp = g.slotGapDp.coerceIn(2f, 10f),
                sectorCornerRadiusDp = g.sectorCornerRadiusDp.coerceIn(0f, 20f),
                totalSweepDeg = g.totalSweepDeg.coerceIn(120f, 190f),
                unselectedAlpha = g.unselectedAlpha.coerceIn(0.25f, 1.0f),
                baseSlotAlpha = g.baseSlotAlpha.coerceIn(0.20f, 1.0f),
                scrimAlpha = g.scrimAlpha.coerceIn(0f, 0.75f),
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
            put("handleBarThicknessDp", g.handleBarThicknessDp.toDouble())
            put("handleHeightDp", g.handleHeightDp.toDouble())
            put("handleOffsetYPercent", g.handleOffsetYPercent.toDouble())
            put("handleAlpha", g.handleAlpha.toDouble())
            put("surfaceStyle", g.surfaceStyle.name)
            put("glassBlurRadiusDp", g.glassBlurRadiusDp.toDouble())
            put("retroBevelDepthDp", g.retroBevelDepthDp.toDouble())
            put("wheelRadiusDp", g.wheelRadiusDp.toDouble())
            put("deadZoneRadiusDp", g.deadZoneRadiusDp.toDouble())
            put("layer1ThicknessDp", g.layer1ThicknessDp.toDouble())
            put("layer2ThicknessDp", g.layer2ThicknessDp.toDouble())
            put("outerSliderThicknessDp", g.outerSliderThicknessDp.toDouble())
            put("ringGapDp", g.ringGapDp.toDouble())
            put("slotGapDp", g.slotGapDp.toDouble())
            put("sectorCornerRadiusDp", g.sectorCornerRadiusDp.toDouble())
            put("totalSweepDeg", g.totalSweepDeg.toDouble())
            put("panelBgColor", g.panelBgColor)
            put("selectedBgColor", g.selectedBgColor)
            put("sliderFillColor", g.sliderFillColor)
            put("iconColor", g.iconColor)
            put("unselectedAlpha", g.unselectedAlpha.toDouble())
            put("baseSlotAlpha", g.baseSlotAlpha.toDouble())
            put("scrimAlpha", g.scrimAlpha.toDouble())
            put("dwellArcColor", g.dwellArcColor)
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
                val wheelR = gObj.optDouble("wheelRadiusDp", fg.wheelRadiusDp.toDouble()).toFloat().coerceIn(90f, 190f)
                val maxDead = (wheelR - 36f).coerceAtLeast(24f)
                PieGlobalSettings(
                    pieEnabled = gObj.optBoolean("pieEnabled", fg.pieEnabled),
                    leftHandleEnabled = gObj.optBoolean("leftHandleEnabled", fg.leftHandleEnabled),
                    rightHandleEnabled = gObj.optBoolean("rightHandleEnabled", fg.rightHandleEnabled),
                    independentSideWheels = gObj.optBoolean("independentSideWheels", fg.independentSideWheels),
                    handleWidthDp = gObj.optDouble("handleWidthDp", fg.handleWidthDp.toDouble()).toFloat().coerceIn(8f, 28f),
                    handleBarThicknessDp = gObj.optDouble("handleBarThicknessDp", fg.handleBarThicknessDp.toDouble()).toFloat().coerceIn(2f, 12f),
                    handleHeightDp = gObj.optDouble("handleHeightDp", fg.handleHeightDp.toDouble()).toFloat().coerceIn(80f, 200f),
                    handleOffsetYPercent = gObj.optDouble("handleOffsetYPercent", fg.handleOffsetYPercent.toDouble()).toFloat().coerceIn(0.15f, 0.85f),
                    handleAlpha = gObj.optDouble("handleAlpha", fg.handleAlpha.toDouble()).toFloat().coerceIn(0f, 0.8f),
                    surfaceStyle = SurfaceStyle.fromName(gObj.optString("surfaceStyle", fg.surfaceStyle.name)),
                    glassBlurRadiusDp = gObj.optDouble("glassBlurRadiusDp", fg.glassBlurRadiusDp.toDouble()).toFloat().coerceIn(8f, 32f),
                    retroBevelDepthDp = gObj.optDouble("retroBevelDepthDp", fg.retroBevelDepthDp.toDouble()).toFloat().coerceIn(1.5f, 5f),
                    wheelRadiusDp = wheelR,
                    deadZoneRadiusDp = gObj.optDouble("deadZoneRadiusDp", fg.deadZoneRadiusDp.toDouble()).toFloat().coerceIn(24f, minOf(72f, maxDead)),
                    layer1ThicknessDp = gObj.optDouble("layer1ThicknessDp", fg.layer1ThicknessDp.toDouble()).toFloat().coerceIn(36f, 96f),
                    layer2ThicknessDp = gObj.optDouble("layer2ThicknessDp", fg.layer2ThicknessDp.toDouble()).toFloat().coerceIn(36f, 84f),
                    outerSliderThicknessDp = gObj.optDouble("outerSliderThicknessDp", fg.outerSliderThicknessDp.toDouble()).toFloat().coerceIn(10f, 28f),
                    ringGapDp = gObj.optDouble("ringGapDp", fg.ringGapDp.toDouble()).toFloat().coerceIn(4f, 20f),
                    slotGapDp = gObj.optDouble("slotGapDp", fg.slotGapDp.toDouble()).toFloat().coerceIn(2f, 10f),
                    sectorCornerRadiusDp = gObj.optDouble("sectorCornerRadiusDp", fg.sectorCornerRadiusDp.toDouble()).toFloat().coerceIn(0f, 20f),
                    totalSweepDeg = gObj.optDouble("totalSweepDeg", fg.totalSweepDeg.toDouble()).toFloat().coerceIn(120f, 190f),
                    panelBgColor = gObj.optLong("panelBgColor", fg.panelBgColor),
                    selectedBgColor = gObj.optLong("selectedBgColor", fg.selectedBgColor),
                    sliderFillColor = gObj.optLong("sliderFillColor", fg.sliderFillColor),
                    iconColor = gObj.optLong("iconColor", fg.iconColor),
                    unselectedAlpha = gObj.optDouble("unselectedAlpha", fg.unselectedAlpha.toDouble()).toFloat().coerceIn(0.25f, 1.0f),
                    baseSlotAlpha = gObj.optDouble("baseSlotAlpha", fg.baseSlotAlpha.toDouble()).toFloat().coerceIn(0.20f, 1.0f),
                    scrimAlpha = gObj.optDouble("scrimAlpha", fg.scrimAlpha.toDouble()).toFloat().coerceIn(0f, 0.75f),
                    dwellArcColor = gObj.optLong("dwellArcColor", fg.dwellArcColor),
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

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, default: T): T =
        enumOrNull<T>(value) ?: default

    private inline fun <reified T : Enum<T>> enumOrNull(value: String?): T? {
        if (value.isNullOrBlank()) return null
        return runCatching { enumValueOf<T>(value) }.getOrNull()
    }
}
