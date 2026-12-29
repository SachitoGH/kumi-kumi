#!/usr/bin/env python3
"""Makes the app's three sounds (res/raw/*.wav): a mallet note, a card sliding, a small win. Run again to change them."""
import math, random, struct, wave, os
R = 44100
out = os.path.join(os.path.dirname(__file__), '..', 'res', 'raw')

def note(f, s, gain=1.0):
    n = int(R * s)
    return [gain * min(1, i / 60) * (math.sin(2*math.pi*f*i/R) * math.exp(-i/R*13)
            + .35 * math.sin(2*math.pi*f*3.93*i/R) * math.exp(-i/R*38)
            + .10 * math.sin(2*math.pi*f*9.2*i/R) * math.exp(-i/R*90)) for i in range(n)]

def slide(s):
    random.seed(4); y = z = 0; v = []
    n = int(R * s)
    for i in range(n):
        t = i / n
        y += (.10 + .22 * t) * (random.uniform(-1, 1) - y); z += .03 * (y - z)
        v.append((y - z) * math.sin(math.pi * t) ** 2)
    return v

def save(name, v, peak):
    m = max(map(abs, v)); f = int(R * .01)
    v = [x * min(1, (len(v) - i) / f) for i, x in enumerate(v)]
    with wave.open(os.path.join(out, name), 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(R)
        w.writeframes(b''.join(struct.pack('<h', int(x / m * peak * 32767)) for x in v))

save('note.wav', note(523.25, .45), .7)
save('slide.wav', slide(.28), .35)
win = [0.0] * int(R * .95)
for k, f in enumerate((523.25, 659.25, 783.99, 1046.5)):
    for i, x in enumerate(note(f, .6, .8)):
        j = i + int(R * .085 * k)
        if j < len(win): win[j] += x
save('win.wav', win, .7)
