package tech.igapo.dudewheresmycar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.igapo.dudewheresmycar.data.model.ParkedLocation
import tech.igapo.dudewheresmycar.location.LocationHelper

class LocationMathUnitTest {

    @Test
    fun testSameLocationDistanceIsZero() {
        val lat = 40.7128
        val lng = -74.0060
        val dist = LocationHelper.calculateDistance(lat, lng, lat, lng)
        assertEquals(0f, dist, 0.01f)
    }

    @Test
    fun testKnownDistanceCalculation() {
        // Flatiron Building (NYC) -> Empire State Building (NYC) ~ 660-670 meters
        val flatironLat = 40.741060
        val flatironLng = -73.989699
        val empireLat = 40.748440
        val empireLng = -73.985664

        val dist = LocationHelper.calculateDistance(flatironLat, flatironLng, empireLat, empireLng)
        assertTrue("Distance should be roughly 880-920m, got $dist", dist in 850f..950f)
    }

    @Test
    fun testCardinalBearings() {
        val baseLat = 0.0
        val baseLng = 0.0

        // North: lat increases
        val northBearing = LocationHelper.calculateBearing(baseLat, baseLng, 1.0, 0.0)
        assertEquals(0f, northBearing, 0.5f)

        // East: lng increases
        val eastBearing = LocationHelper.calculateBearing(baseLat, baseLng, 0.0, 1.0)
        assertEquals(90f, eastBearing, 0.5f)

        // South: lat decreases
        val southBearing = LocationHelper.calculateBearing(baseLat, baseLng, -1.0, 0.0)
        assertEquals(180f, southBearing, 0.5f)

        // West: lng decreases
        val westBearing = LocationHelper.calculateBearing(baseLat, baseLng, 0.0, -1.0)
        assertEquals(270f, westBearing, 0.5f)
    }

    @Test
    fun testRelativeBearingCalculation() {
        // Target is East (90 deg), Device facing North (0 deg) -> Arrow should point 90 deg (Right)
        val rel1 = LocationHelper.calculateRelativeBearing(0f, 90f)
        assertEquals(90f, rel1, 0.01f)

        // Target is North (0 deg), Device facing East (90 deg) -> Arrow should point 270 deg (Left)
        val rel2 = LocationHelper.calculateRelativeBearing(90f, 0f)
        assertEquals(270f, rel2, 0.01f)

        // Target is North (0 deg), Device facing North (0 deg) -> Arrow should point 0 deg (Straight ahead)
        val rel3 = LocationHelper.calculateRelativeBearing(0f, 0f)
        assertEquals(0f, rel3, 0.01f)

        // Wrap around test: Device facing 350 deg, Target is 10 deg -> relative should be 20 deg
        val rel4 = LocationHelper.calculateRelativeBearing(350f, 10f)
        assertEquals(20f, rel4, 0.01f)
    }

    @Test
    fun testFormattingHelpers() {
        assertEquals("50 m", LocationHelper.formatDistance(50.4f))
        assertEquals("999 m", LocationHelper.formatDistance(999.0f))
        assertEquals("1.2 km", LocationHelper.formatDistance(1200f))

        assertEquals("~1 min walk", LocationHelper.formatWalkingTime(40f))
        assertEquals("~4 min walk", LocationHelper.formatWalkingTime(300f))
        assertEquals("~20 min walk", LocationHelper.formatWalkingTime(1500f))
    }

    @Test
    fun testParkedLocationDataModel() {
        val now = System.currentTimeMillis()
        val loc = ParkedLocation(
            latitude = -23.5505,
            longitude = -46.6333,
            altitude = 760.0,
            timestamp = now,
            address = "Avenida Paulista, 1000",
            note = "Spot B-12"
        )

        assertEquals(-23.5505, loc.latitude, 0.0001)
        assertEquals(-46.6333, loc.longitude, 0.0001)
        assertEquals(760.0, loc.altitude ?: 0.0, 0.0001)
        assertEquals(now, loc.timestamp)
        assertEquals("Avenida Paulista, 1000", loc.address)
        assertEquals("Spot B-12", loc.note)
    }
}
