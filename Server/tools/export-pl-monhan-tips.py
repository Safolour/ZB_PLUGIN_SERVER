"""Read the authored Monhan tips and enemy cards as presentation data."""

import argparse
import json
import re
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path, help='old map/function/area/lab/monhan/page/tips directory')
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    tip_rows = []
    for line in (args.source / 'tip.mcfunction').read_text(encoding='utf8').splitlines():
        match = re.search(r'matches (\d+) run function [\w:/]+/say(?:_arg)? \{t:"([\w.]+)"', line)
        if match:
            index, key = match.groups()
            keys = re.findall(r'translate:"zb\.dialog\.monhan\.text\.([\w.]+)"', line)
            tip_rows.append((int(index), dict(key=key, arguments=keys)))
    if sorted(index for index, _ in tip_rows) != list(range(38)):
        raise ValueError('Unexpected Monhan tip indices')
    enemies = []
    menu = (args.source / 'enemies.mcfunction').read_text(encoding='utf8')
    for index, name in re.findall(r'i:(\d+),comp:\'\{translate:"zb\.dialog\.monhan\.text\.tips\.enemy\.([\w]+)\.name"', menu):
        lines = (args.source / 'enemy' / (name + '.mcfunction')).read_text(encoding='utf8').splitlines()
        rows = []
        for line in lines:
            if not line.startswith('tellraw '):
                continue
            keys = re.findall(r'translate:"(zb\.dialog\.monhan\.[\w.]+)"', line)
            if len(keys) < 2:
                raise ValueError(f'Unexpected enemy card row: {line}')
            rows.append(dict(wrapper=keys[0], key=keys[1], hover=keys[2] if len(keys) > 2 else None))
        enemies.append(dict(index=int(index), name=name, rows=rows))
    if len(enemies) != 12:
        raise ValueError('Unexpected Monhan enemy count')
    args.output.write_text(json.dumps(dict(tips=[row for _, row in sorted(tip_rows)], enemies=enemies),
                                      ensure_ascii=False, indent=2) + '\n', encoding='utf8')


if __name__ == '__main__':
    main()
