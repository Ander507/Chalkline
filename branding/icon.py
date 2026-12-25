"""Draws the Chalkline icon from scratch and writes every size. Needs Pillow and numpy.   python branding/icon.py"""
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).parent
S = 2048
random.seed(507)
np.random.seed(507)


def layer():
    return Image.new("RGBA", (S, S), (0, 0, 0, 0))


def chalk(points, width, color, rough):
    """A stroke with a slightly uneven edge. Roughness 0 is a clean line, for the small sizes."""
    mask = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(mask)
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        n = int(math.hypot(x1 - x0, y1 - y0) / 7)
        for i in range(n + 1):
            t = i / n
            r = width / 2 * (1 + rough * (random.random() - 0.5))
            x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t
            d.ellipse((x - r, y - r, x + r, y + r), fill=255)
    if rough:
        grain = Image.fromarray(np.random.randint(0, 256, (S // 10, S // 10), np.uint8)).resize((S, S), Image.BICUBIC)
        holes = grain.point(lambda v: 0 if v < 30 else 255).filter(ImageFilter.GaussianBlur(2))
        mask = Image.composite(mask, Image.new("L", (S, S), 0), holes)
    out = Image.new("RGBA", (S, S), color + (0,))
    out.putalpha(mask)
    return out


def draw(small):
    cx, top, w, h = S * 0.46, S * 0.08, S * 0.385, S * 0.222
    side = S * 0.41
    a = (cx, top)
    b = (cx + w, top + h)
    c = (cx, top + 2 * h)
    d = (cx - w, top + h)
    e, f, g = (b[0], b[1] + side), (c[0], c[1] + side), (d[0], d[1] + side)
    img = layer()
    p = ImageDraw.Draw(img)
    p.polygon([a, b, c, d], fill=(74, 82, 94, 255))
    p.polygon([d, c, f, g], fill=(45, 50, 59, 255))
    p.polygon([b, c, f, e], fill=(30, 34, 41, 255))
    width, rough = (112, 0) if small else (66, 0.34)
    white = (248, 250, 252)
    # A dark rim keeps the white outline visible on a white page
    img = Image.alpha_composite(chalk([a, b, e, f, g, d, a], width + 64, (16, 17, 19), 0), img)
    img = Image.alpha_composite(img, chalk([a, b, e, f, g, d, a], width, white, rough))
    img = Image.alpha_composite(img, chalk([d, c, b], width, white, rough))
    img = Image.alpha_composite(img, chalk([c, f], width, white, rough))
    # The piece of chalk in front of the lower right corner, drawing the edge it lies on
    stick = layer()
    p = ImageDraw.Draw(stick)
    L, R = S * 0.44, S * (0.092 if small else 0.07)
    x, y = S * 0.5, S * 0.5
    edge = S * 0.02
    p.rounded_rectangle((x - L / 2 - edge, y - R - edge, x + L / 2 + edge, y + R + edge), R * 0.55, fill=(16, 17, 19, 255))
    p.rounded_rectangle((x - L / 2, y - R, x + L / 2, y + R), R * 0.45, fill=(34, 211, 238, 255))
    p.rectangle((x - L / 2 + R * 0.4, y - R * 0.62, x + L / 2 - R * 0.5, y - R * 0.18), fill=(150, 238, 251, 255))
    p.rectangle((x - L / 2 + R * 0.4, y + R * 0.45, x + L / 2 - R * 0.5, y + R * 0.95), fill=(14, 158, 182, 255))
    stick = stick.rotate(-48, Image.BICUBIC)
    moved = layer()
    moved.paste(stick, (int(S * 0.25), int(S * 0.26)))
    return Image.alpha_composite(img, moved)


big, small = draw(False), draw(True)
out = HERE / "icon"
out.mkdir(exist_ok=True)
for size in (16, 32, 48, 64, 128, 256, 512, 1024):
    source = small if size <= 48 else big
    source.resize((size, size), Image.LANCZOS).save(out / f"icon-{size}.png", optimize=True)
Image.open(out / "icon-128.png").save(HERE.parent / "minecraft/src/main/resources/assets/chalkline/icon.png", optimize=True)
small.resize((48, 48), Image.LANCZOS).save(HERE / "favicon.ico", sizes=[(16, 16), (32, 32), (48, 48)])
