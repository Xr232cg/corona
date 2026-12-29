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
