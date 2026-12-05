#!/usr/bin/env python3
"""
Handcrafted procedural 16-bit Amiga/SNES workshop pixel-art generator for Gizmo Works.
Generates:
- 5 widescreen 16:9 workshop backdrops (1024x576, 4x nearest-upscaled 256x144 Bayer pixel grid)
- 36 isolated 1:1 sprites on flat #FF00FF magenta with crisp #101420 outlines,
  multi-tone shading, generous margins, and strictly zero pink/magenta on subjects.
Outputs raw .jpg files into ART_DIR so scripts/process_sprites.py executes
corner-BFS alpha-cut, interior cutouts, 2px despill, tight-crop/resize, and
dark checkerboard contact-sheet QA identically to image-generator outputs.
"""

from __future__ import annotations

import math
import os
import numpy as np
from PIL import Image, ImageDraw

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/ee2f7668-d446-4fd6-9b02-a1a07176bced"
MAGENTA = (255, 0, 255)
OUTLINE = (16, 20, 32)

BAYER_4X4 = np.array([
    [0, 8, 2, 10],
    [12, 4, 14, 6],
    [3, 11, 1, 9],
    [15, 7, 13, 5],
], dtype=np.float32) / 16.0 - 0.5


def save_raw(name: str, img: Image.Image) -> None:
    os.makedirs(ART_DIR, exist_ok=True)
    out = os.path.join(ART_DIR, f"{name}_0001.jpg")
    img.convert("RGB").save(out, quality=98, subsampling=0)


def px_canvas(pw: int = 128, ph: int = 128) -> tuple[Image.Image, ImageDraw.ImageDraw]:
    im = Image.new("RGB", (pw, ph), MAGENTA)
    return im, ImageDraw.Draw(im)


def upscale_sprite(im: Image.Image, scale: int = 4) -> Image.Image:
    return im.resize((im.width * scale, im.height * scale), Image.Resampling.NEAREST)


def dither_grid(pw: int, ph: int, top_rgb: tuple[int, int, int], bot_rgb: tuple[int, int, int]) -> np.ndarray:
    y_norm = np.linspace(0.0, 1.0, ph)[:, None]
    bayer = np.tile(BAYER_4X4, (ph // 4 + 1, pw // 4 + 1))[:ph, :pw]
    t = np.clip(y_norm + bayer * 0.09, 0.0, 1.0)[..., None]
    c0 = np.array(top_rgb, dtype=np.float32)
    c1 = np.array(bot_rgb, dtype=np.float32)
    return np.clip(c0 * (1.0 - t) + c1 * t, 0, 255).astype(np.uint8)


# ---------------------------------------------------------------------------
# 5 Widescreen 16-Bit Workshop Backdrops (256x144 pixel art -> 1024x576)
# ---------------------------------------------------------------------------

def generate_backdrops() -> None:
    pw, ph = 256, 144

    # 1. bg_workshop_wood: Warm oak pegboard + workbench framing at far edges
    arr = dither_grid(pw, ph, (46, 31, 22), (30, 20, 15))
    # Subtle pegboard holes across center wall
    for y in range(16, ph - 16, 8):
        for x in range(20, pw - 20, 8):
            arr[y, x] = (22, 14, 10)
    im = Image.fromarray(arr, mode="RGB")
    d = ImageDraw.Draw(im)
    # Outer oak beams & shelf silhouettes only on far edges
    d.rectangle([0, 0, pw - 1, 9], fill=(68, 44, 28), outline=OUTLINE)
    d.rectangle([0, ph - 12, pw - 1, ph - 1], fill=(78, 50, 32), outline=OUTLINE)
    d.rectangle([0, 0, 12, ph - 1], fill=(58, 38, 24), outline=OUTLINE)
    d.rectangle([pw - 13, 0, pw - 1, ph - 1], fill=(58, 38, 24), outline=OUTLINE)
    # Hanging wrench & caliper silhouettes at far left/right edges
    d.rectangle([3, 24, 9, 52], fill=(95, 105, 118), outline=OUTLINE)
    d.ellipse([2, 18, 10, 26], fill=(120, 132, 148), outline=OUTLINE)
    d.rectangle([pw - 10, 22, pw - 4, 48], fill=(180, 130, 52), outline=OUTLINE)
    save_raw("bg_workshop_wood", im.resize((1024, 576), Image.Resampling.NEAREST))

    # 2. bg_workshop_clockwork: Dark slate-indigo drafting study + subtle grid + brass edge trim
    arr = dither_grid(pw, ph, (22, 30, 50), (16, 22, 38))
    for y in range(12, ph - 12, 12):
        arr[y, 12:pw - 12] = (30, 42, 68)
    for x in range(12, pw - 12, 12):
        arr[12:ph - 12, x] = (30, 42, 68)
    im = Image.fromarray(arr, mode="RGB")
    d = ImageDraw.Draw(im)
    # Brass & mahogany edge trim
    d.rectangle([0, 0, pw - 1, 8], fill=(56, 40, 26), outline=OUTLINE)
    d.rectangle([0, 8, pw - 1, 10], fill=(168, 124, 48))
    d.rectangle([0, ph - 10, pw - 1, ph - 1], fill=(56, 40, 26), outline=OUTLINE)
    d.rectangle([0, 0, 11, ph - 1], fill=(44, 32, 24), outline=OUTLINE)
    d.rectangle([pw - 12, 0, pw - 1, ph - 1], fill=(44, 32, 24), outline=OUTLINE)
    # Distant gear silhouettes tucked in top corners
    for cx, cy in [(22, 22), (pw - 23, 22)]:
        d.ellipse([cx - 8, cy - 8, cx + 8, cy + 8], fill=(38, 48, 72), outline=(64, 78, 112))
    save_raw("bg_workshop_clockwork", im.resize((1024, 576), Image.Resampling.NEAREST))

    # 3. bg_workshop_attic: Cozy timber rafters & soft diagonal skylight beam
    arr = dither_grid(pw, ph, (38, 28, 26), (24, 18, 18))
    # Subtle horizontal plank lines
    for y in range(16, ph - 12, 14):
        arr[y, :] = (20, 14, 14)
    # Soft diagonal skylight tint
    yy, xx = np.mgrid[0:ph, 0:pw]
    beam = np.exp(-((xx - (yy * 0.8 + 40)) ** 2) / (2 * 26.0 ** 2))
    arr_f = arr.astype(np.float32) + beam[..., None] * np.array([18.0, 16.0, 12.0])
    im = Image.fromarray(np.clip(arr_f, 0, 255).astype(np.uint8), mode="RGB")
    d = ImageDraw.Draw(im)
    # Diagonal attic rafters in corners
    d.polygon([(0, 0), (54, 0), (0, 38)], fill=(54, 36, 24), outline=OUTLINE)
    d.polygon([(pw - 1, 0), (pw - 55, 0), (pw - 1, 38)], fill=(54, 36, 24), outline=OUTLINE)
    d.rectangle([0, ph - 10, pw - 1, ph - 1], fill=(54, 36, 24), outline=OUTLINE)
    save_raw("bg_workshop_attic", im.resize((1024, 576), Image.Resampling.NEAREST))

    # 4. bg_workshop_lab: Slate-blue brick inventor's lab + outer corner pipes
    arr = dither_grid(pw, ph, (26, 36, 52), (18, 24, 38))
    for row, y in enumerate(range(0, ph, 10)):
        arr[y, :] = (14, 20, 32)
        offset = 10 if (row % 2) else 0
        for x in range(offset, pw, 20):
            arr[y:min(ph, y + 10), x] = (14, 20, 32)
    im = Image.fromarray(arr, mode="RGB")
    d = ImageDraw.Draw(im)
    # Copper pipes along far left/right walls only
    d.rectangle([3, 0, 8, ph - 1], fill=(120, 74, 44), outline=OUTLINE)
    d.rectangle([pw - 9, 0, pw - 4, ph - 1], fill=(120, 74, 44), outline=OUTLINE)
    d.rectangle([0, ph - 10, pw - 1, ph - 1], fill=(42, 52, 72), outline=OUTLINE)
    d.rectangle([0, 0, pw - 1, 8], fill=(42, 52, 72), outline=OUTLINE)
    save_raw("bg_workshop_lab", im.resize((1024, 576), Image.Resampling.NEAREST))

    # 5. bg_workshop_lunar: Deep midnight observatory + subtle star arch at top edge
    arr = dither_grid(pw, ph, (14, 18, 36), (18, 24, 46))
    rng = np.random.default_rng(77)
    for _ in range(55):
        sx = int(rng.integers(24, pw - 24))
        sy = int(rng.integers(4, 32))
        arr[sy, sx] = (200, 224, 248)
    im = Image.fromarray(arr, mode="RGB")
    d = ImageDraw.Draw(im)
    # Subtle cratered moon crescent in top-right far edge
    d.ellipse([pw - 42, 6, pw - 14, 34], fill=(140, 152, 176), outline=OUTLINE)
    d.ellipse([pw - 36, 12, pw - 28, 20], fill=(108, 120, 146))
    # Observatory dome arch framing top corners
    d.polygon([(0, 0), (48, 0), (0, 28)], fill=(30, 38, 62), outline=OUTLINE)
    d.polygon([(pw - 1, 0), (pw - 49, 0), (pw - 1, 28)], fill=(30, 38, 62), outline=OUTLINE)
    d.rectangle([0, ph - 10, pw - 1, ph - 1], fill=(32, 42, 68), outline=OUTLINE)
    save_raw("bg_workshop_lunar", im.resize((1024, 576), Image.Resampling.NEAREST))


# ---------------------------------------------------------------------------
# 36 Isolated 16-Bit Sprites on Flat #FF00FF Magenta
# ---------------------------------------------------------------------------

def draw_sphere(d: ImageDraw.ImageDraw, cx: int, cy: int, r: int, base: tuple[int, int, int], dark: tuple[int, int, int], hi: tuple[int, int, int]) -> None:
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=dark, outline=OUTLINE, width=2)
    d.ellipse([cx - r + 3, cy - r + 3, cx + r - 5, cy + r - 5], fill=base)
    d.ellipse([cx - r + 7, cy - r + 7, cx - 2, cy - 2], fill=hi)


def generate_sprites() -> None:
    # 1. part_tennis_ball (electric lime + white curve)
    im, d = px_canvas(64, 64)
    draw_sphere(d, 32, 32, 22, (152, 228, 36), (96, 168, 20), (218, 252, 120))
    d.arc([16, 12, 48, 52], 35, 145, fill=(248, 250, 252), width=2)
    d.arc([16, 12, 48, 52], 215, 325, fill=(248, 250, 252), width=2)
    save_raw("part_tennis_ball", upscale_sprite(im))

    # 2. part_basketball (burnt orange + black ribs)
    im, d = px_canvas(64, 64)
    draw_sphere(d, 32, 32, 24, (230, 112, 24), (168, 68, 12), (250, 174, 88))
    d.line([8, 32, 56, 32], fill=OUTLINE, width=2)
    d.line([32, 8, 32, 56], fill=OUTLINE, width=2)
    d.arc([14, 10, 40, 54], 270, 90, fill=OUTLINE, width=2)
    d.arc([24, 10, 50, 54], 90, 270, fill=OUTLINE, width=2)
    save_raw("part_basketball", upscale_sprite(im))

    # 3. part_bowling_ball (midnight navy + 3 finger holes)
    im, d = px_canvas(64, 64)
    draw_sphere(d, 32, 32, 24, (36, 52, 88), (18, 26, 48), (120, 152, 210))
    for hx, hy in [(25, 22), (33, 21), (29, 29)]:
        d.ellipse([hx - 2, hy - 2, hx + 2, hy + 2], fill=(8, 12, 22))
    save_raw("part_bowling_ball", upscale_sprite(im))

    # 4. part_balloon (crimson red #E11D48, knot at bottom)
    im, d = px_canvas(64, 64)
    d.polygon([(28, 50), (36, 50), (32, 56)], fill=(190, 18, 48), outline=OUTLINE)
    d.ellipse([13, 8, 51, 50], fill=(168, 16, 42), outline=OUTLINE, width=2)
    d.ellipse([15, 10, 47, 46], fill=(225, 29, 64))
    d.ellipse([20, 14, 30, 26], fill=(252, 164, 128))
    save_raw("part_balloon", upscale_sprite(im))

    # 5-6. fx_balloon_pop_1, fx_balloon_pop_2
    im, d = px_canvas(64, 64)
    pts = []
    for k in range(16):
        ang = k * math.pi / 8.0
        rad = 24 if k % 2 == 0 else 10
        pts.append((32 + math.cos(ang) * rad, 32 + math.sin(ang) * rad))
    d.polygon(pts, fill=(250, 204, 21), outline=OUTLINE)
    d.ellipse([24, 24, 40, 40], fill=(225, 29, 64), outline=OUTLINE)
    save_raw("fx_balloon_pop_1", upscale_sprite(im))

    im, d = px_canvas(64, 64)
    for cx, cy, r in [(18, 22, 6), (44, 20, 7), (22, 44, 6), (46, 42, 5), (32, 16, 5)]:
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(226, 232, 240), outline=OUTLINE)
    for rx, ry in [(14, 32), (48, 30), (30, 48)]:
        d.rectangle([rx - 2, ry - 2, rx + 2, ry + 2], fill=(225, 29, 64), outline=OUTLINE)
    save_raw("fx_balloon_pop_2", upscale_sprite(im))

    # 7. part_wood_plank (horizontal oak plank with brass rivets)
    im, d = px_canvas(128, 32)
    d.rectangle([6, 9, 121, 22], fill=(146, 92, 46), outline=OUTLINE, width=2)
    d.rectangle([8, 11, 119, 14], fill=(192, 130, 68))
    d.line([16, 17, 110, 17], fill=(110, 66, 30), width=1)
    for rx in [14, 113]:
        d.ellipse([rx - 2, 13, rx + 2, 17], fill=(238, 188, 68), outline=OUTLINE)
    save_raw("part_wood_plank", upscale_sprite(im))

    # 8. part_conveyor_frame (steel conveyor frame + brass rollers)
    im, d = px_canvas(128, 40)
    d.rounded_rectangle([6, 8, 121, 31], radius=10, fill=(44, 54, 72), outline=OUTLINE, width=2)
    d.rounded_rectangle([10, 11, 117, 28], radius=7, fill=(72, 86, 110))
    for rx in [18, 42, 64, 86, 109]:
        d.ellipse([rx - 6, 13, rx + 6, 26], fill=(214, 158, 48), outline=OUTLINE)
        d.ellipse([rx - 2, 17, rx + 2, 22], fill=(120, 82, 22))
    save_raw("part_conveyor_frame", upscale_sprite(im))

    # 9. part_trampoline (metal frame + glowing cyan-blue elastic pad + coils)
    im, d = px_canvas(96, 40)
    d.rectangle([10, 26, 85, 32], fill=(78, 92, 116), outline=OUTLINE, width=2)
    for sx in [18, 34, 48, 62, 77]:
        d.line([sx, 18, sx, 26], fill=(214, 162, 54), width=3)
    d.rounded_rectangle([8, 9, 87, 19], radius=4, fill=(14, 165, 233), outline=OUTLINE, width=2)
    d.rectangle([12, 11, 83, 14], fill=(125, 211, 252))
    save_raw("part_trampoline", upscale_sprite(im))

    # 10. part_seesaw_plank (oak beam + brass end caps)
    im, d = px_canvas(128, 32)
    d.rectangle([6, 10, 121, 21], fill=(168, 108, 48), outline=OUTLINE, width=2)
    d.rectangle([8, 12, 119, 14], fill=(214, 152, 82))
    d.rectangle([6, 10, 15, 21], fill=(214, 162, 48), outline=OUTLINE)
    d.rectangle([112, 10, 121, 21], fill=(214, 162, 48), outline=OUTLINE)
    d.ellipse([60, 12, 68, 20], fill=(148, 163, 184), outline=OUTLINE)
    save_raw("part_seesaw_plank", upscale_sprite(im))

    # 11. part_seesaw_fulcrum (triangular steel/brass A-frame)
    im, d = px_canvas(48, 48)
    d.polygon([(24, 10), (40, 40), (8, 40)], fill=(78, 92, 116), outline=OUTLINE)
    d.polygon([(24, 16), (34, 37), (14, 37)], fill=(116, 134, 160))
    d.ellipse([20, 8, 28, 16], fill=(238, 182, 56), outline=OUTLINE)
    save_raw("part_seesaw_fulcrum", upscale_sprite(im))

    # 12. part_domino (ivory upright tile + amber pips)
    im, d = px_canvas(48, 64)
    d.rounded_rectangle([16, 8, 31, 55], radius=3, fill=(242, 238, 222), outline=OUTLINE, width=2)
    d.line([18, 31, 29, 31], fill=OUTLINE, width=2)
    for py in [16, 22, 40, 47]:
        d.ellipse([21, py - 2, 26, py + 2], fill=(214, 92, 32))
    save_raw("part_domino", upscale_sprite(im))

    # 13. part_wood_crate (square wooden crate with diagonal crossbrace)
    im, d = px_canvas(64, 64)
    d.rectangle([10, 10, 53, 53], fill=(154, 98, 48), outline=OUTLINE, width=2)
    d.rectangle([14, 14, 49, 49], fill=(184, 122, 64), outline=OUTLINE)
    d.line([14, 14, 49, 49], fill=(122, 74, 34), width=4)
    d.line([49, 14, 14, 49], fill=(122, 74, 34), width=4)
    d.rectangle([10, 10, 53, 15], fill=(208, 146, 82), outline=OUTLINE)
    d.rectangle([10, 48, 53, 53], fill=(132, 82, 38), outline=OUTLINE)
    save_raw("part_wood_crate", upscale_sprite(im))

    # 14. fx_crate_splinter
    im, d = px_canvas(64, 64)
    for poly in [
        [(12, 18), (28, 14), (24, 24), (10, 22)],
        [(36, 12), (52, 20), (46, 26), (34, 18)],
        [(14, 40), (30, 34), (28, 46), (12, 46)],
        [(36, 38), (52, 44), (48, 52), (34, 44)],
    ]:
        d.polygon(poly, fill=(184, 122, 64), outline=OUTLINE)
    save_raw("fx_crate_splinter", upscale_sprite(im))

    # 15. part_pulley (brass grooved wheel with open spokes showing #FF00FF interior)
    im, d = px_canvas(64, 64)
    d.ellipse([10, 10, 54, 54], fill=(214, 162, 48), outline=OUTLINE, width=2)
    d.ellipse([16, 16, 48, 48], fill=MAGENTA, outline=OUTLINE, width=2)
    d.line([32, 15, 32, 49], fill=(214, 162, 48), width=4)
    d.line([15, 32, 49, 32], fill=(214, 162, 48), width=4)
    d.ellipse([26, 26, 38, 38], fill=(148, 163, 184), outline=OUTLINE, width=2)
    save_raw("part_pulley", upscale_sprite(im))

    # 16. part_brass_gear (10-tooth gear with cutout spokes)
    im, d = px_canvas(64, 64)
    for k in range(10):
        ang = k * (2.0 * math.pi / 10.0)
        tx = 32 + math.cos(ang) * 23
        ty = 32 + math.sin(ang) * 23
        d.ellipse([tx - 5, ty - 5, tx + 5, ty + 5], fill=(224, 168, 46), outline=OUTLINE, width=2)
    d.ellipse([12, 12, 52, 52], fill=(238, 184, 58), outline=OUTLINE, width=2)
    d.ellipse([18, 18, 46, 46], fill=MAGENTA, outline=OUTLINE, width=2)
    d.line([32, 16, 32, 48], fill=(224, 168, 46), width=5)
    d.line([16, 32, 48, 32], fill=(224, 168, 46), width=5)
    d.ellipse([25, 25, 39, 39], fill=(71, 85, 105), outline=OUTLINE, width=2)
    d.ellipse([29, 29, 35, 35], fill=(248, 250, 252))
    save_raw("part_brass_gear", upscale_sprite(im))

    # 17. part_electric_motor (teal steel motor housing + brass drive pulley)
    im, d = px_canvas(64, 64)
    d.rounded_rectangle([10, 12, 53, 51], radius=6, fill=(32, 120, 148), outline=OUTLINE, width=2)
    d.rectangle([14, 16, 49, 24], fill=(56, 172, 204))
    for vy in [32, 38, 44]:
        d.line([16, vy, 30, vy], fill=OUTLINE, width=2)
    d.ellipse([34, 24, 50, 40], fill=(224, 168, 46), outline=OUTLINE, width=2)
    d.ellipse([39, 29, 45, 35], fill=(248, 250, 252), outline=OUTLINE)
    save_raw("part_electric_motor", upscale_sprite(im))

    # 18. part_hamster_cage (wire wheel cage with transparent interior)
    im, d = px_canvas(64, 64)
    d.polygon([(18, 52), (46, 52), (40, 44), (24, 44)], fill=(71, 85, 105), outline=OUTLINE)
    d.ellipse([10, 10, 54, 54], fill=MAGENTA, outline=OUTLINE, width=3)
    d.ellipse([12, 12, 52, 52], fill=MAGENTA, outline=(148, 163, 184), width=2)
    for k in range(6):
        ang = k * math.pi / 3.0
        d.line([32, 32, 32 + math.cos(ang) * 20, 32 + math.sin(ang) * 20], fill=(148, 163, 184), width=2)
    d.ellipse([27, 27, 37, 37], fill=(224, 168, 46), outline=OUTLINE, width=2)
    save_raw("part_hamster_cage", upscale_sprite(im))

    # 19-20. part_hamster_runner_1 & _2 (cute golden-brown hamster facing right)
    for frame in (1, 2):
        im, d = px_canvas(64, 64)
        leg_dx = 3 if frame == 1 else -3
        d.ellipse([18, 26, 44, 44], fill=(214, 146, 68), outline=OUTLINE, width=2)
        d.ellipse([34, 22, 48, 36], fill=(230, 166, 86), outline=OUTLINE, width=2)
        d.ellipse([36, 18, 42, 24], fill=(214, 146, 68), outline=OUTLINE)
        d.ellipse([41, 26, 44, 29], fill=OUTLINE)
        d.ellipse([22 + leg_dx, 40, 28 + leg_dx, 48], fill=(182, 114, 46), outline=OUTLINE)
        d.ellipse([34 - leg_dx, 40, 40 - leg_dx, 48], fill=(182, 114, 46), outline=OUTLINE)
        save_raw(f"part_hamster_runner_{frame}", upscale_sprite(im))

    # 21. part_electric_fan (brass & steel blower housing facing RIGHT)
    im, d = px_canvas(64, 64)
    d.rectangle([12, 14, 34, 50], fill=(64, 82, 108), outline=OUTLINE, width=2)
    d.polygon([(32, 12), (50, 8), (50, 56), (32, 52)], fill=(92, 114, 144), outline=OUTLINE)
    d.rectangle([16, 24, 28, 40], fill=(224, 168, 46), outline=OUTLINE)
    d.line([48, 12, 48, 52], fill=(203, 213, 225), width=2)
    save_raw("part_electric_fan", upscale_sprite(im))

    # 22. part_fan_blades (4-blade spinning rotor on magenta)
    im, d = px_canvas(64, 64)
    for k in range(4):
        ang = k * math.pi / 2.0 + 0.35
        x1 = 32 + math.cos(ang) * 20
        y1 = 32 + math.sin(ang) * 20
        d.line([32, 32, x1, y1], fill=(56, 189, 248), width=7)
    d.ellipse([26, 26, 38, 38], fill=(224, 168, 46), outline=OUTLINE, width=2)
    save_raw("part_fan_blades", upscale_sprite(im))

    # 23. part_bellows (accordion wood & amber leather bellows facing RIGHT)
    im, d = px_canvas(64, 64)
    d.polygon([(12, 18), (42, 26), (42, 38), (12, 46)], fill=(186, 122, 52), outline=OUTLINE)
    d.polygon([(12, 14), (44, 24), (44, 28), (12, 20)], fill=(146, 86, 36), outline=OUTLINE)
    d.polygon([(12, 44), (44, 36), (44, 40), (12, 50)], fill=(146, 86, 36), outline=OUTLINE)
    d.rectangle([42, 27, 56, 37], fill=(224, 168, 46), outline=OUTLINE, width=2)
    save_raw("part_bellows", upscale_sprite(im))

    # 24. part_boxing_glove (cherry-red leather glove + brass coil facing RIGHT)
    im, d = px_canvas(64, 64)
    d.rectangle([8, 22, 16, 42], fill=(71, 85, 105), outline=OUTLINE, width=2)
    for sx in range(16, 32, 4):
        d.line([sx, 26, sx + 2, 38], fill=(224, 172, 52), width=2)
    d.rounded_rectangle([30, 16, 56, 46], radius=10, fill=(212, 24, 42), outline=OUTLINE, width=2)
    d.ellipse([36, 20, 48, 28], fill=(248, 114, 114))
    save_raw("part_boxing_glove", upscale_sprite(im))

    # 25-26. part_scissors_open, part_scissors_shut (steel blades + brass handles)
    for is_open in (True, False):
        im, d = px_canvas(64, 64)
        spread = 11 if is_open else 2
        d.polygon([(26, 30), (54, 24 - spread), (52, 31 - spread), (26, 34)], fill=(203, 213, 225), outline=OUTLINE)
        d.polygon([(26, 30), (54, 40 + spread), (52, 33 + spread), (26, 34)], fill=(148, 163, 184), outline=OUTLINE)
        d.ellipse([10, 16 - spread // 2, 26, 30 - spread // 2], fill=MAGENTA, outline=(224, 168, 46), width=4)
        d.ellipse([10, 34 + spread // 2, 26, 48 + spread // 2], fill=MAGENTA, outline=(224, 168, 46), width=4)
        d.ellipse([25, 28, 33, 36], fill=(224, 168, 46), outline=OUTLINE)
        save_raw("part_scissors_open" if is_open else "part_scissors_shut", upscale_sprite(im))

    # 27. part_candle (ivory wax candle + brass saucer)
    im, d = px_canvas(48, 64)
    d.rectangle([12, 48, 36, 54], fill=(224, 168, 46), outline=OUTLINE, width=2)
    d.rectangle([16, 16, 32, 48], fill=(242, 234, 210), outline=OUTLINE, width=2)
    d.rectangle([18, 18, 23, 46], fill=(252, 250, 244))
    d.line([24, 11, 24, 16], fill=OUTLINE, width=2)
    save_raw("part_candle", upscale_sprite(im))

    # 28-29. fx_flame_1, fx_flame_2
    for fidx in (1, 2):
        im, d = px_canvas(48, 48)
        dx = 0 if fidx == 1 else 2
        d.polygon([(24 + dx, 8), (34, 28), (24, 40), (14, 28)], fill=(245, 130, 18), outline=OUTLINE)
        d.polygon([(24 + dx // 2, 16), (30, 30), (24, 37), (18, 30)], fill=(252, 224, 72))
        save_raw(f"fx_flame_{fidx}", upscale_sprite(im))

    # 30. part_bottle_rocket (upright striped paper rocket + cone + stick)
    im, d = px_canvas(48, 64)
    d.line([24, 44, 24, 58], fill=(168, 114, 56), width=3)
    d.rectangle([17, 20, 31, 44], fill=(226, 44, 44), outline=OUTLINE, width=2)
    d.rectangle([19, 27, 29, 34], fill=(248, 250, 252))
    d.polygon([(24, 6), (34, 20), (14, 20)], fill=(245, 174, 36), outline=OUTLINE)
    save_raw("part_bottle_rocket", upscale_sprite(im))

    # 31. part_goal_basket (wooden backboard rim + white net)
    im, d = px_canvas(64, 64)
    d.polygon([(12, 18), (52, 18), (44, 52), (20, 52)], fill=(30, 41, 59), outline=OUTLINE)
    for nx in range(18, 48, 8):
        d.line([nx, 20, nx + 4, 50], fill=(248, 250, 252), width=2)
        d.line([nx + 4, 20, nx, 50], fill=(203, 213, 225), width=2)
    d.rounded_rectangle([8, 12, 56, 20], radius=3, fill=(234, 88, 12), outline=OUTLINE, width=2)
    save_raw("part_goal_basket", upscale_sprite(im))

    # 32. part_wall_switch (ceramic base + brass lever)
    im, d = px_canvas(64, 64)
    d.rounded_rectangle([14, 24, 50, 50], radius=4, fill=(71, 85, 105), outline=OUTLINE, width=2)
    d.rectangle([18, 28, 46, 46], fill=(100, 116, 139))
    d.line([32, 34, 46, 14], fill=(224, 168, 46), width=5)
    d.ellipse([42, 10, 50, 18], fill=(239, 68, 68), outline=OUTLINE, width=2)
    save_raw("part_wall_switch", upscale_sprite(im))

    # 33-34. part_workshop_lamp_off, part_workshop_lamp_on
    for is_on in (False, True):
        im, d = px_canvas(64, 64)
        d.rectangle([20, 42, 44, 54], fill=(214, 162, 48), outline=OUTLINE, width=2)
        bulb_fill = (254, 240, 138) if is_on else (100, 116, 139)
        bulb_hi = (255, 255, 255) if is_on else (148, 163, 184)
        d.ellipse([16, 10, 48, 44], fill=bulb_fill, outline=OUTLINE, width=2)
        d.ellipse([22, 16, 30, 26], fill=bulb_hi)
        if is_on:
            for k in range(8):
                ang = k * math.pi / 4.0
                d.line([32 + math.cos(ang) * 20, 26 + math.sin(ang) * 20, 32 + math.cos(ang) * 26, 26 + math.sin(ang) * 26], fill=(250, 204, 21), width=2)
        save_raw("part_workshop_lamp_on" if is_on else "part_workshop_lamp_off", upscale_sprite(im))

    # 35. prop_steel_wall (riveted dark gunmetal beam)
    im, d = px_canvas(128, 32)
    d.rectangle([6, 8, 121, 23], fill=(71, 85, 105), outline=OUTLINE, width=2)
    d.rectangle([8, 10, 119, 13], fill=(148, 163, 184))
    for rx in range(14, 118, 16):
        d.ellipse([rx - 2, 14, rx + 2, 18], fill=(203, 213, 225), outline=OUTLINE)
    save_raw("prop_steel_wall", upscale_sprite(im))

    # 36. prop_spike_strip (brass base + sharp steel teeth)
    im, d = px_canvas(96, 32)
    d.rectangle([8, 18, 87, 26], fill=(180, 124, 40), outline=OUTLINE, width=2)
    for tx in range(14, 84, 11):
        d.polygon([(tx - 5, 18), (tx, 6), (tx + 5, 18)], fill=(203, 213, 225), outline=OUTLINE)
    save_raw("prop_spike_strip", upscale_sprite(im))


def main() -> None:
    generate_backdrops()
    generate_sprites()
    print(f"Generated 5 backdrops and 36 sprites into {ART_DIR}")


if __name__ == "__main__":
    main()
