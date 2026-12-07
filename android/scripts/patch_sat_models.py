import sys, os, re
V = "android/app/src/main/java/ke/eyesky/app/Viewer3D.kt"
O = "android/app/src/main/java/ke/eyesky/app/ObjectScreen.kt"
L = "android/app/src/main/assets/licenses.txt"
if not os.path.exists(V):
    sys.exit("Run this from the repo root (F:\\devops\\Eye-in-the-Sky).")
t = open(V, encoding="utf-8").read()
if "EymModel" in t:
    print("Viewer3D.kt already patched")
else:
    pairs = [
 ("attribute vec2 aUV;\nvarying vec2 vUV;\n",
  "attribute vec2 aUV;\nattribute vec3 aColor;\nvarying vec3 vCol;\nvarying vec2 vUV;\n"),
 ("    vUV = aUV;\n    vPos = aPos;\n    vN = uNM * aNormal;",
  "    vUV = aUV;\n    vCol = aColor;\n    vPos = aPos;\n    vN = uNM * aNormal;"),
 ("varying vec2 vUV;\nvarying vec3 vN;\nvarying vec3 vView;\nvarying vec3 vPos;\n\nfloat hash(vec3 p) {",
  "varying vec2 vUV;\nvarying vec3 vCol;\nvarying vec3 vN;\nvarying vec3 vView;\nvarying vec3 vPos;\n\nfloat hash(vec3 p) {"),
 ("    if (uKind > 7.5) {\n        vec3 L = normalize(uLight);\n        float lit = smoothstep(-0.04, 0.22, dot(N, L));\n        float g = dot(t.rgb",
  """    if (uKind > 8.5) {
        // real satellite model: per-vertex colour, lit from both sides (thin panels), metallic glint
        vec3 Nn = dot(N, V) < 0.0 ? -N : N;
        vec3 L = normalize(uLight);
        float diff = max(dot(Nn, L), 0.0);
        vec3 H = normalize(L + V);
        float spec = pow(max(dot(Nn, H), 0.0), 36.0) * 0.45;
        vec3 earthshine = vec3(0.10, 0.17, 0.34) * (0.5 - 0.5 * Nn.y + 0.25);
        col = vCol * (0.16 + 1.0 * diff) + earthshine * vCol * 0.9 + vec3(spec) * step(0.001, diff) * (0.4 + vCol);
    } else if (uKind > 7.5) {
        vec3 L = normalize(uLight);
        float lit = smoothstep(-0.04, 0.22, dot(N, L));
        float g = dot(t.rgb"""),
 ("    private var cylMesh: Mesh? = null\n",
  "    private var cylMesh: Mesh? = null\n    private var model: EymModel? = null\n"
  "    private val modelName: String? = when {\n        spec.key == \"iss\" -> \"iss\"\n        spec.key.startsWith(\"sat:\") -> spec.key.substringAfter(\":\")\n        else -> null\n    }\n"),
 ("            texEarth = loadTexture(\"earth.jpg\")\n        }\n",
  "            texEarth = loadTexture(\"earth.jpg\")\n            model = modelName?.let { EymModel.load(ctx, it) }\n        }\n"),
 ("        val box = boxMesh ?: return\n        val cyl = cylMesh ?: return\n        for (p in parts) {",
  """        val mdl = model
        if (mdl != null) {
            val s = extent * 0.88f
            System.arraycopy(base, 0, mv, 0, 16)
            Matrix.scaleM(mv, 0, s, s, s)
            bind(texNeutral, 9f, 0.1f, 1f, null)
            val aP = GLES20.glGetAttribLocation(prog, "aPos")
            val aN = GLES20.glGetAttribLocation(prog, "aNormal")
            val aC = GLES20.glGetAttribLocation(prog, "aColor")
            val aT = GLES20.glGetAttribLocation(prog, "aUV")
            if (aT >= 0) GLES20.glDisableVertexAttribArray(aT)
            for (ch in mdl.chunks) {
                ch.verts.position(0)
                GLES20.glVertexAttribPointer(aP, 3, GLES20.GL_FLOAT, false, EymModel.STRIDE_BYTES, ch.verts)
                GLES20.glEnableVertexAttribArray(aP)
                ch.verts.position(3)
                GLES20.glVertexAttribPointer(aN, 3, GLES20.GL_FLOAT, false, EymModel.STRIDE_BYTES, ch.verts)
                GLES20.glEnableVertexAttribArray(aN)
                if (aC >= 0) {
                    ch.verts.position(6)
                    GLES20.glVertexAttribPointer(aC, 3, GLES20.GL_FLOAT, false, EymModel.STRIDE_BYTES, ch.verts)
                    GLES20.glEnableVertexAttribArray(aC)
                }
                ch.indices.position(0)
                GLES20.glDrawElements(GLES20.GL_TRIANGLES, ch.indexCount, GLES20.GL_UNSIGNED_SHORT, ch.indices)
            }
            if (aC >= 0) GLES20.glDisableVertexAttribArray(aC)
            return
        }
        val box = boxMesh ?: return
        val cyl = cylMesh ?: return
        for (p in parts) {"""),
    ]
    for a, b in pairs:
        if t.count(a) != 1:
            sys.exit("Anchor not found (nothing written):\n" + a[:120])
        t = t.replace(a, b)
    open(V, "w", encoding="utf-8").write(t)
    print("Patched Viewer3D.kt")

if os.path.exists(O):
    o = open(O, encoding="utf-8").read()
    a = 'if (key == "m") moonBodySpec(appCtx, target.title) else (BodyCatalog.specs[key] ?: BodyCatalog.star)'
    b = 'if (key == "m") moonBodySpec(appCtx, target.title) else if (key == "sat") satBodySpec(target.title) else (BodyCatalog.specs[key] ?: BodyCatalog.star)'
    if "satBodySpec" in o: print("ObjectScreen.kt already patched")
    elif o.count(a) == 1:
        open(O, "w", encoding="utf-8").write(o.replace(a, b)); print("Patched ObjectScreen.kt")
    else: print("NOTE: ObjectScreen.kt spec line not found; the ISS gets its model, other satellites keep the simple shape.")

if os.path.exists(L):
    s = open(L, encoding="utf-8").read()
    if "NASA 3D Resources" not in s:
        open(L, "a", encoding="utf-8").write("\n\nSatellite 3D models: NASA 3D Resources (https://science.nasa.gov/3d-resources/), free to use under NASA's media usage guidelines.\nModels used: International Space Station (ISS) (B), Hubble Space Telescope (A), CubeSat - 1 RU Generic, Terra, Tracking and Data Relay Satellites (TDRS) (A), Geostationary Operational Environmental Satellites. Converted to a compact mesh for EyeSky. Credit: NASA.\n")
        print("Added NASA credit to licenses.txt")
