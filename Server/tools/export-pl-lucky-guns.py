"""Extract numeric and display data for migrated Portal Lab chest weapons."""

import argparse
import json
import re
from pathlib import Path

FAMILIES = ('zapper', 'rainbowrifle', 'golddigger', 'doubleshotgun', 'soaker', 'flamethrower', 'airgun', 'musicgun',
            'rainbowshotgun', 'rainbowsniper', 'lament', 'season_spring', 'season_summer', 'season_autumn', 'season_winter',
            'snowballcannon', 'rainbowrocketlauncher', 'ashesflamethrower', 'aurora', 'resonance', 'parallax', 'function')
COPPER = ('coppergun', 'exposedcoppergun', 'weatheredcoppergun', 'oxidizedcoppergun')
FIELDS = {'ammo': 'ammo', 'clip_ammo': 'magazine', 'rate': 'rate', 'reload': 'reload', 'range': 'halfBlockSteps',
          'damage': 'damage', 'gold': 'gold', 'gold_crit': 'criticalGold'}
OPTIONAL_FIELDS = {'extrashot': 'extraRounds', 'extrashot_time': 'extraDelay', 'punch': 'punch',
                   'pierce': 'pierce', 'reflection': 'reflection', 'wave_time': 'waveTicks', 'wave_punch': 'wavePunch', 'bounce_max': 'bounces', 'split': 'split',
                   'small_life': 'splitLife', 'small_bounce_max': 'splitBounces', 'damage_small': 'splitDamage', 'speed': 'speed'}


def load_gun(source, family, gun, previous):
    values = (source / f'gun/{gun}/load.mcfunction').read_text(encoding='utf8')
    stats = dict(re.findall(r'^[ \t]*scoreboard players set ([\w]+) weapon\.gun_' + gun + r' (-?\d+)', values, re.MULTILINE))
    item = (source / f'_get_item/replace/{gun}0.mcfunction').read_text(encoding='utf8').replace('\\\n', '')
    fields = {dest: int(stats[key]) for key, dest in FIELDS.items()}
    fields.update({dest: int(stats.get(key, 0)) for key, dest in OPTIONAL_FIELDS.items()})
    transform = re.search(r'\bupgrade"?\s*:\s*"?([\w]+)', item)
    level = re.search(r'\blevel"?\s*:\s*(\d+)', item)
    return dict(id=gun, family=family, previous=previous, upgrade=transform[1] if transform else None,
                rank=int(level[1]) if level else 1,
                model=re.search(r'\bitem_model\s*=\s*"([\w:/]+)"', item)[1],
                descriptionLines=len(set(re.findall(fr'zb\.item\.gun\.{gun}\.lore\.(\d+)', item))),
                enchantment='enchantments=' in item, burstLore='zb.item.gun.6' in item, **fields)


def write_rainbow_burst(source, output):
    source = source / 'gun/rainbowrocketlauncher/explosion'
    starts = (source / 'start.mcfunction').read_text(encoding='utf8')
    palette = re.findall(r'from_color:(\d+),to_color:(\d+)', starts)
    colors = [int(start) for start, _ in palette]
    if len(colors) != 7 or [int(end) for _, end in palette] != colors[1:] + colors[:1]:
        raise ValueError('Unexpected rainbow rocket palette')

    def points(frame):
        lines = (source / f'frame_{frame}.mcfunction').read_text(encoding='utf8').splitlines()
        coordinates = []
        for line in lines:
            if not line.startswith('$particle dust_color_transition'):
                continue
            offset = line.split()[2:5]
            if any(not value.startswith('~') for value in offset) or len(offset) != 3:
                raise ValueError(f'Unexpected rocket particle in frame {frame}')
            coordinates.append([float(value[1:] or 0) for value in offset])
        if len(coordinates) != 40:
            raise ValueError(f'Expected 40 rocket particles in frame {frame}')
        return coordinates

    frames = ',\n'.join(json.dumps(points(frame), separators=(',', ':')) for frame in range(6))
    output.write_text('{"colors":' + json.dumps(colors, separators=(',', ':')) + ',\n"frames":[\n' + frames + '\n]}\n',
                      encoding='utf8', newline='\n')


def write_resonance(source, output):
    source = source / 'gun/resonance/skill'

    def offsets(file, count):
        points = []
        for line in file.read_text(encoding='utf8').splitlines():
            if not line.startswith('particle dust_color_transition'):
                continue
            fields = line.split()
            if fields[9] != str(count) or any(not value.startswith('~') for value in fields[2:5]):
                raise ValueError(f'Unexpected resonance particle in {file.name}')
            points.append([float(value[1:] or 0) for value in fields[2:5]])
        if not points:
            raise ValueError(f'Missing resonance positions in {file.name}')
        return json.dumps(points, separators=(',', ':'))

    windup = ',\n'.join(offsets(source / f'windup/{index}.mcfunction', 1) for index in range(23))
    ring = offsets(source / 'ring.mcfunction', 0)
    output.write_text('{"windup":[\n' + windup + '\n],\n"ring":' + ring + '}\n', encoding='utf8', newline='\n')


def write_function_charge(source, output):
    charge = source / 'gun/function/laser/charge'
    schedule = re.compile(r'execute if score #laser\.charge weapon\.laser_c matches (\d+)\.\.(\d+) '
                          r'run function weapon:range/gun/gun/function/laser/charge/(ring\d+)')
    number = r'[+-]?(?:\d+(?:\.\d*)?|\.\d+)'
    particle = re.compile(r'particle dust_color_transition\{from_color:\[0\.0,0\.6,1\.0\],'
                          r'to_color:\[1\.0,0\.0,0\.0\],scale:0\.875\}'
                          fr' \^({number})? \^({number})? \^({number})? 0 0 0 0 1 force @a\[scores=\{{particle=0\.\.1\}}\]')
    frames = [[] for _ in range(28)]
    for line in (charge / 'particles.mcfunction').read_text(encoding='utf8').splitlines():
        if not line or line.startswith('#'):
            continue
        gate = schedule.fullmatch(line)
        if gate is None:
            raise ValueError(f'Unexpected Function charge frame: {line}')
        first, last = (int(value) for value in gate.groups()[:2])
        if not 1 <= first <= last <= len(frames):
            raise ValueError(f'Invalid Function charge frame range: {line}')
        points = []
        for cue in (charge / f'{gate[3]}.mcfunction').read_text(encoding='utf8').splitlines():
            if not cue or cue.startswith('#'):
                continue
            match = particle.fullmatch(cue)
            if match is None:
                raise ValueError(f'Unexpected Function charge particle: {cue}')
            points.append([float(value or 0) for value in match.groups()])
        for frame in range(first - 1, last):
            frames[frame].extend(points)
    output.write_text('[\n' + ',\n'.join(json.dumps(frame, separators=(',', ':')) for frame in frames) + '\n]\n',
                      encoding='utf8', newline='\n')


def write_copper(source, output):
    facing = re.compile(r'facing \^(-?[\d.]+) \^(-?[\d.]+) \^1 run function')
    sound = re.compile(r'^playsound ([\w.]+) player @a ~ ~ ~ ([\d.]+) ([\d.]+) 0$', re.MULTILINE)
    particle = re.compile(r'(?:beam:(\d+)} if score range weapon.range matches (\d+) run )?particle '
                          r'([a-z_]+)(?:\{block_state:"minecraft:([a-z_]+)"})? ~ ~ ~ ([\d.]+) [\d.]+ [\d.]+ '
                          r'([\d.]+) (\d+) force')
    result = []
    for name in COPPER:
        gun = source / 'gun' / name
        aim = (gun / 'summon0.mcfunction').read_text(encoding='utf8')
        shots = (gun / 'summon.mcfunction').read_text(encoding='utf8')
        trails = (source / f'loop/particle/{name}.mcfunction').read_text(encoding='utf8')
        offsets = [[float(x), float(y)] for x, y in facing.findall(aim)]
        sounds = [[key, float(volume), float(pitch)] for key, volume, pitch in sound.findall(shots)]
        cues = []
        for beam, step, effect, block, spread, speed, count in particle.findall(trails):
            cues.append(dict(beam=int(beam) if beam else -1, step=int(step) if step else -1,
                             effect=effect, block=block or None, spread=float(spread), speed=float(speed), count=int(count)))
        expected = int(re.search(r'players add @s weapon.gun_shot (\d+)', aim)[1])
        if len(offsets) != expected or len(cues) != sum('particle ' in line for line in trails.splitlines()) or not sounds:
            raise ValueError('Unrecognized copper facts for ' + name)
        result.append(dict(id=name, directions=offsets,
                           sounds=[dict(id=key, volume=volume, pitch=pitch) for key, volume, pitch in sounds],
                           cues=cues))
    output.write_text(json.dumps(result, indent=2) + '\n', encoding='utf8', newline='\n')


def write_shot_sounds(source, gun_ids, output):
    pattern = re.compile(r'(?:execute if score random weapon.state matches (\d+) run )?'
                         r'playsound (?:minecraft:)?([a-z_.]+) (\w+) @a ~ ~ ~ ([\d.]+) ([\d.]+)(?: 0)?')
    rows = []
    for gun_id in gun_ids:
        if gun_id in COPPER or gun_id == 'parallax':
            continue
        gun = source / 'gun' / gun_id
        def cues(filename, required):
            path = gun / filename
            if not path.is_file() and not required:
                return []
            records = []
            for line in path.read_text(encoding='utf8').splitlines():
                line = line.strip()
                if 'playsound ' not in line or line.startswith('#'):
                    continue
                match = pattern.fullmatch(line)
                if not match:
                    raise ValueError(f'Unexpected firing sound in {path}: {line}')
                roll, sound, channel, volume, pitch = match.groups()
                records.append(dict(roll=int(roll or 0), sound=sound, channel=channel,
                                    volume=float(volume), pitch=float(pitch)))
            if required and not records:
                raise ValueError(f'Missing firing sound in {path}')
            return records
        rows.append(dict(id=gun_id, primary=cues('summon.mcfunction', True), burst=cues('extrashot.mcfunction', False)))
    output.write_text(json.dumps(rows, indent=2) + '\n', encoding='utf8', newline='\n')


def write_shot_trails(source, gun_ids, output):
    use_other_profile = re.compile(r'^function weapon:range/gun/loop/particle/([a-z_0-9]+)$', re.MULTILINE)
    launch_bounds = re.compile(r'if score range weapon.range matches ([.\d]+) run return')
    per_point = re.compile(r'if score random weapon.range matches (\d+)')
    per_shot = re.compile(r'if score @s weapon.gun_color matches (\d+)')
    distance_match = re.compile(r'if score range weapon.range matches ([.\d]+)')
    projectile_families = ('aurora', 'resonance', 'ashesflamethrower', 'snowballcannon', 'rocketlauncher', 'rainbowrocketlauncher')

    def bounds(score_range):
        if '..' not in score_range:
            number = int(score_range)
            return number, number
        first, last = score_range.split('..')
        return int(first or 0), int(last or 2147483647)

    def rgb(token):
        color = json.loads(token)
        if isinstance(color, int):
            return color
        red, green, blue = [int(component * 255) for component in color]
        return red << 16 | green << 8 | blue

    rows = []
    for gun_id in gun_ids:
        if gun_id in COPPER or gun_id == 'parallax' or gun_id.removeprefix('ultimate').startswith(projectile_families):
            continue
        trail = source / f'loop/particle/{gun_id}.mcfunction'
        body = trail.read_text(encoding='utf8')
        if alias := use_other_profile.search(body):
            body = (source / f'loop/particle/{alias[1]}.mcfunction').read_text(encoding='utf8')
        stride = re.search(r'range0 weapon.range %= (\d+) number', body)
        minimum = 0
        for excluded in launch_bounds.findall(body):
            lower, upper = bounds(excluded)
            if lower != 0:
                raise ValueError(f'Unrecognized start bound {excluded} for {gun_id}')
            minimum = max(minimum, upper + 1)
        cues = []
        for row in body.splitlines():
            if 'particle ' not in row or row.lstrip().startswith('#'):
                continue
            conditions, args = row.split('particle ', 1)
            kind, x, y, z, dx, dy, dz, velocity, count, mode, audience = args.split()
            if (x, y, z) != ('~', '~', '~') or not dx == dy == dz or mode != 'force':
                raise ValueError(f'Unexpected trail geometry in {trail}: {row}')
            lower, upper = bounds(distance[1]) if (distance := distance_match.search(conditions)) else (0, 2147483647)
            chance = per_point.search(conditions)
            fixed_color = per_shot.search(conditions)
            detail = 2 if 'gun_particle_quality' in audience else 1 if '0..1' in audience else 0
            particle, _, options = kind.partition('{')
            params = dict(re.findall(r'([a-z_]+):(\[[^\]]+\]|-?[\d.]+)', options))
            cues.append(dict(effect=particle, color=rgb(params.get('from_color', params.get('color', '0'))),
                             toColor=rgb(params.get('to_color', '0')), size=float(params.get('scale', '1')),
                             first=max(lower, minimum), last=upper, roll=int(chance[1]) if chance else 0,
                             shotColor=int(fixed_color[1]) if fixed_color else -1,
                             spread=float(dx), speed=float(velocity), count=int(count), detail=detail))
        if not cues:
            raise ValueError('Empty trail for ' + gun_id)
        rows.append(dict(id=gun_id, stride=int(stride[1]) if stride else 1, cues=cues))
    output.write_text(json.dumps(rows, indent=2) + '\n', encoding='utf8', newline='\n')


def write_item_text(source, guns, output):
    import nbtlib

    bool_keys = {'bold', 'italic', 'strikethrough', 'obfuscated', 'underlined', 'shadow'}
    formatting = chr(167)

    def component(command, field):
        start = re.search(fr'(?:^|[^a-zA-Z_]){field}\s*=\s*', command).end()
        brackets = []
        quoted = None
        escaped = False
        for index in range(start, len(command)):
            char = command[index]
            if quoted is not None:
                if escaped:
                    escaped = False
                elif char == chr(92):
                    escaped = True
                elif char == quoted:
                    quoted = None
            elif char in ('"', "'"):
                quoted = char
            elif char in '[{':
                brackets.append(char)
            elif char in ']}':
                if '[]{}'.index(char) != '[]{}'.index(brackets.pop()) + 1:
                    raise ValueError(f'Unmatched bracket in {field}')
                if not brackets:
                    return nbtlib.parse_nbt(command[start:index+1]).unpack()
        raise ValueError(f'Missing text component {field}')

    def figures(row):
        rate = row['rate']
        reload = row['reload']
        damage = row['damage']
        return dict(damage=f'{damage // 10}.{damage % 10}', ammo=str(row['ammo']), clip_ammo=str(row['magazine']),
                    rate=f'{rate // 20}.{rate % 20 * 5}', reload=f'{reload // 20}.{reload % 20 * 5}',
                    bullet=str(row['extraRounds'] + 1), range=str(row['halfBlockSteps'] // 2))

    def styled_value(key, current, previous):
        if key in previous and key != 'range' and previous[key] != current[key]:
            unit = 's' if key in ('rate', 'reload') else ''
            return f'{formatting}8{previous[key]}{unit} \u279c {formatting}a{current[key]}{formatting}r'
        value = current[key]
        if key == 'rate':
            value = value.replace('.', f'.{formatting}a', 1)
        return f'{formatting}a{value}{formatting}r'

    def fill(node, current, previous):
        if isinstance(node, dict):
            return {key: bool(value) if key in bool_keys else fill(value, current, previous) for key, value in node.items()}
        if isinstance(node, list):
            return [fill(value, current, previous) for value in node]
        if isinstance(node, str):
            return re.sub(r'\$\(([a-z_]+)\)', lambda match: styled_value(match[1], current, previous), node)
        return node

    by_id = {gun['id']: gun for gun in guns}
    rows = []
    for gun in guns:
        item = (source / f"_get_item/replace/{gun['id']}0.mcfunction").read_text(encoding='utf8')
        command = item.replace(chr(92) + '\n', ' ')
        current = figures(gun)
        previous = figures(by_id[gun['previous']]) if gun['previous'] else {}
        rows.append(dict(id=gun['id'], name=fill(component(command, 'custom_name'), current, previous),
                         lore=fill(component(command, 'lore'), current, previous)))
    output.write_text(json.dumps(rows, indent=2, ensure_ascii=False) + '\n', encoding='utf8', newline='\n')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path, help='old weapon/function/range/gun directory')
    parser.add_argument('output', type=Path)
    parser.add_argument('--rainbow-burst', type=Path, help='also write the rainbow rocket explosion frames')
    parser.add_argument('--resonance', type=Path, help='also write the resonance windup and healing effects')
    parser.add_argument('--function-charge', type=Path, help='also write Function laser warmup frames')
    parser.add_argument('--copper', type=Path, help='also write copper firing angles, sounds and trails')
    parser.add_argument('--shot-sounds', type=Path, help='also write primary and burst firing sounds')
    parser.add_argument('--shot-trails', type=Path, help='also write hitscan particle patterns')
    parser.add_argument('--item-text', type=Path, help='also write resolved item name and tooltip components (nbtlib required)')
    args = parser.parse_args()
    guns = []
    basic_families = ('practicegun', 'pistol', 'rifle', 'shotgun', 'magnum', 'machinegun', 'soulflamethrower',
                      'sniper', 'rocketlauncher', 'eldergun')
    for family in basic_families + FAMILIES:
        previous = None
        gun = family
        while gun is not None:
            if any(row['id'] == gun for row in guns):
                raise ValueError('Repeated weapon ' + gun)
            row = load_gun(args.source, family, gun, previous)
            guns.append(row)
            previous, gun = gun, row['upgrade']
    for name in COPPER:
        guns.append(load_gun(args.source, COPPER[0], name, None))
    args.output.write_text(json.dumps(guns, indent=2) + '\n', encoding='utf8')
    if args.rainbow_burst is not None:
        write_rainbow_burst(args.source, args.rainbow_burst)
    if args.resonance is not None:
        write_resonance(args.source, args.resonance)
    if args.function_charge is not None:
        write_function_charge(args.source, args.function_charge)
    if args.copper is not None:
        write_copper(args.source, args.copper)
    gun_ids = tuple(gun['id'] for gun in guns)
    if args.shot_sounds is not None:
        write_shot_sounds(args.source, gun_ids, args.shot_sounds)
    if args.shot_trails is not None:
        write_shot_trails(args.source, gun_ids, args.shot_trails)
    if args.item_text is not None:
        write_item_text(args.source, guns, args.item_text)


if __name__ == '__main__':
    main()
