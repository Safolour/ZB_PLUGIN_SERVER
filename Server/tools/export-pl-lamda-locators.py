"""Extract Lamda's left-arm locator frames from the original Animated Java files."""

import argparse
import json
import re
from pathlib import Path


def extract(source):
    on_tick = (source / "root/on_tick.mcfunction").read_text(encoding="utf-8")
    order = re.findall(r"animations/animation\.model\.([a-z_]+)/zzz/on_tick", on_tick)
    clips = []
    for name in order:
        animation = source / f"animations/animation.model.{name}/zzz"
        stop = re.search(r"\.frame matches (\d+)(?:\.\.)? run return run function",
                         (animation / "on_tick.mcfunction").read_text(encoding="utf-8"))
        if stop is None:
            raise ValueError(f"Missing end frame for {name}")
        frames = {}
        for path in (animation / "frames").glob("*.mcfunction"):
            if not path.stem.isdecimal() or int(path.stem) > int(stop[1]):
                continue
            for line in path.read_text(encoding="utf-8").splitlines():
                if not line.startswith('data modify entity @s data merge value {"cameras"'):
                    continue
                locator = json.loads(line.split("value ", 1)[1]).get("locators", {}).get("left_arm_locator")
                if locator:
                    frames[int(path.stem)] = dict(zip(("x", "y", "z", "yaw", "pitch"),
                                                      (locator[k] for k in ("posx", "posy", "posz", "roty", "rotx"))))
        if 0 not in frames:
            raise ValueError(f"Missing initial locator for {name}")
        clips.append({"name": name, "frames": [frames.get(frame) for frame in range(max(frames) + 1)]})
    return clips


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="original data/animated_java/function/lamda directory")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    contents = ",\n".join("  " + json.dumps(clip, separators=(",", ":")) for clip in extract(args.source))
    args.output.write_text("[\n" + contents + "\n]\n", encoding="utf-8")


if __name__ == "__main__":
    main()
