#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
exec python3 - <<'PY'
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

resources = Path("app/src/main/res")

def keys(path):
    return {
        element.attrib["name"]
        for element in ET.parse(path).getroot().findall("string")
        if element.get("translatable", "true") == "true"
    }

required = keys(resources / "values/strings.xml")
locales = sorted(resources.glob("values-*/strings.xml"))
if not required or not locales:
    sys.exit("Missing base strings or locale files")

failed = False
for path in locales:
    missing = sorted(required - keys(path))
    if missing:
        print(f"{path.parent.name} missing {', '.join(missing)}")
        failed = True

if failed:
    sys.exit(1)
print(f"Verified {len(required)} translatable strings across {len(locales)} locales.")
PY
