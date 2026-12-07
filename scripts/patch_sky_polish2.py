"""Sky polish 2: close button + tap-again-to-close on the info card, planet label fixes, no star names under the HUD. Run from repo root. Idempotent."""
import pathlib, sys
p = pathlib.Path("android/app/src/main/java/ke/eyesky/app/Sky.kt")
if not p.exists(): sys.exit("run from the repo root")
s = p.read_text(encoding="utf-8")
if "tap the same object again to close" in s:
    print("already patched"); sys.exit(0)

reps = [
# 1. tapping the already-selected object closes the card
("                        selected = if (best < Float.MAX_VALUE) Triple(title, detail, kind) else null\n",
 "                        // tap the same object again to close the card\n"
 "                        selected = if (best < Float.MAX_VALUE && selected?.first != title) Triple(title, detail, kind) else null\n"),
# 2. explicit Close button above the card
("            selected?.let { (t, d, k) ->\n                Surface(",
 "            selected?.let { (t, d, k) ->\n"
 "                Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {\n"
 "                    TextButton(onClick = { selected = null }) { Text(\"Close\", color = dim) }\n"
 "                }\n"
 "                Surface("),
# 3. no star names under the compass/location readout
("                if (vis[i] && s.mag <= 2.3f && s.name.isNotEmpty()) {\n",
 "                if (vis[i] && s.mag <= 2.3f && s.name.isNotEmpty() &&\n"
 "                    !(py[i] < 140f * density && px[i] > w * 0.2f && px[i] < w * 0.8f)\n"
 "                ) {\n"),
# 4. planet labels: left-aligned beside the dot again, and clear of star names
("""                textPaint.color = col.toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    label, cam.outX + (rad + 5f) * density, cam.outY - 4f * density, textPaint
                )""",
"""                textPaint.textAlign = android.graphics.Paint.Align.LEFT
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
                drawContext.canvas.nativeCanvas.drawText(label, plx, ply, textPaint)"""),
]
for old, new in reps:
    if s.count(old) != 1: sys.exit("anchor not found, nothing changed:\n" + old[:90])
    s = s.replace(old, new)
p.write_text(s, encoding="utf-8"); print("patched Sky.kt")
