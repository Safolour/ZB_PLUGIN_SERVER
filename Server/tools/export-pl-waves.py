"""Extract the authored PL wave data from a read-only Minecraft 1.21.8 source (nbtlib==2.0.4)."""

import argparse
import json
import re
from pathlib import Path

import nbtlib


def load_rounds(source):
    text = source.read_text(encoding="utf-8-sig")
    command = "data modify storage round mob_spawn_list set value "
    parts = text.split(command, 1)
    if len(parts) != 2 or "scoreboard players set default.spawn_range round -1" not in parts[0]:
        raise ValueError("Expected the original PL spawn table with unlimited default spawn range")
    text = re.sub(r"\\[ \t]*(?=\n)", "", parts[1])
    text = re.sub(r",(?=\s*[}\]])", "", text).strip()
    rounds = nbtlib.parse_nbt(text).unpack()
    if [round_["round"] for round_ in rounds] != list(range(1, 71)):
        raise ValueError("Expected rounds 1–70 in source order")
    for round_ in rounds:
        waves = round_["wave"]
        if [wave["wave"] for wave in waves] != list(range(len(waves))):
            raise ValueError(f"Non-sequential waves in round {round_['round']}")
        for wave in waves:
            wave["mob"] = [mob for mob in wave["mob"] if mob]
            if round_["round"] == 32:
                # Restore the authored PL meteor spawns lost to a typo in the legacy table.
                for mob in wave["mob"]:
                    if (mob["id"] == "nether/ashes/meteor/0" and "spawner" not in mob
                            and mob.get("spanwer") == "magma"):
                        mob["spawner"] = mob.pop("spanwer")
    return rounds


def export_portal_motion(creatures, rounds, destination):
    ids = sorted({mob["id"] for row in rounds for wave in row["wave"] for mob in wave["mob"] if "spawner" in mob})
    ranges = {}
    for mob_id in ids:
        current = mob_id
        seen = set()
        while current not in seen:
            seen.add(current)
            source = creatures / (current + ".mcfunction")
            if not source.is_file():
                break
            body = source.read_text(encoding="utf-8-sig")
            minimum = re.search(r'zombie\.portalmotion_min (\d+)[ \t]*$', body, re.MULTILINE)
            maximum = re.search(r'zombie\.portalmotion_max (\d+)[ \t]*$', body, re.MULTILINE)
            if minimum and maximum and '"portalmotion"' in body:
                ranges[mob_id] = [int(minimum[1]), int(maximum[1])]
                break
            wrapped = re.search(r'^function zombie:zombie/([^\s]+)', body, re.MULTILINE)
            if not wrapped:
                break
            current = wrapped[1]
    rows = ['  ' + json.dumps(mob_id) + ': ' + json.dumps(bounds) for mob_id, bounds in ranges.items()]
    with destination.open('x', encoding='utf-8', newline='\n') as output:
        output.write('{\n' + ',\n'.join(rows) + '\n}\n')
    print(f"Extracted {len(ranges)} portal launch ranges")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    parser.add_argument("--portal-motion", type=Path, help="also export the authored PL monster launch ranges")
    parser.add_argument("--creatures", type=Path, help="old zombie/function/zombie folder for --portal-motion")
    args = parser.parse_args()
    if (args.portal_motion is None) != (args.creatures is None):
        parser.error("--portal-motion and --creatures must be supplied together")
    if args.source.resolve(strict=True) == args.destination.resolve():
        parser.error("The source remains read-only")
    rounds = load_rounds(args.source)
    with args.destination.open("x", encoding="utf-8", newline="\n") as output:
        output.write("[\n")
        for index, round_ in enumerate(rounds):
            wave_rows = ["    " + json.dumps(wave, ensure_ascii=False, separators=(",", ":")) for wave in round_["wave"]]
            suffix = "," if index + 1 < len(rounds) else ""
            output.write(f'  {{"round":{round_["round"]},"wave":[\n' + ",\n".join(wave_rows) + f"\n  ]}}{suffix}\n")
        output.write("]\n")
    print(f"Extracted {len(rounds)} rounds and {sum(len(r['wave']) for r in rounds)} waves")
    if args.portal_motion is not None:
        export_portal_motion(args.creatures, rounds, args.portal_motion)


if __name__ == "__main__":
    main()
