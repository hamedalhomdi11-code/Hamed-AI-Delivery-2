package com.hamed.delivery2.map

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

/**
 * Real OpenStreetMap-backed map. It never fabricates a live fix: Riyadh is only
 * the initial map viewport until Android supplies a permission-granted GPS fix.
 */
class LiveMapView(context: Context) : MapView(context) {
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var locationListener: LocationListener? = null
    private var userMarker: Marker? = null
    private var locationOverlay: MyLocationNewOverlay? = null

    init {
        Configuration.getInstance().userAgentValue = context.packageName
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        controller.setZoom(12.5)
        controller.setCenter(GeoPoint(24.7136, 46.6753))
        setUseDataConnection(true)
        isTilesScaledToDpi = true
    }

    fun startLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return

        if (locationOverlay == null) {
            locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(context), this).apply {
                enableMyLocation()
                enableFollowLocation()
            }
            overlays.add(locationOverlay)
        }
        if (locationListener != null) return

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val point = GeoPoint(location.latitude, location.longitude)
                if (userMarker == null) {
                    userMarker = Marker(this@LiveMapView).apply {
                        title = "موقعك الحالي"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        icon = ContextCompat.getDrawable(context, android.R.drawable.ic_menu_mylocation)
                    }
                    overlays.add(userMarker)
                }
                userMarker?.position = point
                invalidate()
            }
            @Deprecated("Deprecated in Android")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        locationListener = listener
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1500L, 2f, listener)
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000L, 5f, listener)
            }
            val last = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            last?.let(listener::onLocationChanged)
        } catch (_: SecurityException) {
            // Permission may have been revoked between the check and request.
        }
    }

    fun stopLocation() {
        locationListener?.let { locationManager.removeUpdates(it) }
        locationListener = null
        locationOverlay?.disableMyLocation()
        locationOverlay?.disableFollowLocation()
    }

    override fun onResume() {
        super.onResume()
        locationOverlay?.enableMyLocation()
    }

    override fun onPause() {
        stopLocation()
        super.onPause()
    }
}
