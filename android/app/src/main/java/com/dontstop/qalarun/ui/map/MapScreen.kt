package com.dontstop.qalarun.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dontstop.qalarun.R
import com.dontstop.qalarun.data.api.PointDto
import com.dontstop.qalarun.data.api.RunResultResponse
import com.dontstop.qalarun.data.auth.SessionState
import com.dontstop.qalarun.model.City
import com.dontstop.qalarun.model.Formatters
import com.dontstop.qalarun.run.RunPhase
import com.dontstop.qalarun.run.RunTrackingService
import com.dontstop.qalarun.run.RunUiState
import com.dontstop.qalarun.ui.components.ErrorText
import com.dontstop.qalarun.ui.theme.Dimens
import com.dontstop.qalarun.ui.theme.DontStopIcons
import com.dontstop.qalarun.ui.theme.LocalExtraColors
import com.dontstop.qalarun.ui.theme.NumberStyle
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource

private const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/positron"
private const val SRC_TERRITORIES = "dontstop-territories"
private const val SRC_EXCLUSIONS = "dontstop-exclusions"
private const val SRC_TRACK = "dontstop-track"
private const val SRC_USER = "dontstop-user"
private const val LAYER_TERRITORIES_FILL = "dontstop-territories-fill"
private const val LAYER_TERRITORIES_LINE = "dontstop-territories-line"
private const val LAYER_EXCLUSIONS_FILL = "dontstop-exclusions-fill"
private const val LAYER_EXCLUSIONS_LINE = "dontstop-exclusions-line"
private const val LAYER_TRACK = "dontstop-track-line"
private const val LAYER_USER = "dontstop-user-dot"

@Composable
fun MapRoute(
    session: SessionState,
    onRequireSignIn: () -> Unit,
    onOpenSubscription: () -> Unit,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val mapState by viewModel.state.collectAsStateWithLifecycle()
    val runState by viewModel.runState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        hasLocationPermission = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    // Request GPS permission automatically when entering the map.
    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            val perms = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            permissionLauncher.launch(perms.toTypedArray())
        }
    }

    // Fetch current GPS coordinates once permission is granted.
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            fetchOneShotLocation(context) { lat, lon ->
                viewModel.onUserLocation(lat, lon)
            }
        }
    }

    // Open subscription sheet if backend returned 402 SUBSCRIPTION_EXPIRED.
    LaunchedEffect(runState.subscriptionExpired) {
        if (runState.subscriptionExpired) {
            viewModel.dismissResult()
            onOpenSubscription()
        }
    }

    MapScreen(
        mapState = mapState,
        runState = runState,
        isSignedIn = session is SessionState.SignedIn,
        onSelectCity = viewModel::selectCity,
        onSelectMode = viewModel::selectMode,
        onToggleExclusions = viewModel::toggleExclusions,
        onLocateMe = {
            if (hasLocationPermission) {
                fetchOneShotLocation(context) { lat, lon -> viewModel.onUserLocation(lat, lon) }
            } else {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }
        },
        onStartRun = {
            if (session !is SessionState.SignedIn) {
                onRequireSignIn()
                return@MapScreen
            }
            if (!hasLocationPermission) {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
                return@MapScreen
            }
            viewModel.startRun { RunTrackingService.start(context) }
        },
        onDropAnchor = viewModel::dropAnchor,
        onFinishRun = {
            viewModel.finishRun { RunTrackingService.stop(context) }
        },
        onAbandonRun = {
            viewModel.abandonRun { RunTrackingService.stop(context) }
        },
        onDismissResult = viewModel::dismissResult,
    )
}

@SuppressLint("MissingPermission")
private fun fetchOneShotLocation(context: android.content.Context, onFix: (Double, Double) -> Unit) {
    val client = LocationServices.getFusedLocationProviderClient(context)
    runCatching {
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) onFix(loc.latitude, loc.longitude)
            }
    }
}

@Composable
private fun MapScreen(
    mapState: MapUiState,
    runState: RunUiState,
    isSignedIn: Boolean,
    onSelectCity: (City) -> Unit,
    onSelectMode: (String) -> Unit,
    onToggleExclusions: () -> Unit,
    onLocateMe: () -> Unit,
    onStartRun: () -> Unit,
    onDropAnchor: () -> Unit,
    onFinishRun: () -> Unit,
    onAbandonRun: () -> Unit,
    onDismissResult: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val primaryColor = MaterialTheme.colorScheme.primary.toArgb()

    // Initialize MapLibre once per process.
    remember(context) { MapLibre.getInstance(context) }

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
            getMapAsync { map ->
                mapRef = map
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(mapState.city.centerLat, mapState.city.centerLon))
                    .zoom(13.0)
                    .build()
                map.setStyle(Style.Builder().fromUri(MAP_STYLE_URL)) { style ->
                    setupMapLayers(style, primaryColor)
                    styleReady = true
                }
            }
        }
    }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Fly camera when city changes.
    LaunchedEffect(mapState.city, mapRef) {
        mapRef?.animateCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(mapState.city.centerLat, mapState.city.centerLon),
                13.0,
            ),
        )
    }

    // Fly camera to live user GPS fix when received.
    LaunchedEffect(mapState.userLocation, mapRef) {
        val loc = mapState.userLocation ?: return@LaunchedEffect
        mapRef?.animateCamera(
            CameraUpdateFactory.newLatLngZoom(LatLng(loc.lat, loc.lon), 16.0),
        )
    }

    // Push GeoJSON updates into MapLibre sources.
    LaunchedEffect(
        styleReady,
        mapState.territoriesGeoJson,
        mapState.exclusionsGeoJson,
        mapState.showExclusions,
        mapState.userLocation,
        runState.points,
    ) {
        if (!styleReady) return@LaunchedEffect
        val style = mapRef?.style ?: return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>(SRC_TERRITORIES)?.setGeoJson(mapState.territoriesGeoJson)
        style.getSourceAs<GeoJsonSource>(SRC_EXCLUSIONS)?.setGeoJson(
            if (mapState.showExclusions) mapState.exclusionsGeoJson else MapUiState.EMPTY_FC,
        )
        style.getSourceAs<GeoJsonSource>(SRC_TRACK)?.setGeoJson(trackGeoJson(runState.points))
        style.getSourceAs<GeoJsonSource>(SRC_USER)?.setGeoJson(userPointGeoJson(mapState.userLocation, runState.points.lastOrNull()))
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
        )

        // Top floating controls: City, Solo/Clan mode, Red Exclusions toggle, Locate Me.
        MapTopControls(
            city = mapState.city,
            mode = mapState.mode,
            showExclusions = mapState.showExclusions,
            onlineCount = mapState.onlineCount,
            locked = runState.phase != RunPhase.Idle,
            onSelectCity = onSelectCity,
            onSelectMode = onSelectMode,
            onToggleExclusions = onToggleExclusions,
            onLocateMe = onLocateMe,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )

        // Bottom Run HUD or Start button.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            when (runState.phase) {
                RunPhase.Idle, RunPhase.Starting -> IdleRunDock(
                    starting = runState.phase == RunPhase.Starting,
                    isSignedIn = isSignedIn,
                    error = runState.error ?: mapState.error,
                    onStart = onStartRun,
                )
                RunPhase.Running, RunPhase.Finishing -> ActiveRunHud(
                    state = runState,
                    onDropAnchor = onDropAnchor,
                    onFinish = onFinishRun,
                    onAbandon = onAbandonRun,
                )
            }
        }
    }

    // Run Result celebration / rejection dialog.
    runState.lastResult?.let { result ->
        RunResultDialog(result = result, onDismiss = onDismissResult)
    }
}

private fun setupMapLayers(style: Style, trackColorArgb: Int) {
    style.addSource(GeoJsonSource(SRC_TERRITORIES, MapUiState.EMPTY_FC))
    style.addSource(GeoJsonSource(SRC_EXCLUSIONS, MapUiState.EMPTY_FC))
    style.addSource(GeoJsonSource(SRC_TRACK, MapUiState.EMPTY_FC))
    style.addSource(GeoJsonSource(SRC_USER, MapUiState.EMPTY_FC))

    // Territories: colored by each feature's "color" property.
    style.addLayer(
        FillLayer(LAYER_TERRITORIES_FILL, SRC_TERRITORIES).withProperties(
            PropertyFactory.fillColor(
                Expression.coalesce(Expression.get("color"), Expression.literal("#21D8A0")),
            ),
            PropertyFactory.fillOpacity(0.38f),
        ),
    )
    style.addLayer(
        LineLayer(LAYER_TERRITORIES_LINE, SRC_TERRITORIES).withProperties(
            PropertyFactory.lineColor(
                Expression.coalesce(Expression.get("color"), Expression.literal("#21D8A0")),
            ),
            PropertyFactory.lineWidth(2.2f),
        ),
    )

    // Exclusion zones: vivid red so runners immediately see non-capturable areas.
    style.addLayer(
        FillLayer(LAYER_EXCLUSIONS_FILL, SRC_EXCLUSIONS).withProperties(
            PropertyFactory.fillColor("#FF3B30"),
            PropertyFactory.fillOpacity(0.32f),
        ),
    )
    style.addLayer(
        LineLayer(LAYER_EXCLUSIONS_LINE, SRC_EXCLUSIONS).withProperties(
            PropertyFactory.lineColor("#FF3B30"),
            PropertyFactory.lineWidth(1.5f),
        ),
    )

    // Active GPS track line.
    style.addLayer(
        LineLayer(LAYER_TRACK, SRC_TRACK).withProperties(
            PropertyFactory.lineColor(trackColorArgb),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )

    // User GPS dot.
    style.addLayer(
        CircleLayer(LAYER_USER, SRC_USER).withProperties(
            PropertyFactory.circleColor("#2F6BFF"),
            PropertyFactory.circleRadius(8f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(3f),
        ),
    )
}

private fun trackGeoJson(points: List<PointDto>): String {
    if (points.size < 2) return MapUiState.EMPTY_FC
    val coords = points.joinToString(",") { "[${it.lon},${it.lat}]" }
    return """{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"LineString","coordinates":[$coords]},"properties":{}}]}"""
}

private fun userPointGeoJson(userLoc: GeoPoint?, lastTrack: PointDto?): String {
    val lat = lastTrack?.lat ?: userLoc?.lat ?: return MapUiState.EMPTY_FC
    val lon = lastTrack?.lon ?: userLoc?.lon ?: return MapUiState.EMPTY_FC
    return """{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Point","coordinates":[$lon,$lat]},"properties":{}}]}"""
}

@Composable
private fun MapTopControls(
    city: City,
    mode: String,
    showExclusions: Boolean,
    onlineCount: Int,
    locked: Boolean,
    onSelectCity: (City) -> Unit,
    onSelectMode: (String) -> Unit,
    onToggleExclusions: () -> Unit,
    onLocateMe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var cityMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // City selector pill.
            Box {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 4.dp,
                    modifier = Modifier.clickable(enabled = !locked) { cityMenuOpen = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            DontStopIcons.Pin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = city.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            DontStopIcons.ChevronDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                DropdownMenu(expanded = cityMenuOpen, onDismissRequest = { cityMenuOpen = false }) {
                    City.entries.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.displayName) },
                            onClick = {
                                cityMenuOpen = false
                                onSelectCity(item)
                            },
                        )
                    }
                }
            }

            // Solo / Clan segmented switch.
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
            ) {
                Row(Modifier.padding(4.dp)) {
                    ModePill(
                        label = stringResource(R.string.mode_solo),
                        selected = mode == "solo",
                        enabled = !locked,
                        onClick = { onSelectMode("solo") },
                    )
                    ModePill(
                        label = stringResource(R.string.mode_clan),
                        selected = mode == "clan",
                        enabled = !locked,
                        onClick = { onSelectMode("clan") },
                    )
                }
            }
        }

        // Second row: Red Exclusion Zones toggle + Online count + Locate Me button.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val redBg = if (showExclusions) Color(0xFFFF3B30) else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            val redFg = if (showExclusions) Color.White else Color(0xFFFF3B30)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = redBg,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .border(1.dp, Color(0xFFFF3B30).copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .clickable(onClick = onToggleExclusions),
            ) {
                Text(
                    text = stringResource(R.string.map_exclusions_toggle),
                    style = MaterialTheme.typography.labelMedium,
                    color = redFg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onlineCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        shadowElevation = 3.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(LocalExtraColors.current.success),
                            )
                            Text(
                                text = "$onlineCount",
                                style = NumberStyle.Small,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(Dimens.MinTouch)
                        .clickable(onClick = onLocateMe),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            DontStopIcons.Pin,
                            contentDescription = stringResource(R.string.map_locate_me),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
private fun IdleRunDock(
    starting: Boolean,
    isSignedIn: Boolean,
    error: com.dontstop.qalarun.ui.UiError?,
    onStart: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (error != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 4.dp,
            ) {
                Box(Modifier.padding(12.dp)) { ErrorText(error) }
            }
        }
        Button(
            onClick = onStart,
            enabled = !starting,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.RunTouch),
        ) {
            if (starting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = stringResource(
                    if (isSignedIn) R.string.run_start else R.string.action_sign_in,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun ActiveRunHud(
    state: RunUiState,
    onDropAnchor: () -> Unit,
    onFinish: () -> Unit,
    onAbandon: () -> Unit,
) {
    val extra = LocalExtraColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.loopReady) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extra.success.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = stringResource(R.string.run_loop_ready),
                        style = MaterialTheme.typography.labelLarge,
                        color = extra.success,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            if (state.error != null) {
                ErrorText(state.error)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.run_distance_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Formatters.distance(state.distanceM),
                        style = NumberStyle.Large,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.run_time_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Formatters.duration(state.elapsedSeconds),
                        style = NumberStyle.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.run_area_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Formatters.area(state.estimatedAreaM2),
                        style = NumberStyle.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onDropAnchor,
                    enabled = state.phase == RunPhase.Running && state.points.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.height(Dimens.RunTouch),
                ) {
                    Text(stringResource(R.string.run_anchor_flag))
                }

                Button(
                    onClick = onFinish,
                    enabled = state.phase == RunPhase.Running,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(Dimens.RunTouch),
                ) {
                    Text(
                        text = stringResource(
                            if (state.phase == RunPhase.Finishing) R.string.run_checking else R.string.run_finish,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }

                TextButton(
                    onClick = onAbandon,
                    enabled = state.phase == RunPhase.Running,
                    modifier = Modifier.height(Dimens.RunTouch),
                ) {
                    Text(
                        text = stringResource(R.string.run_abandon),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun RunResultDialog(
    result: RunResultResponse,
    onDismiss: () -> Unit,
) {
    val accepted = result.status == "accepted"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(if (accepted) R.string.run_captured_title else R.string.run_rejected_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (accepted) {
                    Text(
                        text = Formatters.area(result.awardedAreaM2 ?: 0.0),
                        style = NumberStyle.Display,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (result.distanceM != null) {
                        Text(
                            text = "${stringResource(R.string.run_distance_label)}: ${Formatters.distance(result.distanceM)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (result.rankBefore != null && result.rankAfter != null) {
                        Text(
                            text = "#${result.rankBefore} → #${result.rankAfter}",
                            style = NumberStyle.Medium,
                            color = LocalExtraColors.current.success,
                        )
                    }
                } else {
                    Text(
                        text = result.reason ?: stringResource(R.string.error_unexpected),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}
