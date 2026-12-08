"""Extract the authored Chaos Golem and Lamda rig transformations."""

import argparse
import json
import re
from pathlib import Path

MATRIX = re.compile(r"\$data merge entity \$\(bone_(\w+)\) \{\s*transformation:\s*\[([^]]+)\]\s*,\s*start_interpolation:\s*0\s*,\s*interpolation_duration:\s*1\s*\}")
BONES = {"head", "body", "left_leg", "right_leg", "left_arm_top", "left_arm_bottom", "right_arm_top", "right_arm_bottom"}
CLIPS = {"walk_start": 11, "walk_loop": 41, "walk_end": 11, "jump": 61, "attack": 41, "hit_ground": 61, "shoot": 101, "death": 41}
LAMDA = {"new": 1, "walk_start": 6, "walk_loop": 21, "walk_end": 6, "jump": 55, "attack": 51,
         "hit_ground": 61, "shoot": 121, "death": 41, "sprint": 11, "laser": 121}


def export(source, model="chaos_golem"):
    result = {}
    clips, prefix = (LAMDA, "animation.model.") if model == "lamda" else (CLIPS, "animation_model_")
    for clip, size in clips.items():
        frames = source / "animations" / f"{prefix}{clip}" / "zzz" / "frames"
        result[clip] = []
        if model == "lamda":
            size = max(int(path.stem) for path in frames.glob("*.mcfunction") if path.stem.isdigit()) + 1
        for tick in range(size):
            path = frames / f"{tick}.mcfunction"
            if model == "lamda" and tick > 0 and not path.exists():
                result[clip].append({})  # An omitted frame leaves the previous display transform in place.
                continue
            pose = {}
            for line in path.read_text(encoding="utf-8-sig").splitlines():
                if not line or line.startswith(("#", "data modify entity @s data merge value ")):
                    continue
                match = MATRIX.fullmatch(line)
                if match is None or match[1] not in BONES or match[1] in pose:
                    raise ValueError(f"Unexpected matrix in {path}")
                pose[match[1]] = [float(value.removesuffix("f")) for value in match[2].split(",")]
                if len(pose[match[1]]) != 16:
                    raise ValueError(f"Wrong matrix size in {path}")
            if tick == 0 and pose.keys() != BONES:
                raise ValueError(f"Incomplete initial pose in {path}")
            result[clip].append(pose)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    parser.add_argument("--model", choices=("chaos_golem", "lamda"), default="chaos_golem")
    args = parser.parse_args()
    clips = export(args.source, args.model)
    with args.destination.open("x", encoding="utf-8", newline="\n") as output:
        result = []
        for name, frames in clips.items():
            rows = ["    " + json.dumps(frame, separators=(",", ":")) for frame in frames]
            result.append(f'  "{name}": [\n' + ",\n".join(rows) + "\n  ]")
        output.write("{\n" + ",\n".join(result) + "\n}\n")
    print(f"Extracted {sum(map(len, clips.values()))} {args.model} poses")


if __name__ == "__main__":
    main()
