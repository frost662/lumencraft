# LumenCraft 1.0.0 (Minecraft Java 1.18.2, Fabric)

Better-looking lighting without shader packs. Press **O** in game for the settings window.

## What it does
- Lighting: warm torches, blue moonlight, darker caves, brightness, contrast
- Shadows: stronger corner and block-side shading, darker and bigger mob shadows
- Bloom: a soft glow around torches, lava, glowstone and other lights
- Screen: vignette, warm or cool tint, fog distance
- Sounds: rain, thunder, footsteps, explosions, caves, water and lava, portals
- Built-in resource pack: glowing sun

These are imitations. There are no sun shadows that move across the ground, and no true
screen-wide bloom, because those need shaders.

## Build the .jar (free, on GitHub, nothing to install)
1. Make a new repository on github.com.
2. Upload everything in this folder, including the `.github` folder.
   (If the web upload skips `.github`, use "Add file > Create new file", name it
   `.github/workflows/build.yml` and paste in that file's contents.)
3. Open the **Actions** tab, open the latest "Build mod" run and wait for the green tick.
4. Download **lumencraft-mod** at the bottom of the page and unzip it.
   Use `lumencraft-1.0.0.jar` (not the `-sources` one).

## Install
1. Install Fabric Loader for 1.18.2 from fabricmc.net.
2. Put these in your `.minecraft/mods` folder:
   - `lumencraft-1.0.0.jar`
   - Fabric API `0.77.0+1.18.2` (from Modrinth or CurseForge)

## Notes
- For corner shadows, set Video Settings > Smooth Lighting to Maximum.
- For mob shadows, turn Video Settings > Entity Shadows on.
- Block shadow changes apply when you close the settings window.
- Slow PC? Lower "Glow range" and "Max glowing lights", or set Glow strength to 0.
- Sodium replaces Minecraft's block renderer, so the shadow sliders may not work with it.
