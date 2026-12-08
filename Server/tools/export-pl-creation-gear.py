"""Extract the authored PL Creation equipment as vanilla item stack SNBT."""

import argparse
import json
import re
from pathlib import Path

PATTERNS = ("sample/0", "sample/1", "elude/0", "elude/1", "rampart/0", "rampart/1", "collapse/0", "collapse/1",
            "destruction/0", "defend/0", "defend/1", "avert/0", "benediction/0", "virus/0", "calamity/0",
            "resonance/0", "electrification/0", "cradle/0", "quell/0")


def get_equipment(text):
    start = text.index("equipment:{") + len("equipment:")
    depth = 0
    in_string = escaped = False
    for index in range(start, len(text)):
        char = text[index]
        if in_string:
            if escaped:
                escaped = False
            elif char == "\\":
                escaped = True
            elif char == '"':
                in_string = False
            continue
        if char == '"':
            in_string = True
        elif char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
            if depth == 0:
                return text[start:index + 1]
    raise ValueError("Unterminated equipment compound")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="old zombie/function/zombie directory")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    source = [(f"creation/{name}", f"creation/{name}") for name in PATTERNS]
    source.append(("giant/lasr/0spawn", "giant/lasr/0"))
    source.extend((f"giant/{style}/0spawn", f"giant/{style}/0") for style in ("diamond", "rainbow", "rgb", "mutate"))
    source.append(("machine/fusion/0", "machine/fusion/0"))
    source.extend((f"machine/terminal/{variant}", f"machine/terminal/{variant}") for variant in range(2))
    source.extend((f"rainbow/{style}/0", f"rainbow/{style}/0") for style in ("rifle", "shotgun", "sniper", "rocketlauncher", "rgb"))
    source.extend((f"creation/{name}/0", f"creation/{name}/0") for name in ("origin", "titan"))
    equipment = {name: get_equipment((args.source / f"{original}.mcfunction").read_text(encoding="utf8")) for name, original in source}
    robot = args.source.parent / "skill/creation/origin/robots"
    setup = (robot / "setup.mcfunction").read_text(encoding="utf8")
    appearance = (robot / "appearance.mcfunction").read_text(encoding="utf8")
    for role in ("restore", "falsify"):
        points = (robot / f"points_{role}.mcfunction").read_text(encoding="utf8")
        color = re.search(r"color:(\d+)", points)[1]
        profile = re.search(rf"tag=origin.robot.{role}\] run item replace.*profile=(.+)\]", appearance)[1]
        trim = re.search(rf"tag=origin.robot.{role}\] run item modify.*trim\":(\{{[^\}}]+\}})", appearance)[1]
        robot_gear = get_equipment(setup).replace("$(color)", color).replace(f'dyed_color":{color}', f'dyed_color":{color},trim:{trim}')
        equipment[f"origin_robot/{role}"] = '{head:{id:"player_head",count:1,components:{profile:' + profile + '}},' + robot_gear[1:]
    args.output.write_text(json.dumps(equipment, ensure_ascii=False, indent=2) + "\n", encoding="utf8")


if __name__ == "__main__":
    main()
