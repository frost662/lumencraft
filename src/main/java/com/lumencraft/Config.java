package com.lumencraft;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** All settings. 1.0 means "100%". Saved to config/lumencraft.json. */
public class Config {
    public boolean enabled = true;

    // Lighting
    public float brightness = 0.0f;
    public float torchWarmth = 0.6f;
    public float torchStrength = 0.3f;
    public float caveDarkness = 0.35f;
    public float moonlight = 0.5f;
    public float contrast = 1.1f;

    // Shadows
    public float cornerShadows = 1.15f;
    public float faceShading = 1.2f;
    public float entityShadow = 1.5f;
    public float entityShadowSize = 1.1f;

    // Bloom
    public float bloomStrength = 0.5f;
    public float bloomSize = 1.0f;
    public float bloomRange = 16f;
    public float bloomMaxLights = 96f;

    // Screen
    public float vignette = 0.25f;
    public float warmTint = 0.0f;
    public float coolTint = 0.0f;
    public float fogDistance = 1.0f;

    // Sounds
    public float rainVolume = 1.0f;
    public float thunderVolume = 1.0f;
    public float footstepVolume = 1.0f;
    public float explosionVolume = 1.0f;
    public float caveVolume = 1.0f;
    public float liquidVolume = 1.0f;
    public float portalVolume = 1.0f;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance;

    public static synchronized Config get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    public static synchronized void set(Config config) {
        instance = config;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("lumencraft.json");
    }

    private static Config load() {
        try {
            if (Files.exists(path())) {
                Config c = GSON.fromJson(Files.readString(path(), StandardCharsets.UTF_8), Config.class);
                if (c != null) {
                    return c;
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[LumenCraft] Could not read settings, using defaults: " + e);
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(path(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[LumenCraft] Could not save settings: " + e);
        }
    }

    /** A config that looks like plain Minecraft. Sound settings are kept. */
    public Config vanillaVisuals() {
        Config c = copy();
        c.brightness = 0;
        c.torchWarmth = 0;
        c.torchStrength = 0;
        c.caveDarkness = 0;
        c.moonlight = 0;
        c.contrast = 1;
        c.cornerShadows = 1;
        c.faceShading = 1;
        c.entityShadow = 1;
        c.entityShadowSize = 1;
        c.bloomStrength = 0;
        c.vignette = 0;
        c.warmTint = 0;
        c.coolTint = 0;
        c.fogDistance = 1;
        return c;
    }

    public Config copy() {
        return GSON.fromJson(GSON.toJson(this), Config.class);
    }
}
