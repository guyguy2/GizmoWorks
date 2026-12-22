#!/usr/bin/env python3
"""
Post-process Gizmo Works 16-bit backdrops, #FF00FF chroma-keyed sprites, and UI icons:
- Backdrops -> 1024x576 RGB PNGs (crisp 16-bit pixel quantization/scaling + balanced
  0.80x brightness attenuation + subtle edge vignette so foreground parts pop clearly)
- Sprites -> corner BFS flood-fill alpha-cut, enclosed interior magenta cutout pass,
  2px magenta despill, crisp alpha-snapping, tight-crop + aspect-preserving resize
  into app/src/main/assets/sprites/
- Contact sheet -> dark checkerboard (#1C1412 / #2C201C) visual QA sheet covering
  all 5 backdrops, all 36 sprites, and all UI icons.
"""

from __future__ import annotations

import argparse
import glob
import math
import os
import re
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

DEFAULT_ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/6a667293-732e-49fc-8655-c6e4837c3c68"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")

BACKDROPS = [
    "bg_workshop_wood",
    "bg_workshop_clockwork",
    "bg_workshop_attic",
    "bg_workshop_lab",
    "bg_workshop_lunar",
]

# (target_size_px, fit_by_width, is_pixel_exact_beam)
# Sized at ~2x virtual world units so sprites stay razor-sharp on high-DPI phones
# while retaining crisp 16-bit pixel-art clusters.
SPRITES: dict[str, tuple[int, bool, bool]] = {
    "part_tennis_ball": (72, True, False),
    "part_basketball": (96, True, False),
    "part_bowling_ball": (96, True, False),
    "part_balloon": (96, False, False),
    "fx_balloon_pop_1": (96, True, False),
    "fx_balloon_pop_2": (96, True, False),
    "part_wood_plank": (240, True, True),
    "part_conveyor_frame": (256, True, False),
    "part_trampoline": (180, True, False),
    "part_seesaw_plank": (272, True, True),
    "part_seesaw_fulcrum": (72, False, False),
    "part_domino": (96, False, False),
    "part_wood_crate": (96, True, False),
    "fx_crate_splinter": (108, True, False),
    "part_pulley": (80, True, False),
    "part_brass_gear": (112, True, False),
    "part_electric_motor": (108, True, False),
    "part_hamster_cage": (124, True, False),
    "part_hamster_runner_1": (72, True, False),
    "part_hamster_runner_2": (72, True, False),
    "part_electric_fan": (104, True, False),
    "part_fan_blades": (80, True, False),
    "part_bellows": (108, True, False),
    "part_boxing_glove": (112, True, False),
    "part_scissors_open": (96, True, False),
    "part_scissors_shut": (96, True, False),
    "part_candle": (92, False, False),
    "fx_flame_1": (52, False, False),
    "fx_flame_2": (52, False, False),
    "part_bottle_rocket": (96, False, False),
    "part_goal_basket": (128, True, False),
    "part_wall_switch": (84, True, False),
    "part_workshop_lamp_off": (96, False, False),
    "part_workshop_lamp_on": (96, False, False),
    "prop_steel_wall": (256, True, True),
    "prop_spike_strip": (152, True, True),
}


def find_latest(art_dir: str, name: str) -> str:
    pat = re.compile(rf"^{re.escape(name)}(?:_v\d+)?_(\d+)\.jpg$")
    matched: list[tuple[int, str]] = []
    for p in glob.glob(os.path.join(art_dir, f"{name}_*.jpg")):
        m = pat.match(os.path.basename(p))
        if m:
            matched.append((int(m.group(1)), p))
    if matched:
        matched.sort(key=lambda t: t[0])
        return matched[-1][1]
    exact = os.path.join(art_dir, f"{name}.jpg")
    if os.path.isfile(exact):
        return exact
    raise FileNotFoundError(f"Missing generated image for {name} in {art_dir}")


def process_backdrop(art_dir: str, name: str) -> Image.Image:
    src = find_latest(art_dir, name)
    img = Image.open(src).convert("RGB")
    # Snap to authentic 512x288 16-bit pixel grid, then 2x nearest-upscale to 1024x576
    # for crisp pixel clusters without mushy blur.
    grid = img.resize((512, 288), Image.Resampling.LANCZOS)
    grid = ImageEnhance.Brightness(grid).enhance(0.80)
    grid = ImageEnhance.Contrast(grid).enhance(1.06)
    arr = np.array(grid, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    # Slight darkening in the inner gameplay center (subtle) + soft outer vignette
    vig = np.clip(1.0 - 0.20 * (nx * nx * 0.50 + ny * ny * 0.45), 0.68, 1.0)[..., None]
    out_grid = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    out = out_grid.resize((1024, 576), Image.Resampling.NEAREST)
    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    print(f"  {name}: {out.width}x{out.height}, RGB backdrop ({os.path.basename(src)})")
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 82.0:
        return True
    return r > 145 and b > 145 and g < min(r, b) * 0.66 and abs(r - b) < 92


def process_sprite(art_dir: str, name: str, target_px: int, fit_width: bool, is_beam: bool) -> Image.Image:
    src = find_latest(art_dir, name)
    arr = np.array(Image.open(src).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q: deque[tuple[int, int]] = deque()

    for x in range(w):
        for y in (0, h - 1):
            r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
            if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                visited[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y, x]:
                r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    visited[y, x] = True
                    q.append((y, x))

    while q:
        cy, cx = q.popleft()
        bg_mask[cy, cx] = True
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ny, nx = cy + dy, cx + dx
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx]:
                visited[ny, nx] = True
                r, g, b = int(arr[ny, nx, 0]), int(arr[ny, nx, 1]), int(arr[ny, nx, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    q.append((ny, nx))

    # Interior pure-magenta pass for enclosed cutouts (pulleys, gears, scissors, cage, motor loop)
    r_ch = arr[:, :, 0].astype(np.int16)
    g_ch = arr[:, :, 1].astype(np.int16)
    b_ch = arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 175) & (b_ch > 175) & (g_ch < min_rb * 0.56) & (np.abs(r_ch - b_ch) < 88)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 158) & (b_ch > 158) & (g_ch < min_rb * 0.70) & (np.abs(r_ch - b_ch) < 96)
    arr[bg_mask, 3] = 0

    # 2px edge despill to eliminate any JPEG pink halo around pixel outlines
    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated | np.roll(dilated, -1, axis=0) | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1) | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 24 and b > g + 24:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 250:
                arr[y, x, 3] = 0

    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        pad = 1 if is_beam else 2
        out = out.crop((max(0, bbox[0] - pad), max(0, bbox[1] - pad), min(w, bbox[2] + pad), min(h, bbox[3] + pad)))

    if fit_width and out.width > 0:
        nw = target_px
        nh = max(1, int(round(out.height * (target_px / float(out.width)))))
    elif not fit_width and out.height > 0:
        nh = target_px
        nw = max(1, int(round(out.width * (target_px / float(out.height)))))
    else:
        nw, nh = target_px, target_px

    if is_beam:
        # Pixel-exact structural beams: preserve sharp nearest-neighbor pixels directly
        out = out.resize((nw, nh), Image.Resampling.NEAREST)
    else:
        # Authentic 16-bit pixel-art grid snap: downsample to 0.5x pixel grid then 2x NEAREST
        # so every sprite shares crisp, cohesive visible 16-bit pixel clusters!
        gw = max(16, (nw + 1) // 2)
        gh = max(16, (nh + 1) // 2)
        grid = out.resize((gw, gh), Image.Resampling.LANCZOS)
        # Harden alpha channel on the pixel grid so silhouettes have razor-crisp pixel edges
        garr = np.array(grid, dtype=np.uint8)
        garr[:, :, 3] = np.where(garr[:, :, 3] >= 112, 255, 0)
        grid = Image.fromarray(garr, mode="RGBA")
        out = grid.resize((nw, nh), Image.Resampling.NEAREST)

    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    arr_out = np.array(out, dtype=np.uint8)
    opaque_pct = 100.0 * float(np.mean(arr_out[:, :, 3] > 24))
    print(f"  {name}: {out.width}x{out.height}, opaque={opaque_pct:.1f}% ({os.path.basename(src)})")
    return out


def build_contact_sheet(
    contact_path: str,
    bgs: list[tuple[str, Image.Image]],
    sprites: list[tuple[str, Image.Image]],
    icons: list[tuple[str, Image.Image]],
) -> None:
    os.makedirs(os.path.dirname(contact_path), exist_ok=True)
    cols = 6
    cell_w, cell_h = 220, 150
    bg_rows = 1
    sp_rows = (len(sprites) + cols - 1) // cols
    icon_cols = 12
    icon_cell_w, icon_cell_h = 110, 72
    ic_rows = (len(icons) + icon_cols - 1) // icon_cols
    total_w = cols * cell_w
    total_h = (bg_rows + sp_rows) * cell_h + ic_rows * icon_cell_h + 24
    sheet = Image.new("RGB", (total_w, total_h), (28, 20, 18))
    draw = ImageDraw.Draw(sheet)

    sq = 16
    for y in range(0, total_h, sq):
        for x in range(0, total_w, sq):
            col = (28, 20, 18) if ((x // sq + y // sq) % 2 == 0) else (44, 32, 28)
            draw.rectangle([x, y, x + sq - 1, y + sq - 1], fill=col)

    for i, (name, im) in enumerate(bgs):
        x0 = i * cell_w + 10
        y0 = 8
        thumb = im.resize((200, 112), Image.Resampling.LANCZOS)
        sheet.paste(thumb, (x0, y0))
        draw.text((x0, y0 + 118), name, fill=(248, 250, 252))

    for i, (name, im) in enumerate(sprites):
        r = bg_rows + i // cols
        c = i % cols
        x0 = c * cell_w
        y0 = r * cell_h
        max_w, max_h = cell_w - 20, cell_h - 32
        scale = min(max_w / max(1, im.width), max_h / max(1, im.height))
        dw = max(1, int(round(im.width * scale)))
        dh = max(1, int(round(im.height * scale)))
        thumb = im.resize((dw, dh), Image.Resampling.NEAREST)
        px = x0 + (cell_w - dw) // 2
        py = y0 + (cell_h - 24 - dh) // 2
        sheet.paste(thumb, (px, py), thumb)
        draw.text((x0 + 8, y0 + cell_h - 20), name, fill=(248, 250, 252))

    ic_base_y = (bg_rows + sp_rows) * cell_h + 12
    for i, (name, im) in enumerate(icons):
        r = i // icon_cols
        c = i % icon_cols
        x0 = c * icon_cell_w
        y0 = ic_base_y + r * icon_cell_h
        thumb = im.resize((36, 36), Image.Resampling.NEAREST)
        sheet.paste(thumb, (x0 + (icon_cell_w - 36) // 2, y0 + 6), thumb)
        draw.text((x0 + 6, y0 + 48), name.replace("ic_", ""), fill=(148, 224, 248))

    sheet.save(contact_path, optimize=True)
    print(f"wrote contact sheet: {contact_path}")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--art-dir", default=DEFAULT_ART_DIR)
    args = parser.parse_args()

    bgs = [(name, process_backdrop(args.art_dir, name)) for name in BACKDROPS]
    sprites = [
        (name, process_sprite(args.art_dir, name, target_px, fit_w, is_beam))
        for name, (target_px, fit_w, is_beam) in SPRITES.items()
    ]
    icon_paths = sorted(glob.glob(os.path.join(OUT_DIR, "ic_*.png")))
    icons = [(os.path.splitext(os.path.basename(p))[0], Image.open(p).convert("RGBA")) for p in icon_paths]

    contact_path = os.path.join(args.art_dir, "scratch", "sprite_contact_sheet.png")
    build_contact_sheet(contact_path, bgs, sprites, icons)


if __name__ == "__main__":
    main()
