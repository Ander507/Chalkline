"""Renders minecraft/src/main/resources/assets/chalkline/glyphs.txt to a contact sheet for review: python tools/glyph_sheet.py out.png"""
import sys
from PIL import Image, ImageDraw
gl = [g.strip("\n").split("\n") for g in open("minecraft/src/main/resources/assets/chalkline/glyphs.txt").read().split("@")[1:]]
S, C = 5, 11
W, H = 12 * S + 24, 12 * S + 26
img = Image.new("RGB", (C * W, ((len(gl) + C - 1) // C) * H), "#18181B")
d = ImageDraw.Draw(img)
for i, g in enumerate(gl):
    ox, oy = i % C * W + 12, i // C * H + 6
    for y, row in enumerate(g[1:]):
        for x, c in enumerate(row):
            if c == "#":
                d.rectangle([ox + x * S, oy + y * S, ox + x * S + S - 1, oy + y * S + S - 1], fill="#F8FAFC")
    d.text((ox - 8, oy + 62), g[0].replace("UI_", "")[:13], fill="#A1A1AA")
img.save(sys.argv[1])
