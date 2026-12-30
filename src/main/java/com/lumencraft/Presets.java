package com.lumencraft;

import java.util.function.Consumer;

/** Ready-made looks. Each starts from the default look and keeps your sound settings. */
public enum Presets {
    BALANCED("Balanced", c -> {
    }),
    VIBRANT("Vibrant Day", c -> {
        c.saturation = 1.55f;
        c.exposure = 1.15f;
        c.dreamyHaze = 0.1f;
        c.sunWarmth = 0.5f;
        c.mist = 0.2f;
        c.softBloom = 0.4f;
        c.contrast = 1.05f;
        c.vignette = 0f;
    }),
    DREAMY("Dreamy Pink", c -> {
        c.saturation = 1.2f;
        c.exposure = 1.15f;
        c.dreamyHaze = 0.9f;
        c.mist = 0.65f;
        c.shadowTint = 0.6f;
        c.softBloom = 0.9f;
        c.shadowLift = 0.75f;
        c.sunWarmth = 0.3f;
        c.bloomStrength = 0.6f;
        c.bloomSize = 1.5f;
    }),
    CINEMATIC("Cinematic", c -> {
        c.saturation = 1.1f;
        c.exposure = 1.0f;
        c.contrast = 1.15f;
        c.dreamyHaze = 0.15f;
        c.shadowLift = 0.25f;
        c.sunWarmth = 0.6f;
        c.vignette = 0.45f;
        c.softBloom = 0.6f;
        c.faceShading = 1.15f;
        c.cornerShadows = 1.1f;
        c.lightShadows = 1f;
    }),
    COZY("Cozy Night", c -> {
        c.torchWarmth = 0.9f;
        c.torchStrength = 0.6f;
        c.moonlight = 0.4f;
        c.sunWarmth = 0.7f;
        c.bloomStrength = 0.8f;
        c.bloomSize = 1.6f;
        c.softBloom = 0.7f;
        c.vignette = 0.3f;
        c.lightShadows = 1f;
    }),
    SPOOKY("Spooky Caves", c -> {
        c.saturation = 0.85f;
        c.exposure = 0.95f;
        c.brightness = 0f;
        c.caveDarkness = 0.85f;
        c.shadowLift = 0f;
        c.dreamyHaze = 0f;
        c.sunWarmth = 0f;
        c.moonlight = 0.7f;
        c.coolTint = 0.2f;
        c.vignette = 0.6f;
        c.mist = 0.55f;
        c.cornerShadows = 1.25f;
        c.lightShadows = 1f;
    }),
    LOW_END("Low-end PC", c -> {
        // Keeps the free color and lighting changes, drops everything that costs frames.
        c.softBloom = 0f;
        c.lightShadows = 0f;
        c.sunShafts = 0f;
        c.waving = false;
        c.bloomStrength = 0.35f;
        c.bloomRange = 10f;
        c.bloomMaxLights = 32f;
    }),
    VANILLA("Vanilla", c -> c.copyFrom(c.vanillaVisuals()));

    public final String title;
    private final Consumer<Config> changes;

    Presets(String title, Consumer<Config> changes) {
        this.title = title;
        this.changes = changes;
    }

    public void apply() {
        Config c = Config.get().defaultLook();
        changes.accept(c);
        Config.set(c);
    }
}
