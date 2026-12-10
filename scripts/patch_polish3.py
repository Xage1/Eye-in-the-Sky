import os, sys
BASE = "android/app/src/main/java/ke/eyesky/app/"
if not os.path.exists(BASE + "Sky.kt"):
    sys.exit("Run this from the repo root (F:\\devops\\Eye-in-the-Sky).")
sky = open(BASE + "Sky.kt", encoding="utf-8").read()
if "timeOffsetMs" in sky:
    print("Sky.kt already patched"); sys.exit(0)
if "DeepSkyState" not in sky:
    sys.exit("Run scripts\\patch_deepsky.py first (nothing written).")

def one(t, a, b):
    if t.count(a) != 1:
        sys.exit("Anchor not found in Sky.kt (nothing written):\n" + a[:150])
    return t.replace(a, b)

sky = one(sky, "    LaunchedEffect(Unit) { Premium.refresh(); premium = Premium.active }\n",
"""    LaunchedEffect(Unit) { Premium.refresh(); premium = Premium.active }
    var timeOffsetMs by remember { mutableStateOf(0L) }
    var showTime by remember { mutableStateOf(false) }
    fun skyNow(): Long = System.currentTimeMillis() + timeOffsetMs
""")
sky = one(sky, "starVectors(stars, la, lo, System.currentTimeMillis(), vec)", "starVectors(stars, la, lo, skyNow(), vec)")
sky = one(sky, "deep.update(la, lo, System.currentTimeMillis())", "deep.update(la, lo, skyNow())")
sky = one(sky, "conVectors(cd0, laL, loL, System.currentTimeMillis())", "conVectors(cd0, laL, loL, skyNow())")
sky = one(sky, "cam, density, gold, textPaint, System.currentTimeMillis())", "cam, density, gold, textPaint, skyNow())")
sky = one(sky, "cur = altAzOf(ra, dec, la, lo, now)", "cur = altAzOf(ra, dec, la, lo, skyNow())")
sky = one(sky, "SkyTravel.plansFor(ra, dec, now, needDark)", "SkyTravel.plansFor(ra, dec, skyNow(), needDark)")
BOX = "    Box(Modifier.fillMaxSize().background(if (arActive) Color.Transparent else bg)) {\n"
sky = one(sky, BOX, "    // while time-travelling the live planets, Sun, Moon and satellites would be wrong, so they are not drawn\n"
          "    val shownBodies = if (timeOffsetMs != 0L) Bodies(emptyList(), emptyList(), null) else bodies\n\n" + BOX)

# drawing section: use shownBodies, and a client-side Sun while time-travelling
mark = "            // daylight sky: tint the map as the Sun climbs (never over the camera view)\n"
if sky.count(mark) != 1:
    sys.exit("Anchor not found in Sky.kt (nothing written):\n" + mark)
i = sky.index(mark) + len(mark)
head, tail = sky[:i], sky[i:]
tail = tail.replace("bodies.planets", "shownBodies.planets").replace("bodies.sats", "shownBodies.sats").replace("bodies.iss", "shownBodies.iss")
OLD_DAY = "            val day: Float = if (arOn || sunB == null) 0f else ((sunB.alt + 12.0) / 18.0).coerceIn(0.0, 1.0).toFloat()\n"
if tail.count(OLD_DAY) != 1:
    sys.exit("Anchor not found in Sky.kt (nothing written):\n" + OLD_DAY)
tail = tail.replace(OLD_DAY,
"""            val laS = lat
            val loS = lon
            val day: Float = if (arOn) 0f
            else if (timeOffsetMs != 0L && laS != null && loS != null) ((sunAltitude(laS, loS, skyNow()) + 12.0) / 18.0).coerceIn(0.0, 1.0).toFloat()
            else if (sunB == null) 0f
            else ((sunB.alt + 12.0) / 18.0).coerceIn(0.0, 1.0).toFloat()
""")
sky = head + tail

# menu: dark backing + Time link + time banner
a = 'Row(verticalAlignment = Alignment.CenterVertically) {\n                Text(if (premium) "Search'
b = '            if (target != null) {\n                Text("Clear target: " + (target?.title ?: ""), color = dim, style = MaterialTheme.typography.labelSmall,\n                    modifier = Modifier.clickable { target = null }.padding(horizontal = 8.dp, vertical = 2.dp))\n            }\n'
if sky.count(a) != 1 or sky.count(b) != 1:
    sys.exit("Anchor not found in Sky.kt (nothing written): menu block")
s0 = sky.index(a)
s1 = sky.index(b) + len(b)
blk = sky[s0:s1]
blk = blk.replace(".padding(horizontal = 8.dp, vertical = 2.dp))", ".background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))")
ROWEND = "            }\n            if (virtName != null) {\n"
if blk.count(ROWEND) != 1:
    sys.exit("Anchor not found in Sky.kt (nothing written): menu row end")
blk = blk.replace(ROWEND,
"""                Text("Time \\u23F1", color = cyan,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable { showTime = true }.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
            if (timeOffsetMs != 0L) {
                Text("Time travel: " + timeLabel(skyNow()) + "  (tap to return to now)", color = gold,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable { timeOffsetMs = 0L }.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
            if (virtName != null) {
""")
sky = sky[:s0] + blk + sky[s1:]

# dialogs
sky = one(sky, "        offer?.let { o ->\n",
"""        if (showTime) {
            TimeDialog(timeOffsetMs, target, lat, lon, { timeOffsetMs = it }, { showTime = false })
        }
        offer?.let { o ->
""")
sky = one(sky, "                onDismiss = { offer = null }\n",
"""                waitText = remember(o) { waitLabel(o.target, lat, lon, System.currentTimeMillis()) },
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
                            selected = Triple(o.target.title, "Viewing at " + timeLabel(wt) + "\\nfrom where you are", o.target.kind)
                            offer = null
                        }
                    }
                },
                onDismiss = { offer = null }
""")
open(BASE + "Sky.kt", "w", encoding="utf-8").write(sky)
print("Patched Sky.kt")
