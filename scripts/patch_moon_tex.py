# Real-texture moon shading: tints grey maps, adds fine procedural detail; calms the generated craters.
import os, sys
p = os.path.join("android","app","src","main","java","ke","eyesky","app","Viewer3D.kt")
if not os.path.exists(p):
    print("Run from the repo root (F:\\devops\\Eye-in-the-Sky)."); sys.exit(1)
s = open(p, encoding="utf-8").read()
if "uKind > 7.5" in s:
    print("Already patched."); sys.exit(0)
K8 = '''    if (uKind > 7.5) {
        vec3 L = normalize(uLight);
        float lit = smoothstep(-0.04, 0.22, dot(N, L));
        float g = dot(t.rgb, vec3(0.3333));
        float chroma = length(t.rgb - vec3(g));
        vec3 tc = mix(uStar * g * 1.15, t.rgb, smoothstep(0.02, 0.08, chroma));
        float dn = noise(vPos * 45.0) * 0.5 + noise(vPos * 110.0) * 0.3 + noise(vPos * 260.0) * 0.2;
        float dc = cell(vPos * 38.0);
        float crat = 1.0 - smoothstep(0.0, 0.28, dc);
        float detail = (dn - 0.5) * 0.34 - 0.10 * crat;
        col = tc * (1.0 + detail) * (uAmbient + (1.0 - uAmbient) * lit);
    } else if (uKind > 6.5) {
'''
edits = [
 ("    if (uKind > 6.5) {\n", K8),
 ("c += base * (0.16 * rim1 + 0.12 * rim2);", "c += base * (0.05 * rim1 + 0.04 * rim2);"),
 ("rim1 * 0.35 + rim2 * 0.3", "rim1 * 0.18 + rim2 * 0.15"),
 ("c += vec3(0.25) * rim1;", "c += vec3(0.1) * rim1;"),
]
bad = [e[0][:40] for e in edits if s.count(e[0]) != 1]
if bad:
    print("Anchors missing:", bad, "- NOTHING WRITTEN. Send me this."); sys.exit(1)
for a, b in edits:
    s = s.replace(a, b)
open(p, "w", encoding="utf-8").write(s)
print("Patched Viewer3D.kt")
