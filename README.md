# LumenCraft 1.17.0 (Minecraft Java 26.4.1, Fabric)

Better-looking lighting without shader packs. Press **O** in game for the settings window.

## What it does
- Presets: Balanced, Vibrant Day, Dreamy Pink, Cinematic, Cozy Night, Spooky Caves, Low-end PC, Vanilla
- Color: vibrance, brighter shadows, sunlight warmth, exposure, dreamy haze, soft screen bloom
- Light shadows: full blocks cast shadows away from torches, lava and other lights
- Lighting: warm torches, blue moonlight, darker caves, brightness, contrast
- Shadows: stronger corner and block-side shading, darker and bigger mob shadows
- Bloom: a soft glow around torches, lava, glowstone and other lights
- Screen: vignette, warm or cool tint, soft mist, fog distance
- Sounds: rain, thunder, footsteps, explosions, caves, water and lava, portals
- Built-in resource pack: glowing sun

No shader pack is needed. The color tab uses one small full-screen pass of the kind vanilla
Minecraft already runs. There are no sun shadows that move across the ground.
Updating from an older version resets the visual settings to the new defaults (sound settings are kept).

## Get the .jar
Open the repository's **Actions** tab, open the latest "Build mod" run on the `mc-26.4.1` branch,
and download **lumencraft-mc26.4.1**. Use the jar that does not end in `-sources`.

## Install
1. Install Java 25 and Fabric Loader 0.20.1 or newer for Minecraft 26.4.1.
2. Put these in your `.minecraft/mods` folder:
   - `lumencraft-1.17.0+mc26.4.1.jar`
   - Fabric API `0.170.1+26.4.1` or newer

## Notes
- The 1.18.2 version lives on the `main` branch.
- For corner shadows, turn Smooth Lighting on. For mob shadows, turn Entity Shadows on.
- Press **K** to turn light shadows on or off.
- Sun shafts, waving foliage, water waves and water reflections are in the **Nature** tab. Waving foliage, water waves and reflections need Sodium. Water waves are real geometry: the surface rises and falls.
- Water reflections are off by default because they cost FPS. While it rains, upward-facing ground also gets a wet reflective sheen (same toggle). They reflect what is on screen, so they show blocks and sky, not things behind the camera.
- **Shadow tint** (Color tab) sets the lilac in shadows. It is off by default; the Dreamy Pink preset turns it on.
- Sun shafts and waving foliage are in the **Nature** tab. Waving foliage needs Sodium.
- Light shadows only come from full blocks. Stairs, slabs, fences and mobs do not cast them.
- Works with Sodium (tested with Sodium 0.9.4).
- On a weak PC, pick "Low-end PC". It turns off light shadows and soft bloom, the two most costly effects.
