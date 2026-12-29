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
