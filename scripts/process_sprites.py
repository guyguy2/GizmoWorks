#!/usr/bin/env python3
"""
Post-process Gizmo Works backdrops and #FF00FF chroma-keyed sprites:
- Backdrops -> 1024x576 RGB PNGs (0.74x brightness attenuation + subtle edge vignette)
- Sprites -> corner BFS flood-fill alpha-cut, enclosed interior magenta cutout pass,
  2px magenta despill, tight-crop + aspect-preserving LANCZOS resize into app/src/main/assets/sprites/
- Contact sheet -> dark checkerboard (#1C1412 / #2C201C) visual QA sheet in scratch dir.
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

DEFAULT_ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/ee2f7668-d446-4fd6-9b02-a1a07176bced"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")

BACKDROPS = [
    "bg_workshop_wood",
    "bg_workshop_clockwork",
    "bg_workshop_attic",
    "bg_workshop_lab",
    "bg_workshop_lunar",
]

# (target_size_px, fit_by_width)
SPRITES: dict[str, tuple[int, bool]] = {
    "part_tennis_ball": (36, True),
    "part_basketball": (52, True),
    "part_bowling_ball": (52, True),
    "part_balloon": (56, False),
    "fx_balloon_pop_1": (56, True),
    "fx_balloon_pop_2": (56, True),
    "part_wood_plank": (128, True),
    "part_conveyor_frame": (136, True),
    "part_trampoline": (92, True),
    "part_seesaw_plank": (144, True),
    "part_seesaw_fulcrum": (36, False),
    "part_domino": (52, False),
    "part_wood_crate": (52, True),
    "fx_crate_splinter": (56, True),
    "part_pulley": (40, True),
    "part_brass_gear": (58, True),
    "part_electric_motor": (56, True),
    "part_hamster_cage": (64, True),
    "part_hamster_runner_1": (36, True),
    "part_hamster_runner_2": (36, True),
    "part_electric_fan": (54, True),
    "part_fan_blades": (42, True),
    "part_bellows": (56, True),
    "part_boxing_glove": (60, True),
    "part_scissors_open": (48, True),
    "part_scissors_shut": (48, True),
    "part_candle": (48, False),
    "fx_flame_1": (26, False),
    "fx_flame_2": (26, False),
    "part_bottle_rocket": (52, False),
    "part_goal_basket": (72, True),
    "part_wall_switch": (44, True),
    "part_workshop_lamp_off": (52, False),
    "part_workshop_lamp_on": (52, False),
    "prop_steel_wall": (128, True),
    "prop_spike_strip": (72, True),
}


def find_latest(art_dir: str, name: str) -> str:
    pat = re.compile(rf"^{re.escape(name)}_\d+\.jpg$")
    matches = sorted(
        p for p in glob.glob(os.path.join(art_dir, f"{name}_*.jpg"))
        if pat.match(os.path.basename(p))
    )
    if matches:
        return matches[-1]
    exact = os.path.join(art_dir, f"{name}.jpg")
    if os.path.isfile(exact):
        return exact
    raise FileNotFoundError(f"Missing generated image for {name} in {art_dir}")


def process_backdrop(art_dir: str, name: str) -> Image.Image:
    img = Image.open(find_latest(art_dir, name)).convert("RGB")
    img = img.resize((1024, 576), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.74)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.28 * (nx * nx * 0.55 + ny * ny * 0.45), 0.56, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    print(f"  {name}: {out.width}x{out.height}, RGB backdrop")
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(art_dir: str, name: str, target_px: int, fit_width: bool) -> Image.Image:
    arr = np.array(Image.open(find_latest(art_dir, name)).convert("RGBA"), dtype=np.uint8)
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

    # Interior pure-magenta pass for enclosed cutouts (pulleys, gears, scissors, cage)
    r_ch = arr[:, :, 0].astype(np.int16)
    g_ch = arr[:, :, 1].astype(np.int16)
    b_ch = arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    # 2px edge despill
    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated | np.roll(dilated, -1, axis=0) | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1) | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 28 and b > g + 28:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 260:
                arr[y, x, 3] = 64

    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    if fit_width and out.width > 0:
        nh = max(1, int(round(out.height * (target_px / float(out.width)))))
        out = out.resize((target_px, nh), Image.Resampling.LANCZOS)
    elif not fit_width and out.height > 0:
        nw = max(1, int(round(out.width * (target_px / float(out.height)))))
        out = out.resize((nw, target_px), Image.Resampling.LANCZOS)

    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    arr_out = np.array(out, dtype=np.uint8)
    opaque_pct = 100.0 * float(np.mean(arr_out[:, :, 3] > 24))
    print(f"  {name}: {out.width}x{out.height}, opaque={opaque_pct:.1f}%")
    return out


def build_contact_sheet(
    contact_path: str,
    bgs: list[tuple[str, Image.Image]],
    sprites: list[tuple[str, Image.Image]],
) -> None:
    os.makedirs(os.path.dirname(contact_path), exist_ok=True)
    cols = 6
    cell_w, cell_h = 220, 150
    bg_rows = 1
    sp_rows = (len(sprites) + cols - 1) // cols
    total_w = cols * cell_w
    total_h = (bg_rows + sp_rows) * cell_h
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
        thumb = im.resize((dw, dh), Image.Resampling.LANCZOS)
        px = x0 + (cell_w - dw) // 2
        py = y0 + (cell_h - 24 - dh) // 2
        sheet.paste(thumb, (px, py), thumb)
        draw.text((x0 + 8, y0 + cell_h - 20), name, fill=(248, 250, 252))

    sheet.save(contact_path, optimize=True)
    print(f"wrote contact sheet: {contact_path}")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--art-dir", default=DEFAULT_ART_DIR)
    args = parser.parse_args()

    bgs = [(name, process_backdrop(args.art_dir, name)) for name in BACKDROPS]
    sprites = [
        (name, process_sprite(args.art_dir, name, target_px, fit_w))
        for name, (target_px, fit_w) in SPRITES.items()
    ]
    contact_path = os.path.join(args.art_dir, "scratch", "sprite_contact_sheet.png")
    build_contact_sheet(contact_path, bgs, sprites)


if __name__ == "__main__":
    main()
