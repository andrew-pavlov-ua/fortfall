"""Renders the FORTFALL store kit (hero, category headers, package icons, background) as PNG via rsvg-convert.
Same system as the website: deepslate, blackstone, banner red, gold, parchment; Cinzel + Alegreya Sans."""
import base64
import pathlib
import subprocess

OUT = pathlib.Path(__file__).parent
ASSETS = OUT.parent.parent / "website" / "assets"
DEEPSLATE, BLACKSTONE, BANNER, GOLD, PARCHMENT, MUTED, LINE = "#2b2d33", "#1c1b20", "#8f1d17", "#e3a93a", "#ece3cf", "#b3aa98", "#3d4048"
RANKS = [("vip", "VIP", "I", "#7fd36b"), ("vipplus", "VIP+", "II", "#6fd6e0"), ("elite", "Elite", "III", "#e58be8"),
         ("legend", "Legend", "IV", "#f0a640"), ("titan", "Titan", "V", "#b77bd9"), ("overlord", "Overlord", "VI", "#4cb3ad"),
         ("emperor", "Emperor", "VII", GOLD)]
KEYS = [("cosmetic", "#e58be8"), ("treasure", GOLD), ("raider", "#e0503a"),
        ("bronze_rank", "#cd7f32"), ("silver_rank", "#c9ced6"), ("gold_rank", "#f2c14e")]


def png(name, svg, width, height):
    path = OUT / f"{name}.svg"
    path.write_text(svg)
    subprocess.run(["rsvg-convert", "-w", str(width), "-h", str(height), str(path), "-o", str(OUT / f"{name}.png")], check=True)
    path.unlink()


def image(file):
    return "data:image/png;base64," + base64.b64encode((ASSETS / file).read_bytes()).decode()


def banner(cx, top, w, h, fill, numeral=None, size=1.0, crown=False):
    """The imperial swallow-tail banner: gold rod, cloth, optional numeral and crown."""
    x0, x1, bottom, notch = cx - w / 2, cx + w / 2, top + h, h * 0.16
    out = f'<rect x="{x0 - w * 0.12}" y="{top - 9 * size}" width="{w * 1.24}" height="{12 * size}" rx="{6 * size}" fill="{GOLD}"/>'
    out += (f'<path d="M{x0} {top} H{x1} V{bottom} L{cx} {bottom - notch} L{x0} {bottom} Z" fill="{fill}"/>'
            f'<path d="M{x0} {top} H{x1} V{top + h * 0.06} H{x0} Z" fill="#000" opacity=".18"/>')
    if crown:
        cy = top + h * 0.2
        s = w * 0.2
        out += (f'<path d="M{cx - s} {cy + s * .55} L{cx - s} {cy - s * .25} L{cx - s * .5} {cy + s * .15} L{cx} {cy - s * .55} '
                f'L{cx + s * .5} {cy + s * .15} L{cx + s} {cy - s * .25} L{cx + s} {cy + s * .55} Z" fill="{BLACKSTONE}" opacity=".85"/>')
    if numeral:
        fs = w * (0.42 if len(numeral) < 3 else 0.34)
        out += (f'<text x="{cx}" y="{top + h * (0.62 if crown else 0.55)}" text-anchor="middle" font-family="Cinzel" font-weight="900" '
                f'font-size="{fs}" fill="{BLACKSTONE}" opacity=".9">{numeral}</text>')
    return out


def tile(inner):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512">'
            f'<defs><radialGradient id="g" cx=".5" cy=".3" r=".8"><stop offset="0" stop-color="#3a3d45"/>'
            f'<stop offset="1" stop-color="{BLACKSTONE}"/></radialGradient></defs>'
            f'<rect width="512" height="512" rx="56" fill="url(#g)"/><rect x="6" y="6" width="500" height="500" rx="50" fill="none" stroke="{LINE}" stroke-width="4"/>'
            f'{inner}</svg>')


def key(color, crown=False, x=256, y=250, s=1.0):
    """A heavy old key: ring bow, shaft, two teeth; gold-rimmed, in the case's colour."""
    k = (f'<g transform="translate({x} {y}) rotate(-40) scale({s})" stroke="{BLACKSTONE}" stroke-width="14" stroke-linejoin="round">'
         f'<circle cx="-92" cy="0" r="66" fill="{color}"/><circle cx="-92" cy="0" r="24" fill="{BLACKSTONE}"/>'
         f'<rect x="-36" y="-24" width="200" height="48" rx="10" fill="{color}"/>'
         f'<rect x="92" y="16" width="32" height="58" rx="6" fill="{color}"/><rect x="134" y="16" width="30" height="42" rx="6" fill="{color}"/>'
         f'<circle cx="-92" cy="0" r="50" fill="none" stroke="#fff" stroke-width="6" opacity=".25"/></g>')
    if crown:
        bx, by = x - 70.5 * s, y + 59.2 * s - 62 * s - 26 * s  # just above the ring
        k += (f'<g transform="translate({bx} {by}) scale({s})"><path d="M-40 26 L-40 -8 L-20 10 L0 -24 L20 10 L40 -8 L40 26 Z" '
              f'fill="{GOLD}" stroke="{BLACKSTONE}" stroke-width="8" stroke-linejoin="round"/></g>')
    return k


def count(n):
    return (f'<g transform="translate(400 112)"><circle r="62" fill="{BANNER}" stroke="{GOLD}" stroke-width="8"/>'
            f'<text y="22" text-anchor="middle" font-family="Cinzel" font-weight="900" font-size="64" fill="{PARCHMENT}">{n}</text></g>')


# ---- package icons ----------------------------------------------------------------------------------------------
for i, (gid, name, numeral, color) in enumerate(RANKS):
    png(f"rank-{gid}", tile(banner(256, 92, 236, 330, color, numeral, 2.2, crown=gid == "emperor")), 512, 512)
for kid, color in KEYS:
    png(f"key-{kid}", tile(key(color, crown=kid.endswith("rank"), x=262, y=262, s=1.22)), 512, 512)
for kid, color in KEYS[:3]:
    for n in (5, 10):
        png(f"key-{kid}-{n}", tile(key(color, x=250, y=290, s=1.08) + count(n)), 512, 512)

# ---- homepage hero ----------------------------------------------------------------------------------------------
hero = f'''<svg xmlns="http://www.w3.org/2000/svg" width="1600" height="640" viewBox="0 0 1600 640">
<defs>
  <radialGradient id="ember" cx=".72" cy=".45" r=".6"><stop offset="0" stop-color="#4a2a22"/><stop offset="1" stop-color="{DEEPSLATE}"/></radialGradient>
  <linearGradient id="fade" x1="0" x2="1"><stop offset=".5" stop-color="{DEEPSLATE}" stop-opacity="1"/><stop offset=".62" stop-color="{DEEPSLATE}" stop-opacity="0"/></linearGradient>
</defs>
<rect width="1600" height="640" fill="url(#ember)"/>
<image href="{image('capital.png')}" x="900" y="70" width="760" height="478" preserveAspectRatio="xMidYMid meet"/>
<rect width="1600" height="640" fill="url(#fade)"/>
{banner(150, 0, 130, 250, BANNER, size=1.6)}
<image href="{image('icon.png')}" x="110" y="40" width="80" height="80"/>
<text font-family="Cinzel" font-weight="900" font-size="70" fill="{PARCHMENT}">
  <tspan x="280" y="208">Build it.</tspan><tspan x="280" y="296">Defend it.</tspan><tspan x="280" y="384" fill="{GOLD}">Or watch it fall.</tspan>
</text>
<text font-family="Alegreya Sans" font-size="30" fill="{MUTED}">
  <tspan x="282" y="462">Ranks and case keys for the FORTFALL raid server.</tspan>
  <tspan x="282" y="502">Delivered to your in-game name within minutes, even offline.</tspan>
</text>
<rect x="282" y="548" width="120" height="5" fill="{GOLD}"/>
</svg>'''
png("hero", hero, 1600, 640)

# ---- category headers --------------------------------------------------------------------------------------------
def header(name, title, line, art):
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="1600" height="320" viewBox="0 0 1600 320">
<defs><linearGradient id="b" x1="0" x2="1"><stop offset="0" stop-color="{BLACKSTONE}"/><stop offset="1" stop-color="{DEEPSLATE}"/></linearGradient></defs>
<rect width="1600" height="320" fill="url(#b)"/><rect x="0" y="316" width="1600" height="4" fill="{GOLD}" opacity=".8"/>
<text x="80" y="160" font-family="Cinzel" font-weight="900" font-size="88" fill="{PARCHMENT}">{title}</text>
<text x="84" y="218" font-family="Alegreya Sans" font-size="30" fill="{MUTED}">{line}</text>
{art}</svg>'''
    png(f"header-{name}", svg, 1600, 320)


ladder = "".join(banner(820 + i * 108, 36 + (6 - i) * 14, 72, 150 + i * 14, c, n, 0.9, crown=g == "emperor") for i, (g, _, n, c) in enumerate(RANKS))
header("ranks", "Ranks", "Permanent. Each rank includes the ones below it.", ladder)
keyrow = "".join(key(c, crown=k.endswith("rank"), x=850 + i * 124, y=176, s=0.46) for i, (k, c) in enumerate(KEYS))
header("keys", "Case Keys", "Kill effects, treasure, raid gear and ranks.", keyrow)

# ---- page background: quiet deepslate, so the hero carries the colour ---------------------------------------------
bg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="1920" height="1080" viewBox="0 0 1920 1080">
<defs><radialGradient id="r" cx=".5" cy="0" r="1"><stop offset="0" stop-color="#34363d"/><stop offset=".7" stop-color="{DEEPSLATE}"/><stop offset="1" stop-color="#232429"/></radialGradient>
<pattern id="p" width="64" height="64" patternUnits="userSpaceOnUse"><rect width="64" height="64" fill="none"/><path d="M0 32 H64 M32 0 V32 M0 0 V0 M16 32 V64 M48 32 V64" stroke="#000" stroke-opacity=".07" stroke-width="2"/></pattern></defs>
<rect width="1920" height="1080" fill="url(#r)"/><rect width="1920" height="1080" fill="url(#p)"/></svg>'''
png("background", bg, 1920, 1080)
print("rendered", len(list(OUT.glob("*.png"))), "images")
