"""Echo Begleiter – App-Symbol. Bauweise wie EchoWP-Mail/Newsflash: rundes Elefanten-Logo,
kleiner gelber Echo-Roboter als Produktzeichen am Echo-Bogen. Elefant unverändert aus generator-newsflash.py."""
import math
import sys
from pathlib import Path

import cairosvg
from PIL import Image, ImageDraw

K, Y = "#0A0A0A", "#FFD400"
OUT = Path(sys.argv[1] if len(sys.argv) > 1 else ".")
OUT.mkdir(parents=True, exist_ok=True)


def elefant(col):
    return f'''<g fill="none" stroke="{col}" stroke-width="26" stroke-linecap="round" stroke-linejoin="round">
<path d="M104 62 C 60 34, 18 80, 34 130 C 44 160, 74 170, 98 150"/>
<path d="M104 62 C 132 40, 176 50, 182 92 C 186 120, 172 140, 160 160 C 150 178, 156 198, 176 196 C 192 194, 198 178, 194 164"/>
<path d="M216 180 A 32 32 0 0 0 220 138" stroke-width="18"/>
</g><circle cx="150" cy="90" r="13" fill="{col}"/>'''


def roboter(fill, ink):
    """Kleiner Roboterkopf, gleiche Grundfläche wie Umschlag/Zeitung, schwarzer Rand = Lücke zum Logo."""
    form = '<rect x="-34" y="-24" width="68" height="54" rx="8"/><rect x="-46" y="-8" width="10" height="22" rx="3"/>' \
           '<rect x="36" y="-8" width="10" height="22" rx="3"/><rect x="-4" y="-38" width="8" height="16"/><rect x="-9" y="-46" width="18" height="12" rx="3"/>'
    return f'''<g transform="translate(244 226) scale(0.8)">
<g fill="{ink}" stroke="{ink}" stroke-width="20" stroke-linejoin="round">{form}</g>
<g fill="{fill}">{form}</g>
<g fill="{ink}"><rect x="-20" y="-10" width="12" height="24"/><rect x="8" y="-10" width="12" height="24"/></g>
</g>'''


def motiv(col, bgcol, scale):
    return f'<g transform="translate(512 512) scale({scale}) translate(-142 -140)">{elefant(col)}{roboter(col, bgcol)}</g>'


def svg(inner):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">{inner}</svg>'


files = {
    "echo-begleiter_symbol_rund": svg(f'<circle cx="512" cy="512" r="512" fill="{K}"/>' + motiv(Y, K, 2.55)),
    "echo-begleiter_android-vordergrund": svg(motiv(Y, K, 1.64)),
}
m_white = motiv("white", "black", 1.64)
files["echo-begleiter_android-monochrom"] = svg(
    f'<defs><mask id="m">{m_white}</mask></defs><rect width="1024" height="1024" fill="#000" mask="url(#m)"/>')

for n, s in files.items():
    (OUT / f"{n}.svg").write_text(s)
    cairosvg.svg2png(bytestring=s.encode(), write_to=str(OUT / f"{n}_1024.png"), output_width=1024, output_height=1024)

store = svg(f'<rect width="1024" height="1024" fill="{K}"/>' + motiv(Y, K, 2.3))
cairosvg.svg2png(bytestring=store.encode(), write_to=str(OUT / "echo-begleiter_store_512.png"), output_width=512, output_height=512)

fg = Image.open(OUT / "echo-begleiter_android-vordergrund_1024.png").convert("RGBA")
bg = Image.new("RGBA", (1024, 1024), K)
adaptive = Image.alpha_composite(bg, fg)
c = int(1024 * 18 / 108)
adaptive = adaptive.crop((c, c, 1024 - c, 1024 - c)).resize((1024, 1024), Image.LANCZOS)


def masked(img, shape):
    m = Image.new("L", img.size, 0)
    d = ImageDraw.Draw(m)
    if shape == "rund":
        d.ellipse((0, 0, 1023, 1023), fill=255)
    else:
        d.rounded_rectangle((0, 0, 1023, 1023), radius=230, fill=255)
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    out.paste(img, (0, 0), m)
    return out


tiles = [masked(adaptive, "rund"), masked(adaptive, "eckig"),
         adaptive.resize((48, 48), Image.LANCZOS).resize((1024, 1024), Image.NEAREST),
         Image.open(OUT / "echo-begleiter_symbol_rund_1024.png").convert("RGBA")]
sheet = Image.new("RGBA", (4 * 1024 + 5 * 80, 1024 + 160), "#808080")
for i, t in enumerate(tiles):
    sheet.alpha_composite(t, (80 + i * 1104, 80))
sheet.thumbnail((1640, 1640))
sheet.convert("RGB").save(OUT / "00_uebersicht-launcher.png")

px = fg.load()
worst = 0
for y in range(0, 1024, 2):
    for x in range(0, 1024, 2):
        if px[x, y][3] > 20:
            worst = max(worst, math.hypot(x - 512, y - 512))
print(f"max. Radius Vordergrund: {worst:.0f} px (Grenze 300)")
