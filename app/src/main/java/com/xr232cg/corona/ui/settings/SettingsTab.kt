package com.xr232cg.corona.ui.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xr232cg.corona.R
import com.xr232cg.corona.core.data.IslandConfig
import com.xr232cg.corona.core.i18n.CoronaLocale
import com.xr232cg.corona.ui.CoronaSectionCard
import com.xr232cg.corona.ui.CoronaSegmentedBar
import com.xr232cg.corona.ui.CoronaToggleRow

@Composable
fun SettingsTab(
    config: IslandConfig,
    onLanguageSelected: (String) -> Unit,
    onUpdateConfig: (IslandConfig) -> Unit,
    onResetIslandDefaults: () -> Unit,
    onResetPieDefaults: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CoronaSectionCard(title = context.getString(R.string.features_language_title)) {
            Text(
                context.getString(R.string.features_language_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CoronaSegmentedBar(
                options = listOf(
                    context.getString(R.string.lang_system),
                    context.getString(R.string.lang_zh_tw),
                    context.getString(R.string.lang_en)
                ),
                selectedIndex = when (config.appLanguage) {
                    CoronaLocale.MODE_ZH_TW -> 1
                    CoronaLocale.MODE_EN -> 2
                    else -> 0
                },
                onSelect = { idx ->
                    val mode = when (idx) {
                        1 -> CoronaLocale.MODE_ZH_TW
                        2 -> CoronaLocale.MODE_EN
                        else -> CoronaLocale.MODE_SYSTEM
                    }
                    onLanguageSelected(mode)
                }
            )
        }

        CoronaSectionCard(title = context.getString(R.string.settings_diagnostics_title)) {
            CoronaToggleRow(
                title = context.getString(R.string.settings_diag_log),
                subtitle = context.getString(R.string.settings_diag_log_sub),
                checked = config.verboseDiagnosticLogs,
                onCheckedChange = { c -> onUpdateConfig(config.copy(verboseDiagnosticLogs = c)) }
            )
        }

        CoronaSectionCard(title = context.getString(R.string.settings_reset_title)) {
            OutlinedButton(onClick = {
                onResetIslandDefaults()
                Toast.makeText(context, context.getString(R.string.settings_reset_done), Toast.LENGTH_SHORT).show()
            }) {
                Text(context.getString(R.string.settings_reset_island))
            }
            OutlinedButton(onClick = {
                onResetPieDefaults()
                Toast.makeText(context, context.getString(R.string.settings_reset_done), Toast.LENGTH_SHORT).show()
            }) {
                Text(context.getString(R.string.settings_reset_pie))
            }
        }

        CoronaSectionCard(title = context.getString(R.string.app_name)) {
            val (versionName, versionCode) = remember(context) {
                runCatching {
                    val info = context.packageManager.getPackageInfo(context.packageName, 0)
                    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        info.longVersionCode.toInt()
                    } else {
                        @Suppress("DEPRECATION")
                        info.versionCode
                    }
                    (info.versionName ?: "?") to code
                }.getOrDefault("?" to 0)
            }
            Text(
                text = context.getString(
                    R.string.settings_version_info,
                    versionName,
                    versionCode
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
