package com.hamed.delivery2

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class LocationTrackingService : Service() {
    companion object {
        const val ACTION_LOCATION = "com.hamed.delivery2.LOCATION_UPDATE"
        private const val CHANNEL_ID = "hamed_driver_tracking"
        private const val NOTIFICATION_ID = 731
    }

    private var locationManager: LocationManager? = null
    private var listener: LocationListener? = null
    private val gpsFilter = GpsMotionFilter()
    private val gpsAnomalyDetector = GpsAnomalyDetector()
    private var requestStartedAtMillis = 0L
    private var sensorManager: SensorManager? = null
    private var rotationSensor: Sensor? = null
    private val rotationListener = object : SensorEventListener {
        private val rotationMatrix = FloatArray(9)
        private val orientation = FloatArray(3)
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            SensorManager.getOrientation(rotationMatrix, orientation)
            val azimuth = ((Math.toDegrees(orientation[0].toDouble()).toFloat() % 360f) + 360f) % 360f
            gpsFilter.setCompassHeading(azimuth, System.currentTimeMillis())
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        configureRotationSensor()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        configureRotationSensor()
        GpsBlackBox.recordNavigationEvent(this, "app_health", org.json.JSONObject().put("event", "location_service_started").put("sdk", Build.VERSION.SDK_INT))
        beginLocationUpdates()
        return START_STICKY
    }

    private fun startAsForeground() {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Hamed AI Delivery")
            .setContentText("جارٍ الحصول على تثبيت GPS حديث ودقيق...")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        getSharedPreferences("driver_core_location", Context.MODE_PRIVATE)
            .edit().putBoolean("tracking_active", true).apply()
    }

    @Suppress("MissingPermission")
    private fun beginLocationUpdates() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) { stopSelf(); return }

        val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        // Precise permission means use GNSS/GPS. Network location is only a fallback
        // when the app has approximate-only permission.
        val provider = when {
            fine && manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            !fine && coarse && manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            getSharedPreferences("driver_core_location", Context.MODE_PRIVATE)
                .edit().putBoolean("tracking_active", false).putString("location_error", "GPS_PROVIDER_DISABLED").apply()
            stopSelf()
            return
        }

        // Never seed the live marker with a cached/last-known position.
        locationManager?.let { oldManager -> listener?.let { oldListener -> oldManager.removeUpdates(oldListener) } }
        val prefs = getSharedPreferences("driver_core_location", Context.MODE_PRIVATE)
        prefs.edit().remove("lat").remove("lon").remove("time").remove("accuracy")
            .remove("speed").remove("bearing").putBoolean("has_bearing", false)
            .putBoolean("tracking_active", true).remove("location_error").apply()

        requestStartedAtMillis = System.currentTimeMillis()
        val callback = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                // Record every raw fix before any rejection or filtering decision.
                GpsBlackBox.recordRawFix(this@LocationTrackingService, location, requestStartedAtMillis)
                if (location.time < requestStartedAtMillis) {
                    GpsBlackBox.recordFilterDecision(this@LocationTrackingService, location.time, false, "stale_before_session")
                    recordGpsAnomaly(gpsAnomalyDetector.observe(false, "stale_before_session", SystemClock.elapsedRealtime(),
                        if(location.hasAccuracy()) location.accuracy else null))
                    return
                }
                if (location.isFromMockProvider) {
                    GpsBlackBox.recordFilterDecision(this@LocationTrackingService, location.time, false, "mock_provider")
                    recordGpsAnomaly(gpsAnomalyDetector.observe(false, "mock_provider", SystemClock.elapsedRealtime(),
                        if(location.hasAccuracy()) location.accuracy else null))
                    return
                }
                val rawAccuracy = if (location.hasAccuracy()) location.accuracy else 999f
                val filtered = gpsFilter.update(
                    location.latitude, location.longitude, rawAccuracy, location.time,
                    if (location.hasBearing()) location.bearing else null,
                    if (location.hasSpeed()) location.speed else null
                )
                if (filtered == null) {
                    val reason = when {
                        !location.latitude.isFinite() || !location.longitude.isFinite() ||
                            location.latitude !in -90.0..90.0 || location.longitude !in -180.0..180.0 -> "invalid_coordinates"
                        !location.hasAccuracy() -> "missing_accuracy"
                        else -> gpsFilter.lastRejectionReason()
                    }
                    GpsBlackBox.recordFilterDecision(this@LocationTrackingService, location.time, false, reason)
                    recordGpsAnomaly(gpsAnomalyDetector.observe(false, reason, SystemClock.elapsedRealtime(),
                        if(location.hasAccuracy()) location.accuracy else null))
                    return
                }
                GpsBlackBox.recordFilterDecision(this@LocationTrackingService, location.time, true, "accepted_by_motion_filter")
                recordGpsAnomaly(gpsAnomalyDetector.observe(true, "accepted", SystemClock.elapsedRealtime(), filtered.accuracy))
                GpsBlackBox.recordFilteredFix(this@LocationTrackingService, filtered.timeMillis, filtered.latitude,
                    filtered.longitude, filtered.accuracy, filtered.speed, filtered.bearing)
                prefs.edit()
                    .putString("lat", filtered.latitude.toString())
                    .putString("lon", filtered.longitude.toString())
                    .putFloat("accuracy", filtered.accuracy)
                    .putFloat("speed", filtered.speed)
                    .putLong("time", filtered.timeMillis)
                    .putFloat("bearing", filtered.bearing)
                    .putBoolean("has_bearing", true)
                    .putBoolean("tracking_active", true)
                    .apply()
                sendBroadcast(Intent(ACTION_LOCATION).setPackage(packageName)
                    .putExtra("lat", filtered.latitude)
                    .putExtra("lon", filtered.longitude)
                    .putExtra("accuracy", filtered.accuracy)
                    .putExtra("speed", filtered.speed)
                    .putExtra("time", filtered.timeMillis)
                    .putExtra("bearing", filtered.bearing)
                    .putExtra("has_bearing", true))
            }
            override fun onProviderDisabled(provider: String) {
                GpsBlackBox.recordNavigationEvent(this@LocationTrackingService, "app_health",
                    org.json.JSONObject().put("event", "location_provider_disabled").put("provider", provider))
                GpsBlackBox.recordNavigationEvent(this@LocationTrackingService, "gps_anomaly",
                    org.json.JSONObject().put("code","gps_provider_disabled").put("severity","critical")
                        .put("detail","Location provider was disabled by the operating system"))
                prefs.edit().putString("location_error", "GPS_PROVIDER_DISABLED").apply()
            }
            override fun onProviderEnabled(provider: String) {
                GpsBlackBox.recordNavigationEvent(this@LocationTrackingService, "app_health",
                    org.json.JSONObject().put("event", "location_provider_enabled").put("provider", provider))
                prefs.edit().remove("location_error").apply()
            }
            @Deprecated("Deprecated in Android")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
        }
        try {
            val economyMode = prefs.getBoolean("economy_mode", false)
            manager.requestLocationUpdates(
                provider,
                if (economyMode) 2500L else 1000L,
                if (economyMode) 3f else 0f,
                callback,
                Looper.getMainLooper()
            )
            locationManager = manager
            listener = callback
        } catch (_: SecurityException) {
            prefs.edit().putBoolean("tracking_active", false).putString("location_error", "LOCATION_PERMISSION_DENIED").apply()
            stopSelf()
        }
    }

    private fun configureRotationSensor() {
        sensorManager?.unregisterListener(rotationListener)
        val economyMode = getSharedPreferences("driver_core", Context.MODE_PRIVATE).getBoolean("economy_mode", false)
        rotationSensor?.let { sensorManager?.registerListener(rotationListener, it,
            if (economyMode) SensorManager.SENSOR_DELAY_UI else SensorManager.SENSOR_DELAY_GAME) }
    }

    private fun recordGpsAnomaly(anomaly: GpsAnomaly?) {
        if (anomaly == null) return
        GpsBlackBox.recordNavigationEvent(this, "gps_anomaly", org.json.JSONObject()
            .put("code", anomaly.code).put("severity", anomaly.severity)
            .put("consecutive_rejected", anomaly.consecutiveRejected)
            .put("event_time_ms", System.currentTimeMillis())
            .put("elapsed_realtime_ms", anomaly.eventTimeMillis)
            .put("accuracy_m", anomaly.accuracyMeters ?: org.json.JSONObject.NULL)
            .put("detail", anomaly.detail))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "تتبع المندوب", NotificationManager.IMPORTANCE_LOW)
            channel.description = "إشعار دائم عند تشغيل تتبع الموقع"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        if (locationManager != null && listener != null) locationManager?.removeUpdates(listener!!)
        sensorManager?.unregisterListener(rotationListener)
        getSharedPreferences("driver_core_location", Context.MODE_PRIVATE)
            .edit().putBoolean("tracking_active", false).apply()
        GpsBlackBox.recordNavigationEvent(this, "app_health", org.json.JSONObject().put("event", "location_service_stopped"))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
