"""Resolve English labels from app resources and the pinned shared UI module."""

import os
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from xml.sax.saxutils import quoteattr

ROOT = Path(__file__).resolve().parents[1]


def screen_label(name, root=ROOT, kit=None):
    if kit is None:
        kit = Path(os.environ.get("ISLAND_KIT_DIR", root.parent / "nesland-island-kit"))
    directories = (
        root / "app/src/main/res/values",
        kit / "island-cards-ui/src/main/res/values",
    )
    query = (
        "./plurals[@name='saved_items_count']/item[@quantity='one']"
        if name == "saved_items_count"
        else f"./string[@name='{name}']"
    )
    for directory in directories:
        for path in sorted(directory.glob("*.xml")):
            element = ET.parse(path).find(query)
            if element is not None:
                label = "".join(element.itertext())
                if name == "saved_items_count":
                    label = label.replace("%1$d", "1")
                if label:
                    return "text=" + quoteattr(label.replace(r"\'", "'"))
    raise ValueError(f"Missing {name} in app or shared UI resources")


if __name__ == "__main__":
    try:
        print(screen_label(sys.argv[1]))
    except ValueError as error:
        sys.exit(str(error))
