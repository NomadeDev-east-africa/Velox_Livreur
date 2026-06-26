package com.example.velox_livreur.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.android.geometry.LatLng as MlLatLng

/**
 * Coordonnée géographique simple (équivalent du `LatLng` de l'app client Velox).
 */
data class LatLng(
    val latitude: Double,
    val longitude: Double,
)

/**
 * Tuiles raster CartoDB (identiques à l'app client `Velox_client`, sans clé API) :
 * `dark_all` en thème sombre, `light_all` en clair.
 */
private fun cartoStyleJson(dark: Boolean): String {
    val variant = if (dark) "dark_all" else "light_all"
    return """
    {
      "version": 8,
      "sources": {
        "carto": {
          "type": "raster",
          "tiles": [
            "https://a.basemaps.cartocdn.com/$variant/{z}/{x}/{y}@2x.png",
            "https://b.basemaps.cartocdn.com/$variant/{z}/{x}/{y}@2x.png",
            "https://c.basemaps.cartocdn.com/$variant/{z}/{x}/{y}@2x.png",
            "https://d.basemaps.cartocdn.com/$variant/{z}/{x}/{y}@2x.png"
          ],
          "tileSize": 512,
          "minzoom": 0,
          "maxzoom": 20,
          "attribution": "© OpenStreetMap © CARTO"
        }
      },
      "layers": [
        { "id": "background", "type": "background", "paint": { "background-color": "${if (dark) "#0E0E0E" else "#F5F5F5"}" } },
        { "id": "carto", "type": "raster", "source": "carto" }
      ]
    }
    """.trimIndent()
}

private const val ROUTE_SRC = "velox-route-src"
private const val ROUTE_LAYER = "velox-route-layer"
private const val POINTS_SRC = "velox-points-src"
private const val POINTS_LAYER = "velox-points-layer"

/**
 * Carte MapLibre intégrée à Compose (même design que l'app client Velox).
 * - [center] : point sur lequel la caméra est centrée (position du livreur).
 * - [routeStart]/[routeEnd] : si les deux sont fournis, trace une ligne + 2 marqueurs
 *   (départ vert = livreur, arrivée bleu = destination).
 * - [routePolyline] : tracé routier réel (OSRM) si disponible, sinon segment droit.
 * - [navigating] : active le mode navigation suivi (caméra rapprochée qui suit le livreur,
 *   orientée selon [bearing]). Désactivé → la caméra cadre le trajet complet.
 * - [bearing] : cap du livreur (degrés) utilisé pour orienter la caméra en navigation.
 */
@Composable
fun VeloxMap(
    center: LatLng?,
    modifier: Modifier = Modifier,
    zoom: Double = 14.0,
    routeStart: LatLng? = null,
    routeEnd: LatLng? = null,
    routePolyline: List<LatLng>? = null,
    navigating: Boolean = false,
    bearing: Float? = null,
    onMapReady: (MapLibreMap) -> Unit = {},
) {
    val darkTiles = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // Montage différé : placeholder léger puis montage de la MapView (init OpenGL coûteuse)
    // au frame suivant, pour ne pas bloquer la composition initiale.
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        mounted = true
    }
    Box(modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .background(if (darkTiles) Color(0xFF0E0E0E) else Color(0xFFF5F5F5)),
        )
        if (mounted) {
            VeloxMapContent(
                center = center,
                modifier = Modifier.fillMaxSize(),
                zoom = zoom,
                routeStart = routeStart,
                routeEnd = routeEnd,
                routePolyline = routePolyline,
                navigating = navigating,
                bearing = bearing,
                darkTiles = darkTiles,
                onMapReady = onMapReady,
            )
        }
    }
}

@Composable
private fun VeloxMapContent(
    center: LatLng?,
    modifier: Modifier,
    zoom: Double,
    routeStart: LatLng?,
    routeEnd: LatLng?,
    routePolyline: List<LatLng>?,
    navigating: Boolean,
    bearing: Float?,
    darkTiles: Boolean,
    onMapReady: (MapLibreMap) -> Unit,
) {
    val context = LocalContext.current
    val styleJson = remember(darkTiles) { cartoStyleJson(darkTiles) }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }
    var mlMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var mlStyle by remember { mutableStateOf<Style?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    AndroidView(
        factory = {
            mapView.getMapAsync { map ->
                map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
                    mlMap = map
                    style.addSource(GeoJsonSource(ROUTE_SRC))
                    style.addLayer(
                        LineLayer(ROUTE_LAYER, ROUTE_SRC).withProperties(
                            PropertyFactory.lineColor("#2D7FF9"),
                            PropertyFactory.lineWidth(4f),
                            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                        ),
                    )
                    style.addSource(GeoJsonSource(POINTS_SRC))
                    style.addLayer(
                        CircleLayer(POINTS_LAYER, POINTS_SRC).withProperties(
                            PropertyFactory.circleRadius(8f),
                            PropertyFactory.circleColor(Expression.get("color")),
                            PropertyFactory.circleStrokeColor("#FFFFFF"),
                            PropertyFactory.circleStrokeWidth(2.5f),
                        ),
                    )
                    mlStyle = style

                    center?.let {
                        map.cameraPosition = CameraPosition.Builder()
                            .target(MlLatLng(it.latitude, it.longitude)).zoom(zoom).build()
                    }
                    onMapReady(map)
                }
            }
            mapView
        },
        modifier = modifier,
    )

    // Cadrage de la caméra :
    // - Navigation active → suit le livreur, zoom rapproché, orienté selon le cap.
    // - Sinon → cadre le trajet complet (livreur + destination) si connu, sinon centre.
    LaunchedEffect(center, routeStart, routeEnd, navigating, bearing, mlMap) {
        val map = mlMap ?: return@LaunchedEffect
        val c = center
        if (navigating && c != null) {
            val pos = CameraPosition.Builder()
                .target(MlLatLng(c.latitude, c.longitude))
                .zoom(17.0)
                .tilt(50.0)
                .apply { bearing?.let { bearing(it.toDouble()) } }
                .build()
            map.animateCamera(CameraUpdateFactory.newCameraPosition(pos), 800)
            return@LaunchedEffect
        }

        val a = routeStart ?: c
        val b = routeEnd
        if (a != null && b != null) {
            val bounds = LatLngBounds.Builder()
                .include(MlLatLng(a.latitude, a.longitude))
                .include(MlLatLng(b.latitude, b.longitude))
                .build()
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 120), 600)
        } else if (c != null) {
            map.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(MlLatLng(c.latitude, c.longitude)).zoom(zoom).build(),
                ),
                600,
            )
        }
    }

    // Met à jour le tracé + marqueurs quand la route change.
    LaunchedEffect(routeStart, routeEnd, routePolyline, mlStyle) {
        val style = mlStyle ?: return@LaunchedEffect
        val routeSrc = style.getSourceAs<GeoJsonSource>(ROUTE_SRC)
        val pointsSrc = style.getSourceAs<GeoJsonSource>(POINTS_SRC)
        val s = routeStart
        val e = routeEnd
        val line: List<LatLng>? = when {
            routePolyline != null && routePolyline.size >= 2 -> routePolyline
            s != null && e != null -> listOf(s, e)
            else -> null
        }
        routeSrc?.setGeoJson(
            if (line != null) {
                LineString.fromLngLats(line.map { Point.fromLngLat(it.longitude, it.latitude) })
            } else {
                LineString.fromLngLats(emptyList())
            },
        )
        if (s != null && e != null) {
            pointsSrc?.setGeoJson(
                FeatureCollection.fromFeatures(
                    listOf(
                        Feature.fromGeometry(Point.fromLngLat(s.longitude, s.latitude)).apply { addStringProperty("color", "#22C55E") },
                        Feature.fromGeometry(Point.fromLngLat(e.longitude, e.latitude)).apply { addStringProperty("color", "#2D7FF9") },
                    ),
                ),
            )
        } else {
            pointsSrc?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        }
    }
}
