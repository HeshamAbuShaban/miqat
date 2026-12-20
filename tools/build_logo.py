#!/usr/bin/env python3
"""Build the Miqat mark from the founder's reference image, shape unchanged.

The mark is traced by hand in a 256-unit reference frame (the reference
image's own grid): the word «الميقات» in its geometric Kufi with DIAMOND dots
and the one crescent dome above it. Nothing is re-shaped, no letter is
replaced by another font's glyph — the geometry below IS the reference.

The app paints it in its own palette: ink #141412 on cream #F5F1E6.

Outputs:
  docs/design/logo.svg                  the mark as SVG (cream + ink)
  docs/design/icon-preview-1024.png     launcher preview
  app/src/main/res/drawable/ic_launcher_foreground.xml   ink, 108dp viewport
  app/src/main/res/drawable/ic_launcher_monochrome.xml   white, 108dp
  app/src/main/res/drawable/ic_notification*.xml         white, 24dp (all kinds)
  app/src/main/res/mipmap-*/ic_launcher(.round).png      legacy rasters
  app/src/main/res/values/colors.xml                     cream background
"""

import math
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
RES = REPO / "app" / "src" / "main" / "res"
BG = "#F5F1E6"      # the app's cream paper
INK = "#141412"     # the app's near-black ink

# --- geometry in the 256-unit reference frame ------------------------------
# Every solid shape is listed once; the two ring holes are subtracted. All
# solids wind clockwise, holes counter-clockwise, so the Android/SVG non-zero
# fill leaves the letter loops open wherever shapes overlap the baseline.
SOLIDS = []
HOLES = []


def rect(x0, y0, x1, y1):
    return (f"M{x0},{y0} H{x1} V{y1} H{x0} Z")


def circle(cx, cy, r, clockwise=True):
    k = 0.5522847498 * r
    if clockwise:
        return (f"M{cx - r},{cy} "
                f"C{cx - r},{cy - k} {cx - k},{cy - r} {cx},{cy - r} "
                f"C{cx + k},{cy - r} {cx + r},{cy - k} {cx + r},{cy} "
                f"C{cx + r},{cy + k} {cx + k},{cy + r} {cx},{cy + r} "
                f"C{cx - k},{cy + r} {cx - r},{cy + k} {cx - r},{cy} Z")
    return (f"M{cx - r},{cy} "
            f"C{cx - r},{cy + k} {cx - k},{cy + r} {cx},{cy + r} "
            f"C{cx + k},{cy + r} {cx + r},{cy + k} {cx + r},{cy} "
            f"C{cx + r},{cy - k} {cx + k},{cy - r} {cx},{cy - r} "
            f"C{cx - k},{cy - r} {cx - r},{cy - k} {cx - r},{cy} Z")


def diamond(cx, cy, d):
    return f"M{cx},{cy - d} L{cx + d},{cy} L{cx},{cy + d} L{cx - d},{cy} Z"


def build_shapes():
    SOLIDS.clear()
    HOLES.clear()
    # --- the right cluster: ا ل -------------------------------------------------
    SOLIDS.append(rect(219, 84, 231, 144))          # alif
    SOLIDS.append(rect(198, 88, 210, 144))          # lam
    # --- the connecting baseline: ل م ي ق ا ------------------------------------
    SOLIDS.append(rect(101, 132, 198, 144))
    # --- middle alif (after qaf) ----------------------------------------------
    SOLIDS.append(rect(90, 104, 102, 144))
    # --- meem loop ------------------------------------------------------------
    SOLIDS.append(circle(166, 125, 18, True))
    HOLES.append(circle(166, 124, 4.8, False))
    # --- qaf loop -------------------------------------------------------------
    SOLIDS.append(circle(121, 125, 18, True))
    HOLES.append(circle(121, 124, 4.8, False))
    # --- ta: pointed base, right stem (separate from the alif: alif never joins) -
    SOLIDS.append("M22,132 H86 V144 H48 Q42,137 22,132 Z")
    SOLIDS.append(rect(74, 110, 86, 144))
    # --- the diamond dots -----------------------------------------------------
    SOLIDS.append(diamond(48, 107, 7.0))            # ta
    SOLIDS.append(diamond(64, 107, 7.0))
    SOLIDS.append(diamond(113, 101, 7.0))           # qaf
    SOLIDS.append(diamond(129, 101, 7.0))
    SOLIDS.append(diamond(143, 153, 7.0))           # ya (below)
    SOLIDS.append(diamond(159, 153, 7.0))
    # --- the dome: one crescent, apex above the qaf dots, feet clear of the word -
    SOLIDS.append(
        "M72,127 C86,95 108,77 134,77 C165,77 185,94 195,116 "
        "C182,101 162,87 134,87 C110,87 88,101 73,126 Z"
    )


# --- placement in the 108dp adaptive viewport ------------------------------
# The reference frame's mark box is centred, then scaled so it sits inside the
# 72dp visible window and the r=33 mask circle with room to spare.
REF_CX, REF_CY = 127.5, 119.0
MARK_W = 208.0          # 24 .. 232
WORD_W_DP = 58.0        # ink width on the 108dp canvas
S = WORD_W_DP / MARK_W
CROP = 18.0             # the 72dp window the launcher shows
SAFE = 33.0             # adaptive mask radius (66dp circle)


def tx(x):
    return 54.0 + (x - REF_CX) * S


def ty(y):
    return 54.0 + (y - REF_CY) * S


def header_w():
    return f'    <group android:translateX="{54 - REF_CX * S:.3f}" android:translateY="{54 - REF_CY * S:.3f}" ' \
           f'android:scaleX="{S:.5f}" android:scaleY="{S:.5f}">\n'


def android_paths(color):
    body = ""
    for d in SOLIDS + HOLES:
        body += f'        <path android:pathData="{d}" android:fillColor="{color}"/>\n'
    return header_w() + body + "    </group>\n"


def vector_xml(body, size_dp, comment=""):
    return ("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" + comment +
            "<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
            f"    android:width=\"{size_dp}dp\" android:height=\"{size_dp}dp\"\n"
            f"    android:viewportWidth=\"{size_dp}\" android:viewportHeight=\"{size_dp}\">\n"
            + body + "</vector>\n")


# --- naive path flattener + raster preview (Pillow) -------------------------
def _flatten(d, steps=16):
    import re
    tokens = re.findall(r"[MLHVCQZ]|-?\d*\.?\d+(?:[eE]-?\d+)?", d)
    out, pts = [], []
    cur = start = (0.0, 0.0)
    cmd = None
    i = 0
    while i < len(tokens):
        tok = tokens[i]
        if tok in "MLHVCQZ":
            cmd = tok
            i += 1
            if cmd == "Z":
                if pts:
                    pts.append(start)
                    out.append(pts)
                    pts = []
                cur = start
            continue
        if cmd == "M":
            x, y = float(tokens[i]), float(tokens[i + 1])
            i += 2
            if pts:
                out.append(pts)
            pts = [(x, y)]
            cur = start = (x, y)
            cmd = "L"
        elif cmd == "L":
            x, y = float(tokens[i]), float(tokens[i + 1])
            i += 2
            pts.append((x, y))
            cur = (x, y)
        elif cmd == "H":
            cur = (float(tokens[i]), cur[1])
            i += 1
            pts.append(cur)
        elif cmd == "V":
            cur = (cur[0], float(tokens[i]))
            i += 1
            pts.append(cur)
        elif cmd == "Q":
            cx, cy, x, y = (float(tokens[i + j]) for j in range(4))
            i += 4
            x0, y0 = cur
            for k in range(1, steps + 1):
                t = k / steps
                mt = 1 - t
                pts.append((mt * mt * x0 + 2 * mt * t * cx + t * t * x,
                            mt * mt * y0 + 2 * mt * t * cy + t * t * y))
            cur = (x, y)
        elif cmd == "C":
            c1x, c1y, c2x, c2y, x, y = (float(tokens[i + j]) for j in range(6))
            i += 6
            x0, y0 = cur
            for k in range(1, steps + 1):
                t = k / steps
                mt = 1 - t
                pts.append((mt ** 3 * x0 + 3 * mt * mt * t * c1x + 3 * mt * t * t * c2x + t ** 3 * x,
                            mt ** 3 * y0 + 3 * mt * mt * t * c1y + 3 * mt * t * t * c2y + t ** 3 * y))
            cur = (x, y)
        else:
            i += 1
    if pts:
        out.append(pts)
    return out


def _ellipse_mask(size, poly):
    from PIL import Image, ImageDraw
    m = Image.new("1", (size, size), 0)
    ImageDraw.Draw(m).polygon(poly, fill=1)
    return m


def render(px, shape="ic_launcher", ss=4, bg=BG, ink=INK):
    """Rasterise the mark (union of solids minus holes) at px."""
    from PIL import Image, ImageChops, ImageDraw
    W = px * ss
    s = W / 72.0

    def win(p):
        # ref (256) -> 108dp viewport -> crop window -> pixel
        return (((tx(p[0]) - CROP) * s), ((ty(p[1]) - CROP) * s))

    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if shape == "ic_launcher":
        d.rounded_rectangle([0, 0, W - 1, W - 1], radius=int(W * 0.229), fill=bg)
    elif shape == "ic_launcher_round":
        d.ellipse([0, 0, W - 1, W - 1], fill=bg)

    solid = Image.new("1", (W, W), 0)
    for dstr in SOLIDS:
        for contour in _flatten(dstr):
            if len(contour) >= 3:
                solid = ImageChops.logical_or(solid, _ellipse_mask(W, [win(p) for p in contour]))
    holes = Image.new("1", (W, W), 0)
    for dstr in HOLES:
        for contour in _flatten(dstr):
            if len(contour) >= 3:
                holes = ImageChops.logical_or(holes, _ellipse_mask(W, [win(p) for p in contour]))
    mask = ImageChops.logical_and(solid, ImageChops.invert(holes))
    layer = Image.new("RGBA", (W, W), ink)
    layer.putalpha(mask.convert("L"))
    img.alpha_composite(layer)
    return img.resize((px, px), Image.BOX)


def write_svg():
    out = REPO / "docs" / "design" / "logo.svg"
    out.parent.mkdir(parents=True, exist_ok=True)
    paths = "\n".join(f'    <path d="{d}"/>' for d in SOLIDS + HOLES)
    svg = (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256" width="256" height="256">\n'
        f'  <rect width="256" height="256" fill="{BG}"/>\n'
        f'  <g fill="{INK}" fill-rule="nonzero">\n{paths}\n  </g>\n'
        '</svg>\n'
    )
    out.write_text(svg, encoding="utf-8")
    print(f"svg -> {out}")


def write_android():
    draw = RES / "drawable"
    comments = {
        "ic_launcher_foreground.xml":
            "<!-- The founder's mark: ink on the app's cream. Regenerate with tools/build_logo.py. -->\n",
        "ic_launcher_monochrome.xml":
            "<!-- The same mark, white, for themed icons. Regenerate with tools/build_logo.py. -->\n",
    }
    (draw / "ic_launcher_foreground.xml").write_text(
        vector_xml(android_paths(INK), 108, comments["ic_launcher_foreground.xml"]), encoding="utf-8")
    (draw / "ic_launcher_monochrome.xml").write_text(
        vector_xml(android_paths("#FFFFFF"), 108, comments["ic_launcher_monochrome.xml"]), encoding="utf-8")

    # the notification icon: the mark, white and flat, in 24dp (the paths stay
    # in the 256 reference frame; one group maps the crop window onto 24dp)
    k = 24.0 / (108.0 - 2 * CROP)
    gx = -(CROP - 54.0) * k + 54.0 * k  # window origin in ref frame -> 0
    # viewport point p_dp = 54 + (p_ref - centre)*S ; we need (p_dp - CROP)*k
    sx = S * k
    txp = (54.0 - REF_CX * S - CROP) * k
    typ = (54.0 - REF_CY * S - CROP) * k
    notif_group = (
        f'    <group android:translateX="{txp:.4f}" android:translateY="{typ:.4f}" '
        f'android:scaleX="{sx:.5f}" android:scaleY="{sx:.5f}">\n'
    )
    body = ""
    for d in SOLIDS + HOLES:
        body += f'        <path android:pathData="{d}" android:fillColor="#FFFFFF"/>\n'
    notif = vector_xml(
        notif_group + body + "    </group>\n", 24,
        "<!-- The app mark in the shade: solid white, alpha only.\n"
        "     Regenerate with tools/build_logo.py — never hand-edit. -->\n",
    )
    names = ["ic_notification.xml", "ic_notification_adhan.xml", "ic_notification_iqama.xml",
             "ic_notification_countdown.xml", "ic_notification_preparatory.xml",
             "ic_notification_reminder.xml"]
    for name in names:
        (draw / name).write_text(notif, encoding="utf-8")

    # adaptive icon background = the app's cream
    colors = RES / "values" / "colors.xml"
    txt = colors.read_text(encoding="utf-8") if colors.exists() else "<resources>\n</resources>\n"
    import re
    txt = re.sub(r'\n[ \t]*<color name="ic_launcher_background">#[0-9A-Fa-f]{6,8}</color>', "", txt)
    if "</resources>" in txt:
        txt = txt.replace("</resources>",
                          f'    <color name="ic_launcher_background">{BG}</color>\n</resources>')
    colors.write_text(txt, encoding="utf-8")
    print("android vectors written")


def write_rasters():
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for d, px in densities.items():
        out = RES / f"mipmap-{d}"
        out.mkdir(parents=True, exist_ok=True)
        render(px, "ic_launcher").save(out / "ic_launcher.png")
        render(px, "ic_launcher_round").save(out / "ic_launcher_round.png")
    preview = REPO / "docs" / "design" / "icon-preview-1024.png"
    render(1024, "ic_launcher", ss=4).save(preview)
    print(f"preview -> {preview}")


def verify():
    worst = 0.0
    for d in SOLIDS:
        for contour in _flatten(d, steps=8):
            for x, y in contour:
                worst = max(worst, math.hypot(tx(x) - 54.0, ty(y) - 54.0))
    print(f"safe-zone worst radius: {worst:.1f} (mask r{SAFE:.0f}, limit 32)")
    assert worst <= 32.0, f"mark exceeds the safe zone: {worst:.1f}"


def main():
    build_shapes()
    verify()
    write_svg()
    write_android()
    write_rasters()


if __name__ == "__main__":
    main()
