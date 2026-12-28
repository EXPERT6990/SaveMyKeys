#!/usr/bin/env python3
"""
Deterministically generates SaveMyKeys' non-AI geometric mod icon (512x512 RGBA PNG).
Rendered at 2x supersampling (1024x1024) using pure Pillow vector primitives.
"""
from pathlib import Path
from PIL import Image, ImageDraw

SIZE = 1024  # 2x supersampling canvas
OUT_SIZE = 512
OUT_PATH = Path(__file__).resolve().parent.parent / "common/src/main/resources/assets/savemykeys/icon.png"


def vertical_gradient(size: int, top_rgba, bottom_rgba) -> Image.Image:
    grad = Image.new("RGBA", (size, size))
    px = grad.load()
    tr, tg, tb, ta = top_rgba
    br, bg, bb, ba = bottom_rgba
    for y in range(size):
        t = y / (size - 1)
        row_color = (
            int(tr + (br - tr) * t),
            int(tg + (bg - tg) * t),
            int(tb + (bb - tb) * t),
            int(ta + (ba - ta) * t),
        )
        for x in range(size):
            px[x, y] = row_color
    return grad


def draw_keycap(
    base: Image.Image,
    box,
    body_top,
    body_side,
    border,
    glow_color=None,
    letter=None,
    accent_bar=None,
):
    x1, y1, x2, y2 = box
    radius = 34
    depth = 20

    overlay = Image.new("RGBA", base.size, (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)

    # Soft ambient glow behind active heatmap keycaps
    if glow_color is not None:
        gr, gg, gb = glow_color
        for pad, alpha in [(22, 34), (12, 52)]:
            od.rounded_rectangle(
                [x1 - pad, y1 - pad + 6, x2 + pad, y2 + pad + depth],
                radius=radius + pad // 2,
                fill=(gr, gg, gb, alpha),
            )

    # Drop shadow
    od.rounded_rectangle(
        [x1, y1 + depth + 10, x2, y2 + depth + 14],
        radius=radius,
        fill=(6, 9, 14, 150),
    )

    # Keycap lower extruded skirt
    od.rounded_rectangle(
        [x1, y1 + depth, x2, y2 + depth],
        radius=radius,
        fill=body_side,
        outline=border,
        width=6,
    )

    # Keycap top surface
    od.rounded_rectangle(
        [x1, y1, x2, y2],
        radius=radius,
        fill=body_top,
        outline=border,
        width=7,
    )

    # Crisp specular highlight along top edge of keycap
    od.rounded_rectangle(
        [x1 + 14, y1 + 10, x2 - 14, y1 + 26],
        radius=10,
        fill=(255, 255, 255, 42),
    )

    # Minimal geometric bar legend inside keycap (or clean centered dot)
    cx = (x1 + x2) // 2
    cy = (y1 + y2) // 2
    if accent_bar is not None:
        bw, bh = accent_bar
        od.rounded_rectangle(
            [cx - bw // 2, cy - bh // 2, cx + bw // 2, cy + bh // 2],
            radius=bh // 2,
            fill=(255, 255, 255, 215),
        )
    elif letter is not None:
        draw_glyph(od, letter, cx, cy, size=56, color=(248, 250, 253, 240))

    base.alpha_composite(overlay)


def draw_glyph(draw: ImageDraw.ImageDraw, ch: str, cx: int, cy: int, size: int, color):
    """Crisp geometric stroke glyphs so the icon never depends on system fonts."""
    s = size // 2
    t = max(10, size // 5)
    if ch == "W":
        pts = [
            (cx - s, cy - s + 4),
            (cx - s // 2, cy + s - 4),
            (cx, cy - 2),
            (cx + s // 2, cy + s - 4),
            (cx + s, cy - s + 4),
        ]
        draw.line(pts, fill=color, width=t, joint="curve")
    elif ch == "A":
        pts = [(cx - s + 4, cy + s - 4), (cx, cy - s + 4), (cx + s - 4, cy + s - 4)]
        draw.line(pts, fill=color, width=t, joint="curve")
        draw.line([(cx - s // 2, cy + s // 4), (cx + s // 2, cy + s // 4)], fill=color, width=t)
    elif ch == "S":
        pts = [
            (cx + s - 6, cy - s + 10),
            (cx - s + 10, cy - s + 10),
            (cx - s + 10, cy - 2),
            (cx + s - 10, cy - 2),
            (cx + s - 10, cy + s - 10),
            (cx - s + 6, cy + s - 10),
        ]
        draw.line(pts, fill=color, width=t, joint="curve")
    elif ch == "D":
        left_x = cx - s + 10
        top_y = cy - s + 8
        bot_y = cy + s - 8
        draw.line([(left_x, top_y), (left_x, bot_y)], fill=color, width=t)
        draw.line([(left_x - t // 2 + 1, top_y), (cx + 2, top_y)], fill=color, width=t)
        draw.line([(left_x - t // 2 + 1, bot_y), (cx + 2, bot_y)], fill=color, width=t)
        draw.arc([cx - s + 4, top_y - t // 2 + 1, cx + s - 4, bot_y + t // 2 - 1],
                 start=270, end=90, fill=color, width=t)
    elif ch == "R":
        draw.line([(cx - s + 10, cy - s + 6), (cx - s + 10, cy + s - 6)], fill=color, width=t)
        draw.line([(cx - s + 10, cy - s + 6), (cx + 4, cy - s + 6)], fill=color, width=t)
        draw.line([(cx - s + 10, cy), (cx + 4, cy)], fill=color, width=t)
        draw.arc([cx - 10, cy - s + 6, cx + s - 4, cy], start=270, end=90, fill=color, width=t)
        draw.line([(cx, cy), (cx + s - 6, cy + s - 6)], fill=color, width=t)
    elif ch == "!":
        draw.line([(cx, cy - s + 4), (cx, cy + 8)], fill=color, width=t + 2)
        r = t // 2 + 2
        draw.ellipse([cx - r, cy + s - r * 2 - 2, cx + r, cy + s - 2], fill=color)
    elif ch == "E":
        draw.line([(cx - s + 10, cy - s + 6), (cx - s + 10, cy + s - 6)], fill=color, width=t)
        draw.line([(cx - s + 10, cy - s + 6), (cx + s - 10, cy - s + 6)], fill=color, width=t)
        draw.line([(cx - s + 10, cy), (cx + s - 18, cy)], fill=color, width=t)
        draw.line([(cx - s + 10, cy + s - 6), (cx + s - 10, cy + s - 6)], fill=color, width=t)
    elif ch == "✓":
        pts = [(cx - s + 4, cy + 2), (cx - 6, cy + s - 8), (cx + s - 2, cy - s + 8)]
        draw.line(pts, fill=color, width=t + 2, joint="curve")


def main():
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))

    # Rounded square icon background mask
    margin = 24
    mask = Image.new("L", (SIZE, SIZE), 0)
    md = ImageDraw.Draw(mask)
    md.rounded_rectangle([margin, margin, SIZE - margin, SIZE - margin], radius=180, fill=255)

    # Rich dark-slate vertical gradient background
    bg = vertical_gradient(SIZE, (28, 36, 54, 255), (12, 16, 26, 255))
    img.paste(bg, (0, 0), mask)

    # Subtle grid lines clipped inside the rounded chassis (composited, never replacing bg!)
    chassis = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    cd = ImageDraw.Draw(chassis)
    for offset in range(120, SIZE - 120, 96):
        cd.line([(offset, margin), (offset, SIZE - margin)], fill=(255, 255, 255, 11), width=2)
        cd.line([(margin, offset), (SIZE - margin, offset)], fill=(255, 255, 255, 11), width=2)
    clipped_grid = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    clipped_grid.paste(chassis, (0, 0), mask)
    img.alpha_composite(clipped_grid)

    # Crisp outer rim border
    rim = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rim)
    rd.rounded_rectangle(
        [margin + 6, margin + 6, SIZE - margin - 6, SIZE - margin - 6],
        radius=176,
        outline=(80, 102, 136, 210),
        width=14,
    )
    # Subtle top sheen clipped cleanly inside the rounded chassis
    sheen = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sheen)
    sd.rounded_rectangle(
        [margin + 12, margin + 12, SIZE - margin - 12, margin + 52],
        radius=12,
        fill=(255, 255, 255, 18),
    )
    clipped_sheen = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    clipped_sheen.paste(sheen, (0, 0), mask)
    img.alpha_composite(clipped_sheen)
    img.alpha_composite(rim)

    # Heatmap palette matching SaveMyKeys in-game UI
    GREEN = ((38, 128, 78, 255), (22, 74, 46, 255), (79, 209, 139, 255), (79, 209, 139))
    YELLOW = ((176, 134, 28, 255), (108, 82, 16, 255), (240, 198, 72, 255), (240, 198, 72))
    RED = ((176, 48, 52, 255), (108, 26, 30, 255), (242, 102, 102, 255), (242, 102, 102))
    BLUE = ((56, 86, 122, 255), (34, 54, 78, 255), (107, 146, 196, 255), None)
    SLATE = ((46, 56, 74, 255), (28, 35, 48, 255), (92, 109, 138, 255), None)

    # Stylized 3-row mini-keyboard layout centered vertically & horizontally
    key_w = 196
    key_h = 166
    gap = 34
    space_h = 114
    total_h = key_h + gap + 20 + key_h + gap + 20 + space_h + 20
    start_y = (SIZE - total_h) // 2 + 6

    # Row 1: [E (Green)] [W (Green)] [! (Red - Conflict)]
    row1_x = (SIZE - (3 * key_w + 2 * gap)) // 2
    draw_keycap(img, (row1_x, start_y, row1_x + key_w, start_y + key_h), *GREEN, letter="E")
    draw_keycap(img, (row1_x + key_w + gap, start_y, row1_x + 2 * key_w + gap, start_y + key_h), *GREEN, letter="W")
    draw_keycap(img, (row1_x + 2 * (key_w + gap), start_y, row1_x + 3 * key_w + 2 * gap, start_y + key_h), *RED, letter="!")

    # Row 2: [A (Blue)] [S (Yellow - Context)] [D (Green)]
    row2_y = start_y + key_h + gap + 20
    draw_keycap(img, (row1_x, row2_y, row1_x + key_w, row2_y + key_h), *BLUE, letter="A")
    draw_keycap(img, (row1_x + key_w + gap, row2_y, row1_x + 2 * key_w + gap, row2_y + key_h), *YELLOW, letter="S")
    draw_keycap(img, (row1_x + 2 * (key_w + gap), row2_y, row1_x + 3 * key_w + 2 * gap, row2_y + key_h), *GREEN, letter="D")

    # Row 3: Wide Spacebar (Resolved / Safe)
    row3_y = row2_y + key_h + gap + 20
    space_w = 3 * key_w + 2 * gap
    draw_keycap(
        img,
        (row1_x, row3_y, row1_x + space_w, row3_y + space_h),
        *SLATE,
        accent_bar=(240, 22),
    )

    # Crisp green check badge on top-right corner of the red conflict key
    badge = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    bd = ImageDraw.Draw(badge)
    bx, by, br = row1_x + space_w + 4, start_y - 6, 62
    bd.ellipse([bx - br - 10, by - br - 10, bx + br + 10, by + br + 10], fill=(16, 22, 34, 255))
    bd.ellipse([bx - br, by - br, bx + br, by + br], fill=(44, 168, 96, 255), outline=(112, 232, 164, 255), width=8)
    draw_glyph(bd, "✓", bx, by, size=54, color=(255, 255, 255, 255))
    img.alpha_composite(badge)

    # Downsample 2x -> 512x512 crisp RGBA PNG
    final = img.resize((OUT_SIZE, OUT_SIZE), Image.Resampling.LANCZOS)
    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    final.save(OUT_PATH, format="PNG", optimize=True)
    print(f"Generated {OUT_PATH} ({final.size[0]}x{final.size[1]})")


if __name__ == "__main__":
    main()
