package com.lumencraft;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Settings window. Changes show live behind it, except block shadows, which apply on close. */
public class SettingsScreen extends Screen {
    private static final String[] TABS = {"Presets", "Color", "Lighting", "Shadows", "Bloom", "Screen", "Nature", "Clouds", "Sounds"};
    private static int tab = 0;

    private final Screen parent;
    private final float startCorner;
    private final float startFace;
    private final boolean startEnabled;
    private final String startWaving;
    private final boolean startWaterWaves;
    private int row;

    public SettingsScreen(Screen parent) {
        super(Component.literal("LumenCraft settings"));
        this.parent = parent;
        Config c = Config.get();
        this.startCorner = c.cornerShadows;
        this.startFace = c.faceShading;
        this.startEnabled = c.enabled;
        this.startWaving = c.waving + " " + c.wavingStrength;
        this.startWaterWaves = c.waterWaves;
    }

    @Override
    protected void init() {
        row = 0;
        int tabWidth = Math.min(52, (width - 8) / TABS.length);
        int left = width / 2 - tabWidth * TABS.length / 2;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            Button button = button(TABS[i], left + i * tabWidth, 24, tabWidth - 2, () -> {
                tab = index;
                rebuildWidgets();
            });
            button.active = i != tab;
        }

        Config c = Config.get();
        switch (tab) {
            case 0 -> {
                Presets[] presets = Presets.values();
                for (int i = 0; i < presets.length; i++) {
                    Presets preset = presets[i];
                    button(preset.title, width / 2 - 154 + (i % 2) * 156, 54 + (i / 2) * 24, 152, () -> {
                        preset.apply();
                        rebuildWidgets();
                    });
                }
            }
            case 1 -> {
                percent("Vibrance", 0.5f, 2, c.saturation, v -> c.saturation = v);
                percent("Brighten shadows", 0, 1, c.shadowLift, v -> c.shadowLift = v);
                percent("Sunlight warmth", 0, 1, c.sunWarmth, v -> c.sunWarmth = v);
                percent("Exposure", 0.7f, 1.5f, c.exposure, v -> c.exposure = v);
                percent("Bright day and night lighting", 0, 1, c.brightLighting, v -> c.brightLighting = v);
                percent("Dreamy haze", 0, 1, c.dreamyHaze, v -> c.dreamyHaze = v);
                percent("Shadow tint (lilac)", 0, 1, c.shadowTint, v -> c.shadowTint = v);
                percent("Soft screen bloom", 0, 1.5f, c.softBloom, v -> c.softBloom = v);
            }
            case 2 -> {
                percent("Extra brightness", 0, 1, c.brightness, v -> c.brightness = v);
                percent("Torch warmth", 0, 1, c.torchWarmth, v -> c.torchWarmth = v);
                percent("Torch strength", 0, 1, c.torchStrength, v -> c.torchStrength = v);
                percent("Cave darkness", 0, 1, c.caveDarkness, v -> c.caveDarkness = v);
                percent("Blue moonlight", 0, 1, c.moonlight, v -> c.moonlight = v);
                percent("Contrast", 0.8f, 1.4f, c.contrast, v -> c.contrast = v);
            }
            case 3 -> {
                button("Light shadows: " + (LightShadows.isOn() ? "ON" : "OFF"), width / 2 - 100,
                        50 + row++ * 22, 200, () -> {
                            LightShadows.toggle();
                            rebuildWidgets();
                        });
                percent("Shadow darkness", 0, 1, c.lightShadows, v -> c.lightShadows = v);
                number("Lights casting shadows", 1, 16, c.shadowLights, v -> c.shadowLights = v);
                percent("Corner shadows", 0, 1.25f, c.cornerShadows, v -> c.cornerShadows = v);
                percent("Block side shading", 0, 2, c.faceShading, v -> c.faceShading = v);
                percent("Mob shadow darkness", 0, 3, c.entityShadow, v -> c.entityShadow = v);
                percent("Mob shadow size", 0.5f, 2, c.entityShadowSize, v -> c.entityShadowSize = v);
                percent("Cast shadows from trees and blocks", 0, 1, c.sunCastShadows, v -> c.sunCastShadows = v);
                percent("Shadow quality", 0, 1, c.sunShadowQuality, v -> c.sunShadowQuality = v);
            }
            case 4 -> {
                percent("Glow strength", 0, 1.5f, c.bloomStrength, v -> c.bloomStrength = v);
                percent("Glow size", 0.3f, 2.5f, c.bloomSize, v -> c.bloomSize = v);
                number("Glow range (blocks)", 8, 32, c.bloomRange, v -> c.bloomRange = v);
                number("Max glowing lights", 16, 256, c.bloomMaxLights, v -> c.bloomMaxLights = v);
            }
            case 5 -> {
                percent("Vignette", 0, 1, c.vignette, v -> c.vignette = v);
                percent("Warm tint", 0, 1, c.warmTint, v -> c.warmTint = v);
                percent("Cool tint", 0, 1, c.coolTint, v -> c.coolTint = v);
                percent("Soft mist", 0, 1, c.mist, v -> c.mist = v);
                percent("Fog distance", 0.5f, 1.5f, c.fogDistance, v -> c.fogDistance = v);
            }
            case 6 -> {
                percent("Sun shafts (god rays)", 0, 1.5f, c.sunShafts, v -> c.sunShafts = v);
                percent("Sun glare reduction", 0, 1, c.sunGlare, v -> c.sunGlare = v);
                button("Waving foliage: " + (c.waving ? "ON" : "OFF"), width / 2 - 100, 50 + row++ * 22, 200, () -> {
                    c.waving = !c.waving;
                    rebuildWidgets();
                });
                percent("Waving strength", 0.1f, 1, c.wavingStrength, v -> c.wavingStrength = v);
                percent("Water reflection strength", 0, 1, c.waterReflectStrength, v -> c.waterReflectStrength = v);
                percent("Rain sheen strength", 0, 1, c.rainSheen, v -> c.rainSheen = v);
                button("Water reflections (costs FPS): " + (c.reflections ? "ON" : "OFF"), width / 2 - 100, 50 + row++ * 22, 200, () -> {
                    c.reflections = !c.reflections;
                    rebuildWidgets();
                });
                button("Water waves: " + (c.waterWaves ? "ON" : "OFF"), width / 2 - 100, 50 + row++ * 22, 200, () -> {
                    c.waterWaves = !c.waterWaves;
                    rebuildWidgets();
                });
                button("Rain reflections: " + (c.rainReflections ? "ON" : "OFF"), width / 2 - 100, 50 + row++ * 22, 200, () -> {
                    c.rainReflections = !c.rainReflections;
                    rebuildWidgets();
                });
            }
            case 7 -> {
                button("Volumetric clouds: " + (c.volumetricClouds ? "ON" : "OFF"), width / 2 - 100, 50 + row++ * 22, 200, () -> {
                    c.volumetricClouds = !c.volumetricClouds;
                    rebuildWidgets();
                });
                percent("Cloud coverage", 0, 1, c.cloudCoverage, v -> c.cloudCoverage = v);
                percent("Cloud density", 0, 2, c.cloudDensity, v -> c.cloudDensity = v);
                percent("Cloud thickness", 8, 60, c.cloudThickness, v -> c.cloudThickness = v);
                percent("Cloud resolution (lower is faster)", 0.125f, 0.5f, c.cloudQuality, v -> c.cloudQuality = v);
                percent("Cloud speed (0 freezes)", 0, 3, c.cloudSpeed, v -> c.cloudSpeed = v);
            }
            default -> {
                percent("Rain", 0, 2, c.rainVolume, v -> c.rainVolume = v);
                percent("Thunder", 0, 2, c.thunderVolume, v -> c.thunderVolume = v);
                percent("Footsteps", 0, 2, c.footstepVolume, v -> c.footstepVolume = v);
                percent("Explosions", 0, 2, c.explosionVolume, v -> c.explosionVolume = v);
                percent("Cave sounds", 0, 2, c.caveVolume, v -> c.caveVolume = v);
                percent("Water and lava", 0, 2, c.liquidVolume, v -> c.liquidVolume = v);
                percent("Portals", 0, 2, c.portalVolume, v -> c.portalVolume = v);
            }
        }

        int y = height - 26;
        button(c.enabled ? "Mod: ON" : "Mod: OFF", width / 2 - 154, y, 74, () -> {
            c.enabled = !c.enabled;
            rebuildWidgets();
        });
        button("Defaults", width / 2 - 76, y, 74, () -> {
            Config.set(Config.fresh());
            rebuildWidgets();
        });
        button("Vanilla look", width / 2 + 2, y, 74, () -> {
            Config.set(Config.get().vanillaVisuals());
            rebuildWidgets();
        });
        button("Done", width / 2 + 80, y, 74, this::onClose);
    }

    private Button button(String label, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, width, 20).build());
    }

    private void percent(String name, float min, float max, float current, Consumer<Float> setter) {
        slider(name, min, max, current, setter, true);
    }

    private void number(String name, float min, float max, float current, Consumer<Float> setter) {
        slider(name, min, max, current, setter, false);
    }

    private void slider(String name, float min, float max, float current, Consumer<Float> setter, boolean percent) {
        int y = 50 + row++ * 22;
        double start = Math.max(0, Math.min(1, (current - min) / (max - min)));
        addRenderableWidget(new Slider(width / 2 - 100, y, name, min, max, start, setter, percent));
    }

    private static class Slider extends AbstractSliderButton {
        private final String name;
        private final float min;
        private final float max;
        private final Consumer<Float> setter;
        private final boolean percent;

        Slider(int x, int y, String name, float min, float max, double start, Consumer<Float> setter, boolean percent) {
            super(x, y, 200, 20, Component.empty(), start);
            this.name = name;
            this.min = min;
            this.max = max;
            this.setter = setter;
            this.percent = percent;
            updateMessage();
        }

        private float current() {
            float raw = min + (float) value * (max - min);
            return percent ? Math.round(raw * 20f) / 20f : Math.round(raw);
        }

        @Override
        protected void updateMessage() {
            String shown = percent ? Math.round(current() * 100) + "%" : String.valueOf(Math.round(current()));
            setMessage(Component.literal(name + ": " + shown));
        }

        @Override
        protected void applyValue() {
            setter.accept(current());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // Only dim the top and bottom so you can see your changes live.
        graphics.fill(0, 0, width, 46, 0x90000000);
        graphics.fill(0, height - 32, width, height, 0x90000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(font, title, width / 2, 9, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        Config c = Config.get();
        c.save();
        boolean chunksChanged = c.cornerShadows != startCorner || c.faceShading != startFace
                || c.enabled != startEnabled
                || !startWaving.equals(Config.get().waving + " " + Config.get().wavingStrength)
                || startWaterWaves != Config.get().waterWaves;
        if (chunksChanged && minecraft.level != null) {
            minecraft.levelExtractor.allChanged();
        }
    }
}
