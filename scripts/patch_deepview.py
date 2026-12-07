import os, sys
BASE = "android/app/src/main/java/ke/eyesky/app/"
if not os.path.exists(BASE + "Sky.kt"):
    sys.exit("Run this from the repo root (F:\\devops\\Eye-in-the-Sky).")
def edit(name, pairs, marker):
    t = open(BASE + name, encoding="utf-8").read()
    if marker in t:
        print(name, "already patched"); return
    for a, b in pairs:
        if t.count(a) != 1:
            sys.exit("Anchor not found in " + name + " (nothing written):\n" + a[:140])
        t = t.replace(a, b)
    open(BASE + name, "w", encoding="utf-8").write(t)
    print("Patched", name)
edit("Sky.kt", [('"star", "iss", "sat")', '"star", "iss", "sat", "dso")')], '"sat", "dso")')
edit("ObjectScreen.kt", [
 ("BodyView(spec, color, phase, Modifier.fillMaxSize(), timeScale = speed, onMoonTap = { moonOpen = it }, showOuter = showOuter)",
  'if (key == "dso") DeepView(target.kind.substringAfter(":"), Modifier.fillMaxSize()) else BodyView(spec, color, phase, Modifier.fillMaxSize(), timeScale = speed, onMoonTap = { moonOpen = it }, showOuter = showOuter)'),
 ('if (key != "m" && key != "gal") info', 'if (key != "m" && key != "gal" && key != "dso") info'),
 ('(if (key == "gal") galleryFacts(target.title) else null)', '(if (key == "gal") galleryFacts(target.title) else if (key == "dso") deepFacts(appCtx, target.kind.substringAfter(":")) else null)'),
], "DeepView(")
