package ke.eyesky.app

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.Random
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedural 3D impressions of deep-sky objects. Nothing here is a measured map: each shape is the typical
 * structure of that kind of object (spiral arms, a globular's dense core, a planetary's shell ...),
 * scaled and tilted per object. Points are 8 floats: x y z size r g b alpha.
 */
class Cloud(val data: FloatArray, val count: Int, val pitch0: Float)

private class PB {
    var a = FloatArray(8 * 24000)
    var n = 0
    var sc = 1.0
    var ox = 0.0
    var oy = 0.0
    var oz = 0.0
    var rx = 0.0
    fun setT(scale: Double, x: Double, y: Double, z: Double, rotX: Double) { sc = scale; ox = x; oy = y; oz = z; rx = rotX }
    fun add(x0: Double, y0: Double, z0: Double, size: Double, c: DoubleArray, al: Double) {
        if ((n + 1) * 8 > a.size) a = a.copyOf(a.size * 2)
        var y = y0
        var z = z0
        if (rx != 0.0) {
            val cy = y * cos(rx) - z * sin(rx)
            val cz = y * sin(rx) + z * cos(rx)
            y = cy; z = cz
        }
        val o = n * 8
        a[o] = (x0 * sc + ox).toFloat()
        a[o + 1] = (y * sc + oy).toFloat()
        a[o + 2] = (z * sc + oz).toFloat()
        a[o + 3] = size.toFloat()
        a[o + 4] = c[0].toFloat(); a[o + 5] = c[1].toFloat(); a[o + 6] = c[2].toFloat()
        a[o + 7] = al.toFloat()
        n++
    }
}

object DeepShapes {
    private fun c3(r: Double, g: Double, b: Double) = doubleArrayOf(r, g, b)
    private fun mixc(a: DoubleArray, b: DoubleArray, t: Double): DoubleArray {
        val u = t.coerceIn(0.0, 1.0)
        return doubleArrayOf(a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u)
    }

    private val WARM = c3(1.0, 0.84, 0.58)
    private val BLUE = c3(0.62, 0.76, 1.0)

    private fun gs(r: Random) = r.nextGaussian()
    private fun unit(r: Random): DoubleArray {
        val x = gs(r); val y = gs(r); val z = gs(r)
        val l = sqrt(x * x + y * y + z * z) + 1e-9
        return doubleArrayOf(x / l, y / l, z / l)
    }

    private fun glow(pb: PB, r: Random, n: Int, rad: Double, col: DoubleArray, size: Double, al: Double, flat: Double = 1.0) {
        for (i in 0 until n) pb.add(gs(r) * rad, gs(r) * rad * flat, gs(r) * rad, size, col, al)
    }

    private fun spiral(pb: PB, r: Random, arms: Int, bar: Boolean, wind: Double, total: Int, bulge: Double) {
        val nB = (total * 0.16 * bulge).toInt()
        val nD = (total * 0.50).toInt()
        val nArm = (total * 0.26).toInt()
        val nK = (total * 0.035).toInt()
        val nBar = if (bar) (total * 0.04).toInt() else 0
        val bw = 0.10 * sqrt(bulge)
        for (i in 0 until nB) pb.add(gs(r) * bw, gs(r) * bw * 0.7, gs(r) * bw, 5.0 + 3.0 * r.nextDouble(), WARM, 0.30)
        for (i in 0 until nBar) pb.add((r.nextDouble() * 2 - 1) * 0.36, gs(r) * 0.02, gs(r) * 0.06, 6.0, c3(1.0, 0.82, 0.56), 0.16)
        glow(pb, r, 40, 0.22, c3(1.0, 0.80, 0.5), 55.0, 0.05, 0.6)
        fun armTheta(rad: Double, k: Int, sc: Double): Double {
            var th = k * 2 * PI / arms + wind * ln(1 + rad * 5) + gs(r) * sc
            if (bar && rad < 0.36) th = k * PI + gs(r) * 0.15
            return th
        }
        for (i in 0 until nD) {
            val rad = min(1.0, -0.30 * ln(1 - r.nextDouble() * 0.985)) + 0.02
            val th = r.nextDouble() * 2 * PI
            val c = mixc(WARM, BLUE, rad / 0.85)
            pb.add(rad * cos(th), gs(r) * 0.02 * (1 - 0.4 * rad), rad * sin(th), 4.0 + 2.0 * r.nextDouble(), c, 0.14)
        }
        for (i in 0 until nArm) {
            val rad = min(1.0, 0.12 - 0.30 * ln(1 - r.nextDouble() * 0.985))
            val th = armTheta(rad, r.nextInt(arms), 0.17 - 0.08 * min(rad, 1.0))
            val c = mixc(c3(0.95, 0.82, 0.62), c3(0.55, 0.72, 1.0), rad / 0.85)
            pb.add(rad * cos(th), gs(r) * 0.017 * (1 - 0.4 * rad), rad * sin(th), 4.5 + 2.5 * r.nextDouble(), c, 0.30)
        }
        for (i in 0 until nK) {
            val rad = 0.3 + 0.65 * r.nextDouble()
            val th = armTheta(rad, r.nextInt(arms), 0.05)
            pb.add(rad * cos(th), gs(r) * 0.008, rad * sin(th), 8.0, c3(1.0, 0.40, 0.58), 0.55)
        }
        glow(pb, r, 300, 0.6, c3(0.8, 0.85, 1.0), 3.0, 0.10, 0.35)
    }

    private fun elliptical(pb: PB, r: Random, ax: DoubleArray, total: Int) {
        for (i in 0 until total) {
            val d = unit(r)
            val rad = min(1.0, -ln(1 - r.nextDouble() * 0.97) * 0.30)
            val t = rad / 0.8
            pb.add(d[0] * rad * ax[0], d[1] * rad * ax[1], d[2] * rad * ax[2], 4.0 + 3.0 * r.nextDouble(),
                mixc(c3(1.0, 0.87, 0.64), c3(0.95, 0.72, 0.48), t), 0.26 * (1 - 0.5 * min(t, 1.0)))
        }
        glow(pb, r, 60, 0.22, c3(1.0, 0.82, 0.55), 60.0, 0.045)
    }

    private fun irregular(pb: PB, r: Random, total: Int) {
        val k = 6 + r.nextInt(3)
        val cx = DoubleArray(k) { gs(r) * 0.32 }
        val cy = DoubleArray(k) { gs(r) * 0.08 }
        val cz = DoubleArray(k) { gs(r) * 0.32 }
        for (i in 0 until total) {
            val j = r.nextInt(k)
            val c = mixc(c3(0.95, 0.88, 0.78), c3(0.6, 0.75, 1.0), r.nextDouble())
            pb.add(cx[j] + gs(r) * 0.16, cy[j] + gs(r) * 0.05, cz[j] + gs(r) * 0.16, 4.0 + 2.5 * r.nextDouble(), c, 0.24)
        }
        for (i in 0 until 140) {
            val j = r.nextInt(k)
            pb.add(cx[j] + gs(r) * 0.12, cy[j] + gs(r) * 0.04, cz[j] + gs(r) * 0.12, 8.0, c3(1.0, 0.4, 0.58), 0.5)
        }
        glow(pb, r, 60, 0.4, c3(0.8, 0.85, 1.0), 70.0, 0.04, 0.4)
    }

    private fun globular(pb: PB, r: Random, total: Int) {
        for (i in 0 until total) {
            val u = r.nextDouble() * 0.985
            val up = u.pow(2.0 / 3.0)
            val rad = min(1.0, 0.26 * sqrt(up / (1 - up + 1e-3)))
            val d = unit(r)
            val red = r.nextDouble() < 0.05
            val c = if (red) c3(1.0, 0.55, 0.30) else mixc(c3(1.0, 0.95, 0.82), c3(0.85, 0.9, 1.0), r.nextDouble())
            pb.add(d[0] * rad, d[1] * rad, d[2] * rad, (if (red) 7.0 else 3.6) + 2.0 * r.nextDouble(), c, if (red) 0.55 else 0.40)
        }
        glow(pb, r, 50, 0.2, c3(1.0, 0.92, 0.75), 60.0, 0.05)
    }

    private fun openCluster(pb: PB, r: Random, n: Int, spread: Double) {
        for (i in 0 until n) {
            val b = r.nextDouble()
            val c = mixc(c3(0.65, 0.78, 1.0), c3(1.0, 0.9, 0.7), r.nextDouble().pow(2.0))
            pb.add(gs(r) * spread, gs(r) * spread, gs(r) * spread, 6.0 + 10.0 * b * b * b, c, 0.7 + 0.3 * b)
        }
        for (i in 0 until 700) pb.add(gs(r) * spread * 1.4, gs(r) * spread * 1.4, gs(r) * spread * 1.4, 3.0, c3(0.9, 0.92, 1.0), 0.3)
    }

    private fun strands(pb: PB, r: Random, n: Int, steps: Int, rad: Double, step: Double, size: Double,
                        colFn: (Double) -> DoubleArray, al: Double, flat: Double) {
        for (s in 0 until n) {
            var px = gs(r) * rad; var py = gs(r) * rad; var pz = gs(r) * rad
            var d = unit(r)
            for (k in 0 until steps) {
                var dx = d[0] + gs(r) * 0.35; var dy = d[1] + gs(r) * 0.35; var dz = d[2] + gs(r) * 0.35
                val l = sqrt(dx * dx + dy * dy + dz * dz) + 1e-9
                dx /= l; dy /= l; dz /= l
                d = doubleArrayOf(dx, dy, dz)
                px += dx * step; py += dy * step; pz += dz * step
                val qy = py * flat
                val rr = sqrt(px * px + qy * qy + pz * pz)
                if (rr > 1.0) { px *= 0.97; py *= 0.97; pz *= 0.97 }
                pb.add(px, qy, pz, size * (0.7 + 0.6 * r.nextDouble()), colFn(rr), al)
            }
        }
    }

    private fun emission(pb: PB, r: Random, reflection: Boolean) {
        val blue = c3(0.45, 0.62, 1.0)
        val reflCol = { _: Double -> blue }
        val emitCol = { rr: Double -> mixc(c3(1.0, 0.22, 0.35), c3(0.35, 0.95, 0.85), max(0.0, 1 - rr / 0.8) * 0.75) }
        val col: (Double) -> DoubleArray = if (reflection) reflCol else emitCol
        strands(pb, r, 90, 40, 0.40, 0.05, 40.0, col, 0.045, 0.65)
        if (!reflection) strands(pb, r, 40, 40, 0.30, 0.05, 24.0, col, 0.07, 0.65)
        for (i in 0 until 2200) pb.add(gs(r) * 0.55, gs(r) * 0.55, gs(r) * 0.55, 3.0, c3(1.0, 0.75, 0.85), 0.22)
        if (reflection) {
            glow(pb, r, 80, 0.4, c3(0.5, 0.65, 1.0), 90.0, 0.05)
            pb.add(0.0, 0.0, 0.0, 18.0, c3(0.85, 0.92, 1.0), 1.0)
        } else {
            for (i in 0 until 16) pb.add(gs(r) * 0.1, gs(r) * 0.1, gs(r) * 0.1, 11.0, c3(0.8, 0.9, 1.0), 0.9)
            glow(pb, r, 60, 0.3, c3(1.0, 0.45, 0.55), 90.0, 0.05)
        }
    }

    private fun planetary(pb: PB, r: Random) {
        val flat = 0.5 + 0.3 * r.nextDouble()
        for (i in 0 until 9000) {
            val d = unit(r)
            val rad = 0.55 + gs(r) * 0.045
            val c = mixc(c3(0.30, 1.0, 0.85), c3(1.0, 0.35, 0.35), (rad - 0.5) / 0.2)
            pb.add(d[0] * rad, d[1] * rad * flat, d[2] * rad, 5.0 + 3.0 * r.nextDouble(), c, 0.30)
        }
        glow(pb, r, 100, 0.35, c3(0.3, 0.95, 0.85), 50.0, 0.04, 0.6)
        pb.add(0.0, 0.0, 0.0, 16.0, c3(0.9, 0.95, 1.0), 1.0)
    }

    private fun remnant(pb: PB, r: Random) {
        for (s in 0 until 60) {
            val n = unit(r)
            val t0 = unit(r)
            // two directions perpendicular to n
            var ax = n[1] * t0[2] - n[2] * t0[1]; var ay = n[2] * t0[0] - n[0] * t0[2]; var az = n[0] * t0[1] - n[1] * t0[0]
            val al = sqrt(ax * ax + ay * ay + az * az) + 1e-9
            ax /= al; ay /= al; az /= al
            val bx = n[1] * az - n[2] * ay; val by = n[2] * ax - n[0] * az; val bz = n[0] * ay - n[1] * ax
            val a0 = r.nextDouble() * 6.28
            val len = 0.8 + 1.6 * r.nextDouble()
            val rr = 0.72 + gs(r) * 0.08
            val col = mixc(c3(1.0, 0.30, 0.30), c3(0.5, 0.8, 1.0), r.nextDouble())
            for (k in 0 until 70) {
                val t = a0 + len * k / 70
                val off = gs(r) * 0.05
                pb.add((ax * cos(t) + bx * sin(t)) * rr + n[0] * off + gs(r) * 0.012,
                    (ay * cos(t) + by * sin(t)) * rr + n[1] * off + gs(r) * 0.012,
                    (az * cos(t) + bz * sin(t)) * rr + n[2] * off + gs(r) * 0.012,
                    6.0 + 3.0 * r.nextDouble(), col, 0.45)
            }
        }
        glow(pb, r, 200, 0.55, c3(0.5, 0.65, 1.0), 70.0, 0.03)
        for (i in 0 until 1500) pb.add(gs(r) * 0.3, gs(r) * 0.3, gs(r) * 0.3, 4.0, c3(0.6, 0.7, 1.0), 0.10)
        pb.add(0.0, 0.0, 0.0, 14.0, c3(0.75, 0.88, 1.0), 1.0)
    }

    private fun darkNebula(pb: PB, r: Random) {
        var made = 0
        while (made < 7000) {
            val x = r.nextDouble() * 2 - 1; val y = r.nextDouble() * 2 - 1; val z = r.nextDouble() * 2 - 1
            val inside = (x * x) / 0.30 + (y * y) / 0.10 + (z * z) / 0.30 < 1.0
            if (inside && r.nextDouble() < 0.95) continue
            pb.add(x, y, z, 3.0 + 2.0 * r.nextDouble(), mixc(c3(1.0, 0.9, 0.75), c3(0.8, 0.88, 1.0), r.nextDouble()), 0.4)
            made++
        }
        glow(pb, r, 60, 0.7, c3(0.7, 0.45, 0.35), 90.0, 0.025)
    }

    /** id -> "S|E|B|I" : inclination [: extra]. S spiral, B barred spiral, E elliptical, I irregular, D big-bulge spiral. */
    private val KNOWN = mapOf(
        "M31" to "S:77", "M33" to "S:55", "M51" to "S:20", "M81" to "S:58", "M101" to "S:15", "M104" to "D:84",
        "M63" to "S:55", "M64" to "S:60", "M74" to "S:20", "M94" to "S:30", "M106" to "S:70", "M65" to "S:70",
        "M66" to "S:65", "M99" to "S:25", "M100" to "S:30", "M88" to "S:70", "M90" to "S:65", "M98" to "S:80",
        "M108" to "S:85", "M77" to "S:30", "M83" to "B:25", "M58" to "B:45", "M61" to "B:30", "M91" to "B:40",
        "M95" to "B:40", "M96" to "S:50", "M109" to "B:55", "M82" to "I:82", "M87" to "E:0", "M49" to "E:0",
        "M59" to "E:0", "M60" to "E:0", "M84" to "E:0", "M86" to "E:0", "M89" to "E:0", "M105" to "E:0",
        "M32" to "E:0", "M110" to "E:0", "M85" to "E:0", "M105" to "E:0", "M102" to "D:85", "M65" to "S:70"
    )

    fun build(d: DeepSky): Cloud {
        val r = Random(d.id.hashCode().toLong() * 2654435761L + 17L)
        val pb = PB()
        var galaxy = false
        var inc = 0.0
        when (d.type) {
            "G" -> {
                galaxy = true
                val k = KNOWN[d.id]
                val kind: String
                if (k != null) {
                    kind = k.substringBefore(":")
                    inc = k.substringAfter(":").toDouble()
                } else {
                    val u = r.nextDouble()
                    kind = if (u < 0.5) "S" else if (u < 0.65) "B" else if (u < 0.9) "E" else "I"
                    inc = 10.0 + 70.0 * r.nextDouble()
                }
                when (kind) {
                    "E" -> elliptical(pb, r, doubleArrayOf(1.0, 0.6 + 0.4 * r.nextDouble(), 0.5 + 0.4 * r.nextDouble()), 14000)
                    "I" -> irregular(pb, r, 12000)
                    "D" -> spiral(pb, r, 2, false, 1.7, 20000, 2.2)
                    "B" -> spiral(pb, r, 2, true, 1.7, 20000, 1.0)
                    else -> spiral(pb, r, if (r.nextDouble() < 0.7) 2 else 3, false, 1.5 + 0.6 * r.nextDouble(), 20000, 1.0)
                }
            }
            "GGroup" -> {
                galaxy = true
                inc = 20.0
                for (i in 0 until 4) {
                    pb.setT(0.34, gs(r) * 0.45, gs(r) * 0.12, gs(r) * 0.45, r.nextDouble() * PI)
                    if (r.nextDouble() < 0.5) spiral(pb, r, 2, false, 1.7, 5000, 1.0) else elliptical(pb, r, doubleArrayOf(1.0, 0.8, 0.7), 4000)
                }
            }
            "GPair" -> {
                galaxy = true
                inc = 25.0
                pb.setT(0.55, -0.45, 0.0, 0.0, 0.0); spiral(pb, r, 2, false, 1.7, 9000, 1.0)
                pb.setT(0.40, 0.55, 0.05, 0.1, 0.6); spiral(pb, r, 2, false, 1.7, 7000, 1.0)
            }
            "MW" -> {
                galaxy = true
                inc = 15.0
                spiral(pb, r, 4, true, 1.5, 24000, 1.2)
            }
            "GCl" -> globular(pb, r, 16000)
            "OCl" -> openCluster(pb, r, 260, 0.35)
            "PN" -> planetary(pb, r)
            "SNR" -> remnant(pb, r)
            "RfN" -> emission(pb, r, true)
            "DrkN" -> darkNebula(pb, r)
            "Cl+N" -> { emission(pb, r, false); openCluster(pb, r, 120, 0.3) }
            else -> emission(pb, r, false)
        }
        // distant background stars give the view depth when it is spun
        pb.setT(1.0, 0.0, 0.0, 0.0, 0.0)
        for (i in 0 until 500) {
            val u = unit(r)
            val rad = 2.5 + 2.5 * r.nextDouble()
            pb.add(u[0] * rad, u[1] * rad, u[2] * rad, 2.2, c3(0.9, 0.93, 1.0), 0.5)
        }
        return Cloud(pb.a, pb.n, if (galaxy) (90.0 - inc).toFloat() else 15f)
    }
}

private const val DV_VS = """
uniform mat4 uMvp;
uniform float uPx;
attribute vec3 aPos;
attribute float aSize;
attribute vec4 aCol;
varying vec4 vCol;
void main() {
    vec4 p = uMvp * vec4(aPos, 1.0);
    gl_Position = p;
    gl_PointSize = clamp(aSize * uPx / max(p.w, 0.3), 1.5, 64.0);
    vCol = aCol;
}
"""

private const val DV_FS = """
precision mediump float;
varying vec4 vCol;
uniform float uGain;
void main() {
    vec2 c = gl_PointCoord - vec2(0.5);
    float d2 = dot(c, c) * 4.0;
    if (d2 > 1.0) discard;
    float a = exp(-d2 * 4.0);
    gl_FragColor = vec4(vCol.rgb * vCol.a * a * uGain, 1.0);
}
"""

private class CloudRenderer(val cloud: Cloud) : GLSurfaceView.Renderer {
    @Volatile var yaw = 20f
    @Volatile var pitch = cloud.pitch0
    @Volatile var zoom = 1f
    @Volatile var autoSpin = true
    private val baseDist = 3.4f
    private var prog = 0
    private var buf: FloatBuffer? = null
    private val proj = FloatArray(16)
    private val mv = FloatArray(16)
    private val mvp = FloatArray(16)
    private var vw = 1
    private var vh = 1
    private var last = 0L

    private fun shader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, DV_VS))
        GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, DV_FS))
        GLES20.glLinkProgram(p)
        prog = p
        val bb = ByteBuffer.allocateDirect(cloud.count * 8 * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(cloud.data, 0, cloud.count * 8)
        fb.position(0)
        buf = fb
        GLES20.glClearColor(0.01f, 0.012f, 0.03f, 1f)
        last = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        vw = w; vh = h
        GLES20.glViewport(0, 0, w, h)
        Matrix.perspectiveM(proj, 0, 38f, w.toFloat() / max(1, h), 0.1f, 60f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - last) / 1.0e9f).coerceAtMost(0.1f)
        last = now
        if (autoSpin) yaw += 5f * dt
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
        val b = buf ?: return
        Matrix.setIdentityM(mv, 0)
        Matrix.translateM(mv, 0, 0f, 0f, -baseDist * zoom)
        Matrix.rotateM(mv, 0, pitch, 1f, 0f, 0f)
        Matrix.rotateM(mv, 0, yaw, 0f, 1f, 0f)
        Matrix.multiplyMM(mvp, 0, proj, 0, mv, 0)
        GLES20.glUseProgram(prog)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "uMvp"), 1, false, mvp, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uPx"), baseDist * vh / 900f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uGain"), 1.0f)
        val aPos = GLES20.glGetAttribLocation(prog, "aPos")
        val aSize = GLES20.glGetAttribLocation(prog, "aSize")
        val aCol = GLES20.glGetAttribLocation(prog, "aCol")
        b.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 32, b)
        GLES20.glEnableVertexAttribArray(aPos)
        b.position(3)
        GLES20.glVertexAttribPointer(aSize, 1, GLES20.GL_FLOAT, false, 32, b)
        GLES20.glEnableVertexAttribArray(aSize)
        b.position(4)
        GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, 32, b)
        GLES20.glEnableVertexAttribArray(aCol)
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, cloud.count)
        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aSize)
        GLES20.glDisableVertexAttribArray(aCol)
        b.position(0)
    }
}

/** Spin and zoom a procedural 3D impression of a nebula, cluster or galaxy. */
@Composable
fun DeepView(id: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val renderer = remember(id) {
        val d = DeepSkyCatalog.load(ctx.applicationContext).firstOrNull { it.id == id }
            ?: DeepSky(id, "", "Neb", 0.0, 0.0, 10f, 9f, "", "")
        CloudRenderer(DeepShapes.build(d))
    }
    val glRef = remember { arrayOfNulls<GLSurfaceView>(1) }
    DisposableEffect(renderer) {
        val owner = ctx as? ComponentActivity
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) glRef[0]?.onResume()
            else if (e == Lifecycle.Event.ON_PAUSE) glRef[0]?.onPause()
        }
        owner?.lifecycle?.addObserver(obs)
        onDispose {
            owner?.lifecycle?.removeObserver(obs)
            glRef[0]?.onPause()
        }
    }
    Box(modifier) {
        AndroidView(
            factory = { c ->
                GLSurfaceView(c).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glRef[0] = this
                    val scale = ScaleGestureDetector(c, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        override fun onScale(d: ScaleGestureDetector): Boolean {
                            renderer.zoom = (renderer.zoom / d.scaleFactor).coerceIn(0.4f, 2.2f)
                            return true
                        }
                    })
                    var lx = 0f
                    var ly = 0f
                    var lastCount = 0
                    setOnTouchListener { v, e ->
                        scale.onTouchEvent(e)
                        when (e.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                lx = e.x; ly = e.y; lastCount = 1
                                renderer.autoSpin = false
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                            MotionEvent.ACTION_MOVE -> {
                                if (e.pointerCount == 1 && !scale.isInProgress) {
                                    if (lastCount != 1) { lx = e.x; ly = e.y }
                                    renderer.yaw += (e.x - lx) * 0.35f
                                    renderer.pitch += (e.y - ly) * 0.35f
                                    lx = e.x; ly = e.y
                                }
                                lastCount = e.pointerCount
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                renderer.autoSpin = true
                                lastCount = 0
                            }
                        }
                        true
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private val DEEP_NOTES = mapOf(
    "M31" to "About 2.5 million light-years away, the nearest big galaxy to ours, and heading toward the Milky Way.",
    "M33" to "About 2.7 million light-years away, a loose spiral and the third-largest galaxy of our Local Group.",
    "M42" to "About 1,350 light-years away, a stellar nursery where new stars are being born right now.",
    "M1" to "About 6,500 light-years away, the remains of the supernova that Chinese astronomers recorded in 1054.",
    "M13" to "About 22,000 light-years away, with several hundred thousand stars packed into the cluster.",
    "M57" to "About 2,300 light-years away, a dying star's shell of gas seen almost end-on as a ring.",
    "M51" to "About 23 million light-years away, a spiral whose arms are being pulled by a smaller companion galaxy.",
    "M87" to "About 53 million light-years away. Its central black hole was the first ever imaged, in 2019.",
    "M104" to "About 29 million light-years away, with a dark dust lane across a very bright, large bulge.",
    "M81" to "About 12 million light-years away, a grand-design spiral in the Ursa Major group.",
    "M82" to "About 12 million light-years away, a starburst galaxy forming stars far faster than ours.",
    "M101" to "About 21 million light-years away, a large face-on spiral.",
    "M8" to "About 4,100 light-years away, a star-forming nebula visible to the naked eye from a dark site.",
    "M20" to "About 5,200 light-years away, split into three lobes by dark dust lanes.",
    "M16" to "About 7,000 light-years away, home of the Pillars of Creation.",
    "M17" to "About 5,500 light-years away, a glowing gas cloud shaped like a swan or the Greek letter omega.",
    "M27" to "About 1,200 light-years away, a planetary nebula shaped like an apple core.",
    "M22" to "About 10,400 light-years away, one of the brightest globular clusters in the sky.",
    "M4" to "About 7,200 light-years away, among the nearest globular clusters to Earth.",
    "M44" to "About 600 light-years away, the Beehive cluster, visible to the naked eye as a hazy patch.",
    "M7" to "About 1,000 light-years away, a bright open cluster in the tail of Scorpius."
)

private fun typeBlurb(t: String): String = when (t) {
    "G" -> "A galaxy: a huge system of billions of stars, gas and dust held together by gravity."
    "GCl" -> "A globular cluster: a dense ball of hundreds of thousands of old stars orbiting a galaxy."
    "OCl" -> "An open cluster: a loose group of young stars that formed from the same cloud."
    "PN" -> "A planetary nebula: the gas shell thrown off by a dying Sun-like star. It has nothing to do with planets."
    "SNR" -> "A supernova remnant: the expanding debris of a star that exploded."
    "RfN" -> "A reflection nebula: a dust cloud that shines by reflecting the light of nearby stars."
    "DrkN" -> "A dark nebula: a dense dust cloud that blocks the stars behind it."
    "GGroup" -> "A group of galaxies bound together by gravity."
    "GPair" -> "A pair of galaxies pulling on each other."
    "MW" -> "Our own galaxy, shown here as it would look from outside."
    else -> "A nebula: a cloud of gas and dust, often a nursery where new stars form."
}

fun deepFacts(ctx: Context, id: String): Facts? {
    val d = DeepSkyCatalog.load(ctx.applicationContext).firstOrNull { it.id == id } ?: return null
    val note = DEEP_NOTES[id]
    val blurb = typeBlurb(d.type) + (if (note != null) "  " + note else "") +
        "  The 3D view is an artist's impression built from the typical structure of this kind of object, not a measured map."
    val rows = ArrayList<Pair<String, String>>()
    rows.add("Type" to d.typeName)
    rows.add("Catalogue" to (if (d.ngc.isNotEmpty() && d.ngc != d.id) d.id + " / " + d.ngc else d.id))
    if (d.con.isNotEmpty()) rows.add("Constellation" to d.con)
    if (d.mag < 90f) rows.add("Brightness" to "mag " + String.format(java.util.Locale.US, "%.1f", d.mag))
    if (d.sizeArcmin > 0f) {
        val s = if (d.sizeArcmin >= 60f) String.format(java.util.Locale.US, "%.1f", d.sizeArcmin / 60f) + "\u00B0"
        else String.format(java.util.Locale.US, "%.1f", d.sizeArcmin) + "\u2032"
        rows.add("Apparent size" to s)
    }
    return Facts(blurb, rows)
}
