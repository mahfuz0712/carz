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

def masked(img, radius):
    mask = Image.new('L', img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius, fill=255)
    out = img.copy()
    out.putalpha(mask)
    return out

back = background()
clear = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
# Adaptive layers are 108 units across with the middle 72 showing.
front = with_logo(clear, round(SIZE * 67 / 108))
square = with_logo(back, round(SIZE * 0.97))
for density, scale in {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}.items():
    folder = root / 'android-res' / f'mipmap-{density}'
    icon, layer = round(48 * scale), round(108 * scale)
    front.resize((layer, layer), Image.LANCZOS).save(folder / 'ic_launcher_foreground.png', optimize=True)
    back.resize((layer, layer), Image.LANCZOS).save(folder / 'ic_launcher_background.png', optimize=True)
    masked(square, SIZE * 0.2).resize((icon, icon), Image.LANCZOS).save(folder / 'ic_launcher.png', optimize=True)
    masked(square, SIZE // 2).resize((icon, icon), Image.LANCZOS).save(folder / 'ic_launcher_round.png', optimize=True)
square.convert('RGB').resize((512, 512), Image.LANCZOS).save(root / 'public/play-store-icon.png', optimize=True)
square.convert('RGB').resize((512, 512), Image.LANCZOS).save(root / 'game/icon.png', optimize=True)
