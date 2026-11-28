package ke.eyesky.app

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Constellation stick figures as RA/Dec polylines (assets/constellation_lines.json). */
class ConData(
    val names: Array<String>,
    val conOf: IntArray,
    val segStart: IntArray,
    val segLen: IntArray,
    val ra: FloatArray,
    val dec: FloatArray
) {
    val vec = FloatArray(ra.size * 3)
    val sumX = FloatArray(names.size)
    val sumY = FloatArray(names.size)
    val cnt = IntArray(names.size)
    var stamp = 0L
    var stampLat = 999.0
    var stampLon = 999.0
}

fun loadConData(ctx: android.content.Context): ConData? = try {
    val text = ctx.assets.open("constellation_lines.json").bufferedReader().use { it.readText() }
    val root = JSONObject(text)
    val names = ArrayList<String>()
    val conOf = ArrayList<Int>()
    val starts = ArrayList<Int>()
    val lens = ArrayList<Int>()
    val ras = ArrayList<Float>()
    val decs = ArrayList<Float>()
    val keys = root.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        val o = root.getJSONObject(k)
        val ci = names.size
        names.add(o.optString("n", k))
        val ls = o.getJSONArray("l")
        for (i in 0 until ls.length()) {
            val ln = ls.getJSONArray(i)
            conOf.add(ci)
            starts.add(ras.size)
            lens.add(ln.length())
            for (j in 0 until ln.length()) {
                val p = ln.getJSONArray(j)
                ras.add(p.getDouble(0).toFloat())
                decs.add(p.getDouble(1).toFloat())
            }
        }
    }
    ConData(names.toTypedArray(), conOf.toIntArray(), starts.toIntArray(), lens.toIntArray(),
        ras.toFloatArray(), decs.toFloatArray())
} catch (e: Exception) {
    null
}

/** East/North/Up vectors for every line vertex. Recomputed at most once a second. */
fun conVectors(d: ConData, latDeg: Double, lonDeg: Double, nowMs: Long) {
    if (abs(nowMs - d.stamp) < 1000L && d.stampLat == latDeg && d.stampLon == lonDeg) return
    d.stamp = nowMs
    d.stampLat = latDeg
    d.stampLon = lonDeg
    val lst = gmstDeg(nowMs) + lonDeg
    val phi = Math.toRadians(latDeg)
    val sp = sin(phi)
    val cp = cos(phi)
    for (i in d.ra.indices) {
        val h = Math.toRadians(lst - d.ra[i].toDouble())
        val dec = Math.toRadians(d.dec[i].toDouble())
        val cd = cos(dec)
        val sd = sin(dec)
        val sinAlt = (sd * sp + cd * cp * cos(h)).coerceIn(-1.0, 1.0)
        val ca = sqrt(1.0 - sinAlt * sinAlt)
        val az = atan2(-cd * sin(h), sd * cp - cd * sp * cos(h))
        d.vec[3 * i] = (ca * sin(az)).toFloat()
        d.vec[3 * i + 1] = (ca * cos(az)).toFloat()
        d.vec[3 * i + 2] = sinAlt.toFloat()
    }
}
