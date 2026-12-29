"""Generates the game's tileable PBR textures (original work, no third-party art)."""
import numpy as np, os, sys
from PIL import Image, ImageDraw, ImageFilter
OUT = sys.argv[1] if len(sys.argv) > 1 else 'assets/tex'
os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(7)

def noise(n, beta, seed=None):
    """Tileable fractal noise from an FFT, in 0..1."""
    r = np.random.default_rng(seed) if seed is not None else rng
    f = np.fft.fftfreq(n); fx, fy = np.meshgrid(f, f)
    k = np.sqrt(fx * fx + fy * fy); k[0, 0] = 1
    a = np.real(np.fft.ifft2(np.fft.fft2(r.standard_normal((n, n))) / k ** beta))
    a -= a.min(); return a / a.max()

def save(name, rgb, q=90):
    Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8)).save(f'{OUT}/{name}', quality=q) if name.endswith('.jpg') \
        else Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8)).save(f'{OUT}/{name}')

def normal(name, h, strength):
    dx = (np.roll(h, -1, 1) - np.roll(h, 1, 1)) * strength
    dy = (np.roll(h, -1, 0) - np.roll(h, 1, 0)) * strength
    n = np.stack([-dx, dy, np.ones_like(h)], -1)
    n /= np.linalg.norm(n, axis=-1, keepdims=True)
    save(name, (n * 0.5 + 0.5) * 255)

def col(c, v): return np.array(c, float)[None, None, :] * v[..., None]
N = 1024
# asphalt: stones in tar with patches and cracks
fine = noise(N, 0.2); mid = noise(N, 1.0); big = noise(N, 1.9)
stones = (fine > 0.68).astype(float)
v = 0.78 + 0.45 * (fine - 0.5) + 0.25 * stones + 0.3 * (big - 0.5) + 0.15 * (mid - 0.5)
crack = np.clip(1 - np.abs(noise(N, 1.7) - 0.5) * 140, 0, 1) * (noise(N, 2.0) > 0.6)
v *= 1 - 0.45 * crack
save('asphalt.jpg', col((74, 74, 76), v))
normal('asphalt_n.png', fine * 0.7 + mid * 0.5 - crack * 0.5, 2.2)
save('asphalt_r.jpg', np.repeat((232 + 40 * (mid - 0.5) - 30 * np.clip((big - 0.62) * 5, 0, 1))[..., None], 3, -1))
# plaster wall with rain stains
a = noise(N, 1.6); b = noise(N, 0.6)
streak = noise(N, 1.5)
streak = np.array(Image.fromarray((streak * 255).astype(np.uint8)).resize((N, 64)).resize((N, N), Image.BILINEAR)) / 255.0
v = 0.95 + 0.1 * (a - 0.5) + 0.06 * (b - 0.5) - 0.16 * np.clip(streak - 0.55, 0, 1) * a * 2
save('plaster.jpg', col((235, 232, 226), v))
normal('plaster_n.png', b * 0.6 + a, 1.4)
# brick
h = np.zeros((N, N)); c = np.zeros((N, N, 3))
bh, bw = 64, 128
grain = noise(N, 0.8)
for row in range(N // bh):
    off = bw // 2 if row % 2 else 0
    for i in range(N // bw):
        tone = rng.uniform(0.75, 1.15); base = np.array((158, 74, 52)) * tone
        xs = (np.arange(off + i * bw + 5, off + (i + 1) * bw - 5)) % N
        ys = np.arange(row * bh + 5, (row + 1) * bh - 5)
        c[np.ix_(ys, xs)] = base; h[np.ix_(ys, xs)] = 1
mortar = np.array((168, 160, 148))
c = np.where(h[..., None] > 0, c * (0.8 + 0.4 * grain[..., None]), mortar * (0.85 + 0.3 * noise(N, 0.3)[..., None]))
save('brick.jpg', c); normal('brick_n.png', h + grain * 0.4, 3.0)
# footpath pavers
h = np.ones((N, N)); v = np.ones((N, N))
s = 128
for y in range(N // s):
    for x in range(N // s):
        v[y*s:(y+1)*s, x*s:(x+1)*s] = rng.uniform(0.85, 1.1)
h[::s] = 0; h[1::s] = 0; h[:, ::s] = 0; h[:, 1::s] = 0; h[2::s] = 0.3; h[:, 2::s] = 0.3
v = v * (0.85 + 0.3 * noise(N, 1.0)) * (0.55 + 0.45 * h)
red = ((np.add.outer(np.arange(N) // s, np.arange(N) // s)) % 2 == 0)
save('paver.jpg', np.where(red[..., None], col((162, 96, 80), v), col((150, 146, 138), v)))
normal('paver_n.png', h + noise(N, 0.8) * 0.2, 2.5)
# grass, soil, paddy
g = noise(N, 0.5); p = noise(N, 1.8); t = noise(N, 1.1)
grass = col((78, 98, 48), 0.6 + 0.8 * g) * (0.75 + 0.5 * t[..., None])
soil = col((142, 112, 80), 0.75 + 0.5 * g)
m = np.clip((p - 0.62) * 5, 0, 1)[..., None]
save('grass.jpg', grass * (1 - m) + soil * m)
save('soil.jpg', soil * (0.8 + 0.4 * t[..., None]))
normal('ground_n.png', g + t, 2.0)
rows = 0.5 + 0.5 * np.sin(np.arange(N) / N * 2 * np.pi * 48)
paddy = col((104, 128, 50), 0.55 + 0.7 * g) * (0.7 + 0.45 * rows[None, :, None]) * (0.85 + 0.3 * p[..., None])
save('paddy.jpg', paddy)
# concrete
v = 0.85 + 0.25 * (noise(N, 1.4) - 0.5) + 0.2 * (noise(N, 0.3) - 0.5)
save('concrete.jpg', col((188, 186, 180), v))
# corrugated tin
x = np.arange(N) / N * 2 * np.pi * 24
wave = np.tile(0.5 + 0.5 * np.sin(x), (N, 1))
rust = np.clip((noise(N, 1.7) - 0.58) * 4, 0, 1)[..., None]
tin = col((196, 202, 208), 0.75 + 0.25 * wave) * (1 - rust) + col((140, 82, 46), 0.8 + 0.4 * noise(N, 0.6)) * rust
save('tin.jpg', tin); normal('tin_n.png', wave, 8.0)
# water normal
normal('water_n.png', noise(N, 1.7) + noise(N, 1.0) * 0.3, 14.0)
# bark
b = noise(N, 1.0)
b = np.array(Image.fromarray((b * 255).astype(np.uint8)).resize((N, 128)).resize((N, N), Image.BILINEAR)) / 255.0
save('bark.jpg', col((108, 86, 62), 0.5 + 0.9 * b))

def leaf(d, cx, cy, ang, ln, wd, c):
    u = np.array((np.cos(ang), np.sin(ang))); w = np.array((-u[1], u[0])); o = np.array((cx, cy))
    pts = [o, o + u*ln*0.3 + w*wd, o + u*ln*0.65 + w*wd*0.8, o + u*ln, o + u*ln*0.65 - w*wd*0.8, o + u*ln*0.3 - w*wd]
    d.polygon([tuple(p) for p in pts], fill=c)
    d.line([tuple(o), tuple(o + u*ln*0.9)], fill=(int(c[0]*1.25), int(c[1]*1.2), c[2], 255), width=1)

def leaves(name, base, count, ln, wd, flowers=None):
    S = 1024; im = Image.new('RGBA', (S, S), (base[0], base[1], base[2], 0)); d = ImageDraw.Draw(im)
    for i in range(count):
        r = 460 * np.sqrt(rng.random()); a = rng.random() * 6.283
        x, y = 512 + r*np.cos(a), 512 + r*np.sin(a)
        k = rng.uniform(0.6, 1.3) * (0.75 + 0.45 * i / count)
        leaf(d, x, y, a + rng.uniform(-1, 1), ln * rng.uniform(0.7, 1.2), wd, tuple(int(min(255, c*k)) for c in base) + (255,))
    if flowers:
        for i in range(260):
            r = 430 * np.sqrt(rng.random()); a = rng.random() * 6.283
            x, y = 512 + r*np.cos(a), 512 + r*np.sin(a)
            d.ellipse([x-11, y-11, x+11, y+11], fill=flowers + (255,))
    im.save(f'{OUT}/{name}')

def sprays(name, base, twigs, ln, wd, flowers=None):
    """Airy clusters of leaves on twigs, with gaps between them."""
    S = 1024; im = Image.new('RGBA', (S, S), (base[0], base[1], base[2], 0)); d = ImageDraw.Draw(im)
    for i in range(twigs):
        r = 420 * np.sqrt(rng.random()); a = rng.random() * 6.283
        o = np.array((512 + r*np.cos(a), 512 + r*np.sin(a)))
        ang = a + rng.uniform(-0.7, 0.7); u = np.array((np.cos(ang), np.sin(ang)))
        tone = rng.uniform(0.6, 1.3) * (0.8 + 0.35 * i / twigs)
        d.line([tuple(o - u*ln*1.2), tuple(o + u*ln*1.4)], fill=(86, 70, 42, 255), width=4)
        for j in range(7):
            p = o + u * ln * (j - 3) * 0.42
            for side in (-1, 1):
                k = tone * rng.uniform(0.85, 1.15)
                leaf(d, p[0], p[1], ang + side * rng.uniform(0.6, 1.2), ln * rng.uniform(0.7, 1.1), wd,
                     tuple(int(min(255, c*k)) for c in base) + (255,))
        if flowers and rng.random() < 0.6:
            for j in range(9):
                x, y = o + rng.uniform(-40, 40, 2)
                d.ellipse([x-9, y-9, x+9, y+9], fill=flowers + (255,))
    im.save(f'{OUT}/{name}')

sprays('leaves.png', (66, 104, 38), 150, 56, 13)
sprays('leaves_mango.png', (48, 90, 34), 130, 78, 13)
sprays('leaves_flower.png', (66, 104, 40), 130, 54, 12, (222, 66, 30))
leaves('tea.png', (44, 104, 44), 2200, 46, 16)
# palm frond
im = Image.new('RGBA', (512, 1024), (60, 110, 36, 0)); d = ImageDraw.Draw(im)
for i in range(46):
    y = 1000 - i * 21; ln = 250 * np.sin((i + 3) / 52 * np.pi) + 30
    for side in (-1, 1):
        a = -np.pi/2 + side * (1.05 - i * 0.008)
        k = rng.uniform(0.8, 1.2)
        leaf(d, 256, y, a, ln, 11, (int(58*k), int(112*k), int(34*k), 255))
d.line([(256, 1020), (256, 40)], fill=(128, 120, 50, 255), width=9)
im.save(f'{OUT}/palm.png')

# apartment facade bays: one floor high, one bay wide (window, grill, sill), 512x512
def facade(name, wall, frame, glass, grill, balcony):
    S = 512
    im = Image.fromarray(np.clip(col(wall, 0.92 + 0.16 * noise(S, 1.4)), 0, 255).astype(np.uint8))
    d = ImageDraw.Draw(im)
    r = Image.new('L', (S, S), 225); dr = ImageDraw.Draw(r)
    h = Image.new('L', (S, S), 160); dh = ImageDraw.Draw(h)
    d.rectangle([0, 476, S, S], fill=tuple(int(c*0.72) for c in wall)); dh.rectangle([0, 476, S, S], fill=235)
    box = [92, 96, 420, 372] if not balcony else [70, 76, 442, 430]
    d.rectangle([box[0]-14, box[1]-14, box[2]+14, box[3]+14], fill=frame)
    g = np.zeros((box[3]-box[1], box[2]-box[0], 3))
    t = np.linspace(1.35, 0.6, g.shape[0])[:, None, None]
    g[:] = np.array(glass)[None, None, :] * t
    im.paste(Image.fromarray(np.clip(g, 0, 255).astype(np.uint8)), (box[0], box[1]))
    dr.rectangle(box, fill=30); dh.rectangle(box, fill=60)
    cur = [(150, 60, 60), (190, 170, 130), (70, 100, 130), (90, 120, 80)][rng.integers(4)]
    d.rectangle([box[0], box[1], box[0] + 90, box[3]], fill=cur)
    for x in range(box[0], box[2] + 1, (box[2]-box[0]) // 3):
        d.rectangle([x-4, box[1], x+4, box[3]], fill=frame); dh.rectangle([x-4, box[1], x+4, box[3]], fill=150)
    for x in range(box[0], box[2], 27):
        d.line([x, box[1], x, box[3]], fill=grill, width=4); dr.line([x, box[1], x, box[3]], fill=120, width=4)
    for y in range(box[1] + 40, box[3], 62):
        d.line([box[0], y, box[2], y], fill=grill, width=4)
    d.rectangle([box[0]-24, box[3]+14, box[2]+24, box[3]+34], fill=(205, 200, 190)); dh.rectangle([box[0]-24, box[3]+14, box[2]+24, box[3]+34], fill=255)
    d.rectangle([box[0]-24, box[3]+34, box[2]+24, box[3]+44], fill=tuple(int(c*0.6) for c in wall))
    im.save(f'{OUT}/{name}.jpg', quality=92)
    r.save(f'{OUT}/{name}_r.jpg')
    normal(f'{name}_n.png', np.array(h.filter(ImageFilter.GaussianBlur(2))) / 255.0, 3.0)

facade('facade_a', (226, 219, 204), (92, 62, 44), (84, 112, 136), (40, 40, 42), False)
facade('facade_b', (222, 222, 224), (60, 66, 72), (60, 100, 120), (215, 215, 215), True)
facade('facade_c', (232, 226, 214), (228, 228, 228), (70, 90, 110), (70, 46, 34), False)
# office glass
S = 512
g = np.zeros((S, S, 3)); g[:] = (70, 118, 146)
g *= (np.linspace(1.3, 0.75, S)[:, None, None])
g *= (0.9 + 0.2 * noise(S, 1.8))[..., None]
for x in range(0, S, 128): g[:, x:x+7] = (170, 176, 182)
g[0:12] = (170, 176, 182); g[360:372] = (130, 136, 142)
save('glass.jpg', g)
# shelves packed with packets and bottles
S = 512
im = Image.new('RGB', (S, S), (70, 52, 38)); d = ImageDraw.Draw(im)
cols = [(211,47,47),(25,118,210),(251,192,45),(56,142,60),(245,124,0),(123,31,162),(236,239,241),(0,137,123),(194,24,91),(240,240,235)]
for row in range(6):
    base = (row + 1) * 85 - 8
    d.rectangle([0, base, S, base + 8], fill=(190, 170, 140))
    x = 4
    while x < S - 8:
        w = int(rng.integers(14, 34)); h = int(rng.integers(30, 68)); c = cols[rng.integers(len(cols))]
        for k in range(int(rng.integers(1, 4))):
            if x + w >= S: break
            d.rectangle([x, base - h, x + w - 2, base - 1], fill=c)
            d.rectangle([x + 2, base - h * 0.65, x + w - 4, base - h * 0.35], fill=tuple(int(v * 0.4 + 150) for v in c))
            x += w
        x += int(rng.integers(2, 8))
im.save(f'{OUT}/goods.jpg', quality=90)
# rolling shutter (grey, tinted in game)
rib = np.tile(0.5 + 0.5 * np.sin(np.arange(S) / S * 2 * np.pi * 26), (S, 1)).T
v = (0.78 + 0.22 * rib) * (0.9 + 0.2 * noise(S, 1.6))
save('shutter.jpg', col((235, 235, 235), v)); normal('shutter_n.png', rib, 6.0)
# painted flyover pillar
im = Image.new('RGB', (512, 1024), (72, 168, 205)); d = ImageDraw.Draw(im)
for k in range(16):
    a = k / 16 * 6.283
    d.polygon([(256, 250), (256 + 230*np.cos(a), 250 + 230*np.sin(a)), (256 + 230*np.cos(a + 0.2), 250 + 230*np.sin(a + 0.2))], fill=(250, 200, 40))
d.ellipse([166, 160, 346, 340], fill=(240, 120, 30))
d.rectangle([0, 700, 512, 1024], fill=(60, 140, 66))
for i in range(26):
    x, y = int(rng.integers(30, 480)), int(rng.integers(560, 990))
    c = cols[rng.integers(9)]
    d.line([(x, y), (x, min(1024, y + 130))], fill=(36, 100, 44), width=8)
    for k in range(6):
        a = k / 6 * 6.283; cx, cy = x + 24*np.cos(a), y + 24*np.sin(a)
        d.ellipse([cx-18, cy-18, cx+18, cy+18], fill=c)
    d.ellipse([x-14, y-14, x+14, y+14], fill=(255, 235, 120))
im.save(f'{OUT}/mural.jpg', quality=90)
print('textures ok')
