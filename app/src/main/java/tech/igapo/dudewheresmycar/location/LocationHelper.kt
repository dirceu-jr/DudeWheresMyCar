package tech.igapo.dudewheresmycar.location

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.Looper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

class LocationHelper(private val context: Context) : SensorEventListener {

    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation.asStateFlow()

    private val _deviceAzimuth = MutableStateFlow(0f)
    val deviceAzimuth: StateFlow<Float> = _deviceAzimuth.asStateFlow()

    private var isTrackingLocation = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { loc ->
                _currentLocation.value = loc
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates() {
        if (isTrackingLocation) return

        fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                _currentLocation.value = loc
            }
        }

        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .setMinUpdateDistanceMeters(1.0f)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            isTrackingLocation = true
        } catch (e: SecurityException) {
            e.printStackTrace()
        }

        // Start compass/sensor updates
        rotationSensor?.let { sensor ->
            sensorManager?.registerListener(
                this,
                sensor,
                SensorManager.SENSOR_DELAY_UI
            )
        }
    }

    fun stopLocationUpdates() {
        if (!isTrackingLocation) return
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        sensorManager?.unregisterListener(this)
        isTrackingLocation = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
            val rotationMatrix = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
            val orientationAngles = FloatArray(3)
            SensorManager.getOrientation(rotationMatrix, orientationAngles)
            // Azimuth in degrees [0, 360)
            val azimuthDegrees = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
            val normalizedAzimuth = (azimuthDegrees + 360f) % 360f
            _deviceAzimuth.value = normalizedAzimuth
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    suspend fun getAddressFromLocation(lat: Double, lng: Double): String? = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            val address = addresses.firstOrNull()?.let { formatAddress(it) }
                            cont.resume(address)
                        }

                        override fun onError(errorMessage: String?) {
                            cont.resume(null)
                        }
                    })
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(lat, lng, 1)
                addresses?.firstOrNull()?.let { formatAddress(it) }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun formatAddress(address: Address): String {
        val thoroughfare = address.thoroughfare // Street name
        val subThoroughfare = address.subThoroughfare // Street number
        val locality = address.subLocality ?: address.locality // District / City

        return when {
            thoroughfare != null && subThoroughfare != null -> "$thoroughfare, $subThoroughfare"
            thoroughfare != null -> thoroughfare
            locality != null -> locality
            else -> address.getAddressLine(0) ?: "Unknown location"
        }
    }

    companion object {
        fun calculateDistance(startLat: Double, startLng: Double, endLat: Double, endLng: Double): Float {
            val r = 6371000.0 // Earth radius in meters
            val dLat = Math.toRadians(endLat - startLat)
            val dLon = Math.toRadians(endLng - startLng)
            val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                    Math.cos(Math.toRadians(startLat)) * Math.cos(Math.toRadians(endLat)) *
                    Math.sin(dLon / 2) * Math.sin(dLon / 2)
            val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
            return (r * c).toFloat()
        }

        fun calculateBearing(startLat: Double, startLng: Double, endLat: Double, endLng: Double): Float {
            val startLatRad = Math.toRadians(startLat)
            val endLatRad = Math.toRadians(endLat)
            val dLon = Math.toRadians(endLng - startLng)
            val y = Math.sin(dLon) * Math.cos(endLatRad)
            val x = Math.cos(startLatRad) * Math.sin(endLatRad) -
                    Math.sin(startLatRad) * Math.cos(endLatRad) * Math.cos(dLon)
            val initialBearingRad = Math.atan2(y, x)
            val initialBearingDeg = Math.toDegrees(initialBearingRad)
            return ((initialBearingDeg + 360) % 360).toFloat()
        }

        fun calculateRelativeBearing(deviceAzimuth: Float, bearingToTarget: Float): Float {
            return (bearingToTarget - deviceAzimuth + 360f) % 360f
        }

        fun formatDistance(meters: Float): String {
            return if (meters < 1000) {
                "${meters.toInt()} m"
            } else {
                String.format(Locale.getDefault(), "%.1f km", meters / 1000f)
            }
        }

        fun formatWalkingTime(meters: Float): String {
            val minutes = (meters / 75f).toInt().coerceAtLeast(1)
            return if (minutes < 60) {
                "~$minutes min walk"
            } else {
                "~${minutes / 60} h ${minutes % 60} min walk"
            }
        }

        fun formatWalkingTime(context: Context, meters: Float): String {
            val minutes = (meters / 75f).toInt().coerceAtLeast(1)
            return if (minutes < 60) {
                context.getString(tech.igapo.dudewheresmycar.R.string.walking_time_min, minutes)
            } else {
                context.getString(tech.igapo.dudewheresmycar.R.string.walking_time_hours, minutes / 60, minutes % 60)
            }
        }
    }
}
