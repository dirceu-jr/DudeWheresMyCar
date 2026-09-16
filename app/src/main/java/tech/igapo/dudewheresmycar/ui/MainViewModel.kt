package tech.igapo.dudewheresmycar.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tech.igapo.dudewheresmycar.data.ParkingRepository
import tech.igapo.dudewheresmycar.data.model.ParkedLocation
import tech.igapo.dudewheresmycar.location.LocationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GuidanceState(
    val distanceMeters: Float? = null,
    val formattedDistance: String = "--",
    val walkingTime: String = "--",
    val bearingToCar: Float? = null,
    val relativeBearing: Float = 0f
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ParkingRepository(application)
    private val locationHelper = LocationHelper(application)

    val parkedLocation: StateFlow<ParkedLocation?> = repository.parkedLocation
    val currentLocation: StateFlow<Location?> = locationHelper.currentLocation
    val deviceAzimuth: StateFlow<Float> = locationHelper.deviceAzimuth

    private val _currentAddress = MutableStateFlow<String?>(null)
    val currentAddress: StateFlow<String?> = _currentAddress.asStateFlow()

    private val _hasLocationPermission = MutableStateFlow(false)
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    private val _mapCenterRequest = MutableStateFlow<Location?>(null)
    val mapCenterRequest: StateFlow<Location?> = _mapCenterRequest.asStateFlow()

    val guidanceState: StateFlow<GuidanceState> = combine(
        currentLocation,
        parkedLocation,
        deviceAzimuth
    ) { userLoc, carLoc, azimuth ->
        if (userLoc != null && carLoc != null) {
            val dist = LocationHelper.calculateDistance(
                userLoc.latitude,
                userLoc.longitude,
                carLoc.latitude,
                carLoc.longitude
            )
            val bearing = LocationHelper.calculateBearing(
                userLoc.latitude,
                userLoc.longitude,
                carLoc.latitude,
                carLoc.longitude
            )
            val relativeBearing = LocationHelper.calculateRelativeBearing(azimuth, bearing)
            GuidanceState(
                distanceMeters = dist,
                formattedDistance = LocationHelper.formatDistance(dist),
                walkingTime = LocationHelper.formatWalkingTime(getApplication(), dist),
                bearingToCar = bearing,
                relativeBearing = relativeBearing
            )
        } else {
            GuidanceState()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GuidanceState())

    init {
        // When current location changes, periodically resolve address
        viewModelScope.launch {
            currentLocation.collect { loc ->
                if (loc != null) {
                    val addr = locationHelper.getAddressFromLocation(loc.latitude, loc.longitude)
                    _currentAddress.value = addr
                }
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _hasLocationPermission.value = granted
        if (granted) {
            locationHelper.startLocationUpdates()
        } else {
            locationHelper.stopLocationUpdates()
        }
    }

    fun parkHere(customNote: String?) {
        val currLoc = currentLocation.value ?: return
        val currentAddr = currentAddress.value

        val location = ParkedLocation(
            latitude = currLoc.latitude,
            longitude = currLoc.longitude,
            altitude = if (currLoc.hasAltitude()) currLoc.altitude else null,
            timestamp = System.currentTimeMillis(),
            address = currentAddr,
            note = customNote?.takeIf { it.isNotBlank() }
        )
        repository.saveParkedLocation(location)
    }

    fun clearParking() {
        repository.clearParkedLocation()
    }

    fun centerOnUser() {
        _mapCenterRequest.value = currentLocation.value
    }

    fun centerOnCar() {
        val car = parkedLocation.value ?: return
        val loc = Location("").apply {
            latitude = car.latitude
            longitude = car.longitude
        }
        _mapCenterRequest.value = loc
    }

    fun clearMapCenterRequest() {
        _mapCenterRequest.value = null
    }

    fun openExternalNavigation(context: Context) {
        val car = parkedLocation.value ?: return
        val lat = car.latitude
        val lng = car.longitude

        // Try walking navigation intent first: google.navigation:q=lat,lng&mode=w
        val navUri = Uri.parse("google.navigation:q=$lat,$lng&mode=w")
        val mapIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        try {
            context.startActivity(mapIntent)
        } catch (e: Exception) {
            // Fallback to standard geo URI for any map app
            val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(Parked+Car)")
            val fallbackIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            try {
                context.startActivity(fallbackIntent)
            } catch (ex: Exception) {
                Toast.makeText(
                    context,
                    context.getString(tech.igapo.dudewheresmycar.R.string.no_map_app_found),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun formatParkingTime(timestamp: Long): String {
        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val formattedTime = timeFormat.format(Date(timestamp))
        val elapsedMinutes = ((System.currentTimeMillis() - timestamp) / 60000).coerceAtLeast(0)
        val context = getApplication<Application>()

        return when {
            elapsedMinutes < 1 -> context.getString(tech.igapo.dudewheresmycar.R.string.parked_just_now, formattedTime)
            elapsedMinutes < 60 -> context.getString(tech.igapo.dudewheresmycar.R.string.parked_minutes_ago, elapsedMinutes, formattedTime)
            else -> {
                val hours = elapsedMinutes / 60
                val mins = elapsedMinutes % 60
                context.getString(tech.igapo.dudewheresmycar.R.string.parked_hours_ago, hours, mins, formattedTime)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        locationHelper.stopLocationUpdates()
    }
}
