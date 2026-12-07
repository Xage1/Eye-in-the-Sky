# Adds moons (real-time orbits, tappable names, moon cards) to Viewer3D.kt and ObjectScreen.kt.
# Safe: if any anchor is missing nothing is written. Run from the repo root.
import sys, os

BASE = os.path.join("android", "app", "src", "main", "java", "ke", "eyesky", "app")

def rd(p):
    with open(p, encoding="utf-8") as f:
        return f.read()

def wr(p, s):
    with open(p, "w", encoding="utf-8") as f:
        f.write(s)

def apply(name, s, edits):
    bad = []
    for i, (old, new) in enumerate(edits):
        n = s.count(old)
        if n != 1:
            bad.append((i, n, old[:70].replace("\n", "\\n")))
        else:
            s = s.replace(old, new)
    return s, bad

def add_import(s, line, after):
    if line in s:
        return s
    return s.replace(after, after + "\n" + line, 1) if after in s else s

# ---------------------------------------------------------------- Viewer3D.kt
V = [
("""@Volatile var autoSpin = true
""", """@Volatile var autoSpin = true
    @Volatile var timeScale = 1.0
    @Volatile var sysYaw = 0f
    @Volatile var moonLabels: List<MoonLabel> = emptyList()
    private val moonDefs = MoonOrbits.moonsOf(spec.key)
    val zoomMax = if (moonDefs.isNotEmpty()) 3.4f else 2.4f
    val zoomMin = if (moonDefs.isNotEmpty()) 0.3f else 0.45f
    private var simMs = System.currentTimeMillis().toDouble()
    private var moonSphere: Mesh? = null
    private var texNeutral = 0
    private var viewW = 1
    private var viewH = 1
    private val frameMv = FloatArray(16)
    private val vIn = FloatArray(4)
    private val vOut = FloatArray(4)
    private val vClip = FloatArray(4)
    private val orbitBufs: List<FloatBuffer> by lazy {
        moonDefs.map { d ->
            val p = MoonOrbits.orbitPath(d, 120)
            val q = FloatArray(p.size)
            var i = 0
            while (i + 2 < p.size) {
                q[i] = p[i]; q[i + 1] = p[i + 2]; q[i + 2] = -p[i + 1]
                i += 3
            }
            floatBuf(q)
        }
    }
"""),
("""        sphere = buildSphere(96, 192)
""", """        sphere = buildSphere(96, 192)
        moonSphere = buildSphere(24, 48)
"""),
("""        texSky = loadTexture("milkyway.jpg")
""", """        texSky = loadTexture("milkyway.jpg")
        texNeutral = loadTexture(null)
"""),
("""        val extent = if (spec.kind == 5f) (if (spec.key == "iss") 6.0 else 3.4) else if (spec.rings) 2.4 else 1.15
""", """        viewW = width
        viewH = height
        val moonExt = if (moonDefs.isEmpty()) 0.0 else
            (MoonOrbits.displayDist(moonDefs.maxOf { it.aKm * (1.0 + it.e) } / (MoonOrbits.planetRadiusKm[spec.key] ?: 1.0)) * 0.8).coerceIn(2.6, 5.0)
        val extent = maxOf(
            if (spec.kind == 5f) (if (spec.key == "iss") 6.0 else 3.4) else if (spec.rings) 2.4 else 1.15,
            moonExt
        )
"""),
("""    if (uKind > 5.5) {
""", """    if (uKind > 6.5) {
        vec3 L = normalize(uLight);
        float ndl = dot(N, L);
        float lit = smoothstep(-0.04, 0.22, ndl);
        float n1 = noise(vPos * 5.0);
        float n2 = noise(vPos * 17.0);
        float n3 = noise(vPos * 43.0);
        float g = 0.62 + 0.45 * n1 + 0.22 * n2 + 0.12 * n3;
        g *= 1.0 - 0.28 * smoothstep(0.62, 0.72, noise(vPos * 13.0));
        col = uStar * g * (uAmbient + (1.0 - uAmbient) * lit);
    } else if (uKind > 5.5) {
"""),
("""        time += dt
        if (autoSpin) yaw += spec.spinDegPerSec * dt
""", """        time += dt
        simMs = if (timeScale == 1.0) System.currentTimeMillis().toDouble() else simMs + dt * 1000.0 * timeScale
        if (autoSpin) yaw += spec.spinDegPerSec * dt
"""),
("""        bind(texBody, spec.kind, ambient, 1f, atm)
        drawMesh(sphere)
""", """        bind(texBody, spec.kind, ambient, 1f, atm)
        drawMesh(sphere)
        drawMoons(ringMv)
"""),
("""    override fun onDrawFrame(gl: GL10?) {
""", """    /** Orbit rings, moons and their screen labels. Scene unit = planet radius, planet north = +Y. */
    private fun drawMoons(base: FloatArray) {
        if (moonDefs.isEmpty()) return
        val ms = moonSphere ?: return
        System.arraycopy(base, 0, frameMv, 0, 16)
        Matrix.rotateM(frameMv, 0, sysYaw, 0f, 1f, 0f)

        // orbit rings
        System.arraycopy(frameMv, 0, mv, 0, 16)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
        bind(texNeutral, 4f, 1f, 0.3f, null)
        val aPos = GLES20.glGetAttribLocation(prog, "aPos")
        val aNormal = GLES20.glGetAttribLocation(prog, "aNormal")
        val aUV = GLES20.glGetAttribLocation(prog, "aUV")
        if (aNormal >= 0) GLES20.glDisableVertexAttribArray(aNormal)
        if (aUV >= 0) GLES20.glDisableVertexAttribArray(aUV)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glDepthMask(false)
        for (b in orbitBufs) {
            b.position(0)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 12, b)
            GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, 121)
        }
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)

        // moons
        val pr = MoonOrbits.planetRadiusKm[spec.key] ?: 1.0
        val labels = ArrayList<MoonLabel>()
        val cx = frameMv[12]
        val cy = frameMv[13]
        val cz = frameMv[14]
        for (m in MoonOrbits.positions(spec.key, simMs.toLong())) {
            val d = m.def
            val r = 0.05f + 0.45f * sqrt((d.radiusKm / pr).toFloat())
            System.arraycopy(frameMv, 0, mv, 0, 16)
            Matrix.translateM(mv, 0, m.x, m.z, -m.y)
            Matrix.scaleM(mv, 0, r, r, r)
            bind(texNeutral, 7f, 0.07f, 1f, null)
            val c = d.color
            GLES20.glUniform3f(
                uni("uStar"),
                (((c shr 16) and 255) / 255f * 1.3f).coerceAtMost(1f),
                (((c shr 8) and 255) / 255f * 1.3f).coerceAtMost(1f),
                ((c and 255) / 255f * 1.3f).coerceAtMost(1f)
            )
            drawMesh(ms)

            vIn[0] = m.x; vIn[1] = m.z; vIn[2] = -m.y; vIn[3] = 1f
            Matrix.multiplyMV(vOut, 0, frameMv, 0, vIn, 0)
            Matrix.multiplyMV(vClip, 0, proj, 0, vOut, 0)
            if (vClip[3] > 0.01f) {
                val sx = (vClip[0] / vClip[3] * 0.5f + 0.5f) * viewW
                val sy = (1f - (vClip[1] / vClip[3] * 0.5f + 0.5f)) * viewH
                val dx = vOut[0] - cx
                val dy = vOut[1] - cy
                val hidden = vOut[2] < cz && sqrt(dx * dx + dy * dy) < 1.0f
                labels.add(MoonLabel(d.name, sx, sy, !hidden))
            }
        }
        moonLabels = labels
    }

    override fun onDrawFrame(gl: GL10?) {
"""),
("""                                renderer.yaw += (e.x - lx) * 0.35f
""", """                                renderer.yaw += (e.x - lx) * 0.35f
                                renderer.sysYaw += (e.x - lx) * 0.35f
"""),
("coerceIn(0.45f, 2.4f)", "coerceIn(renderer.zoomMin, renderer.zoomMax)"),
("""    moonPhase: Float,
    modifier: Modifier = Modifier
) {
""", """    moonPhase: Float,
    modifier: Modifier = Modifier,
    timeScale: Double = 1.0,
    onMoonTap: ((String) -> Unit)? = null
) {
"""),
("""    renderer.starColor = starColor
""", """    renderer.starColor = starColor
    renderer.timeScale = timeScale
"""),
("""    AndroidView(
        factory = { c ->
""", """    Box(modifier) {
    AndroidView(
        factory = { c ->
"""),
("""        },
        modifier = modifier
    )
}""", """        },
        modifier = Modifier.fillMaxSize()
    )
    if (onMoonTap != null) MoonChips(renderer, onMoonTap)
    }
}"""),
]

# ---------------------------------------------------------------- ObjectScreen.kt
O = [
("""    var failed by remember(target.kind) { mutableStateOf(false) }
""", """    var failed by remember(target.kind) { mutableStateOf(false) }
    var moonOpen by remember(target.kind) { mutableStateOf<String?>(null) }
    var speed by remember(target.kind) { mutableStateOf(1.0) }
    val moonNow = moonOpen
    if (moonNow != null) {
        ObjectScreen(ObjectTarget("m:" + moonNow, moonNow, moonDetailText(moonNow)), onClose = { moonOpen = null })
        return
    }
"""),
("""    val spec = BodyCatalog.specs[key] ?: BodyCatalog.star
""", """    val appCtx = androidx.compose.ui.platform.LocalContext.current
    val spec = remember(target.kind) {
        if (key == "m") moonBodySpec(appCtx, target.title) else (BodyCatalog.specs[key] ?: BodyCatalog.star)
    }
"""),
("""try { info = Api.objectInfo(target.kind) }""", """try { if (key != "m") info = Api.objectInfo(target.kind) }"""),
("""    val color = starRgb(bv)
""", """    val color = if (key == "m") moonColorRgb(target.title) else starRgb(bv)
"""),
("""BodyView(spec, color, phase, Modifier.fillMaxSize())""",
 """BodyView(spec, color, phase, Modifier.fillMaxSize(), timeScale = speed, onMoonTap = { moonOpen = it })"""),
("""                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                )
""", """                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                )
                if (MoonOrbits.moonsOf(key).isNotEmpty()) {
                    Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)) {
                        for ((lbl, v) in listOf("Live" to 1.0, "1 h/s" to 3600.0, "6 h/s" to 21600.0, "1 d/s" to 86400.0)) {
                            TextButton(onClick = { speed = v }) {
                                Text(lbl, color = if (speed == v) gold else dim)
                            }
                        }
                    }
                }
"""),
("""                if (facts != null) {
""", """                if (key == "m") MoonCardBody(target.title, cyan, ink, dim, line)
                if (MoonOrbits.moonsOf(key).isNotEmpty()) MoonList(key, cyan, ink, dim, line) { moonOpen = it }

                if (facts != null) {
"""),
]

def main():
    pv = os.path.join(BASE, "Viewer3D.kt")
    po = os.path.join(BASE, "ObjectScreen.kt")
    for p in (pv, po, os.path.join(BASE, "MoonOrbits.kt"), os.path.join(BASE, "Moons.kt"), os.path.join(BASE, "MoonInfo.kt")):
        if not os.path.exists(p):
            print("Missing file:", p, "(run from the repo root, after Expand-Archive)")
            sys.exit(1)
    sv, so = rd(pv), rd(po)
    if "moonDefs" in sv or "moonOpen" in so:
        print("Moons already patched. Nothing to do.")
        return
    sv, bv = apply("Viewer3D.kt", sv, V)
    so, bo = apply("ObjectScreen.kt", so, O)
    if bv or bo:
        for i, n, t in bv:
            print("Viewer3D.kt anchor", i, "found", n, "times:", t)
        for i, n, t in bo:
            print("ObjectScreen.kt anchor", i, "found", n, "times:", t)
        print("NOTHING WRITTEN. Send me this output.")
        sys.exit(1)
    sv = add_import(sv, "import androidx.compose.foundation.layout.Box", "import androidx.activity.ComponentActivity")
    sv = add_import(sv, "import androidx.compose.foundation.layout.fillMaxSize", "import androidx.activity.ComponentActivity")
    wr(pv, sv)
    wr(po, so)
    print("Patched Viewer3D.kt and ObjectScreen.kt")

main()
