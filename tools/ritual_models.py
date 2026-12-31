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
    model(glyph, "ritual_platform", [part([0, 0, 0], [16, 16, 16], "ritual_platform", top=glyph)])


def altar(rank):
    name = ("" if rank == "novice" else rank + "_") + "imbuement_altar"
    top = "altar_top_" + rank
    pieces = [part([0, 0, 0], [16, 8, 16], "foundation_top", uv=[0, 8, 16, 16])]

    def box(x, y, z, dx, dy, dz, material="foundation_top", uv=None):
        b = part([x, y, z], [x + dx, y + dy, z + dz], material)
        if uv:
            for face in b["faces"].values():
                face["uv"] = uv
        pieces.append(b)
        return b

    def band(inset, y):
        box(inset, y, inset, 16 - 2 * inset, 1, 16 - 2 * inset, top, [1.5, 0, 2.5, .5])

    def pillars(offset, size, y, height, material, uv):
        for x in (offset, 16 - offset - size):
            for z in (offset, 16 - offset - size):
                box(x, y, z, size, height, size, material, uv)

    def gems(inset, y, size, height, uv):
        for pos in (inset, 16 - inset - size):
            box(pos, y, 8 - size/2, size, height, size, top, uv)
            box(8 - size/2, y, pos, size, height, size, top, uv)

    lid = 14
    if rank == "novice":
        # The existing side sprite has a centered eight-pixel ornamental strip.
        box(0, 8, 0, 16, 8, 16, "altar_side", [0, 4, 16, 12])
    elif rank == "master":
        box(0, 8, 0, 16, 1, 16, top, [0, 3, 16, 4])
        pillars(0, 3, 9, 2, "altar_side", [2, 2, 5, 4])
        pillars(1, 1, 11, 1, top, [.5, .5, 1, 1])
        # One rotated crystal per open face. Different cuts catch different highlights.
        for axis in ("z", "x"):
            for depth in (1.8, 14.2):
                pivot = [8, 11.25, depth] if axis == "z" else [depth, 11.25, 8]
                for offset, uv in ((-.68, [.5, 1, 1, 1.5]), (.68, [1, .5, 1.5, 1])):
                    x, y, z = pivot
                    if axis == "z":
                        gem = box(x-1.36, y+offset-.68, z-.95, 2.72, 1.36, 1.9, top, uv)
                    else:
                        gem = box(x-.95, y+offset-.68, z-1.36, 1.9, 1.36, 2.72, top, uv)
                    gem["rotation"] = dict(axis=axis, angle=45, origin=pivot)
                x, y, z = pivot
                size = [1.25, 1.25, 2] if axis == "z" else [2, 1.25, 1.25]
                gem = box(x-size[0]/2, y-.625, z-size[2]/2, *size, top, [.5, .5, 1, 1])
                gem["rotation"] = dict(axis=axis, angle=45, origin=pivot)
        band(0, 14)
        lid = 15
    else:
        if rank == "apprentice":
            band(1, 8)
            band(1, 13)
            inset = 2
        elif rank == "adept":
            for y in (8, 13):
                pillars(0, 3, y, 1, top, [1.5, 0, 2.5, .5])
            pillars(.25, 2.5, 9, 4, "altar_side", [1, 0, 4, 4])
            inset = 3
        else:
            band(0, 8)
            band(0, 14)
            pillars(1, 2, 9, 5, top, [1.5, 0, 2, .5])
            lid, inset = 15, 3
        y = 8 if rank == "adept" else 9
        box(inset, y, inset, 16-2*inset, lid-y-(rank=="apprentice"), 16-2*inset, "altar_side", [2, 0, 14, 4])
        gems(inset-.125, 10, 3, 3, [1, .5, 1.5, 1])
        gems(inset-.25, 11, 2, 1, [.5, .5, 1, 1])
        if rank == "expert":
            for a in (4, 11):
                for b in (2.95, 12.8):
                    box(a, 9, b, 1, 5, .25, top, [1, .5, 1.5, 1])
                    box(b, 9, a, .25, 5, 1, top, [1, .5, 1.5, 1])
    if rank != "novice":
        box(0, lid, 0, 16, 16-lid, 16, "altar_side", [0, 2, 16, 18-lid])
    pieces[-1]["faces"]["up"] = {"texture": "#" + top, "uv": [0, 0, 16, 16]}
    model(name, "altar_side", pieces)
    path = "luminancy:block/" + name
    for folder, content in (("blockstates", {"variants": {"": {"model": path}}}), ("models/item", {"parent": path})):
        (ROOT.parents[1] / folder / (name + ".json")).write_text(json.dumps(content, indent=2) + chr(10), encoding="utf-8")


for rank in ("novice", "apprentice", "adept", "expert", "master"):
    altar(rank)
model("ring_foundation", "foundation_side", [
    part([0, 0, 0], [16, 8, 16], "foundation_side", "foundation_top", "foundation_top", uv=[0, 0, 16, 8])])
# The Pylon's per-face UVs and separate gold trim are maintained in block/pylon*.json.
# The Artisan's Bench is generated by machine_models.py.
