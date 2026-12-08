"""Export the authored PL power-up wave tables and head skins."""
import argparse
import json
import re
from pathlib import Path

TABLES = {"maxammo": "maxammo", "instakill": "instakill", "shoppingspree": "shoppingspree", "purification": "purification0"}
SKINS = ("instakill", "carpenter")


def extract(source):
    tables = {}
    for name, stem in TABLES.items():
        script = (source / "round" / "powerup" / "random" / f"{stem}.mcfunction").read_text(encoding="utf-8-sig")
        groups = re.findall(r"matches (\d+) run data modify storage round powerup\.\w+ set value\s*\[([^]]*)\]", script)
        if not groups:
            raise ValueError(f"Missing {name} schedule")
        tables[name] = [[[int(round_), int(wave)] for round_, wave in re.findall(r"\{round:(\d+),wave:(\d+)\}", content)]
                        for _, content in sorted(groups, key=lambda row: int(row[0]))]
    skins = {}
    for name in SKINS:
        script = (source / "powerup" / "summon" / f"{name}.mcfunction").read_text(encoding="utf-8-sig")
        skins[name] = re.search(r'name:"textures",value:"([A-Za-z0-9+/=]+)"', script)[1]
    return {"tables": tables, "skins": skins}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="old map/function folder")
    parser.add_argument("map_destination", type=Path)
    parser.add_argument("skin_destination", type=Path)
    args = parser.parse_args()
    payload = extract(args.source)
    for path, content in ((args.map_destination, {"tables": payload["tables"]}), (args.skin_destination, payload["skins"])):
        with path.open("x", encoding="utf-8", newline="\n") as output:
            json.dump(content, output, indent=2)
            output.write("\n")


if __name__ == "__main__":
    main()
