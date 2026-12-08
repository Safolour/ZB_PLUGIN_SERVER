"""Export the original downed-player swing matrices as Java-readable JSON."""

import argparse
import json
import re
from pathlib import Path

BONES = ("head", "right_arm", "left_arm", "right_leg", "left_leg", "torso")
MATRIX = re.compile(r"\$data merge entity \$\(bone_(\w+)\) \{transformation:\[([^]]+)\],start_interpolation:0,interpolation_duration:1\}")


def extract(source):
    snapshots = []
    for tick in range(71):
        path = source / f"{tick}.mcfunction"
        pose = {}
        for line in path.read_text(encoding="utf-8-sig").splitlines():
            if not line or line.startswith("#"):
                continue
            match = MATRIX.fullmatch(line)
            if match is None or match[1] not in BONES or match[1] in pose:
                raise ValueError(f"Unexpected animation source line in {path}")
            matrix = [float(value.removesuffix("f")) for value in match[2].split(",")]
            if len(matrix) != 16:
                raise ValueError(f"Wrong matrix length in {path}")
            pose[match[1]] = matrix
        if tick == 0 and pose.keys() != set(BONES):
            raise ValueError("Frame zero must initialize every bone")
        snapshots.append(pose)
    return snapshots


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("frames", type=Path)
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    poses = extract(args.frames)
    with args.destination.open("x", encoding="utf-8", newline="\n") as output:
        output.write("[\n" + ",\n".join("  " + json.dumps(pose, separators=(",", ":")) for pose in poses) + "\n]\n")
    print(f"Extracted {len(poses)} poses")


if __name__ == "__main__":
    main()
