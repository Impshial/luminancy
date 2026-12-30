"""Generate the closed Pylon and both moving-renderer meshes from the same surfaces."""
import json
from pathlib import Path

MODELS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/luminancy/models/block'
TEXTURES = {"stone": "luminancy:block/pylon_side", "trim": "luminancy:block/pylon_plate",
            "inset": "luminancy:block/pylon_inner", "particle": "#stone"}
STONE = ("stone", [0, 0, 16, 2.5])
DARK = ("stone", [0, 13, 16, 16])
GOLD = ("trim", [0, 1, 16, 2])
TOP = ("inset", [0, 0, 16, 16])


def box(lo, hi, side, up=None, down=None):
    faces = dict.fromkeys(("north", "east", "south", "west"), side)
    faces.update(up=up, down=down)
    return {"from": lo, "to": hi, "faces": {
        name: {"texture": "#" + spec[0], "uv": spec[1]} for name, spec in faces.items() if spec}}


def step(width, bottom, top, side=STONE, up=None, down=None):
    a = (16 - width) / 2
    return box([a, bottom, a], [16-a, top, 16-a], side, up, down)


def body(opened):
    # Only the wider of two meeting steps owns the horizontal face at their join.
    yield step(16, 0, 1.25, STONE, TOP, TOP)
    yield step(13, 1.25, 2.5, STONE, TOP)
    yield step(9.5, 2.5, 3, DARK, TOP)
    yield step(8.5, 3, 3.5, GOLD, DARK)
    yield step(6, 3.5, 9, ("stone", [2, 4.5, 8, 10.5]))
    # Each rib overlaps the core internally. Only the collars close their ends.
    rib = ("stone", [0, 4.5, 1.5, 10.5])
    for x in (4, 10.5):
        for z in (4, 10.5):
            yield box([x, 3.5, z], [x+1.5, 9, z+1.5], rib)
        yield box([x, 3.5, 7.25], [x+1.5, 9, 8.75], rib)
        yield box([7.25, 3.5, x], [8.75, 9, x+1.5], rib)
    yield step(8.5, 9, 9.5, GOLD, down=DARK)
    yield step(10, 9.5, 10, DARK, down=DARK)
    yield step(13, 10, 10.5, STONE, down=DARK)
    # The existing live status ribbon spans the full perimeter at 10.88.
    yield step(16, 10.5, 11.5, ("stone", [0, 2.5, 16, 4.5]), TOP, TOP)
    yield step(13, 11.5, 12, DARK, TOP if opened else None)


def cap(opened):
    yield step(13, 12, 13, DARK, down=TOP if opened else None)
    yield step(14, 13, 13.5, GOLD, down=DARK)
    yield step(14, 13.5, 16, ("stone", [0, 10.5, 16, 13]), TOP)


def write(name, elements):
    rows = [json.dumps(element) for element in elements]
    model = '{"parent": "minecraft:block/block",\n "textures": ' + json.dumps(TEXTURES)
    model += ',\n "elements": [\n  ' + ',\n  '.join(rows) + '\n ]}\n'
    (MODELS / (name + '.json')).write_text(model, encoding='utf8')


if __name__ == '__main__':
    write('pylon', [*body(False), *cap(False)])
    write('pylon_body', body(True))
    write('pylon_cap', cap(True))
