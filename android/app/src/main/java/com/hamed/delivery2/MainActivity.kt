package com.hamed.delivery2

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.BatteryManager
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textRotate
import org.maplibre.android.style.layers.PropertyFactory.textRotationAlignment
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconAnchor
import org.maplibre.android.style.layers.PropertyFactory.iconRotate
import org.maplibre.android.style.layers.PropertyFactory.iconRotationAlignment
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.sources.GeoJsonSource
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private fun Context.findComponentActivity(): ComponentActivity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is ComponentActivity) return current
        current = current.baseContext
    }
    return current as? ComponentActivity
}

private var Night by mutableStateOf(Color(0xFF06102B))
private var Deep by mutableStateOf(Color(0xFF0B1B45))
private var Blue by mutableStateOf(Color(0xFF087BFF))
private var Cyan by mutableStateOf(Color(0xFF18E6FF))
private var White by mutableStateOf(Color(0xFFF5FAFF))
private var Soft by mutableStateOf(Color(0xFF9BB7D8))
private var Lime by mutableStateOf(Color(0xFF63F5C8))

private object SharedIntentState { var url by mutableStateOf<String?>(null) }

class MainActivity : ComponentActivity() {
    @Volatile private var keepScreenOnForNavigation=false

    fun setNavigationScreenAwake(enabled:Boolean) {
        keepScreenOnForNavigation=enabled
        if(enabled) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun captureSharedIntent(incoming:Intent?) {
        if(incoming==null) return
        val raw=when(incoming.action) {
            Intent.ACTION_SEND -> incoming.getStringExtra(Intent.EXTRA_TEXT) ?: incoming.clipData?.getItemAt(0)?.coerceToText(this)?.toString()
            Intent.ACTION_VIEW -> incoming.dataString
            else -> null
        } ?: incoming.clipData?.getItemAt(0)?.coerceToText(this)?.toString() ?: return
        val link=Regex("(?:https?://|geo:)[^\\s]+",RegexOption.IGNORE_CASE).find(raw)?.value
            ?: raw.takeIf { it.startsWith("https://",true) || it.startsWith("http://",true) || it.startsWith("geo:",true) }
        if(!link.isNullOrBlank()) SharedIntentState.url=link.trimEnd(')',']','.',',')
    }

    override fun onNewIntent(intent:Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureSharedIntent(intent)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        captureSharedIntent(intent)
        WindowCompat.setDecorFitsSystemWindows(window,false)
        window.statusBarColor=android.graphics.Color.TRANSPARENT
        window.navigationBarColor=android.graphics.Color.rgb(6,16,43)
        MapLibre.getInstance(this)
        DriverLocation.restore(this)
        setContent {
            var databaseReady by remember { mutableStateOf(false) }
            var databaseError by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                try {
                    withContext(Dispatchers.IO) { DriverDatabase.init(this@MainActivity) }
                    databaseReady=true
                } catch(e:Exception) { databaseError=e.message ?: "تعذر تثبيت قاعدة الرياض" }
            }
            if(databaseReady) HamedDriverApp()
            else Box(Modifier.fillMaxSize().background(Night),contentAlignment=Alignment.Center) {
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
                    CircularProgressIndicator(color=Cyan)
                    Text(databaseError ?: "جارٍ تجهيز قاعدة الرياض المحلية...",color=White,fontSize=14.sp)
                }
            }
        }
    }
    override fun onPause() { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); super.onPause() }
    override fun onResume() { super.onResume(); if(keepScreenOnForNavigation) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
}

private object DriverLocation {
    var current by mutableStateOf<Location?>(null)
    var tracking by mutableStateOf(false)
    var message by mutableStateOf("اضغط تحديد موقعي لبدء التتبع")

    fun restore(context:Context) {
        val prefs=context.getSharedPreferences("driver_core_location",Context.MODE_PRIVATE)
        val wasTracking=prefs.getBoolean("tracking_active",false)
        // A position saved by a previous process is not a live GPS fix.
        current=null
        tracking=false
        prefs.edit().remove("lat").remove("lon").remove("time").remove("accuracy")
            .remove("speed").remove("bearing").putBoolean("has_bearing",false).apply()
        message=if(wasTracking) "إعادة تشغيل GPS للحصول على موقعك اللحظي..." else "اضغط تحديد موقعي لبدء التتبع"
        if(wasTracking) start(context)
    }

    fun start(context:Context) {
        val fine=ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val coarse=ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if(!fine && !coarse) { message="لم يتم منح إذن الموقع"; return }
        try {
            ContextCompat.startForegroundService(context,Intent(context,LocationTrackingService::class.java))
            tracking=true;message="التتبع المباشر يعمل مع إشعار دائم"
        } catch(e:Exception) { message="تعذر تشغيل خدمة الموقع: ${e.message}" }
    }

    fun stop(context:Context) {
        context.stopService(Intent(context,LocationTrackingService::class.java))
        tracking=false;message="تم إيقاف تتبع الموقع"
    }
}

@Composable
private fun HamedDriverApp() {
    val context= LocalContext.current
    val scope= rememberCoroutineScope()
    val prefs= remember { context.getSharedPreferences("driver_core",Context.MODE_PRIVATE) }
    var bridgeToken by remember { mutableStateOf(prefs.getString("chatgpt_bridge_token", null)) }
    var bridgePairCode by remember { mutableStateOf("") }
    var bridgePairBusy by remember { mutableStateOf(false) }
    var bridgePairError by remember { mutableStateOf<String?>(null) }
    var bridgeConnected by remember { mutableStateOf(false) }
    var remoteConfig by remember { mutableStateOf(bridgeToken?.let { RemoteConfigClient.cached(context,it) }) }
    var remoteConfigVerified by remember { mutableStateOf(remoteConfig!=null) }
    var remoteExperience by remember { mutableStateOf(bridgeToken?.let { RemoteExperienceClient.cached(context,it) }) }
    var stagedRemoteExperience by remember { mutableStateOf(bridgeToken?.let { RemoteExperienceClient.staged(context,it) }) }
    var remoteRuntimeExperience by remember { mutableStateOf(bridgeToken?.let { RemoteAppRuntimeClient.cached(context,it) }) }
    var stagedRemoteRuntimeExperience by remember { mutableStateOf(bridgeToken?.let { RemoteAppRuntimeClient.staged(context,it) }) }
    var remoteExperienceActive by remember { mutableStateOf(remoteExperience?.replaceHome == true) }
    var showRemoteExperiencePreview by remember { mutableStateOf(false) }
    var showBridgePair by remember { mutableStateOf(bridgeToken.isNullOrBlank()) }
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode","auto") ?: "auto") }
    var isDarkTheme by remember { mutableStateOf(true) }
    var mapStyleDarkMode by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(themeMode) {
        while(true) {
            isDarkTheme=resolveDarkTheme(themeMode,java.time.LocalTime.now().hour)
            if(themeMode!="auto") break
            kotlinx.coroutines.delay(60_000L)
        }
    }
    LaunchedEffect(isDarkTheme) {
        if(isDarkTheme) {
            Night=Color(0xFF06102B);Deep=Color(0xFF0B1B45);Blue=Color(0xFF087BFF)
            Cyan=Color(0xFF18E6FF);White=Color(0xFFF5FAFF);Soft=Color(0xFF9BB7D8);Lime=Color(0xFF63F5C8)
        } else {
            Night=Color(0xFFF1F5FA);Deep=Color(0xFFFFFFFF);Blue=Color(0xFF075FC4)
            Cyan=Color(0xFF007F91);White=Color(0xFF17263A);Soft=Color(0xFF53657A);Lime=Color(0xFF16845F)
        }
    }
    SideEffect {
        (context as? ComponentActivity)?.window?.let { window ->
            window.navigationBarColor=if(isDarkTheme) android.graphics.Color.rgb(6,16,43) else android.graphics.Color.rgb(241,245,250)
            val bars=WindowCompat.getInsetsController(window,window.decorView)
            bars.isAppearanceLightStatusBars=!isDarkTheme
            bars.isAppearanceLightNavigationBars=!isDarkTheme
        }
    }
    var arabic by remember { mutableStateOf(prefs.getBoolean("arabic",true)) }
    var voiceEnabled by remember { mutableStateOf(prefs.getBoolean("voice_enabled",true)) }
    var places by remember { mutableStateOf(emptyList<FoodPlace>()) }
    var neighborhoods by remember { mutableStateOf(emptyList<RiyadhNeighborhood>()) }
    val dbStats=remember { DriverDatabase.stats() }
    var workActive by remember { mutableStateOf(prefs.getBoolean("work_active",false)) }
    var orderActive by remember { mutableStateOf(prefs.getBoolean("order_active",false)) }
    var externalNavigationActive by remember { mutableStateOf(false) }
    var routePreviewActive by remember { mutableStateOf(false) }
    DisposableEffect(workActive,orderActive,externalNavigationActive) {
        val active=workActive || orderActive || externalNavigationActive
        (context as? MainActivity)?.setNavigationScreenAwake(active)
        onDispose { (context as? MainActivity)?.setNavigationScreenAwake(false) }
    }
    var pendingExternalDestination by remember { mutableStateOf<RestaurantCluster?>(null) }
    var clusters by remember { mutableStateOf(emptyList<RestaurantCluster>()) }
    var target by remember { mutableStateOf<RestaurantCluster?>(null) }
    var route by remember { mutableStateOf<RoutePlan?>(null) }
    var routeIndex by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("قاعدة الرياض المعتمدة: ${dbStats.totalRecords} سجل") }
    var error by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var autoMode by remember { mutableStateOf(prefs.getBoolean("auto_mode",true)) }
    var economyMode by remember { mutableStateOf(prefs.getBoolean("economy_mode",false)) }
    var followMe by remember { mutableStateOf(true) }
    var showPlaces by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var diagnosticEvents by remember { mutableStateOf(emptyList<JSONObject>()) }
    var diagnosticsLoading by remember { mutableStateOf(false) }
    var diagnosticsPaused by remember { mutableStateOf(GpsBlackBox.isPaused(context)) }
    var blackBoxRetentionMb by remember { mutableIntStateOf(GpsBlackBox.retentionMegabytes(context)) }
    var learningPaused by remember { mutableStateOf(ClusterLearningStore.isPaused()) }
    var confirmDiagnosticReset by remember { mutableStateOf(false) }
    var replayPoints by remember { mutableStateOf(emptyList<Pair<Double,Double>>()) }
    var replayIndex by remember { mutableIntStateOf(0) }
    var replayTitle by remember { mutableStateOf("") }
    var showReplayControls by remember { mutableStateOf(false) }
    fun refreshDiagnostics() {
        scope.launch {
            diagnosticsLoading=true
            diagnosticEvents=runCatching { withContext(Dispatchers.IO) { GpsBlackBox.readEvents(context, 5000) } }.getOrDefault(emptyList())
            diagnosticsPaused=GpsBlackBox.isPaused(context)
            diagnosticsLoading=false
        }
    }
    var excludedUntil by remember {
        mutableStateOf(runCatching {
            val saved=JSONObject(prefs.getString("excluded_until","{}") ?: "{}")
            buildMap { val keys=saved.keys(); while(keys.hasNext()){ val k=keys.next(); put(k,saved.optLong(k)) } }
        }.getOrDefault(emptyMap()))
    }
    val excluded=excludedUntil.filterValues { it>System.currentTimeMillis() }.keys
    var lastAutoSwitch by remember { mutableLongStateOf(0L) }
    var targetArrivalAt by remember { mutableLongStateOf(0L) }
    var dwellSecondsLeft by remember { mutableIntStateOf(300) }
    var lastRouteAttempt by remember { mutableLongStateOf(0L) }
    var lastRerouteAt by remember { mutableLongStateOf(0L) }
    var offRouteCount by remember { mutableIntStateOf(0) }
    var routeRequestToken by remember { mutableIntStateOf(0) }
    var pendingAutoStartCommandId by remember { mutableStateOf<String?>(null) }
    var spokenInstructionIndex by remember { mutableIntStateOf(-1) }
    var speechEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var speechReady by remember { mutableStateOf(false) }
    var offlineBusy by remember { mutableStateOf(false) }
    var offlineProgress by remember { mutableIntStateOf(0) }
    var offlineStatus by remember { mutableStateOf("") }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var routeProgress by remember { mutableStateOf<RouteProgress?>(null) }
    var routeProgressMeters by remember { mutableFloatStateOf(0f) }
    var routeGeneration by remember { mutableIntStateOf(0) }
    var routeGeometryOnly by remember { mutableStateOf(false) }
    val gpsFix=DriverLocation.current
    val navigationCore=remember { NavigationCoreV3() }
    var navigationFrame by remember { mutableStateOf<NavigationFrameV3?>(null) }
    val routeMotionPath=remember(route) { route?.let { RouteMotionPath(it.coordinates) } }
    val latestGpsFix by rememberUpdatedState(gpsFix)
    val latestRoute by rememberUpdatedState(route)
    val latestMap by rememberUpdatedState(map)
    val latestFollowMe by rememberUpdatedState(followMe)
    val latestNavigationActive by rememberUpdatedState(workActive || orderActive || externalNavigationActive)
    val latestReplayPoints by rememberUpdatedState(replayPoints)
    var routeGeometryFrame by remember { mutableIntStateOf(0) }
    var routeUiDistance by remember(routeGeneration) { mutableFloatStateOf(0f) }
    val animatedRouteDistance=routeUiDistance
    val predictedDisplayDistance=routeUiDistance.toDouble()

    fun runSafeDiagnosticSelfCheck():Boolean {
        val boundsValid=RouteOverviewBoundsCalculator.calculate(
            listOf(24.7136 to 46.6753,24.7142 to 46.6760,24.7148 to 46.6765),null
        )!=null
        val invalidBoundsRejected=RouteOverviewBoundsCalculator.calculate(
            listOf(Double.NaN to 46.6753,24.7142 to 46.6760),null
        )==null
        val detector=GpsAnomalyDetector()
        detector.observe(false,"accuracy_over_limit",1_000L,55f)
        detector.observe(false,"accuracy_over_limit",2_000L,58f)
        val anomalyDetected=detector.observe(false,"accuracy_over_limit",3_000L,60f)?.code=="gps_rejection_burst"
        val adviceAvailable=GpsDiagnosticAdvisor.advice("gps_rejection_burst")!=null
        val passed=boundsValid && invalidBoundsRejected && anomalyDetected && adviceAvailable
        GpsBlackBox.recordNavigationEvent(context,"diagnostic_self_check",JSONObject()
            .put("passed",passed).put("route_bounds",boundsValid)
            .put("invalid_bounds_rejected",invalidBoundsRejected)
            .put("anomaly_detector",anomalyDetected).put("advisor",adviceAvailable)
            .put("remote_config_verified",remoteConfigVerified))
        status=if(passed) {
            if(arabic) "نجح الفحص الذاتي الآمن؛ لم يتم تغيير إعدادات الجهاز" else "Safe self-check passed; no device settings were changed"
        } else {
            if(arabic) "تعثر الفحص الذاتي؛ راجع لوحة التشخيص" else "Self-check failed; review diagnostics"
        }
        return passed
    }

    fun runRemoteWorkflow(action:String) {
        when(action) {
            "fit_route" -> {
                val activeMap=map
                val activeRoute=route
                if(activeMap==null || activeRoute==null || activeRoute.coordinates.size<2) {
                    status=if(arabic) "لا يوجد مسار نشط لعرضه" else "No active route to fit"
                } else {
                    val current=DriverLocation.current?.let { it.latitude to it.longitude }
                    val extent=RouteOverviewBoundsCalculator.calculate(activeRoute.coordinates,current)
                    if(extent==null) status=if(arabic) "تعذر حساب حدود المسار" else "Could not calculate route bounds"
                    else {
                        followMe=false
                        val bounds=org.maplibre.android.geometry.LatLngBounds.Builder()
                            .include(LatLng(extent.south,extent.west)).include(LatLng(extent.north,extent.east)).build()
                        activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(bounds,72,112,72,240))
                        status=if(arabic) "تم عرض المسار كاملاً" else "Full route overview shown"
                    }
                }
            }
            "zoom_in", "zoom_out" -> {
                val activeMap=map
                if(activeMap==null) status=if(arabic) "الخريطة غير متاحة" else "Map is unavailable"
                else runCatching {
                    val currentZoom=activeMap.cameraPosition.zoom
                    val targetZoom=(currentZoom + if(action=="zoom_in") 1.0 else -1.0).coerceIn(3.0,20.5)
                    if(targetZoom==currentZoom) error("Zoom limit reached")
                    activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.zoomTo(targetZoom))
                }.onSuccess {
                    status=if(arabic) "تم تغيير تكبير الخريطة دون تغيير المسار أو متابعة الموقع" else "Map zoom changed without changing route or follow state"
                }.onFailure {
                    status=it.message ?: if(arabic) "تعذر تغيير التكبير" else "Map zoom failed"
                }
            }
            "recenter_map" -> {
                val fix=DriverLocation.current
                if(fix==null) status=if(arabic) "الموقع الحالي غير متاح" else "Current location unavailable"
                else {
                    followMe=true
                    map?.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude,fix.longitude),17.4))
                    status=if(arabic) "تمت استعادة متابعة الموقع" else "Map following resumed"
                }
            }
            "show_dashboard" -> showPlaces=true
            "diagnostic_self_check" -> runSafeDiagnosticSelfCheck()
            "rollback_remote_experience" -> {
                val token=bridgeToken
                if(token.isNullOrBlank()) status=if(arabic) "تعذر استعادة الواجهة: التطبيق غير مقترن" else "Cannot roll back: device is not paired"
                else scope.launch {
                    val restored=withContext(Dispatchers.IO) { RemoteExperienceClient.rollback(context,token) }
                    val restoredRuntime=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.rollback(context,token) }
                    if(restored!=null) {
                        remoteExperience=restored
                        remoteRuntimeExperience=restoredRuntime
                        remoteExperienceActive=restored.replaceHome
                        status=if(arabic) "تمت استعادة الواجهة السابقة" else "Previous remote experience restored"
                    } else status=if(arabic) "لا توجد نسخة سابقة للاستعادة" else "No previous experience is available"
                }
            }
            "get_device_location" -> {
                val fineGranted=ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
                if(fineGranted) {
                    if(!DriverLocation.tracking) DriverLocation.start(context)
                    status=if(arabic) "جارٍ طلب موقع GPS دقيق ومحدّث" else "Requesting a fresh precise GPS fix"
                } else {
                    status=if(arabic) "يلزم إذن الموقع الدقيق من إعدادات التطبيق" else "Precise location permission is required"
                }
            }
            "get_device_time" -> {
                status=java.time.OffsetDateTime.now().toString()+" · "+java.time.ZoneId.systemDefault().id
            }
            "start_wait_timer" -> {
                val selected=target
                if(workActive && autoMode && !orderActive && !externalNavigationActive && selected!=null) {
                    if(targetArrivalAt==0L) {
                        targetArrivalAt=System.currentTimeMillis()
                        dwellSecondsLeft=300
                    }
                    status=if(arabic) "بدأ عداد الانتظار خمس دقائق" else "Five-minute wait timer started"
                } else {
                    status=if(arabic) "فعّل وضع العمل وحدد تجمعاً أولاً" else "Start work mode and select a hotspot first"
                }
            }
            "stop_wait_timer" -> {
                targetArrivalAt=0L
                dwellSecondsLeft=300
                status=if(arabic) "تم إيقاف عداد الانتظار" else "Wait timer stopped"
            }
            "get_device_diagnostics" -> {
                val battery=context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                val pct=battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                status=if(arabic) "البطارية $pct٪ · الاتصال ${if(HamedBridgeClient.connected) "متصل" else "غير متصل"}" else "Battery $pct% · bridge ${if(HamedBridgeClient.connected) "connected" else "offline"}"
            }
        }
    }

    // One frame-clock owns camera + marker motion. Per-frame coordinates are deliberately
    // kept out of Compose state so the entire screen is not recomposed 60 times per second.
    val cameraMotionSmoother=remember { CameraMotionSmoother() }
    var lastBlackBoxCameraAt by remember { mutableLongStateOf(0L) }
    var lastBlackBoxHealthAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(routeGeneration,DriverLocation.tracking) {
        var lastMarkerFrame=0L
        var lastGeometryFrame=0L
        var lastUiFrame=0L
        var cameraMap:MapLibreMap?=null
        var cameraFrameTime=0L
        while(true) {
            withFrameNanos { frameNanos ->
                val nowElapsed=SystemClock.elapsedRealtime()
                val nowWall=System.currentTimeMillis()
                val activeRoute=latestRoute
                val fix=latestGpsFix
                val activeMap=latestMap
                var desiredCameraPoint:Pair<Double,Double>?=null
                var desiredCameraHeading=0f
                var desiredCameraSpeed=0f
                if(activeRoute!=null && latestNavigationActive) {
                    val motion=navigationCore.frame(nowElapsed)
                    val distance=motion.distanceAlongM.coerceIn(0.0,activeRoute.distanceMeters)
                    val point=motion.point.lat to motion.point.lon
                    val heading=motion.bearingDeg.toFloat()
                    if(activeRoute.coordinates.size >= 2) {
                        if(activeMap!=null && latestFollowMe) {
                            desiredCameraPoint=point
                            desiredCameraHeading=heading
                            desiredCameraSpeed=fix?.speed ?: 0f
                        }
                        if(activeMap!=null && frameNanos-lastMarkerFrame>=20_000_000L) {
                            updateUserSourceFrame(activeMap,point.first,point.second,heading)
                            lastMarkerFrame=frameNanos
                        }
                        if(frameNanos-lastGeometryFrame>=200_000_000L) {
                            routeUiDistance=distance.toFloat()
                            routeGeometryFrame++
                            lastGeometryFrame=frameNanos
                        }
                        if(frameNanos-lastUiFrame>=200_000_000L) {
                            routeProgressMeters=distance.toFloat()
                            lastUiFrame=frameNanos
                        }
                    }
                } else if(fix!=null) {
                    // Outside a route, bridge the GPS reporting interval with a bounded
                    // short prediction rather than holding the camera at stale coordinates.
                    val age=((nowWall-fix.time).coerceIn(0L,900L))/1000.0
                    val speed=fix.speed.coerceIn(0f,45f)
                    val point=projectGpsCoordinate(fix.latitude,fix.longitude,fix.bearing,speed*age)
                    val heading=fix.bearing
                    if(activeMap!=null && latestFollowMe) {
                        desiredCameraPoint=point
                        desiredCameraHeading=heading
                        desiredCameraSpeed=fix.speed
                    }
                    if(activeMap!=null && frameNanos-lastMarkerFrame>=20_000_000L) {
                        updateUserSourceFrame(activeMap,point.first,point.second,heading)
                        lastMarkerFrame=frameNanos
                    }
                }
                // Drive the camera from the display frame clock, not restarted native animations.
                // This gives translation and rotation one continuous, time-based interpolation.
                if(activeMap!=null && latestFollowMe && desiredCameraPoint!=null) {
                    if(cameraMap!==activeMap) {
                        val initial=activeMap.cameraPosition.target ?: LatLng(desiredCameraPoint!!.first,desiredCameraPoint!!.second)
                        cameraMotionSmoother.reset(GeoPointV3(initial.latitude,initial.longitude),activeMap.cameraPosition.bearing)
                        cameraMap=activeMap
                        cameraFrameTime=nowElapsed
                    }
                    val pose=cameraMotionSmoother.update(
                        GeoPointV3(desiredCameraPoint!!.first,desiredCameraPoint!!.second),
                        desiredCameraHeading.toDouble(),
                        nowElapsed,
                        desiredCameraSpeed.toDouble()
                    )
                    val current=activeMap.cameraPosition
                    activeMap.moveCamera(org.maplibre.android.camera.CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder(current)
                            .target(LatLng(pose.point.lat,pose.point.lon))
                            .zoom(if(latestNavigationActive) maxOf(current.zoom,17.4) else current.zoom)
                            .tilt(if(latestNavigationActive) 52.0 else current.tilt)
                            .bearing(pose.bearingDeg)
                            .build()
                    ))
                    cameraFrameTime=nowElapsed
                    if(nowWall-lastBlackBoxCameraAt>=1000L) {
                        GpsBlackBox.recordNavigationEvent(context, "camera_pose", JSONObject()
                            .put("latitude", pose.point.lat).put("longitude", pose.point.lon)
                            .put("bearing_deg", pose.bearingDeg).put("zoom", current.zoom)
                            .put("tilt", current.tilt).put("follow_mode", latestFollowMe))
                        lastBlackBoxCameraAt=nowWall
                    }
                }
                if(nowWall-lastBlackBoxHealthAt>=60_000L) {
                    GpsBlackBox.recordNavigationEvent(context, "app_health", JSONObject()
                        .put("event", "runtime_heartbeat").put("tracking", DriverLocation.tracking)
                        .put("navigating", latestNavigationActive).put("bridge_connected", HamedBridgeClient.connected)
                        .put("diagnostics_paused", GpsBlackBox.isPaused(context)))
                    lastBlackBoxHealthAt=nowWall
                }
            }
        }
    }



    DisposableEffect(context) {
        val receiver=object:BroadcastReceiver() {
            override fun onReceive(ctx:Context?,intent:Intent?) {
                if(intent?.action!=LocationTrackingService.ACTION_LOCATION) return
                val lat=intent.getDoubleExtra("lat",Double.NaN)
                val lon=intent.getDoubleExtra("lon",Double.NaN)
                if(lat.isFinite() && lon.isFinite()) {
                    DriverLocation.current=Location("hamed-service").apply {
                        latitude=lat;longitude=lon;accuracy=intent.getFloatExtra("accuracy",50f)
                        time=intent.getLongExtra("time",System.currentTimeMillis()); if(intent.getBooleanExtra("has_bearing",false)) bearing=intent.getFloatExtra("bearing",0f); speed=intent.getFloatExtra("speed",0f)
                    }
                    DriverLocation.tracking=true
                    DriverLocation.message="دقة الموقع ±${DriverLocation.current?.accuracy?.toInt() ?: 0} م · تتبع بالخلفية"
                }
            }
        }
        ContextCompat.registerReceiver(context,receiver,IntentFilter(LocationTrackingService.ACTION_LOCATION),ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    DisposableEffect(context) {
        lateinit var engine:TextToSpeech
        engine=TextToSpeech(context) { result ->
            if(result==TextToSpeech.SUCCESS) {
                val preferred=if(arabic) Locale("ar","SA") else Locale.US
                val fallback=if(arabic) Locale("ar") else Locale.UK
                val chosen=if(engine.isLanguageAvailable(preferred)>=TextToSpeech.LANG_AVAILABLE) preferred else fallback
                speechReady=engine.isLanguageAvailable(chosen)>=TextToSpeech.LANG_AVAILABLE
                if(speechReady) { engine.language=chosen;engine.setSpeechRate(1.0f);engine.setPitch(1.0f) }
            } else speechReady=false
        }
        speechEngine=engine
        onDispose { speechReady=false;engine.stop();engine.shutdown();speechEngine=null }
    }
    LaunchedEffect(speechEngine,arabic) {
        speechEngine?.let { engine ->
            val preferred=if(arabic) Locale("ar","SA") else Locale.US
            val fallback=if(arabic) Locale("ar") else Locale.UK
            val chosen=if(engine.isLanguageAvailable(preferred)>=TextToSpeech.LANG_AVAILABLE) preferred else fallback
            speechReady=engine.isLanguageAvailable(chosen)>=TextToSpeech.LANG_AVAILABLE
            if(speechReady) engine.language=chosen
        }
    }

    var lastClusterRefreshAt by remember { mutableLongStateOf(0L) }
    var lastClusterRefreshLat by remember { mutableStateOf(Double.NaN) }
    var lastClusterRefreshLon by remember { mutableStateOf(Double.NaN) }
    fun recalculate(additionalExcluded:Set<String> = emptySet(),force:Boolean=false) {
        val loc=DriverLocation.current ?: return
        val now=System.currentTimeMillis()
        val moved=if(lastClusterRefreshLat.isFinite() && lastClusterRefreshLon.isFinite())
            ClusterEngine.distance(lastClusterRefreshLat,lastClusterRefreshLon,loc.latitude,loc.longitude) else Double.MAX_VALUE
        if(!force && lastClusterRefreshAt>0L && moved<100.0 && now-lastClusterRefreshAt<30_000L) return
        lastClusterRefreshAt=now;lastClusterRefreshLat=loc.latitude;lastClusterRefreshLon=loc.longitude
        val nearbyClusters=DriverDatabase.restaurantClusters(loc.latitude,loc.longitude,excluded+additionalExcluded)
        val remoteRankingRules=remoteConfig?.optJSONObject("ranking")?.optJSONObject("remote_rules")
        clusters=RemoteClusterRanking.rank(nearbyClusters,loc.latitude,loc.longitude,remoteRankingRules)
        if(workActive && !orderActive && autoMode) {
            val best=clusters.firstOrNull()
            val old=target
            // Keep the active destination stable while the driver moves. A refresh of
            // the nearby discovery window must not silently replace the destination or
            // trigger a new route merely because the current target is now farther away.
            if(best!=null && old==null) {
                target=best; route=null; targetArrivalAt=0L; dwellSecondsLeft=300
                ClusterLearningStore.recordSelection(best.id)
                lastAutoSwitch=now; status="تم اختيار أفضل تجمع قريب؛ جارٍ توجيهك"
            }
        }
    }
    fun requestRoute(destination:RestaurantCluster,force:Boolean=false,previewOnly:Boolean=false,autoStartAfterPreview:Boolean=false,bridgeCommandId:String?=null) {
        pendingAutoStartCommandId?.let { pendingId ->
            if(pendingId!=bridgeCommandId) {
                HamedBridgeClient.acknowledgeResult(pendingId,false,JSONObject()
                    .put("status","superseded").put("reason","A different route request replaced the pending overview"))
                pendingAutoStartCommandId=null
            }
        }
        val loc=DriverLocation.current ?: run { error="حدد موقعك أولاً"; return }
        val now=System.currentTimeMillis()
        if((busy && !force) || (!force && now-lastRouteAttempt<5000L)) return
        lastRouteAttempt=now
        routeRequestToken += 1
        val requestToken=routeRequestToken
        val destinationChanged=target?.id!=destination.id
        val keepExistingMapState=route!=null && !destinationChanged
        routeGeometryOnly=keepExistingMapState
        target=destination
        if(destinationChanged) { targetArrivalAt=0L;dwellSecondsLeft=300 }
        // Keep the currently displayed route and active navigation core alive while
        // the replacement is calculated. A failed/stale request must not blank the map.
        busy=true; error=null
        scope.launch {
            try {
                val bundle=RiyadhRoutingProviderV3.buildRoute(
                    loc.toNavigationFixV3(),GeoPointV3(destination.latitude,destination.longitude),english=!arabic,economyMode=prefs.getBoolean("economy_mode",false)
                )
                if(requestToken==routeRequestToken && target?.id==destination.id && (workActive || orderActive || externalNavigationActive || previewOnly)) {
                    if(previewOnly) {
                        routePreviewActive=true
                        externalNavigationActive=false
                        workActive=false
                        orderActive=false
                        followMe=false
                        navigationFrame=null
                        routeProgress=null
                        routeProgressMeters=0f
                        routeUiDistance=0f
                        route=bundle.displayPlan
                        routeIndex=0
                        spokenInstructionIndex=-1
                        status=if(autoStartAfterPreview) {
                            if(arabic) "تم عرض المسار كاملاً؛ ستبدأ الملاحة تلقائياً بعد لحظات" else "Full route overview shown; navigation starts shortly"
                        } else {
                            if(arabic) "تم تجهيز معاينة المسار؛ اضغط ابدأ الملاحة للانطلاق" else "Route preview ready; press Start navigation to begin"
                        }
                        var overviewShown=false
                        var activeOverviewMap=map
                        val mapWaitDeadline=System.currentTimeMillis()+5_000L
                        while(activeOverviewMap==null && System.currentTimeMillis()<mapWaitDeadline && requestToken==routeRequestToken) {
                            kotlinx.coroutines.delay(100L)
                            activeOverviewMap=map
                        }
                        activeOverviewMap?.let { activeMap ->
                            val extent=RouteOverviewBoundsCalculator.calculate(bundle.displayPlan.coordinates,null)
                            if(extent!=null) runCatching {
                                val bounds=org.maplibre.android.geometry.LatLngBounds.Builder()
                                    .include(LatLng(extent.south,extent.west)).include(LatLng(extent.north,extent.east)).build()
                                activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(bounds,72,112,72,240))
                                overviewShown=true
                            }
                        }
                        if(!overviewShown) {
                            status=if(arabic) "تعذر عرض نظرة المسار الكاملة على الخريطة" else "Could not display the full-route overview"
                            if(!bridgeCommandId.isNullOrBlank()) {
                                HamedBridgeClient.acknowledgeResult(
                                    bridgeCommandId,false,JSONObject().put("status","failed").put("reason","Map unavailable or route bounds invalid")
                                )
                                if(pendingAutoStartCommandId==bridgeCommandId) pendingAutoStartCommandId=null
                            }
                        } else if(autoStartAfterPreview && !bridgeCommandId.isNullOrBlank()) {
                            HamedBridgeClient.acknowledgePhase(
                                bridgeCommandId,"overview",true,JSONObject().put("message","Full route overview displayed")
                            )
                        }
                        if(!autoStartAfterPreview && overviewShown && !bridgeCommandId.isNullOrBlank()) {
                            HamedBridgeClient.acknowledgeResult(bridgeCommandId,true,JSONObject()
                                .put("status","preview_ready").put("message","Full route overview displayed; navigation not started"))
                        }
                        if(autoStartAfterPreview && overviewShown) {
                            kotlinx.coroutines.delay(4000L)
                            val foreground=context.findComponentActivity()?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED)==true
                            if(!foreground && requestToken==routeRequestToken && target?.id==destination.id && routePreviewActive) {
                                routePreviewActive=false
                                externalNavigationActive=false
                                followMe=false
                                status=if(arabic) "أُلغيت الملاحة لأن التطبيق لم يعد في الواجهة" else "Navigation cancelled because the app is no longer in the foreground"
                                if(!bridgeCommandId.isNullOrBlank()) {
                                    HamedBridgeClient.acknowledgeResult(bridgeCommandId,false,JSONObject()
                                        .put("status","cancelled").put("reason","app_not_foreground"))
                                    if(pendingAutoStartCommandId==bridgeCommandId) pendingAutoStartCommandId=null
                                }
                            } else if(requestToken==routeRequestToken && target?.id==destination.id && routePreviewActive) {
                                val currentFix=DriverLocation.current ?: loc
                                val initialFrame=navigationCore.start(bundle.roadRoute,currentFix.toNavigationFixV3())
                                routePreviewActive=false
                                externalNavigationActive=true
                                followMe=true
                                navigationFrame=initialFrame
                                val initialMatch=routeProgressAtDistance(bundle.displayPlan.coordinates,initialFrame.distanceAlongM)
                                    .copy(deviationMeters=initialFrame.lateralErrorM,timeMillis=System.currentTimeMillis())
                                routeProgress=initialMatch
                                routeProgressMeters=initialFrame.distanceAlongM.toFloat()
                                routeUiDistance=initialFrame.distanceAlongM.toFloat()
                                route=bundle.displayPlan
                                routeIndex=initialMatch.segmentIndex
                                spokenInstructionIndex=-1
                                status=if(arabic) "بدأت الملاحة بعد معاينة المسار" else "Navigation started after route overview"
                                if(!bridgeCommandId.isNullOrBlank()) {
                                    HamedBridgeClient.acknowledgeResult(bridgeCommandId,true,JSONObject()
                                        .put("status","navigation_started").put("message","Navigation started after full-route overview"))
                                    if(pendingAutoStartCommandId==bridgeCommandId) pendingAutoStartCommandId=null
                                }
                            }
                        }
                    } else {
                        routePreviewActive=false
                        val currentFix=DriverLocation.current ?: loc
                        val initialFrame=navigationCore.start(bundle.roadRoute,currentFix.toNavigationFixV3())
                    GpsBlackBox.recordNavigationEvent(context, "route_changed", JSONObject()
                        .put("provider", bundle.roadRoute.provider).put("reason", if(keepExistingMapState) "same_destination_recalculation" else "new_destination")
                        .put("distance_m", bundle.roadRoute.distanceM)
                        .put("duration_s", bundle.roadRoute.durationS)
                        .put("point_count", bundle.roadRoute.points.size)
                        .put("destination_lat", destination.latitude).put("destination_lon", destination.longitude)
                        .put("route", JSONArray().also { arr ->
                            val pts=bundle.roadRoute.points
                            val stride=maxOf(1,pts.size/400)
                            pts.forEachIndexed { index, point ->
                                if(index%stride==0 || index==pts.lastIndex) arr.put(JSONArray().put(point.lat).put(point.lon))
                            }
                        }))
                    navigationFrame=initialFrame
                    val initialMatch=routeProgressAtDistance(bundle.displayPlan.coordinates,initialFrame.distanceAlongM)
                        .copy(deviationMeters=initialFrame.lateralErrorM,timeMillis=System.currentTimeMillis())
                    routeProgress=initialMatch
                    routeProgressMeters=initialFrame.distanceAlongM.toFloat()
                    routeUiDistance=initialFrame.distanceAlongM.toFloat()
                    route=bundle.displayPlan
                    routeIndex=initialMatch.segmentIndex
                    spokenInstructionIndex=-1
                    status=if(arabic) {
                        if(bundle.alternatives.isNotEmpty()) "تم حساب المسار عبر محرك V3 · بدائل: ${bundle.alternatives.size}" else "تم حساب المسار عبر محرك V3"
                    } else {
                        if(bundle.alternatives.isNotEmpty()) "V3 route calculated · alternatives: ${bundle.alternatives.size}" else "V3 route calculated"
                    }
                    if(!bridgeCommandId.isNullOrBlank()) {
                        HamedBridgeClient.acknowledgeResult(bridgeCommandId,true,JSONObject()
                            .put("status","navigation_started").put("message","Navigation started"))
                        if(pendingAutoStartCommandId==bridgeCommandId) pendingAutoStartCommandId=null
                    }
                    }
                }
            } catch(e:Exception) {
                GpsBlackBox.recordNavigationEvent(context, "route_anomaly", JSONObject()
                    .put("code","route_calculation_failed")
                    .put("destination_id", destination.id).put("message", (e.message ?: "route_error").take(160))
                    .put("request_token", requestToken))
                if(requestToken==routeRequestToken) {
                    error=e.message ?: "تعذر حساب المسار"
                    if(!bridgeCommandId.isNullOrBlank()) {
                        HamedBridgeClient.acknowledge(bridgeCommandId,false,"Route calculation failed: ${(e.message ?: "unknown").take(120)}")
                        if(pendingAutoStartCommandId==bridgeCommandId) pendingAutoStartCommandId=null
                    }
                }
            } finally {
                if(requestToken==routeRequestToken) busy=false
            }
        }
    }

    val latestBridgeHandler by rememberUpdatedState<(JSONObject) -> Unit>({ message ->
        val commandId=message.optString("id")
        val action=message.optString("action")
        val payload=message.optJSONObject("payload") ?: JSONObject()
        GpsBlackBox.recordNavigationEvent(context, "bridge_command", JSONObject()
            .put("action", action.take(64)).put("command_id_present", commandId.isNotBlank()))
        when(action) {
            "set_language" -> {
                val language=payload.optString("language")
                if(language !in setOf("ar","en")) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject().put("status","invalid_argument").put("field","language"))
                } else {
                    arabic=language=="ar"
                    prefs.edit().putBoolean("arabic",arabic).apply()
                    HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject().put("status","updated").put("language",language))
                }
            }
            "set_theme" -> {
                val mode=payload.optString("mode")
                if(mode !in setOf("dark","light","auto")) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject().put("status","invalid_argument").put("field","mode"))
                } else {
                    themeMode=mode
                    prefs.edit().putString("theme_mode",mode).apply()
                    HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject().put("status","updated").put("theme_mode",mode))
                }
            }
            "set_voice" -> {
                if(!payload.has("enabled") || payload.isNull("enabled")) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject().put("status","invalid_argument").put("field","enabled"))
                } else {
                    voiceEnabled=payload.optBoolean("enabled")
                    prefs.edit().putBoolean("voice_enabled",voiceEnabled).apply()
                    HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject().put("status","updated").put("voice_enabled",voiceEnabled))
                }
            }
            "set_follow_mode" -> {
                val enabled=payload.optBoolean("enabled",false)
                val fix=DriverLocation.current
                if(enabled && fix==null) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject().put("status","location_unavailable"))
                } else {
                    followMe=enabled
                    if(enabled && fix!=null) map?.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude,fix.longitude),16.0))
                    HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject().put("status","updated").put("follow_mode",enabled))
                }
            }
            "get_device_location" -> {
                val fineGranted=ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
                val coarseGranted=ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
                if(!fineGranted) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject()
                        .put("status","permission_required")
                        .put("permission_state",if(coarseGranted) "approximate_only" else "location_denied")
                        .put("required_permission","ACCESS_FINE_LOCATION"))
                } else {
                    if(!DriverLocation.tracking) DriverLocation.start(context)
                    scope.launch {
                        val startedAt=System.currentTimeMillis()
                        var fix=DriverLocation.current
                        while((fix==null || System.currentTimeMillis()-fix.time>15_000L) && System.currentTimeMillis()-startedAt<8_000L) {
                            kotlinx.coroutines.delay(250L)
                            fix=DriverLocation.current
                        }
                        val age=fix?.let { (System.currentTimeMillis()-it.time).coerceAtLeast(0L) }
                        if(fix==null || age==null || age>15_000L) {
                            HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject()
                                .put("status","stale_data").put("reason","No fresh precise GPS fix within 8 seconds")
                                .put("permission_state","precise_granted").put("tracking",DriverLocation.tracking))
                        } else {
                            HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject()
                                .put("status","success").put("latitude",fix.latitude).put("longitude",fix.longitude)
                                .put("accuracy_m",fix.accuracy.toDouble()).put("timestamp",java.time.Instant.ofEpochMilli(fix.time).toString())
                                .put("freshness_ms",age).put("provider",fix.provider ?: "unknown")
                                .put("permission_state","precise_granted").put("source","android_location_fix"))
                        }
                    }
                }
            }
            "execute_remote_workflow" -> {
                val stepsJson=payload.optJSONArray("steps")
                val parsed=if(stepsJson!=null) RemoteAppRuntime.parseWorkflowSteps(stepsJson) else
                    Result.failure(IllegalArgumentException("steps array is required"))
                if(parsed.isFailure) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject()
                        .put("status","invalid_workflow")
                        .put("reason",parsed.exceptionOrNull()?.message ?: "Workflow validation failed"))
                } else {
                    val steps=parsed.getOrThrow()
                    var completed=0
                    var failedStep:Int?=null
                    var failedCapability:String?=null
                    for ((index,step) in steps.withIndex()) {
                        val args=step.arguments
                        val ok=runCatching {
                            when(step.capability) {
                                "map.zoom_in", "map.zoom_out" -> {
                                    val activeMap=map ?: error("Map is unavailable")
                                    val currentZoom=activeMap.cameraPosition.zoom
                                    val targetZoom=(currentZoom + if(step.capability=="map.zoom_in") 1.0 else -1.0).coerceIn(3.0,20.5)
                                    if(targetZoom==currentZoom) error("Map zoom limit reached")
                                    activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.zoomTo(targetZoom))
                                    true
                                }
                                "map.set_zoom" -> {
                                    val activeMap=map ?: error("Map is unavailable")
                                    val zoom=args.getDouble("zoom")
                                    activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.zoomTo(zoom))
                                    true
                                }
                                "map.recenter" -> {
                                    val fix=DriverLocation.current ?: error("Current location unavailable")
                                    val activeMap=map ?: error("Map is unavailable")
                                    followMe=true
                                    activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude,fix.longitude),17.4))
                                    true
                                }
                                "map.fit_route" -> {
                                    val activeMap=map ?: error("Map is unavailable")
                                    val activeRoute=route ?: error("No active route")
                                    val extent=RouteOverviewBoundsCalculator.calculate(activeRoute.coordinates,DriverLocation.current?.let { it.latitude to it.longitude })
                                        ?: error("Route bounds unavailable")
                                    val bounds=org.maplibre.android.geometry.LatLngBounds.Builder()
                                        .include(LatLng(extent.south,extent.west)).include(LatLng(extent.north,extent.east)).build()
                                    activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(bounds,72,112,72,240))
                                    true
                                }
                                "hotspots.refresh" -> {
                                    if(DriverLocation.current==null) error("Current location unavailable")
                                    recalculate(force=true)
                                    true
                                }
                                "hotspots.select" -> {
                                    val selected=clusters.firstOrNull { it.id==args.optString("cluster_id") }
                                        ?: error("Hotspot was not found in the current discovery window")
                                    target=selected
                                    map?.let { updateDestinationSource(it,selected) }
                                    true
                                }
                                "navigation.preview_route", "navigation.start_route" -> {
                                    val selected=clusters.firstOrNull { it.id==args.optString("destination_id") }
                                        ?: error("Destination was not found in the current discovery window")
                                    if(DriverLocation.current==null) error("Current location unavailable")
                                    requestRoute(selected,force=true,previewOnly=true,autoStartAfterPreview=step.capability=="navigation.start_route")
                                    true
                                }
                                "navigation.preview_selected", "navigation.start_selected" -> {
                                    val selected=target ?: error("No hotspot is selected")
                                    if(DriverLocation.current==null) error("Current location unavailable")
                                    requestRoute(selected,force=true,previewOnly=true,autoStartAfterPreview=step.capability=="navigation.start_selected")
                                    true
                                }
                                "dashboard.open" -> { showPlaces=true; true }
                                "wait_timer.start" -> {
                                    if(!workActive || !autoMode || orderActive || externalNavigationActive || target==null)
                                        error("Work mode and an active hotspot are required")
                                    if(targetArrivalAt==0L) { targetArrivalAt=System.currentTimeMillis();dwellSecondsLeft=300 }
                                    true
                                }
                                "wait_timer.stop" -> { targetArrivalAt=0L;dwellSecondsLeft=300;true }
                                else -> error("Capability is not available in this host version: ${step.capability}")
                            }
                        }.getOrDefault(false)
                        if(!ok) {
                            failedStep=index
                            failedCapability=step.capability
                            break
                        }
                        completed++
                    }
                    val success=failedStep==null
                    HamedBridgeClient.acknowledgeResult(commandId,success,JSONObject()
                        .put("status",if(success) "completed" else "failed")
                        .put("completed_steps",completed)
                        .put("total_steps",steps.size)
                        .put("failed_step",failedStep ?: JSONObject.NULL)
                        .put("failed_capability",failedCapability ?: JSONObject.NULL))
                }
            }
            "get_remote_evolution_status" -> {
                val active=remoteExperience
                val staged=stagedRemoteExperience
                HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject()
                    .put("status","success")
                    .put("bridge_connected",HamedBridgeClient.connected)
                    .put("remote_config_verified",remoteConfigVerified)
                    .put("active_package_version",active?.version ?: 0)
                    .put("staged_package_version",staged?.version ?: 0)
                    .put("runtime_active_package_version",remoteRuntimeExperience?.version ?: 0)
                    .put("runtime_staged_package_version",stagedRemoteRuntimeExperience?.version ?: 0)
                    .put("experience_active",remoteExperienceActive)
                    .put("rollback_available",RemoteExperienceClient.hasRollback(context))
                    .put("runtime_rollback_available",RemoteAppRuntimeClient.hasRollback(context))
                    .put("declarative_ui_runtime",true)
                    .put("remote_runtime_schema",RemoteAppRuntime.SCHEMA_VERSION)
                    .put("remote_workflow_execution",true)
                    .put("remote_runtime_host",true)
                    .put("remote_ranking_enabled",remoteConfig?.optJSONObject("ranking")?.optJSONObject("remote_rules")!=null)
                    .put("remote_ranking_rules_version",remoteConfig?.optJSONObject("ranking")?.optJSONObject("remote_rules")?.optInt("rules_version",0) ?: 0)
                    .put("remote_capabilities",RemoteAppRuntime.capabilityRegistry())
                    .put("remote_native_code_install","unsupported_by_design")
                    .put("package_activation_requires_preview",true))
            }
            "refresh_remote_experience" -> {
                val token=bridgeToken
                if(token.isNullOrBlank()) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject().put("status","not_paired"))
                } else scope.launch {
                    val fetched=withContext(Dispatchers.IO) { RemoteExperienceClient.fetch(context,token) }
                    val runtimeFetched=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.fetch(context,token) }
                    stagedRemoteExperience=withContext(Dispatchers.IO) { RemoteExperienceClient.staged(context,token) }
                    stagedRemoteRuntimeExperience=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.staged(context,token) }
                    HamedBridgeClient.acknowledgeResult(commandId,fetched!=null || runtimeFetched!=null,JSONObject()
                        .put("status",if(fetched!=null || runtimeFetched!=null) "staged" else "no_new_package")
                        .put("staged_version",stagedRemoteExperience?.version ?: 0)
                        .put("runtime_staged_version",stagedRemoteRuntimeExperience?.version ?: 0)
                        .put("active_version",remoteExperience?.version ?: 0)
                        .put("runtime_active_version",remoteRuntimeExperience?.version ?: 0))
                }
            }
            "preview_remote_experience" -> {
                val token=bridgeToken
                if(token.isNullOrBlank()) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject().put("status","not_paired"))
                } else scope.launch {
                    val fetched=withContext(Dispatchers.IO) { RemoteExperienceClient.fetch(context,token) }
                    val runtimeFetched=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.fetch(context,token) }
                    stagedRemoteExperience=withContext(Dispatchers.IO) { RemoteExperienceClient.staged(context,token) }
                    stagedRemoteRuntimeExperience=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.staged(context,token) }
                    val candidate=stagedRemoteExperience ?: remoteExperience
                    if(candidate!=null && stagedRemoteRuntimeExperience!=null) {
                        showRemoteExperiencePreview=true
                        HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject()
                            .put("status","preview_opened").put("package_version",candidate.version)
                            .put("runtime_package_version",stagedRemoteRuntimeExperience?.version ?: 0)
                            .put("is_staged",stagedRemoteExperience!=null))
                    } else HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject()
                        .put("status","no_compatible_runtime_package")
                        .put("ui_package_available",candidate!=null)
                        .put("runtime_package_available",stagedRemoteRuntimeExperience!=null))
                }
            }
            "activate_remote_experience" -> {
                val token=bridgeToken
                if(token.isNullOrBlank()) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject().put("status","not_paired"))
                } else scope.launch {
                    var candidate=withContext(Dispatchers.IO) { RemoteExperienceClient.staged(context,token) }
                    var runtimeCandidate=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.staged(context,token) }
                    if(candidate==null || runtimeCandidate==null) {
                        withContext(Dispatchers.IO) { RemoteExperienceClient.fetch(context,token) }
                        withContext(Dispatchers.IO) { RemoteAppRuntimeClient.fetch(context,token) }
                        candidate=withContext(Dispatchers.IO) { RemoteExperienceClient.staged(context,token) }
                        runtimeCandidate=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.staged(context,token) }
                    }
                    val activatedRuntime=if(runtimeCandidate!=null) withContext(Dispatchers.IO) {
                        RemoteAppRuntimeClient.activateStaged(context,token)
                    } else null
                    val activated=if(candidate!=null) withContext(Dispatchers.IO) {
                        RemoteExperienceClient.activateStaged(context,token)
                    } else null
                    if(activated!=null && activatedRuntime!=null) {
                        remoteExperience=activated
                        remoteRuntimeExperience=activatedRuntime
                        stagedRemoteExperience=null
                        stagedRemoteRuntimeExperience=null
                        remoteExperienceActive=activated.replaceHome
                        showRemoteExperiencePreview=false
                        HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject()
                            .put("status","activated").put("package_version",activated.version)
                            .put("runtime_package_version",activatedRuntime.version)
                            .put("replaces_home",activated.replaceHome)
                            .put("rollback_available",RemoteExperienceClient.hasRollback(context))
                            .put("runtime_rollback_available",RemoteAppRuntimeClient.hasRollback(context)))
                    } else {
                        if(activated!=null) withContext(Dispatchers.IO) { RemoteExperienceClient.rollback(context,token) }
                        if(activatedRuntime!=null) withContext(Dispatchers.IO) { RemoteAppRuntimeClient.rollback(context,token) }
                        HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject()
                            .put("status","activation_failed_or_runtime_package_missing"))
                    }
                }
            }
            "rollback_remote_experience" -> {
                val token=bridgeToken
                if(token.isNullOrBlank()) {
                    HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject().put("status","not_paired"))
                } else scope.launch {
                    val restored=withContext(Dispatchers.IO) { RemoteExperienceClient.rollback(context,token) }
                    val restoredRuntime=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.rollback(context,token) }
                    if(restored!=null) {
                        remoteExperience=restored
                        remoteRuntimeExperience=restoredRuntime
                        remoteExperienceActive=restored.replaceHome
                        HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject()
                            .put("status","rolled_back").put("package_version",restored.version)
                            .put("runtime_package_version",restoredRuntime?.version ?: 0))
                    } else HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject().put("status","no_previous_version"))
                }
            }
            "get_device_time" -> {
                val now=java.time.OffsetDateTime.now()
                HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject()
                    .put("status","success").put("device_local_timestamp",now.toString())
                    .put("time_zone",java.time.ZoneId.systemDefault().id)
                    .put("source","android_device_clock").put("clock_sync_status","unknown"))
            }
            "start_wait_timer" -> {
                val selected=target
                when {
                    !workActive || autoMode.not() || externalNavigationActive || selected==null -> {
                        HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject()
                            .put("status","unsupported").put("reason","Start work mode and select an active hotspot first"))
                    }
                    orderActive -> {
                        HamedBridgeClient.acknowledgeResult(commandId,false,JSONObject()
                            .put("status","unsupported").put("reason","A delivery order is active"))
                    }
                    targetArrivalAt>0L -> {
                        HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject()
                            .put("status","already_running").put("remaining_seconds",dwellSecondsLeft)
                            .put("target",selected.label))
                    }
                    else -> {
                        targetArrivalAt=System.currentTimeMillis()
                        dwellSecondsLeft=300
                        status=if(arabic) "بدأ عداد الانتظار عن بُعد: خمس دقائق" else "Remote five-minute wait timer started"
                        HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject()
                            .put("status","started").put("duration_seconds",300)
                            .put("target",selected.label).put("expires_at",java.time.Instant.ofEpochMilli(targetArrivalAt+CourierRules.WAIT_WITHOUT_ORDER_MS).toString()))
                    }
                }
            }
            "stop_wait_timer" -> {
                targetArrivalAt=0L
                dwellSecondsLeft=300
                status=if(arabic) "تم إيقاف عداد الانتظار" else "Wait timer stopped"
                HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject().put("status","stopped"))
            }
            "get_device_diagnostics" -> {
                val connectivity=context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val caps=connectivity.getNetworkCapabilities(connectivity.activeNetwork)
                val network=when {
                    caps==null -> "offline"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
                    else -> "other"
                }
                val battery=context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                val batteryPct=battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                val appInfo=context.packageManager.getPackageInfo(context.packageName,0)
                HamedBridgeClient.acknowledgeResult(commandId,true,JSONObject()
                    .put("status","success").put("app_version_name",appInfo.versionName ?: "unknown")
                    .put("app_version_code",appInfo.longVersionCode).put("network",network)
                    .put("battery_percent",batteryPct).put("gps_tracking",DriverLocation.tracking)
                    .put("bridge_connected",HamedBridgeClient.connected)
                    .put("timestamp",java.time.OffsetDateTime.now().toString()))
            }
            "draw_route", "route_preview" -> {
                val lat=payload.optDouble("latitude",payload.optDouble("lat",Double.NaN))
                val lon=payload.optDouble("longitude",payload.optDouble("lon",Double.NaN))
                if(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0 && DriverLocation.current!=null) {
                    val label=payload.optString("name",payload.optString("label",if(arabic) "وجهة من ChatGPT" else "ChatGPT destination"))
                    val destination=RestaurantCluster("chatgpt-$commandId",lat,lon,emptyList(),0.0,label,0.0,if(arabic) "وجهة خارجية" else "External destination")
                    routeRequestToken+=1;busy=false;target=destination;targetArrivalAt=0L
                    val previewOnly=true
                    val autoStartAfterPreview=action=="draw_route"
                    pendingAutoStartCommandId?.let { previousId ->
                        if(previousId!=commandId) HamedBridgeClient.acknowledgeResult(previousId,false,JSONObject()
                            .put("status","superseded").put("reason","A newer destination replaced the pending route preview"))
                    }
                    pendingAutoStartCommandId=if(autoStartAfterPreview) commandId else null
                    routePreviewActive=true
                    externalNavigationActive=false;workActive=false;orderActive=false;followMe=false
                    requestRoute(destination,force=true,previewOnly=previewOnly,autoStartAfterPreview=autoStartAfterPreview,bridgeCommandId=commandId)
                    status=if(arabic) (if(autoStartAfterPreview) "جارٍ حساب المسار وعرضه كاملاً قبل بدء الملاحة" else "جارٍ تجهيز معاينة المسار") else (if(autoStartAfterPreview) "Calculating route and showing full overview before navigation" else "Preparing route preview")
                    HamedBridgeClient.acknowledgeAccepted(commandId,if(autoStartAfterPreview) "Route accepted; full overview then automatic navigation are pending" else "Route preview calculation accepted; navigation not started")
                } else {
                    HamedBridgeClient.acknowledge(commandId,false,if(DriverLocation.current==null) "Location permission/fix required" else "Invalid destination coordinates")
                }
            }
            "fit_route" -> {
                val activeMap=map
                val activeRoute=route
                if(activeMap==null || activeRoute==null || activeRoute.coordinates.size<2) {
                    HamedBridgeClient.acknowledge(commandId,false,"Active route geometry or map is unavailable")
                } else {
                    runCatching {
                        val current=DriverLocation.current?.let { it.latitude to it.longitude }
                        val extent=RouteOverviewBoundsCalculator.calculate(activeRoute.coordinates,current)
                            ?: error("Active route geometry is invalid or incomplete")
                        val bounds=org.maplibre.android.geometry.LatLngBounds.Builder()
                            .include(LatLng(extent.south,extent.west))
                            .include(LatLng(extent.north,extent.east))
                            .build()
                        // Camera-only overview: route, destination, GPS position and navigation core remain untouched.
                        followMe=false
                        GpsBlackBox.recordNavigationEvent(context, "camera_overview", JSONObject()
                            .put("action", "fit_route").put("follow_mode", false)
                            .put("route_point_count", activeRoute.coordinates.size))
                        activeMap.animateCamera(
                            org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(bounds,72,112,72,240)
                        )
                    }.onSuccess {
                        HamedBridgeClient.acknowledge(commandId,true,"Full route overview requested; follow mode paused")
                    }.onFailure {
                        HamedBridgeClient.acknowledge(commandId,false,"Could not fit active route: ${it.message ?: "camera error"}")
                    }
                }
            }
            "zoom_in", "zoom_out" -> {
                val activeMap=map
                if(activeMap==null) {
                    HamedBridgeClient.acknowledge(commandId,false,"Map is unavailable")
                } else runCatching {
                    val currentZoom=activeMap.cameraPosition.zoom
                    val targetZoom=(currentZoom + if(action=="zoom_in") 1.0 else -1.0).coerceIn(3.0,20.5)
                    if(targetZoom==currentZoom) error("Zoom limit reached")
                    activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.zoomTo(targetZoom))
                }.onSuccess {
                    HamedBridgeClient.acknowledge(commandId,true,"Map zoom changed; route and follow state preserved")
                }.onFailure {
                    HamedBridgeClient.acknowledge(commandId,false,"Map zoom failed: ${it.message ?: "camera error"}")
                }
            }
            "recenter_map" -> {
                val loc=DriverLocation.current
                if(loc!=null) {
                    followMe=true
                    map?.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude,loc.longitude),16.0))
                    HamedBridgeClient.acknowledge(commandId,true,"Map follow mode resumed")
                } else HamedBridgeClient.acknowledge(commandId,false,"Current location unavailable")
            }
            "zoom_in", "zoom_out" -> {
                val activeMap=map
                if(activeMap==null) {
                    HamedBridgeClient.acknowledge(commandId,false,"Map is unavailable")
                } else {
                    runCatching {
                        val currentZoom=activeMap.cameraPosition.zoom
                        val targetZoom=(currentZoom + if(action=="zoom_in") 1.0 else -1.0).coerceIn(3.0,20.5)
                        if(targetZoom==currentZoom) error("Zoom limit reached")
                        activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.zoomTo(targetZoom))
                    }.onSuccess {
                        HamedBridgeClient.acknowledge(commandId,true,"Map zoom changed without modifying route or follow state")
                    }.onFailure {
                        HamedBridgeClient.acknowledge(commandId,false,it.message ?: "Map zoom failed")
                    }
                }
            }
            "show_dashboard" -> {
                showPlaces=true
                HamedBridgeClient.acknowledge(commandId,true,"Hotspot dashboard opened")
            }
            "diagnostic_self_check" -> {
                val passed=runSafeDiagnosticSelfCheck()
                HamedBridgeClient.acknowledge(commandId,passed,if(passed) "Safe local diagnostic self-check passed" else "Safe local diagnostic self-check failed")
            }
            "fuel_estimate" -> HamedBridgeClient.acknowledge(commandId,false,"Fuel economy and fuel price settings are not configured yet")
            else -> HamedBridgeClient.acknowledge(commandId,false,"Unsupported command")
        }
    })
    LaunchedEffect(bridgeToken,economyMode) {
        val token=bridgeToken
        if(token.isNullOrBlank()) {
            remoteConfig=null
            remoteConfigVerified=false
            return@LaunchedEffect
        }
        remoteConfig=withContext(Dispatchers.IO) { RemoteConfigClient.cached(context,token) }
        remoteConfigVerified=remoteConfig!=null
        while(true) {
            val fresh=withContext(Dispatchers.IO) { RemoteConfigClient.fetch(context,token) }
            if(fresh!=null) {
                remoteConfig=fresh
                remoteConfigVerified=true
            }
            kotlinx.coroutines.delay(remoteConfigPollIntervalMillis(economyMode))
        }
    }
    LaunchedEffect(remoteConfig) {
        if(remoteConfig!=null && DriverLocation.current!=null) recalculate(force=true)
    }
    LaunchedEffect(bridgeToken,economyMode) {
        val token=bridgeToken
        if(token.isNullOrBlank()) { remoteExperience=null; stagedRemoteExperience=null; remoteRuntimeExperience=null; stagedRemoteRuntimeExperience=null; remoteExperienceActive=false; return@LaunchedEffect }
        remoteExperience=withContext(Dispatchers.IO) { RemoteExperienceClient.cached(context,token) }
        stagedRemoteExperience=withContext(Dispatchers.IO) { RemoteExperienceClient.staged(context,token) }
        remoteRuntimeExperience=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.cached(context,token) }
        stagedRemoteRuntimeExperience=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.staged(context,token) }
        while(true) {
            val staged=withContext(Dispatchers.IO) { RemoteExperienceClient.fetch(context,token) }
            val runtime=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.fetch(context,token) }
            if(staged!=null) stagedRemoteExperience=staged
            if(runtime!=null) stagedRemoteRuntimeExperience=runtime
            kotlinx.coroutines.delay(remoteConfigPollIntervalMillis(economyMode))
        }
    }
    DisposableEffect(bridgeToken) {
        val token=bridgeToken
        if(!token.isNullOrBlank()) HamedBridgeClient.connect(context,token) { latestBridgeHandler(it) }
        onDispose { HamedBridgeClient.disconnect() }
    }
    LaunchedEffect(bridgeToken) {
        if(!bridgeToken.isNullOrBlank()) {
            while(true) {
                bridgeConnected=HamedBridgeClient.connected
                val loc=DriverLocation.current
                HamedBridgeClient.sendState(JSONObject()
                    .put("app","Hamed AI Delivery 2")
                    .put("connected",HamedBridgeClient.connected)
                    .put("latitude",loc?.latitude ?: JSONObject.NULL)
                    .put("longitude",loc?.longitude ?: JSONObject.NULL)
                    .put("accuracy_m",loc?.accuracy ?: JSONObject.NULL)
                    .put("speed_mps",loc?.speed ?: JSONObject.NULL)
                    .put("tracking",DriverLocation.tracking)
                    .put("working",workActive)
                    .put("navigating",externalNavigationActive || orderActive)
                    .put("destination",target?.let { JSONObject().put("label",it.label).put("latitude",it.latitude).put("longitude",it.longitude) } ?: JSONObject.NULL)
                    .put("status",status))
                kotlinx.coroutines.delay(5000L)
            }
        }
    }

    fun downloadOfflineArea() {
        val loc=DriverLocation.current ?: run { error="حدد موقعك قبل حفظ الخريطة"; return }
        val connectivity=context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps=connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        if(caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)!=true) {
            error="حفظ الخرائط متاح عبر Wi‑Fi فقط لتوفير بياناتك"
            return
        }
        if(offlineBusy) return
        offlineBusy=true;offlineProgress=0;offlineStatus="جارٍ تجهيز خريطة محيطك..."
        val bounds=org.maplibre.android.geometry.LatLngBounds.Builder()
            .include(LatLng(loc.latitude+0.012,loc.longitude+0.015))
            .include(LatLng(loc.latitude-0.012,loc.longitude-0.015))
            .build()
        val definition=OfflineTilePyramidRegionDefinition(
            if(isDarkTheme) "https://tiles.openfreemap.org/styles/dark" else "https://tiles.openfreemap.org/styles/liberty",bounds,10.0,15.0,1.0f
        )
        val metadata=JSONObject().put("name","Hamed Riyadh courier area").put("createdAt",System.currentTimeMillis()).toString().toByteArray()
        try {
            OfflineManager.getInstance(context).createOfflineRegion(definition,metadata,object:OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(region:OfflineRegion) {
                    region.setObserver(object:OfflineRegion.OfflineRegionObserver {
                        override fun onStatusChanged(status:org.maplibre.android.offline.OfflineRegionStatus) {
                            val total=status.requiredResourceCount
                            offlineProgress=if(total>0) ((status.completedResourceCount*100)/total).toInt().coerceIn(0,100) else 0
                            offlineStatus=if(status.isComplete) {
                                offlineBusy=false
                                region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                "تم حفظ خريطة محيطك للعمل دون إنترنت"
                            } else "حفظ الخريطة: $offlineProgress%"
                        }
                        override fun onError(error:org.maplibre.android.offline.OfflineRegionError) {
                            offlineBusy=false;offlineStatus="تعذر حفظ بعض موارد الخريطة"
                        }
                        override fun mapboxTileCountLimitExceeded(limit:Long) {
                            offlineBusy=false;region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                            offlineStatus="تم إيقاف التنزيل لحماية حدّ البلاطات ($limit)"
                        }
                    })
                    region.setDownloadState(OfflineRegion.STATE_ACTIVE)
                }
                override fun onError(error:String) {
                    offlineBusy=false;offlineStatus="تعذر بدء حفظ الخريطة"
                }
            })
        } catch(e:Exception) {
            offlineBusy=false;offlineStatus="تعذر حفظ الخريطة: ${e.message}"
        }
    }

    val permission= rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if(grants[Manifest.permission.ACCESS_FINE_LOCATION]==true || grants[Manifest.permission.ACCESS_COARSE_LOCATION]==true) DriverLocation.start(context)
        else { workActive=false;prefs.edit().putBoolean("work_active",false).apply(); error="يلزم إذن الموقع لبدء العمل واكتشاف أقرب التجمعات" }
    }

    LaunchedEffect(SharedIntentState.url) {
        val link=SharedIntentState.url
        if(!link.isNullOrBlank()) {
            status=if(arabic) "استلمت رابط الوجهة؛ جارٍ تحديد موقعها" else "Destination link received; resolving location"
            val point=runCatching { SharedDestinationResolver.resolve(link) }.getOrNull()
            if(point!=null) {
                val destination=RestaurantCluster("shared-"+link.hashCode().toUInt().toString(16),point.first,point.second,emptyList(),0.0,"وجهة الطلب",0.0,if(arabic) "موقع الطلب" else "Order destination")
                pendingExternalDestination=destination;externalNavigationActive=false;target=null;route=null;followMe=false;spokenInstructionIndex=-1;status=if(arabic) "تم تحديد وجهة الرابط؛ اضغط ابدأ الملاحة للانطلاق" else "Destination resolved; press Start navigation"
            } else error=if(arabic) "تعذر استخراج موقع من الرابط. جرّب مشاركة رابط موقع مباشر." else "Could not read a map location from this link."
            SharedIntentState.url=null
        }
    }
    LaunchedEffect(error) { if(error!=null) { kotlinx.coroutines.delay(3500); error=null } }
    LaunchedEffect(offlineStatus,offlineBusy) { if(offlineStatus.isNotBlank() && !offlineBusy) { kotlinx.coroutines.delay(4500); offlineStatus="" } }

    LaunchedEffect(Unit) {
        val loaded=withContext(Dispatchers.IO) { DriverDatabase.all() to DriverDatabase.allNeighborhoods() }
        places=loaded.first
        neighborhoods=loaded.second
        if(places.isEmpty()) status="تعذر تحميل قاعدة الرياض المدمجة"
        else { status="تم تحميل قاعدة الرياض: ${dbStats.totalRecords} سجل"; recalculate(force=true) }
    }
    LaunchedEffect(target?.id,workActive,orderActive,externalNavigationActive) {
        val selected=target
        if((workActive && !orderActive || externalNavigationActive) && selected!=null && route==null && !busy && DriverLocation.current!=null) requestRoute(selected)
    }
    LaunchedEffect(workActive,orderActive,autoMode,target?.id,externalNavigationActive) {
        while(workActive && !orderActive && autoMode && !externalNavigationActive && target!=null) {
            val selected=target
            if(selected!=null) {
                val now=System.currentTimeMillis()
                // Arrival starts a one-shot clock; moving away never pauses or resets it.
                if(targetArrivalAt==0L) {
                    val loc=DriverLocation.current
                    if(loc!=null) {
                        val distance=ClusterEngine.distance(loc.latitude,loc.longitude,selected.latitude,selected.longitude)
                        if(distance<=CourierRules.arrivalRadiusMeters(selected.radiusMeters)) {
                            targetArrivalAt=now;dwellSecondsLeft=300
                            status=if(arabic) "وصلت إلى التجمع؛ بدأ عداد الخمس دقائق ولن يتوقف بالمغادرة" else "Hotspot reached; timer continues while moving"
                        }
                    }
                }
                if(targetArrivalAt>0L) {
                    dwellSecondsLeft=((CourierRules.WAIT_WITHOUT_ORDER_MS-(now-targetArrivalAt)).coerceAtLeast(0L)/1000L).toInt()
                    if(CourierRules.waitExpired(targetArrivalAt,now,orderActive)) {
                        ClusterLearningStore.recordNegativeOutcome(selected.id)
                        excludedUntil=excludedUntil+(selected.id to CourierRules.exclusionUntil(now,false))
                        prefs.edit().putString("excluded_until",JSONObject(excludedUntil.mapValues { it.value.toString() }).toString()).apply()
                        target=null;route=null;targetArrivalAt=0L;dwellSecondsLeft=300
                        status=if(arabic) "انتهت خمس دقائق دون طلب؛ استُبعد التجمع 15 دقيقة ويجري اختيار التالي" else "Five minutes elapsed; hotspot excluded for 15 minutes"
                        recalculate(setOf(selected.id),force=true)
                        break
                    }
                }
            }
            kotlinx.coroutines.delay(1000)
        }
    }
    LaunchedEffect(DriverLocation.current?.latitude,DriverLocation.current?.longitude,gpsFix?.speed,route,voiceEnabled,speechReady) {
        val loc=DriverLocation.current ?: return@LaunchedEffect
        recalculate()
        route?.let { r ->
            val frame=navigationCore.update(loc.toNavigationFixV3())
            navigationFrame=frame
            val progress=routeProgressAtDistance(r.coordinates,frame.distanceAlongM)
                .copy(deviationMeters=frame.lateralErrorM,timeMillis=loc.time)
            routeProgress=progress
            routeIndex=progress.segmentIndex
            routeProgressMeters=frame.distanceAlongM.toFloat()
            routeUiDistance=frame.distanceAlongM.toFloat()

            val next=r.instructions.firstOrNull { it.atRouteIndex>=routeIndex && it.atRouteIndex>spokenInstructionIndex }
            val distanceAhead=next?.let { routeDistanceToInstruction(r,routeProgressMeters.toDouble(),it) }
            val voiceLeadMeters=maneuverVoiceLeadMeters(gpsFix?.speed ?: 0f)
            if(next!=null && distanceAhead!=null && distanceAhead<=voiceLeadMeters) {
                if(!voiceEnabled) spokenInstructionIndex=next.atRouteIndex
                else if(speechReady) {
                    val spoken=if(arabic) comicArabic(next.text) else comicEnglish(next.text)
                    val result=speechEngine?.speak(spoken,TextToSpeech.QUEUE_FLUSH,null,"maneuver-"+next.atRouteIndex)
                    if(result==TextToSpeech.SUCCESS) spokenInstructionIndex=next.atRouteIndex
                }
            }
            val now=System.currentTimeMillis()
            if(frame.phase==NavigationPhaseV3.REROUTE_REQUIRED && !busy && now-lastRerouteAt>=5000L) {
                lastRerouteAt=now
                status=if(arabic) "اكتُشف الانحراف؛ يجري إنشاء مسار جديد من موقعك الحالي" else "Off route detected; recalculating from your current location"
                GpsBlackBox.recordNavigationEvent(context, "reroute_requested", JSONObject()
                    .put("latitude",loc.latitude).put("longitude",loc.longitude)
                    .put("lateral_error_m",frame.lateralErrorM).put("distance_along_m",frame.distanceAlongM)
                    .put("phase",frame.phase.name))
                target?.let { requestRoute(it,force=true) }
            } else if(frame.phase==NavigationPhaseV3.LOCATION_UNRELIABLE) {
                status=if(arabic) "إشارة GPS ضعيفة؛ ننتظر قراءة أدق قبل تعديل المسار" else "GPS accuracy is poor; waiting for a better fix"
            }
        }
        target?.let { active -> if((workActive && !orderActive || externalNavigationActive) && route==null && !busy && DriverLocation.tracking) requestRoute(active) }
    }
    LaunchedEffect(replayPoints,replayIndex,map,mapStyleDarkMode) {
        map?.let { activeMap -> if(replayPoints.size>1) updateReplaySources(activeMap,replayPoints,replayIndex) }
    }
    DisposableEffect(map) {
        val activeMap=map
        val gestureListener=MapLibreMap.OnCameraMoveStartedListener { reason ->
            if(reason==MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) followMe=false
        }
        activeMap?.addOnCameraMoveStartedListener(gestureListener)
        onDispose { activeMap?.removeOnCameraMoveStartedListener(gestureListener) }
    }

    MaterialTheme(colorScheme=if(isDarkTheme) darkColorScheme(primary=Cyan,background=Night,surface=Deep,onPrimary=Night,onBackground=White,onSurface=White) else lightColorScheme(primary=Blue,background=Night,surface=Deep,onPrimary=Color.White,onBackground=White,onSurface=White)) {
        Box(Modifier.fillMaxSize().background(Night)) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                HeaderBar(status,dbStats,arabic)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val mapView= remember { MapView(context).apply { onCreate(Bundle()) } }
                    AndroidView(factory={ mapView },modifier=Modifier.fillMaxSize(),update={})
                    DisposableMapLifecycle(mapView)
                    LaunchedEffect(mapView) {
                        mapView.getMapAsync { m ->
                            map=m
                            mapView.post { if(mapView.height>0) m.setPadding(0,(mapView.height*0.24f).toInt(),0,0) }
                            m.setStyle(Style.Builder().fromUri(if(isDarkTheme) "https://tiles.openfreemap.org/styles/dark" else "https://tiles.openfreemap.org/styles/liberty")) { style ->
                                mapStyleDarkMode=isDarkTheme
                                addMapLayers(style)
                                val loc=DriverLocation.current
                                if(loc!=null) m.moveCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude,loc.longitude),13.2))
                                else m.moveCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(LatLng(24.7136,46.6753),11.5))
                                updateClusterSource(m,clusters,DriverLocation.current,3000.0)
                                updateUserSource(m,DriverLocation.current,DriverLocation.current?.bearing ?: 0f)
                                updateDestinationSource(m,target)
                                route?.let { updateRouteSources(m,it,predictedDisplayDistance,target,routeMotionPath) }
                            }
                        }
                    }
                    LaunchedEffect(isDarkTheme,map) {
                        val m=map
                        if(m!=null && mapStyleDarkMode!=null && mapStyleDarkMode!=isDarkTheme) {
                            val styleUri=if(isDarkTheme) "https://tiles.openfreemap.org/styles/dark" else "https://tiles.openfreemap.org/styles/liberty"
                            m.setStyle(Style.Builder().fromUri(styleUri)) { style ->
                                mapStyleDarkMode=isDarkTheme
                                addMapLayers(style)
                                updateClusterSource(m,if(orderActive || !workActive) emptyList() else clusters,DriverLocation.current,3000.0)
                                updateUserSource(m,DriverLocation.current,DriverLocation.current?.bearing ?: 0f)
                                updateDestinationSource(m,target)
                                route?.let { updateRouteSources(m,it,predictedDisplayDistance,target,routeMotionPath) }
                            }
                        }
                    }
                    LaunchedEffect(clusters,map,DriverLocation.current,orderActive,workActive) { map?.let { updateClusterSource(it,if(orderActive || !workActive) emptyList() else clusters,DriverLocation.current,3000.0) } }
                    LaunchedEffect(target,map) { map?.let { updateDestinationSource(it,target) } }
                    LaunchedEffect(route,map,routeGeometryFrame,orderActive,workActive,externalNavigationActive,routePreviewActive) { map?.let { m -> if(route!=null && (workActive || orderActive || externalNavigationActive || routePreviewActive)) updateRouteSources(m,route!!,if(routePreviewActive) 0.0 else predictedDisplayDistance,target,routeMotionPath,includeStatic=false) else clearRouteSources(m) } }
                    LaunchedEffect(route,map,target,mapStyleDarkMode,routeIndex,routeGeometryOnly,orderActive,workActive,externalNavigationActive,routePreviewActive) { map?.let { m -> if(route!=null && (workActive || orderActive || externalNavigationActive || routePreviewActive)) updateRouteSources(m,route!!,if(routePreviewActive) 0.0 else predictedDisplayDistance,target,routeMotionPath,includeProgress=false,includeStatic=!routeGeometryOnly) else clearRouteSources(m) } }

                    Column(Modifier.align(Alignment.TopEnd).padding(12.dp),verticalArrangement=Arrangement.spacedBy(9.dp),horizontalAlignment=Alignment.End) {
                        GlowButton("eco",if(arabic) (if(economyMode) "إيقاف وضع التوفير" else "وضع توفير الموارد") else (if(economyMode) "Disable economy mode" else "Economy mode")) {
                            economyMode=!economyMode
                            prefs.edit().putBoolean("economy_mode",economyMode).apply()
                            if(DriverLocation.tracking) DriverLocation.start(context)
                            status=if(arabic) (if(economyMode) "تم تفعيل توفير الطاقة؛ تحديث GPS أبطأ" else "تم إيقاف وضع التوفير؛ GPS بالدقة المعتادة") else (if(economyMode) "Economy mode enabled; lower GPS sampling rate" else "Economy mode disabled; normal GPS sampling")
                        }
                        GlowButton("⌁",if(arabic) "تشخيص الصندوق الأسود" else "Black Box diagnostics") {
                            showDiagnostics=true
                            refreshDiagnostics()
                        }
                        if(workActive && !orderActive) GlowButton("⇄",if(arabic) "تبديل التجمع" else "Switch hotspot") {
                            routeRequestToken+=1;busy=false
                            val current=target
                            if(current!=null) {
                                ClusterLearningStore.recordNegativeOutcome(current.id)
                                excludedUntil=excludedUntil+(current.id to (System.currentTimeMillis()+CourierRules.MANUAL_EXCLUSION_MS))
                                prefs.edit().putString("excluded_until",JSONObject(excludedUntil.mapValues { e -> e.value.toString() }).toString()).apply()
                            }
                            target=null;route=null;targetArrivalAt=0L
                            status=if(arabic) "تم استبعاد التجمع السابق 10 دقائق؛ جارٍ اختيار بديل" else "Previous hotspot excluded for 10 minutes; finding another"
                            recalculate(current?.let { setOf(it.id) } ?: emptySet(),force=true)
                        }
                        GlowButton("◎",if(arabic) "موقعي" else "My location") {
                            val loc=DriverLocation.current
                            if(loc!=null) {
                                // Use the same GPS/route-follow controller as normal navigation.
                                followMe=true
                            } else if(ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED) DriverLocation.start(context)
                            else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))
                        }
                        if(!orderActive) GlowButton("⌖",if(arabic) "التجمعات" else "Hotspots") { showPlaces=true }
                        GlowButton("↓",if(arabic) "حفظ المنطقة" else "Save area") { downloadOfflineArea() }
                    }
                    if(route!=null && !followMe) Column(Modifier.align(Alignment.BottomEnd).padding(end=12.dp,bottom=172.dp)) {
                        GlowButton("◎",if(arabic) "إعادة التوسيط" else "Resume navigation") {
                            if(DriverLocation.current!=null) {
                                // Re-enable the single follow controller. Avoid a competing 1.2s
                                // animateCamera call while the live GPS/heading synchronizer runs.
                                followMe=true
                            }
                        }
                    }
                    if(showReplayControls && replayPoints.size>1) Surface(
                        color=Deep.copy(alpha=.96f),shape=RoundedCornerShape(16.dp),
                        modifier=Modifier.align(Alignment.TopStart).padding(12.dp).widthIn(max=300.dp)
                    ) {
                        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Text((if(arabic) "إعادة تشغيل جلسة GPS · " else "GPS session replay · ")+replayTitle,color=Cyan,fontSize=12.sp,fontWeight=FontWeight.Bold)
                            Text("${replayIndex+1} / ${replayPoints.size}",color=White,fontSize=10.sp)
                            Slider(value=replayIndex.toFloat(),onValueChange={replayIndex=it.toInt().coerceIn(0,replayPoints.lastIndex)},
                                valueRange=0f..replayPoints.lastIndex.toFloat(),steps=(replayPoints.size-2).coerceAtLeast(0))
                            TextButton(onClick={
                                showReplayControls=false
                                replayPoints=emptyList()
                                map?.style?.getSourceAs<GeoJsonSource>("hamed-replay")?.setGeoJson("""{"type":"FeatureCollection","features":[]}""")
                                map?.style?.getSourceAs<GeoJsonSource>("hamed-replay-cursor")?.setGeoJson("""{"type":"FeatureCollection","features":[]}""")
                                followMe=true
                            }) { Text(if(arabic) "إنهاء إعادة العرض" else "Exit replay") }
                        }
                    }
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        if(offlineStatus.isNotBlank()) Surface(color=Deep.copy(alpha=.94f),shape=RoundedCornerShape(12.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Cyan.copy(alpha=.35f))) { Text(offlineStatus,color=if(offlineBusy)Cyan else Lime,fontSize=10.sp,modifier=Modifier.padding(horizontal=12.dp,vertical=8.dp)) }
                        if(pendingExternalDestination!=null) Surface(color=Deep.copy(alpha=.97f),shape=RoundedCornerShape(18.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Cyan.copy(alpha=.7f)),shadowElevation=12.dp) {
                            Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                                Text(if(arabic) "وجهة مستلمة من رابط مشاركة" else "Shared destination received",color=Cyan,fontSize=11.sp,fontWeight=FontWeight.Bold)
                                Text(if(arabic) "تم تحديد الموقع. ابدأ الملاحة لعرض المسار وتتبع الحركة." else "Location resolved. Start navigation to view the route and follow your movement.",color=White,fontSize=12.sp)
                                Button(onClick={
                                    val destination=pendingExternalDestination
                                    if(destination!=null) {
                                        pendingExternalDestination=null
                                        target=destination
                                        externalNavigationActive=true
                                        followMe=true
                                        requestRoute(destination,force=true)
                                    }
                                },modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Blue,contentColor=White),shape=RoundedCornerShape(13.dp)) {
                                    Text(if(arabic) "ابدأ الملاحة" else "Start navigation")
                                }
                            }
                        }
                        else if(routePreviewActive && route!=null && target!=null) Surface(color=Deep.copy(alpha=.97f),shape=RoundedCornerShape(18.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Cyan.copy(alpha=.7f)),shadowElevation=10.dp) {
                            Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                                Text(if(arabic) "معاينة المسار" else "Route preview",color=Cyan,fontSize=12.sp,fontWeight=FontWeight.Bold)
                                Text(target!!.label,color=White,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                                Text("${formatDistance(route!!.distanceMeters)} · ${((route!!.durationSeconds/60.0).toInt().coerceAtLeast(1))} ${if(arabic) "دقيقة تقريباً" else "min approx."}",color=Soft,fontSize=10.sp)
                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                                    Button(onClick={
                                        val pendingId=pendingAutoStartCommandId
                                        routePreviewActive=false;externalNavigationActive=true;followMe=true
                                        requestRoute(target!!,force=true,bridgeCommandId=pendingId)
                                    },modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=Blue,contentColor=White),shape=RoundedCornerShape(13.dp)) { Text(if(arabic) "ابدأ الملاحة" else "Start navigation") }
                                    OutlinedButton(onClick={
                                        pendingAutoStartCommandId?.let { pendingId ->
                                            HamedBridgeClient.acknowledgeResult(pendingId,false,JSONObject().put("status","cancelled").put("reason","User cancelled route preview"))
                                        }
                                        pendingAutoStartCommandId=null
                                        routePreviewActive=false;route=null;target=null;map?.let { clearRouteSources(it) }
                                        status=if(arabic) "تم إلغاء معاينة المسار" else "Route preview cancelled"
                                    },modifier=Modifier.weight(1f)) { Text(if(arabic) "إلغاء" else "Cancel") }
                                }
                            }
                        }
                        else if(route!=null && target!=null && (workActive || orderActive || externalNavigationActive)) RouteCard(route!!,routeIndex,animatedRouteDistance.toDouble(),target!!,arabic,targetArrivalAt>0L,dwellSecondsLeft)
                        else if(orderActive) Surface(color=Deep.copy(alpha=.92f),shape=RoundedCornerShape(13.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Lime.copy(alpha=.45f))) {
                            Text(if(arabic) "الطلب مسجل · شارك رابط العميل من هنقرستيشن" else "Order active · share the customer link from HungerStation",color=White,fontSize=10.sp,modifier=Modifier.padding(horizontal=10.dp,vertical=8.dp),maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                        else if(workActive && target!=null) TargetCard(target,clusters.size,autoMode,arabic,onNavigate={target?.let(::requestRoute)},onExclude={
                            target?.let { ClusterLearningStore.recordNegativeOutcome(it.id);excludedUntil=excludedUntil+(it.id to (CourierRules.exclusionUntil(System.currentTimeMillis(),true))); prefs.edit().putString("excluded_until",JSONObject(excludedUntil.mapValues { e -> e.value.toString() }).toString()).apply();target=null;route=null;targetArrivalAt=0L;recalculate(setOf(it.id)) }
                        })
                        else if(workActive) Surface(color=Deep.copy(alpha=.90f),shape=RoundedCornerShape(12.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Cyan.copy(alpha=.35f))) {
                            Text(if(arabic) "جارٍ البحث عن أفضل تجمع في الرياض…" else "Finding the best Riyadh hotspot…",color=Cyan,fontSize=10.sp,modifier=Modifier.padding(horizontal=10.dp,vertical=7.dp))
                        }
                    }
                }
                BottomControls(
                    tracking=DriverLocation.tracking,auto=autoMode,busy=busy,workActive=workActive,orderActive=orderActive,
                    onStartWork={
                        externalNavigationActive=false;workActive=true;orderActive=false;autoMode=true;prefs.edit().putBoolean("work_active",true).putBoolean("order_active",false).putBoolean("auto_mode",true).apply();status=if(arabic) "بدأ البحث عن أقرب تجمع مطاعم" else "Finding the nearest restaurant hotspot";
                        if(ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(context,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED) DriverLocation.start(context)
                        else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))
                    },
                    onStopWork={routeRequestToken+=1;busy=false;externalNavigationActive=false;workActive=false;orderActive=false;prefs.edit().putBoolean("work_active",false).putBoolean("order_active",false).apply();target=null;route=null;clusters=emptyList();targetArrivalAt=0L;map?.let { clearRouteSources(it) };DriverLocation.stop(context);status=if(arabic) "تم إيقاف العمل" else "Work stopped"},
                    onOrder={target?.let { ClusterLearningStore.recordPositiveOutcome(it.id) };routeRequestToken+=1;busy=false;externalNavigationActive=false;orderActive=true;prefs.edit().putBoolean("order_active",true).apply();route=null;target=null;targetArrivalAt=0L;map?.let { clearRouteSources(it) };status=if(arabic) "تم تسجيل وصول الطلب؛ البحث متوقف حتى إنهاء التوصيل" else "Order received; hotspot search paused"},
                    onDelivered={routeRequestToken+=1;busy=false;externalNavigationActive=false;orderActive=false;prefs.edit().putBoolean("order_active",false).apply();target=null;route=null;targetArrivalAt=0L;map?.let { clearRouteSources(it) };status=if(arabic) "تم إنهاء التوصيل؛ يجري البحث عن تجمع جديد" else "Delivery complete; finding the next hotspot";recalculate()},
                    onManualSwitch={
                        routeRequestToken+=1;busy=false
                        val current=target
                        if(current!=null){excludedUntil=excludedUntil+(current.id to (System.currentTimeMillis()+10*60*1000));prefs.edit().putString("excluded_until",JSONObject(excludedUntil.mapValues { e -> e.value.toString() }).toString()).apply()}
                        target=null;route=null;targetArrivalAt=0L;status=if(arabic) "تم استبعاد التجمع السابق 10 دقائق؛ جارٍ اختيار بديل" else "Previous hotspot excluded for 10 minutes; finding another";recalculate(current?.let { setOf(it.id) } ?: emptySet())
                    },
                    onAuto={autoMode=it;prefs.edit().putBoolean("auto_mode",it).apply();if(it){recalculate()}},
                    onDatabaseInfo={ status="قاعدة الرياض مثبتة: ${dbStats.totalRecords} سجل · ${dbStats.activePlaces} موقع · ${dbStats.restaurants} مطعم · ${dbStats.compactHotspots} تجمع" },
                    arabic=arabic,voiceEnabled=voiceEnabled,onLanguage={arabic=it;prefs.edit().putBoolean("arabic",it).apply();speechEngine?.language=if(it) Locale("ar","SA") else Locale.US;target?.let { dest -> lastRouteAttempt=0L;route=null;requestRoute(dest) }},onVoice={voiceEnabled=it;prefs.edit().putBoolean("voice_enabled",it).apply();if(!it) speechEngine?.stop()},
                    themeMode=themeMode,onThemeMode={ val next=when(themeMode) { "auto" -> "dark"; "dark" -> "light"; else -> "auto" };themeMode=next;prefs.edit().putString("theme_mode",next).apply() }
                )
                Text("OpenFreeMap · © OpenStreetMap contributors · Overture Maps Foundation · ODbL",color=Soft.copy(alpha=.7f),fontSize=9.sp,modifier=Modifier.fillMaxWidth().padding(bottom=4.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            }
            if(showDiagnostics) Dialog(onDismissRequest={showDiagnostics=false}) {
                Surface(shape=RoundedCornerShape(24.dp),color=Deep,modifier=Modifier.fillMaxWidth().heightIn(max=680.dp)) {
                    Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        Text(if(arabic) "الصندوق الأسود والتشخيص" else "Black Box diagnostics",color=White,fontSize=18.sp,fontWeight=FontWeight.Bold)
                        Text(
                            if(arabic) "السجلات مشفرة ومحفوظة محلياً فقط. لا يتم جمع الصوت أو الرسائل أو محتوى التطبيقات الأخرى." else "Events are encrypted and stored locally only. Audio, messages and other-app content are not collected.",
                            color=Soft,fontSize=11.sp
                        )
                        Text(
                            if(diagnosticsPaused) (if(arabic) "التسجيل متوقف مؤقتاً" else "Recording paused")
                            else (if(arabic) "التسجيل يعمل · ${diagnosticEvents.size} حدث مقروء" else "Recording active · ${diagnosticEvents.size} events read"),
                            color=if(diagnosticsPaused) Color(0xFFFFC36B) else Lime,fontSize=12.sp
                        )
                        Text(
                            (if(arabic) "حد الاحتفاظ بالسجلات: " else "Log retention limit: ")+blackBoxRetentionMb+" MB",
                            color=Soft,fontSize=10.sp
                        )
                        Slider(value=blackBoxRetentionMb.toFloat(),onValueChange={
                            blackBoxRetentionMb=it.toInt().coerceIn(1,8)
                            GpsBlackBox.setRetentionMegabytes(context,blackBoxRetentionMb)
                        },valueRange=1f..8f,steps=6)
                        val remoteWorkflows=RemoteConfigClient.workflows(remoteConfig)
                        if(remoteWorkflows.isNotEmpty()) {
                            Text(if(arabic) "إجراءات قابلة للتحديث عن بُعد" else "Remote-configured actions",color=Cyan,fontSize=11.sp,fontWeight=FontWeight.Bold)
                            remoteWorkflows.chunked(2).forEach { group ->
                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                                    group.forEach { workflow ->
                                        OutlinedButton(onClick={
                                            scope.launch {
                                                workflow.steps.forEachIndexed { index, action ->
                                                    runRemoteWorkflow(action)
                                                    if(index<workflow.steps.lastIndex) kotlinx.coroutines.delay(450L)
                                                }
                                            }
                                        },modifier=Modifier.weight(1f)) {
                                            Text(if(arabic) workflow.labelAr else workflow.labelEn,fontSize=10.sp)
                                        }
                                    }
                                    if(group.size==1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        Text(
                            (if(arabic) "أحداث تعذر حفظها: " else "Events not recorded: ")+GpsBlackBox.droppedEventCount(),
                            color=if(GpsBlackBox.droppedEventCount()>0) Color(0xFFFFC36B) else Soft,fontSize=9.sp
                        )
                        Text(
                            if(remoteConfigVerified) {
                                if(arabic) "إعدادات Render الموقعة: إصدار ${remoteConfig?.optInt("config_version",0) ?: 0}" else "Signed Render config: version ${remoteConfig?.optInt("config_version",0) ?: 0}"
                            } else {
                                if(arabic) "إعدادات Render غير متاحة؛ يعمل التطبيق بآخر إعداد محلي آمن" else "Render config unavailable; using safe local defaults"
                            },
                            color=if(remoteConfigVerified) Cyan else Soft,fontSize=10.sp
                        )
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                            Button(onClick={
                                val nextPaused=!diagnosticsPaused
                                GpsBlackBox.setPaused(context,nextPaused)
                                diagnosticsPaused=GpsBlackBox.isPaused(context)
                            },modifier=Modifier.weight(1f)) {
                                Text(if(diagnosticsPaused) (if(arabic) "استئناف التسجيل" else "Resume") else (if(arabic) "إيقاف مؤقت" else "Pause"))
                            }
                            OutlinedButton(onClick={refreshDiagnostics()},modifier=Modifier.weight(1f),enabled=!diagnosticsLoading) {
                                Text(if(diagnosticsLoading) (if(arabic) "جارٍ القراءة..." else "Loading...") else (if(arabic) "تحديث السجلات" else "Refresh"))
                            }
                        }
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick={
                                val nextPaused=!learningPaused
                                ClusterLearningStore.setPaused(nextPaused)
                                learningPaused=ClusterLearningStore.isPaused()
                            },modifier=Modifier.weight(1f)) {
                                Text(if(learningPaused) (if(arabic) "استئناف التعلم" else "Resume learning") else (if(arabic) "إيقاف التعلم" else "Pause learning"))
                            }
                            OutlinedButton(onClick={
                                ClusterLearningStore.reset()
                                learningPaused=ClusterLearningStore.isPaused()
                            },modifier=Modifier.weight(1f)) {
                                Text(if(arabic) "تصفير التعلم" else "Reset learning")
                            }
                        }
                        val latestAnomaly=diagnosticEvents.lastOrNull { it.optString("type")=="gps_anomaly" || it.optString("type")=="route_anomaly" }
                        val latestAdvice=latestAnomaly?.optJSONObject("details")?.optString("code")?.let { GpsDiagnosticAdvisor.advice(it) }
                        if(latestAdvice!=null) Surface(color=Night.copy(alpha=.65f),shape=RoundedCornerShape(12.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Cyan.copy(alpha=.35f))) {
                            Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                Text((if(arabic) "اقتراح تشخيصي · " else "Diagnostic suggestion · ")+latestAdvice.title,color=Cyan,fontSize=11.sp,fontWeight=FontWeight.Bold)
                                Text(latestAdvice.action,color=White,fontSize=10.sp)
                                Text((if(arabic) "الثقة " else "Confidence ")+String.format(Locale.US,"%.0f%%",latestAdvice.confidence*100)+(if(latestAdvice.reversible) (if(arabic) " · قابل للتراجع" else " · reversible") else ""),
                                    color=Soft,fontSize=9.sp)
                            }
                        }
                        val counts=diagnosticEvents.groupingBy { it.optString("type","unknown") }.eachCount()
                        Text(if(arabic) "ملخص الأحداث: " + counts.entries.sortedByDescending { it.value }.take(6).joinToString(" · ") { "${it.key}: ${it.value}" }
                            else "Event summary: " + counts.entries.sortedByDescending { it.value }.take(6).joinToString(" · ") { "${it.key}: ${it.value}" },
                            color=Cyan,fontSize=10.sp)
                        LazyColumn(Modifier.weight(1f,true),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            items(diagnosticEvents.takeLast(30).asReversed(),key={it.optString("session")+"-"+it.optLong("sequence")}) { event ->
                                Surface(color=Night.copy(alpha=.55f),shape=RoundedCornerShape(10.dp)) {
                                    Column(Modifier.fillMaxWidth().padding(9.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                                        Text("${event.optString("type")}  #${event.optLong("sequence")}",color=White,fontSize=11.sp,fontWeight=FontWeight.SemiBold)
                                        val details=event.optJSONObject("details")
                                        val detail=event.optString("reason").takeIf { it.isNotBlank() }
                                            ?: event.optString("precheck").takeIf { it.isNotBlank() }
                                            ?: details?.optString("detail")?.takeIf { it.isNotBlank() }
                                            ?: details?.optString("code")?.takeIf { it.isNotBlank() }
                                            ?: details?.optString("reason")?.takeIf { it.isNotBlank() }
                                            ?: details?.optString("action")?.takeIf { it.isNotBlank() }
                                            ?: details?.optString("event").orEmpty()
                                        Text(detail,color=Soft,fontSize=10.sp,maxLines=2)
                                        Text(event.optLong("event_time_ms").let { if(it>0) java.text.DateFormat.getTimeInstance().format(java.util.Date(it)) else "" },color=Soft.copy(alpha=.7f),fontSize=9.sp)
                                    }
                                }
                            }
                        }
                        Column(verticalArrangement=Arrangement.spacedBy(7.dp),modifier=Modifier.fillMaxWidth()) {
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                                Button(onClick={
                                    val points=diagnosticEvents.filter { it.optString("type")=="navigation_match" }
                                        .mapNotNull { event ->
                                            val d=event.optJSONObject("details") ?: return@mapNotNull null
                                            val lat=d.optDouble("matched_lat",Double.NaN)
                                            val lon=d.optDouble("matched_lon",Double.NaN)
                                            if(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) lat to lon else null
                                        }
                                    if(points.size>=2) {
                                        replayPoints=points;replayIndex=points.lastIndex;replayTitle=if(arabic) "الموقع المطابق للطريق" else "Road-matched positions"
                                        showReplayControls=true;showDiagnostics=false;followMe=false
                                        val bounds=org.maplibre.android.geometry.LatLngBounds.Builder().also { b -> points.forEach { b.include(LatLng(it.first,it.second)) } }.build()
                                        map?.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(bounds,64,96,64,220))
                                    }
                                },modifier=Modifier.weight(1f),enabled=diagnosticEvents.count { it.optString("type")=="navigation_match" }>=2) {
                                    Text(if(arabic) "عرض المسار المطابق" else "Replay matched")
                                }
                                OutlinedButton(onClick={
                                    val points=diagnosticEvents.filter { it.optString("type")=="gps_raw_fix" }
                                        .mapNotNull { event ->
                                            val lat=event.optDouble("latitude",Double.NaN);val lon=event.optDouble("longitude",Double.NaN)
                                            if(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) lat to lon else null
                                        }
                                    if(points.size>=2) {
                                        replayPoints=points;replayIndex=points.lastIndex;replayTitle=if(arabic) "نقاط GPS الخام" else "Raw GPS fixes"
                                        showReplayControls=true;showDiagnostics=false;followMe=false
                                        val bounds=org.maplibre.android.geometry.LatLngBounds.Builder().also { b -> points.forEach { b.include(LatLng(it.first,it.second)) } }.build()
                                        map?.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(bounds,64,96,64,220))
                                    }
                                },modifier=Modifier.weight(1f),enabled=diagnosticEvents.count { it.optString("type")=="gps_raw_fix" }>=2) {
                                    Text(if(arabic) "عرض GPS الخام" else "Replay raw GPS")
                                }
                            }
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick={
                                    val points=diagnosticEvents.filter { it.optString("type")=="gps_filtered_fix" }
                                        .mapNotNull { event ->
                                            val lat=event.optDouble("latitude",Double.NaN);val lon=event.optDouble("longitude",Double.NaN)
                                            if(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) lat to lon else null
                                        }
                                    if(points.size>=2) {
                                        replayPoints=points;replayIndex=points.lastIndex;replayTitle=if(arabic) "نقاط GPS المُفلترة" else "Filtered GPS fixes"
                                        showReplayControls=true;showDiagnostics=false;followMe=false
                                        val bounds=org.maplibre.android.geometry.LatLngBounds.Builder().also { b -> points.forEach { b.include(LatLng(it.first,it.second)) } }.build()
                                        map?.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(bounds,64,96,64,220))
                                    }
                                },modifier=Modifier.weight(1f),enabled=diagnosticEvents.count { it.optString("type")=="gps_filtered_fix" }>=2) {
                                    Text(if(arabic) "عرض GPS المُفلتر" else "Replay filtered GPS")
                                }
                            }
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick={confirmDiagnosticReset=true},modifier=Modifier.weight(1f)) {
                                    Text(if(arabic) "مسح السجلات" else "Erase logs")
                                }
                                TextButton(onClick={showDiagnostics=false},modifier=Modifier.weight(1f)) {
                                    Text(if(arabic) "إغلاق" else "Close")
                                }
                            }
                        }
                    }
                }
            }
            if(confirmDiagnosticReset) AlertDialog(
                onDismissRequest={confirmDiagnosticReset=false},
                title={Text(if(arabic) "مسح سجلات التشخيص؟" else "Erase diagnostic logs?")},
                text={Text(if(arabic) "سيتم حذف سجل الصندوق الأسود المحفوظ على هذا الهاتف نهائياً." else "This permanently deletes the local Black Box log from this phone.")},
                confirmButton={TextButton(onClick={
                    GpsBlackBox.reset(context)
                    diagnosticEvents=emptyList()
                    confirmDiagnosticReset=false
                }) { Text(if(arabic) "مسح" else "Erase") }},
                dismissButton={TextButton(onClick={confirmDiagnosticReset=false}) { Text(if(arabic) "إلغاء" else "Cancel") }}
            )
            if(remoteExperienceActive && remoteExperience!=null && remoteRuntimeExperience!=null) {
                RemoteAppRuntimeHost(
                    packageData=remoteRuntimeExperience!!,
                    onCapability={ capability,args ->
                        when(capability) {
                            "map.zoom_in" -> if(map!=null) { runRemoteWorkflow("zoom_in");true } else false
                            "map.zoom_out" -> if(map!=null) { runRemoteWorkflow("zoom_out");true } else false
                            "map.set_zoom" -> map?.let { activeMap ->
                                activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.zoomTo(args.optDouble("zoom")))
                                true
                            } ?: false
                            "map.recenter" -> DriverLocation.current?.let { fix ->
                                map?.let { activeMap ->
                                    followMe=true
                                    activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude,fix.longitude),17.4))
                                    true
                                } ?: false
                            } ?: false
                            "map.fit_route" -> if(map!=null && route!=null) { runRemoteWorkflow("fit_route");true } else false
                            "hotspots.refresh" -> if(DriverLocation.current!=null) { recalculate(force=true);true } else false
                            "hotspots.select" -> clusters.firstOrNull { it.id==args.optString("cluster_id") }?.let { selected ->
                                target=selected
                                map?.let { updateDestinationSource(it,selected) }
                                status=if(arabic) "تم اختيار التجمع من الواجهة البعيدة" else "Hotspot selected from remote screen"
                                true
                            } ?: false
                            "navigation.preview_route", "navigation.start_route" -> {
                                val selected=clusters.firstOrNull { it.id==args.optString("destination_id") }
                                if(selected==null || DriverLocation.current==null) false
                                else {
                                    requestRoute(selected,force=true,previewOnly=true,autoStartAfterPreview=capability=="navigation.start_route")
                                    true
                                }
                            }
                            "navigation.preview_selected", "navigation.start_selected" -> target?.let { selected ->
                                if(DriverLocation.current==null) false
                                else {
                                    requestRoute(selected,force=true,previewOnly=true,autoStartAfterPreview=capability=="navigation.start_selected")
                                    true
                                }
                            } ?: false
                            "dashboard.open" -> { showPlaces=true;true }
                            "wait_timer.start" -> if(workActive && autoMode && !orderActive && !externalNavigationActive && target!=null) {
                                if(targetArrivalAt==0L) { targetArrivalAt=System.currentTimeMillis();dwellSecondsLeft=300 }
                                true
                            } else false
                            "wait_timer.stop" -> { targetArrivalAt=0L;dwellSecondsLeft=300;true }
                            "experience.rollback" -> {
                                val token=bridgeToken
                                if(token.isNullOrBlank()) false else {
                                    scope.launch {
                                        val restoredRuntime=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.rollback(context,token) }
                                        val restoredExperience=withContext(Dispatchers.IO) { RemoteExperienceClient.rollback(context,token) }
                                        if(restoredRuntime!=null) remoteRuntimeExperience=restoredRuntime
                                        if(restoredExperience!=null) {
                                            remoteExperience=restoredExperience
                                            remoteExperienceActive=restoredExperience.replaceHome
                                        }
                                    }
                                    true
                                }
                            }
                            else -> false
                        }
                    },
                    mapContent={ mapProperties -> RemoteRuntimeMapSlot(gpsFix,clusters,route,isDarkTheme,mapProperties.optDouble("map_zoom",13.8)) },
                    hotspotContent={
                        LazyColumn(modifier=Modifier.fillMaxWidth().height(260.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            items(clusters.take(30)) { cluster ->
                                Surface(color=Deep,shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth()) {
                                    Text(
                                        text=(if(arabic) "تجمع " else "Cluster ")+cluster.id+" · "+cluster.count+(if(arabic) " مطاعم" else " restaurants"),
                                        modifier=Modifier.padding(10.dp),color=White,fontSize=13.sp
                                    )
                                }
                            }
                        }
                    },
                    onClose={ remoteExperienceActive=false },
                    arabic=arabic,
                    canRollback=RemoteAppRuntimeClient.hasRollback(context),
                    onRollback={
                        val token=bridgeToken
                        if(!token.isNullOrBlank()) scope.launch {
                            val restored=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.rollback(context,token) }
                            val restoredExperience=withContext(Dispatchers.IO) { RemoteExperienceClient.rollback(context,token) }
                            if(restored!=null) remoteRuntimeExperience=restored
                            if(restoredExperience!=null) {
                                remoteExperience=restoredExperience
                                remoteExperienceActive=restoredExperience.replaceHome
                            }
                        }
                    },
                    onHealthy={
                        remoteRuntimeExperience?.let { RemoteAppRuntimeClient.markHealthy(context,it.version) }
                        remoteExperience?.let { RemoteExperienceClient.markHealthy(context,it.version) }
                    }
                )
            } else if(remoteExperienceActive && remoteExperience!=null) {
                RemoteExperienceHost(
                    experience=remoteExperience!!,
                    isStaged=false,
                    canRollback=RemoteExperienceClient.hasRollback(context),
                    onActivate={},
                    onRollback={
                        val token=bridgeToken
                        if(!token.isNullOrBlank()) scope.launch {
                            val restored=withContext(Dispatchers.IO) { RemoteExperienceClient.rollback(context,token) }
                            if(restored!=null) {
                                remoteExperience=restored
                                remoteExperienceActive=restored.replaceHome
                            }
                        }
                    },
                    onHealthy={ remoteExperience?.let { RemoteExperienceClient.markHealthy(context,it.version) } },
                    onClose={ remoteExperienceActive=false },
                    onCapability={ capability -> runRemoteWorkflow(capability) }
                )
            } else if(showRemoteExperiencePreview && stagedRemoteRuntimeExperience!=null) {
                RemoteAppRuntimeHost(
                    packageData=stagedRemoteRuntimeExperience!!,
                    isStaged=true,
                    onCapability={ capability,args ->
                        when(capability) {
                            "map.zoom_in" -> if(map!=null) { runRemoteWorkflow("zoom_in");true } else false
                            "map.zoom_out" -> if(map!=null) { runRemoteWorkflow("zoom_out");true } else false
                            "map.set_zoom" -> map?.let { activeMap ->
                                activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.zoomTo(args.optDouble("zoom")))
                                true
                            } ?: false
                            "map.recenter" -> DriverLocation.current?.let { fix ->
                                map?.let { activeMap ->
                                    followMe=true
                                    activeMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude,fix.longitude),17.4))
                                    true
                                } ?: false
                            } ?: false
                            "map.fit_route" -> if(map!=null && route!=null) { runRemoteWorkflow("fit_route");true } else false
                            "hotspots.refresh" -> if(DriverLocation.current!=null) { recalculate(force=true);true } else false
                            "hotspots.select" -> clusters.firstOrNull { it.id==args.optString("cluster_id") }?.let { selected ->
                                target=selected
                                map?.let { updateDestinationSource(it,selected) }
                                status=if(arabic) "تم اختيار التجمع من الواجهة البعيدة" else "Hotspot selected from remote screen"
                                true
                            } ?: false
                            "navigation.preview_route", "navigation.start_route" -> {
                                val selected=clusters.firstOrNull { it.id==args.optString("destination_id") }
                                if(selected==null || DriverLocation.current==null) false
                                else {
                                    requestRoute(selected,force=true,previewOnly=true,autoStartAfterPreview=capability=="navigation.start_route")
                                    true
                                }
                            }
                            "navigation.preview_selected", "navigation.start_selected" -> target?.let { selected ->
                                if(DriverLocation.current==null) false
                                else {
                                    requestRoute(selected,force=true,previewOnly=true,autoStartAfterPreview=capability=="navigation.start_selected")
                                    true
                                }
                            } ?: false
                            "dashboard.open" -> { showPlaces=true;true }
                            "wait_timer.start" -> if(workActive && autoMode && !orderActive && !externalNavigationActive && target!=null) {
                                if(targetArrivalAt==0L) { targetArrivalAt=System.currentTimeMillis();dwellSecondsLeft=300 }
                                true
                            } else false
                            "wait_timer.stop" -> { targetArrivalAt=0L;dwellSecondsLeft=300;true }
                            else -> false
                        }
                    },
                    mapContent={ mapProperties -> RemoteRuntimeMapSlot(gpsFix,clusters,route,isDarkTheme,mapProperties.optDouble("map_zoom",13.8)) },
                    hotspotContent={
                        LazyColumn(modifier=Modifier.fillMaxWidth().height(260.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            items(clusters.take(30)) { cluster ->
                                Surface(color=Deep,shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth()) {
                                    Text(
                                        text=(if(arabic) "تجمع " else "Cluster ")+cluster.id+" · "+cluster.count+(if(arabic) " مطاعم" else " restaurants"),
                                        modifier=Modifier.padding(10.dp),color=White,fontSize=13.sp
                                    )
                                }
                            }
                        }
                    },
                    onClose={ showRemoteExperiencePreview=false },
                    arabic=arabic,
                    onActivate={
                        val token=bridgeToken
                        if(!token.isNullOrBlank() && stagedRemoteExperience!=null) scope.launch {
                            val runtimeActivated=withContext(Dispatchers.IO) { RemoteAppRuntimeClient.activateStaged(context,token) }
                            val experienceActivated=withContext(Dispatchers.IO) { RemoteExperienceClient.activateStaged(context,token) }
                            if(runtimeActivated!=null && experienceActivated!=null) {
                                remoteRuntimeExperience=runtimeActivated
                                remoteExperience=experienceActivated
                                stagedRemoteRuntimeExperience=null
                                stagedRemoteExperience=null
                                remoteExperienceActive=experienceActivated.replaceHome
                                showRemoteExperiencePreview=false
                            } else {
                                if(runtimeActivated!=null) withContext(Dispatchers.IO) { RemoteAppRuntimeClient.rollback(context,token) }
                                if(experienceActivated!=null) withContext(Dispatchers.IO) { RemoteExperienceClient.rollback(context,token) }
                                status=if(arabic) "فشل تفعيل الحزمة المتوافقة؛ لم يتم اعتماد التغيير" else "Compatible package activation failed; change was not committed"
                            }
                        }
                    }
                )
            } else if(showRemoteExperiencePreview && (stagedRemoteExperience ?: remoteExperience)!=null) {
                RemoteExperienceHost(
                    experience=(stagedRemoteExperience ?: remoteExperience)!!,
                    isStaged=stagedRemoteExperience!=null,
                    canRollback=false,
                    onRollback={},
                    onHealthy={},
                    onActivate={
                        val token=bridgeToken
                        if(!token.isNullOrBlank() && stagedRemoteExperience!=null) {
                            scope.launch {
                                val activated=withContext(Dispatchers.IO) { RemoteExperienceClient.activateStaged(context,token) }
                                if(activated!=null) {
                                    remoteExperience=activated
                                    stagedRemoteExperience=null
                                    showRemoteExperiencePreview=false
                                    remoteExperienceActive=activated.replaceHome
                                }
                            }
                        }
                    },
                    onClose={ showRemoteExperiencePreview=false },
                    onCapability={ capability -> runRemoteWorkflow(capability) }
                )
            } else if((stagedRemoteExperience ?: remoteExperience)!=null && !showBridgePair) {
                Surface(
                    modifier=Modifier.align(Alignment.TopStart).statusBarsPadding().padding(10.dp),
                    color=Deep.copy(alpha=0.94f), shape=RoundedCornerShape(14.dp)
                ) {
                    TextButton(onClick={ showRemoteExperiencePreview=true },modifier=Modifier.padding(horizontal=4.dp)) {
                        Text(if(arabic) (if(stagedRemoteExperience!=null) "معاينة تحديث الواجهة" else "تجربة واجهة عن بُعد") else (if(stagedRemoteExperience!=null) "Preview remote update" else "Remote experience"),color=Cyan,fontSize=12.sp)
                    }
                }
            }
            if(showBridgePair) Dialog(onDismissRequest={ if(!bridgeToken.isNullOrBlank()) showBridgePair=false }) {
                Surface(shape=RoundedCornerShape(24.dp),color=Deep,modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text(if(arabic) "ربط ChatGPT بالتطبيق" else "Connect ChatGPT to the app",color=White,fontSize=18.sp,fontWeight=FontWeight.Bold)
                        Text(if(arabic) "أدخل رمز الإقران لمرة واحدة لربط هذا الهاتف بخدمة Hamed AI Delivery 2." else "Enter the one-time pairing code to connect this phone to Hamed AI Delivery 2.",color=Soft,fontSize=12.sp)
                        OutlinedTextField(value=bridgePairCode,onValueChange={bridgePairCode=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text(if(arabic) "رمز الإقران" else "Pairing code")})
                        if(bridgePairError!=null) Text(bridgePairError!!,color=Color(0xFFFF8A8A),fontSize=11.sp)
                        Button(onClick={
                            if(bridgePairCode.isNotBlank() && !bridgePairBusy) {
                                bridgePairBusy=true;bridgePairError=null
                                scope.launch {
                                    try {
                                        val token=withContext(Dispatchers.IO) { HamedBridgeClient.pair(bridgePairCode) }
                                        prefs.edit().putString("chatgpt_bridge_token",token).apply()
                                        bridgeToken=token;showBridgePair=false;bridgePairCode=""
                                    } catch(e:Exception) {
                                        bridgePairError=if(arabic) "تعذر الإقران. تحقق من الرمز واتصال الإنترنت." else "Pairing failed. Check the code and internet connection."
                                    } finally { bridgePairBusy=false }
                                }
                            }
                        },enabled=!bridgePairBusy && bridgePairCode.isNotBlank(),modifier=Modifier.fillMaxWidth()) {
                            Text(if(bridgePairBusy) (if(arabic) "جارٍ الربط..." else "Pairing...") else (if(arabic) "إقران الهاتف" else "Pair phone"))
                        }
                        TextButton(onClick={showBridgePair=false},modifier=Modifier.align(Alignment.End)) { Text(if(arabic) "لاحقاً" else "Later") }
                    }
                }
            }
            if(error!=null) Surface(color=Color(0xFF7D243B),shape=RoundedCornerShape(14.dp),modifier=Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp)) { Text(error!!,color=White,fontSize=11.sp,modifier=Modifier.padding(12.dp)) }
            AnimatedVisibility(visible=showPlaces,modifier=Modifier.fillMaxSize()) {
                Dialog(onDismissRequest={showPlaces=false}) {
                    Surface(shape=RoundedCornerShape(26.dp),color=Deep,modifier=Modifier.fillMaxWidth().heightIn(max=650.dp)) {
                        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            Text(if(arabic) "اختيار تجمع يدوي" else "Choose a hotspot",fontSize=20.sp,fontWeight=FontWeight.Bold,color=White)
                            OutlinedTextField(value=search,onValueChange={search=it},modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text(if(arabic) "فلترة التجمعات المعروضة (اختياري)" else "Filter listed hotspots (optional)")})
                            Text(if(arabic) "${clusters.size} تجمع مطاعم معتمد · ${dbStats.restaurants} مطعم من قاعدة الرياض" else "${clusters.size} mapped hotspots · ${dbStats.restaurants} Riyadh restaurants",color=Cyan,fontSize=12.sp)
                            LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                items(clusters.filter { search.isBlank() || it.places.any { p -> p.name.contains(search,true) } || it.label.contains(search,true) || it.neighborhood.contains(search,true) },key={it.id}) { c ->
                                    ClusterRow(c,DriverLocation.current?.let { ClusterEngine.distance(it.latitude,it.longitude,c.latitude,c.longitude) } ?: 0.0,arabic,onClick={
                                        ClusterLearningStore.recordSelection(c.id)
                                        target=c;targetArrivalAt=0L;showPlaces=false
                                        map?.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(LatLng(c.latitude,c.longitude),15.0))
                                        if(DriverLocation.current!=null) requestRoute(c)
                                    },onExclude={
                                        excludedUntil=excludedUntil+(c.id to CourierRules.exclusionUntil(System.currentTimeMillis(),true));prefs.edit().putString("excluded_until",JSONObject(excludedUntil.mapValues { e -> e.value.toString() }).toString()).apply();recalculate(setOf(c.id))
                                    })
                                }
                            }
                            TextButton(onClick={showPlaces=false},modifier=Modifier.align(Alignment.End)){Text("إغلاق")}
                        }
                    }
                }
            }
        }
    }

}
private fun Location.toNavigationFixV3()=LocationFixV3(
    point=GeoPointV3(latitude,longitude),
    accuracyM=accuracy.toDouble().coerceAtLeast(0.0),
    speedMps=speed.toDouble().coerceAtLeast(0.0),
    bearingDeg=if(hasBearing()) bearing.toDouble() else null,
    elapsedMs=SystemClock.elapsedRealtime()
)

private fun comicArabic(instruction:String):String {
    val prefix=when {
        instruction.contains("يسار") -> "يا وحش، يسار بهدوء لا تفاجئ الرصيف. "
        instruction.contains("يمين") -> "يمين يا بطل، خل المقود يتنفس. "
        instruction.contains("دوار") -> "دوار قدامك، ادخله بالعقل مو بالحماس. "
        instruction.contains("وصلت") -> "وصلنا يا أسطورة، انزل من السيارة قبل لا تطلب منا نوصلك. "
        else -> "يا كابتن، ركّز معي ولا تخلينا نضيع. "
    }
    return prefix+instruction
}
private fun comicEnglish(instruction:String):String {
    val prefix=when {
        instruction.contains("left",true) -> "Easy tiger, take the left. The curb is not your enemy. "
        instruction.contains("right",true) -> "Right turn, captain. Smooth moves, not action-movie moves. "
        instruction.contains("roundabout",true) -> "Roundabout ahead. Keep it cool, not a merry-go-round. "
        instruction.contains("arrived",true) -> "You made it, legend. Park first, celebrate second. "
        else -> "Eyes on the road, champ. Your phone is not driving. "
    }
    return prefix+instruction
}

@Composable private fun DisposableMapLifecycle(view:MapView) {
    DisposableEffect(view) {
        view.onStart();view.onResume()
        onDispose { view.onPause();view.onStop();view.onDestroy() }
    }
}

@Composable private fun HeaderBar(status:String,stats:RiyadhDatabaseStats,arabic:Boolean) {
    Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Night,Deep,Color(0xFF063C82)))).padding(horizontal=17.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
        Column {
            Text("HAMED",color=Cyan,fontSize=10.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=3.sp)
            Text("AI DELIVERY",color=White,fontSize=20.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
        }
        Column(horizontalAlignment=Alignment.End) {
            Text(if(arabic) "مركز توجيه المندوب" else "Courier navigation",color=White,fontSize=13.sp,fontWeight=FontWeight.Bold)
            Text(status,color=Soft,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(if(arabic) "${stats.totalRecords} سجل · ${stats.restaurants} مطعم · ${stats.compactHotspots} تجمع" else "${stats.totalRecords} records · ${stats.restaurants} restaurants · ${stats.compactHotspots} hotspots",color=Cyan,fontSize=9.sp)
        }
    }
}

@Composable private fun GlowButton(symbol:String,label:String,onClick:()->Unit) {
    Surface(onClick=onClick,shape=RoundedCornerShape(15.dp),color=Deep.copy(alpha=.94f),border=androidx.compose.foundation.BorderStroke(1.dp,Cyan.copy(alpha=.55f)),shadowElevation=9.dp) {
        Row(Modifier.padding(horizontal=13.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(symbol,color=Cyan,fontSize=19.sp,fontWeight=FontWeight.Bold);Text(label,color=White,fontSize=11.sp,fontWeight=FontWeight.Bold)
        }
    }
}

@Composable private fun TargetCard(target:RestaurantCluster?,count:Int,auto:Boolean,arabic:Boolean,onNavigate:()->Unit,onExclude:()->Unit) {
    Surface(color=Deep.copy(alpha=.96f),shape=RoundedCornerShape(22.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Blue.copy(alpha=.65f)),shadowElevation=14.dp) {
        Column(Modifier.fillMaxWidth().padding(9.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()) {
                Text(if(arabic) { if(auto) "الوجهة الذكية المقترحة" else "اختيارك اليدوي" } else { if(auto) "Smart suggested hotspot" else "Manual selection" },color=Cyan,fontSize=11.sp,fontWeight=FontWeight.Bold)
                Text(if(auto)"AUTO" else "MANUAL",color=Lime,fontSize=9.sp,fontWeight=FontWeight.Black)
            }
            if(target==null) {
                Text(if(arabic) "ابدأ تحديد موقعك لاكتشاف أقرب تجمع مطاعم" else "Enable location to find the nearest restaurant hotspot",color=White,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                Text(if(arabic) "سيتم ترتيب التجمعات بحسب الكثافة والمسافة، وليس المسافة وحدها." else "Hotspots are ranked by both restaurant density and distance.",color=Soft,fontSize=10.sp)
            } else {
                Text(target.label,color=White,fontSize=14.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(if(arabic) "${target.count} مطعم · نطاق ${formatDistance(target.radiusMeters)} · ${count} تجمع متاح" else "${target.count} restaurants · ${formatDistance(target.radiusMeters)} radius · ${count} available",color=Soft,fontSize=9.sp)
                Text(
                    if(arabic) "وصول تقديري ${formatDuration(target.estimatedDriveMinutes*60.0)} · تقدير من المسافة وليس حركة المرور المباشرة"
                    else "Estimated arrival ${formatDuration(target.estimatedDriveMinutes*60.0)} · distance-based, not live traffic",
                    color=Soft.copy(alpha=.9f),fontSize=9.sp
                )
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick=onNavigate,modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=Blue,contentColor=White),shape=RoundedCornerShape(13.dp)){Text(if(arabic) "ابدأ التوجيه" else "Start navigation")}
                    OutlinedButton(onClick=onExclude,shape=RoundedCornerShape(13.dp),colors=ButtonDefaults.outlinedButtonColors(contentColor=Cyan)){Text(if(arabic) "استبعاد" else "Exclude")}
                }
            }
        }
    }
}

@Composable private fun RouteCard(route:RoutePlan,index:Int,progressMeters:Double,target:RestaurantCluster,arabic:Boolean,waiting:Boolean,waitSeconds:Int) {
    val remaining=remainingRouteMeters(route,progressMeters)
    val total=route.distanceMeters.coerceAtLeast(1.0)
    val progress=animateFloatAsState((1.0-remaining/total).toFloat().coerceIn(0f,1f),label="route-progress")
    val etaSeconds=route.durationSeconds*(remaining/total)
    Surface(
        color=Deep.copy(alpha=.96f),
        shape=RoundedCornerShape(15.dp),
        border=androidx.compose.foundation.BorderStroke(1.dp,Cyan.copy(alpha=.55f)),
        shadowElevation=7.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Column {
                    Text(if(arabic) "المسار" else "ROUTE",color=Soft,fontSize=9.sp,fontWeight=FontWeight.Bold)
                    Text(formatDistance(total),color=White,fontSize=12.sp,fontWeight=FontWeight.Bold)
                }
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(if(arabic) "المتبقي" else "LEFT",color=Soft,fontSize=9.sp,fontWeight=FontWeight.Bold)
                    Text(formatDistance(remaining),color=Cyan,fontSize=12.sp,fontWeight=FontWeight.Bold)
                }
                Column(horizontalAlignment=Alignment.End) {
                    Text(if(arabic) "الوقت" else "ETA",color=Soft,fontSize=9.sp,fontWeight=FontWeight.Bold)
                    Text(formatDuration(etaSeconds),color=Lime,fontSize=12.sp,fontWeight=FontWeight.Bold)
                }
            }
            LinearProgressIndicator(
                progress=progress.value,
                modifier=Modifier.fillMaxWidth().height(5.dp),
                color=Cyan,
                trackColor=White.copy(alpha=.14f)
            )
            route.alternatives.take(2).forEachIndexed { alternativeIndex, alternative ->
                val deltaMinutes=((alternative.durationSeconds-route.durationSeconds)/60.0).roundToInt()
                val label=when {
                    deltaMinutes<0 -> if(arabic) "أسرع بـ ${-deltaMinutes} د" else "${-deltaMinutes} min faster"
                    deltaMinutes>0 -> if(arabic) "أبطأ بـ $deltaMinutes د" else "$deltaMinutes min slower"
                    else -> if(arabic) "وقت مشابه" else "Similar time"
                }
                Text((if(arabic) "مسار بديل ${alternativeIndex+1}: " else "Alternative ${alternativeIndex+1}: ")+label,
                    color=Soft.copy(alpha=.92f),fontSize=9.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            val next=route.instructions.firstOrNull { it.atRouteIndex>=index }
            if(next!=null) Text(
                (if(arabic) "التالي: " else "Next: ")+next.text,
                color=White,fontSize=10.sp,fontWeight=FontWeight.Medium,
                maxLines=1,overflow=TextOverflow.Ellipsis
            )
            if(waiting) Text(
                (if(arabic) "انتظار التجمع " else "Hotspot wait ")+String.format(Locale.US,"%02d:%02d",waitSeconds/60,waitSeconds%60),
                color=Lime,fontSize=10.sp,fontWeight=FontWeight.Bold
            )
        }
    }
}

@Composable private fun BottomControls(
    tracking:Boolean,auto:Boolean,busy:Boolean,workActive:Boolean,orderActive:Boolean,
    onStartWork:()->Unit,onStopWork:()->Unit,onOrder:()->Unit,onDelivered:()->Unit,
    onManualSwitch:()->Unit,onAuto:(Boolean)->Unit,onDatabaseInfo:()->Unit,
    arabic:Boolean,voiceEnabled:Boolean,onLanguage:(Boolean)->Unit,onVoice:(Boolean)->Unit,
    themeMode:String,onThemeMode:()->Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(Night).padding(horizontal=8.dp,vertical=5.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Button(
                onClick=if(workActive) onStopWork else onStartWork,
                modifier=Modifier.weight(1.1f),
                colors=ButtonDefaults.buttonColors(containerColor=if(workActive) Color(0xFFFF647C) else Lime,contentColor=Night),
                shape=RoundedCornerShape(11.dp),
                contentPadding=PaddingValues(horizontal=2.dp,vertical=7.dp)
            ) {
                Text(if(arabic) { if(workActive) "إيقاف العمل" else "بدء العمل" } else { if(workActive) "Stop work" else "Start work" },fontSize=10.sp,fontWeight=FontWeight.Bold,maxLines=1)
            }
            Button(
                onClick=onOrder,enabled=workActive && !orderActive,
                modifier=Modifier.weight(1f),
                colors=ButtonDefaults.buttonColors(containerColor=Blue,contentColor=White,disabledContainerColor=Deep),
                shape=RoundedCornerShape(11.dp),
                contentPadding=PaddingValues(horizontal=2.dp,vertical=7.dp)
            ) {
                Text(if(arabic) { if(orderActive) "تم تسجيل الطلب" else "وصلني طلب" } else { if(orderActive) "Order received" else "Got an order" },fontSize=10.sp,maxLines=1)
            }
            Button(
                onClick=onDelivered,enabled=orderActive,
                modifier=Modifier.weight(1f),
                colors=ButtonDefaults.buttonColors(containerColor=Lime,contentColor=Night,disabledContainerColor=Deep),
                shape=RoundedCornerShape(11.dp),
                contentPadding=PaddingValues(horizontal=2.dp,vertical=7.dp)
            ) {
                Text(if(arabic) "تم التوصيل" else "Delivered",fontSize=10.sp,maxLines=1)
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick={expanded=!expanded},contentPadding=PaddingValues(horizontal=5.dp,vertical=0.dp)) {
                Text(if(arabic) { if(expanded) "إخفاء الخيارات" else "خيارات إضافية" } else { if(expanded) "Hide options" else "More options" },color=Soft,fontSize=10.sp)
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(if(arabic) "الصوت" else "Voice",color=Soft,fontSize=10.sp)
                Switch(checked=voiceEnabled,onCheckedChange=onVoice,modifier=Modifier.height(28.dp).width(42.dp))
            }
            OutlinedButton(onClick={onLanguage(!arabic)},shape=RoundedCornerShape(9.dp),contentPadding=PaddingValues(horizontal=10.dp,vertical=3.dp)) {
                Text(if(arabic) "English" else "العربية",color=Cyan,fontSize=10.sp)
            }
        }
        AnimatedVisibility(visible=expanded) {
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
                    OutlinedButton(onClick=onManualSwitch,enabled=workActive && !orderActive && !busy,modifier=Modifier.weight(1.1f),shape=RoundedCornerShape(9.dp),contentPadding=PaddingValues(horizontal=3.dp,vertical=4.dp)) {
                        Text(if(arabic) "تبديل التجمع" else "Switch hotspot",fontSize=9.sp,maxLines=1)
                    }
                    Surface(color=Deep,shape=RoundedCornerShape(9.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Blue.copy(alpha=.45f))) {
                        Row(Modifier.padding(horizontal=5.dp,vertical=1.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(if(arabic) "تلقائي" else "Auto",fontSize=9.sp,color=White)
                            Switch(checked=auto,onCheckedChange=onAuto,modifier=Modifier.height(26.dp).width(40.dp))
                        }
                    }
                    OutlinedButton(onClick=onDatabaseInfo,modifier=Modifier.weight(1f),shape=RoundedCornerShape(9.dp),contentPadding=PaddingValues(horizontal=3.dp,vertical=4.dp)) {
                        Text(if(arabic) "قاعدة الرياض" else "Riyadh DB",fontSize=9.sp,maxLines=1)
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) {
                    OutlinedButton(onClick=onThemeMode,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(9.dp),contentPadding=PaddingValues(horizontal=8.dp,vertical=5.dp)) {
                        Text(
                            if(arabic) "المظهر: "+when(themeMode) { "dark" -> "ليلي"; "light" -> "نهاري"; else -> "تلقائي" }
                            else "Theme: "+when(themeMode) { "dark" -> "Dark"; "light" -> "Light"; else -> "Automatic" },
                            color=Cyan,fontSize=10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable private fun ClusterRow(c:RestaurantCluster,distance:Double,arabic:Boolean,onClick:()->Unit,onExclude:()->Unit) {
    Surface(color=Night,shape=RoundedCornerShape(14.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Blue.copy(alpha=.35f))) {
        Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.label,color=White,fontWeight=FontWeight.Bold,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text("${c.count} مطعم · ${formatDistance(distance)} من موقعك · نطاق ${formatDistance(c.radiusMeters)}",color=Soft,fontSize=10.sp)
                val cuisines=c.places.map { it.cuisine }.filter { it.isNotBlank() }.distinct().take(2).joinToString(" · ")
                if(cuisines.isNotBlank()) Text(cuisines,color=Cyan.copy(alpha=.8f),fontSize=9.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            TextButton(onClick=onClick){Text(if(arabic) "اختر" else "Select",color=Cyan)}
            TextButton(onClick=onExclude){Text(if(arabic) "استبعاد" else "Exclude",color=Soft,fontSize=10.sp)}
        }
    }
}

private fun createDestinationPinBitmap():Bitmap {
    val bitmap=Bitmap.createBitmap(96,128,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    val pin=Path().apply {
        moveTo(48f,124f)
        cubicTo(39f,108f,12f,78f,12f,48f)
        cubicTo(12f,27f,28f,10f,48f,10f)
        cubicTo(68f,10f,84f,27f,84f,48f)
        cubicTo(84f,78f,57f,108f,48f,124f)
        close()
    }
    val glow=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.argb(90,255,55,85);setShadowLayer(12f,0f,3f,android.graphics.Color.RED) }
    canvas.drawPath(pin,glow)
    canvas.drawPath(pin,Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.WHITE;style=Paint.Style.STROKE;strokeWidth=8f })
    canvas.drawPath(pin,Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.rgb(255,55,85) })
    canvas.drawCircle(48f,48f,16f,Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.WHITE })
    canvas.drawCircle(48f,48f,8f,Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.rgb(6,16,43) })
    return bitmap
}

private fun createDriverArrowBitmap():Bitmap {
    val bitmap=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    val glow=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color=android.graphics.Color.argb(105,24,230,255)
        setShadowLayer(16f,0f,0f,android.graphics.Color.CYAN)
    }
    canvas.drawCircle(48f,48f,40f,glow)
    val arrow=Path().apply {
        moveTo(48f,7f)
        lineTo(79f,82f)
        lineTo(48f,65f)
        lineTo(17f,82f)
        close()
    }
    val outline=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color=android.graphics.Color.WHITE
        style=Paint.Style.STROKE
        strokeWidth=5f
        strokeJoin=Paint.Join.ROUND
    }
    canvas.drawPath(arrow,outline)
    canvas.drawPath(arrow,Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.rgb(8,123,255) })
    canvas.drawCircle(48f,48f,5f,Paint(Paint.ANTI_ALIAS_FLAG).apply { color=android.graphics.Color.CYAN })
    return bitmap
}

private fun addMapLayers(style:Style) {
    val empty="""{"type":"FeatureCollection","features":[]}"""
    style.addImage("hamed-driver-arrow",createDriverArrowBitmap())
    style.addImage("hamed-destination-pin",createDestinationPinBitmap())
    style.addSource(GeoJsonSource("hamed-user",empty))
    style.addSource(GeoJsonSource("hamed-destination",empty))
    style.addSource(GeoJsonSource("hamed-clusters",empty))
    style.addSource(GeoJsonSource("hamed-done",empty))
    style.addSource(GeoJsonSource("hamed-left",empty))
    style.addSource(GeoJsonSource("hamed-alternatives",empty))
    style.addSource(GeoJsonSource("hamed-destination-approach",empty))
    style.addSource(GeoJsonSource("hamed-maneuvers",empty))
    style.addSource(GeoJsonSource("hamed-replay",empty))
    style.addSource(GeoJsonSource("hamed-replay-cursor",empty))
    style.addLayer(CircleLayer("hamed-cluster-glow","hamed-clusters").withProperties(circleRadius(17f),circleColor("#18E6FF"),circleOpacity(.22f)))
    style.addLayer(CircleLayer("hamed-cluster-dot","hamed-clusters").withProperties(circleRadius(7f),circleColor("#087BFF"),circleStrokeColor("#FFFFFF"),circleStrokeWidth(2f)))
    style.addLayer(LineLayer("hamed-route-alternatives","hamed-alternatives").withProperties(lineColor("#AAB8CF"),lineWidth(4f),lineCap("round"),lineJoin("round"),org.maplibre.android.style.layers.PropertyFactory.lineOpacity(0.38f)))
    style.addLayer(LineLayer("hamed-route-left","hamed-left").withProperties(lineColor("#087BFF"),lineWidth(6f),lineCap("round"),lineJoin("round")))
    style.addLayer(LineLayer("hamed-destination-approach","hamed-destination-approach").withProperties(lineColor("#FF3755"),lineWidth(3.5f),lineCap("round"),lineJoin("round")))
    style.addLayer(SymbolLayer("hamed-maneuver-arrows","hamed-maneuvers").withProperties(iconImage("hamed-driver-arrow"),iconSize(0.30f),iconRotate(Expression.get("bearing")),iconRotationAlignment("map"),iconAllowOverlap(true),iconIgnorePlacement(true)))
    style.addLayer(LineLayer("hamed-route-done","hamed-done").withProperties(lineColor("#18E6FF"),lineWidth(6f),lineCap("round"),lineJoin("round")))
    style.addLayer(LineLayer("hamed-replay-line","hamed-replay").withProperties(lineColor("#FFB547"),lineWidth(5f),lineCap("round"),lineJoin("round")))
    style.addLayer(CircleLayer("hamed-replay-cursor-dot","hamed-replay-cursor").withProperties(circleRadius(8f),circleColor("#FF3755"),circleStrokeColor("#FFFFFF"),circleStrokeWidth(2f)))
    style.addLayer(CircleLayer("hamed-user-halo","hamed-user").withProperties(circleRadius(15f),circleColor("#18E6FF"),circleOpacity(.22f)))
    style.addLayer(SymbolLayer("hamed-user-arrow","hamed-user").withProperties(
        iconImage("hamed-driver-arrow"),iconSize(0.62f),
        iconRotate(Expression.get("bearing")),iconRotationAlignment("map"),
        iconAllowOverlap(true),iconIgnorePlacement(true)
    ))
    style.addLayer(SymbolLayer("hamed-destination-marker","hamed-destination").withProperties(
        iconImage("hamed-destination-pin"),iconSize(0.78f),iconAnchor("bottom"),
        iconAllowOverlap(true),iconIgnorePlacement(true)
    ))
}


private fun updateReplaySources(map:MapLibreMap,points:List<Pair<Double,Double>>,cursorIndex:Int) {
    val safe=points.filter { it.first.isFinite() && it.second.isFinite() && it.first in -90.0..90.0 && it.second in -180.0..180.0 }
    val features=JSONArray()
    if(safe.size>=2) {
        val coordinates=JSONArray()
        safe.forEach { coordinates.put(JSONArray().put(it.second).put(it.first)) }
        features.put(JSONObject().put("type","Feature")
            .put("geometry",JSONObject().put("type","LineString").put("coordinates",coordinates))
            .put("properties",JSONObject()))
    }
    map.style?.getSourceAs<GeoJsonSource>("hamed-replay")?.setGeoJson(
        JSONObject().put("type","FeatureCollection").put("features",features).toString())
    val cursor=safe.getOrNull(cursorIndex.coerceIn(0,(safe.size-1).coerceAtLeast(0)))
    val cursorFeatures=JSONArray()
    if(cursor!=null) cursorFeatures.put(JSONObject().put("type","Feature")
        .put("geometry",JSONObject().put("type","Point").put("coordinates",JSONArray().put(cursor.second).put(cursor.first)))
        .put("properties",JSONObject()))
    map.style?.getSourceAs<GeoJsonSource>("hamed-replay-cursor")?.setGeoJson(
        JSONObject().put("type","FeatureCollection").put("features",cursorFeatures).toString())
}

private fun updateClusterSource(map:MapLibreMap,clusters:List<RestaurantCluster>,location:Location?,radiusMeters:Double=3000.0) {
    val features=JSONArray()
    if(location!=null) clusters.asSequence()
        .filter { ClusterEngine.distance(location.latitude,location.longitude,it.latitude,it.longitude)<=radiusMeters }
        .forEach { c ->
            val f=JSONObject().put("type","Feature").put("geometry",JSONObject().put("type","Point").put("coordinates",JSONArray().put(c.longitude).put(c.latitude)))
                .put("properties",JSONObject().put("id",c.id).put("count",c.count))
            features.put(f)
        }
    map.style?.getSourceAs<GeoJsonSource>("hamed-clusters")?.setGeoJson(JSONObject().put("type","FeatureCollection").put("features",features).toString())
}

private fun updateUserSource(map:MapLibreMap,location:Location?,heading:Float=0f) {
    val features=JSONArray()
    if(location!=null) features.put(JSONObject().put("type","Feature")
        .put("geometry",JSONObject().put("type","Point").put("coordinates",JSONArray().put(location.longitude).put(location.latitude)))
        .put("properties",JSONObject().put("bearing",heading)))
    map.style?.getSourceAs<GeoJsonSource>("hamed-user")?.setGeoJson(JSONObject().put("type","FeatureCollection").put("features",features).toString())
}

private fun updateUserSourceFrame(map:MapLibreMap,latitude:Double,longitude:Double,heading:Float) {
    val feature=JSONObject().put("type","Feature")
        .put("geometry",JSONObject().put("type","Point").put("coordinates",JSONArray().put(longitude).put(latitude)))
        .put("properties",JSONObject().put("bearing",heading))
    val collection=JSONObject().put("type","FeatureCollection").put("features",JSONArray().put(feature))
    map.style?.getSourceAs<GeoJsonSource>("hamed-user")?.setGeoJson(collection.toString())
}

private fun updateDestinationSource(map:MapLibreMap,destination:RestaurantCluster?) {
    val features=JSONArray()
    if(destination!=null) features.put(JSONObject().put("type","Feature")
        .put("geometry",JSONObject().put("type","Point").put("coordinates",JSONArray().put(destination.longitude).put(destination.latitude)))
        .put("properties",JSONObject().put("id",destination.id)))
    map.style?.getSourceAs<GeoJsonSource>("hamed-destination")?.setGeoJson(JSONObject().put("type","FeatureCollection").put("features",features).toString())
}

private fun clearRouteSources(map:MapLibreMap) {
    val empty="""{"type":"FeatureCollection","features":[]}"""
    map.style?.getSourceAs<GeoJsonSource>("hamed-done")?.setGeoJson(empty)
    map.style?.getSourceAs<GeoJsonSource>("hamed-left")?.setGeoJson(empty)
    map.style?.getSourceAs<GeoJsonSource>("hamed-alternatives")?.setGeoJson(empty)
    map.style?.getSourceAs<GeoJsonSource>("hamed-destination-approach")?.setGeoJson(empty)
    map.style?.getSourceAs<GeoJsonSource>("hamed-maneuvers")?.setGeoJson(empty)
}

private fun updateRouteSources(
    map:MapLibreMap,
    route:RoutePlan,
    progressMeters:Double,
    destination:RestaurantCluster?=null,
    motionPath:RouteMotionPath?=null,
    includeProgress:Boolean=true,
    includeStatic:Boolean=true
) {
    val points=route.coordinates
    if(points.size<2) { clearRouteSources(map);return }
    if(includeProgress) {
        val (done,left)=motionPath?.splitAtDistance(progressMeters) ?: splitRouteGeometryAtDistance(points,progressMeters)
        fun lineCollection(items:List<Pair<Double,Double>>):String {
            if(items.size<2) return """{"type":"FeatureCollection","features":[]}"""
            val coords=JSONArray();items.forEach{coords.put(JSONArray().put(it.second).put(it.first))}
            val feature=JSONObject().put("type","Feature").put("geometry",JSONObject().put("type","LineString").put("coordinates",coords)).put("properties",JSONObject())
            return JSONObject().put("type","FeatureCollection").put("features",JSONArray().put(feature)).toString()
        }
        map.style?.getSourceAs<GeoJsonSource>("hamed-done")?.setGeoJson(lineCollection(done))
        map.style?.getSourceAs<GeoJsonSource>("hamed-left")?.setGeoJson(lineCollection(left))
    }
    if(!includeStatic) return
    fun feature(items:List<Pair<Double,Double>>):JSONObject? {
        if(items.size<2) return null
        val coords=JSONArray();items.forEach{coords.put(JSONArray().put(it.second).put(it.first))}
        return JSONObject().put("type","Feature").put("geometry",JSONObject().put("type","LineString").put("coordinates",coords)).put("properties",JSONObject())
    }
    val alternativeFeatures=JSONArray()
    route.alternatives.forEach { alternative -> feature(alternative.coordinates)?.let(alternativeFeatures::put) }
    val alternatives=JSONObject().put("type","FeatureCollection").put("features",alternativeFeatures)
    map.style?.getSourceAs<GeoJsonSource>("hamed-alternatives")?.setGeoJson(alternatives.toString())
    val connector=destination?.let { buildDestinationApproachConnector(points.last(),it.latitude to it.longitude) }
    val connectorJson=JSONObject().put("type","FeatureCollection").put("features",JSONArray().apply { connector?.let { feature(it)?.let(::put) } })
    map.style?.getSourceAs<GeoJsonSource>("hamed-destination-approach")?.setGeoJson(connectorJson.toString())
    val maneuverFeatures=JSONArray()
    upcomingRouteManeuvers(route,progressMeters).forEach { maneuver ->
        val index=maneuver.atRouteIndex.coerceIn(0,points.lastIndex);val point=points[index]
        maneuverFeatures.put(JSONObject().put("type","Feature").put("geometry",JSONObject().put("type","Point").put("coordinates",JSONArray().put(point.second).put(point.first))).put("properties",JSONObject().put("bearing",routeBearing(points,index))))
    }
    map.style?.getSourceAs<GeoJsonSource>("hamed-maneuvers")?.setGeoJson(JSONObject().put("type","FeatureCollection").put("features",maneuverFeatures).toString())
}


@Composable
private fun RemoteRuntimeMapSlot(
    location: Location?,
    clusters: List<RestaurantCluster>,
    route: RoutePlan?,
    dark: Boolean,
    zoom: Double
) {
    val context=LocalContext.current
    val mapView=remember { MapView(context).apply { onCreate(Bundle()) } }
    AndroidView(factory={ mapView },modifier=Modifier.fillMaxSize(),update={})
    DisposableMapLifecycle(mapView)
    LaunchedEffect(mapView,dark,location?.latitude,location?.longitude,clusters,route,zoom) {
        mapView.getMapAsync { remoteMap ->
            remoteMap.setStyle(
                Style.Builder().fromUri(if(dark) "https://tiles.openfreemap.org/styles/dark" else "https://tiles.openfreemap.org/styles/liberty")
            ) { style ->
                addMapLayers(style)
                updateClusterSource(remoteMap,clusters,location,4500.0)
                updateUserSource(remoteMap,location,location?.bearing ?: 0f)
                updateDestinationSource(remoteMap,null)
                if(route!=null) updateRouteSources(remoteMap,route,0.0,includeProgress=false)
                val center=location?.let { LatLng(it.latitude,it.longitude) } ?: LatLng(24.7136,46.6753)
                remoteMap.moveCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(center,zoom.coerceIn(3.0,20.5)))
            }
        }
    }
}
