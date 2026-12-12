#!/usr/bin/env python3
"""Build the Miqat mark from the founder's reference image.

The mark is the word «الميقات» in a heavy Kufi, with one thick dome over it
that stands on the word's own cap line — black ink on the app's cream paper.
No gold, no navy, no separate thin arch: the reference's shapes only.

Outputs (app/src/main/res):
  drawable/ic_launcher_foreground.xml   black wordmark + dome, viewport 108
  drawable/ic_launcher_monochrome.xml   white version for themed icons
  drawable/ic_notification.xml          white 24dp version for the shade
  values/colors.xml                     ic_launcher_background = cream
  mipmap-anydpi-v26/ic_launcher.xml     adaptive (background/foreground/monochrome)
  mipmap-anydpi-v26/ic_launcher_round.xml
  mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png      legacy (API 24/25)
  mipmap-*/ic_launcher_round.png
plus docs/design/icon-preview-1024.png for human review.

Self-verifying: asserts every inked point fits inside the adaptive safe zone
(r=33 from centre), so circular masks can never clip the mark.

Dependencies: fonttools + uharfbuzz (pure wheels, vendored into tools/_vendor
on first run, gitignored) or the system libharfbuzz. Offline after first run.
"""

import math
import os
import struct
import subprocess
import sys
import zipfile
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
RES = REPO / "app" / "src" / "main" / "res"
FONTS = REPO / "tools" / "fonts"
VENDOR = REPO / "tools" / "_vendor"
FONT_VAR = FONTS / "ReemKufi-SemiBold.ttf"  # variable, wght 400..700
FONT_URL = ("https://files.pythonhosted.org/packages/py3/f/fonttools/"
            "fonttools-4.56.0-py3-none-any.whl")

WORD = "الميقات"
W600 = 700
BG = "#F5F1E6"          # cream paper — the reference's own background
INK = "#141412"         # near-black ink, the reference's letters
# Drawn geometry in the 108dp adaptive viewport (the launcher shows 72dp of it).
WORD_W = 58.0           # ink width of the shaped word
WORD_CY = 57.2          # ink centre; the dome takes the room above
DOME_SPAN = 55.0        # dome feet, standing on the word's shoulders
DOME_RISE = 8.0         # apex above the cap line — the reference's shallow dome
DOME_FOOT = 2.5         # feet sit on the letters, the dome is not a floating arch
DOME_STROKE = 5.4       # the dome is a pen stroke as heavy as the letters
CROP = 18.0             # the 72dp window the launcher shows
SS = 8                  # supersampling for the legacy rasters
SAFE = 33.0             # adaptive mask radius (66dp circle)


def ensure_fonttools():
    try:
        import fontTools  # noqa: F401
        return
    except ImportError:
        pass
    VENDOR.mkdir(parents=True, exist_ok=True)
    wheel = VENDOR / "fonttools.whl"
    if not wheel.exists():
        print(f"vendoring fonttools wheel -> {wheel}")
        subprocess.run(["curl", "-sL", "-o", str(wheel), FONT_URL], check=True)
    target = VENDOR / "fonttools"
    if not target.exists():
        with zipfile.ZipFile(wheel) as z:
            z.extractall(target)
    sys.path.insert(0, str(target))
    import fontTools  # noqa: F401
    print("fonttools vendored OK")


def hb_shape_word(text, wght):
    """Shape Arabic text and return (glyphs, total_advance, upem)."""
    import ctypes.util
    soname = ctypes.util.find_library("harfbuzz")
    if soname:
        return _shape_ctypes(text, wght, soname)
    return _shape_uharfbuzz(text, wght)


def _shape_uharfbuzz(text, wght):
    try:
        import uharfbuzz as hb
    except ImportError:
        sys.exit("harfbuzz is needed for shaping: install libharfbuzz or `pip install uharfbuzz`")
    blob = hb.Blob.from_file_path(str(FONT_VAR))
    face = hb.Face(blob)
    font = hb.Font(face)
    font.set_variations({"wght": float(wght)})
    buf = hb.Buffer()
    buf.add_str(text)
    buf.direction = "rtl"
    buf.script = "Arab"
    buf.language = "ar"
    hb.shape(font, buf)
    glyphs = []
    total = 0
    for info, pos in zip(buf.glyph_infos, buf.glyph_positions):
        glyphs.append((info.codepoint, total + pos.x_offset, pos.y_offset))
        total += pos.x_advance
    assert glyphs, "shaping produced no glyphs"
    return glyphs, total, face.upem


def _shape_ctypes(text, wght, soname):
    """Shape Arabic text with the system libharfbuzz via ctypes."""
    import ctypes
    hb = ctypes.CDLL(soname)

    class HbVariation(ctypes.Structure):
        _fields_ = [("tag", ctypes.c_uint), ("value", ctypes.c_float)]

    class HbGlyphInfo(ctypes.Structure):
        _fields_ = [("codepoint", ctypes.c_uint), ("mask", ctypes.c_uint),
                    ("cluster", ctypes.c_uint), ("var1", ctypes.c_uint), ("var2", ctypes.c_uint)]

    class HbGlyphPosition(ctypes.Structure):
        _fields_ = [("x_advance", ctypes.c_int), ("y_advance", ctypes.c_int),
                    ("x_offset", ctypes.c_int), ("y_offset", ctypes.c_int),
                    ("var", ctypes.c_int)]

    hb.hb_blob_create_from_file.argtypes = [ctypes.c_char_p]
    hb.hb_blob_create_from_file.restype = ctypes.c_void_p
    hb.hb_face_create.argtypes = [ctypes.c_void_p, ctypes.c_uint]
    hb.hb_face_create.restype = ctypes.c_void_p
    hb.hb_face_get_upem.argtypes = [ctypes.c_void_p]
    hb.hb_face_get_upem.restype = ctypes.c_uint
    hb.hb_font_create.argtypes = [ctypes.c_void_p]
    hb.hb_font_create.restype = ctypes.c_void_p
    hb.hb_font_set_variations.argtypes = [ctypes.c_void_p, ctypes.POINTER(HbVariation), ctypes.c_uint]
    hb.hb_buffer_create.argtypes = []
    hb.hb_buffer_create.restype = ctypes.c_void_p
    hb.hb_buffer_add_utf8.argtypes = [ctypes.c_void_p, ctypes.c_char_p, ctypes.c_int, ctypes.c_int, ctypes.c_int]
    hb.hb_buffer_set_direction.argtypes = [ctypes.c_void_p, ctypes.c_int]
    hb.hb_buffer_set_script.argtypes = [ctypes.c_void_p, ctypes.c_uint]
    hb.hb_buffer_set_language.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
    hb.hb_shape.argtypes = [ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p, ctypes.c_uint]
    hb.hb_buffer_get_length.argtypes = [ctypes.c_void_p]
    hb.hb_buffer_get_length.restype = ctypes.c_uint
    hb.hb_buffer_get_glyph_infos.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_uint)]
    hb.hb_buffer_get_glyph_infos.restype = ctypes.POINTER(HbGlyphInfo)
    hb.hb_buffer_get_glyph_positions.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_uint)]
    hb.hb_buffer_get_glyph_positions.restype = ctypes.POINTER(HbGlyphPosition)

    def tag(s):
        return struct.unpack(">I", s.encode())[0]

    blob = hb.hb_blob_create_from_file(str(FONT_VAR).encode())
    assert blob, f"harfbuzz could not open {FONT_VAR}"
    face = hb.hb_face_create(blob, 0)
    font = hb.hb_font_create(face)
    upem = hb.hb_face_get_upem(face)

    v = HbVariation(tag("wght"), float(wght))
    hb.hb_font_set_variations(font, ctypes.byref(v), 1)

    buf = hb.hb_buffer_create()
    hb.hb_buffer_add_utf8(buf, text.encode("utf-8"), -1, 0, -1)
    hb.hb_buffer_set_direction(buf, 5)  # HB_DIRECTION_RTL
    hb.hb_buffer_set_script(buf, tag("Arab"))
    hb.hb_buffer_set_language(buf, None)
    hb.hb_shape(font, buf, None, 0)

    length = hb.hb_buffer_get_length(buf)
    assert length > 0, "shaping produced no glyphs"
    infos = hb.hb_buffer_get_glyph_infos(buf, ctypes.byref(ctypes.c_uint(length)))
    poss = hb.hb_buffer_get_glyph_positions(buf, ctypes.byref(ctypes.c_uint(length)))

    glyphs = []
    total = 0
    for i in range(length):
        gi, gp = infos[i], poss[i]
        glyphs.append((gi.codepoint, total + gp.x_offset, gp.y_offset))
        total += gp.x_advance
    return glyphs, total, upem


def glyph_paths_svg(glyphs, upem, scale):
    """Shaped glyph outlines as one SVG path, origin at the word's left edge.

    Returns (path, ink_bbox); y is already flipped for SVG/Android.
    """
    from fontTools.ttLib import TTFont
    from fontTools.pens.svgPathPen import SVGPathPen
    from fontTools.pens.boundsPen import BoundsPen
    from fontTools.pens.transformPen import TransformPen
    from fontTools.misc.transform import Transform
    from fontTools.varLib.instancer import instantiateVariableFont

    font = TTFont(str(FONT_VAR))
    instantiateVariableFont(font, {"wght": W600}, inplace=True)
    glyphset = font.getGlyphSet()
    order = font.getGlyphOrder()

    parts = []
    minx = miny = float("inf")
    maxx = maxy = float("-inf")
    for gid, dx, dy in glyphs:
        glyph = glyphset[order[gid]]
        t = Transform(scale, 0, 0, -scale, dx * scale, -dy * scale)
        pen = SVGPathPen(glyphset, ntos=lambda v: f"{v:.2f}")
        glyph.draw(TransformPen(pen, t))
        d = pen.getCommands()
        if d:
            parts.append(d)
        bpen = BoundsPen(glyphset)
        glyph.draw(bpen)
        if bpen.bounds:
            x0, y0, x1, y1 = bpen.bounds
            for gx, gy in ((x0, y0), (x1, y1)):
                px = gx * scale + dx * scale
                py = -gy * scale - dy * scale
                minx, miny = min(minx, px), min(miny, py)
                maxx, maxy = max(maxx, px), max(maxy, py)
    return " ".join(parts), (minx, miny, maxx, maxy)


def fmt(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return s if s else "0"


def build_paths():
    """Shape the word, place it, and draw the dome. Returns (word, dome, ink)."""
    ensure_fonttools()
    glyphs, _, upem = hb_shape_word(WORD, W600)
    _, probe = glyph_paths_svg(glyphs, upem, 1.0)
    scale = WORD_W / (probe[2] - probe[0])
    word_path, ink = glyph_paths_svg(glyphs, upem, scale)
    w, h = ink[2] - ink[0], ink[3] - ink[1]

    cap_top = WORD_CY - h / 2
    ox = 54.0 - (ink[0] + ink[2]) / 2
    oy = WORD_CY - (ink[1] + ink[3]) / 2
    word = translate_path(word_path, ox, oy)

    x0 = 54 - DOME_SPAN / 2
    x1 = 54 + DOME_SPAN / 2
    foot = cap_top + DOME_FOOT
    apex = cap_top - DOME_RISE
    dome = (f"M{fmt(x0)},{fmt(foot)} "
            f"Q54,{fmt(2 * apex - foot)} {fmt(x1)},{fmt(foot)}")
    print(f"word ink: {w:.1f} x {h:.1f} dp, cap line {cap_top:.1f}, "
          f"dome span {DOME_SPAN:.0f} apex {apex:.1f}")
    return word, dome, (w, h)


def translate_path(d, dx, dy):
    """Translate an absolute-command SVG path by (dx, dy)."""
    import re
    tokens = re.findall(r"([MLQCZHV])|(-?\d*\.?\d+)", d)
    seq, cur, nums = [], None, []
    for cmd, num in tokens:
        if cmd:
            if cur:
                seq.append((cur, nums))
            cur, nums = cmd, []
        elif num != "":
            nums.append(float(num))
    if cur:
        seq.append((cur, nums))
    out = []
    for cmd, nums in seq:
        if cmd in ("M", "L"):
            out.append(cmd + fmt(nums[0] + dx) + "," + fmt(nums[1] + dy))
            rest = nums[2:]
            while rest:
                out.append(cmd + fmt(rest[0] + dx) + "," + fmt(rest[1] + dy))
                rest = rest[2:]
        elif cmd == "Q":
            for k in range(0, len(nums), 4):
                out.append(cmd + fmt(nums[k] + dx) + "," + fmt(nums[k + 1] + dy)
                           + " " + fmt(nums[k + 2] + dx) + "," + fmt(nums[k + 3] + dy))
        elif cmd == "C":
            for k in range(0, len(nums), 6):
                out.append("C" + " ".join(
                    fmt(nums[k + j] + (dx if j % 2 == 0 else dy)) for j in range(6)))
        elif cmd == "H":
            out.append(cmd + fmt(nums[0] + dx))
        elif cmd == "V":
            out.append(cmd + fmt(nums[0] + dy))
        elif cmd == "Z":
            out.append("Z")
    return "".join(out)


def verify_safe_zone(word, dome):
    """Assert every inked point (stroke width included) fits the mask circle."""
    worst = 0.0
    for contour in _contours(word):
        for x, y in contour:
            worst = max(worst, math.hypot(x - 54.0, y - 54.0))
    for contour in _contours(dome, steps=64):
        for x, y in contour:
            worst = max(worst, math.hypot(x - 54.0, y - 54.0) + DOME_STROKE / 2)
    print(f"safe-zone worst radius: {worst:.1f} (mask circle r{SAFE:.0f}, limit r32)")
    assert worst <= 32.0, f"mark exceeds the safe zone: {worst:.1f} > 32"
    return worst


def vector_xml(path_data, w=108, h=108):
    body = path_data
    return (
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{w}dp" android:height="{h}dp"\n'
        f'    android:viewportWidth="{w}" android:viewportHeight="{h}">\n'
        f'{body}\n'
        '</vector>\n'
    )


def ink_paths(fill):
    """The word and the dome as one Android vector body at 108dp."""
    word, dome, _ = build_paths()
    verify_safe_zone(word, dome)
    return (
        f'    <path android:pathData="{word}" android:fillColor="{fill}"/>\n'
        f'    <path android:pathData="{dome}" android:strokeColor="{fill}"\n'
        f'        android:strokeWidth="{fmt(DOME_STROKE)}" android:strokeLineCap="round"/>'
    )


def write_adaptive():
    fg = vector_xml(ink_paths(INK))
    mono = vector_xml(ink_paths("#FFFFFF"))
    (RES / "drawable").mkdir(parents=True, exist_ok=True)
    (RES / "drawable" / "ic_launcher_foreground.xml").write_text(fg)
    (RES / "drawable" / "ic_launcher_monochrome.xml").write_text(mono)

    colors = RES / "values" / "colors.xml"
    entry = f'    <color name="ic_launcher_background">{BG}</color>\n'
    if colors.exists():
        txt = colors.read_text()
        import re
        txt = re.sub(r'<color name="ic_launcher_background">#[0-9A-Fa-f]{6,8}</color>\n?', "", txt)
        txt = txt.replace("</resources>", entry + "</resources>")
        colors.write_text(txt)
    else:
        colors.write_text("<resources>\n" + entry + "</resources>\n")

    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        (anydpi / name).write_text(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
            '    <background android:drawable="@color/ic_launcher_background"/>\n'
            '    <foreground android:drawable="@drawable/ic_launcher_foreground"/>\n'
            '    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>\n'
            '</adaptive-icon>\n')


def write_notification():
    """The same mark, white and flat, in a 24dp viewport for the status bar.

    The paths stay in 108dp space and a group maps the launcher's 72dp window
    onto the 24dp canvas, so both files come from one geometry.
    """
    word, dome, _ = build_paths()
    k = 24.0 / (108.0 - 2 * CROP)
    body = (
        f'    <group android:scaleX="{k:.4f}" android:scaleY="{k:.4f}"\n'
        f'        android:translateX="{fmt(-CROP * k)}" android:translateY="{fmt(-CROP * k)}">\n'
        f'        <path android:pathData="{word}" android:fillColor="#FFFFFF"/>\n'
        f'        <path android:pathData="{dome}" android:strokeColor="#FFFFFF"\n'
        f'            android:strokeWidth="{fmt(DOME_STROKE)}" android:strokeLineCap="round"/>\n'
        f'    </group>'
    )
    text = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<!-- The app mark in the shade: solid white, alpha only, no colour.\n'
        '     Regenerate with tools/build_icon.py — never hand-edit. -->\n'
        + vector_xml(body, 24, 24)
    )
    (RES / "drawable" / "ic_notification.xml").write_text(text)


def build_legacy(word, dome):
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for d, px in densities.items():
        for shape in ("ic_launcher", "ic_launcher_round"):
            img = _render_icon(px, shape, word, dome)
            out = RES / f"mipmap-{d}"
            out.mkdir(parents=True, exist_ok=True)
            img.save(out / f"{shape}.png")
    out = REPO / "docs" / "design" / "icon-preview-1024.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    _render_icon(1024, "ic_launcher", word, dome, ss=4).save(out)
    print(f"preview -> {out}")


def _render_icon(px, shape, word, dome, ss=SS):
    from PIL import Image, ImageChops, ImageDraw

    W = px * ss
    s = W / 72.0

    def win(x, y):
        return ((x - CROP) * s, (y - CROP) * s)

    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if shape == "ic_launcher":
        d.rounded_rectangle([0, 0, W - 1, W - 1], radius=int(W * 0.229), fill=BG)
    else:
        d.ellipse([0, 0, W - 1, W - 1], fill=BG)

    pts = [win(x, y) for x, y in _contours(dome, steps=64)[0]]
    width = DOME_STROKE * s
    d.polygon(_ribbon(pts, width), fill=INK)
    cap = width / 2
    for x, y in (pts[0], pts[-1]):
        d.ellipse([x - cap, y - cap, x + cap, y + cap], fill=INK)

    ink, holes = Image.new("1", (W, W), 0), Image.new("1", (W, W), 0)
    for c in _contours(word):
        if len(c) < 3:
            continue
        layer = Image.new("1", (W, W), 0)
        ImageDraw.Draw(layer).polygon([win(x, y) for x, y in c], fill=1)
        if _signed_area(c) >= 0:
            ink = ImageChops.logical_or(ink, layer)
        else:
            holes = ImageChops.logical_or(holes, layer)
    mask = ImageChops.logical_and(ink, ImageChops.invert(holes))
    layer = Image.new("RGBA", (W, W), INK)
    layer.putalpha(mask.convert("L"))
    img.alpha_composite(layer)

    return img.resize((px, px), Image.BOX)


def _ribbon(points, width):
    half = width / 2.0
    left, right = [], []
    for i, (x, y) in enumerate(points):
        if i == 0:
            tx, ty = points[1][0] - x, points[1][1] - y
        elif i == len(points) - 1:
            tx, ty = x - points[i - 1][0], y - points[i - 1][1]
        else:
            tx, ty = points[i + 1][0] - points[i - 1][0], points[i + 1][1] - points[i - 1][1]
        n = math.hypot(tx, ty) or 1.0
        nx, ny = -ty / n, tx / n
        left.append((x + nx * half, y + ny * half))
        right.append((x - nx * half, y - ny * half))
    return left + right[::-1]


def _signed_area(contour):
    a = 0.0
    for i in range(len(contour) - 1):
        x0, y0 = contour[i]
        x1, y1 = contour[i + 1]
        a += x0 * y1 - x1 * y0
    return a / 2.0


def _contours(path_data, steps=14):
    """Flatten an absolute M/L/H/V/Q/C/Z path into polylines."""
    import re
    tokens = re.findall(r"[MLHVQCZ]|-?\d*\.?\d+(?:[eE]-?\d+)?", path_data)
    out, pts = [], []
    cur = (0.0, 0.0)
    start = cur
    cmd = None
    i = 0
    while i < len(tokens):
        tok = tokens[i]
        if tok in "MLHVQCZ":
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
            cx, cy = float(tokens[i]), float(tokens[i + 1])
            x, y = float(tokens[i + 2]), float(tokens[i + 3])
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


def main():
    ensure_fonttools()
    word, dome, _ = build_paths()
    verify_safe_zone(word, dome)
    write_adaptive()
    write_notification()
    build_legacy(word, dome)
    print("icon assets written.")


if __name__ == "__main__":
    main()
