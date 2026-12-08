"""Extract R40 Firelord presentation data from the old game's authored clips."""

import argparse
import json
import re
from pathlib import Path

NUMBER = r"-?\d+(?:\.\d+)?"
LOCAL = rf"\^({NUMBER})? \^({NUMBER})? \^({NUMBER})?"


def travel(root):
    poses = [[None] * 3 for _ in range(45)]
    moves = re.compile(rf"matches (\d+) positioned {LOCAL} run tp .*flame([012]),")
    heading = re.compile(rf"matches (\d+) at .*flame([012]),.* positioned \^ \^ \^({NUMBER}) run tp")
    for line in (root / "travel/spiral.mcfunction").read_text(encoding="utf-8").splitlines():
        if move := moves.search(line):
            tick, left, up, forward, bone = move.groups()
            poses[int(tick) - 1][int(bone)] = [float(value or 0) for value in (left, up, forward)] + [0]
        elif offset := heading.search(line):
            tick, bone, distance = offset.groups()
            poses[int(tick) - 1][int(bone)][3] = float(distance)
    if any(bone is None for pose in poses for bone in pose):
        raise ValueError("Incomplete Firelord flight")
    return poses


def charge(root):
    frames = []
    point = re.compile(rf"^particle (flame|dust_color_transition\{{.*?\}}) {LOCAL} ")
    for frame in range(20):
        result = []
        for line in (root / f"charge/ring{frame}.mcfunction").read_text(encoding="utf-8").splitlines():
            if match := point.match(line):
                particle, *offset = match.groups()
                result.append([0 if particle == "flame" else 1, *(float(value or 0) for value in offset)])
        if len(result) != 8:
            raise ValueError(f"Unexpected charge frame {frame}")
        frames.append(result)
    return frames


def beam(root):
    frames = [[None] * 2 for _ in range(40)]
    poses = re.compile(r"matches (\d+) run data merge entity .*beam\.model([01]),.*?scale:\[([^\]]+)\],left_rotation:\[([^\]]+)\]")
    for tick, bone, scale, rotation in poses.findall((root / "beam/tick.mcfunction").read_text(encoding="utf-8")):
        frames[int(tick) - 1][int(bone)] = [float(value.rstrip("f")) for value in (scale + "," + rotation).split(",")]
    if any(bone is None for frame in frames for bone in frame):
        raise ValueError("Incomplete Firelord beam animation")
    particle = re.compile(rf"^execute positioned ~({NUMBER}) ~({NUMBER}) ~({NUMBER}).* run particle "
                          rf"(flame|dust_color_transition\{{[^}}]+\}}) ~ ~ ~ ({NUMBER}) ({NUMBER}) ({NUMBER}) ({NUMBER}) (\d+) "
                          r"force @a\[scores=\{particle=0\}\]$")
    column = []
    for line in (root / "beam/column.mcfunction").read_text(encoding="utf-8").splitlines():
        if point := particle.match(line):
            x, y, z, kind, dx, dy, dz, speed, count = point.groups()
            column.append([0 if kind == "flame" else 1, *map(float, (x, y, z, dx, dy, dz, speed)), int(count)])
    if len(column) != 378:
        raise ValueError(f"Unexpected Firelord beam particle count {len(column)}")
    ring = re.compile(rf"^particle flame ~ ~0.2 ~ ({NUMBER}) 0.000 ({NUMBER}) 0.20 0 force " r"@a\[scores=\{particle=0\}\]$", re.MULTILINE)
    impact = [[float(x), float(z)] for x, z in ring.findall((root / "beam/impact_visual.mcfunction").read_text(encoding="utf-8"))]
    if len(impact) != 63:
        raise ValueError(f"Unexpected Firelord beam impact directions {len(impact)}")
    return frames, column, impact


def circle(root):
    samples = re.compile(rf"^particle (?:flame|soul_fire_flame) ~({NUMBER}) ~0\.2 ~({NUMBER}) 0 1 0 0\.4 0 "
                         r"force @a\[scores=\{particle=0\}\]$", re.MULTILINE)
    crimson = samples.findall((root / "circle/flame_burst.mcfunction").read_text(encoding="utf-8"))
    warped = samples.findall((root / "circle/soul_flame_burst.mcfunction").read_text(encoding="utf-8"))
    if len(crimson) != 53 or crimson != warped:
        raise ValueError("Unexpected Firelord circle burst shape")
    return [[float(x), float(z)] for x, z in crimson]


def neutralization(root):
    folder = root / "p2/meteor"
    coordinate = rf"({NUMBER}) ({NUMBER}) ({NUMBER})"
    locations = re.findall(rf"^execute positioned {coordinate} .*path_(\d+)$",
                           (folder / "create.mcfunction").read_text(encoding="utf-8"), re.MULTILINE)
    movement = dict((int(index), [float(x), float(y), float(z)]) for index, x, y, z in re.findall(
        rf"path(\d+)\] run tp @s ~({NUMBER}) ~({NUMBER}) ~({NUMBER})$",
        (folder / "move.mcfunction").read_text(encoding="utf-8"), re.MULTILINE))
    meteors = []
    entry = re.compile(rf"^summon block_display {coordinate} ", re.MULTILINE)
    for x, y, z, index in locations:
        arrivals = [list(map(float, hit)) for hit in entry.findall(
            (folder / f"path_{index}.mcfunction").read_text(encoding="utf-8"))]
        if len(arrivals) != 2:
            raise ValueError(f"Expected two rocks for meteor path {index}")
        meteors.append([[float(x), float(y), float(z)], *arrivals, movement[int(index)]])
    if len(meteors) != 91:
        raise ValueError("Incomplete Firelord meteor grid")
    reinforcements = []
    choose = re.compile(rf"^execute positioned {coordinate} .*firelord\.p2\.path(\d+)\"", re.MULTILINE)
    targets = list(choose.finditer((root / "p2/spawn/choose.mcfunction").read_text(encoding="utf-8")))
    arc_pattern = re.compile(rf"^execute if score @s zombie.motiony matches (\d+) positioned {coordinate} ")
    for target in targets:
        x, y, z, position_index = target.groups()
        variants = []
        for variant in range(13):
            arc = []
            for line in (root / f"p4/legion/trajectory/curve{position_index}_{variant}.mcfunction").read_text(encoding="utf-8").splitlines():
                if point := arc_pattern.match(line):
                    tick, px, py, pz = point.groups()
                    if int(tick) != len(arc) + 1:
                        raise ValueError(f"Discontinuous reinforcement curve {position_index}/{variant} at {tick}")
                    arc.append([float(px), float(py), float(pz)])
            if not arc:
                raise ValueError(f"Missing reinforcement curve {position_index}/{variant}")
            variants.append(arc)
        reinforcements.append([[[float(x), float(y), float(z)]], *variants])
    if len(reinforcements) != 83:
        raise ValueError("Incomplete Firelord reinforcement grid")
    return meteors, reinforcements


def eclipse(root):
    frames = []
    skeleton = re.compile(r"layer([0-5]),.*?translation:\[([^\]]+)\],scale:\[([^\]]+)\],left_rotation:\[([^\]]+)\],right_rotation:\[([^\]]+)\]")
    for tick in range(1, 241):
        frame = [None] * 6
        for layer, *pose in skeleton.findall((root / f"p3/eclipse/frames/{tick}.mcfunction").read_text(encoding="utf-8")):
            frame[int(layer)] = [float(value.strip().rstrip("f")) for value in ",".join(pose).split(",")]
        if any(part is None for part in frame):
            raise ValueError(f"Incomplete eclipse pose {tick}")
        frames.append(frame)
    flare = [[] for _ in range(200)]
    particles = re.compile(rf"^execute if score @s fl.sunflare matches (\d+) run particle .*? ~({NUMBER}) ~({NUMBER}) ~({NUMBER}) ", re.MULTILINE)
    for tick, x, y, z in particles.findall((root / "sunflare/particle.mcfunction").read_text(encoding="utf-8")):
        flare[int(tick) - 1].append([float(x), float(y), float(z)])
    if any(len(frame) != 8 for frame in flare):
        raise ValueError("Incomplete sunflare particle ring")
    return frames, flare


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="old zombie/function/skill/nether/firelord directory")
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    beam_frames, beam_column, beam_impact = beam(args.source)
    meteors, summon_arcs = neutralization(args.source)
    eclipse_frames, flare = eclipse(args.source)
    data = {"travel": travel(args.source), "charge": charge(args.source), "beam": beam_frames,
            "beamColumn": beam_column, "beamImpact": beam_impact, "circleBurst": circle(args.source), "meteors": meteors, "summonArcs": summon_arcs, "eclipse": eclipse_frames, "flare": flare}
    args.destination.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
