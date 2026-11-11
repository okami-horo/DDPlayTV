"""Export public Android UI resources for the offline HTML review; no app secrets."""
from pathlib import Path
import hashlib
import json
import re
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
ANDROID = "{http://schemas.android.com/apk/res/android}"
APP = "{http://schemas.android.com/apk/res-auto}"
MODULES = ["data_component", "core_ui_component", "core_system_component", "local_component", "storage_component", "user_component", "anime_component", "player_component", "app"]
strings, arrays, inputs = {}, {}, {}
for module in MODULES:
    for file in sorted((ROOT / module / "src/main/res/values").glob("*.xml")):
        tree = ET.parse(file)
        for node in tree.getroot():
            name = node.get("name")
            if node.tag == "string":
                strings[name] = "".join(node.itertext()).replace("\\n", "\n").replace("\\'", "'")
            elif node.tag in ("string-array", "integer-array"):
                arrays[name] = ["".join(item.itertext()) for item in node]

def resolve(value):
    if value and value.startswith("@string/"):
        return strings.get(value[8:], value)
    return value

arrays = {name: [resolve(value) for value in values] for name, values in arrays.items()}

# The account picker uses the same twenty path-based vector assets as Android.
covers = []
for reference in arrays.get("cover", []):
    file = ROOT / "user_component/src/main/res/drawable" / (reference.split("/")[-1] + ".xml")
    vector = ET.parse(file).getroot()
    svg = ET.Element("svg", {"xmlns":"http://www.w3.org/2000/svg", "viewBox":f"0 0 {vector.get(ANDROID+'viewportWidth')} {vector.get(ANDROID+'viewportHeight')}", "aria-hidden":"true"})
    for node in vector:
        if node.tag != "path":
            raise ValueError(f"Unsupported cover vector node {node.tag}: {file}")
        attributes = {"d":node.get(ANDROID+"pathData"), "fill":node.get(ANDROID+"fillColor", "#000000")}
        for native_key, svg_key in [("fillAlpha", "fill-opacity"), ("strokeColor", "stroke"), ("strokeWidth", "stroke-width"), ("strokeAlpha", "stroke-opacity"), ("fillType", "fill-rule")]:
            value = node.get(ANDROID+native_key)
            if value is not None:
                attributes[svg_key] = "evenodd" if value == "evenOdd" else value
        for key in ("fill", "stroke"):
            if len(attributes.get(key, "")) == 9 and attributes[key].startswith("#"):
                color = attributes[key]
                attributes[key] = color[:1] + color[3:] + color[1:3]
        ET.SubElement(svg, "path", attributes)
    covers.append(ET.tostring(svg, encoding="unicode"))

preferences = {}
for file in sorted((ROOT / "user_component/src/main/res/xml").glob("preference_*_setting.xml")):
    groups = []
    def walk(node, group=""):
        for child in node:
            if child.tag == "PreferenceCategory":
                walk(child, resolve(child.get(ANDROID + "title")))
            else:
                record = {"type": child.tag, "group": group}
                for key in ["key", "title", "summary", "dialogMessage", "max", "defaultValue", "selectable"]:
                    value = child.get(ANDROID + key)
                    if value is not None:
                        record[key] = resolve(value)
                for key in ["min", "seekBarIncrement", "entries", "entryValues"]:
                    value = child.get(APP + key) or child.get(ANDROID + key)
                    if value is not None:
                        record[key] = arrays.get(value[7:], []) if value.startswith("@array/") else value
                groups.append(record)
    walk(ET.parse(file).getroot())
    preferences[file.stem.replace("preference_", "").replace("_setting", "")] = groups
    inputs[file.relative_to(ROOT).as_posix()] = hashlib.sha256(file.read_bytes()).hexdigest()

layouts = {}
for module in MODULES:
    for file in sorted((ROOT / module / "src/main/res/layout").glob("*.xml")):
        if not file.stem.startswith(("activity_", "fragment_", "dialog_", "layout_setting_", "layout_player_")):
            continue
        fields = []
        for node in ET.parse(file).iter():
            values = {k: resolve(node.get(ANDROID + k)) for k in ["id", "text", "hint", "textSize", "inputType", "layout_width", "layout_height", "visibility"] if node.get(ANDROID + k)}
            if values.get("text", "").startswith("@{"):
                del values["text"]
            if "text" in values or "hint" in values:
                fields.append({"type": node.tag.split(".")[-1], **values})
        layouts[file.stem] = {"source":file.relative_to(ROOT).as_posix(), "fields":fields}

licenses = []
for file in sorted((ROOT / "user_component/src/main/assets/license").glob("*.txt")):
    lines = file.read_text(encoding="utf-8-sig").splitlines()
    url = lines.pop(0)[1:] if lines and lines[0].startswith("#") else ""
    licenses.append({"name":file.stem, "url":url, "text":"\n".join(line.strip() for line in lines)})

# Reuse the existing, versioned illustrative artwork, without introducing network assets.
prototype = (HERE.parent / "index.html").read_text(encoding="utf-8")
art = re.search(r"function art\(index\)\{.*?(?=\nfunction )", prototype, re.S)
if not art:
    # The original helper accepts an optional small flag.
    art = re.search(r"function art\([^)]*\)\{.*?(?=\r?\nfunction )", prototype, re.S)
art_source = art.group(0).replace("function art(index)", "window.reviewArtwork = function(index, films)") if art else ""
data = {"strings":strings, "arrays":arrays, "preferences":preferences, "layouts":layouts, "licenses":licenses, "covers":covers, "sourceHashes":inputs}
output = "// Generated from Android resources by sync-native.py. Do not edit by hand.\nwindow.NativeUI = " + json.dumps(data, ensure_ascii=False, separators=(",", ":")) + ";\n"
output += art_source + ";\n"
(HERE / "native-data.js").write_text(output, encoding="utf-8")
print(f"Exported {len(strings)} strings, {sum(map(len, preferences.values()))} preferences, {len(layouts)} layouts, {len(licenses)} complete licenses")
