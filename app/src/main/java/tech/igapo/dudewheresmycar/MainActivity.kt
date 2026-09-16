package tech.igapo.dudewheresmycar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import tech.igapo.dudewheresmycar.ui.MainViewModel
import tech.igapo.dudewheresmycar.ui.components.ParkedGuidanceCard
import tech.igapo.dudewheresmycar.ui.components.PermissionCard
import tech.igapo.dudewheresmycar.ui.components.TopOverlayBar
import tech.igapo.dudewheresmycar.ui.components.UnparkedPromptCard
import tech.igapo.dudewheresmycar.ui.map.MapViewContainer
import tech.igapo.dudewheresmycar.ui.theme.DudeWheresMyCarTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this)[MainViewModel::class.java]

        enableEdgeToEdge()
        setContent {
            DudeWheresMyCarTheme {
                MainScreen(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current

    val currentLocation by viewModel.currentLocation.collectAsState()
    val parkedLocation by viewModel.parkedLocation.collectAsState()
    val guidanceState by viewModel.guidanceState.collectAsState()
    val currentAddress by viewModel.currentAddress.collectAsState()
    val hasLocationPermission by viewModel.hasLocationPermission.collectAsState()
    val mapCenterRequest by viewModel.mapCenterRequest.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        val fineLocationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseLocationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val isGranted = fineLocationGranted || coarseLocationGranted
        viewModel.onPermissionResult(isGranted)

        if (!isGranted) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Full Screen Map View
            MapViewContainer(
                currentLocation = currentLocation,
                parkedLocation = parkedLocation,
                mapCenterRequest = mapCenterRequest,
                onMapCenterHandled = { viewModel.clearMapCenterRequest() },
                modifier = Modifier.fillMaxSize()
            )

            // Top Status & Navigation Bar
            TopOverlayBar(
                isParked = parkedLocation != null,
                onCenterOnUser = { viewModel.centerOnUser() },
                onCenterOnCar = { viewModel.centerOnCar() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            )

            // Bottom Dashboard Card (Swaps smoothly between Permissions, Unparked Prompt, and Guidance Mode)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                AnimatedContent(
                    targetState = when {
                        !hasLocationPermission -> ScreenBottomState.NO_PERMISSION
                        parkedLocation != null -> ScreenBottomState.GUIDANCE
                        else -> ScreenBottomState.UNPARKED
                    },
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    label = "BottomDashboardContent"
                ) { targetState ->
                    when (targetState) {
                        ScreenBottomState.NO_PERMISSION -> {
                            PermissionCard(
                                onRequestPermission = {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            )
                        }

                        ScreenBottomState.UNPARKED -> {
                            UnparkedPromptCard(
                                currentAddress = currentAddress,
                                isLocating = currentLocation == null,
                                onParkClick = { note ->
                                    viewModel.parkHere(note)
                                }
                            )
                        }

                        ScreenBottomState.GUIDANCE -> {
                            val car = parkedLocation
                            if (car != null) {
                                ParkedGuidanceCard(
                                    parkedLocation = car,
                                    guidanceState = guidanceState,
                                    formattedParkingTime = viewModel.formatParkingTime(car.timestamp),
                                    onNavigateClick = {
                                        viewModel.openExternalNavigation(context)
                                    },
                                    onClearParkingClick = {
                                        viewModel.clearParking()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class ScreenBottomState {
    NO_PERMISSION,
    UNPARKED,
    GUIDANCE
}