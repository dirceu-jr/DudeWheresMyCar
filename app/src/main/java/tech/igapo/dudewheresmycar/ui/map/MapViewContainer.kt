package tech.igapo.dudewheresmycar.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.location.Location
import androidx.core.content.ContextCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import tech.igapo.dudewheresmycar.R
import tech.igapo.dudewheresmycar.data.model.ParkedLocation

@Composable
fun MapViewContainer(
    currentLocation: Location?,
    parkedLocation: ParkedLocation?,
    mapCenterRequest: Location?,
    onMapCenterHandled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val isInspection = LocalInspectionMode.current

    if (isInspection) return

    val mapView = remember {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(17.0)
            isTilesScaledToDpi = true
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    // React to manual center requests
    LaunchedEffect(mapCenterRequest) {
        mapCenterRequest?.let { loc ->
            mapView.controller.animateTo(
                GeoPoint(loc.latitude, loc.longitude),
                18.0,
                1000L
            )
            onMapCenterHandled()
        }
    }

    // Auto-fit camera when parking state changes
    LaunchedEffect(parkedLocation, currentLocation) {
        val userLoc = currentLocation
        val carLoc = parkedLocation

        if (carLoc != null && userLoc != null) {
            val userPoint = GeoPoint(userLoc.latitude, userLoc.longitude)
            val carPoint = GeoPoint(carLoc.latitude, carLoc.longitude)

            val minLat = minOf(userPoint.latitude, carPoint.latitude)
            val maxLat = maxOf(userPoint.latitude, carPoint.latitude)
            val minLng = minOf(userPoint.longitude, carPoint.longitude)
            val maxLng = maxOf(userPoint.longitude, carPoint.longitude)

            val latPadding = ((maxLat - minLat) * 0.35).coerceAtLeast(0.0015)
            val lngPadding = ((maxLng - minLng) * 0.35).coerceAtLeast(0.0015)

            val box = BoundingBox(
                maxLat + latPadding,
                maxLng + lngPadding,
                minLat - latPadding,
                minLng - lngPadding
            )
            mapView.zoomToBoundingBox(box, true, 160)
        } else if (userLoc != null && carLoc == null && mapView.mapCenter.latitude == 0.0) {
            mapView.controller.animateTo(
                GeoPoint(userLoc.latitude, userLoc.longitude),
                17.5,
                800L
            )
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { map ->
            // Clear existing markers & overlays
            map.overlays.clear()

            // 1. Draw Polyline between user and parked car
            if (currentLocation != null && parkedLocation != null) {
                val polyline = Polyline(map).apply {
                    outlinePaint.color = Color.parseColor("#2563EB") // Royal Blue
                    outlinePaint.strokeWidth = 10f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    outlinePaint.isAntiAlias = true
                    addPoint(GeoPoint(currentLocation.latitude, currentLocation.longitude))
                    addPoint(GeoPoint(parkedLocation.latitude, parkedLocation.longitude))
                }
                map.overlays.add(polyline)
            }

            // 2. Draw User Location Marker
            if (currentLocation != null) {
                val userMarker = Marker(map).apply {
                    position = GeoPoint(currentLocation.latitude, currentLocation.longitude)
                    title = context.getString(R.string.marker_your_location)
                    icon = getMarkerDrawable(context, R.drawable.ic_user_marker)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                }
                map.overlays.add(userMarker)
            }

            // 3. Draw Parked Car Marker
            if (parkedLocation != null) {
                val carMarker = Marker(map).apply {
                    position = GeoPoint(parkedLocation.latitude, parkedLocation.longitude)
                    title = context.getString(R.string.marker_your_car)
                    subDescription = parkedLocation.note ?: parkedLocation.address
                    icon = getMarkerDrawable(context, R.drawable.ic_car_marker)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                }
                map.overlays.add(carMarker)
            }

            map.invalidate()
        }
    )
}

private fun getMarkerDrawable(context: Context, drawableId: Int): Drawable {
    val vectorDrawable = ContextCompat.getDrawable(context, drawableId)
        ?: return ColorDrawable(Color.RED)

    val bitmap = Bitmap.createBitmap(
        vectorDrawable.intrinsicWidth.coerceAtLeast(1),
        vectorDrawable.intrinsicHeight.coerceAtLeast(1),
        Bitmap.Config.ARGB_8888
    )
    val canvas = Canvas(bitmap)
    vectorDrawable.setBounds(0, 0, canvas.width, canvas.height)
    vectorDrawable.draw(canvas)
    return BitmapDrawable(context.resources, bitmap)
}
