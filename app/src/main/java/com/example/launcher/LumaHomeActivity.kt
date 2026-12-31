package com.example.launcher

import android.Manifest
import android.app.role.RoleManager
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothDevice
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.MainActivity
import com.example.obd.ClassicObdProbe
import com.example.obd.ObdMetric
import com.example.obd.ObdSnapshot
import com.example.obd.ProbeFailure
import com.example.data.media.MediaSessionBridge
import com.example.data.model.AuvionyxModule
import com.example.navigation.google.GoogleNavigationActivity
import com.example.navigation.google.GoogleNavigationDisclosure
import com.example.navigation.google.GoogleNavigationLease
import com.example.ui.theme.readableCockpitAccent
import com.example.widget.LumaNavWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import java.util.Locale
import kotlinx.coroutines.launch
import java.util.Date

private enum class HomeStyle(val label: String) {
    GLASS("Liquid Glass"), RETRO("Retro"), MINIMAL("Minimalist"),
    EXPRESSIVE("Material Expressive"), MUSIC("Adaptive Music")
}
private enum class Page { HOME, APPS, CAMERAS, VEHICLE, APPEARANCE }
private data class Launchable(val label: String, val component: ComponentName)
private data class PairedReader(val device: BluetoothDevice, val label: String, val classic: Boolean)
private data class HomeMedia(val title: String, val artist: String, val playing: Boolean, val accent: Int)
private data class HomeTile(val title: String, val detail: String, val icon: ImageVector, val hue: Color, val action: () -> Unit)

/** Android Home is opt-in through the system. Never intercept Back, boot or other apps to force it. */
class LumaHomeActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("luma_home", MODE_PRIVATE) }
    private var mediaBridge: MediaSessionBridge? = null
    private var media by mutableStateOf<HomeMedia?>(null)
    private var page by mutableStateOf(Page.HOME)
    private var time by mutableStateOf("")
    private var date by mutableStateOf("")
    private var connections by mutableStateOf("")
    private var apps by mutableStateOf<List<Launchable>>(emptyList())
    private var cameraApp by mutableStateOf<ComponentName?>(null)
    private var style by mutableStateOf(HomeStyle.GLASS)
    private var homeSelected by mutableStateOf(false)
    private var btState by mutableStateOf("")
    private var pairedDevices by mutableStateOf<List<PairedReader>>(emptyList())
    private var selectedReader by mutableStateOf<PairedReader?>(null)
    private var obdSnapshot by mutableStateOf<ObdSnapshot?>(null)
    private var probeMessage by mutableStateOf("")
    private var probeRunning by mutableStateOf(false)
    private var probeJob: Job? = null
    private var probeGeneration = 0L
    private var canAskBluetooth by mutableStateOf(false)
    private var disclosure: android.app.AlertDialog? = null

    private val roleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        homeSelected = isDefaultHome()
    }
    private val bluetoothRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshVehicle()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        style = HomeStyle.entries.firstOrNull { it.name == prefs.getString("style", null) } ?: HomeStyle.GLASS
        cameraApp = prefs.getString("camera", null)?.let(ComponentName::unflattenFromString)
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                homeSelected = isDefaultHome()
                if (page == Page.APPS || page == Page.CAMERAS) refreshApps()
                if (page == Page.VEHICLE) refreshVehicle()
                val bridge = MediaSessionBridge(applicationContext)
                mediaBridge = bridge
                try {
                    while (true) {
                        time = DateFormat.getTimeFormat(this@LumaHomeActivity).format(Date())
                        date = DateFormat.getMediumDateFormat(this@LumaHomeActivity).format(Date())
                        connections = connectionSummary()
                        media = bridge.getExternalMediaSnapshot()?.let {
                            HomeMedia(it.title, it.artist, it.isPlaying, it.artworkAccentArgb)
                        }
                        delay(2_000)
                    }
                } finally {
                    bridge.release()
                    if (mediaBridge === bridge) mediaBridge = null
                    media = null
                }
            }
        }
        setContent {
            BackHandler(enabled = page != Page.HOME) { goHome() }
            val primary = when (style) {
                HomeStyle.RETRO -> Color(0xFFFFC06B)
                HomeStyle.MINIMAL -> Color(0xFFE0E5EB)
                HomeStyle.EXPRESSIVE -> Color(0xFFB7DAFF)
                HomeStyle.MUSIC -> readableCockpitAccent(media?.let { Color(it.accent) } ?: Color(0xFF00D9F5))
                HomeStyle.GLASS -> Color(0xFF00D9F5)
            }
            val background = when (style) {
                HomeStyle.RETRO -> Color(0xFF100C06)
                HomeStyle.MINIMAL -> Color(0xFF121519)
                HomeStyle.EXPRESSIVE -> Color(0xFF111722)
                else -> Color.Black
            }
            MaterialTheme(colorScheme = darkColorScheme(primary = primary, onPrimary = Color.Black,
                background = background, surface = background, onSurface = Color.White,
                surfaceVariant = Color(0xFF222A34), onSurfaceVariant = Color(0xFFD0D6DF))) {
                Surface(Modifier.fillMaxSize(), color = background) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        if (page == Page.HOME) {
                            Header(primary)
                            Dashboard(primary, Modifier.weight(1f))
                            Footer(primary)
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { goHome() }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Icon(Icons.Outlined.ArrowBack, contentDescription = null)
                                    Spacer(Modifier.width(8.dp)); Text("Home")
                                }
                                Text(when (page) {
                                    Page.APPS -> "All apps"
                                    Page.CAMERAS -> "Choose camera / parking app"
                                    Page.VEHICLE -> "Vehicle status"
                                    Page.APPEARANCE -> "Home appearance"
                                    else -> ""
                                }, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            }
                            when (page) {
                                Page.APPS, Page.CAMERAS -> AppDrawer(primary, Modifier.weight(1f))
                                Page.VEHICLE -> VehiclePanel(Modifier.weight(1f))
                                Page.APPEARANCE -> AppearancePanel(primary, Modifier.weight(1f))
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        if (disclosure?.isShowing != true) disclosure = GoogleNavigationDisclosure.showIfNeeded(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        goHome()
    }

    override fun onPause() {
        cancelProbe(clearSelection = false)
        super.onPause()
    }

    private fun goHome() {
        cancelProbe(clearSelection = true)
        page = Page.HOME
    }

    override fun onDestroy() {
        disclosure?.dismiss()
        super.onDestroy()
    }

    @Composable private fun Header(primary: Color) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(time, fontSize = 23.sp, fontWeight = FontWeight.Bold,
                    fontFamily = if (style == HomeStyle.RETRO) FontFamily.Monospace else FontFamily.Default,
                    color = primary, maxLines = 1)
                Text(date, fontSize = 12.sp, color = Color(0xFFBBC2CB), maxLines = 1)
            }
            Text(connections, fontSize = 12.sp, color = Color(0xFFD0D6DF), maxLines = 2,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp))
            IconButton(onClick = { page = Page.APPEARANCE }) {
                Icon(Icons.Outlined.Settings, contentDescription = "Home appearance and launcher settings", tint = primary)
            }
        }
    }

    @Composable private fun Dashboard(primary: Color, modifier: Modifier) {
        val tiles = listOf(
            HomeTile("Navigation", if (GoogleNavigationLease.isUnowned()) "Map & destination search" else "Return to navigation", Icons.Outlined.Navigation, Color(0xFF60E0A3)) {
                openNavigation()
            },
            HomeTile("Phone", "Open dialer", Icons.Outlined.Phone, Color(0xFF75B8FF)) {
                if (!launch(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:")))) toast("No compatible phone app is available. See All apps.")
            },
            HomeTile("Music & audio", media?.title ?: "Open music", Icons.Outlined.MusicNote, Color(0xFFD6A6FF)) {
                openModule(AuvionyxModule.MUSIC)
            },
            HomeTile("Vehicle status", "OBD-II reader test", Icons.Outlined.DirectionsCar, Color(0xFF6DDADB)) {
                refreshVehicle(); page = Page.VEHICLE
            },
            HomeTile("Park & cameras", if (cameraApp == null) "Choose installed app" else "Open chosen app",
                Icons.Outlined.Videocam, Color(0xFF82CFFF)) {
                val saved = cameraApp
                if (saved == null || !launchComponent(saved)) {
                    refreshApps(); page = Page.CAMERAS
                }
            },
            HomeTile("All apps", "Installed apps", Icons.Outlined.Apps, Color(0xFFFFBA78)) {
                refreshApps(); page = Page.APPS
            }
        )
        BoxWithConstraints(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            val columns = HomeLayoutPolicy.columns(maxWidth.value.toInt())
            val height = HomeLayoutPolicy.cardHeight(maxWidth.value.toInt(), maxHeight.value.toInt())
            LazyVerticalGrid(columns = GridCells.Fixed(columns), modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(tiles, key = { it.title }) { tile -> Tile(tile, primary, Modifier.height(height.dp)) }
            }
        }
    }

    @Composable private fun Tile(tile: HomeTile, primary: Color, modifier: Modifier) {
        val hue = when (style) {
            HomeStyle.GLASS, HomeStyle.EXPRESSIVE -> tile.hue
            else -> primary
        }
        val shape = RoundedCornerShape(when (style) {
            HomeStyle.RETRO -> 5.dp
            HomeStyle.MINIMAL -> 10.dp
            HomeStyle.EXPRESSIVE -> 30.dp
            else -> 18.dp
        })
        val fill = when (style) {
            HomeStyle.RETRO -> Brush.verticalGradient(listOf(Color(0xFF151006), Color(0xFF080603)))
            HomeStyle.MINIMAL -> Brush.verticalGradient(listOf(Color(0xFF252A30), Color(0xFF252A30)))
            HomeStyle.EXPRESSIVE -> Brush.verticalGradient(listOf(hue, hue))
            else -> Brush.linearGradient(listOf(hue.copy(alpha = .28f), Color(0xFF101522)))
        }
        val foreground = if (style == HomeStyle.EXPRESSIVE) Color(0xFF0D1820) else Color.White
        Surface(onClick = tile.action, modifier = modifier, shape = shape, color = Color.Transparent,
            border = if (style == HomeStyle.EXPRESSIVE) null else BorderStroke(1.dp,
                if (style == HomeStyle.MINIMAL) Color(0xFF41474D) else hue.copy(alpha = .65f))) {
            Column(Modifier.fillMaxSize().background(fill).padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(tile.icon, contentDescription = null, tint = if (style == HomeStyle.EXPRESSIVE) foreground else hue,
                    modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(4.dp))
                Text(tile.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    fontFamily = if (style == HomeStyle.RETRO) FontFamily.Monospace else FontFamily.Default,
                    color = if (style == HomeStyle.RETRO) hue else foreground, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
                Text(tile.detail, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = foreground.copy(alpha = .85f))
            }
        }
    }

    @Composable private fun Footer(primary: Color) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilledTonalButton(onClick = { openModule(AuvionyxModule.DRIVE) },
                modifier = Modifier.heightIn(min = 48.dp)) { Text("Drive") }
            if (media != null) {
                Text(media?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f), fontSize = 13.sp, color = primary)
                IconButton(onClick = { transport { mediaBridge?.dispatchTransportPrevious() == true } }) {
                    Icon(Icons.Outlined.SkipPrevious, "Previous track", tint = primary, modifier = Modifier.size(28.dp))
                }
                IconButton(onClick = { transport { mediaBridge?.dispatchTransportPlayPause(media?.playing == true) == true } }) {
                    Icon(if (media?.playing == true) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        if (media?.playing == true) "Pause" else "Play", tint = primary, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = { transport { mediaBridge?.dispatchTransportNext() == true } }) {
                    Icon(Icons.Outlined.SkipNext, "Next track", tint = primary, modifier = Modifier.size(28.dp))
                }
            } else {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { openModule(AuvionyxModule.MUSIC) }) { Text("Music") }
            }
        }
    }

    @Composable private fun AppDrawer(primary: Color, modifier: Modifier) {
        Column(modifier.fillMaxWidth()) {
            if (page == Page.CAMERAS) {
                Text("Only installed, launchable apps are listed. Configure while parked; automatic reversing camera control is not supported.",
                    style = MaterialTheme.typography.bodySmall)
                if (cameraApp != null) TextButton(onClick = {
                    cameraApp = null; prefs.edit().remove("camera").apply()
                }) { Text("Clear camera shortcut") }
            }
            if (apps.isEmpty()) Text("No launchable apps available on this device.")
            LazyVerticalGrid(GridCells.Adaptive(142.dp), modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(apps, key = { it.component.flattenToString() }) { app ->
                    Surface(onClick = {
                        if (page == Page.CAMERAS) {
                            cameraApp = app.component
                            prefs.edit().putString("camera", app.component.flattenToString()).apply()
                            page = Page.HOME
                        } else if (!launchComponent(app.component)) { toast("App could not be opened"); refreshApps() }
                    }, shape = RoundedCornerShape(14.dp), color = Color(0xFF202832),
                        modifier = Modifier.heightIn(min = 72.dp)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.Center) {
                            val icon = remember(app.component) {
                                runCatching {
                                    packageManager.getActivityIcon(app.component).toBitmap(72, 72).asImageBitmap()
                                }.getOrNull()
                            }
                            if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(30.dp))
                            else Icon(Icons.Outlined.Apps, contentDescription = null, tint = primary)
                            Text(app.label, maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color.White)
                        }
                    }
                }
            }
            OutlinedButton(onClick = { launch(Intent(Settings.ACTION_SETTINGS)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Android settings")
            }
        }
    }

    @Composable private fun VehiclePanel(modifier: Modifier) {
        Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(btState, style = MaterialTheme.typography.titleMedium)
            Text("Experimental read-only test for paired Bluetooth Classic ELM-compatible readers. " +
                "Connect only to your own OBD adapter while safely parked. BLE-only readers need a separate transport.")
            if (canAskBluetooth) Button(onClick = { bluetoothRequest.launch(Manifest.permission.BLUETOOTH_CONNECT) }) {
                Text("Allow Bluetooth access")
            }
            if (pairedDevices.isNotEmpty()) {
                Text("Paired Bluetooth devices", style = MaterialTheme.typography.titleSmall)
                pairedDevices.forEach { reader ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = reader.classic && !probeRunning) {
                        selectedReader = reader
                        obdSnapshot = null
                        probeMessage = ""
                    }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedReader?.device == reader.device, onClick = null, enabled = reader.classic && !probeRunning)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(reader.label)
                            Text(if (reader.classic) "Bluetooth Classic capable" else "Classic transport not confirmed",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            selectedReader?.let { reader ->
                Text("Selected: ${reader.label}", style = MaterialTheme.typography.titleSmall)
                if (probeRunning) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { cancelProbe(clearSelection = false) }) { Text("Cancel test") }
                } else {
                    Button(onClick = { runProbe(reader) }) { Text("Read OBD-II snapshot") }
                }
            }
            if (probeMessage.isNotBlank()) Text(probeMessage)
            obdSnapshot?.let { snapshot ->
                Text("ECU snapshot · not live", style = MaterialTheme.typography.titleMedium)
                ObdMetric.entries.forEach { metric ->
                    val value = snapshot.readings[metric]
                    val result = when {
                        value != null -> String.format(Locale.getDefault(), "%.1f %s", value, metric.unit)
                        metric.pid in snapshot.advertised -> "No valid reply"
                        else -> "Not advertised"
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(metric.label, modifier = Modifier.weight(1f))
                        Text(result, modifier = Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
                Text("These are unverified ECU-reported values, not substitutes for vehicle instruments. No telemetry is saved.",
                    style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(enabled = !probeRunning, onClick = {
                if (!launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) toast("Bluetooth settings unavailable")
            }) { Text("Bluetooth settings") }
            TextButton(enabled = !probeRunning, onClick = { refreshVehicle() }) { Text("Refresh paired devices") }
        }
    }

    private fun cancelProbe(clearSelection: Boolean) {
        ++probeGeneration
        probeJob?.cancel()
        probeJob = null
        probeRunning = false
        obdSnapshot = null
        probeMessage = ""
        if (clearSelection) selectedReader = null
    }

    private fun runProbe(reader: PairedReader) {
        if (probeRunning || page != Page.VEHICLE || !reader.classic ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            reader.device != selectedReader?.device) return
        if (Build.VERSION.SDK_INT >= 31 && ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED) { refreshVehicle(); return }
        val ticket = ++probeGeneration
        obdSnapshot = null
        probeRunning = true
        probeMessage = "Connecting and requesting supported read-only PIDs…"
        probeJob = lifecycleScope.launch {
            try {
                val snapshot = ClassicObdProbe.read(reader.device)
                if (ticket == probeGeneration && page == Page.VEHICLE) {
                    obdSnapshot = snapshot
                    probeMessage = if (snapshot.readings.isEmpty()) "Adapter replied; no usable readings were returned."
                        else "Test completed. ${snapshot.readings.size} readings received."
                }
            } catch (_: TimeoutCancellationException) {
                if (ticket == probeGeneration) probeMessage = "Reader timed out. Check pairing, vehicle readiness and adapter compatibility."
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: SecurityException) {
                if (ticket == probeGeneration) probeMessage = "Bluetooth permission denied or removed."
            } catch (failure: ProbeFailure) {
                if (ticket == probeGeneration) probeMessage = failure.stage.failureMessage
            } catch (_: Exception) {
                if (ticket == probeGeneration) probeMessage = "No valid ELM/OBD response. Check the reader, pairing and vehicle connection."
            } finally {
                if (ticket == probeGeneration) { probeRunning = false; probeJob = null }
            }
        }
    }

    @Composable private fun AppearancePanel(primary: Color, modifier: Modifier) {
        Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Home style", style = MaterialTheme.typography.titleMedium)
            HomeStyle.entries.forEach { item ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                    style = item; prefs.edit().putString("style", item.name).apply()
                }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = style == item, onClick = null)
                    Spacer(Modifier.width(10.dp))
                    Text(item.label, fontWeight = if (style == item) FontWeight.Bold else FontWeight.Normal,
                        color = if (style == item) primary else Color.White)
                }
            }
            if (style == HomeStyle.MUSIC && media == null) Text("Uses the current media session's album-art colour when available; otherwise cyan.",
                style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text(if (homeSelected) "LumaNAV is the default Home" else "LumaNAV is in preview mode",
                style = MaterialTheme.typography.titleMedium)
            if (!homeSelected) Button(onClick = { chooseHome() }) { Text("Set as default Home") }
            OutlinedButton(onClick = { openHomeSettings(this@LumaHomeActivity) }) { Text("Choose or restore default Home") }
            Text("Change the default only while parked. Some head units restrict third-party Home apps.")
            OutlinedButton(onClick = { openModule(AuvionyxModule.SETTINGS) }) { Text("LumaNAV settings") }
            OutlinedButton(onClick = { if (!launch(Intent(Settings.ACTION_SETTINGS))) toast("Android settings unavailable") }) {
                Text("Android settings")
            }
        }
    }

    private fun transport(action: () -> Boolean) {
        if (!action()) toast("This media action is unavailable from the current player")
    }

    private fun refreshApps() {
        apps = runCatching {
            packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .mapNotNull {
                    val info = it.activityInfo ?: return@mapNotNull null
                    if (info.packageName == packageName || !info.exported) null
                    else Launchable(it.loadLabel(packageManager).toString().ifBlank { info.packageName },
                        ComponentName(info.packageName, info.name))
                }.distinctBy { it.component }.sortedWith(compareBy<Launchable, String>(String.CASE_INSENSITIVE_ORDER) { it.label })
        }.getOrDefault(emptyList())
    }

    private fun refreshVehicle() {
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        pairedDevices = emptyList()
        canAskBluetooth = Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        btState = when {
            adapter == null -> "Bluetooth unavailable"
            canAskBluetooth -> "Bluetooth access not granted"
            else -> runCatching {
                if (!adapter.isEnabled) "Bluetooth off"
                else {
                    pairedDevices = adapter.bondedDevices.orEmpty().map { device ->
                        val classic = device.type == BluetoothDevice.DEVICE_TYPE_CLASSIC || device.type == BluetoothDevice.DEVICE_TYPE_DUAL
                        PairedReader(device, device.name ?: "Unnamed Bluetooth device", classic)
                    }.sortedBy { it.label }
                    "Bluetooth on · ${pairedDevices.size} paired"
                }
            }.getOrDefault("Bluetooth status unavailable")
        }
        if (pairedDevices.none { it.device == selectedReader?.device && it.classic }) {
            selectedReader = null
            obdSnapshot = null
            probeMessage = ""
        }
    }

    private fun connectionSummary(): String {
        val connectivity = getSystemService(ConnectivityManager::class.java)
        val network = runCatching { connectivity?.let { it.getNetworkCapabilities(it.activeNetwork) } }.getOrNull()
        val net = when {
            network?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            network?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Mobile"
            network?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true -> "Network"
            else -> "Offline"
        }
        val gps = runCatching {
            getSystemService(LocationManager::class.java)?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
        }.getOrDefault(false)
        val gpsStatus = if (gps) "GPS on" else "GPS off"
        val bluetooth = runCatching {
            if (Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled?.let { if (it) "BT on" else "BT off" }
            } else null
        }.getOrNull()
        return listOfNotNull(net, gpsStatus, bluetooth).joinToString(" · ")
    }

    private fun isDefaultHome(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 29) {
            val role = getSystemService(RoleManager::class.java)
            if (role != null && role.isRoleAvailable(RoleManager.ROLE_HOME)) return@runCatching role.isRoleHeld(RoleManager.ROLE_HOME)
        }
        packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == packageName
    }.getOrDefault(false)

    private fun chooseHome() {
        if (Build.VERSION.SDK_INT >= 29) {
            val role = getSystemService(RoleManager::class.java)
            if (role != null && role.isRoleAvailable(RoleManager.ROLE_HOME) && !role.isRoleHeld(RoleManager.ROLE_HOME)) {
                if (runCatching { roleRequest.launch(role.createRequestRoleIntent(RoleManager.ROLE_HOME)) }.isSuccess) return
            }
        }
        openHomeSettings(this)
    }

    private fun openNavigation() {
        // Reorder the existing SDK Activity without recreating its destination or clearing its route.
        if (!GoogleNavigationLease.isUnowned()) {
            val resume = Intent(this, GoogleNavigationActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (launch(resume)) return
        }
        openModule(AuvionyxModule.MAPS)
    }

    private fun openModule(module: AuvionyxModule) {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(LumaNavWidgetProvider.EXTRA_MODULE, module.route)
        if (!launch(intent)) toast("LumaNAV module unavailable")
    }

    private fun launchComponent(component: ComponentName) = launch(Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private fun launch(intent: Intent): Boolean = runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object {
        fun openPreview(context: Context) {
            runCatching { context.startActivity(Intent(context, LumaHomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { Toast.makeText(context, "Home preview unavailable", Toast.LENGTH_SHORT).show() }
        }
        fun openHomeSettings(context: Context) {
            if (runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) {
                if (runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) {
                    Toast.makeText(context, "Home settings are restricted on this device", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
