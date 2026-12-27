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
