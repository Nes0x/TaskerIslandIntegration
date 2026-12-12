"""Dopasowuje projekt do Essentials: katalog wersji, wrapper Gradle, compileSdk, wtyczki."""
import pathlib, re, shutil, sys, tomllib

P = pathlib.Path(__file__).resolve().parents[1]
E = P.parent / "essentials"
toml_path = E / "gradle" / "libs.versions.toml"
text = toml_path.read_text(encoding="utf-8")
data = tomllib.loads(text)
versions = data.get("versions", {})
plugins = data.get("plugins", {})

def norm(s): return s.replace("_", ".").replace("-", ".")

def parse(entry):
    """-> (id, 'version.ref = "x"' | 'version = "x"' | None, resolved_version | None)"""
    if isinstance(entry, str):
        pid, _, v = entry.partition(":")
        return pid, (f'version = "{v}"' if v else None), (v or None)
    pid = entry.get("id")
    v = entry.get("version")
    if isinstance(v, dict) and "ref" in v:
        return pid, f'version.ref = "{v["ref"]}"', versions.get(v["ref"])
    if isinstance(v, str):
        return pid, f'version = "{v}"', v
    if "version.ref" in entry:
        return pid, f'version.ref = "{entry["version.ref"]}"', versions.get(entry["version.ref"])
    return pid, None, None

by_id = {}
for alias, entry in plugins.items():
    pid, vs, rv = parse(entry)
    if pid and pid not in by_id:
        by_id[pid] = (vs, rv)

def ver_for(pid):
    if pid in by_id and by_id[pid][0]:
        return by_id[pid]
    prefix = "com.android." if pid.startswith("com.android.") else "org.jetbrains.kotlin."
    for k, v in by_id.items():
        if k.startswith(prefix) and v[0]:
            return v
    return None

need = {
    "android-application": "com.android.application",
    "android-library": "com.android.library",
    "kotlin-android": "org.jetbrains.kotlin.android",
    "kotlin-compose": "org.jetbrains.kotlin.plugin.compose",
}
have = {norm(k) for k in plugins}
add = []
for alias, pid in need.items():
    if norm(alias) in have:
        continue
    v = ver_for(pid)
    if v is None:
        print(f"Missing version / Brak wersji dla {pid}, skipping alias / pomijam alias {alias}")
        continue
    add.append(f'{alias} = {{ id = "{pid}", {v[0]} }}')
if add:
    block = "\n".join(add) + "\n"
    if re.search(r"^\[plugins\]\s*$", text, re.M):
        text = re.sub(r"^(\[plugins\]\s*)$", lambda m: m.group(1) + "\n" + block, text, count=1, flags=re.M)
    else:
        text += "\n[plugins]\n" + block
(P / "gradle").mkdir(exist_ok=True)
(P / "gradle" / "libs.versions.toml").write_text(text, encoding="utf-8")
print("Added aliases / Dodane aliasy:", add)

agp = (ver_for("com.android.application") or (None, None))[1]
print("AGP:", agp)

# wrapper Gradle z Essentials (ta sama wersja Gradle co w projekcie SDK)
for f in ("gradlew", "gradlew.bat"):
    if (E / f).exists():
        shutil.copy(E / f, P / f)
if (E / "gradle" / "wrapper").exists():
    shutil.copytree(E / "gradle" / "wrapper", P / "gradle" / "wrapper", dirs_exist_ok=True)
(P / "gradlew").chmod(0o755)

# compileSdk (z częścią minor) i minSdk nie mniejsze niż w SDK
sdk_build = E / "island-sdk" / "build.gradle.kts"
sdk_txt = sdk_build.read_text() if sdk_build.exists() else ""
app = P / "app" / "build.gradle.kts"
a = app.read_text()
m = re.search(r"compileSdk\s*=\s*(\d+)", sdk_txt)
if m:
    n = int(m.group(1))
    cur = int(re.search(r"compileSdk\s*=\s*(\d+)", a).group(1))
    a = re.sub(r"compileSdk\s*=\s*\d+", f"compileSdk = {max(n, cur)}", a, count=1)
    mm = re.search(r"compileSdkMinor\s*=\s*(\d+)", sdk_txt)
    if mm and "compileSdkMinor" not in a:
        a = re.sub(r"(compileSdk\s*=\s*\d+\n)", lambda x: x.group(1) + f"    compileSdkMinor = {mm.group(1)}\n", a, count=1)
    print("compileSdk:", max(n, cur), "minor:", mm.group(1) if mm else None)
m = re.search(r"minSdk\s*=\s*(\d+)", sdk_txt)
if m:
    cur = int(re.search(r"minSdk\s*=\s*(\d+)", a).group(1))
    a = re.sub(r"minSdk\s*=\s*\d+", f"minSdk = {max(int(m.group(1)), cur)}", a, count=1)
    print("minSdk:", max(int(m.group(1)), cur))

# Compose BOM i activity-compose z Essentials: muszą być identyczne jak w modułach SDK, inaczej crash (NoSuchMethodError)
bom = versions.get("composeBom")
if bom:
    a = re.sub(r"compose-bom:[0-9.]+", f"compose-bom:{bom}", a)
    print("Compose BOM:", bom)
act = versions.get("activityCompose")
if act:
    a = re.sub(r"activity-compose:[0-9.]+", f"activity-compose:{act}", a)
    print("activity-compose:", act)

# AGP 9+: Kotlin jest wbudowany
if agp and agp.split(".")[0].isdigit() and int(agp.split(".")[0]) >= 9:
    a = a.replace("    alias(libs.plugins.kotlin.android)\n", "")
    root = P / "build.gradle.kts"
    root.write_text(root.read_text().replace("    alias(libs.plugins.kotlin.android) apply false\n", ""))
    print("AGP 9 removed kotlin-android / Usunięto wtyczkę kotlin-android")
app.write_text(a)

# moduł island-sdk-compose może nazywać się inaczej
if not (E / "island-sdk-compose").exists():
    print("Missing island-sdk-compose / Brak folderu island-sdk-compose. Foldery:", sorted(x.name for x in E.iterdir() if x.is_dir()))
