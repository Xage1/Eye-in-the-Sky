package ke.eyesky.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import android.hardware.camera2.CameraCharacteristics
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.tan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val NAIROBI_LAT = -1.2921
private const val NAIROBI_LON = 36.8219
private const val DEG = "°"

private val CARDINALS = arrayOf(
    "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
    "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"
)

// ---------------------------------------------------------------- data

class SkyStar(
    val hr: Int, val mag: Float, val ra: Double, val dec: Double,
    val name: String, val constellation: String
)

class SkyBody(val name: String, val az: Double, val alt: Double)

class Bodies(val planets: List<SkyBody>, val sats: List<SkyBody>, val iss: SkyBody?)

internal class Marker(val x: Float, val y: Float, val title: String, val detail: String, val kind: String = "")

private val VIEWABLE = setOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn", "uranus", "neptune", "star", "iss", "sat", "dso")

fun parseStars(j: JSONObject): List<SkyStar> {
    val arr = j.getJSONArray("stars")
    val names = j.optJSONObject("names")
    val out = ArrayList<SkyStar>(arr.length())
    for (i in 0 until arr.length()) {
        val r = arr.getJSONArray(i)
        val hr = r.getInt(0)
        val nm = names?.optJSONArray(hr.toString())
        out.add(
            SkyStar(
                hr, r.getDouble(1).toFloat(), r.getDouble(2), r.getDouble(3),
                nm?.optString(0).orEmpty(), nm?.optString(1).orEmpty()
            )
        )
    }
    return out
}

fun parseBodies(j: JSONObject): Bodies {
    fun list(key: String): List<SkyBody> {
        val a = j.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<SkyBody>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(SkyBody(o.optString("name"), o.optDouble("az"), o.optDouble("alt")))
        }
        return out
    }
    val iss = j.optJSONObject("iss")?.let {
        if (it.optBoolean("available")) SkyBody("ISS", it.optDouble("az"), it.optDouble("alt")) else null
    }
    return Bodies(list("planets"), list("satellites"), iss)
}

// ---------------------------------------------------------------- astronomy on the phone

/** Greenwich mean sidereal time in degrees (IAU 1982), same formula as the server. */
fun gmstDeg(nowMs: Long): Double {
    val jd = nowMs / 86400000.0 + 2440587.5
    val t = (jd - 2451545.0) / 36525.0
    val sec = 67310.54841 + (876600.0 * 3600.0 + 8640184.812866) * t + 0.093104 * t * t - 6.2e-6 * t * t * t
    return (((sec % 86400.0) + 86400.0) % 86400.0) / 240.0
}

/** Fill out[] with East/North/Up unit vectors for every star at the given time and place. */
fun starVectors(stars: List<SkyStar>, latDeg: Double, lonDeg: Double, nowMs: Long, out: FloatArray) {
    val lst = gmstDeg(nowMs) + lonDeg
    val phi = Math.toRadians(latDeg)
    val sp = sin(phi)
    val cp = cos(phi)
    for (i in stars.indices) {
        val s = stars[i]
        val h = Math.toRadians(lst - s.ra)
        val dec = Math.toRadians(s.dec)
        val cd = cos(dec)
        val sd = sin(dec)
        val sinAlt = (sd * sp + cd * cp * cos(h)).coerceIn(-1.0, 1.0)
        val ca = sqrt(1.0 - sinAlt * sinAlt)
        val az = atan2(-cd * sin(h), sd * cp - cd * sp * cos(h))
        out[3 * i] = (ca * sin(az)).toFloat()
        out[3 * i + 1] = (ca * cos(az)).toFloat()
        out[3 * i + 2] = sinAlt.toFloat()
    }
}

/** The camera: which way the phone's back points, and how world directions land on the screen. */
internal class Cam {
    var xe = 0f; var xn = 0f; var xu = 0f      // screen-right in world East/North/Up
    var ye = 0f; var yn = 0f; var yu = 0f      // screen-up
    var fe = 0f; var fn = 0f; var fu = 0f      // pointing direction (out of the back)
    var w = 1f; var h = 1f
    var halfH = 1f; var halfV = 1f
    var cosCull = 0f
    var outX = 0f; var outY = 0f
    var focal = 0f   // > 0: camera (pinhole) projection in pixels; 0: map (equidistant) projection

    /** rot is Android's rotation matrix (device -> East/North/Up); decl is magnetic declination in radians. */
    fun set(rot: FloatArray, decl: Double, fovHDeg: Float, width: Float, height: Float, focalPx: Float) {
        focal = focalPx
        val c = cos(decl).toFloat()
        val s = sin(decl).toFloat()
        xe = rot[0] * c + rot[3] * s; xn = -rot[0] * s + rot[3] * c; xu = rot[6]
        ye = rot[1] * c + rot[4] * s; yn = -rot[1] * s + rot[4] * c; yu = rot[7]
        fe = -rot[2] * c - rot[5] * s; fn = rot[2] * s - rot[5] * c; fu = -rot[8]
        w = width
        h = height
        halfH = Math.toRadians(fovHDeg / 2.0).toFloat()
        halfV = halfH * height / width
        val diag = sqrt(halfH * halfH + halfV * halfV) * 1.15f
        cosCull = cos(min(diag, 1.75f))
    }

    /** Project a unit vector. Returns false when it is outside the view; otherwise sets outX/outY. */
    fun project(te: Float, tn: Float, tu: Float): Boolean {
        val dot = te * fe + tn * fn + tu * fu
        if (focal > 0f) {
            if (dot < 0.08f) return false
            outX = w / 2f + focal * (te * xe + tn * xn + tu * xu) / dot
            outY = h / 2f - focal * (te * ye + tn * yn + tu * yu) / dot
            return outX > -60f && outX < w + 60f && outY > -60f && outY < h + 60f
        }
        if (dot < cosCull) return false
        val ang = acos(dot.coerceIn(-1f, 1f))
        val k = if (ang < 1e-4f) 1f else ang / sin(ang)
        val ax = k * (te * xe + tn * xn + tu * xu)
        val ay = k * (te * ye + tn * yn + tu * yu)
        outX = w / 2f + ax / halfH * (w / 2f)
        outY = h / 2f - ay / halfV * (h / 2f)
        return true
    }
}

/** Field of view (degrees) along the camera sensor's long axis, which is the screen height in portrait. */
@OptIn(ExperimentalCamera2Interop::class)
private fun cameraFovLongDeg(camera: Camera): Double? {
    return try {
        val c2 = Camera2CameraInfo.from(camera.cameraInfo)
        val size = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: return null
        val focal = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.firstOrNull() ?: return null
        var longMm = max(size.width, size.height).toDouble()
        val pix = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
        val act = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        if (pix != null && act != null) {
            longMm *= max(act.width(), act.height()).toDouble() / max(pix.width, pix.height)
        }
        val deg = Math.toDegrees(2.0 * atan(longMm / (2.0 * focal)))
        if (deg in 40.0..100.0) deg else null
    } catch (e: Exception) {
        null
    }
}

private fun enuE(altDeg: Double, azDeg: Double) = (cos(Math.toRadians(altDeg)) * sin(Math.toRadians(azDeg))).toFloat()
private fun enuN(altDeg: Double, azDeg: Double) = (cos(Math.toRadians(altDeg)) * cos(Math.toRadians(azDeg))).toFloat()
private fun enuU(altDeg: Double) = sin(Math.toRadians(altDeg)).toFloat()

// ---------------------------------------------------------------- the screen

@Composable
fun SkyScreen(onBack: () -> Unit, onOpenObject: (String, String, String) -> Unit) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    BackHandler(onBack = onBack)

    val ink = MaterialTheme.colorScheme.onBackground
    val gold = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.colorScheme.secondary
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val bg = MaterialTheme.colorScheme.background
    val card = MaterialTheme.colorScheme.surface

    var lat by remember { mutableStateOf<Double?>(null) }
    var lon by remember { mutableStateOf<Double?>(null) }
    androidx.compose.runtime.SideEffect {
        lat?.let { Where.lat = it }
        lon?.let { Where.lon = it }
    }
    var altM by remember { mutableStateOf(0.0) }
    var locNote by remember { mutableStateOf("Locating...") }
    var stars by remember { mutableStateOf<List<SkyStar>>(emptyList()) }
    var bodies by remember { mutableStateOf(Bodies(emptyList(), emptyList(), null)) }
    var status by remember { mutableStateOf("Loading the sky...") }
    var hud by remember { mutableStateOf("") }
    var fov by remember { mutableStateOf(65f) }
    var declDeg by remember { mutableStateOf(0.0) }
    val alignPrefs = remember { ctx.getSharedPreferences("eyesky", Context.MODE_PRIVATE) }
    var alignDeg by remember { mutableStateOf(alignPrefs.getFloat("align_offset", 0f).toDouble()) }
    val pointAt = remember { DoubleArray(2) }
    var selected by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var hasSensor by remember { mutableStateOf(true) }
    val rot = remember { floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f) }

    var camGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var arOn by remember { mutableStateOf(camGranted) }
    var camReady by remember { mutableStateOf(false) }
    var fovLongDeg by remember { mutableStateOf(68.0) }
    var arZoom by remember { mutableStateOf(1f) }
    val camRef = remember { arrayOfNulls<Camera>(1) }
    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        camGranted = ok
        if (ok) arOn = true
    }
    val arActive = arOn && camGranted && camReady

    DisposableEffect(arOn) {
        onDispose {
            if (camRef[0] != null) {
                camRef[0] = null
                camReady = false
                try {
                    ProcessCameraProvider.getInstance(ctx).get().unbindAll()
                } catch (e: Exception) { }
            }
        }
    }

    val vec = remember(stars) { FloatArray(stars.size * 3) }
    val px = remember(stars) { FloatArray(stars.size) }
    val py = remember(stars) { FloatArray(stars.size) }
    val vis = remember(stars) { BooleanArray(stars.size) }
    val markers = remember { ArrayList<Marker>() }
    val deep = remember { DeepSkyState(ctx.applicationContext) }
    var showDeep by remember { mutableStateOf(alignPrefs.getBoolean("deep_on", true)) }
    var showMw by remember { mutableStateOf(alignPrefs.getBoolean("mw_on", true)) }
    var premium by remember { mutableStateOf(Premium.active) }
    var showSearch by remember { mutableStateOf(false) }
    var offer by remember { mutableStateOf<TravelOffer?>(null) }
    var target by remember { mutableStateOf<SkyTarget?>(null) }
    var virtName by remember { mutableStateOf<String?>(null) }
    val realPos = remember { DoubleArray(2) }
    var realManual by remember { mutableStateOf(false) }
    var realNote by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { Premium.refresh(); premium = Premium.active }
    var timeOffsetMs by remember { mutableStateOf(0L) }
    var showTime by remember { mutableStateOf(false) }
    fun skyNow(): Long = System.currentTimeMillis() + timeOffsetMs
    val cam = remember { Cam() }
    val textPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }

    // ---- location
    val listenerRef = remember { arrayOfNulls<LocationListener>(1) }

    val locPrefs = remember { ctx.getSharedPreferences("eyesky", Context.MODE_PRIVATE) }
    var accM by remember { mutableStateOf(Float.MAX_VALUE) }
    var manual by remember { mutableStateOf(locPrefs.getBoolean("loc_manual", false)) }
    var showManual by remember { mutableStateOf(false) }
    var showWeather by remember { mutableStateOf(false) }
    val conData = remember { loadConData(ctx) }
    var showLines by remember { mutableStateOf(locPrefs.getBoolean("con_lines", true)) }
    var manLat by remember { mutableStateOf("") }
    var manLon by remember { mutableStateOf("") }
    var manErr by remember { mutableStateOf("") }

    fun saveLoc(la: Double, lo: Double, al: Double, isManual: Boolean) {
        locPrefs.edit()
            .putString("loc_lat", la.toString())
            .putString("loc_lon", lo.toString())
            .putString("loc_alt", al.toString())
            .putBoolean("loc_manual", isManual)
            .apply()
    }

    fun applyLocation(l: Location) {
        if (manual) return
        val acc = if (l.hasAccuracy()) l.accuracy else 5000f
        val cl = lat
        val co = lon
        if (cl != null && co != null) {
            val res = FloatArray(1)
            Location.distanceBetween(cl, co, l.latitude, l.longitude, res)
            val moved = res[0]
            // keep a better fix unless we have really moved
            if (accM != Float.MAX_VALUE && acc > accM && moved < maxOf(accM, 100f)) return
            // small moves: do NOT touch lat/lon (changing them reloads the whole sky)
            if (moved < 50f) {
                if (acc < accM * 0.7f) {
                    accM = acc
                    locNote = if (acc <= 100f) "GPS \u00b1" + acc.roundToInt() + " m"
                    else "Approx \u00b1" + acc.roundToInt() + " m - tap to set exactly"
                }
                return
            }
        }
        lat = l.latitude
        lon = l.longitude
        val alt = if (l.hasAltitude()) l.altitude else 0.0
        altM = alt
        accM = acc
        saveLoc(l.latitude, l.longitude, alt, false)
        locNote = if (acc <= 100f) "GPS \u00b1" + acc.roundToInt() + " m"
        else "Approx \u00b1" + acc.roundToInt() + " m - tap to set exactly"
        if (acc <= 25f) {
            // precise enough: stop listening so the app stops redrawing and saves battery
            listenerRef[0]?.let {
                try { (ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(it) } catch (e: Exception) { }
            }
        }
    }

    fun loadSaved() {
        val sl = locPrefs.getString("loc_lat", null)?.toDoubleOrNull()
        val so = locPrefs.getString("loc_lon", null)?.toDoubleOrNull()
        if (sl != null && so != null && lat == null) {
            lat = sl
            lon = so
            altM = locPrefs.getString("loc_alt", null)?.toDoubleOrNull() ?: 0.0
            locNote = if (manual) "Manual location" else "Last known - updating"
        }
    }

    @SuppressLint("MissingPermission")
    fun startLocation() {
        if (manual) return
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val last = listOf(
            LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (e: Exception) { null } }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 10 * 60 * 1000L) applyLocation(last)
        listenerRef[0]?.let { try { lm.removeUpdates(it) } catch (e: Exception) { } }
        val l = object : LocationListener {
            override fun onLocationChanged(loc: Location) { applyLocation(loc) }
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        listenerRef[0] = l
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            try {
                if (lm.isProviderEnabled(p)) lm.requestLocationUpdates(p, 5000L, 10f, l, Looper.getMainLooper())
            } catch (e: Exception) { }
        }
    }

    fun hasLocPerm(): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasLocPerm()) {
            startLocation()
        } else if (lat == null) {
            locNote = "Location off - tap to set"
            showManual = true
        }
    }

    LaunchedEffect(Unit) {
        loadSaved()
        if (!manual) {
            if (hasLocPerm()) startLocation()
            // ask for PRECISE even if approximate was already granted
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            delay(15000)
            if (lat == null) {
                locNote = "No GPS fix - tap to set"
                showManual = true
            }
        }
    }

    if (showManual) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showManual = false },
            title = { Text("Set your location") },
            text = {
                Column {
                    Text("Enter your exact coordinates (decimal degrees, e.g. -1.2921 and 36.8219). South and West are negative.")
                    androidx.compose.material3.OutlinedTextField(
                        value = manLat, onValueChange = { manLat = it; manErr = "" },
                        label = { Text("Latitude") }, singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = manLon, onValueChange = { manLon = it; manErr = "" },
                        label = { Text("Longitude") }, singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
                    )
                    if (manErr.isNotEmpty()) Text(manErr, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = {
                        manual = false
                        saveLoc(lat ?: 0.0, lon ?: 0.0, altM, false)
                        locPrefs.edit().remove("loc_lat").remove("loc_lon").putBoolean("loc_manual", false).apply()
                        accM = Float.MAX_VALUE
                        locNote = "Locating..."
                        showManual = false
                        if (hasLocPerm()) startLocation()
                        else permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }) { Text("Use GPS") }
                    TextButton(onClick = {
                        try {
                            ctx.startActivity(android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + ctx.packageName)))
                        } catch (e: Exception) { }
                    }) { Text("Open app settings (allow precise)") }
                    TextButton(onClick = {
                        manual = true
                        lat = NAIROBI_LAT; lon = NAIROBI_LON; altM = 1795.0; accM = 0f
                        saveLoc(NAIROBI_LAT, NAIROBI_LON, 1795.0, true)
                        locNote = "Manual: Nairobi"
                        showManual = false
                    }) { Text("Use Nairobi") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val la = manLat.trim().replace(',', '.').toDoubleOrNull()
                    val lo = manLon.trim().replace(',', '.').toDoubleOrNull()
                    if (la == null || lo == null || la < -90.0 || la > 90.0 || lo < -180.0 || lo > 180.0) {
                        manErr = "Enter valid numbers (lat -90..90, lon -180..180)"
                    } else {
                        manual = true
                        lat = la; lon = lo; accM = 0f
                        saveLoc(la, lo, altM, true)
                        locNote = "Manual location"
                        showManual = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showManual = false }) { Text("Cancel") } }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            listenerRef[0]?.let {
                try {
                    (ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(it)
                } catch (e: Exception) { }
            }
        }
    }

    LaunchedEffect(lat, lon, virtName) {
        // the phone's compass lives at the real place, even while we look at the sky from a virtual one
        val la = if (virtName != null) realPos[0] else lat
        val lo = if (virtName != null) realPos[1] else lon
        if (la != null && lo != null) {
            declDeg = GeomagneticField(
                la.toFloat(), lo.toFloat(), altM.toFloat(), System.currentTimeMillis()
            ).declination.toDouble()
        }
    }

    // ---- orientation sensor
    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensor == null) {
            hasSensor = false
            onDispose { }
        } else {
            val l = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(rot, e.values)
                    val d = Math.toRadians(declDeg + alignDeg)
                    val c = cos(d).toFloat()
                    val s = sin(d).toFloat()
                    val fe = -rot[2] * c - rot[5] * s
                    val fn = rot[2] * s - rot[5] * c
                    val fu = -rot[8]
                    val alt = Math.toDegrees(asin(fu.coerceIn(-1f, 1f).toDouble()))
                    var az = Math.toDegrees(atan2(fe.toDouble(), fn.toDouble()))
                    if (az < 0) az += 360.0
                    pointAt[0] = az
                    pointAt[1] = alt
                    val name = CARDINALS[((az + 11.25) / 22.5).toInt() % 16]
                    val text = name + " " + az.roundToInt() + DEG + "   ·   alt " + alt.roundToInt() + DEG
                    if (text != hud) hud = text
                    tick++
                }
                override fun onAccuracyChanged(s: Sensor?, a: Int) {}
            }
            sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_GAME)
            onDispose { sm.unregisterListener(l) }
        }
    }

    // ---- sky data: stars once, moving bodies every 10 s
    LaunchedEffect(lat, lon) {
        val la = lat
        val lo = lon
        if (la != null && lo != null) {
            var needStars = true
            while (true) {
                try {
                    val j = Api.dome(la, lo, needStars)
                    if (needStars) {
                        stars = withContext(Dispatchers.Default) { parseStars(j) }
                        needStars = false
                        status = ""
                    }
                    bodies = parseBodies(j)
                } catch (e: Exception) {
                    if (stars.isEmpty()) status = "Cannot reach the server. Is the USB cable connected?"
                }
                delay(if (needStars) 4000L else 10000L)
            }
        }
    }

    // ---- star positions follow the clock (Earth turns 15 degrees an hour)
    LaunchedEffect(stars, lat, lon) {
        val la = lat
        val lo = lon
        if (la != null && lo != null && stars.isNotEmpty()) {
            while (true) {
                starVectors(stars, la, lo, skyNow(), vec)
                delay(1000)
            }
        }
    }

    LaunchedEffect(lat, lon) {
        val la = lat
        val lo = lon
        if (la != null && lo != null) {
            while (true) {
                deep.update(la, lo, skyNow())
                delay(1000)
            }
        }
    }

    fun enterVirtual(name: String, la: Double, lo: Double) {
        if (virtName == null) {
            realPos[0] = lat ?: 0.0
            realPos[1] = lon ?: 0.0
            realManual = manual
            realNote = locNote
        }
        virtName = name
        manual = true
        lat = la
        lon = lo
        locNote = "Virtual location: " + name
        bodies = Bodies(emptyList(), emptyList(), null)
    }

    fun leaveVirtual() {
        if (virtName == null) return
        virtName = null
        manual = realManual
        lat = realPos[0]
        lon = realPos[1]
        locNote = realNote
        bodies = Bodies(emptyList(), emptyList(), null)
        target = null
    }

    fun handlePick(h: SkyHit) {
        val la = lat
        val lo = lon
        if (la == null || lo == null) return
        val now = System.currentTimeMillis()
        var ra = h.ra
        var dec = h.dec
        var cur: AltAz? = null
        if (h.bodyName != null) {
            val all = ArrayList<SkyBody>(bodies.planets)
            all.addAll(bodies.sats)
            bodies.iss?.let { all.add(it) }
            val b = all.firstOrNull { it.name.equals(h.bodyName, ignoreCase = true) }
            if (b != null) {
                cur = AltAz(b.alt, b.az)
                val rd = raDecOf(b.alt, b.az, la, lo, now)
                ra = rd[0]
                dec = rd[1]
            }
        }
        if (cur == null && ra != null && dec != null) cur = altAzOf(ra, dec, la, lo, skyNow())
        val tg = SkyTarget(h.title, h.kind, ra, dec, h.bodyName)
        if (cur == null) {
            android.widget.Toast.makeText(ctx, h.title + " is not above your horizon right now.", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        if (cur.alt >= 3.0) {
            target = tg
            selected = Triple(h.title, h.subtitle + "\nalt " + cur.alt.roundToInt() + DEG + "   az " + cur.az.roundToInt() + DEG, h.kind)
        } else if (h.isSat || ra == null || dec == null) {
            android.widget.Toast.makeText(
                ctx, h.title + " moves fast and is below your horizon now. Search again when it is above.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        } else {
            val needDark = h.bodyName?.equals("sun", ignoreCase = true) != true
            offer = TravelOffer(tg, SkyTravel.plansFor(ra, dec, skyNow(), needDark))
        }
    }

    // while time-travelling the live planets, Sun, Moon and satellites would be wrong, so they are not drawn
    val shownBodies = if (timeOffsetMs != 0L) Bodies(emptyList(), emptyList(), null) else bodies

    Box(Modifier.fillMaxSize().background(if (arActive) Color.Transparent else bg)) {
        if (arOn && camGranted) {
            AndroidView(
                factory = { c ->
                    PreviewView(c).also { pv ->
                        pv.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        val future = ProcessCameraProvider.getInstance(c)
                        future.addListener({
                            try {
                                val provider = future.get()
                                val preview = Preview.Builder().build()
                                preview.setSurfaceProvider(pv.surfaceProvider)
                                provider.unbindAll()
                                val camera = provider.bindToLifecycle(
                                    ctx as ComponentActivity, CameraSelector.DEFAULT_BACK_CAMERA, preview
                                )
                                camRef[0] = camera
                                cameraFovLongDeg(camera)?.let { fovLongDeg = it }
                                camReady = true
                            } catch (e: Exception) {
                                camReady = false
                                status = "Camera unavailable: " + e.message
                            }
                        }, ContextCompat.getMainExecutor(c))
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(stars) {
                    detectTapGestures { pos ->
                        val thr = 44f * density
                        var best = Float.MAX_VALUE
                        var title = ""
                        var detail = ""
                        var kind = ""
                        for (m in markers) {
                            val d = hypot(m.x - pos.x, m.y - pos.y)
                            if (d < thr && d < best) { best = d; title = m.title; detail = m.detail; kind = m.kind }
                        }
                        for (i in stars.indices) {
                            if (!vis[i]) continue
                            val s = stars[i]
                            val d = hypot(px[i] - pos.x, py[i] - pos.y) - max(0f, 6f - s.mag) * 1.5f
                            if (d < thr * 0.6f && d < best) {
                                best = d
                                kind = "star:" + s.hr
                                title = if (s.name.isNotEmpty()) s.name else "HR " + s.hr
                                val alt = Math.toDegrees(asin(vec[3 * i + 2].toDouble())).roundToInt()
                                var az = Math.toDegrees(atan2(vec[3 * i].toDouble(), vec[3 * i + 1].toDouble()))
                                if (az < 0) az += 360.0
                                detail = (if (s.constellation.isNotEmpty()) s.constellation + "  ·  " else "") +
                                    "magnitude " + s.mag + "\nalt " + alt + DEG + "   az " + az.roundToInt() + DEG
                            }
                        }
                        // tap the same object again to close the card
                        selected = if (best < Float.MAX_VALUE && selected?.first != title) Triple(title, detail, kind) else null
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (arOn && camGranted && camReady) {
                            val maxZ = camRef[0]?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1f
                            arZoom = (arZoom * zoom).coerceIn(1f, min(maxZ, 8f))
                            camRef[0]?.cameraControl?.setZoomRatio(arZoom)
                        } else {
                            fov = (fov / zoom).coerceIn(25f, 100f)
                        }
                    }
                }
        ) {
            @Suppress("UNUSED_VARIABLE")
            val frame = tick
            val w = size.width
            val h = size.height
            val focal = if (arActive) (h / 2f) / tan(Math.toRadians(fovLongDeg / 2.0)).toFloat() * arZoom else 0f
            cam.set(rot, Math.toRadians(declDeg + alignDeg), fov, w, h, focal)
            if (arActive) drawRect(Color.Black.copy(alpha = 0.2f))
            markers.clear()

            // horizon
            var prevOk = false
            var pxPrev = 0f
            var pyPrev = 0f
            for (a in 0..72) {
                val az = Math.toRadians(a * 5.0)
                val ok = cam.project(sin(az).toFloat(), cos(az).toFloat(), 0f)
                if (ok && prevOk) {
                    drawLine(
                        dim.copy(alpha = 0.55f), Offset(pxPrev, pyPrev), Offset(cam.outX, cam.outY),
                        strokeWidth = 1.5f * density
                    )
                }
                prevOk = ok
                pxPrev = cam.outX
                pyPrev = cam.outY
            }

            textPaint.textAlign = android.graphics.Paint.Align.CENTER
            textPaint.isFakeBoldText = true
            textPaint.color = gold.toArgb()
            textPaint.textSize = 16f * density
            for (k in 0 until 8) {
                val az = Math.toRadians(k * 45.0)
                if (cam.project(sin(az).toFloat(), cos(az).toFloat(), 0f)) {
                    textPaint.textSize = (if (k % 2 == 0) 18f else 12f) * density
                    drawContext.canvas.nativeCanvas.drawText(CARDINALS[k * 2], cam.outX, cam.outY - 8f * density, textPaint)
                }
            }

            // daylight sky: tint the map as the Sun climbs (never over the camera view)
            val sunB = shownBodies.planets.firstOrNull { it.name.equals("sun", ignoreCase = true) }
            val laS = lat
            val loS = lon
            val day: Float = if (arOn) 0f
            else if (timeOffsetMs != 0L && laS != null && loS != null) ((sunAltitude(laS, loS, skyNow()) + 12.0) / 18.0).coerceIn(0.0, 1.0).toFloat()
            else if (sunB == null) 0f
            else ((sunB.alt + 12.0) / 18.0).coerceIn(0.0, 1.0).toFloat()
            if (day > 0f) {
                drawRect(Color(0xFF2F6FB8).copy(alpha = 0.38f * day))
            }

            if (showMw && !arActive) drawMilkyWay(deep, cam, day)
            if (showDeep) drawDeepSky(deep, cam, day, arActive, density, textPaint, markers)

            // constellation lines and names
            val cd0 = conData
            val laL = lat
            val loL = lon
            if (showLines && cd0 != null && laL != null && loL != null) {
                conVectors(cd0, laL, loL, skyNow())
                val cv = cd0.vec
                java.util.Arrays.fill(cd0.sumX, 0f)
                java.util.Arrays.fill(cd0.sumY, 0f)
                java.util.Arrays.fill(cd0.cnt, 0)
                val lineCol = cyan.copy(alpha = 0.38f)
                for (sg in cd0.segStart.indices) {
                    val st = cd0.segStart[sg]
                    val ln = cd0.segLen[sg]
                    val ci = cd0.conOf[sg]
                    var have = false
                    var ppx = 0f
                    var ppy = 0f
                    for (k in 0 until ln) {
                        val pi = st + k
                        val tu = cv[3 * pi + 2]
                        if (tu < 0f || !cam.project(cv[3 * pi], cv[3 * pi + 1], tu)) {
                            have = false
                            continue
                        }
                        val cx = cam.outX
                        val cy = cam.outY
                        if (have) drawLine(lineCol, Offset(ppx, ppy), Offset(cx, cy), strokeWidth = 1.3f * density)
                        ppx = cx
                        ppy = cy
                        have = true
                        cd0.sumX[ci] += cx
                        cd0.sumY[ci] += cy
                        cd0.cnt[ci] += 1
                    }
                }
            }

            // stars
            val n = stars.size
            for (i in 0 until n) {
                val te = vec[3 * i]
                val tn = vec[3 * i + 1]
                val tu = vec[3 * i + 2]
                if (tu < 0f || (te == 0f && tn == 0f && tu == 0f) || !cam.project(te, tn, tu)) {
                    vis[i] = false
                    continue
                }
                val m = stars[i].mag
                if (day > 0f && m > 6.5f - 2f * day) { vis[i] = false; continue }
                val r = max(0.7f, 3.4f - 0.45f * m) * density
                val a = (1.0f - 0.09f * m).coerceIn(0.35f, 1f)
                if (m < 1.0f) {
                    drawCircle(ink.copy(alpha = 0.12f), r * 2.4f, Offset(cam.outX, cam.outY))
                }
                drawCircle(ink.copy(alpha = a), r, Offset(cam.outX, cam.outY))
                px[i] = cam.outX
                py[i] = cam.outY
                vis[i] = true
            }

            // names of the brightest stars
            textPaint.isFakeBoldText = false
            textPaint.textAlign = android.graphics.Paint.Align.LEFT
            textPaint.textSize = 12f * density
            textPaint.color = ink.copy(alpha = 0.8f).toArgb()
            for (i in 0 until n) {
                val s = stars[i]
                if (vis[i] && s.mag <= 2.3f && s.name.isNotEmpty() &&
                    !(py[i] < 140f * density && px[i] > w * 0.2f && px[i] < w * 0.8f)
                ) {
                    drawContext.canvas.nativeCanvas.drawText(
                        s.name, px[i] + 8f * density, py[i] - 6f * density, textPaint
                    )
                }
            }

            // constellation names (after star names, so we can keep clear of them)
            if (showLines && cd0 != null) {
                textPaint.textAlign = android.graphics.Paint.Align.CENTER
                textPaint.isFakeBoldText = false
                textPaint.textSize = 11f * density
                textPaint.color = cyan.copy(alpha = 0.6f).toArgb()
                for (ci in cd0.names.indices) {
                    val c = cd0.cnt[ci]
                    if (c < 3) continue
                    val lx = cd0.sumX[ci] / c
                    var ly = cd0.sumY[ci] / c
                    var hit = false
                    for (i in 0 until n) {
                        if (vis[i] && stars[i].mag <= 2.3f && stars[i].name.isNotEmpty() &&
                            kotlin.math.abs(px[i] + 30f * density - lx) < 70f * density &&
                            kotlin.math.abs(py[i] - ly) < 14f * density
                        ) { hit = true; break }
                    }
                    if (hit) ly += 20f * density
                    drawContext.canvas.nativeCanvas.drawText(cd0.names[ci].uppercase(), lx, ly, textPaint)
                }
            }

            // Sun, Moon and planets
            for (b in shownBodies.planets) {
                if (b.alt < -1.0 || !cam.project(enuE(b.alt, b.az), enuN(b.alt, b.az), enuU(b.alt))) continue
                val lname = b.name.lowercase()
                val rad: Float
                val col: Color
                when (lname) {
                    "sun" -> { rad = 11f; col = Color(0xFFFFD27A) }
                    "moon" -> { rad = 9f; col = Color(0xFFF2EFE4) }
                    else -> { rad = 5f; col = gold }
                }
                val label = b.name.replaceFirstChar { it.uppercase() }
                drawCircle(col.copy(alpha = 0.18f), rad * 2.2f * density, Offset(cam.outX, cam.outY))
                drawCircle(col, rad * density, Offset(cam.outX, cam.outY))
                textPaint.textAlign = android.graphics.Paint.Align.LEFT
                textPaint.isFakeBoldText = false
                textPaint.textSize = 12f * density
                textPaint.color = col.toArgb()
                val plx = cam.outX + (rad + 5f) * density
                var ply = cam.outY - 4f * density
                for (i in 0 until n) {
                    if (vis[i] && stars[i].mag <= 2.3f && stars[i].name.isNotEmpty() &&
                        kotlin.math.abs(px[i] + 8f * density - plx) < 70f * density &&
                        kotlin.math.abs(py[i] - 6f * density - ply) < 12f * density
                    ) { ply += 16f * density; break }
                }
                drawContext.canvas.nativeCanvas.drawText(label, plx, ply, textPaint)
                markers.add(
                    Marker(cam.outX, cam.outY, label,
                        (if (lname == "sun" || lname == "moon") "" else "Planet\n") +
                            "alt " + b.alt.roundToInt() + DEG + "   az " + b.az.roundToInt() + DEG, lname)
                )
            }

            // satellites and the ISS (cyan = moving, live)
            for (s in shownBodies.sats) {
                if (s.alt < 0.0 || !cam.project(enuE(s.alt, s.az), enuN(s.alt, s.az), enuU(s.alt))) continue
                drawCircle(cyan, 2.4f * density, Offset(cam.outX, cam.outY))
                markers.add(
                    Marker(cam.outX, cam.outY, s.name,
                        "Satellite\nalt " + s.alt.roundToInt() + DEG + "   az " + s.az.roundToInt() + DEG, "sat:" + s.name)
                )
            }
            shownBodies.iss?.let { s ->
                if (s.alt >= 0.0 && cam.project(enuE(s.alt, s.az), enuN(s.alt, s.az), enuU(s.alt))) {
                    drawCircle(cyan.copy(alpha = 0.2f), 14f * density, Offset(cam.outX, cam.outY))
                    drawCircle(cyan, 7f * density, Offset(cam.outX, cam.outY), style = Stroke(2f * density))
                    drawCircle(cyan, 2.6f * density, Offset(cam.outX, cam.outY))
                    textPaint.color = cyan.toArgb()
                    drawContext.canvas.nativeCanvas.drawText(
                        "ISS", cam.outX + 12f * density, cam.outY - 4f * density, textPaint
                    )
                    markers.add(
                        Marker(cam.outX, cam.outY, "International Space Station",
                            "alt " + s.alt.roundToInt() + DEG + "   az " + s.az.roundToInt() + DEG, "iss")
                    )
                }
            }

            target?.let { tg ->
                val laG = lat
                val loG = lon
                if (laG != null && loG != null) drawTargetGuide(tg, bodies, laG, loG, cam, density, gold, textPaint, skyNow())
            }

            // centre reticle
            drawCircle(ink.copy(alpha = 0.3f), 18f * density, Offset(w / 2f, h / 2f), style = Stroke(1.2f * density))
        }

        // soft shade behind the top bar so buttons stay readable
        Box(
            Modifier.fillMaxWidth().height(170.dp).background(
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xCC050816), Color.Transparent))
            )
        )
        // top bar
        Column(Modifier.fillMaxWidth().systemBarsPadding().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Back", color = ink, maxLines = 1, softWrap = false) }
            Spacer(Modifier.weight(1f))
            if (alignDeg != 0.0) {
                TextButton(onClick = {
                    alignDeg = 0.0
                    alignPrefs.edit().putFloat("align_offset", 0f).apply()
                    android.widget.Toast.makeText(ctx, "Alignment reset", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("Reset", color = dim, maxLines = 1, softWrap = false) }
            }
            TextButton(onClick = {
                // Put the centre cross on the Sun, Moon or a bright planet, then tap Align.
                val pa = pointAt[0]
                val pl = pointAt[1]
                var best: SkyBody? = null
                var bestD = 1e9
                for (b in shownBodies.planets) {
                    if (b.alt < 3.0) continue
                    val c = sin(Math.toRadians(pl)) * sin(Math.toRadians(b.alt)) +
                        cos(Math.toRadians(pl)) * cos(Math.toRadians(b.alt)) * cos(Math.toRadians(b.az - pa))
                    val dd = Math.toDegrees(acos(c.coerceIn(-1.0, 1.0)))
                    if (dd < bestD) { bestD = dd; best = b }
                }
                val tgt = best
                if (tgt == null || bestD > 40.0) {
                    android.widget.Toast.makeText(
                        ctx, "Point the centre cross at the Sun, Moon or a bright planet, then tap Align",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                } else {
                    var delta = tgt.az - pa
                    while (delta > 180.0) delta -= 360.0
                    while (delta < -180.0) delta += 360.0
                    alignDeg += delta
                    while (alignDeg > 180.0) alignDeg -= 360.0
                    while (alignDeg < -180.0) alignDeg += 360.0
                    alignPrefs.edit().putFloat("align_offset", alignDeg.toFloat()).apply()
                    android.widget.Toast.makeText(
                        ctx, "Aligned to " + tgt.name + " (" + (if (delta >= 0) "+" else "") + delta.roundToInt() + DEG + ")",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }) { Text("Align", color = gold, maxLines = 1, softWrap = false) }
            TextButton(onClick = {
                if (arOn) {
                    arOn = false
                } else if (camGranted) {
                    arOn = true
                } else {
                    camPermLauncher.launch(Manifest.permission.CAMERA)
                }
            }) { Text(if (arOn) "Map" else "Camera", color = cyan, maxLines = 1, softWrap = false) }
            TextButton(onClick = { showWeather = true }) { Text("Weather", color = ink, maxLines = 1, softWrap = false) }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(hud, color = ink, style = MaterialTheme.typography.titleMedium)
            Text(locNote, color = dim, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.clickable { manLat = lat?.toString() ?: ""; manLon = lon?.toString() ?: ""; showManual = true })
            Text(if (showLines) "Constellation lines: on" else "Constellation lines: off", color = cyan,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.clickable {
                    showLines = !showLines
                    locPrefs.edit().putBoolean("con_lines", showLines).apply()
                })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (premium) "Search \u2726" else "Search (Premium)", color = gold,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable { showSearch = true }.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
                Text(if (showDeep) "Deep sky: on" else "Deep sky: off", color = cyan,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable {
                        showDeep = !showDeep
                        alignPrefs.edit().putBoolean("deep_on", showDeep).apply()
                    }.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
                Text(if (showMw) "Milky Way: on" else "Milky Way: off", color = cyan,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable {
                        showMw = !showMw
                        alignPrefs.edit().putBoolean("mw_on", showMw).apply()
                    }.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
                Text("Time \u23F1", color = cyan,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable { showTime = true }.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
            if (timeOffsetMs != 0L) {
                Text("Time travel: " + timeLabel(skyNow()) + "  (tap to return to now)", color = gold,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable { timeOffsetMs = 0L }.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
            if (virtName != null) {
                Text("Return to my location", color = gold, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable { leaveVirtual() }.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
            if (target != null) {
                Text("Clear target: " + (target?.title ?: ""), color = dim, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable { target = null }.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
        }
        if (showWeather) WeatherDialog(lat, lon) { showWeather = false }
        if (showSearch) {
            SkySearchDialog(premium, stars, bodies, deep.items, { showSearch = false }) { h ->
                showSearch = false
                handlePick(h)
            }
        }
        if (showTime) {
            TimeDialog(timeOffsetMs, target, lat, lon, { timeOffsetMs = it }, { showTime = false })
        }
        offer?.let { o ->
            TravelDialog(
                o,
                onGo = { p ->
                    offer = null
                    enterVirtual(p.name, p.lat, p.lon)
                    target = o.target
                    selected = Triple(
                        o.target.title,
                        "Viewing from " + p.name + "\nrises to " + p.objAlt.roundToInt() + DEG + " there",
                        o.target.kind
                    )
                },
                waitText = remember(o) { waitLabel(o.target, lat, lon, System.currentTimeMillis()) },
                onWait = {
                    val wra = o.target.ra
                    val wdec = o.target.dec
                    val wla = lat
                    val wlo = lon
                    if (wra != null && wdec != null && wla != null && wlo != null) {
                        val wt = bestTime(wra, wdec, wla, wlo, System.currentTimeMillis())
                        if (wt != null) {
                            timeOffsetMs = wt - System.currentTimeMillis()
                            target = o.target
                            selected = Triple(o.target.title, "Viewing at " + timeLabel(wt) + "\nfrom where you are", o.target.kind)
                            offer = null
                        }
                    }
                },
                onDismiss = { offer = null }
            )
        }

        // messages and the tap card
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().systemBarsPadding().padding(16.dp)
        ) {
            if (!hasSensor) {
                Text("This phone has no rotation sensor, so the sky cannot follow your movement.", color = MaterialTheme.colorScheme.error)
            }
            if (status.isNotEmpty()) {
                Text(status, color = dim, style = MaterialTheme.typography.bodyMedium)
            }
            selected?.let { (t, d, k) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                    TextButton(onClick = { selected = null }) { Text("Close", color = dim) }
                }
                Surface(
                    color = card.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().clickable { selected = null }
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(t, style = MaterialTheme.typography.titleLarge, color = gold)
                        Text(d, style = MaterialTheme.typography.bodyMedium, color = ink)
                        if (k.substringBefore(":") in VIEWABLE) {
                            TextButton(onClick = { onOpenObject(k, t, d) }) {
                                Text("View in 3D \u203A", color = cyan)
                            }
                        }
                    }
                }
            }
        }
    }
}
