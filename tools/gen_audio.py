"""Renders the game's original music and effects (port of the old in-app synthesiser)."""
import numpy as np, os, subprocess, sys, wave, tempfile
OUT = sys.argv[1] if len(sys.argv) > 1 else 'assets/audio'
os.makedirs(OUT, exist_ok=True)
RATE = 44100
saw = lambda p: 2 * (p - np.floor(p)) - 1
square = lambda p: np.where(p - np.floor(p) < 0.5, 1.0, -1.0)
sine = lambda p: np.sin(2 * np.pi * p)
st = lambda n: 2.0 ** (np.asarray(n, float) / 12)

def write(name, x):
    x = np.clip(x, -1, 1)
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as f:
        path = f.name
    with wave.open(path, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes((x * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', path, '-c:a', 'libvorbis', '-q:a', '5', f'{OUT}/{name}.ogg'], check=True)
    os.remove(path)

A, O = [1, 1, 1, 1], [1, 0, 1, 0]
STYLES = [
    (122, [55, 43.65, 65.41, 49], [1, 0, 0, 0], A, [0, 0, 12, 0, 0, 7, 12, 7], [12, -1, 16, -1, 19, -1, 16, 12, -1, 19, -1, 24, -1, 19, 16, -1], .12, .07, .035, .11, 16, False),
    (84, [73.42, 58.27, 87.31, 65.41], [1, 0, 0, 0], O, [0, -1, -1, 0, 7, -1, -1, -1], [19, -1, -1, -1, 16, -1, 12, -1, -1, -1, 14, -1, 16, -1, -1, -1], .06, .03, .07, .17, 5, True),
    (148, [41.2, 49, 55, 36.71], [1, 0, 1, 0], A, [0, 12, 0, 12, 0, 12, 0, 12], [12, 12, -1, 19, -1, 12, 22, -1, 19, -1, 16, -1, 19, 22, 24, -1], .16, .09, .03, .1, 22, False),
    (102, [65.41, 69.3, 65.41, 58.27], [0, 0, 0, 1], [1, 0, 1, 1], [0, -1, 7, -1, 0, 7, -1, 7], [12, 13, 16, -1, 17, 16, 13, -1, 12, -1, 19, 20, 19, 17, 16, 13], .10, .05, .045, .14, 8, True),
]
for track, (bpm, roots, minor, kick, bassline, melody, snare, hat, pad, lead, decay, soft) in enumerate(STYLES):
    beat = RATE * 60 // bpm; six = beat // 4; bar = beat * 4
    i = np.arange(bar * 8); chord = (i // bar) % 4
    root = np.array(roots)[chord]; third = np.where(np.array(minor)[chord] == 1, 3, 4)
    t = i / RATE; tb = (i % beat) / RATE; ts = (i % six) / RATE; step = (i // six) % 16; bn = step // 4
    noise = np.random.default_rng(7 + track).uniform(-1, 1, len(i))
    s = np.where(np.array(kick)[bn] == 1, sine(48 * tb + 4 * (1 - np.exp(-tb * 28))) * np.exp(-tb * 13) * .42, 0.0)
    s += np.where(bn % 2 == 1, (noise * .6 + sine(190 * tb)) * np.exp(-tb * 22) * snare, 0)
    half = (i % (beat // 2)) / RATE
    s += noise * np.exp(-half * 70) * hat
    bass = np.array(bassline)[(i // (beat // 2)) % len(bassline)]
    s += np.where(bass >= 0, saw(root * st(np.maximum(bass, 0)) * t) * np.exp(-half * 5) * .10, 0)
    swell = np.minimum((i % bar) / beat, 1)
    s += (sine(root * 4 * t) + sine(root * 4 * st(third) * t) + sine(root * 6 * t)) * swell * pad
    note = np.array(melody)[(i // six) % len(melody)]
    deg = np.where(note % 12 == 4, note - 4 + third, note)
    pitch = root * st(deg) * np.where(i >= bar * 4, 8, 4)
    voice = sine(pitch * t) + sine(pitch * 2 * t) * .3 if soft else square(pitch * t) * .35
    s += np.where(note >= 0, voice * np.exp(-ts * decay) * lead, 0)
    write(f'music{track}', s)

# engine: a one-second loop of firing pulses (whole cycles so it loops cleanly)
n = RATE; t = np.arange(n) / RATE; r = np.random.default_rng(3)
s = sum(a * sine(f * t + p) for f, a, p in [(55, .5, 0), (110, .32, .3), (165, .2, .1), (220, .12, .7), (330, .07, .2), (27, .15, 0)])
rough = np.convolve(r.uniform(-1, 1, n + 40), np.ones(40) / 40, 'same')[20:n + 20]
s = np.tanh(2.2 * (s + rough * 1.6 * (0.5 + 0.5 * sine(55 * t)))) * .55
write('engine', s)
t = np.arange(int(RATE * .4)) / RATE
write('crash', np.random.default_rng(3).uniform(-1, 1, len(t)) * np.exp(-t * 11) * .7)
tone = lambda f, d: square(f * np.arange(int(RATE * d)) / RATE) * .25 * np.linspace(1, 0, int(RATE * d))
write('fanfare', np.concatenate([tone(f, .16) for f in (440, 554, 659, 880)] + [tone(880, .45)]))
t = np.arange(int(RATE * .45)) / RATE
write('horn', (square(392 * t) + square(494 * t)) * .18 * np.minimum(1, (0.45 - t) * 20))
print('audio ok')
