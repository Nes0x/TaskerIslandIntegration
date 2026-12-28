"""Check the Tasker contract without an Android SDK."""
from pathlib import Path
import json
import os
import re
import sys
import tomllib
import xml.etree.ElementTree as ET

from island_kit_revision import read_revision

root = Path(__file__).resolve().parents[1]
main = root / "app/src/main"
manifest = ET.parse(main / "AndroidManifest.xml")
android = "{http://schemas.android.com/apk/res/android}"
package = "pl.nes0x.taskerislandintergration"
namespace = "pl.nes0x.taskerislandintegration"
sources = main / "java" / namespace.replace(".", "/")
components = (main / "java" / package.replace(".", "/") / "Components.kt").read_text()
events = (sources / "tasker/TaskerEvents.kt").read_text()
gradle = (root / "app/build.gradle.kts").read_text()
if f'namespace = "{namespace}"' not in gradle:
    sys.exit("Unexpected Kotlin namespace")
if f'applicationId = "{package}"' not in gradle or f'const val ACTION = "{namespace}.TAPPED"' not in events:
    sys.exit("Tasker package or callback changed")
receiver = manifest.find(f"./application/receiver[@{android}name='{package}.SendReceiver']")
if receiver is None or receiver.get(android + "exported") != "true" or {
    node.get(android + "name") for node in receiver.findall("intent-filter/action")
} != {namespace + ".SEND"}:
    sys.exit("Expected only the corrected SEND action on the published receiver")
provider = manifest.find(f"./application/service[@{android}name='{package}.TaskerIslandIntegrationService']")
if provider is None or provider.get(android + "exported") != "true" or provider.find(
    f"intent-filter/action[@{android}name='com.sameerasw.island.PROVIDER']"
) is None:
    sys.exit("Missing exported Essentials provider")
for filename in ("README.md", "README.pl.md", "DOCS.md"):
    doc = (root / filename).read_text()
    for example in re.findall(r"^json:(.+)$", doc, re.M):
        json.loads(example)
pin = read_revision()
workflow = (root / ".github/workflows/android-release.yml").read_text()
if "repository: Nes0x/nesland-island-kit" not in workflow or "ref: ${{ steps.kit-pin.outputs.revision }}" not in workflow:
    sys.exit("Release CI must check out the configured Island Kit revision")

licenses = main / "assets/licenses"
notices = (licenses / "THIRD_PARTY_NOTICES.md").read_text()
versions = tomllib.loads((root / "gradle/libs.versions.toml").read_text())["versions"]
if f"TaskerPluginLibrary {versions['taskerPlugin']} |" not in notices:
    sys.exit("Review third-party notices for the current TaskerPluginLibrary")
if (licenses / "GPL-3.0.txt").read_text() != (root / "LICENSE").read_text():
    sys.exit("Packaged GPL text differs from LICENSE")
reference = (root / "DOCS.md").read_text()
for identifier in (package + ".SendReceiver", namespace + ".SEND", namespace + ".TAPPED"):
    if f"`{identifier}`" not in reference:
        sys.exit(f"Missing current Tasker identifier {identifier} in DOCS.md")
for legacy_action in (package + ".SEND", package + ".TAPPED"):
    if f"`{legacy_action}`" in reference:
        sys.exit(f"Obsolete Tasker action {legacy_action} in DOCS.md")

for doc in [*root.glob("*.md"), *root.glob("docs/*.md"), *licenses.glob("*.md")]:
    for target in re.findall(r"\]\(([^)#]+)", doc.read_text()):
        if "://" not in target and not (doc.parent / target).is_file():
            sys.exit(f"Missing link in {doc.name}: {target}")

resource_strings = {}
for folder in ("values", "values-pl"):
    strings = ET.parse(main / f"res/{folder}/strings.xml").getroot()
    resource_strings[folder] = {node.get("name"): node.text or "" for node in strings}
    keys = set(resource_strings[folder])
    if folder == "values":
        default_keys = keys
    elif keys != default_keys:
        sys.exit("English and Polish resources differ")
kit = Path(os.environ.get("ISLAND_KIT_DIR", root.parent / "nesland-island-kit"))
if not kit.exists() and "--app-only" in sys.argv:
    print("Application metadata checked. Shared contracts require the pinned Kit job.")
    sys.exit(0)
ui = kit / "island-cards-ui/src/main"
for folder, strings in resource_strings.items():
    for path in (ui / "res" / folder).glob("*.xml"):
        strings.update({node.get("name"): node.text or "" for node in ET.parse(path).getroot().findall("string")})
default_keys = resource_strings["values"].keys() & resource_strings["values-pl"].keys()
catalog = (ui / "java/pl/nes0x/taskerislandintegration/builder/BuilderTemplates.kt").read_text()
template_refs = re.findall(
    r"BuilderTemplate\(\s*R\.string\.\w+,\s*R\.string\.\w+,\s*R\.drawable\.\w+,\s*R\.string\.(\w+)\s*,?\s*\)",
    catalog,
)
if not template_refs:
    sys.exit("No builder templates")
for folder, strings in resource_strings.items():
    for template_ref in template_refs:
        template = strings[template_ref].replace(r'\"', '"')
        if not isinstance(json.loads(template), dict):
            sys.exit(f"Invalid builder template: {folder}/{template_ref}")
print(f"Tasker contract, Island Kit revision, resources and {len(template_refs)} template variants OK")

plugin = kit / "island-tasker-plugin/src/main/java/pl/nes0x/taskerislandintegration/tasker"
blocks = (plugin / "PluginBlocks.kt").read_text()
routes = {
    "COMMAND": "com.twofortyfouram.locale.intent.action.EDIT_SETTING",
    "QUERY": "com.twofortyfouram.locale.intent.action.EDIT_SETTING",
    "STATE": "com.twofortyfouram.locale.intent.action.EDIT_CONDITION",
    "EVENT": "net.dinglisch.android.tasker.ACTION_EDIT_EVENT",
}
declared = re.findall(r'    (\w+)\(TaskerBlockType\.(\w+), "\w+", R.string.(\w+)\)', blocks)
expected = {
    "IslandAction": "COMMAND", "Json": "COMMAND", "IslandQuery": "QUERY", "AnyEvent": "EVENT",
    "InstalledState": "STATE", "ConnectedState": "STATE", "ForkState": "STATE", "ActiveState": "STATE",
}
if {name: kind for name, kind, _ in declared} != expected:
    sys.exit("Unexpected Tasker plugin blocks")
activities = {node.get(android + "name") for node in manifest.findall("./application/activity")}
if activities != {package + "." + name for name in ["MainActivity", "HostLaunchActivity", *("Edit" + n for n in expected)]}:
    sys.exit("Unexpected activity names")
settings = provider.find(f"meta-data[@{android}name='com.sameerasw.island.provider.settings']")
if settings is None or settings.get(android + "value") != package + ".MainActivity":
    sys.exit("Essentials settings component changed")
receiver = manifest.find(f"./application/receiver[@{android}name='{package}.PluginReceiver']")
if receiver is None or receiver.get(android + "exported") != "true" or {
    node.get(android + "name") for node in receiver.findall("intent-filter/action")
} != {"com.twofortyfouram.locale.intent.action." + name for name in ("FIRE_SETTING", "QUERY_CONDITION")}:
    sys.exit("Tasker receiver contract changed")
for name, kind, label in declared:
    node = manifest.find(f"./application/activity[@{android}name='{package}.Edit{name}']")
    if (node is None or node.get(android + "exported") != "true"
            or node.get(android + "label") != "@string/" + label or label not in default_keys
            or (name == "ForkState" and node.find("./intent-filter") is not None)
            or (name != "ForkState" and node.find(f"./intent-filter/action[@{android}name='{routes[kind]}']") is None)
            or f"class Edit{name} : PluginEditor(TaskerBlock.{name})" not in components):
        sys.exit(f"Invalid editor for {name}")
print(f"Verified {len(declared)} Tasker editor routes and bilingual labels")
