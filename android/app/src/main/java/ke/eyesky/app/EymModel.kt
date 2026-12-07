package ke.eyesky.app

import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

/**
 * A satellite model converted from NASA's public 3D Resources (see assets/models and licenses.txt).
 * File format "EYM1": header, then chunks of at most 65 000 vertices. Each vertex is
 * 3 x int16 position, 3 x int8 normal, 3 x uint8 colour.
 * Positions are scaled so the longest side of the model is 2 (half-extent 1); [half] is the box as a fraction of that.
 */
class EymModel(val half: FloatArray, val realMetres: Float, val chunks: List<Chunk>) {
    /** Interleaved floats: x y z  nx ny nz  r g b  (9 per vertex). */
    class Chunk(val verts: FloatBuffer, val indices: ShortBuffer, val indexCount: Int)

    companion object {
        const val STRIDE_BYTES = 36
        private val cache = HashMap<String, EymModel?>()

        @Synchronized
        fun load(ctx: Context, name: String): EymModel? = cache.getOrPut(name) {
            try {
                parse(ctx.assets.open("models/$name.eym").use { it.readBytes() })
            } catch (e: Exception) {
                android.util.Log.e("EyeSkyModel", "$name: ${e.message}")
                null
            }
        }

        fun parse(bytes: ByteArray): EymModel {
            val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(b.getInt(0) == 0x31204D59 || String(bytes, 0, 4) == "EYM1") { "not an EYM1 file" }
            val half = floatArrayOf(b.getFloat(4), b.getFloat(8), b.getFloat(12))
            val real = b.getFloat(16)
            val n = b.getInt(20)
            var o = 24
            val out = ArrayList<Chunk>(n)
            repeat(n) {
                val nv = b.getInt(o); val ni = b.getInt(o + 4); o += 8
                val vb = ByteBuffer.allocateDirect(nv * STRIDE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()
                for (v in 0 until nv) {
                    val q = o + v * 12
                    vb.put(b.getShort(q) / 32767f * half[0])
                    vb.put(b.getShort(q + 2) / 32767f * half[1])
                    vb.put(b.getShort(q + 4) / 32767f * half[2])
                    vb.put(b.get(q + 6) / 127f); vb.put(b.get(q + 7) / 127f); vb.put(b.get(q + 8) / 127f)
                    vb.put((bytes[q + 9].toInt() and 255) / 255f)
                    vb.put((bytes[q + 10].toInt() and 255) / 255f)
                    vb.put((bytes[q + 11].toInt() and 255) / 255f)
                }
                vb.position(0)
                o += nv * 12
                val ib = ByteBuffer.allocateDirect(ni * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
                for (k in 0 until ni) ib.put(b.getShort(o + k * 2))
                ib.position(0)
                o += ni * 2
                out.add(Chunk(vb, ib, ni))
            }
            return EymModel(half, real, out)
        }
    }
}
