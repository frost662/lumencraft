"""Draws the mod's textures from scratch (no Minecraft art is used)."""
import math
import os
from PIL import Image

base = os.path.join(os.path.dirname(os.path.abspath(__file__)), "src/main/resources")


def make(path, size, pixel):
    img = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            nx = (x + 0.5) / size * 2 - 1
            ny = (y + 0.5) / size * 2 - 1
            img.putpixel((x, y), pixel(nx, ny))
    full = os.path.join(base, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    img.save(full)


def glow(x, y):
    d = math.hypot(x, y)
    edge = math.exp(-4.0)
    v = max(0.0, (math.exp(-4.0 * d * d) - edge) / (1 - edge))
    return (int(255 * v), int(255 * v), int(255 * v), 255)


def vignette(x, y):
    d = math.hypot(x, y)
    return (0, 0, 0, int(230 * min(1, max(0, (d - 0.55) / 0.85)) ** 1.6))


def sun(x, y):
    # Drawn additively by the game, so black means invisible.
    square = max(abs(x), abs(y))
    halo = max(0, 1 - math.hypot(x, y)) ** 1.8
    if square < 0.25:
        return (255, 250, 215, 255)
    soft = max(0, 1 - (square - 0.25) / 0.12) * 0.45
    v = min(1, halo * 0.9 + soft)
    return (int(255 * v), int(205 * v), int(115 * v), 255)


make("assets/lumencraft/textures/glow.png", 64, glow)
make("assets/lumencraft/textures/vignette.png", 256, vignette)
make("resourcepacks/lumen_sky/assets/minecraft/textures/environment/sun.png", 128, sun)
