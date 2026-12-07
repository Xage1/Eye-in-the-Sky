import os, sys

BASE = "android/app/src/main/java/ke/eyesky/app/"
if not os.path.exists(BASE + "Sky.kt"):
    sys.exit("Run this from the repo root (F:\\devops\\Eye-in-the-Sky).")


def rd(n):
    return open(BASE + n, encoding="utf-8").read()


def apply(name, text, pairs):
    for a, b in pairs:
        if text.count(a) != 1:
            sys.exit("Anchor not found in " + name + " (nothing written):\n" + a[:140])
        text = text.replace(a, b)
    return text


sky = rd("Sky.kt")
act = rd("MainActivity.kt")
obj = rd("ObjectScreen.kt")

if "DeepSkyState" in sky:
    print("Sky.kt already patched")
else:
    SKY_STATE = """    val markers = remember { ArrayList<Marker>() }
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
"""
    HANDLERS = """    LaunchedEffect(lat, lon) {
        val la = lat
        val lo = lon
        if (la != null && lo != null) {
            while (true) {
                deep.update(la, lo, System.currentTimeMillis())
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
        if (cur == null && ra != null && dec != null) cur = altAzOf(ra, dec, la, lo, now)
        val tg = SkyTarget(h.title, h.kind, ra, dec, h.bodyName)
        if (cur == null) {
            android.widget.Toast.makeText(ctx, h.title + " is not above your horizon right now.", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        if (cur.alt >= 3.0) {
            target = tg
            selected = Triple(h.title, h.subtitle + "\\nalt " + cur.alt.roundToInt() + DEG + "   az " + cur.az.roundToInt() + DEG, h.kind)
        } else if (h.isSat || ra == null || dec == null) {
            android.widget.Toast.makeText(
                ctx, h.title + " moves fast and is below your horizon now. Search again when it is above.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        } else {
            val needDark = h.bodyName?.equals("sun", ignoreCase = true) != true
            offer = TravelOffer(tg, SkyTravel.plansFor(ra, dec, now, needDark))
        }
    }

    Box(Modifier.fillMaxSize().background(if (arActive) Color.Transparent else bg)) {
"""
    UI = """                    locPrefs.edit().putBoolean("con_lines", showLines).apply()
                })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (premium) "Search \\u2726" else "Search (Premium)", color = gold,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable { showSearch = true }.padding(horizontal = 8.dp, vertical = 2.dp))
                Text(if (showDeep) "Deep sky: on" else "Deep sky: off", color = cyan,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable {
                        showDeep = !showDeep
                        alignPrefs.edit().putBoolean("deep_on", showDeep).apply()
                    }.padding(horizontal = 8.dp, vertical = 2.dp))
                Text(if (showMw) "Milky Way: on" else "Milky Way: off", color = cyan,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable {
                        showMw = !showMw
                        alignPrefs.edit().putBoolean("mw_on", showMw).apply()
                    }.padding(horizontal = 8.dp, vertical = 2.dp))
            }
            if (virtName != null) {
                Text("Return to my location", color = gold, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable { leaveVirtual() }.padding(horizontal = 8.dp, vertical = 2.dp))
            }
            if (target != null) {
                Text("Clear target: " + (target?.title ?: ""), color = dim, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable { target = null }.padding(horizontal = 8.dp, vertical = 2.dp))
            }
"""
    DIALOGS = """        if (showWeather) WeatherDialog(lat, lon) { showWeather = false }
        if (showSearch) {
            SkySearchDialog(premium, stars, bodies, deep.items, { showSearch = false }) { h ->
                showSearch = false
                handlePick(h)
            }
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
                        "Viewing from " + p.name + "\\nrises to " + p.objAlt.roundToInt() + DEG + " there",
                        o.target.kind
                    )
                },
                onDismiss = { offer = null }
            )
        }
"""
    sky = apply("Sky.kt", sky, [
        ("private class Cam {", "internal class Cam {"),
        ("private class Marker(", "internal class Marker("),
        ("    val markers = remember { ArrayList<Marker>() }\n", SKY_STATE),
        ("""    LaunchedEffect(lat, lon) {
        val la = lat
        val lo = lon
        if (la != null && lo != null) {
            declDeg = GeomagneticField(
                la.toFloat(), lo.toFloat(), altM.toFloat(), System.currentTimeMillis()
            ).declination.toDouble()""",
         """    LaunchedEffect(lat, lon, virtName) {
        // the phone's compass lives at the real place, even while we look at the sky from a virtual one
        val la = if (virtName != null) realPos[0] else lat
        val lo = if (virtName != null) realPos[1] else lon
        if (la != null && lo != null) {
            declDeg = GeomagneticField(
                la.toFloat(), lo.toFloat(), altM.toFloat(), System.currentTimeMillis()
            ).declination.toDouble()"""),
        ("    Box(Modifier.fillMaxSize().background(if (arActive) Color.Transparent else bg)) {\n", HANDLERS),
        ("            // constellation lines and names\n",
         "            if (showMw && !arActive) drawMilkyWay(deep, cam, day)\n"
         "            if (showDeep) drawDeepSky(deep, cam, day, arActive, density, textPaint, markers)\n\n"
         "            // constellation lines and names\n"),
        ("            // centre reticle\n",
         "            target?.let { tg ->\n"
         "                val laG = lat\n"
         "                val loG = lon\n"
         "                if (laG != null && loG != null) drawTargetGuide(tg, bodies, laG, loG, cam, density, gold, textPaint, System.currentTimeMillis())\n"
         "            }\n\n"
         "            // centre reticle\n"),
        ("""                    locPrefs.edit().putBoolean("con_lines", showLines).apply()
                })
""", UI),
        ("        if (showWeather) WeatherDialog(lat, lon) { showWeather = false }\n", DIALOGS),
    ])
    open(BASE + "Sky.kt", "w", encoding="utf-8").write(sky)
    print("Patched Sky.kt")

if "GalleryScreen" in act:
    print("MainActivity.kt already patched")
else:
    act = apply("MainActivity.kt", act, [
        ("""    } else if (loggedIn && page == "about") {
        AboutScreen(onBack = { page = "" })
""", """    } else if (loggedIn && page == "gallery") {
        GalleryScreen(onBack = { page = "" })
    } else if (loggedIn && page == "about") {
        AboutScreen(onBack = { page = "" })
"""),
        ("""onLessons = { page = "lessons" }, onAbout = { page = "about" }, onLogout = {""",
         """onLessons = { page = "lessons" }, onGallery = { page = "gallery" }, onAbout = { page = "about" }, onLogout = {"""),
        ("""               onLessons: () -> Unit, onAbout: () -> Unit, onLogout: () -> Unit) {""",
         """               onLessons: () -> Unit, onAbout: () -> Unit, onLogout: () -> Unit,
               onGallery: () -> Unit = {}) {"""),
        ("""        OutlinedButton(onClick = onLessons, modifier = Modifier.fillMaxWidth()) { Text("Lessons") }
""", """        OutlinedButton(onClick = onLessons, modifier = Modifier.fillMaxWidth()) { Text("Lessons") }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth()) { Text("Spacecraft gallery") }
"""),
    ])
    open(BASE + "MainActivity.kt", "w", encoding="utf-8").write(act)
    print("Patched MainActivity.kt")

if "galleryFacts" in obj:
    print("ObjectScreen.kt already patched")
else:
    obj = apply("ObjectScreen.kt", obj, [
        ('else if (key == "sat") satBodySpec(target.title) else', 'else if (key == "sat" || key == "gal") satBodySpec(target.title) else'),
        ('try { if (key != "m") info = Api.objectInfo(target.kind) }', 'try { if (key != "m" && key != "gal") info = Api.objectInfo(target.kind) }'),
        ("    val facts = FACTS[key]\n", '    val facts = FACTS[key] ?: (if (key == "gal") galleryFacts(target.title) else null)\n'),
    ])
    open(BASE + "ObjectScreen.kt", "w", encoding="utf-8").write(obj)
    print("Patched ObjectScreen.kt")

lic = "android/app/src/main/assets/licenses.txt"
if os.path.exists(lic):
    s = open(lic, encoding="utf-8").read()
    if "OpenNGC" not in s:
        open(lic, "a", encoding="utf-8").write(
            "\n\nDeep-sky catalogue: OpenNGC by Mattia Verga and contributors (https://github.com/mattiaverga/OpenNGC), "
            "licensed CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/). The data file assets/deepsky.json is a reduced, "
            "converted copy and is shared under the same licence.\n")
        print("Added OpenNGC credit to licenses.txt")
