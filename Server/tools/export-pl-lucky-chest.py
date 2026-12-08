"""Extract Portal Lab prize pools, using the equipped gun models for prize icons."""

import argparse
import json
import re
from pathlib import Path

TOKEN = re.compile(r'\{id:([\w]+),item:([\w]+),model:"([\w:/]+)",type:([\w]+)\}')


def read(path):
    return path.read_text(encoding='utf8')


def prizes(luckychest):
    load = read(luckychest / 'load.mcfunction')
    tier = read(luckychest / 'trigger/tier.mcfunction')
    ordered = []
    for number, label in ((1, 'r1'), (21, 'r21_add'), (31, 'r31'), (40, 'r40'), (41, 'r41')):
        pattern = r'^data modify storage luckychest tier\.' + label + r' (?:set|append) value (.*)$'
        for line in re.findall(pattern, load, re.MULTILINE):
            for name, item, model, type_ in TOKEN.findall(line):
                ordered.append(dict(id=name, item=item, model=model, type=type_, round=number, season=None))
    for name, item, model, type_ in dict.fromkeys(TOKEN.findall(tier)):
        if not name.startswith('season_'):
            raise ValueError('Unexpected seasonal entry ' + name)
        ordered.append(dict(id=name, item=item, model=model, type=type_, round=1, season=name[7:]))
    if len(ordered) != 28 or len({row['id'] for row in ordered}) != 28:
        raise ValueError('Unexpected Portal Lab prize count')
    return ordered



def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('prize_source', type=Path)
    parser.add_argument('map_resource_directory', type=Path)
    parser.add_argument('library_resource_directory', type=Path)
    parser.add_argument('--guns', type=Path, help='Current guns.json (defaults to the output resource directory)')
    args = parser.parse_args()
    entries = prizes(args.prize_source)
    gun_data = json.loads(read(args.guns or args.library_resource_directory / 'guns.json'))
    models = {gun['id']: gun['model'] for gun in gun_data}
    for entry in entries:
        if entry['type'] == 'gun' and entry['id'] in models:
            entry['model'] = models[entry['id']]
    data = {
        args.map_resource_directory / 'lucky_pool.json': [
            {key: entry[key] for key in ('id', 'round', 'season')} for entry in entries
        ],
        args.library_resource_directory / 'lucky_prizes.json': [
            {key: entry[key] for key in ('id', 'item', 'model', 'type')} for entry in entries
        ],
    }
    for path, content in data.items():
        path.write_text(json.dumps(content, indent=2) + '\n', encoding='utf8')


if __name__ == '__main__':
    main()
