#!/usr/bin/env python3
"""Draws the pictures of the README and the notes (docs/*.svg). Colours as in Ink.java."""
from pathlib import Path

INK = {'C': '#2DB6E4', 'M': '#DE5694', 'Y': '#F0E124', 'V': '#7A5FA5', 'G': '#45AA6E', 'O': '#E97B1C', 'k': '#3A3F47', 'w': '#D5D9DF'}
OUT = Path(__file__).resolve().parent.parent / 'docs'


def text(x, y, s, size=15):
    return f'<text x="{x}" y="{y}" font-family="sans-serif" font-size="{size}" text-anchor="middle" fill="#141414">{s}</text>'


def octagon(x, y, r, colour):
    c = r * .41421356
    points = [(-c, -r), (c, -r), (r, -c), (r, c), (c, r), (-c, r), (-r, c), (-r, -c)]
    return f'<polygon points="{" ".join(f"{x + a:.1f},{y + b:.1f}" for a, b in points)}" fill="{INK[colour]}"/>'


def card(x, y, rows, label, letters=True):
    rows, s = rows.split(), 40
    wide = max(len(rows), len(rows[0])) * s
    dx, dy = x + 10 + (wide - len(rows[0]) * s) / 2, y + 10 + (wide - len(rows) * s) / 2
    out = [f'<rect x="{x}" y="{y}" width="{wide + 20}" height="{wide + 20}" rx="8" fill="#fff" stroke="#141414" stroke-width="1.5"/>']
    for r, row in enumerate(rows):
        for c, v in enumerate(row):
            if v != '.':
                out.append(f'<rect x="{dx + c * s}" y="{dy + r * s}" width="{s + .5}" height="{s + .5}" fill="{INK[v]}"/>')
                if letters:
                    out.append(text(dx + c * s + s / 2, dy + r * s + s / 2 + 6, v, 16))
    out.append(text(x + wide / 2 + 10, y + wide + 44, label))
    return ''.join(out), wide + 20


def save(name, width, height, body):
    (OUT / name).write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {width:.0f} {height}" width="{width:.0f}">'
                            f'<rect width="100%" height="100%" rx="10" fill="#F2F3F5"/>{body}</svg>\n')


def cards(name, items, letters=True):
    x, body, tall = 20, '', 0
    for rows, label in items:
        one, wide = card(x, 20, rows, label, letters)
        body, x, tall = body + one, x + wide + 24, max(tall, wide)
    save(name, x - 4, tall + 60, body)


body, x = '', 20
for a, b in ('CC', 'MM', 'YY', 'CM', 'CY', 'MY'):
    body += (f'<rect x="{x}" y="20" width="104" height="54" rx="7" fill="#fff" stroke="#141414" stroke-width="1.5"/>'
             + octagon(x + 27, 47, 22, a) + octagon(x + 77, 47, 22, b) + text(x + 52, 98, a + b))
    x += 120
for i, (a, b, c) in enumerate(('CMV', 'CYG', 'MYO')):
    m = 60 + i * 240
    body += (octagon(m, 145, 20, a) + text(m + 32, 151, '+', 20) + octagon(m + 64, 145, 20, b)
             + text(m + 96, 151, '=', 20) + octagon(m + 128, 145, 20, c) + text(m + 128, 188, c))
save('tiles.svg', x + 4, 205, body)

cards('chess.svg', [('kwk wkw kwk', 'Square: 5 and 4'), ('kwk w.w kwk', 'Ring: 4 and 4'), ('.wk. wkwk .wk.', 'Cross: 4 and 4'), ('k.k wkw k.k', 'H: 5 and 2, impossible')], False)
