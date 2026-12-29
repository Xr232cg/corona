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
    val handleBarThicknessDp: Float = 4f,
    val handleHeightDp: Float = 160f,
    val handleOffsetYPercent: Float = 0.62f,
    val handleAlpha: Float = 0.22f,
    // Appearance style
    val surfaceStyle: SurfaceStyle = SurfaceStyle.MINIMAL,
    val glassBlurRadiusDp: Float = 20f,
    val retroBevelDepthDp: Float = 3f,
    // Dimensions & spacing (single source of truth)
    val wheelRadiusDp: Float = 128f,
    val deadZoneRadiusDp: Float = 40f,
    val layer1ThicknessDp: Float = 62f,
    val layer2ThicknessDp: Float = 56f,
    val outerSliderThicknessDp: Float = 18f,
    val ringGapDp: Float = 8f,
    val slotGapDp: Float = 4f,
    val sectorCornerRadiusDp: Float = 12f,
    val totalSweepDeg: Float = 164f,
    // Colors & translucency
    val panelBgColor: Long = 0xE6141418L,
    val selectedBgColor: Long = 0xFF2F6BFFL,
    val sliderFillColor: Long = 0xFF0A84FFL,
    val iconColor: Long = 0xFFFFFFFFL,
    val unselectedAlpha: Float = 0.60f,
    val baseSlotAlpha: Float = 0.85f,
    val scrimAlpha: Float = 0.42f,
    val dwellArcColor: Long = 0xFF30D158L,
    // Behavior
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
