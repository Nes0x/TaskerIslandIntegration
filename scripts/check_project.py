"""Check the Tasker contract without an Android SDK."""
from pathlib import Path
import json
import re
import sys
import tomllib
import xml.etree.ElementTree as ET

from sdk_revision import read_revision

root = Path(__file__).resolve().parents[1]
main = root / "app/src/main"
manifest = ET.parse(main / "AndroidManifest.xml")
android = "{http://schemas.android.com/apk/res/android}"
package = "pl.nes0x.taskerislandintergration"
sources = main / "java" / package.replace(".", "/")
events = (sources / "tasker/TaskerEvents.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
if f'applicationId = "{package}"' not in gradle or f'const val ACTION = "{package}.TAPPED"' not in events:
    sys.exit("Tasker package or callback changed")
for kind, name, action in [
    ("receiver", ".SendReceiver", package + ".SEND"),
    ("service", ".TaskerIslandIntegrationService", "com.sameerasw.island.PROVIDER"),
]:
    node = manifest.find(f"./application/{kind}[@{android}name='{name}']")
    if node is None or node.get(android + "exported") != "true" or node.find(
        f"./intent-filter/action[@{android}name='{action}']"
    ) is None:
        sys.exit(f"Missing exported {name} with action {action}")
for filename in ("README.md", "README.pl.md", "DOCS.md", "DOCS.pl.md"):
    doc = (root / filename).read_text()
    for example in re.findall(r"^json:(.+)$", doc, re.M):
        json.loads(example)
    for suffix in ("SEND", "SendReceiver", "TAPPED"):
        if package + "." + suffix not in doc:
            sys.exit(f"Missing {suffix} in {filename}")
pin = read_revision()
workflow = (root / ".github/workflows/android-release.yml").read_text()
if "ref: ${{ steps.sdk-pin.outputs.revision }}" not in workflow:
    sys.exit("Release CI must check out the configured Essentials SDK")

licenses = main / "assets/licenses"
notices = (licenses / "THIRD_PARTY_NOTICES.md").read_text()
if f"essentials/tree/{pin}" not in notices:
    sys.exit("Update the Essentials SDK link in third-party notices")
versions = tomllib.loads((root / "gradle/libs.versions.toml").read_text())["versions"]
if f"TaskerPluginLibrary {versions['taskerPlugin']} |" not in notices:
    sys.exit("Review third-party notices for the current TaskerPluginLibrary")
if (licenses / "GPL-3.0.txt").read_text() != (root / "LICENSE").read_text():
    sys.exit("Packaged GPL text differs from LICENSE")
for filename in ("DOCS.md", "DOCS.pl.md"):
    reference = (root / filename).read_text()
    if any(f"essentials/{route}/{pin}/" not in reference for route in ("blob", "tree")):
        sys.exit(f"Update the Essentials SDK links in {filename}")


def reference_fields(name):
    rows = (root / name).read_text().splitlines()
    return {field for row in rows if row.startswith("| `")
            for field in re.findall(r"`([a-z_0-9%]+)`", row.split("|")[1])}


difference = reference_fields("DOCS.md") ^ reference_fields("DOCS.pl.md")
if difference:
    sys.exit(f"Reference tables differ between languages: {sorted(difference)}")
for doc in [*root.glob("*.md"), *root.glob("docs/*.md"), *licenses.glob("*.md")]:
    for target in re.findall(r"\]\(([^)#]+)", doc.read_text()):
        if "://" not in target and not (doc.parent / target).is_file():
            sys.exit(f"Missing link in {doc.name}: {target}")

for folder in ("values", "values-pl"):
    strings = ET.parse(main / f"res/{folder}/strings.xml").getroot()
    keys = {node.get("name") for node in strings}
    if folder == "values":
        default_keys = keys
    elif keys != default_keys:
        sys.exit("English and Polish resources differ")
schema = (sources / "builder/BuilderSchema.kt").read_text()
templates = re.findall(r'"""(.*?)"""', schema, re.S)
if not templates:
    sys.exit("No builder templates")
for template in templates:
    if not isinstance(json.loads(template), dict):
        sys.exit("Invalid builder template")
print(f"Tasker contract, SDK revision, resources and {len(templates)} template variants OK")

plugin = sources / "tasker"
blocks = (plugin / "PluginBlocks.kt").read_text()
routes = {
    "CREATE": "com.twofortyfouram.locale.intent.action.EDIT_SETTING",
    "COMMAND": "com.twofortyfouram.locale.intent.action.EDIT_SETTING",
    "QUERY": "com.twofortyfouram.locale.intent.action.EDIT_SETTING",
    "STATE": "com.twofortyfouram.locale.intent.action.EDIT_CONDITION",
    "EVENT": "net.dinglisch.android.tasker.ACTION_EDIT_EVENT",
}
declared = re.findall(r'    (\w+)\(TaskerBlockType\.(\w+), "\w+", R.string.(\w+)\)', blocks)
if not declared:
    sys.exit("Missing Tasker plugin blocks")
for name, kind, label in declared:
    node = manifest.find(f"./application/activity[@{android}name='.Edit{name}']")
    if (node is None or node.get(android + "exported") != "true"
            or node.get(android + "label") != "@string/" + label or label not in default_keys
            or node.find(f"./intent-filter/action[@{android}name='{routes[kind]}']") is None
            or f"class Edit{name} : PluginEditor(TaskerBlock.{name})" not in blocks):
        sys.exit(f"Invalid editor for {name}")
print(f"Verified {len(declared)} Tasker editor routes and bilingual labels")
