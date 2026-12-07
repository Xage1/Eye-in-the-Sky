import os, sys
p = os.path.join("android","app","src","main","java","ke","eyesky","app","Weather.kt")
s = open(p, encoding="utf-8").read()
old = "        JSONObject(text)\n"
new = "        val root = JSONObject(text)\n        root.optJSONObject(\"visibility\") ?: root\n"
if "root.optJSONObject" in s:
    print("Already patched."); sys.exit(0)
if s.count(old) != 1:
    print("Anchor not found, nothing written."); sys.exit(1)
open(p, "w", encoding="utf-8").write(s.replace(old, new))
print("Patched Weather.kt")
