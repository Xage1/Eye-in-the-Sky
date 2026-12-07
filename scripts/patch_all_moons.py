# All known moons: outer-moons toggle, tap-a-moon in 3D, dynamic depth range. Run from the repo root.
import os, sys
BASE = os.path.join("android", "app", "src", "main", "java", "ke", "eyesky", "app")
def rd(p):
    with open(p, encoding="utf-8") as f: return f.read()
def wr(p, s):
    with open(p, "w", encoding="utf-8") as f: f.write(s)

FIELDS = '''    @Volatile var showOuter = false
    private var aspectF = 1f
    @Volatile private var halfRad = 0.3
    private var outerSphere: Mesh? = null

    /** Frames the view so the outermost visible orbit fits. */
    fun updateExtent() {
        val pr = MoonOrbits.planetRadiusKm[spec.key] ?: 1.0
        var far = moonDefs.maxOfOrNull { it.aKm * (1.0 + it.e) } ?: 0.0
        if (showOuter) far = maxOf(far, MoonOrbits.outerOf(spec.key).maxOfOrNull { it.aKm * (1.0 + it.e) } ?: 0.0)
        val moonExt = if (far <= 0.0) 0.0 else (MoonOrbits.displayDist(far / pr) * 0.8).coerceIn(2.6, if (showOuter) 8.5 else 5.0)
        val base = if (spec.kind == 5f) (if (spec.key == "iss") 6.0 else 3.4) else if (spec.rings) 2.4 else 1.15
        baseDist = (maxOf(base, moonExt) / sin(halfRad)).toFloat()
    }
'''
TAP = '''                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (e.actionMasked == MotionEvent.ACTION_UP && onMoonTap != null && e.eventTime - t0 < 350 &&
                                Math.hypot((e.x - dx0).toDouble(), (e.y - dy0).toDouble()) < 14.0 * c.resources.displayMetrics.density
                            ) {
                                var bestL: MoonLabel? = null
                                var bd = 40f * c.resources.displayMetrics.density
                                for (l in renderer.moonLabels) {
                                    if (!l.visible) continue
                                    val dd = Math.hypot((l.x - e.x).toDouble(), (l.y - e.y).toDouble()).toFloat()
                                    if (dd < bd) { bd = dd; bestL = l }
                                }
                                bestL?.let { onMoonTap.invoke(it.name) }
                            }
'''
V = [
 ("    @Volatile var timeScale = 1.0\n", "    @Volatile var timeScale = 1.0\n" + FIELDS),
 ("        moonSphere = buildSphere(24, 48)\n", "        moonSphere = buildSphere(24, 48)\n        outerSphere = buildSphere(8, 16)\n"),
 ("            drawMesh(ms)\n", "            drawMesh(if (d.outer) (outerSphere ?: ms) else ms)\n"),
 ("        for (m in MoonOrbits.positions(spec.key, simMs.toLong())) {\n", "        for (m in MoonOrbits.positions(spec.key, simMs.toLong(), showOuter)) {\n"),
 ("            val r = 0.05f + 0.45f * sqrt((d.radiusKm / pr).toFloat())\n",
  "            val r = if (d.outer) 0.03f else if (d.radiusKm <= 0.0) 0.04f else 0.05f + 0.45f * sqrt((d.radiusKm / pr).toFloat())\n"),
 ("labels.add(MoonLabel(d.name, sx, sy, !hidden))", "labels.add(MoonLabel(d.name, sx, sy, !hidden, d.outer))"),
 ("        Matrix.perspectiveM(proj, 0, fovV, aspect, 0.1f, 80f)\n", "        aspectF = aspect\n        Matrix.perspectiveM(proj, 0, fovV, aspect, 0.1f, 80f)\n"),
 ("        val dist = baseDist * zoom\n", "        val dist = baseDist * zoom\n        if (moonDefs.isNotEmpty()) Matrix.perspectiveM(proj, 0, 38f, aspectF, maxOf(0.1f, dist * 0.1f), dist * 6f + 120f)\n"),
 ("                var lastCount = 0\n", "                var lastCount = 0\n                var dx0 = 0f\n                var dy0 = 0f\n                var t0 = 0L\n"),
 ("                            lx = e.x; ly = e.y; lastCount = 1\n", "                            lx = e.x; ly = e.y; lastCount = 1\n                            dx0 = e.x; dy0 = e.y; t0 = e.eventTime\n"),
 ("                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {\n", TAP),
 ("    onMoonTap: ((String) -> Unit)? = null\n) {\n", "    onMoonTap: ((String) -> Unit)? = null,\n    showOuter: Boolean = false\n) {\n"),
 ("    renderer.timeScale = timeScale\n", "    renderer.timeScale = timeScale\n    if (renderer.showOuter != showOuter) {\n        renderer.showOuter = showOuter\n        renderer.updateExtent()\n    }\n"),
]
O = [
 ("    var speed by remember(target.kind) { mutableStateOf(1.0) }\n", "    var speed by remember(target.kind) { mutableStateOf(1.0) }\n    var showOuter by remember(target.kind) { mutableStateOf(false) }\n"),
 ("    val appCtx = androidx.compose.ui.platform.LocalContext.current\n", "    val appCtx = androidx.compose.ui.platform.LocalContext.current\n    remember(target.kind) { MoonOrbits.load(appCtx) }\n"),
 ("timeScale = speed, onMoonTap = { moonOpen = it })", "timeScale = speed, onMoonTap = { moonOpen = it }, showOuter = showOuter)"),
 ("                if (MoonOrbits.moonsOf(key).isNotEmpty()) {\n",
  """                if (MoonOrbits.outerOf(key).isNotEmpty()) {
                    TextButton(
                        onClick = { showOuter = !showOuter },
                        modifier = Modifier.systemBarsPadding().align(Alignment.TopEnd).padding(end = 8.dp)
                    ) { Text(if (showOuter) "Outer moons: on" else "Outer moons: off", color = if (showOuter) gold else dim) }
                }
                if (MoonOrbits.moonsOf(key).isNotEmpty()) {
"""),
]

def apply(s, edits):
    bad = [e[0][:60] for e in edits if s.count(e[0]) != 1]
    if bad: return s, bad
    for a, b in edits: s = s.replace(a, b)
    return s, []

def main():
    pv, po = os.path.join(BASE, "Viewer3D.kt"), os.path.join(BASE, "ObjectScreen.kt")
    for p in (pv, po, os.path.join(BASE, "MoonOrbits.kt"), os.path.join(BASE, "Moons.kt")):
        if not os.path.exists(p): print("Missing", p, "(run from the repo root)"); sys.exit(1)
    sv, so = rd(pv), rd(po)
    if "showOuter" in sv or "showOuter" in so: print("Already patched."); return
    # replace the extent block in onSurfaceChanged
    i0 = sv.find("        val moonExt = if (moonDefs.isEmpty()) 0.0 else\n")
    endm = "        baseDist = (extent / sin(half)).toFloat()\n"
    i1 = sv.find(endm)
    bad = []
    if i0 < 0 or i1 < i0: bad.append("extent block")
    sv2, b1 = apply(sv, V) if i0 >= 0 else (sv, [])
    so2, b2 = apply(so, O)
    bad += b1 + b2
    if bad: print("Anchors missing:", bad, "- NOTHING WRITTEN. Send me this."); sys.exit(1)
    i0 = sv2.find("        val moonExt = if (moonDefs.isEmpty()) 0.0 else\n"); i1 = sv2.find(endm)
    sv2 = sv2[:i0] + "        halfRad = half\n        updateExtent()\n" + sv2[i1 + len(endm):]
    wr(pv, sv2); wr(po, so2)
    lic = os.path.join("android", "app", "src", "main", "assets", "licenses.txt")
    if os.path.exists(lic):
        t = rd(lic)
        if "Planetary Satellite Mean Elements" not in t:
            wr(lic, t.rstrip("\n") + "\n\nMoon orbits and sizes: NASA/JPL Solar System Dynamics, Planetary Satellite Mean Elements and Physical Parameters (ssd.jpl.nasa.gov/sats). Positions are approximate mean-element positions.\n")
    print("Patched Viewer3D.kt and ObjectScreen.kt")
main()
