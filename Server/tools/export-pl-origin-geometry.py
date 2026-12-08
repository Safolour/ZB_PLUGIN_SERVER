"""Export authored R70 ray orientations and sweep frames."""

import argparse
import json
import re
from pathlib import Path


def read(root, path):
    return (root / (path + '.mcfunction')).read_text(encoding='utf8')


def death_rays(lines):
    return [[int(yaw), int(pitch)] for yaw, pitch in re.findall(r'ray_summon \{yaw:(-?\d+),pitch:(-?\d+)\}', lines)]


def candidates(lines):
    points = re.findall(r'execute positioned (-?[\d.]+) 92 (-?[\d.]+) if loaded', lines)
    return sorted({tuple(map(float, point)) for point in points})


def bolts(lines):
    return [[float(value or 0) for value in point] for point in re.findall(
        r'^summon lightning_bolt ~(-?[\d.]*) ~(-?[\d.]*) ~(-?[\d.]*) ', lines, re.MULTILINE)]


def sword_particles(source):
    number = r'-?\d+(?:\.\d+)?'
    spiral = [[] for _ in range(26)]
    for frame, x, z in re.findall(fr'matches (\d+) run particle minecraft:cloud ~ ~ ~ ({number}) 0 ({number}) 0\.3 0',
                                    read(source, 'origin/sword/spiral')):
        spiral[int(frame)].append([float(x), float(z)])
    fall = [[float(value) for value in point] for point in re.findall(
        fr'^particle minecraft:end_rod ~ ~({number}) ~ ({number}) ({number}) ({number}) 0\.3 0',
        read(source, 'origin/sword/fall_spray'), re.MULTILINE)]
    if any(len(frame) != 3 for frame in spiral) or len(fall) != 12:
        raise ValueError('Missing sword spiral or fall particles')
    return spiral, fall


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path, help='old zombie/function/skill/creation directory')
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    frames = []
    sweep = args.source / 'titan/scatter/sweep'
    for frame in sorted(sweep.glob('*.mcfunction')):
        if not frame.stem.isdigit():
            continue
        match = re.search(r'^\$execute rotated \$\(yaw\) 0 positioned \^-1 \^(-?[\d.]+) \^(-?[\d.]+) rotated ~ (-?[\d.]+)',
                          frame.read_text(encoding='utf8'), re.MULTILINE)
        if match is None:
            raise ValueError(f'Missing authored eye position and pitch in {frame}')
        frames.append([float(value) for value in match.groups()])
    final = death_rays(read(args.source, 'origin/death/start'))
    eclipse = death_rays(read(args.source, 'titan/eclipse/death_fx/start'))
    west = candidates(read(args.source, 'origin/random_position'))
    east = candidates(read(args.source, 'titan/teleport/random_position'))
    if not frames or not final or not eclipse or not west or not east:
        raise ValueError('Missing authored R70 angles or candidate points')
    robot_points = [
        [[float(number) for number in point] for point in re.findall(r" positioned ([\d.]+) ([\d.]+) ([\d.]+) summon zombie", read(args.source, f'origin/robots/points_{role}'))]
        for role in ('restore', 'falsify')
    ]
    slash = [[float(axis) for axis in pair] for pair in re.findall(r'\{x:([\d.]+),y:([\d.]+)\}', read(args.source, 'origin/slash/animate'))]
    if not all(robot_points) or len(slash) != 20:
        raise ValueError('Missing robot positions or slash frames')
    normal_bolts = bolts(read(args.source, 'origin/lightning/ring5'))
    large_bolts = bolts(read(args.source, 'origin/lightning/large_rings'))
    if len(normal_bolts) != 37 or len(large_bolts) != 219:
        raise ValueError('Missing authored lightning rings')
    sword_spiral, sword_fall = sword_particles(args.source)
    args.output.write_text(json.dumps(dict(titanScatter=frames, death=final, eclipse=eclipse, candidates=west,
                                          titanCandidates=east, robotPoints=robot_points, slash=slash,
                                          normalBolts=normal_bolts, largeBolts=large_bolts,
                                          swordSpiral=sword_spiral, swordFall=sword_fall), ensure_ascii=False, indent=2) + '\n', encoding='utf8')


if __name__ == '__main__':
    main()
