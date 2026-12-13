"""Builds every launcher icon variant from the source artwork.

Run from the project root: python3 tools/make-icons.py
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "uploads/noqte-gpt-image-2-6-36c07a_40fa5a88.jpg"
RES = ROOT / "app/src/main/res"

DENSITIES = {
    "mdpi": 1.0,
    "hdpi": 1.5,
    "xhdpi": 2.0,
    "xxhdpi": 3.0,
    "xxxhdpi": 4.0,
}

# Colours sampled from the artwork so the adaptive background blends in.
BG_INNER = (11, 129, 252)
BG_MID = (2, 86, 190)
BG_EDGE = (0, 39, 144)

# The artwork draws a rounded card inset in a blue glow. Adaptive icons are
# 108dp with only the middle ~72dp guaranteed visible, so the card is placed
# inside that safe zone on top of a matching glow instead of filling the whole
# canvas - otherwise launchers zoom it and it looks oversized and clipped.
CARD_INSET = 0.135
ADAPTIVE_SAFE = 0.48
LEGACY_FILL = 0.92


def rounded_mask(size: int, radius_ratio: float = 0.225) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        (0, 0, size - 1, size - 1), radius=int(size * radius_ratio), fill=255
    )
    return mask


def circle_mask(size: int) -> Image.Image:
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    return mask


def radial_background(size: int) -> Image.Image:
    """Blue radial gradient matching the artwork's backdrop."""
    small = 64
    img = Image.new("RGB", (small, small))
    px = img.load()
    center = (small - 1) / 2
    for y in range(small):
        for x in range(small):
            dist = min(1.0, (((x - center) ** 2 + (y - center) ** 2) ** 0.5) / center)
            if dist < 0.5:
                t = dist / 0.5
                color = tuple(int(BG_INNER[i] + (BG_MID[i] - BG_INNER[i]) * t) for i in range(3))
            else:
                t = (dist - 0.5) / 0.5
                color = tuple(int(BG_MID[i] + (BG_EDGE[i] - BG_MID[i]) * t) for i in range(3))
            px[x, y] = color
    return img.resize((size, size), Image.BICUBIC)


def feathered_art(size: int, fill_ratio: float) -> Image.Image:
    """The artwork, scaled into the middle of a transparent canvas with a
    soft radial fade so its own rounded-square edge disappears."""
    art = Image.open(SRC).convert("RGB").resize((1024, 1024), Image.LANCZOS)
    inner_px = int(size * fill_ratio)
    art = art.resize((inner_px, inner_px), Image.LANCZOS).convert("RGBA")

    alpha = Image.new("L", (inner_px, inner_px), 0)
    px = alpha.load()
    center = (inner_px - 1) / 2
    solid = inner_px * 0.36
    fade = inner_px * 0.14
    for y in range(inner_px):
        for x in range(inner_px):
            d = (((x - center) ** 2 + (y - center) ** 2) ** 0.5)
            if d <= solid:
                px[x, y] = 255
            elif d >= solid + fade:
                px[x, y] = 0
            else:
                px[x, y] = int(255 * (1 - (d - solid) / fade))
    art.putalpha(alpha)

    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    offset = (size - inner_px) // 2
    canvas.paste(art, (offset, offset), art)
    return canvas


def card_of(art: Image.Image) -> Image.Image:
    """The rounded card inside the artwork, without the surrounding glow."""
    side = art.width
    inset = int(side * CARD_INSET)
    return art.crop((inset, inset, side - inset, side - inset))


def inset_card(card: Image.Image, canvas_px: int, fill: float) -> Image.Image:
    """The card centred on a transparent square at [fill] of its width."""
    inner = max(1, int(canvas_px * fill))
    art = card.resize((inner, inner), Image.LANCZOS).convert("RGBA")
    # The crop still carries the artwork's glow in its corners; the rounded
    # mask trims that back to the card's own silhouette.
    art.putalpha(rounded_mask(inner, 0.225))
    canvas = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    offset = (canvas_px - inner) // 2
    canvas.paste(art, (offset, offset), art)
    return canvas


def main() -> None:
    art = Image.open(SRC).convert("RGB").resize((1024, 1024), Image.LANCZOS)
    card = card_of(art)

    for density, scale in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)

        legacy_px = int(48 * scale)
        # Pre-26 launchers show the bitmap as-is, so keep the artwork's own
        # glow margin instead of cropping to the card.
        legacy = art.resize((legacy_px, legacy_px), Image.LANCZOS).convert("RGBA")
        legacy.putalpha(rounded_mask(legacy_px))
        legacy.save(folder / "ic_launcher.png")

        # Round icon: the whole artwork inside a circle keeps the glow.
        round_icon = art.resize((legacy_px, legacy_px), Image.LANCZOS).convert("RGBA")
        round_icon.putalpha(circle_mask(legacy_px))
        round_icon.save(folder / "ic_launcher_round.png")

        # Adaptive icon: blue glow behind, card inside the 72dp safe zone.
        adaptive_px = int(108 * scale)
        radial_background(adaptive_px).convert("RGBA").save(
            folder / "ic_launcher_background.png"
        )
        inset_card(card, adaptive_px, ADAPTIVE_SAFE).save(
            folder / "ic_launcher_foreground.png"
        )

        # Monochrome layer for Android 13 themed icons.
        mono_px = int(adaptive_px * ADAPTIVE_SAFE)
        gray = card.convert("L").resize((mono_px, mono_px), Image.LANCZOS)
        mono_card = Image.new("RGBA", (mono_px, mono_px), (0, 0, 0, 0))
        white = Image.new("RGBA", (mono_px, mono_px), (255, 255, 255, 255))
        mono_card.paste(white, (0, 0), gray.point(lambda v: 255 if v > 130 else 0))
        mono = Image.new("RGBA", (adaptive_px, adaptive_px), (0, 0, 0, 0))
        offset = (adaptive_px - mono_px) // 2
        mono.paste(mono_card, (offset, offset), mono_card)
        mono.save(folder / "ic_launcher_monochrome.png")

    drawable = RES / "drawable-nodpi"
    drawable.mkdir(parents=True, exist_ok=True)
    logo = card.resize((512, 512), Image.LANCZOS).convert("RGBA")
    logo.putalpha(rounded_mask(512))
    logo.save(drawable / "nava_logo.png")

    store = ROOT / "store"
    store.mkdir(exist_ok=True)
    art.resize((512, 512), Image.LANCZOS).save(store / "icon-512.png")

    # Contact sheet for a quick visual check.
    preview = Image.new("RGB", (760, 260), (242, 245, 250))
    preview.paste(art.resize((240, 240), Image.LANCZOS), (10, 10))
    circ = art.resize((240, 240), Image.LANCZOS).convert("RGBA")
    circ.putalpha(circle_mask(240))
    preview.paste(circ, (260, 10), circ)

    # Simulate what a launcher actually shows: the central 72dp of the 108dp
    # adaptive canvas, masked to a rounded square.
    canvas = int(240 / 0.6667)
    adaptive = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    adaptive.paste(radial_background(canvas).convert("RGBA"), (0, 0))
    fg = inset_card(card, canvas, ADAPTIVE_SAFE)
    adaptive.paste(fg, (0, 0), fg)
    shift = (canvas - 240) // 2
    adaptive = adaptive.crop((shift, shift, shift + 240, shift + 240))
    adaptive.putalpha(rounded_mask(240, 0.28))
    preview.paste(adaptive, (510, 10), adaptive)
    preview.save(ROOT / "tools/icon-preview.png")
    print("icons written")


if __name__ == "__main__":
    main()
