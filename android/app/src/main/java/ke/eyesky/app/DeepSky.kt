package ke.eyesky.app

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.json.JSONArray
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Premium status, filled from /payments/subscription. */
object Premium {
    @Volatile var active: Boolean = false

    suspend fun refresh() {
        try {
            val j = Api.subscription()
            val st = j.optString("status", "active").lowercase()
            active = j.optString("plan", "free").lowercase() == "premium" && st != "expired" && st != "cancelled"
        } catch (e: Exception) {
            // keep the last known value
        }
    }
}

/** One nebula, galaxy or cluster (OpenNGC, CC BY-SA 4.0). */
class DeepSky(
    val id: String, val name: String, val type: String, val ra: Double, val dec: Double,
    val sizeArcmin: Float, val mag: Float, val con: String, val ngc: String
) {
    val title: String get() = if (name.isNotEmpty()) name else id
    val typeName: String get() = DeepSkyCatalog.typeName(type)
}

object DeepSkyCatalog {
    @Volatile private var cache: List<DeepSky>? = null

    @Synchronized
    fun load(ctx: Context): List<DeepSky> {
        cache?.let { return it }
        val out = ArrayList<DeepSky>()
        try {
            val txt = ctx.assets.open("deepsky.json").bufferedReader().use { it.readText() }
            val a = JSONArray(txt)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(
                    DeepSky(
                        o.getString("id"), o.optString("n"), o.optString("t"),
                        o.getDouble("ra"), o.getDouble("d"),
                        o.optDouble("s", 0.0).toFloat(), o.optDouble("m", 99.0).toFloat(),
                        o.optString("c"), o.optString("ng")
                    )
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("EyeSkyDeep", "deepsky.json: " + e.message)
        }
        cache = out
        return out
    }

    fun typeName(t: String): String = when (t) {
        "G" -> "Galaxy"
        "GCl" -> "Globular cluster"
        "OCl" -> "Open cluster"
        "PN" -> "Planetary nebula"
        "Neb" -> "Nebula"
        "EmN" -> "Emission nebula"
        "RfN" -> "Reflection nebula"
        "HII" -> "Star-forming nebula (H II region)"
        "SNR" -> "Supernova remnant"
        "Cl+N" -> "Star cluster with nebula"
        "DrkN" -> "Dark nebula"
        "GGroup" -> "Group of galaxies"
        "GPair" -> "Pair of galaxies"
        "Nova" -> "Nova"
        "MW" -> "Our galaxy"
        else -> "Deep-sky object"
    }

    /** Glow colour (0xRRGGBB) for each kind of object. */
    fun colorOf(t: String): Int = when (t) {
        "G", "GGroup", "GPair" -> 0xD8E4FF
        "GCl" -> 0xFFE9B0
        "OCl" -> 0xCFE2FF
        "PN" -> 0x55FFD2
        "Neb", "EmN", "HII", "Cl+N" -> 0xFF5A78
        "RfN" -> 0x6E9CFF
        "SNR" -> 0x9CC8FF
        "DrkN" -> 0x8A8A9A
        else -> 0xFFFFFF
    }
}

// ------------------------------------------------------------------ astronomy helpers

/** Where an object is in the sky: altitude and azimuth in degrees. */
class AltAz(val alt: Double, val az: Double)

fun altAzOf(raDeg: Double, decDeg: Double, latDeg: Double, lonDeg: Double, nowMs: Long): AltAz {
    val lst = gmstDeg(nowMs) + lonDeg
    val h = Math.toRadians(lst - raDeg)
    val d = Math.toRadians(decDeg)
    val p = Math.toRadians(latDeg)
    val sinAlt = (sin(d) * sin(p) + cos(d) * cos(p) * cos(h)).coerceIn(-1.0, 1.0)
    val az = atan2(-cos(d) * sin(h), sin(d) * cos(p) - cos(d) * sin(p) * cos(h))
    var azD = Math.toDegrees(az)
    if (azD < 0) azD += 360.0
    return AltAz(Math.toDegrees(asin(sinAlt)), azD)
}

/** RA and Dec (degrees) of a direction given as altitude and azimuth at a place and time. */
fun raDecOf(altDeg: Double, azDeg: Double, latDeg: Double, lonDeg: Double, nowMs: Long): DoubleArray {
    val ca = cos(Math.toRadians(altDeg))
    val e = ca * sin(Math.toRadians(azDeg))
    val n = ca * cos(Math.toRadians(azDeg))
    val u = sin(Math.toRadians(altDeg))
    val p = Math.toRadians(latDeg)
    val dec = asin((u * sin(p) + n * cos(p)).coerceIn(-1.0, 1.0))
    val h = atan2(-e, u * cos(p) - n * sin(p))
    var ra = gmstDeg(nowMs) + lonDeg - Math.toDegrees(h)
    ra = ((ra % 360.0) + 360.0) % 360.0
    return doubleArrayOf(ra, Math.toDegrees(dec))
}

/** East/North/Up unit vectors for many RA/Dec positions at once. */
fun enuVectors(ra: DoubleArray, dec: DoubleArray, latDeg: Double, lonDeg: Double, nowMs: Long, out: FloatArray) {
    val lst = gmstDeg(nowMs) + lonDeg
    val phi = Math.toRadians(latDeg)
    val sp = sin(phi)
    val cp = cos(phi)
    for (i in ra.indices) {
        val h = Math.toRadians(lst - ra[i])
        val d = Math.toRadians(dec[i])
        val cd = cos(d)
        val sd = sin(d)
        val sinAlt = (sd * sp + cd * cp * cos(h)).coerceIn(-1.0, 1.0)
        val ca = sqrt(1.0 - sinAlt * sinAlt)
        val az = atan2(-cd * sin(h), sd * cp - cd * sp * cos(h))
        out[3 * i] = (ca * sin(az)).toFloat()
        out[3 * i + 1] = (ca * cos(az)).toFloat()
        out[3 * i + 2] = sinAlt.toFloat()
    }
}

/** Galactic longitude/latitude (degrees) to J2000 RA/Dec (degrees). */
fun galacticToEquatorial(lDeg: Double, bDeg: Double): DoubleArray {
    val raNgp = Math.toRadians(192.85948)
    val decNgp = Math.toRadians(27.12825)
    val lNcp = Math.toRadians(122.93192)
    val l = Math.toRadians(lDeg)
    val b = Math.toRadians(bDeg)
    val sinDec = sin(decNgp) * sin(b) + cos(decNgp) * cos(b) * cos(lNcp - l)
    val dec = asin(sinDec.coerceIn(-1.0, 1.0))
    val y = cos(b) * sin(lNcp - l)
    val x = cos(decNgp) * sin(b) - sin(decNgp) * cos(b) * cos(lNcp - l)
    var ra = Math.toDegrees(raNgp + atan2(y, x))
    ra = ((ra % 360.0) + 360.0) % 360.0
    return doubleArrayOf(ra, Math.toDegrees(dec))
}

/** The Sun's RA/Dec in degrees (good to about 0.01 degree, plenty for twilight checks). */
fun sunRaDec(nowMs: Long): DoubleArray {
    val n = nowMs / 86400000.0 + 2440587.5 - 2451545.0
    val l = Math.toRadians(280.460 + 0.9856474 * n)
    val g = Math.toRadians(357.528 + 0.9856003 * n)
    val lam = l + Math.toRadians(1.915) * sin(g) + Math.toRadians(0.020) * sin(2 * g)
    val eps = Math.toRadians(23.439 - 0.0000004 * n)
    val ra = atan2(cos(eps) * sin(lam), cos(lam))
    val dec = asin(sin(eps) * sin(lam))
    return doubleArrayOf(((Math.toDegrees(ra) % 360.0) + 360.0) % 360.0, Math.toDegrees(dec))
}

// ------------------------------------------------------------------ drawing state

class DeepSkyState(ctx: Context) {
    val items: List<DeepSky> = DeepSkyCatalog.load(ctx)
    private val itemRa = DoubleArray(items.size) { items[it].ra }
    private val itemDec = DoubleArray(items.size) { items[it].dec }
    val vec = FloatArray(items.size * 3)

    // Milky Way: soft blobs along the galactic plane
    private val mwRa: DoubleArray
    private val mwDec: DoubleArray
    val mwStrength: FloatArray
    val mwWarm: BooleanArray
    val mwVec: FloatArray

    private val sprites = HashMap<Int, ImageBitmap>()

    init {
        val ra = ArrayList<Double>()
        val dec = ArrayList<Double>()
        val st = ArrayList<Float>()
        val warm = ArrayList<Boolean>()
        var l = 0.0
        while (l < 360.0) {
            for (b in doubleArrayOf(-12.0, -8.0, -4.0, 0.0, 4.0, 8.0, 12.0)) {
                val lw = if (l > 180.0) l - 360.0 else l
                val core = exp(-(lw / 55.0) * (lw / 55.0))
                val lat = exp(-(b / 6.5) * (b / 6.5))
                // a little deterministic patchiness so the band looks like dust and star clouds
                val hsh = sin(l * 12.9898 + b * 78.233) * 43758.5453
                val patch = 0.72 + 0.28 * (hsh - Math.floor(hsh))
                // the dark rift just above the plane in the bulge
                val rift = if (lw in -40.0..40.0 && b > 1.0 && b < 7.0) 0.55 else 1.0
                val s = (0.22 + 0.78 * core) * lat * patch * rift
                val g = galacticToEquatorial(l, b)
                ra.add(g[0]); dec.add(g[1]); st.add(s.toFloat()); warm.add(lw in -55.0..55.0)
            }
            l += 3.0
        }
        mwRa = ra.toDoubleArray()
        mwDec = dec.toDoubleArray()
        mwStrength = st.toFloatArray()
        mwWarm = warm.toBooleanArray()
        mwVec = FloatArray(mwRa.size * 3)
    }

    fun update(latDeg: Double, lonDeg: Double, nowMs: Long) {
        enuVectors(itemRa, itemDec, latDeg, lonDeg, nowMs, vec)
        enuVectors(mwRa, mwDec, latDeg, lonDeg, nowMs, mwVec)
    }

    /** A soft round glow in the given colour, made once and reused. */
    fun sprite(rgb: Int): ImageBitmap = sprites.getOrPut(rgb) {
        val n = 64
        val px = IntArray(n * n)
        val r0 = (rgb shr 16) and 255
        val g0 = (rgb shr 8) and 255
        val b0 = rgb and 255
        for (y in 0 until n) for (x in 0 until n) {
            val dx = (x + 0.5f) / (n / 2f) - 1f
            val dy = (y + 0.5f) / (n / 2f) - 1f
            val d = sqrt(dx * dx + dy * dy)
            val a = if (d >= 1f) 0f else (1f - d) * (1f - d)
            px[y * n + x] = ((a * 255f).roundToInt() shl 24) or (r0 shl 16) or (g0 shl 8) or b0
        }
        Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/** Pixels per radian of sky near the screen centre for the current projection. */
private fun pxPerRad(cam: Cam): Float = if (cam.focal > 0f) cam.focal else (cam.w / 2f) / cam.halfH

/** The Milky Way, drawn as a soft band (map view only). */
internal fun DrawScope.drawMilkyWay(st: DeepSkyState, cam: Cam, day: Float) {
    if (day > 0.65f) return
    val k = 1f - day / 0.65f
    val rPx = max(8f, pxPerRad(cam) * 0.115f)
    val size = IntSize((rPx * 2f).toInt(), (rPx * 2f).toInt())
    val warm = st.sprite(0xFFE2B8)
    val cool = st.sprite(0xB8CCFF)
    val v = st.mwVec
    for (i in st.mwStrength.indices) {
        if (v[3 * i + 2] < -0.08f) continue
        if (!cam.project(v[3 * i], v[3 * i + 1], v[3 * i + 2])) continue
        val a = (st.mwStrength[i] * 0.085f * k).coerceAtMost(0.2f)
        if (a < 0.004f) continue
        drawImage(
            image = if (st.mwWarm[i]) warm else cool,
            dstOffset = IntOffset((cam.outX - rPx).toInt(), (cam.outY - rPx).toInt()),
            dstSize = size, alpha = a, blendMode = BlendMode.Plus
        )
    }
}

/** Nebulae, galaxies and clusters as glows with taps and labels. */
internal fun DrawScope.drawDeepSky(
    st: DeepSkyState, cam: Cam, day: Float, ar: Boolean, density: Float,
    paint: android.graphics.Paint, markers: ArrayList<Marker>
) {
    if (day > 0.7f) return
    val k = (1f - day / 0.7f) * (if (ar) 0.6f else 1f)
    val ppr = pxPerRad(cam)
    val items = st.items
    val v = st.vec
    paint.textAlign = android.graphics.Paint.Align.LEFT
    paint.isFakeBoldText = false
    paint.textSize = 11f * density
    val cand = ArrayList<LabelCand>()
    for (i in items.indices) {
        val tu = v[3 * i + 2]
        if (tu < 0f || !cam.project(v[3 * i], v[3 * i + 1], tu)) continue
        val d = items[i]
        if (d.type == "MW") continue
        val x = cam.outX
        val y = cam.outY
        val sizePx = (d.sizeArcmin / 60f) * (PI.toFloat() / 180f) * ppr
        val rad = max(sizePx * 0.5f, 5f * density)
        val bright = (1.15f - (min(d.mag, 14f) - 3f) / 9f).coerceIn(0.28f, 1f)
        val rgb = DeepSkyCatalog.colorOf(d.type)
        val col = Color(0xFF000000.toInt() or rgb)
        if (d.type != "DrkN") {
            val g = rad * 1.7f
            drawImage(
                image = st.sprite(rgb),
                dstOffset = IntOffset((x - g).toInt(), (y - g).toInt()),
                dstSize = IntSize((g * 2f).toInt(), (g * 2f).toInt()),
                alpha = (0.62f * bright * k).coerceAtMost(0.9f), blendMode = BlendMode.Plus
            )
        }
        val ring = max(rad * 0.55f, 6f * density)
        drawCircle(col.copy(alpha = 0.55f * k), ring, Offset(x, y), style = Stroke(1.1f * density))
        val named = d.name.isNotEmpty() || d.id.startsWith("M")
        val nearC = abs(x - size.width * 0.5f) < size.width * 0.3f && abs(y - size.height * 0.5f) < size.height * 0.18f
        val show = d.sizeArcmin > 90f || (named && d.mag <= 8.6f) || d.mag <= 6.2f || (nearC && (named || d.mag <= 9.5f))
        if (show) {
            cand.add(LabelCand(d.mag - (if (named) 2f else 0f), if (d.name.isNotEmpty()) d.name else d.id,
                x + ring + 3f * density, y + 4f * density, col))
        }
        val alt = Math.toDegrees(asin(tu.toDouble())).roundToInt()
        var az = Math.toDegrees(atan2(v[3 * i].toDouble(), v[3 * i + 1].toDouble()))
        if (az < 0) az += 360.0
        markers.add(
            Marker(
                x, y, d.title,
                d.typeName + (if (d.id != d.title) "  ·  " + d.id else "") +
                    (if (d.ngc.isNotEmpty()) "  ·  " + d.ngc else "") + "\n" +
                    (if (d.con.isNotEmpty()) d.con + "  ·  " else "") +
                    (if (d.mag < 90f) "magnitude " + d.mag + "  ·  " else "") +
                    (if (d.sizeArcmin > 0f) "size " + (if (d.sizeArcmin >= 60f) String.format("%.1f°", d.sizeArcmin / 60f) else String.format("%.0f′", d.sizeArcmin)) + "\n" else "\n") +
                    "alt " + alt + "°   az " + az.roundToInt() + "°",
                "dso:" + d.id
            )
        )
    }
    // names: brightest first, and a label that would sit on top of another is dropped
    cand.sortBy { it.pr }
    val placed = ArrayList<FloatArray>()
    var drawn = 0
    for (c in cand) {
        if (drawn >= 45) break
        val w = paint.measureText(c.text)
        val h = 13f * density
        val l = c.x
        val t = c.y - h + 3f * density
        var hit = false
        for (r in placed) {
            if (l < r[2] && l + w > r[0] && t < r[3] && t + h > r[1]) { hit = true; break }
        }
        if (hit) continue
        placed.add(floatArrayOf(l, t, l + w, t + h))
        drawn++
        paint.color = c.col.copy(alpha = 0.9f * k).toArgb()
        drawContext.canvas.nativeCanvas.drawText(c.text, c.x, c.y, paint)
    }
}

private class LabelCand(val pr: Float, val text: String, val x: Float, val y: Float, val col: Color)

/** Height of the Sun above the horizon in degrees, used to shade the sky when time-travelling. */
fun sunAltitude(latDeg: Double, lonDeg: Double, nowMs: Long): Double {
    val s = sunRaDec(nowMs)
    return altAzOf(s[0], s[1], latDeg, lonDeg, nowMs).alt
}

// ------------------------------------------------------------------ the lock-on pointer

/** What the user asked to find. Moving bodies are looked up by name every frame. */
class SkyTarget(
    val title: String, val kind: String,
    val ra: Double?, val dec: Double?,
    val bodyName: String?
)

/** Arrow and ring that guide the phone to the target. Returns the angular distance to it in degrees (or -1). */
internal fun DrawScope.drawTargetGuide(
    tg: SkyTarget, bodies: Bodies, latDeg: Double, lonDeg: Double, cam: Cam,
    density: Float, accent: Color, paint: android.graphics.Paint, nowMs: Long
): Double {
    var te: Float
    var tn: Float
    var tu: Float
    val bn = tg.bodyName
    var found = false
    te = 0f; tn = 0f; tu = 0f
    if (bn != null) {
        val all = ArrayList<SkyBody>(bodies.planets)
        all.addAll(bodies.sats)
        bodies.iss?.let { all.add(it) }
        val b = all.firstOrNull { it.name.equals(bn, ignoreCase = true) }
        if (b != null) {
            val ca = cos(Math.toRadians(b.alt))
            te = (ca * sin(Math.toRadians(b.az))).toFloat()
            tn = (ca * cos(Math.toRadians(b.az))).toFloat()
            tu = sin(Math.toRadians(b.alt)).toFloat()
            found = true
        }
    }
    if (!found && tg.ra != null && tg.dec != null) {
        val aa = altAzOf(tg.ra, tg.dec, latDeg, lonDeg, nowMs)
        val ca = cos(Math.toRadians(aa.alt))
        te = (ca * sin(Math.toRadians(aa.az))).toFloat()
        tn = (ca * cos(Math.toRadians(aa.az))).toFloat()
        tu = sin(Math.toRadians(aa.alt)).toFloat()
        found = true
    }
    if (!found) return -1.0

    val dot = (te * cam.fe + tn * cam.fn + tu * cam.fu).coerceIn(-1f, 1f)
    val sep = Math.toDegrees(acos(dot.toDouble()))
    val locked = sep < 3.5
    val pulse = (0.5f + 0.5f * sin(nowMs / 220.0).toFloat())
    paint.isFakeBoldText = true
    paint.textSize = 13f * density
    paint.textAlign = android.graphics.Paint.Align.CENTER

    if (cam.project(te, tn, tu)) {
        val x = cam.outX
        val y = cam.outY
        val r = (if (locked) 30f + 5f * pulse else 26f) * density
        drawCircle(accent.copy(alpha = 0.18f), r * 1.5f, Offset(x, y))
        drawCircle(accent, r, Offset(x, y), style = Stroke((if (locked) 3.2f else 2f) * density))
        // four ticks, like a gun-sight
        for (a in 0 until 4) {
            val ang = a * PI / 2.0
            val c = cos(ang).toFloat()
            val s = sin(ang).toFloat()
            drawLine(accent, Offset(x + c * r * 1.15f, y + s * r * 1.15f), Offset(x + c * r * 1.5f, y + s * r * 1.5f), strokeWidth = 2f * density)
        }
        paint.color = accent.toArgb()
        drawContext.canvas.nativeCanvas.drawText(
            if (locked) "LOCKED  ·  " + tg.title else tg.title, x, y + r * 1.5f + 16f * density, paint
        )
    } else {
        var sx = te * cam.xe + tn * cam.xn + tu * cam.xu
        var sy = te * cam.ye + tn * cam.yn + tu * cam.yu
        if (sx * sx + sy * sy < 1e-6f) sx = 1f
        val ang = atan2(-sy, sx)
        val dx = cos(ang)
        val dy = sin(ang)
        val rr = min(cam.w, cam.h) * 0.36f
        val cx = cam.w / 2f + dx * rr
        val cy = cam.h / 2f + dy * rr
        val px = -dy
        val py = dx
        val path = Path()
        path.moveTo(cx + dx * 22f * density, cy + dy * 22f * density)
        path.lineTo(cx - dx * 8f * density + px * 14f * density, cy - dy * 8f * density + py * 14f * density)
        path.lineTo(cx - dx * 8f * density - px * 14f * density, cy - dy * 8f * density - py * 14f * density)
        path.close()
        drawPath(path, accent.copy(alpha = 0.55f + 0.4f * pulse))
        paint.color = accent.toArgb()
        drawContext.canvas.nativeCanvas.drawText(
            tg.title + "  " + sep.roundToInt() + "°", cx - dx * 26f * density, cy - dy * 26f * density + 5f * density, paint
        )
    }
    return sep
}
