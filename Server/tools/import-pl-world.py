"""Export the old PL terrain for the Java server. Requires nbtlib==2.0.4."""

import argparse
import io
import struct
import tempfile
import time
import zlib
from pathlib import Path

import nbtlib as nbt
from importlib.util import module_from_spec, spec_from_file_location

# The lobby exporter owns the shared Anvil reader. PL has different cleanup rules.
_reader_spec = spec_from_file_location("fzb_lobby_import", Path(__file__).with_name("import-lobby-world.py"))
_reader = module_from_spec(_reader_spec)
_reader_spec.loader.exec_module(_reader)
SECTOR = _reader.SECTOR
DATA_VERSION = _reader.DATA_VERSION
# Main room, adjacent phase arena, tall floor sources, and the complete R40 branch build.
CHUNK_X = range(17, 28)
CHUNK_Z = range(7, 21)
# The 6a closed gate template extends one column of blocks to X=448.
CHUNKS = ((28, 15),) + tuple((x, z) for z in CHUNK_Z for x in CHUNK_X)


def clean_chunk(chunk, x, z):
    if (chunk["xPos"], chunk["zPos"], chunk["DataVersion"], str(chunk["Status"])) != (
        x, z, DATA_VERSION, "minecraft:full"
    ):
        raise ValueError(f"Chunk {x}, {z} is not a full 1.21.8 chunk")

    # The source overworld is 2096 blocks tall. Verify the discarded padding is empty.
    for section in chunk["sections"]:
        if -4 <= section["Y"] <= 19 or "block_states" not in section:
            continue
        for entry in section["block_states"]["palette"]:
            if str(entry["Name"]) not in {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}:
                raise ValueError(f"PL contains blocks outside vanilla height at {x}, {section['Y']}, {z}")
    chunk["sections"] = nbt.List[nbt.Compound](
        section for section in chunk["sections"] if -5 <= section["Y"] <= 20
    )
    post_processing = chunk["PostProcessing"]
    chunk["PostProcessing"] = type(post_processing)(post_processing[:24])
    for key in ("Heightmaps", "isLightOn", "blending_data"):
        chunk.pop(key, None)
    for key in ("block_ticks", "fluid_ticks"):
        chunk[key] = nbt.List[nbt.Compound]()
    for block in chunk["block_entities"]:
        if str(block["id"]) == "minecraft:command_block":
            if str(block.get("Command", "")):
                raise ValueError(f"Review the command block at {block['x']}, {block['y']}, {block['z']}")
            for key in ("LastExecution", "LastOutput", "SuccessCount", "UpdateLastExecution"):
                block.pop(key, None)
            for key in ("auto", "powered", "conditionMet", "TrackOutput"):
                block[key] = nbt.Byte(0)


def export_region(source, destination):
    slots = sorted(x + 32 * z for x, z in CHUNKS)
    header = bytearray(2 * SECTOR)
    timestamp = int(time.time())
    sector = 2
    with destination.open("wb") as output:
        output.seek(2 * SECTOR)
        for slot, chunk in _reader.read_chunks(source, slots):
            clean_chunk(chunk, slot % 32, slot // 32)
            buffer = io.BytesIO()
            chunk.write(buffer)
            packed = zlib.compress(buffer.getvalue())
            entry = struct.pack(">IB", len(packed) + 1, 2) + packed
            sectors = (len(entry) + SECTOR - 1) // SECTOR
            if sectors > 255:
                raise ValueError(f"Exported slot {slot} is too large")
            struct.pack_into(">I", header, slot * 4, (sector << 8) | sectors)
            struct.pack_into(">I", header, SECTOR + slot * 4, timestamp)
            output.write(entry.ljust(sectors * SECTOR, b"\0"))
            sector += sectors
        output.seek(0)
        output.write(header)


def export_level(source, destination):
    original = nbt.load(source)["Data"]
    if original["DataVersion"] != DATA_VERSION:
        raise ValueError("Expected a Minecraft 1.21.8 level.dat")
    data = nbt.Compound({key: original[key] for key in ("Version", "DataVersion", "WorldGenSettings", "version", "GameRules")})
    data.update({
        "LevelName": nbt.String("PL"),
        "DataPacks": nbt.Compound({
            "Enabled": nbt.List[nbt.String](["vanilla"]), "Disabled": nbt.List[nbt.String]()
        }),
        "SpawnX": nbt.Int(300), "SpawnY": nbt.Int(92), "SpawnZ": nbt.Int(168),
        "SpawnAngle": nbt.Float(180), "initialized": nbt.Byte(1),
        "GameType": nbt.Int(2), "Difficulty": nbt.Byte(2), "DayTime": nbt.Long(18000),
        "DragonFight": nbt.Compound(),
    })
    nbt.File({"Data": data}, gzipped=True).save(destination)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="original FZB world directory (read-only)")
    parser.add_argument("destination", type=Path, help="new world directory")
    args = parser.parse_args()
    source, destination = args.source.resolve(strict=True), args.destination.resolve()
    if destination.exists() or destination.is_relative_to(source):
        parser.error("destination must be new and outside the source world")
    destination.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="pl-import-", dir=destination.parent) as staging:
        world = Path(staging) / "world"
        (world / "region").mkdir(parents=True)
        export_level(source / "level.dat", world / "level.dat")
        export_region(source / "region/r.0.0.mca", world / "region/r.0.0.mca")
        world.rename(destination)
    print(f"PL map: {len(CHUNKS)} chunks exported to {destination}")


if __name__ == "__main__":
    main()
