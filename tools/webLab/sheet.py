"""Tiles the frames of each transition in a shots folder into one contact sheet: python3 sheet.py <dir> [prefix...]"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

SCALE = 0.42


def sheet(directory: Path, prefix: str) -> Path:
    paths = sorted(directory.glob(f"{prefix}-[0-9][0-9][0-9].png"))
    if not paths:
        paths = sorted(directory.glob(f"{prefix}*.png"))
    images = [Image.open(it) for it in paths]
    width, height = int(images[0].width * SCALE), int(images[0].height * SCALE)
    columns = 3
    rows = (len(images) + columns - 1) // columns
    out = Image.new("RGB", (width * columns, (height + 18) * rows), "black")
    draw = ImageDraw.Draw(out)
    for index, (path, image) in enumerate(zip(paths, images)):
        x, y = index % columns * width, index // columns * (height + 18)
        out.paste(image.resize((width, height)), (x, y + 18))
        draw.text((x + 4, y + 3), path.stem, fill="white")
    target = directory / f"sheet-{prefix}.png"
    out.save(target)
    return target


if __name__ == "__main__":
    directory = Path(sys.argv[1])
    prefixes = sys.argv[2:] or sorted({p.stem.rsplit("-", 1)[0] for p in directory.glob("*-[0-9][0-9][0-9].png")})
    for prefix in prefixes:
        print(sheet(directory, prefix))
