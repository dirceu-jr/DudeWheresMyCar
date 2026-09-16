package tech.igapo.dudewheresmycar.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import tech.igapo.dudewheresmycar.data.model.ParkedLocation

class ParkingRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _parkedLocation = MutableStateFlow<ParkedLocation?>(loadSavedLocation())
    val parkedLocation: StateFlow<ParkedLocation?> = _parkedLocation.asStateFlow()

    private fun loadSavedLocation(): ParkedLocation? {
        val hasParked = prefs.getBoolean(KEY_HAS_PARKED, false)
        if (!hasParked) return null

        val latBits = prefs.getLong(KEY_LATITUDE, 0L)
        val lngBits = prefs.getLong(KEY_LONGITUDE, 0L)
        val lat = Double.fromBits(latBits)
        val lng = Double.fromBits(lngBits)
        val timestamp = prefs.getLong(KEY_TIMESTAMP, System.currentTimeMillis())
        val address = prefs.getString(KEY_ADDRESS, null)
        val note = prefs.getString(KEY_NOTE, null)

        val hasAltitude = prefs.contains(KEY_ALTITUDE)
        val altitude = if (hasAltitude) {
            Double.fromBits(prefs.getLong(KEY_ALTITUDE, 0L))
        } else null

        return ParkedLocation(
            latitude = lat,
            longitude = lng,
            altitude = altitude,
            timestamp = timestamp,
            address = address,
            note = note
        )
    }

    fun saveParkedLocation(location: ParkedLocation) {
        prefs.edit().apply {
            putBoolean(KEY_HAS_PARKED, true)
            putLong(KEY_LATITUDE, location.latitude.toBits())
            putLong(KEY_LONGITUDE, location.longitude.toBits())
            if (location.altitude != null) {
                putLong(KEY_ALTITUDE, location.altitude.toBits())
            } else {
                remove(KEY_ALTITUDE)
            }
            putLong(KEY_TIMESTAMP, location.timestamp)
            putString(KEY_ADDRESS, location.address)
            putString(KEY_NOTE, location.note)
            apply()
        }
        _parkedLocation.value = location
    }

    fun clearParkedLocation() {
        prefs.edit().apply {
            putBoolean(KEY_HAS_PARKED, false)
            remove(KEY_LATITUDE)
            remove(KEY_LONGITUDE)
            remove(KEY_ALTITUDE)
            remove(KEY_TIMESTAMP)
            remove(KEY_ADDRESS)
            remove(KEY_NOTE)
            apply()
        }
        _parkedLocation.value = null
    }

    companion object {
        private const val PREFS_NAME = "dude_wheres_my_car_prefs"
        private const val KEY_HAS_PARKED = "key_has_parked"
        private const val KEY_LATITUDE = "key_latitude"
        private const val KEY_LONGITUDE = "key_longitude"
        private const val KEY_ALTITUDE = "key_altitude"
        private const val KEY_TIMESTAMP = "key_timestamp"
        private const val KEY_ADDRESS = "key_address"
        private const val KEY_NOTE = "key_note"
    }
}
