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
    /** Lets a new release refresh old saved looks. 0 = saved by 1.0.0. */
    public int configVersion = 0;

    // Color (full screen pass)
    public float saturation = 1.25f;
    public float exposure = 1.05f;
    public float dreamyHaze = 0.4f;
    public float softBloom = 0.5f;
    public float shadowLift = 0.5f;
    public float sunWarmth = 0.4f;
    public float mist = 0.45f;
    /** 0 = neutral shadow lift, 1 = lilac (the old look). */
    public float shadowTint = 0f;

    // Sun shafts and moving plants
    public float sunShafts = 0.6f;
    // Sun glare: how much the bright sky around the sun is pulled down, 0 to 1
    public float sunGlare = 0.6f;
    // Cast shadows from things on screen, 0 to 1 darkness at full sun (moon is half)
    public float sunCastShadows = 0.6f;
    /** 0 is the fastest shadow map (512), 1 the sharpest (2048) and widest reach. */
    public float sunShadowQuality = 0.5f;
    // Bright day and night lighting: light and warm sun by day, cool moonlight and lifted shadows by night
    public float brightLighting = 0.5f;
    public boolean waving = true;
    public boolean waterWaves = true;
    public boolean reflections = false;
    public boolean rainReflections = false;
    // 0 to 1: how strong water reflections and the rain sheen on ground are
    public float waterReflectStrength = 1f;
    public float rainSheen = 0.6f;
    // Volumetric clouds: 0 to 1 coverage, 0 to 2 density, thickness in blocks, resolution as a fraction of the screen
    public boolean volumetricClouds = true;
    public float cloudCoverage = 0.5f;
    public float cloudDensity = 1f;
    public float cloudThickness = 24f;
    public float cloudQuality = 0.25f;
    // Cloud drift speed: 0 freezes the clouds, 1 is the default wind, 3 is fast.
    public float cloudSpeed = 1f;
    public float wavingStrength = 0.6f;

    // Shadows cast by torches and other lights
    public boolean shadowsOn = true;
    public float lightShadows = 0.9f;
    public float shadowLights = 8f;

    // Lighting
    public float brightness = 0.3f;
    public float torchWarmth = 0.5f;
    public float torchStrength = 0.3f;
    public float caveDarkness = 0.15f;
    public float moonlight = 0.15f;
    public float contrast = 1.0f;

    // Shadows
    public float cornerShadows = 0.95f;
    public float faceShading = 0.9f;
    public float entityShadow = 1.5f;
    public float entityShadowSize = 1.1f;

    // Bloom
    public float bloomStrength = 0.45f;
    public float bloomSize = 1.0f;
    public float bloomRange = 16f;
    public float bloomMaxLights = 40f;

    // Screen
    public float vignette = 0.1f;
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
    private static final int CURRENT_VERSION = 5;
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
                    if (c.configVersion < 3) {
                        return c.defaultLook();
                    }
                    if (c.configVersion < CURRENT_VERSION) {
                        // Keep your look. Only the settings that changed meaning are updated.
                        c.shadowLights = 8f;
                        c.bloomMaxLights = Math.min(c.bloomMaxLights, 40f);
                        c.configVersion = CURRENT_VERSION;
                    }
                    return c;
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[LumenCraft] Could not read settings, using defaults: " + e);
        }
        return fresh();
    }

    public static Config fresh() {
        Config c = new Config();
        c.configVersion = CURRENT_VERSION;
        return c;
    }

    /** Default looks, keeping the player's sound settings. */
    public Config defaultLook() {
        Config c = fresh();
        c.enabled = enabled;
        c.shadowsOn = shadowsOn;
        c.rainVolume = rainVolume;
        c.thunderVolume = thunderVolume;
        c.footstepVolume = footstepVolume;
        c.explosionVolume = explosionVolume;
        c.caveVolume = caveVolume;
        c.liquidVolume = liquidVolume;
        c.portalVolume = portalVolume;
        return c;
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
        c.saturation = 1;
        c.exposure = 1;
        c.dreamyHaze = 0;
        c.softBloom = 0;
        c.shadowLift = 0;
        c.sunWarmth = 0;
        c.mist = 0;
        c.lightShadows = 0;
        c.sunShafts = 0;
        c.sunGlare = 0;
        c.sunCastShadows = 0;
        c.brightLighting = 0;
        c.waving = false;
        c.waterWaves = false;
        c.reflections = false;
        c.rainReflections = false;
        c.volumetricClouds = false;
        return c;
    }

    /** Takes every setting from another config. */
    public void copyFrom(Config other) {
        try {
            for (java.lang.reflect.Field field : Config.class.getFields()) {
                if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    field.set(this, field.get(other));
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    public Config copy() {
        return GSON.fromJson(GSON.toJson(this), Config.class);
    }
}
