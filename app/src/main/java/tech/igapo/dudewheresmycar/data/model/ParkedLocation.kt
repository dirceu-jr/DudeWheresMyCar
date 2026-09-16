package tech.igapo.dudewheresmycar.data.model

data class ParkedLocation(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val address: String? = null,
    val note: String? = null
)
