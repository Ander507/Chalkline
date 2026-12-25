"""Builds the texture that marks are drawn from out of glyphs.txt. Run after changing the pixel art: python tools/mark_atlas.py"""
from PIL import Image

RES = "minecraft/src/main/resources/assets/chalkline/"
CELL, COLUMNS, ROWS, MARGIN = 16, 16, 4, 2  # Same numbers as geom/Glyphs.java
glyphs = [g.strip("\n").split("\n") for g in open(RES + "glyphs.txt").read().split("@")[1:]]
glyphs = [g for g in glyphs if not g[0].startswith(("UI_", "POINT_"))]
assert len(glyphs) <= COLUMNS * ROWS
image = Image.new("RGBA", (COLUMNS * CELL, ROWS * CELL), (255, 255, 255, 0))
for i, glyph in enumerate(glyphs):
    for y, row in enumerate(glyph[1:13]):
        for x, c in enumerate(row):
            if c == "#":
                image.putpixel((i % COLUMNS * CELL + MARGIN + x, i // COLUMNS * CELL + MARGIN + y), (255, 255, 255, 255))
import os
os.makedirs(RES + "textures/mark", exist_ok=True)
image.save(RES + "textures/mark/atlas.png")
