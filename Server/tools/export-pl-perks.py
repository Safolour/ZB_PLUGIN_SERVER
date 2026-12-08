"""Extract the Lab vending machine layout, prices and authored item keys."""

import argparse
import json
import re
from pathlib import Path

from nbtlib import parse_nbt
from nbtlib.literal.parser import Parser, tokenize


def read(folder, endpoint):
    return (folder / (endpoint + '.mcfunction')).read_text(encoding='utf8').replace('\\\n', '')


def text_component(value):
    """Preserve nested translations, empty lines and boolean styling from the authored component."""
    if isinstance(value, dict):
        bool_keys = {'bold', 'italic', 'underlined', 'strikethrough', 'obfuscated', 'shadow'}
        return {key: bool(item) if key in bool_keys else text_component(item) for key, item in value.items()}
    if isinstance(value, list):
        return [text_component(item) for item in value]
    return value


def item_component(command, name):
    match = re.search(rf'\b{name}\s*=\s*', command)
    if match is None:
        return None
    return Parser(tokenize(command[match.end():])).parse().unpack()


def skin(profile):
    if profile is None:
        return None
    return next(entry['value'] for entry in profile['properties'] if entry['name'] == 'textures')


def perk_data(shop):
    load = read(shop, 'load')
    prices = {name: int(price) for name, price in re.findall(r'scoreboard players set (\w+) shop\.price (\d+)', load)}
    tiers = {tier: re.findall(r'menu1_slot \{slot:(\d+),perk:(\w+)\}', read(shop, 'interact/perk/tier/' + tier)) for tier in 'abc'}
    changing = {'flame_bullet', 'ashes_bullet', 'neutralization_bullet'}
    initial = [{slot: name for slot, name in entries if name not in changing} for entries in tiers.values()]
    middle = [{**initial[1], '15': name} for name in ('flame_bullet', 'ashes_bullet', 'neutralization_bullet')]
    ids = dict.fromkeys(name for entries in tiers.values() for slot, name in entries)
    if len(ids) != 17:
        raise ValueError('Unexpected PL perk catalog size')
    perks = []
    for name in ids:
        menu = read(shop, 'interact/perk/item/' + name)
        kit = read(shop, '_get_item/perk/' + name + '0')
        menu_item = parse_nbt(re.search(r'append value\s*(\{[^\n]+\})', menu)[1].replace('$(slot)', '0')).unpack()
        menu_components = menu_item['components']
        kit_id = re.search(r'\bwith ([\w:]+)\[', kit)[1]
        model = item_component(kit, 'item_model')
        potion = item_component(kit, 'potion_contents')
        held_name = item_component(kit, 'custom_name')[0]['translate']
        menu_name = menu_components['custom_name'][0]['translate']
        held_lore = text_component(item_component(kit, 'lore'))
        menu_lore = text_component(menu_components['lore'])
        if menu_lore[-3][0].get('translate') != 'zb.shop.item.lore1' or held_lore[-1][0].get('translate') != 'zb.item.perk.lore0':
            raise ValueError('Unrecognized perk lore layout: ' + name)
        perk_prices = [prices[name]]
        if name == 'extra_health':
            perk_prices.extend(prices[f'{name}{level}'] for level in range(1, 10))
        perks.append(dict(id=name, prices=perk_prices, menuItem=menu_item['id'], heldItem=kit_id, model=model,
                          tint=potion['custom_color'] if potion else None, maxStack=item_component(kit, 'max_stack_size'),
                          menuSkin=skin(menu_components.get('profile')), heldSkin=skin(item_component(kit, 'profile')),
                          menuName=menu_name, heldName=held_name, menuLore=menu_lore, heldLore=held_lore))
    displays = read(shop, 'summon/portal_lab/perk_display')
    decoration = [dict(x=float(x), y=float(y), z=float(z), skin=skin) for x, y, z, skin in re.findall(
        r'summon minecraft:item_display ([\d.]+) ([\d.]+) ([\d.]+) [^\n]*?value:"([A-Za-z0-9+/=]+)"', displays)]
    if len(decoration) != 6:
        raise ValueError('Unexpected vending decorations')
    return dict(perks=perks, layouts=[initial[0], *middle, initial[2]], decoration=decoration)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path, help='old map/function/shop directory')
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    args.output.write_text(json.dumps(perk_data(args.source), indent=2, ensure_ascii=False) + '\n', encoding='utf8')


if __name__ == '__main__':
    main()
