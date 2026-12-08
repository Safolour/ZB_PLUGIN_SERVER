"""Export the authored PL escape door templates, route nodes and console layout."""

import argparse
import collections
import json
import re
from pathlib import Path

NUMBER = r"-?\d+(?:\.\d+)?"
POINT = rf"({NUMBER}) ({NUMBER}) ({NUMBER})"
GATES = [str(number) + branch for number in range(1, 7) for branch in "ab"]


def lines(source, relative):
    return (source / f"{relative}.mcfunction").read_text(encoding="utf-8").splitlines()


def chase_position(x, y, z):
    # Vanilla Vec3 arguments center absolute integer X and Z. Y stays at the authored height.
    return [float(x) + (0.5 if "." not in x else 0), float(y), float(z) + (0.5 if "." not in z else 0)]


def gates(source):
    copies = [line.split()[1:10] for line in lines(source, "terminal/doors/reset") if line.startswith("clone ")]
    assert len(copies) == len(GATES)
    closed = dict(zip(GATES, copies, strict=True))
    collision = re.compile(r'if score #p5x fl.val matches (\d+)\.\.(\d+) if score #p5y fl.val matches (\d+)\.\.(\d+) '
                           r'if score #p5z fl.val matches (\d+)\.\.(\d+) unless data storage map:r40 \{doors:\{"(\da|\db)":2b}')
    bounds = {}
    for line in lines(source, "chase/collision"):
        if match := collision.match(line.removeprefix("execute ")):
            *box, name = match.groups()
            bounds[name] = [int(value) for value in box]
    result = {}
    for name in GATES:
        open_copy = next(line.split()[1:10] for line in lines(source, f"terminal/doors/open/{name}") if line.startswith("clone "))
        close_copy = closed[name]
        assert close_copy[6:] == open_copy[6:]
        a, b, dest = map(int, close_copy[:3]), map(int, close_copy[3:6]), list(map(int, close_copy[6:]))
        size = [end - start + 1 for start, end in zip(a, b, strict=True)]
        result[name] = {"closed": list(map(int, close_copy[:3])), "open": list(map(int, open_copy[:3])),
                        "size": size, "destination": dest, "collision": bounds[name]}
    return result


def routes(source):
    route = {}
    marker = r"@e\[type=marker,tag=firelord.p5.chase.target,limit=1\]"
    target = re.compile(rf"matches (\d+) run tp {marker} {POINT}$")
    advance = re.compile(rf"matches (\d+) positioned {POINT} if entity @s\[distance=\.\.({NUMBER})\] run scoreboard players set @s fl.id (\d+)$")
    for segment in ('first_a', 'first_b', 'connector_a', 'connector_b', 'second_a', 'second_b', 'tail_a', 'tail_b'):
        for line in lines(source, f"chase/{segment}"):
            if match := target.search(line):
                node, x, y, z = match.groups()
                assert node not in route
                route[node] = {"position": chase_position(x, y, z), "tolerance": 0, "next": -1}
            elif match := advance.search(line):
                node, x, y, z, tolerance, following = match.groups()
                assert route[node]["position"] == chase_position(x, y, z)
                route[node].update(tolerance=float(tolerance), next=int(following))
    start = next(line for line in lines(source, 'chase/start') if line.startswith('summon marker'))
    route['0'] = {"position": chase_position(*re.match(rf"summon marker {POINT}", start).groups()), "tolerance": 0.1, "next": 100}
    assert {x['next'] for x in route.values()} - {int(n) for n in route} == {-1, 300}
    # Both branches end over the center of the shared room in the PL remake.
    for endpoint in ('601', '701'):
        route[endpoint]['position'] = [377.5, 116.0, 288.5]
    return route


def objects(source):
    original = lines(source, "terminal/spawn")
    markers = re.compile(rf"^summon (interaction|armor_stand) {POINT} \{{Tags:\[([^\]]+)\]")
    consoles = {}
    result = []
    by_group = collections.defaultdict(list)
    for line in original:
        if not (match := markers.match(line)):
            continue
        entity, x, y, z, tag_list = match.groups()
        tags = tag_list.replace('"','').split(',')
        if 'fl.terminal' not in tags:
            continue
        at = [float(value) for value in (x, y, z)]
        point = next((tag[4:] for tag in tags if re.fullmatch(r"fl\.p\d+", tag)), None)
        group = next((tag[4:] for tag in tags if re.fullmatch(r"fl\.r\d[a-b]?", tag)), None)
        branch = next((tag[-1] for tag in tags if tag.startswith('fl.dir_')), None)
        key = f"p{point}" if point else "l" + group
        if entity == 'interaction':
            data = {"id": key, "where": at, "lever": 'fl.lever' in tags, "group": group, "branch": branch,
                    "title": None, "subtitle": None}
            consoles[key] = data
            result.append(data)
            by_group[group].append(data)
        elif 'fl.title' in tags:
            consoles[key]['title'] = at
        elif 'fl.subtitle' in tags or 'fl.leverlabel' in tags:
            consoles[key]['subtitle'] = at
    totals = {}
    damaged = {}
    for line in original:
        if match := re.match(r"execute if score #players fl.term matches ([1-4]) run scoreboard players set #r(\w+) fl.total (\d+)", line):
            players, group, count = match.groups()
            totals.setdefault(group, [0] * 4)[int(players) - 1] = int(count)
        if match := re.match(r"execute if score #players fl.term matches ([1-4]) as @e\[type=interaction,tag=fl.console,tag=fl.r(\w+),tag=!fl.damaged,sort=random,limit=1\]", line):
            players, group = match.groups()
            damaged.setdefault(group, [0] * 4)[int(players) - 1] += 1
    assert len(result) == 58 and sum(row['lever'] for row in result) == 8
    assert len(totals) == len(by_group) == 10 and all(all(counts) for counts in totals.values())
    assert all(row['subtitle'] is not None and (row['lever'] or row['title'] is not None) for row in result)
    return result, totals, damaged


def hazards(source):
    init = lines(source, "hazards/init")
    marker = re.compile(rf'summon minecraft:marker {POINT} \{{Tags:\["p5.hazard","p5.(\w+)"\]')
    floors, rays, shooters = [], [], []
    for line in init:
        if not (mark := marker.search(line)):
            continue
        x, y, z, kind = mark.groups()
        point = list(map(float, (x, y, z)))
        if kind == "floor":
            floors.append(list(map(int, point)))
        elif kind == "raysource":
            rays.append(point)
        elif kind == "shooter":
            yaw = re.search(rf"Rotation:\[({NUMBER})f,", line)[1]
            facing = re.findall(r"dispenser\[facing=(\w+)\]", line)
            shooters.append(dict(position=point, yaw=int(yaw), facing=facing[0], tall=len(facing) == 2))
    assert (len(floors), len(rays), len(shooters)) == (21, 23, 46)
    pose = re.compile(r'"minecraft:item_model":"custom:firelord/lava".*?translation:\[0f,([^f]+)f,0f\],scale:\[1f,([^f]+)f,1f\]')
    column_marker = re.compile(rf'^summon minecraft:item_display {POINT} ')
    models = {}
    for row in lines(source, "hazards/lava_columns"):
        if transform := pose.search(row):
            point = list(map(float, column_marker.match(row).groups()))
            models[int(point[0]), int(point[2])] = (point, *map(float, transform.groups()))
    lift = re.compile(rf"matches (\d+)\.\.(\d+) positioned ({NUMBER}) ~ ({NUMBER}) if entity")
    lift_rows = {}
    for row in lines(source, "hazards/lava_lift"):
        if match := lift.search(row):
            y0, y1, x, z = match.groups()
            lift_rows[int(float(x)), int(float(z))] = int(y0), int(y1)
    volumes = []
    hit = re.compile(rf"positioned {POINT} .*dx=0,dy=(\d+),dz=0.*run function .*lava_hit$")
    for row in lines(source, "hazards/lava_tick"):
        if match := hit.search(row):
            x, y, z, dy = map(float, match.groups())
            key = int(x), int(z)
            at, offset, scale = models[key]
            volumes.append(dict(model=at, offset=offset, height=scale, damage=[x, y, z, x+1, y+dy+1, z+1], lift=lift_rows[key]))
    assert len(volumes) == len(lift_rows) == len(models) == 18
    fan = re.compile(rf"^particle minecraft:(\w+) ~({NUMBER})? ~({NUMBER})? ~({NUMBER})? ")
    fans = []
    for frame in range(24):
        points = []
        for row in lines(source, f"fan/frame_{frame}"):
            match = fan.match(row)
            assert match
            points.append([float(value or 0) for value in match.groups()[1:]])
        assert len(points) == 5
        fans.append(points)
    spin = re.compile(r'\.raypart([0-3])\].*?left_rotation:\[([^\]]+)\],scale:\[([^\]]+)\]')
    poses = []
    for frame in range(40):
        state = [None] * 4
        for part, rotation, scale in spin.findall("\n".join(lines(source, f"hazards/model/frame_{frame}"))):
            state[int(part)] = [float(x.rstrip("f")) for x in (rotation + "," + scale).split(",")]
        assert all(state)
        poses.append(state)
    return dict(floors=floors, rays=rays, shooters=shooters, lava=volumes, fans=fans, rayPoses=poses)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="old zombie/function/skill/nether/firelord/p5 directory")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    layout, totals, damaged = objects(args.source)
    data = dict(gates=gates(args.source), route=routes(args.source), consoles=layout, thresholds=totals, broken=damaged, hazards=hazards(args.source))
    args.output.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
