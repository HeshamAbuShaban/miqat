#!/usr/bin/env python3
"""Build the Miqat launcher icon from the LOCKED design (design-brief.md §0):

    variant 2 — gold «الميقات» wordmark (Reem Kufi, wght 600) + thin day-arc
    beneath with one gold point, on a deep-navy squircle.

Outputs (app/src/main/res):
  drawable/ic_launcher_foreground.xml   gold wordmark+arc+point, viewport 108
  drawable/ic_launcher_monochrome.xml   white version for themed icons
  values/colors.xml                     ic_launcher_background = #0D1424
  mipmap-anydpi-v26/ic_launcher.xml     adaptive (background/foreground/monochrome)
  mipmap-anydpi-v26/ic_launcher_round.xml
  mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png      legacy (API 24/25)
  mipmap-*/ic_launcher_round.png
plus docs/design/icon-preview-512.png for human review.

Self-verifying: asserts every inked point of the foreground fits inside the
66dp adaptive safe zone (r=33 from center, with 2dp margin), so circular
masks can never clip the wordmark.

Dependencies: fonttools (pure python, vendored on first run into tools/_vendor,
gitignored) + system libharfbuzz via ctypes. Offline after first run.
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
W600 = 600
NAVY = "#0D1424"
GOLD_STOPS = [(0.0, "#F8E7AE"), (0.45, "#EAC964"), (0.78, "#C9962E"), (1.0, "#A97B22")]
ARC_GOLD = "#EAC964"
POINT_CREAM = "#F8E7AE"
# Drawn geometry. The raster used to paint the word with PIL text and a
# 1.35 fudge factor, which is why the legacy icons bled to the edges; these
# are the single source of truth for both the vectors and the rasters.
WORD_W = 50.0          # ink width inside the 108 viewport (visible area is 72)
WORD_CY = 47.0         # ink centre, a little above the box centre
ARC_W = 42.0           # arc span
ARC_Y = 71.0           # arc endpoints
ARC_DROP = 6.0         # apex rise above the endpoints
ARC_STROKE = 2.8       # 1.6dp vanished at 48px, 2.8dp survives
POINT_R = 3.0          # the sun dot
# A launcher shows the middle 72dp of the 108dp adaptive layer. The legacy
# rasters used to map 108dp onto the bitmap, so the word came out at 21px on
# a 48px icon; they now use the same 72dp window the mask uses.
CROP = 18.0
SS = 6                 # supersampling factor for the legacy rasters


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
    """Shape Arabic text and return (glyphs, total_advance, upem).

    Prefers the system libharfbuzz (ctypes); falls back to the pure-wheel
    `uharfbuzz` binding when the system library is absent (headless CI, this
    sandbox). Both return the same shaped result.
    """
    import ctypes.util
    soname = ctypes.util.find_library("harfbuzz")
    if soname:
        return _shape_ctypes(text, wght, soname)
    return _shape_uharfbuzz(text, wght)


def _shape_uharfbuzz(text, wght):
    """Shaping through the `uharfbuzz` wheel (bundled harfbuzz)."""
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
    """Shape Arabic text with system libharfbuzz via ctypes.

    Returns list of (glyph_id, x_offset, y_offset) and total advance, in font
    units, with the wght variation applied.
    """
    import ctypes
    hb = ctypes.CDLL(soname)

    class HbVariation(ctypes.Structure):
        _fields_ = [("tag", ctypes.c_uint), ("value", ctypes.c_float)]

    class HbGlyphInfo(ctypes.Structure):
        _fields_ = [("codepoint", ctypes.c_uint), ("mask", ctypes.c_uint),
                    ("cluster", ctypes.c_uint), ("var1", ctypes.c_uint), ("var2", ctypes.c_uint)]

    class HbGlyphPosition(ctypes.Structure):
        # this libharfbuzz ABI: x_adv, y_adv, x_off, y_off, var (5 x int32)
        _fields_ = [("x_advance", ctypes.c_int), ("y_advance", ctypes.c_int),
                    ("x_offset", ctypes.c_int), ("y_offset", ctypes.c_int),
                    ("var", ctypes.c_int)]

    # FULL signatures — without these, ctypes truncates 64-bit pointers.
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
        # raw y_offset: positive = up in font space (y-up)
        glyphs.append((gi.codepoint, total + gp.x_offset, gp.y_offset))
        total += gp.x_advance
    return glyphs, total, upem


def glyph_paths_svg(glyphs, upem, scale, word_width_units):
    """Extract shaped glyph outlines as one SVG path (y already flipped).

    Returns (svg_path, ink_bbox) with ink in *icon units after scale*,
    origin at the shaped word's LEFT edge, baseline at y=0.
    """
    from fontTools.ttLib import TTFont
    from fontTools.pens.svgPathPen import SVGPathPen
    from fontTools.pens.boundsPen import BoundsPen
    from fontTools.pens.transformPen import TransformPen
    from fontTools.misc.transform import Transform

    font = TTFont(str(FONT_VAR))
    from fontTools.varLib.instancer import instantiateVariableFont
    instantiateVariableFont(font, {"wght": W600}, inplace=True)
    glyphset = font.getGlyphSet()
    order = font.getGlyphOrder()

    parts = []
    minx = miny = float("inf")
    maxx = maxy = float("-inf")
    for gid, dx, dy in glyphs:
        gname = order[gid]
        glyph = glyphset[gname]
        t = Transform(scale, 0, 0, -scale, dx * scale, -dy * scale)  # flip y (font y-up -> svg y-down)
        pen = SVGPathPen(glyphset, ntos=lambda v: f"{v:.2f}")
        tpen = TransformPen(pen, t)
        glyph.draw(tpen)
        d = pen.getCommands()
        if d:
            parts.append(d)
        bpen = BoundsPen(glyphset)
        glyph.draw(bpen)
        if bpen.bounds:
            x0, y0, x1, y1 = bpen.bounds
            # transform: x' = x*s + dx*s ; y' = -y*s - dy*s
            for (gx, gy) in [(x0, y0), (x1, y1)]:
                px = (gx * scale) + dx * scale
                py = (-gy * scale) - dy * scale
                minx, miny = min(minx, px), min(miny, py)
                maxx, maxy = max(maxx, px), max(maxy, py)
    ink = (minx, miny, maxx, maxy)
    return " ".join(parts), ink


def fmt(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return s if s else "0"


def build_foreground_svg_paths():
    """Shape the word, return (word_path_108, arc_path_108, point_cx_cy_r)."""
    ensure_fonttools()
    glyphs, total_adv, upem = hb_shape_word(WORD, W600)
    # measure ink at unit scale, then fit mask-safe (see verify_safe_zone):
    # measured ink at scale 1: width W_u, height H_u -> aspect ~2.79
    _, ink_probe = glyph_paths_svg(glyphs, upem, 1.0, total_adv)
    ink_w_u = ink_probe[2] - ink_probe[0]
    aspect = ink_w_u / (ink_probe[3] - ink_probe[1])
    # fit inside r=31 circle with the arc below: word w=48 -> h=48/aspect
    scale = WORD_W / ink_w_u
    word_path, ink = glyph_paths_svg(glyphs, upem, scale, total_adv)
    w = ink[2] - ink[0]
    h = ink[3] - ink[1]
    print(f"word ink: {w:.1f} x {h:.1f} dp (aspect {aspect:.2f}) at scale {scale:.5f} ({len(glyphs)} glyphs)")

    # Layout inside 108x108 (center 54,54), everything within r<=31:
    # word centered at 45dp, arc beneath it with its sun dot resting on the
    # apex. The old 1.6dp arc and 2.8dp dot turned into a grey smudge at mdpi.
    word_cx, word_cy = 54.0, WORD_CY
    ox = word_cx - (ink[0] + w / 2)
    oy = word_cy - (ink[1] + h / 2)
    word_path_t = translate_path(word_path, ox, oy)

    x0, x1 = 54 - ARC_W / 2, 54 + ARC_W / 2
    arc_path = (f"M{fmt(x0)},{fmt(ARC_Y)} Q54,{fmt(ARC_Y - 2 * ARC_DROP)} {fmt(x1)},{fmt(ARC_Y)}")
    apex_y = ARC_Y - ARC_DROP
    point = (54.0, apex_y - 3.2, POINT_R)  # sun resting on the arc
    return word_path_t, arc_path, point, (ox, oy, ink, scale)


def translate_path(d, dx, dy):
    """Translate an absolute-command SVG path by (dx, dy)."""
    import re
    out = []
    i = 0
    tokens = re.findall(r"([MLQCZHV])|(-?\d*\.?\d+)", d)
    cur_cmd = None
    nums = []
    seq = []
    for cmd, num in tokens:
        if cmd:
            if cur_cmd:
                seq.append((cur_cmd, nums))
            cur_cmd, nums = cmd, []
        elif num != "":
            nums.append(float(num))
    if cur_cmd:
        seq.append((cur_cmd, nums))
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
        elif cmd in ("H",):
            out.append(cmd + fmt(nums[0] + dx))
        elif cmd in ("V",):
            out.append(cmd + fmt(nums[0] + dy))
        elif cmd == "Z":
            out.append("Z")
    return "".join(out)


def verify_safe_zone(word_path, arc_path, point):
    """Assert every inked point (stroke width included) fits r<=31 of (54,54).

    Measures the FLATTENED outlines: bezier control handles can sit outside
    the ink, so testing raw path coordinates over-reports the radius.
    """
    worst = 0.0
    for contour in _contours(word_path):
        for x, y in contour:
            worst = max(worst, math.hypot(x - 54.0, y - 54.0))
    # the arc is a stroke: its ink extends half a stroke past every point
    for contour in _contours(arc_path, steps=64):
        for x, y in contour:
            worst = max(worst, math.hypot(x - 54.0, y - 54.0) + ARC_STROKE / 2)
    worst = max(worst, math.hypot(point[0] - 54, point[1] - 54) + point[2])
    print(f"safe-zone worst radius: {worst:.1f} (limit 31, circle mask 33)")
    assert worst <= 31.0, f"icon ink exceeds safe zone: {worst:.1f} > 31"
    return worst


def vector_xml(path_data, w=108, h=108):
    return (
        f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    xmlns:aapt="http://schemas.android.com/aapt"\n'
        f'    android:width="{w}dp" android:height="{h}dp"\n'
        f'    android:viewportWidth="{w}" android:viewportHeight="{h}">\n'
        f'{path_data}\n'
        f'</vector>\n'
    )


def gold_path_xml(path_data):
    """A word path filled with the 4-stop vertical gold gradient (design §0)."""
    gstops = "".join(
        f'\n              <item android:offset="{o}" android:color="{c}"/>' for o, c in GOLD_STOPS
    )
    grad = (
        f'''        <aapt:attr name="android:fillColor">
          <gradient
              android:type="linear"
              android:startX="0" android:startY="30"
              android:endX="0" android:endY="56">{gstops}
          </gradient>
        </aapt:attr>'''
    )
    return (
        f'    <path\n        android:pathData="{path_data}">\n{grad}\n    </path>'
    )


def main():
    ensure_fonttools()
    word_path, arc_path, point, meta = build_foreground_svg_paths()
    verify_safe_zone(word_path, arc_path, point)

    pcx, pcy, pr = point
    word_xml = gold_path_xml(word_path)
    arc_xml = (
        f'    <path\n        android:pathData="{arc_path}"\n'
        f'        android:strokeColor="{ARC_GOLD}" android:strokeWidth="{fmt(ARC_STROKE)}"\n'
        f'        android:strokeLineCap="round"/>\n'
        f'    <path\n        android:pathData="M{fmt(pcx - pr)},{fmt(pcy)}a{fmt(pr)},{fmt(pr)} 0 1,1 {fmt(2 * pr)},0a{fmt(pr)},{fmt(pr)} 0 1,1 {fmt(-2 * pr)},0"\n'
        f'        android:fillColor="{POINT_CREAM}"/>'
    )

    fg = vector_xml(word_xml + "\n" + arc_xml)
    mono_word = f'    <path android:pathData="{word_path}" android:fillColor="#FFFFFF"/>'
    mono = vector_xml(
        mono_word + "\n"
        + f'    <path android:pathData="{arc_path}" android:strokeColor="#FFFFFF" android:strokeWidth="{fmt(ARC_STROKE)}" android:strokeLineCap="round"/>\n'
        + f'    <path android:pathData="M{fmt(pcx - pr)},{fmt(pcy)}a{fmt(pr)},{fmt(pr)} 0 1,1 {fmt(2 * pr)},0a{fmt(pr)},{fmt(pr)} 0 1,1 {fmt(-2 * pr)},0" android:fillColor="#FFFFFF"/>'
    )

    (RES / "drawable").mkdir(parents=True, exist_ok=True)
    (RES / "drawable" / "ic_launcher_foreground.xml").write_text(fg)
    (RES / "drawable" / "ic_launcher_monochrome.xml").write_text(mono)

    colors_path = RES / "values" / "colors.xml"
    entry = '    <color name="ic_launcher_background">#0D1424</color>\n'
    if colors_path.exists():
        txt = colors_path.read_text()
        if "ic_launcher_background" not in txt:
            txt = txt.replace("</resources>", entry + "</resources>")
            colors_path.write_text(txt)
    else:
        colors_path.write_text('<resources>\n' + entry + '</resources>\n')

    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    (anydpi / "ic_launcher.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@color/ic_launcher_background"/>\n'
        '    <foreground android:drawable="@drawable/ic_launcher_foreground"/>\n'
        '    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>\n'
        '</adaptive-icon>\n')
    (anydpi / "ic_launcher_round.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@color/ic_launcher_background"/>\n'
        '    <foreground android:drawable="@drawable/ic_launcher_foreground"/>\n'
        '    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>\n'
        '</adaptive-icon>\n')

    build_legacy_pngs(word_path, arc_path, point)
    print("icon assets written.")


def build_legacy_pngs(word_path, arc_path, point):
    """API 24/25 fallback PNGs + review preview.

    Every pixel comes from the SAME vector geometry the adaptive icon uses —
    no PIL text, no fudge factor — and is supersampled then downsampled, so
    the word keeps its counters and the 2.8dp arc survives at 48px.
    """
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for d, px in densities.items():
        for shape in ("ic_launcher", "ic_launcher_round"):
            img = _render_icon(px, shape, word_path, arc_path, point)
            out = RES / f"mipmap-{d}"
            out.mkdir(parents=True, exist_ok=True)
            img.save(out / f"{shape}.png")
    # 512 review preview (squircle)
    out = REPO / "docs" / "design" / "icon-preview-512.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    _render_icon(512, "ic_launcher", word_path, arc_path, point, ss=4).save(out)
    print(f"preview -> {out}")


def _render_icon(px, shape, word_path, arc_path, point, ss=SS):
    """Rasterize the icon box at px, drawing at px*ss first."""
    from PIL import Image, ImageChops, ImageDraw

    W = px * ss
    s = W / 72.0

    def win(x, y):
        """108-unit icon space -> the 72dp window the launcher shows."""
        return ((x - CROP) * s, (y - CROP) * s)

    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if shape == "ic_launcher":
        d.rounded_rectangle([0, 0, W - 1, W - 1], radius=int(W * 0.229), fill=NAVY)
    else:
        d.ellipse([0, 0, W - 1, W - 1], fill=NAVY)

    # arc: flattened quadratic, thick stroke, round caps
    # Stroke the arc as a filled ribbon (offset outline + round caps): PIL's
    # thick polyline leaves a 1px seam along the curve at high scale.
    arc = _contours(arc_path, steps=64)[0]
    arc_pts = [win(x, y) for x, y in arc]
    width = ARC_STROKE * s
    d.polygon(_ribbon(arc_pts, width), fill=ARC_GOLD)
    cap = width / 2
    for x, y in (arc_pts[0], arc_pts[-1]):
        d.ellipse([x - cap, y - cap, x + cap, y + cap], fill=ARC_GOLD)

    # the sun dot, resting on the arc
    pcx, pcy, pr = point
    r = pr * s
    cx, cy = win(pcx, pcy)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=POINT_CREAM)

    # the word: XOR the glyph contours into a mask, fill it with the 4-stop
    # gold gradient, composite. Holes (ق، ي) stay open because the outer and
    # inner contours have opposite winding.
    # Nonzero winding: union every contour of one direction, subtract the
    # other. A plain XOR breaks where a glyph's own strokes overlap (the ق
    # bowl), which is exactly where the previous raster looked chewed.
    ink, holes = Image.new("1", (W, W), 0), Image.new("1", (W, W), 0)
    ys = []
    for c in _contours(word_path):
        if len(c) < 3:  # a degenerate move/close pair inks nothing
            continue
        layer = Image.new("1", (W, W), 0)
        ImageDraw.Draw(layer).polygon([win(x, y) for x, y in c], fill=1)
        if _signed_area(c) >= 0:
            ink = ImageChops.logical_or(ink, layer)
        else:
            holes = ImageChops.logical_or(holes, layer)
        ys += [y for _, y in c]
    mask = ImageChops.logical_and(ink, ImageChops.invert(holes))
    y0, y1 = (min(ys) - CROP) * s, (max(ys) - CROP) * s
    grad = Image.new("RGB", (1, W))
    for y in range(W):
        t = 0.0 if y1 <= y0 else min(1.0, max(0.0, (y - y0) / (y1 - y0)))
        grad.putpixel((0, y), _gradient_at(t))
    grad = grad.resize((W, W))
    layer = grad.convert("RGBA")
    layer.putalpha(mask.convert("L"))
    img.alpha_composite(layer)

    # BOX, not LANCZOS: the Lanczos kernel rings, and its undershoot drew a
    # dark halo around the gold — the "hairline" on the arc and the word.
    return img.resize((px, px), Image.BOX)


def _ribbon(points, width):
    """A constant-width outline around a polyline (no miter spikes)."""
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
    """Shoelace, y-down: the sign separates an outline from a counter."""
    a = 0.0
    for i in range(len(contour) - 1):
        x0, y0 = contour[i]
        x1, y1 = contour[i + 1]
        a += x0 * y1 - x1 * y0
    return a / 2.0


def _gradient_at(t):
    """The four brand stops, linearly interpolated (matches GOLD_STOPS)."""
    stops = [(o, tuple(int(c[i:i + 2], 16) for i in (1, 3, 5))) for o, c in GOLD_STOPS]
    for i in range(len(stops) - 1):
        o0, c0 = stops[i]
        o1, c1 = stops[i + 1]
        if o0 <= t <= o1:
            k = 0.0 if o1 == o0 else (t - o0) / (o1 - o0)
            return tuple(round(c0[j] + (c1[j] - c0[j]) * k) for j in range(3))
    return stops[-1][1]


def _contours(path_data, steps=14):
    """Flatten an absolute M/L/H/V/Q/C/Z path into polylines (fontTools emits
    exactly these commands, so no full SVG parser is needed)."""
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
            cmd = "L"  # implicit line-to after a moveto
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


if __name__ == "__main__":
    main()
