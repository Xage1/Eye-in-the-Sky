"""Constellation lines + names in the sky view, with an on/off toggle, plus licence credit in About. Run from repo root. Idempotent."""
import pathlib, sys
APP = pathlib.Path("android/app/src/main/java/ke/eyesky/app")
sky_p, les_p = APP / "Sky.kt", APP / "Lessons.kt"
for p in (sky_p, les_p):
    if not p.exists(): sys.exit("missing " + str(p) + " - run from the repo root")
sky = sky_p.read_text(encoding="utf-8")
les = les_p.read_text(encoding="utf-8")
if "conVectors(" in sky:
    print("already patched"); sys.exit(0)

DRAW = '''            // constellation lines and names
            val cd0 = conData
            val laL = lat
            val loL = lon
            if (showLines && cd0 != null && laL != null && loL != null) {
                conVectors(cd0, laL, loL, System.currentTimeMillis())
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
                textPaint.textAlign = android.graphics.Paint.Align.CENTER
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
sky_reps = [
("    var showWeather by remember { mutableStateOf(false) }\n",
 "    var showWeather by remember { mutableStateOf(false) }\n"
 "    val conData = remember { loadConData(ctx) }\n"
 "    var showLines by remember { mutableStateOf(locPrefs.getBoolean(\"con_lines\", true)) }\n"),
("            // stars\n            val n = stars.size\n", DRAW + "            // stars\n            val n = stars.size\n"),
("""                modifier = Modifier.clickable { manLat = lat?.toString() ?: ""; manLon = lon?.toString() ?: ""; showManual = true })
        }
""",
"""                modifier = Modifier.clickable { manLat = lat?.toString() ?: ""; manLon = lon?.toString() ?: ""; showManual = true })
            Text(if (showLines) "Constellation lines: on" else "Constellation lines: off", color = cyan,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.clickable {
                    showLines = !showLines
                    locPrefs.edit().putBoolean("con_lines", showLines).apply()
                })
        }
"""),
]
for old, new in sky_reps:
    if sky.count(old) != 1: sys.exit("Sky.kt anchor not found, nothing changed:\n" + old[:80])
    sky = sky.replace(old, new)

lines = les.split("\n")
idx = [i for i, l in enumerate(lines) if "Weather: OpenWeatherMap." in l]
if len(idx) != 1: sys.exit("Lessons.kt credit anchor not found, nothing changed")
cred = lines[idx[0]].replace("Weather: OpenWeatherMap.", "Constellation lines: d3-celestial by Olaf Frohn (BSD licence, see below).")
lines.insert(idx[0] + 1, cred)
les = "\n".join(lines)
LIC_OLD = "                Spacer(Modifier.height(30.dp))\n"
if les.count(LIC_OLD) != 1: sys.exit("Lessons.kt licence anchor not found, nothing changed")
LIC_NEW = '''                Spacer(Modifier.height(20.dp))
                Text("Open-source licences", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(6.dp))
                val licCtx = androidx.compose.ui.platform.LocalContext.current
                val licText = remember {
                    try { licCtx.assets.open("licenses.txt").bufferedReader().use { it.readText() } } catch (e: Exception) { "" }
                }
                Text(licText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
'''
les = les.replace(LIC_OLD, LIC_NEW + LIC_OLD)
sky_p.write_text(sky, encoding="utf-8"); les_p.write_text(les, encoding="utf-8")
print("patched Sky.kt and Lessons.kt")
