"""Export the four FZB lobbies as a clean Minecraft 1.21.8 world (requires nbtlib==2.0.4)."""

import argparse
import gzip
import io
import struct
import tempfile
import time
import zlib
from collections import defaultdict
from pathlib import Path

import nbtlib as nbt

SECTOR = 4096
DATA_VERSION = 4440
# All four builds (including their shared enclosure), but not the game or settings rooms.
CHUNK_X = range(0, 81)
CHUNK_Z = range(31, 52)


def read_chunks(path, slots):
    with path.open("rb") as region:
        header = region.read(SECTOR)
        for slot in slots:
            location = int.from_bytes(header[slot * 4:slot * 4 + 4], "big")
            sector, count = location >> 8, location & 255
            if sector < 2 or not count:
                raise ValueError(f"{path}: lobby chunk slot {slot} is missing")
            region.seek(sector * SECTOR)
            size, compression = struct.unpack(">IB", region.read(5))
            if size < 1 or size + 4 > count * SECTOR:
                raise ValueError(f"{path}: invalid size or external chunk at slot {slot}")
            raw = region.read(size - 1)
            if compression == 2:
                raw = zlib.decompress(raw)
            elif compression == 1:
                raw = gzip.decompress(raw)
            elif compression != 3:
                raise ValueError(f"{path}: unsupported compression {compression} at slot {slot}")
            yield slot, nbt.File.parse(io.BytesIO(raw))


def clean_chunk(chunk, x, z):
    if (chunk["xPos"], chunk["zPos"], chunk["DataVersion"], str(chunk["Status"])) != (
        x, z, DATA_VERSION, "minecraft:full"
    ):
        raise ValueError(f"Chunk {x}, {z} is not a full 1.21.8 chunk")

    # The old world has a taller dimension; all lobby builds fit the vanilla height.
    chunk["sections"] = nbt.List[nbt.Compound](
        section for section in chunk["sections"] if -5 <= section["Y"] <= 20
    )
    post_processing = chunk["PostProcessing"]
    chunk["PostProcessing"] = type(post_processing)(post_processing[:24])
    chunk["block_entities"] = nbt.List[nbt.Compound]()
    for key in ("block_ticks", "fluid_ticks"):
        chunk[key] = nbt.List[nbt.Compound]()
    for key in ("blending_data", "Heightmaps", "isLightOn"):
        chunk.pop(key, None)


def export_region(source, destination, region_x, region_z, slots):
    timestamp = int(time.time())
    header = bytearray(2 * SECTOR)
    offset = 2
    with destination.open("wb") as output:
        output.seek(2 * SECTOR)
        for slot, chunk in read_chunks(source, sorted(slots)):
            clean_chunk(chunk, region_x * 32 + slot % 32, region_z * 32 + slot // 32)
            buffer = io.BytesIO()
            chunk.write(buffer)
            packed = zlib.compress(buffer.getvalue())
            entry = struct.pack(">IB", len(packed) + 1, 2) + packed
            sectors = (len(entry) + SECTOR - 1) // SECTOR
            if sectors > 255:
                raise ValueError(f"{source}: exported slot {slot} is too large")
            struct.pack_into(">I", header, slot * 4, (offset << 8) | sectors)
            struct.pack_into(">I", header, SECTOR + slot * 4, timestamp)
            output.write(entry.ljust(sectors * SECTOR, b"\0"))
            offset += sectors
        output.seek(0)
        output.write(header)


def export_level(source, destination):
    original = nbt.load(source)["Data"]
    if original["DataVersion"] != DATA_VERSION:
        raise ValueError("Expected an original Minecraft 1.21.8 level.dat")

    # Copy only world-generation settings, not Player, saved commands, packs, or server state.
    data = nbt.Compound({key: original[key] for key in ("Version", "DataVersion", "WorldGenSettings", "version")})
    data.update({
        "LevelName": nbt.String("ZB Lobby"),
        "DataPacks": nbt.Compound({
            "Enabled": nbt.List[nbt.String](["vanilla"]), "Disabled": nbt.List[nbt.String]()
        }),
        "SpawnX": nbt.Int(161), "SpawnY": nbt.Int(101), "SpawnZ": nbt.Int(660),
        "SpawnAngle": nbt.Float(0), "initialized": nbt.Byte(1),
        "GameType": nbt.Int(2), "Difficulty": nbt.Byte(0), "DayTime": nbt.Long(18000),
        "DragonFight": nbt.Compound(),
        "GameRules": nbt.Compound({key: nbt.String(value) for key, value in {
            "doDaylightCycle": "false", "doWeatherCycle": "false", "spawnRadius": "0",
            "doMobSpawning": "false", "doFireTick": "false", "randomTickSpeed": "0",
        }.items()}),
    })
    nbt.File({"Data": data}, gzipped=True).save(destination)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="original FZB world directory (read-only)")
    parser.add_argument("destination", type=Path, help="new world directory (must not already exist)")
    args = parser.parse_args()
    source, target = args.source.resolve(strict=True), args.destination.resolve()
    if target.exists() or target.is_relative_to(source):
        parser.error("destination must be a new directory outside the original world")

    regions = defaultdict(list)
    for z in CHUNK_Z:
        for x in CHUNK_X:
            regions[x // 32, z // 32].append((z % 32) * 32 + x % 32)

    with tempfile.TemporaryDirectory(prefix=".lobby-import-", dir=target.parent) as folder:
        stage = Path(folder) / "world"
        (stage / "region").mkdir(parents=True)
        for (rx, rz), slots in sorted(regions.items()):
            name = f"r.{rx}.{rz}.mca"
            export_region(source / "region" / name, stage / "region" / name, rx, rz, slots)
        export_level(source / "level.dat", stage / "level.dat")
        stage.rename(target)
    print(f"Exported {len(CHUNK_X) * len(CHUNK_Z)} chunks in {len(regions)} regions to {target}")


if __name__ == "__main__":
    main()
