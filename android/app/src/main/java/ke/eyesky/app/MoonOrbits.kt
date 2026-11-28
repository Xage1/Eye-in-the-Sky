package ke.eyesky.app

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time moon positions from NASA/JPL mean orbital elements
 * (https://ssd.jpl.nasa.gov/sats/elem/sep.html, epoch 2000-01-01.5 TDB).
 * Mean elements are meant for visualisation, not precise ephemerides: expect a few
 * degrees of error on the outer moons. Periods of several moons are the true sidereal
 * periods, because the table periods drift by thousands of degrees over 25 years.
 */
class MoonDef(
    val planet: String,
    val name: String,
    val aKm: Double,
    val e: Double,
    val wDeg: Double,      // argument of periapsis
    val m0Deg: Double,     // mean anomaly at J2000
    val iDeg: Double,
    val nodeDeg: Double,
    val periodDays: Double,
    val radiusKm: Double,
    val color: Int,
    val note: String = ""
)

/** Position in planet radii (distance compressed for display). x,y in the planet's equatorial plane, z = north. */
class MoonPos(
    val def: MoonDef,
    val x: Float, val y: Float, val z: Float,
    val trueDistKm: Double,
    val phaseDeg: Double        // orbital longitude 0..360
)

object MoonOrbits {
    private const val J2000_JD = 2451545.0

    val planetRadiusKm = mapOf(
        "mars" to 3396.2, "jupiter" to 71492.0, "saturn" to 60268.0,
        "uranus" to 25559.0, "neptune" to 24764.0
    )

    val moons: List<MoonDef> = listOf(
        // Mars
        MoonDef("mars", "Phobos", 9375.0, 0.015, 216.3, 189.7, 1.1, 169.2, 0.31891023, 11.1, 0xFF8A7B6B.toInt(), "Orbits Mars in about 7.7 hours, faster than Mars spins."),
        MoonDef("mars", "Deimos", 23457.0, 0.000, 0.0, 205.0, 1.8, 54.3, 1.26244, 6.2, 0xFFA89A88.toInt(), "Tiny and smooth-looking; a day-and-a-quarter orbit."),
        // Jupiter
        MoonDef("jupiter", "Amalthea", 181400.0, 0.003, 180.1, 310.6, 0.4, 282.9, 0.498179, 83.5, 0xFFB5523A.toInt(), "A small reddish moon inside Io's orbit."),
        MoonDef("jupiter", "Io", 421800.0, 0.004, 49.1, 330.9, 0.0, 0.0, 1.769137786, 1821.6, 0xFFE8C95A.toInt(), "The most volcanic body in the Solar System."),
        MoonDef("jupiter", "Europa", 671100.0, 0.009, 45.0, 345.4, 0.5, 184.0, 3.551181041, 1560.8, 0xFFD8CBB0.toInt(), "Icy shell over a salty ocean."),
        MoonDef("jupiter", "Ganymede", 1070400.0, 0.001, 198.3, 324.8, 0.2, 58.5, 7.15455296, 2634.1, 0xFFA39A8C.toInt(), "The largest moon in the Solar System, bigger than Mercury."),
        MoonDef("jupiter", "Callisto", 1882700.0, 0.007, 43.8, 87.4, 0.3, 309.1, 16.6890184, 2410.3, 0xFF6E6559.toInt(), "Ancient, heavily cratered surface."),
        // Saturn
        MoonDef("saturn", "Mimas", 186000.0, 0.020, 160.4, 275.3, 1.6, 66.2, 0.942422, 198.2, 0xFFC8C8C8.toInt(), "Its giant crater gives it a Death Star look."),
        MoonDef("saturn", "Enceladus", 238400.0, 0.005, 119.5, 57.0, 0.0, 0.0, 1.370218, 252.1, 0xFFF2F6FA.toInt(), "Ice geysers feed Saturn's E ring."),
        MoonDef("saturn", "Tethys", 295000.0, 0.001, 335.3, 0.0, 1.1, 273.0, 1.887802, 531.1, 0xFFE0E0E0.toInt(), "Shares its orbit with Telesto and Calypso."),
        MoonDef("saturn", "Telesto", 295000.0, 0.001, 66.2, 360.0, 1.2, 242.1, 1.887802, 12.4, 0xFFDDDDDD.toInt(), "Rides 60 degrees ahead of Tethys."),
        MoonDef("saturn", "Calypso", 295000.0, 0.001, 221.6, 0.0, 1.5, 326.6, 1.887802, 9.5, 0xFFDDDDDD.toInt(), "Rides 60 degrees behind Tethys."),
        MoonDef("saturn", "Dione", 377700.0, 0.002, 116.0, 212.0, 0.0, 0.0, 2.736916, 561.4, 0xFFD6D6D6.toInt(), "Ice moon with wispy fractures."),
        MoonDef("saturn", "Helene", 377600.0, 0.007, 194.3, -64.5, 0.2, 260.8, 2.736916, 16.0, 0xFFDDDDDD.toInt(), "Shares Dione's orbit, about 60 degrees ahead."),
        MoonDef("saturn", "Rhea", 527200.0, 0.001, 44.3, 31.5, 0.3, 133.7, 4.517503, 763.8, 0xFFCFCBC4.toInt(), "Saturn's second largest moon."),
        MoonDef("saturn", "Titan", 1221900.0, 0.029, 78.3, 11.7, 0.3, 78.6, 15.945421, 2574.7, 0xFFD9A441.toInt(), "Thick orange atmosphere and methane lakes."),
        MoonDef("saturn", "Hyperion", 1481500.0, 0.105, 214.0, 122.9, 0.6, 87.1, 21.276658, 135.0, 0xFFB8A58A.toInt(), "Tumbles chaotically like a sponge."),
        MoonDef("saturn", "Iapetus", 3561700.0, 0.028, 254.5, 74.8, 7.6, 86.5, 79.3215, 734.5, 0xFFB0A090.toInt(), "One side dark, one side bright."),
        // Uranus
        MoonDef("uranus", "Puck", 86004.0, 0.000, 0.0, 50.1, 0.3, 216.1, 0.761833, 81.0, 0xFF9A9A9A.toInt()),
        MoonDef("uranus", "Miranda", 129846.0, 0.001, 154.8, 73.0, 4.4, 100.9, 1.413479, 235.8, 0xFFB8B8B8.toInt(), "Patchwork surface with huge cliffs."),
        MoonDef("uranus", "Ariel", 190929.0, 0.001, 9.6, 193.5, 0.0, 0.0, 2.520379, 578.9, 0xFFC9C9C4.toInt(), "The brightest of Uranus's moons."),
        MoonDef("uranus", "Umbriel", 265986.0, 0.004, 183.4, 253.0, 0.1, 174.8, 4.144177, 584.7, 0xFF8A8A88.toInt(), "The darkest of the big four."),
        MoonDef("uranus", "Titania", 436298.0, 0.002, 184.0, 68.1, 0.1, 29.5, 8.705869, 788.4, 0xFFB5ADA3.toInt(), "Uranus's largest moon."),
        MoonDef("uranus", "Oberon", 583511.0, 0.002, 132.2, 143.6, 0.1, 76.8, 13.463237, 761.4, 0xFF9A8E86.toInt(), "Outermost of the five major moons."),
        // Neptune
        MoonDef("neptune", "Proteus", 117700.0, 0.001, 357.2, 297.4, 0.6, 355.5, 1.122315, 210.0, 0xFF8C8C8C.toInt(), "Dark and irregular, almost as large as a moon can be without becoming round."),
        MoonDef("neptune", "Triton", 354800.0, 0.000, 0.0, 63.0, 157.3, 177.7, 5.876854, 1353.4, 0xFFE8D9CF.toInt(), "Orbits backwards (retrograde): probably a captured dwarf planet.")
    )

    fun moonsOf(planet: String): List<MoonDef> = moons.filter { it.planet == planet.lowercase() }

    /** Compress real distances (planet radii) so a whole system fits on screen. */
    fun displayDist(trueRadii: Double): Double = if (trueRadii < 1.8) trueRadii else 1.8 + 1.5 * ln(trueRadii / 1.8)

    private fun solveKepler(mRad: Double, e: Double): Double {
        var m = mRad % (2 * PI)
        if (m > PI) m -= 2 * PI
        if (m < -PI) m += 2 * PI
        var ea = if (e < 0.8) m else PI
        for (k in 0 until 8) {
            ea -= (ea - e * sin(ea) - m) / (1.0 - e * cos(ea))
        }
        return ea
    }

    /** Raw position in km in the planet's equatorial frame for mean anomaly mDeg. */
    private fun rawPos(d: MoonDef, mDeg: Double, out: DoubleArray) {
        val ea = solveKepler(Math.toRadians(mDeg), d.e)
        val xv = d.aKm * (cos(ea) - d.e)
        val yv = d.aKm * sqrt(1.0 - d.e * d.e) * sin(ea)
        val nu = atan2(yv, xv)
        val r = sqrt(xv * xv + yv * yv)
        val w = Math.toRadians(d.wDeg)
        val inc = Math.toRadians(d.iDeg)
        val node = Math.toRadians(d.nodeDeg)
        val u = w + nu
        val cu = cos(u)
        val su = sin(u)
        out[0] = r * (cos(node) * cu - sin(node) * su * cos(inc))
        out[1] = r * (sin(node) * cu + cos(node) * su * cos(inc))
        out[2] = r * su * sin(inc)
    }

    private fun scaleOut(raw: DoubleArray, planetRadiusKm: Double, o: DoubleArray) {
        val dist = sqrt(raw[0] * raw[0] + raw[1] * raw[1] + raw[2] * raw[2])
        if (dist <= 0.0) { o[0] = 0.0; o[1] = 0.0; o[2] = 0.0; return }
        val disp = displayDist(dist / planetRadiusKm)
        val k = disp / dist
        o[0] = raw[0] * k; o[1] = raw[1] * k; o[2] = raw[2] * k
    }

    fun positions(planet: String, nowMs: Long): List<MoonPos> {
        val pr = planetRadiusKm[planet.lowercase()] ?: return emptyList()
        val jd = nowMs / 86400000.0 + 2440587.5
        val days = jd - J2000_JD
        val raw = DoubleArray(3)
        val sc = DoubleArray(3)
        return moonsOf(planet).map { d ->
            val m = (d.m0Deg + 360.0 * days / d.periodDays) % 360.0
            rawPos(d, m, raw)
            scaleOut(raw, pr, sc)
            val dist = sqrt(raw[0] * raw[0] + raw[1] * raw[1] + raw[2] * raw[2])
            val lon = ((m + d.wDeg + d.nodeDeg) % 360.0 + 360.0) % 360.0
            MoonPos(d, sc[0].toFloat(), sc[1].toFloat(), sc[2].toFloat(), dist, lon)
        }
    }

    /** One full orbit as a closed polyline (x,y,z triples, compressed) for drawing the orbit ring. */
    fun orbitPath(d: MoonDef, steps: Int = 120): FloatArray {
        val pr = planetRadiusKm[d.planet] ?: return FloatArray(0)
        val out = FloatArray(3 * (steps + 1))
        val raw = DoubleArray(3)
        val sc = DoubleArray(3)
        for (k in 0..steps) {
            rawPos(d, 360.0 * k / steps, raw)
            scaleOut(raw, pr, sc)
            out[3 * k] = sc[0].toFloat(); out[3 * k + 1] = sc[1].toFloat(); out[3 * k + 2] = sc[2].toFloat()
        }
        return out
    }
}
