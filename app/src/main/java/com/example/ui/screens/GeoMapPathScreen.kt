package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.DiagnosticReport
import com.example.data.model.PathHop
import com.example.data.model.UiState
import com.example.ui.theme.BorderBright
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldValid
import com.example.ui.theme.IndigoAi
import com.example.ui.theme.IndigoBg
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DiagnosticViewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

private val CartoDarkTileSource = XYTileSource(
    "CartoDarkMatter",
    0,
    19,
    256,
    ".png",
    arrayOf(
        "https://a.basemaps.cartocdn.com/dark_all/",
        "https://b.basemaps.cartocdn.com/dark_all/",
        "https://c.basemaps.cartocdn.com/dark_all/"
    ),
    "© OpenStreetMap contributors © CARTO"
)

@Composable
fun GeoMapPathScreen(
    diagnosticViewModel: DiagnosticViewModel,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToDashboard)

    val context = LocalContext.current
    val reportState by diagnosticViewModel.reportState.collectAsStateWithLifecycle()
    val gisState by diagnosticViewModel.gisAnalysisState.collectAsStateWithLifecycle()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
    }

    var useDarkTiles by remember { mutableStateOf(false) }
    var selectedHopNumber by remember { mutableStateOf<Int?>(null) }
    var focusRequestTick by remember { mutableIntStateOf(0) }
    var focusedHop by remember { mutableStateOf<PathHop?>(null) }

    val report = (reportState as? UiState.Success)?.data

    LaunchedEffect(report?.targetInput, report?.scannedAtMillis) {
        selectedHopNumber = report?.pathHops?.lastOrNull()?.hopNumber
        focusedHop = null
        focusRequestTick++
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.map_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = if (report != null) {
                            "${report.targetInput} · ${report.geoLocation.city}, ${report.geoLocation.country}"
                        } else {
                            "กรุณาสแกนเป้าหมายในหน้าวิเคราะห์ก่อน"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                IconButton(
                    onClick = {
                        if (!hasLocationPermission) {
                            locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        } else {
                            focusedHop = null
                            focusRequestTick++
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("map_location_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = stringResource(R.string.map_my_location),
                        tint = if (hasLocationPermission) EmeraldValid else CyanAccent
                    )
                }
            }
        }

        if (report != null) {
            // Tile Style Switcher (CartoDB Dark vs OpenStreetMap)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = useDarkTiles,
                        onClick = { useDarkTiles = true },
                        label = { Text(stringResource(R.string.map_style_dark)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.DarkMode,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElevatedSurface,
                            selectedLabelColor = CyanAccent,
                            selectedLeadingIconColor = CyanAccent,
                            containerColor = MidnightPanel,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = useDarkTiles,
                            borderColor = BorderHairline,
                            selectedBorderColor = CyanAccent.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("map_style_dark_chip")
                    )

                    FilterChip(
                        selected = !useDarkTiles,
                        onClick = { useDarkTiles = false },
                        label = { Text(stringResource(R.string.map_style_osm)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElevatedSurface,
                            selectedLabelColor = CyanAccent,
                            selectedLeadingIconColor = CyanAccent,
                            containerColor = MidnightPanel,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = !useDarkTiles,
                            borderColor = BorderHairline,
                            selectedBorderColor = CyanAccent.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("map_style_osm_chip")
                    )
                }
            }

            // Interactive OSMDroid Map Card
            item {
                Surface(
                    color = MidnightPanel,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderBright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                ) {
                    OsmDroidPathMapCard(
                        report = report,
                        useDarkTiles = useDarkTiles,
                        hasLocationPermission = hasLocationPermission,
                        selectedHopNumber = selectedHopNumber,
                        focusedHop = focusedHop,
                        focusRequestTick = focusRequestTick,
                        onSelectHop = { hop ->
                            selectedHopNumber = hop.hopNumber
                        },
                        onResetFocus = {
                            focusedHop = null
                            focusRequestTick++
                        }
                    )
                }
            }

            // Coordinate Summary Strip
            item {
                Surface(
                    color = MidnightPanel,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PinDrop,
                                contentDescription = "พิกัดเป้าหมาย",
                                tint = EmeraldValid
                            )
                            Column {
                                Text(
                                    text = "พิกัดเป้าหมาย (Lat, Long)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "%.5f, %.5f".format(
                                        report.geoLocation.latitude,
                                        report.geoLocation.longitude
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                    color = CyanAccent
                                )
                            }
                        }

                        Text(
                            text = "${report.pathHops.size} Hops",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            color = EmeraldValid
                        )
                    }
                }
            }

            // Maps Grounding GIS AI Card (gemini-4-hydrogen + Tool.googleMaps())
            item {
                Surface(
                    color = MidnightPanel,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, IndigoAi.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Gemini Maps Grounding",
                                tint = IndigoAi
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ผู้ช่วยวิเคราะห์พื้นที่ GIS (Maps Grounding)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "ใช้โมเดล Gemini + ข้อมูล Google Maps จริงผ่าน App Check",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Button(
                            onClick = { diagnosticViewModel.runGisAnalysis() },
                            enabled = gisState !is UiState.Loading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = IndigoAi,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("gis_analyze_button")
                        ) {
                            if (gisState is UiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onSecondary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("กำลังวิเคราะห์พิกัดและเส้นทาง...")
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Route,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.map_gis_analyze))
                            }
                        }

                        when (val ai = gisState) {
                            is UiState.Success -> {
                                Surface(
                                    color = IndigoBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, IndigoAi.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = ai.data,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                            is UiState.Error -> {
                                Surface(
                                    color = CrimsonBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = ai.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }

            // Hop List
            item {
                Surface(
                    color = MidnightPanel,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ลำดับพิกัดเส้นทาง (แตะเพื่อโฟกัสบนแผนที่)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        report.pathHops.forEach { hop ->
                            HopDetailRow(
                                hop = hop,
                                isSelected = selectedHopNumber == hop.hopNumber,
                                onClick = {
                                    selectedHopNumber = hop.hopNumber
                                    focusedHop = hop
                                    focusRequestTick++
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OsmDroidPathMapCard(
    report: DiagnosticReport,
    useDarkTiles: Boolean,
    hasLocationPermission: Boolean,
    selectedHopNumber: Int?,
    focusedHop: PathHop?,
    focusRequestTick: Int,
    onSelectHop: (PathHop) -> Unit,
    onResetFocus: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember(context) {
        val prefs = context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE)
        Configuration.getInstance().load(context.applicationContext, prefs)
        Configuration.getInstance().userAgentValue = context.packageName
        true
    }

    val mapView = remember(context) {
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 2.0
            maxZoomLevel = 18.0
            setTileSource(TileSourceFactory.MAPNIK)
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    LaunchedEffect(useDarkTiles) {
        mapView.setTileSource(if (useDarkTiles) CartoDarkTileSource else TileSourceFactory.MAPNIK)
        mapView.invalidate()
    }

    LaunchedEffect(report, selectedHopNumber, hasLocationPermission) {
        mapView.overlays.clear()

        val geoPoints = report.pathHops.map { GeoPoint(it.latitude, it.longitude) }
        if (geoPoints.size >= 2) {
            val polyline = Polyline(mapView).apply {
                setPoints(geoPoints)
                outlinePaint.color = android.graphics.Color.parseColor("#1A73E8")
                outlinePaint.strokeWidth = 6f
                isGeodesic = true
            }
            mapView.overlays.add(polyline)
        }

        report.pathHops.forEachIndexed { idx, hop ->
            val isDest = idx == report.pathHops.lastIndex
            val isSelected = hop.hopNumber == selectedHopNumber
            val marker = Marker(mapView).apply {
                position = GeoPoint(hop.latitude, hop.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = "#${hop.hopNumber} ${hop.label}"
                snippet = "${hop.ipOrAsn} • ${hop.organization}"
                icon = createPinDrawable(
                    context = context,
                    isDestination = isDest,
                    isSelected = isSelected
                )
                setOnMarkerClickListener { m, _ ->
                    onSelectHop(hop)
                    m.showInfoWindow()
                    mapView.controller.animateTo(m.position)
                    true
                }
            }
            mapView.overlays.add(marker)
        }

        if (hasLocationPermission) {
            val myLocationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(context), mapView)
            myLocationOverlay.enableMyLocation()
            mapView.overlays.add(myLocationOverlay)
        }

        mapView.invalidate()
    }

    LaunchedEffect(report.targetInput, report.scannedAtMillis, focusedHop, focusRequestTick) {
        mapView.post {
            val hopTarget = focusedHop
            if (hopTarget != null) {
                mapView.controller.animateTo(GeoPoint(hopTarget.latitude, hopTarget.longitude), 6.5, 450L)
            } else {
                val points = report.pathHops.map { GeoPoint(it.latitude, it.longitude) }
                if (points.size >= 2 && mapView.width > 0 && mapView.height > 0) {
                    val bbox = BoundingBox.fromGeoPoints(points)
                    if (bbox.latNorth - bbox.latSouth > 0.2 || bbox.lonEast - bbox.lonWest > 0.2) {
                        mapView.zoomToBoundingBox(bbox, true, 90)
                    } else {
                        mapView.controller.setZoom(5.5)
                        mapView.controller.animateTo(
                            GeoPoint(report.geoLocation.latitude, report.geoLocation.longitude)
                        )
                    }
                } else {
                    mapView.controller.setZoom(5.0)
                    mapView.controller.setCenter(
                        GeoPoint(report.geoLocation.latitude, report.geoLocation.longitude)
                    )
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .testTag("osm_map_view")
        )

        // Top-left live telemetry badge
        Surface(
            color = MidnightPanel.copy(alpha = 0.92f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                    text = if (useDarkTiles) "OpenStreetMap · Dark Tactical" else "OpenStreetMap · Standard",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanAccent
                )
                Text(
                    text = "${report.geoLocation.city}, ${report.geoLocation.country}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
            }
        }

        // Bottom-right zoom & recenter controls (48dp touch targets)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MidnightPanel.copy(alpha = 0.92f),
                shape = CircleShape,
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                IconButton(
                    onClick = { mapView.controller.zoomIn() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_zoom_in")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "ซูมเข้า",
                        tint = TextPrimary
                    )
                }
            }

            Surface(
                color = MidnightPanel.copy(alpha = 0.92f),
                shape = CircleShape,
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                IconButton(
                    onClick = { mapView.controller.zoomOut() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_zoom_out")
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "ซูมออก",
                        tint = TextPrimary
                    )
                }
            }

            Surface(
                color = MidnightPanel.copy(alpha = 0.92f),
                shape = CircleShape,
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f))
            ) {
                IconButton(
                    onClick = onResetFocus,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_recenter_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CenterFocusStrong,
                        contentDescription = stringResource(R.string.map_my_location),
                        tint = CyanAccent
                    )
                }
            }
        }
    }
}

private fun createPinDrawable(
    context: Context,
    isDestination: Boolean,
    isSelected: Boolean
): Drawable {
    val density = context.resources.displayMetrics.density
    val sizePx = ((if (isDestination) 34 else 26) * density).toInt().coerceAtLeast(24)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val center = sizePx / 2f

    val coreColor = if (isDestination) {
        android.graphics.Color.parseColor("#137333")
    } else {
        android.graphics.Color.parseColor("#1A73E8")
    }

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coreColor
        alpha = if (isSelected) 95 else 55
        style = Paint.Style.FILL
    }
    canvas.drawCircle(center, center, center * 0.92f, haloPaint)

    if (isSelected) {
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#202124")
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
        }
        canvas.drawCircle(center, center, center * 0.85f, ringPaint)
    }

    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = coreColor
        style = Paint.Style.FILL
    }
    canvas.drawCircle(center, center, center * 0.44f, corePaint)

    return BitmapDrawable(context.resources, bitmap)
}

@Composable
private fun HopDetailRow(
    hop: PathHop,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (isSelected) IndigoBg else ElevatedSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) CyanAccent.copy(alpha = 0.65f) else BorderHairline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("hop_row_${hop.hopNumber}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "#${hop.hopNumber}",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                color = CyanAccent
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${hop.label} · ${hop.ipOrAsn}",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = "%.4f, %.4f · %s".format(hop.latitude, hop.longitude, hop.organization),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Text(
                text = "${hop.estimatedRttMs} ms",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldValid
            )
        }
    }
}
