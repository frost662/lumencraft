# LumenCraft 1.3.0 (Minecraft Java 1.18.2, Fabric)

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

## Build the .jar (free, on GitHub, nothing to install)
1. Make a new repository on github.com.
2. Upload everything in this folder, including the `.github` folder.
   (If the web upload skips `.github`, use "Add file > Create new file", name it
   `.github/workflows/build.yml` and paste in that file's contents.)
3. Open the **Actions** tab, open the latest "Build mod" run and wait for the green tick.
4. Download **lumencraft-mod** at the bottom of the page and unzip it.
   Use `lumencraft-1.3.0.jar` (not the `-sources` one).

## Install
1. Install Fabric Loader for 1.18.2 from fabricmc.net.
2. Put these in your `.minecraft/mods` folder:
   - `lumencraft-1.3.0.jar`
   - Fabric API `0.77.0+1.18.2` (from Modrinth or CurseForge)

## Notes
- For corner shadows, set Video Settings > Smooth Lighting to Maximum.
- For mob shadows, turn Video Settings > Entity Shadows on.
- Block shadow changes apply when you close the settings window.
- Light shadows only come from full blocks. Stairs, slabs, fences and mobs do not cast them.
- Slow PC? Set "Soft screen bloom" to 0, and lower "Lights casting shadows" and "Glow range".
- Sodium replaces Minecraft's block renderer, so the shadow sliders may not work with it.
