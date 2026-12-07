# 1) Map: stop the daytime tint from wiping out the stars. 2) Moons: per-moon procedural surfaces.
import os, sys
BASE = os.path.join("android", "app", "src", "main", "java", "ke", "eyesky", "app")
def rd(p):
    with open(p, encoding="utf-8") as f: return f.read()
def wr(p, s):
    with open(p, "w", encoding="utf-8") as f: f.write(s)

GLSL = '''float cell(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    float d = 2.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
                vec3 g = vec3(float(x), float(y), float(z));
                vec3 q = i + g;
                vec3 o = vec3(hash(q), hash(q + 7.31), hash(q + 13.17));
                d = min(d, length(g + o - f));
            }
        }
    }
    return d;
}

vec3 moonSurface(vec3 p, float style, vec3 base) {
    float n1 = noise(p * 4.0);
    float n2 = noise(p * 11.0);
    float n3 = noise(p * 29.0);
    float fb = 0.55 * n1 + 0.3 * n2 + 0.15 * n3;
    float d1 = cell(p * 5.0);
    float d2 = cell(p * 13.0);
    float cr1 = 1.0 - smoothstep(0.0, 0.30, d1);
    float rim1 = smoothstep(0.30, 0.36, d1) * (1.0 - smoothstep(0.36, 0.46, d1));
    float cr2 = 1.0 - smoothstep(0.0, 0.26, d2);
    float rim2 = smoothstep(0.26, 0.31, d2) * (1.0 - smoothstep(0.31, 0.40, d2));
    vec3 c = base * (0.62 + 0.55 * fb);
    if (style < 1.5) {
        c *= 1.0 - 0.32 * cr1 - 0.22 * cr2;
        c += base * (0.16 * rim1 + 0.12 * rim2);
    } else if (style < 2.5) {
        float sp = smoothstep(0.66, 0.74, noise(p * 7.0));
        float rd = smoothstep(0.55, 0.7, noise(p * 3.0 + 5.0));
        c = mix(base * 0.95, vec3(0.95, 0.9, 0.75), 0.35 * n2);
        c = mix(c, vec3(0.85, 0.42, 0.12), 0.45 * rd);
        c = mix(c, vec3(0.12, 0.07, 0.05), sp * 0.85);
    } else if (style < 3.5) {
        float ln = 1.0 - smoothstep(0.0, 0.035, abs(noise(p * 6.0) - 0.5));
        float ln2 = 1.0 - smoothstep(0.0, 0.03, abs(noise(p * 11.0 + 3.0) - 0.5));
        c = base * (0.85 + 0.2 * fb);
        c = mix(c, vec3(0.55, 0.32, 0.2), max(ln, ln2 * 0.8) * 0.7);
        c *= 1.0 - 0.15 * cr2;
    } else if (style < 4.5) {
        float dk = smoothstep(0.45, 0.6, noise(p * 2.5 + 1.0));
        c = mix(base * 0.95, base * 0.5, dk * 0.8) * (0.8 + 0.4 * fb);
        c *= 1.0 - 0.2 * cr2;
        c += vec3(0.25) * rim1;
    } else if (style < 5.5) {
        c = base * (0.55 + 0.4 * fb);
        c *= 1.0 - 0.3 * cr1 - 0.25 * cr2;
        c = mix(c, vec3(0.85, 0.85, 0.88), rim1 * 0.35 + rim2 * 0.3);
    } else if (style < 6.5) {
        float band = 0.5 + 0.5 * sin(p.y * 7.0 + 2.5 * n1);
        c = base * (0.82 + 0.1 * band + 0.08 * n2);
    } else if (style < 7.5) {
        float s = p.x + 0.35 * (n1 - 0.5) + 0.15 * (n2 - 0.5);
        float lt = smoothstep(-0.15, 0.15, s);
        c = mix(vec3(0.07, 0.05, 0.04), vec3(0.88, 0.88, 0.9), lt) * (0.8 + 0.3 * fb);
        c *= 1.0 - 0.2 * cr2;
    } else if (style < 8.5) {
        c = vec3(0.93, 0.95, 0.98) * (0.85 + 0.15 * fb);
        c *= 1.0 - 0.1 * cr2;
        float tiger = (1.0 - smoothstep(0.0, 0.035, abs(noise(vec3(p.x * 9.0, p.y * 2.0, p.z * 9.0)) - 0.5))) * smoothstep(-0.55, -0.85, p.y);
        c = mix(c, vec3(0.45, 0.7, 0.85), tiger * 0.8);
    } else if (style < 9.5) {
        float cant = smoothstep(0.2, 0.5, d2);
        c = vec3(0.9, 0.82, 0.8) * (0.8 + 0.25 * fb);
        c = mix(c * 0.78, c, cant);
        c = mix(c, vec3(0.95, 0.72, 0.68), smoothstep(-0.1, -0.6, p.y) * 0.6);
    } else {
        float hd = length(normalize(p) - normalize(vec3(0.9, 0.15, 0.4)));
        float bowl = 1.0 - smoothstep(0.3, 0.38, hd);
        float rimh = smoothstep(0.32, 0.38, hd) * (1.0 - smoothstep(0.38, 0.46, hd));
        c = base * (0.75 + 0.3 * fb);
        c *= 1.0 - 0.3 * cr1 - 0.2 * cr2;
        c *= 1.0 - 0.3 * bowl;
        c += base * 0.25 * rimh;
    }
    return c;
}

'''

def main():
    pv = os.path.join(BASE, "Viewer3D.kt"); ps = os.path.join(BASE, "Sky.kt")
    for p in (pv, ps, os.path.join(BASE, "Moons.kt")):
        if not os.path.exists(p):
            print("Missing", p, "(run from repo root)"); sys.exit(1)
    v = rd(pv); s = rd(ps)
    if "moonSurface" in v:
        print("Already patched."); return
    errs = []
    # --- Sky.kt
    a = "drawRect(Color(0xFF2F6FB8).copy(alpha = 0.88f * day))"
    b = "if (day > 0f && m > 6f - 6.5f * day) { vis[i] = false; continue }"
    if s.count(a) != 1: errs.append("Sky.kt tint line")
    if s.count(b) != 1: errs.append("Sky.kt star-hide line")
    # --- Viewer3D.kt
    i0 = v.find("        float n1 = noise(vPos * 5.0);\n")
    endm = "col = uStar * g * (uAmbient + (1.0 - uAmbient) * lit);\n"
    i1 = v.find(endm)
    anc = "void main() {\n    vec3 N = normalize(vN);\n"
    c1 = "bind(texNeutral, 7f, 0.07f, 1f, null)"
    c2 = "        bind(texBody, spec.kind, ambient, 1f, atm)\n"
    if i0 < 0 or i1 < i0: errs.append("shader kind-7 block")
    if v.count(anc) != 1: errs.append("shader main anchor")
    if v.count(c1) != 1: errs.append("moon bind")
    if v.count(c2) != 1: errs.append("body bind")
    if errs:
        print("Anchors missing:", errs, "- NOTHING WRITTEN. Send me this output."); sys.exit(1)
    s = s.replace(a, "drawRect(Color(0xFF2F6FB8).copy(alpha = 0.38f * day))")
    s = s.replace(b, "if (day > 0f && m > 6.5f - 2f * day) { vis[i] = false; continue }")
    v = v[:i0] + "        col = moonSurface(vPos, uBright, uStar) * (uAmbient + (1.0 - uAmbient) * lit);\n" + v[i1 + len(endm):]
    v = v.replace(anc, GLSL + anc)
    v = v.replace(c1, "bind(texNeutral, 7f, 0.07f, moonStyleId(d.name), null)")
    v = v.replace(c2, "        bind(texBody, spec.kind, ambient, if (spec.kind == 7f) moonStyleId(spec.key.substringAfter(\":\")) else 1f, atm)\n")
    wr(pv, v); wr(ps, s)
    print("Patched Sky.kt and Viewer3D.kt")
main()
