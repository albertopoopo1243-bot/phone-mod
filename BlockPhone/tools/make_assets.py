"""Generates the phone's 3D item model, textures and a preview render of the model."""
import json, sys
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/blockphone"

# name -> (atlas x, atlas y, w, h) in a 64x64 texture
REGIONS = {
    "frame": (0, 0, 16, 16), "back": (16, 0, 16, 32), "screen": (32, 0, 14, 30),
    "bump": (0, 16, 8, 8), "lens": (8, 16, 4, 4), "button": (0, 24, 4, 4), "flash": (4, 24, 4, 4),
}

def texture():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    def fill(name, color):
        x, y, w, h = REGIONS[name]
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=color)
        return x, y, w, h
    x, y, w, h = fill("frame", (38, 39, 45))
    for i in range(0, w, 4):
        d.line([x + i, y, x + i, y + h - 1], fill=(48, 49, 57))
    x, y, w, h = fill("back", (28, 29, 35))
    for r in range(h):
        d.line([x, y + r, x + w - 1, y + r], fill=(24 + r // 3, 25 + r // 3, 31 + r // 2))
    for p in [(7, 14), (8, 14), (7, 15), (8, 15), (7, 16), (9, 14), (9, 16)]:  # little logo
        d.point((x + p[0], y + p[1]), fill=(120, 225, 215))
    x, y, w, h = fill("screen", (10, 11, 18))
    for r in range(h):
        d.line([x, y + r, x + w - 1, y + r], fill=(30 - r // 2, 24 + r, 70 + r))
    d.rectangle([x + 5, y + 1, x + 8, y + 1], fill=(0, 0, 0))
    for i, c in enumerate([(47, 191, 91), (155, 81, 224), (58, 130, 247)]):
        d.rectangle([x + 2 + i * 4, y + 12, x + 3 + i * 4, y + 13], fill=c)
    d.line([x + 4, y + 28, x + 9, y + 28], fill=(220, 220, 220))
    fill("bump", (44, 45, 53))
    x, y, w, h = fill("lens", (60, 62, 74))
    d.rectangle([x + 1, y + 1, x + 2, y + 2], fill=(10, 14, 32))
    d.point((x + 1, y + 1), fill=(90, 150, 230))
    fill("button", (70, 72, 82))
    fill("flash", (250, 230, 160))
    return img

def uv(name):
    x, y, w, h = REGIONS[name]
    return [x / 4, y / 4, (x + w) / 4, (y + h) / 4]

def box(frm, to, tex="frame", **faces):
    out = {"from": frm, "to": to, "faces": {}}
    for side in ("north", "south", "east", "west", "up", "down"):
        out["faces"][side] = {"uv": uv(faces.get(side, tex)), "texture": "#phone"}
    return out

def model():
    elements = [
        # body in three slabs so the corners read as rounded
        box([4.75, 0, 7.6], [11.25, 16, 8.4], north="back"),
        box([4.3, 0.25, 7.6], [4.75, 15.75, 8.4]),
        box([11.25, 0.25, 7.6], [11.7, 15.75, 8.4]),
        box([4, 0.75, 7.65], [4.3, 15.25, 8.35]),
        box([11.7, 0.75, 7.65], [12, 15.25, 8.35]),
        # glass, slightly proud of the frame
        box([4.4, 0.45, 8.4], [11.6, 15.55, 8.45], south="screen"),
        # camera island, lenses and flash on the back
        box([8.0, 11.8, 7.3], [11.3, 15.3, 7.6], "bump"),
        box([9.9, 13.8, 7.1], [11.0, 14.9, 7.3], "lens"),
        box([9.9, 12.2, 7.1], [11.0, 13.3, 7.3], "lens"),
        box([8.4, 13.0, 7.1], [9.5, 14.1, 7.3], "lens"),
        box([8.6, 12.2, 7.2], [9.2, 12.7, 7.3], "flash"),
        # side buttons
        box([12, 10.2, 7.8], [12.2, 12.4, 8.2], "button"),
        box([3.8, 11.2, 7.8], [4, 12.6, 8.2], "button"),
        box([3.8, 9.4, 7.8], [4, 10.8, 8.2], "button"),
    ]
    glass = elements[5]["faces"]
    elements[5]["faces"] = {"south": glass["south"]}  # only the front of the glass is ever seen
    return {
        "textures": {"phone": "blockphone:item/phone", "particle": "blockphone:item/phone"},
        "gui_light": "front",
        "elements": elements,
        "display": {
            "gui": {"rotation": [10, -20, 0], "scale": [0.95, 0.95, 0.95]},
            "ground": {"translation": [0, 2, 0], "scale": [0.45, 0.45, 0.45]},
            "fixed": {"rotation": [0, 180, 0]},
            "thirdperson_righthand": {"translation": [0, 3, 1], "scale": [0.5, 0.5, 0.5]},
            "firstperson_righthand": {"rotation": [0, -20, 0], "translation": [1, 2, 0], "scale": [0.55, 0.55, 0.55]},
        },
    }

def preview(m, tex, path):
    """Simple orthographic painter's-algorithm render: front and back views."""
    import math
    canvas = Image.new("RGB", (900, 700), (110, 118, 131))
    d = ImageDraw.Draw(canvas)
    faces = {
        "north": [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)],
        "south": [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)],
        "west": [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)],
        "east": [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)],
        "up": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)],
    }
    shade = {"north": .95, "south": 1, "west": .7, "east": .8, "up": 1.2}
    winding = 1
    for yaw, ox in ((-28, 250), (180 - 28, 650)):
        a, b = math.radians(yaw), math.radians(12)
        quads = []
        for n, e in enumerate(m["elements"]):
            for side, corners in faces.items():
                if side not in e["faces"]:
                    continue
                u0, v0, u1, v1 = [t * 4 for t in e["faces"][side]["uv"]]
                pts = [[e["to" if c[i] else "from"][i] - 8 for i in range(3)] for c in corners]
                cols, rows = 12, 24
                for i in range(cols):
                    for j in range(rows):
                        quad = []
                        for s, t in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)):
                            s, t = s / cols, t / rows
                            p = [(pts[0][k] * (1 - s) + pts[1][k] * s) * (1 - t)
                                 + (pts[3][k] * (1 - s) + pts[2][k] * s) * t for k in range(3)]
                            x, y, z = p
                            x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
                            y, z = y * math.cos(b) - z * math.sin(b), y * math.sin(b) + z * math.cos(b)
                            quad.append((ox + x * 36, 350 - y * 36, z))
                        px = tex.getpixel((int(u0 + (u1 - u0) * (i + .5) / cols), int(v0 + (v1 - v0) * (j + .5) / rows)))
                        color = tuple(min(255, int(c * shade[side])) for c in px[:3])
                        area = sum(quad[k][0] * quad[(k + 1) % 4][1] - quad[(k + 1) % 4][0] * quad[k][1] for k in range(4))
                        if area * winding > 0:  # skip faces that point away
                            quads.append((sum(q[2] for q in quad) / 4 + n * 0.25, [(q[0], q[1]) for q in quad], color))
        for _, q, color in sorted(quads, key=lambda t: t[0]):
            d.polygon(q, fill=color)
    canvas.save(path)

if __name__ == "__main__":
    (ASSETS / "textures/item").mkdir(parents=True, exist_ok=True)
    (ASSETS / "models/item").mkdir(parents=True, exist_ok=True)
    tex = texture()
    tex.save(ASSETS / "textures/item/phone.png")
    tex.crop((32, 0, 46, 30)).resize((64, 128), Image.NEAREST).save(ASSETS / "icon.png")
    m = model()
    (ASSETS / "models/item/phone.json").write_text(json.dumps(m, indent=1))
    if len(sys.argv) > 1:
        preview(m, tex, sys.argv[1])
