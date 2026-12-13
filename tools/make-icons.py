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

# The artwork draws a rounded card inset in a blue glow. The adaptive layer
# uses just that card, zoomed to the full 108dp canvas, so the launcher mask
# only ever crops the card's own edges.
CARD_INSET = 0.135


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


def main() -> None:
    art = Image.open(SRC).convert("RGB").resize((1024, 1024), Image.LANCZOS)
    card = card_of(art)

    for density, scale in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)

        legacy_px = int(48 * scale)
        legacy = card.resize((legacy_px, legacy_px), Image.LANCZOS).convert("RGBA")
        legacy.putalpha(rounded_mask(legacy_px))
        legacy.save(folder / "ic_launcher.png")

        # Round icon: the card already fills the frame, so just mask it.
        round_icon = card.resize((legacy_px, legacy_px), Image.LANCZOS).convert("RGBA")
        round_icon.putalpha(circle_mask(legacy_px))
        round_icon.save(folder / "ic_launcher_round.png")

        # Adaptive icon: the card fills the whole 108dp canvas, so the
        # launcher's mask only ever sees the emblem and its blue card.
        adaptive_px = int(108 * scale)
        adaptive = card.resize((adaptive_px, adaptive_px), Image.LANCZOS).convert("RGBA")
        adaptive.save(folder / "ic_launcher_background.png")
        Image.new("RGBA", (adaptive_px, adaptive_px), (0, 0, 0, 0)).save(
            folder / "ic_launcher_foreground.png"
        )

        # Monochrome layer for Android 13 themed icons.
        gray = card.convert("L").resize((adaptive_px, adaptive_px), Image.LANCZOS)
        mono = Image.new("RGBA", (adaptive_px, adaptive_px), (0, 0, 0, 0))
        white = Image.new("RGBA", (adaptive_px, adaptive_px), (255, 255, 255, 255))
        mono.paste(white, (0, 0), gray.point(lambda v: 255 if v > 130 else 0))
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
    circ = card.resize((240, 240), Image.LANCZOS).convert("RGBA")
    circ.putalpha(circle_mask(240))
    preview.paste(circ, (260, 10), circ)
    adaptive = card.resize((240, 240), Image.LANCZOS).convert("RGBA")
    adaptive.putalpha(rounded_mask(240, 0.28))
    preview.paste(adaptive, (510, 10), adaptive)
    preview.save(ROOT / "tools/icon-preview.png")
    print("icons written")


if __name__ == "__main__":
    main()
