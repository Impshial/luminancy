"""Write the shared ritual models. Coordinates and UVs use a 16-unit block."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/luminancy/models/block"
SIDES = ("north", "east", "south", "west")


def part(start, end, wall, top=None, base=None, *, uv=None, hide=()):
    faces = {}
    for f in (*SIDES, "up", "down"):
        if f in hide:
            continue
        texture = (top or wall) if f == "up" else (base or wall) if f == "down" else wall
        faces[f] = {"texture": "#" + texture}
        if uv:
            faces[f]["uv"] = uv if f in SIDES else [0, 0, 16, 16]
    return {"from": start, "to": end, "faces": faces}


def model(name, particle, pieces):
    textures = {f["texture"][1:] for box in pieces for f in box["faces"].values()}
    materials = {key: "luminancy:block/" + key for key in sorted(textures)}
    materials["particle"] = "luminancy:block/" + particle
    obj = dict(parent="minecraft:block/block", textures=materials, elements=pieces)
    # Keep one cuboid per line so the split model dimensions are easy to inspect.
    text = json.dumps(obj, indent=2).split('"elements": ')[0]
    text += '"elements": [\n    ' + ',\n    '.join(json.dumps(p) for p in pieces) + '\n  ]\n}\n'
    (ROOT / (name + ".json")).write_text(text, encoding="utf-8")


for glyph in ("ritual_cornerstone", "ritual_cornerstone_lit"):
    model(glyph, glyph, [part([0, 0, 0], [16, 16, 16], glyph)])
model("imbuement_altar", "altar_side", [
    part([0, 0, 0], [16, 16, 16], "altar_side", "altar_top", "foundation_top")])
model("ring_foundation", "foundation_side", [
    part([0, 0, 0], [16, 8, 16], "foundation_side", "foundation_top", "foundation_top", uv=[0, 0, 16, 8])])
for name, lo, hi in [("pylon", 0, 16), ("pylon_body", 0, 12), ("pylon_cap", 12, 16)]:
    uv = [0, 16-hi, 12, 16-lo]
    model(name, "pylon_side", [part([2, lo, 2], [14, hi, 14], "pylon_side",
          "pylon_plate" if hi == 16 else "pylon_inner", "pylon_inner", uv=uv)])
    model(name+"_glow", "pylon_seams", [part([1.99, lo, 1.99], [14.01, hi, 14.01],
          "pylon_seams", uv=uv, hide=("up", "down"))])

oak, copper, trim = "workshop/oak", "workshop/brass", "workshop/joinery"
pieces = [part([0, 13, 0], [16, 16, 16], trim, "artisan_top", oak),
          part([1, 4, 1], [15, 13, 15], "artisan_drawer", oak, oak,
               uv=[0, 0, 16, 16], hide=("up",)),
          part([1, 2, 1], [15, 4, 15], oak, hide=("up",))]
for x in (0, 12):
    for z in (0, 12):
        for lo, hi, material in [(0, 2, trim), (2, 4, copper), (4, 11, "workshop/leg"),
                                  (11, 13, copper)]:
            pieces.append(part([x, lo, z], [x+4, hi, z+4], material,
                               hide=("up", "down") if lo else ("up",)))
        pieces.append(part([x+1, 13, z+1], [x+3, 16.04, z+3], "workshop/bolt", hide=SIDES+("down",)))
model("artisans_bench", oak, pieces)
