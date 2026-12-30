#!/usr/bin/env python3
"""Draws the launcher icons from public/logo.png: the logo large, over artwork that fills the whole tile."""
import math, pathlib, random
from PIL import Image, ImageDraw, ImageFilter

root = pathlib.Path(__file__).resolve().parent.parent
logo = Image.open(root / 'public/logo.png').convert('RGBA')
logo = logo.crop(logo.getchannel('A').point(lambda a: 255 if a > 24 else 0).getbbox())
SIZE = 1024

def background():
    img = Image.new('RGB', (SIZE, SIZE))
    px = img.load()
    inner, mid, outer = (255, 170, 60), (214, 40, 46), (16, 30, 92)
    for y in range(SIZE):
        for x in range(SIZE):
            d = min(1.0, math.hypot(x - SIZE / 2, y - SIZE * 0.56) / (SIZE * 0.56))
            a, b, k = (inner, mid, d / 0.5) if d < 0.5 else (mid, outer, (d - 0.5) / 0.5)
            px[x, y] = tuple(int(a[i] + (b[i] - a[i]) * k) for i in range(3))
    streaks = Image.new('RGBA', img.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(streaks)
    rng = random.Random(7)
    for _ in range(90):
        a = rng.random() * math.tau
        near, far, spread = SIZE * rng.uniform(0.3, 0.45), SIZE * 0.85, rng.uniform(0.006, 0.02)
        cx, cy = SIZE / 2, SIZE * 0.56
        draw.polygon([(cx + math.cos(a) * near, cy + math.sin(a) * near),
                      (cx + math.cos(a - spread) * far, cy + math.sin(a - spread) * far),
                      (cx + math.cos(a + spread) * far, cy + math.sin(a + spread) * far)],
                     fill=(255, 236, 200, rng.randint(35, 110)))
    img = img.convert('RGBA')
    img.alpha_composite(streaks.filter(ImageFilter.GaussianBlur(2)))
    return img

def with_logo(base, width):
    art = logo.resize((width, round(logo.height * width / logo.width)), Image.LANCZOS)
    layer = Image.new('RGBA', base.size, (0, 0, 0, 0))
    layer.paste(art, ((base.width - art.width) // 2, (base.height - art.height) // 2), art)
    out = base.copy()
    out.alpha_composite(layer)
    return out

# The launcher icon is the logo itself on a clear tile, so it keeps the shape of the picture.
# (An adaptive icon would be cut to whatever shape the launcher likes, square included.)
def clear_tile(size):
    art = logo.copy()
    art.thumbnail((size, size), Image.LANCZOS)
    tile = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    tile.paste(art, ((size - art.width) // 2, (size - art.height) // 2), art)
    return tile

for density, scale in {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}.items():
    folder = root / 'android-res' / f'mipmap-{density}'
    clear_tile(round(48 * scale)).save(folder / 'ic_launcher.png', optimize=True)

# The Play Store wants a full square, so it keeps the artwork behind the logo.
square = with_logo(background(), round(SIZE * 0.97)).convert('RGB').resize((512, 512), Image.LANCZOS)
square.save(root / 'public/play-store-icon.png', optimize=True)
clear_tile(512).save(root / 'game/icon.png', optimize=True)
