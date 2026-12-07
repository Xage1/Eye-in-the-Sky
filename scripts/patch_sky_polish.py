"""Sky polish: constellation-label collision fix, daylight/twilight sky tint, top-bar gradient. Run from repo root. Idempotent."""
import pathlib, sys
p = pathlib.Path("android/app/src/main/java/ke/eyesky/app/Sky.kt")
if not p.exists(): sys.exit("run from the repo root")
s = p.read_text(encoding="utf-8")
if "constellation names (after star names" in s:
    print("already patched"); sys.exit(0)

OLD_LABELS = '''                textPaint.textAlign = android.graphics.Paint.Align.CENTER
                textPaint.isFakeBoldText = false
                textPaint.textSize = 11f * density
                textPaint.color = cyan.copy(alpha = 0.6f).toArgb()
                for (ci in cd0.names.indices) {
                    val c = cd0.cnt[ci]
                    if (c >= 3) {
                        drawContext.canvas.nativeCanvas.drawText(
                            cd0.names[ci].uppercase(), cd0.sumX[ci] / c, cd0.sumY[ci] / c, textPaint
                        )
                    }
                }
            }

'''
NEW_LABELS = '''            // constellation names (after star names, so we can keep clear of them)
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

'''
DAY = '''            // daylight sky: tint the map as the Sun climbs (never over the camera view)
            val sunB = bodies.planets.firstOrNull { it.name.equals("sun", ignoreCase = true) }
            val day: Float = if (arOn || sunB == null) 0f else ((sunB.alt + 12.0) / 18.0).coerceIn(0.0, 1.0).toFloat()
            if (day > 0f) {
                drawRect(Color(0xFF2F6FB8).copy(alpha = 0.88f * day))
            }

'''
GRAD = '''        // soft shade behind the top bar so buttons stay readable
        Box(
            Modifier.fillMaxWidth().height(170.dp).background(
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xCC050816), Color.Transparent))
            )
        )
'''
reps = [
    (OLD_LABELS, "            }\n\n"),
    ("            // constellation lines and names\n", DAY + "            // constellation lines and names\n"),
    ("                val m = stars[i].mag\n",
     "                val m = stars[i].mag\n                if (day > 0f && m > 6f - 6.5f * day) { vis[i] = false; continue }\n"),
    ("            // Sun, Moon and planets\n", NEW_LABELS + "            // Sun, Moon and planets\n"),
    ("        // top bar\n", GRAD + "        // top bar\n"),
]
for old, new in reps:
    if s.count(old) != 1: sys.exit("anchor not found, nothing changed:\n" + old[:90])
    s = s.replace(old, new)

def add_import(src, line, after):
    if line in src: return src
    if after not in src: sys.exit("import anchor missing: " + after)
    return src.replace(after, after + line, 1)
s = add_import(s, "import androidx.compose.foundation.background\n", "import androidx.compose.foundation.clickable\n")
s = add_import(s, "import androidx.compose.foundation.layout.height\n", "import androidx.compose.foundation.clickable\n")
p.write_text(s, encoding="utf-8"); print("patched Sky.kt")
