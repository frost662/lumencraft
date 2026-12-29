package com.lumencraft;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;

import java.util.function.Consumer;

/** Settings window. Changes show live behind it, except block shadows, which apply on close. */
public class SettingsScreen extends Screen {
    private static final String[] TABS = {"Presets", "Color", "Lighting", "Shadows", "Bloom", "Screen", "Sounds"};
    private static int tab = 0;

    private final Screen parent;
    private final float startCorner;
    private final float startFace;
    private final boolean startEnabled;
    private int row;

    public SettingsScreen(Screen parent) {
        super(new LiteralText("LumenCraft settings"));
        this.parent = parent;
        Config c = Config.get();
        this.startCorner = c.cornerShadows;
        this.startFace = c.faceShading;
        this.startEnabled = c.enabled;
    }

    @Override
    protected void init() {
        row = 0;
        int tabWidth = Math.min(62, (width - 20) / TABS.length);
        int left = width / 2 - tabWidth * TABS.length / 2;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            ButtonWidget button = new ButtonWidget(left + i * tabWidth, 24, tabWidth - 2, 20,
                    new LiteralText(TABS[i]), b -> {
                tab = index;
                rebuild();
            });
            button.active = i != tab;
            addDrawableChild(button);
        }

        Config c = Config.get();
        switch (tab) {
            case 0 -> {
                Presets[] presets = Presets.values();
                for (int i = 0; i < presets.length; i++) {
                    Presets preset = presets[i];
                    addDrawableChild(new ButtonWidget(width / 2 - 154 + (i % 2) * 156, 54 + (i / 2) * 24, 152, 20,
                            new LiteralText(preset.title), button -> {
                        preset.apply();
                        rebuild();
                    }));
                }
            }
            case 1 -> {
                percent("Vibrance", 0.5f, 2, c.saturation, v -> c.saturation = v);
                percent("Brighten shadows", 0, 1, c.shadowLift, v -> c.shadowLift = v);
                percent("Sunlight warmth", 0, 1, c.sunWarmth, v -> c.sunWarmth = v);
                percent("Exposure", 0.7f, 1.5f, c.exposure, v -> c.exposure = v);
                percent("Dreamy haze", 0, 1, c.dreamyHaze, v -> c.dreamyHaze = v);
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
                percent("Light shadows", 0, 1, c.lightShadows, v -> c.lightShadows = v);
                number("Lights casting shadows", 1, 16, c.shadowLights, v -> c.shadowLights = v);
                percent("Corner shadows", 0, 1.25f, c.cornerShadows, v -> c.cornerShadows = v);
                percent("Block side shading", 0, 2, c.faceShading, v -> c.faceShading = v);
                percent("Mob shadow darkness", 0, 3, c.entityShadow, v -> c.entityShadow = v);
                percent("Mob shadow size", 0.5f, 2, c.entityShadowSize, v -> c.entityShadowSize = v);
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
        addDrawableChild(new ButtonWidget(width / 2 - 154, y, 74, 20,
                new LiteralText(c.enabled ? "Mod: ON" : "Mod: OFF"), b -> {
            c.enabled = !c.enabled;
            rebuild();
        }));
        addDrawableChild(new ButtonWidget(width / 2 - 76, y, 74, 20, new LiteralText("Defaults"), b -> {
            Config.set(Config.fresh());
            rebuild();
        }));
        addDrawableChild(new ButtonWidget(width / 2 + 2, y, 74, 20, new LiteralText("Vanilla look"), b -> {
            Config.set(Config.get().vanillaVisuals());
            rebuild();
        }));
        addDrawableChild(new ButtonWidget(width / 2 + 80, y, 74, 20, new LiteralText("Done"), b -> close()));
    }

    private void rebuild() {
        clearChildren();
        init();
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
        addDrawableChild(new Slider(width / 2 - 100, y, name, min, max, start, setter, percent));
    }

    private static class Slider extends SliderWidget {
        private final String name;
        private final float min;
        private final float max;
        private final Consumer<Float> setter;
        private final boolean percent;

        Slider(int x, int y, String name, float min, float max, double start, Consumer<Float> setter, boolean percent) {
            super(x, y, 200, 20, new LiteralText(""), start);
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
            setMessage(new LiteralText(name + ": " + shown));
        }

        @Override
        protected void applyValue() {
            setter.accept(current());
        }
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
        // Only dim the top and bottom so you can see your changes live.
        fill(matrices, 0, 0, width, 46, 0x90000000);
        fill(matrices, 0, height - 32, width, height, 0x90000000);
        drawCenteredText(matrices, textRenderer, title, width / 2, 9, 0xFFFFFF);
        super.render(matrices, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        Config c = Config.get();
        c.save();
        boolean chunksChanged = c.cornerShadows != startCorner || c.faceShading != startFace
                || c.enabled != startEnabled;
        if (chunksChanged && client.world != null) {
            client.worldRenderer.reload();
        }
    }
}
