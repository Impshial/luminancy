"""Bake the two halves, complete bench item and north-facing Athanor."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/luminancy"


def write(path, data):
    (ROOT / (path + ".json")).write_text(json.dumps(data, indent=2) + "\n", encoding="utf8")


class Model:
    def __init__(self):
        self.parts = []

    def box(self, material, x, y, z, X, Y, Z, *, turn=None, ends=None):
        self.parts.append((material, [x, y, z], [X, Y, Z], turn, ends))

    def bake(self, path, offset=0, display=None):
        textures, parts = {}, []
        for mat, start, end, turn, ends in self.parts:
            faces = {}
            for side in ("up", "down", "north", "east", "south", "west"):
                name = ends if ends and side in ("east", "west") else mat
                textures[name] = ("minecraft:block/" + name if name.endswith("_wool")
                                  else "luminancy:block/workshop/" + name)
                face = {"texture": "#" + name}
                if name in ("cloth", "roll"):
                    face.update(tintindex=0, uv=[0, 0, 16, 16])
                elif offset == -8 or turn:
                    face["uv"] = [0, 0, 16, 16]
                faces[side] = face
            part = {"from": [start[0]+offset, *start[1:]], "to": [end[0]+offset, *end[1:]], "faces": faces}
            if turn:
                part["rotation"] = dict(origin=[turn[0]+offset, 13, turn[1]], axis="y", angle=turn[2])
            parts.append(part)
        textures["particle"] = textures["stone" if "stone" in textures else "oak"]
        if "stone" in textures:
            textures["fire"] = "luminancy:block/workshop/fire"
        model = dict(parent="minecraft:block/block", textures=textures)
        if display:
            model["display"] = display
        # Keep each cuboid together so reviews can follow the cuts.
        data = json.dumps(model, indent=2)[:-2] + ',\n  "elements": [\n'
        data += ",\n".join("    " + json.dumps(part, separators=(",", ":")) for part in parts)
        (ROOT / ("models/" + path + ".json")).write_text(data + "\n  ]\n}\n", encoding="utf8")


def bench():
    left, right = Model(), Model()
    for side, x, legs in ((left, 0, (0.5, 14)), (right, 16, (29.5,))):
        box = side.box
        box("oak", x, 11, 0, x+16, 13, 15.5)
        box("joinery", x, 10.5, .6, x+16, 11, 15)
        box("oak", x, 1.5, 1.5, x+16, 2.8, 14)
        for leg in legs:
            for z in (1, 13):
                box("leg", leg, 0, z, leg+2, 10.5, z+2)
        box("leg", x, 2.8, 1.3, x+16, 4, 2.5)
    b = left.box
    b("cloth", 2, 13, 4, 15, 13.18, 15.6)
    b("cloth", 2, 12.3, 15.5, 15, 13.18, 15.75)
    b("cloth", 5, 8.4, 15.51, 10.5, 12.3, 15.83)
    b("cloth", 5.7, 7.8, 15.51, 9.8, 8.4, 15.83)
    for x, y in ((7.4, 9), (7.4, 10.5), (6.65, 9.75), (8.15, 9.75)):
        b("white_wool", x, y, 15.83, x+.65, y+.65, 15.9)
    b("cloth", 4, 13.18, 1.5, 15, 16, 4.6, ends="roll")
    b("cloth", 4.05, 13.7, 4.6, 14.95, 15.6, 4.95)
    b("cloth", 4.05, 13.7, 1.15, 14.95, 15.6, 1.5)
    for y in (13, 15.45):
        b("brass", .6, y, 4.7, 3.2, y+.45, 7.3)
    b("white_wool", .95, 13.45, 5, 2.85, 15.45, 7)
    for i, color in enumerate(("lime", "blue", "red")):
        b(color+"_wool", 6+i*.2, 2.8+i, 5, 13.5, 3.8+i, 13.8-i*.3)
    b = right.box
    b("leg", 18, 2.8, 4.5, 28, 6.1, 13)
    b("joinery", 18.4, 3.1, 13, 27.6, 5.9, 13.25)
    b("oak", 18.8, 3.5, 13.25, 27.2, 5.5, 13.55)
    b("brass", 22.5, 4, 13.55, 23.5, 5, 14.3)
    b("oak", 16.5, 13, 1.5, 31, 13.1, 14.8)
    b("leg", 17, 13.1, 13.6, 30.5, 13.2, 14.8)
    for i in range(13):
        b("brass", 17.25+i, 13.2, 13.75 if i%4==0 else 14.15, 17.5+i, 13.32, 14.8)
    for x in (21, 22.8):
        def shear(mat, x0, z0, x1, z1):
            b(mat, x0, 13.1, z0, x1, 13.54, z1, turn=(22.3, 8, -45))
        shear("steel", x, 7.1, x+.66, 11.4)
        shear("steel", x+.15, 11.4, x+.5, 12)
        for z in (4.1, 6.6):
            shear("grip", x-.54, z, x+1.2, z+.5)
        for dx in (-.54, .73):
            shear("grip", x+dx, 4.6, x+dx+.47, 6.6)
    shear("steel", 21.66, 7.1, 22.8, 7.85)
    b("brass", 22.3, 13.54, 7.25, 22.85, 13.77, 7.8)
    left.bake("block/vestments_bench_left")
    right.bake("block/vestments_bench_right", -16)
    left.parts += right.parts
    left.bake("item/vestments_bench", -8, {
        "gui": dict(rotation=[28, 210, 0], translation=[0, .5, 0], scale=[.425]*3),
        "firstperson_righthand": dict(rotation=[0, 205, 0], translation=[0, 0, 0], scale=[.3]*3),
        "firstperson_lefthand": dict(rotation=[0, 205, 0], translation=[0, 0, 0], scale=[.3]*3),
        "thirdperson_righthand": dict(rotation=[70, 210, 0], translation=[0, 2, 0], scale=[.26]*3)})
    write("blockstates/vestments_bench", {"variants": {
        f"facing={direction},right={flag}": dict(model="luminancy:block/vestments_bench_"+side, y=i*90)
        for i, direction in enumerate(("south", "west", "north", "east"))
        for flag, side in (("false", "left"), ("true", "right"))}})


def athanor():
    m = Model()
    b = m.box
    b("stone", .7, 0, .7, 15.3, 2.5, 15.3)
    b("stone", .7, 2.5, 6, 15.3, 8.5, 15.3)
    b("soot", 3.5, 2.5, 5.91, 12.5, 8.5, 6)
    b("stone", .7, 8.5, .7, 15.3, 12, 15.3)
    for x, end in ((.7, 3.5), (12.5, 15.3)):
        b("stone", x, 2.5, .7, end, 8.5, 6)
    b("iron", 3, 1.5, 0, 13, 2.5, .7)
    for x in (2.5, 12.5):
        b("iron", x, 2.5, 0, x+1, 8, .7)
    for x in (3.5, 11.5):
        b("iron", x, 7, 0, x+1, 8, 5.9)
    b("iron", 3.5, 8, 0, 12.5, 9, .7)
    b("iron", 4.5, 8, .7, 11.5, 8.5, 5.9)
    b("soot", 5, 12, 5, 11, 12.1, 11)
    for mat, x, y, end, Y in (("stone", .7, 12, 15.3, 15), ("rim", 4.2, 15, 11.8, 15.65)):
        b(mat, x, y, x, end, Y, 5)
        b(mat, x, y, 11, end, Y, end)
        for a, z in ((x, 5), (11, end)):
            b(mat, a, y, 5, z, Y, 11)
    for x in (.22, 13.12):
        for z in (.22, 13.12):
            for y in (0, 12.7):
                b("iron", x, y, z, x+2.66, y+3.05, z+2.66)
                x0, z0 = (0 if x<8 else 15.78), (0 if z<8 else 15.78)
                b("bolt", x0, y+1, z+.83, x0+.22, y+2, z+1.83)
                b("bolt", x+.83, y+1, z0, x+1.83, y+2, z0+.22)
                if y:
                    b("bolt", x+.83, 15.75, z+.83, x+1.83, 16, z+1.83)
    for side in range(4):
        def face(mat, x, y, z, X, Y, Z):
            for _ in range(side):
                x, z, X, Z = 16-Z, x, 16-z, X
            b(mat, x, y, z, X, Y, Z)
        if side:
            face("iron", 4, 4, .45, 12, 12, .7)
            for x in (4, 11.3):
                face("rim", x, 4, .1, x+.7, 12, .45)
            for y in (4, 11.3):
                face("rim", 4.7, y, .1, 11.3, y+.7, .45)
        y=8 if side else 11.3
        face("inlay", 6.6, y-1.4, .3, 9.4, y+1.4, .45 if side else .7)
        for dx, dy in ((-1, 0), (0, 1), (1, 0), (0, -1), (0, 0)):
            face("lumite" if dx or dy else "spark", 7.5+dx, y+dy-.5, .05, 8.5+dx, y+dy+.5, .3)
    m.bake("block/athanor")


if __name__ == "__main__":
    bench()
    athanor()
