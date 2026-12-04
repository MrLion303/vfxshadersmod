package com.mrlion303.vfxshadersmod.client.photon;

import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXEffect;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.RendererSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient;
import com.lowdragmc.lowdraglib.utils.GradientColor;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.Curve;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.ECBCurves;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Box;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Cone;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.mrlion303.vfxshadersmod.client.effect.BlackHoleSkyEffect;
import com.mrlion303.vfxshadersmod.client.effect.CloudVortexEffect;
import com.mrlion303.vfxshadersmod.client.effect.SkyPortalEffect;
import com.mrlion303.vfxshadersmod.client.effect.GroundAuroraEffect;
import com.mrlion303.vfxshadersmod.client.effect.TerrainScanEffect;
import com.mrlion303.vfxshadersmod.client.effect.TrampolineWaveEffect;
import com.mrlion303.vfxshadersmod.client.render.BlackHoleVfxRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Puente del mod hacia el runtime real de Photon.
 *
 * Los presets se construyen con los emisores y las formas de Photon; no dibujan
 * partículas mediante el renderer VFX propio. Las mallas y shaders especializados
 * del mod pueden seguir complementándolos cuando el efecto lo requiere.
 */
public final class PhotonEffectBridge {
    private static final List<ActiveOneShot> ONE_SHOTS = new ArrayList<>();
    private static final Set<PhotonInstance> LIVE_INSTANCES =
            Collections.newSetFromMap(new IdentityHashMap<>());

    private PhotonEffectBridge() {
    }

    public enum Preset {
        ORBIT,
        HORIZON,
        RAINBOW_AURORA,
        FALLING_STARS,
        STARSSPEED,
        GROUND_WAVE,
        TRAMPOLINE,
        TERRAIN_SCAN,
        VORTEX,
        PORTAL,
        BLACK_HOLE,
        BLACK_HOLE_SKY,
        CONFETTI,
        CONFETTI_CYAN,
        FLAMES,
        POINT_ZERO,
        MINI_POINT_ZERO,
        ANOMALY,
        SMOKE_WAVE
    }

    /**
     * Crea el sistema Photon apropiado para una de las definiciones del mod.
     * Las coordenadas especiales se toman de la misma configuración que usa el VFX.
     */
    /**
     * Efectos cuya representación visual se ejecuta íntegramente con el runtime de Photon.
     * No deben dibujarse además con los renderizadores heredados del mod.
     */
    public static boolean usesPhotonAsPrimaryRenderer(String effectPath) {
        return switch (effectPath) {
            case "demo_orbit", "falling_stars", "rainbow_aurora_photon" -> true;
            default -> false;
        };
    }

    /** Este efecto no tiene renderer alternativo: necesita un runtime Photon vivo. */
    public static boolean requiresPhotonForVisibility(String effectPath) {
        return "rainbow_aurora_photon".equals(effectPath);
    }

    public static Handle playForEffect(String effectPath, Level level) {
        return playForEffect(effectPath, level, null);
    }

    public static Handle playForEffect(String effectPath, Level level, Vec3 activationOrigin) {
        Vec3 anchor = "rainbow_aurora_photon".equals(effectPath) && activationOrigin != null
                ? activationOrigin.add(0.0D, 1.0D, 0.0D)
                : anchorFor(effectPath, level);
        return switch (effectPath) {
            case "blackhole" -> Handle.empty();
            case "demo_orbit" -> play(level, anchor, Preset.ORBIT, 0, 1.0F);
            case "music_horizon_bars", "music_sync_bars" -> Handle.empty();
            case "rainbow_aurora" -> Handle.empty();
            case "rainbow_aurora_photon" -> play(level, anchor, Preset.RAINBOW_AURORA, 0, 1.0F);
            // El tinte integral del cielo requiere el shader propio; Photon no simula una cúpula de color.
            case "rainbow_sky" -> Handle.empty();
            // El shader compartido ya dibuja el anillo; evita añadir otro con partículas.
            case "blackhole_sky" -> Handle.empty();
            // El vórtice procedural es el renderizador principal y no necesita capas duplicadas.
            case "cloud_vortex" -> Handle.empty();
            case "starsspeed" -> Handle.empty();
            case "ground_aurora" -> play(level, anchor, Preset.GROUND_WAVE, GroundAuroraEffect.configuredColor(), 2.4F);
            case "falling_stars" -> play(level, anchor, Preset.FALLING_STARS, 0, 1.7F);
            case "scan" -> play(level, anchor, Preset.TERRAIN_SCAN, TerrainScanEffect.configuredColor(), 1.6F);
            case "trampolin" -> play(level, anchor, Preset.TRAMPOLINE, 0xFF58DFFF, (float) (TrampolineWaveEffect.configuredRadius() / 14.0D));
            // El portal propio ya contiene el panorama y las grietas geométricas.
            case "sky_portal" -> Handle.empty();
            default -> Handle.empty();
        };
    }

    /** Lanza un preset Photon de una sola ejecución desde coordenadas mundiales. */
    public static void playOneShot(String effectPath, Level level, Vec3 position) {
        if (level == null || !level.isClientSide()) return;
        Preset preset;
        int lifetime;
        switch (effectPath) {
            // El runtime permanece activo hasta que las últimas partículas tienen tiempo
            // de terminar su arco y caer, no solo hasta que deja de emitir.
            case "confeti" -> { preset = Preset.CONFETTI; lifetime = 125; }
            case "confeti_celeste" -> { preset = Preset.CONFETTI_CYAN; lifetime = 125; }
            case "llamas" -> { preset = Preset.FLAMES; lifetime = 100; }
            // Deja terminar las partículas y las estelas antes de destruir el runtime.
            case "punto_cero" -> { preset = Preset.POINT_ZERO; lifetime = 190; }
            case "mini_punto_cero" -> { preset = Preset.MINI_POINT_ZERO; lifetime = 190; }
            default -> { return; }
        }
        Handle handle = play(level, position, preset, 0, 1.0F);
        if (handle.isRunning()) ONE_SHOTS.add(new ActiveOneShot(handle, lifetime));
    }

    public static void tickOneShots() {
        Iterator<ActiveOneShot> iterator = ONE_SHOTS.iterator();
        while (iterator.hasNext()) {
            ActiveOneShot shot = iterator.next();
            if (!shot.handle.isRunning() || ++shot.age >= shot.maxAge) {
                shot.handle.close();
                iterator.remove();
            }
        }
    }

    public static void clearOneShots() {
        for (ActiveOneShot shot : ONE_SHOTS) shot.handle.close();
        ONE_SHOTS.clear();
    }

    /** Cierra también runtimes que hayan quedado fuera de los mapas de efectos activos. */
    public static void clearAllRuntimes() {
        for (PhotonInstance instance : new ArrayList<>(LIVE_INSTANCES)) {
            instance.stopNow();
        }
        LIVE_INSTANCES.clear();
    }

    private static final class ActiveOneShot {
        private final Handle handle;
        private final int maxAge;
        private int age;
        private ActiveOneShot(Handle handle, int maxAge) {
            this.handle = handle;
            this.maxAge = maxAge;
        }
    }

    /** Actualiza el ancla de los sistemas ambientales que deben acompañar al jugador. */
    public static void updateForEffect(String effectPath, Handle handle, Level level) {
        if (handle != null && followsPlayer(effectPath)) {
            handle.moveTo(anchorFor(effectPath, level));
        }
    }

    private static boolean followsPlayer(String effectPath) {
        return switch (effectPath) {
            case "demo_orbit", "rainbow_aurora_photon",
                    "blackhole_sky", "cloud_vortex", "falling_stars", "sky_portal" -> true;
            default -> false;
        };
    }

    private static Vec3 anchorFor(String effectPath, Level level) {
        Player player = Minecraft.getInstance().player;
        Vec3 base = player == null ? Vec3.ZERO : player.position().add(0.0D, 1.0D, 0.0D);
        return switch (effectPath) {
            case "ground_aurora" -> GroundAuroraEffect.configuredOrigin();
            case "scan" -> TerrainScanEffect.configuredOrigin();
            case "trampolin" -> TrampolineWaveEffect.configuredOrigin();
            case "blackhole_sky" -> base.add(BlackHoleSkyEffect.centerOffset());
            case "cloud_vortex" -> base.add(CloudVortexEffect.centerOffset());
            case "sky_portal" -> base.add(SkyPortalEffect.centerOffset());
            default -> base;
        };
    }

    public static Handle play(Level level, Vec3 position, Preset preset, int color, float scale) {
        if (level == null || !level.isClientSide()) {
            return Handle.empty();
        }

        FX fx = new FX();
        float safeScale = Math.max(0.1F, Math.min(20.0F, scale));
        switch (preset) {
            case ORBIT -> {
                addRing(fx, "Photon Orbit Outer", 1.8F * safeScale, 1.0F, 1.2F, 70, 0.06F, 0.13F, 0xFFB16BFF, 0);
                addRing(fx, "Photon Orbit Inner", 1.1F * safeScale, 1.0F, 1.8F, 48, 0.08F, 0.10F, 0xFF4FE6FF, 1);
                addRing(fx, "Photon Orbit Accent", 0.65F * safeScale, 1.0F, 0.9F, 40, 0.10F, 0.08F, 0xFFFF65B8, 2);
            }
            case HORIZON -> addHorizonBars(fx);
            case RAINBOW_AURORA -> {
                int[] colors = {0xFFFF4545, 0xFFFFA43A, 0xFFFFFF4A, 0xFF56FF76, 0xFF48E6FF, 0xFF6575FF, 0xFFE86BFF};
                for (int i = 0; i < colors.length; i++) {
                    addAuroraTrailRing(fx, i, colors[i]);
                }
            }
            case FALLING_STARS -> {
                if (color == 0) {
                    int[] rainbow = {0xFFFF5555, 0xFFFFA347, 0xFFFFFF55, 0xFF67FF77,
                            0xFF4FEAFF, 0xFF6680FF, 0xFFE874FF};
                    for (int i = 0; i < rainbow.length; i++) {
                        addFallingStarEmitter(fx, safeScale, rainbow[i],
                                12.0F / rainbow.length, i * 0.025F);
                    }
                } else {
                    addFallingStarEmitter(fx, safeScale, color, 12.0F, 0.0F);
                }
            }
            case STARSSPEED -> addStarsspeedEmitter(fx, safeScale, color);
            case GROUND_WAVE -> {
                float radius = 20.0F * safeScale;
                addExpandingRing(fx, "Photon Ground Wave Bright", 0.2F, radius, 120, 8, 34.0F, 0.055F, color, 0, true);
                addExpandingRing(fx, "Photon Ground Wave Halo", 0.2F, radius, 120, 8, 24.0F, 0.085F, tint(color, 0.55F), 38, true);
                addExpandingRing(fx, "Photon Ground Wave Sparks", 0.2F, radius, 120, 8, 22.0F, 0.035F, 0xFFE9FFFF, 76, true);
            }
            case TRAMPOLINE -> {
                float radius = 14.0F * safeScale;
                int duration = Math.max(2, Math.min(450,
                        (int) Math.ceil(radius / TrampolineWaveEffect.configuredSpeed())));
                addExpandingRing(fx, "Photon Trampoline Wave Core", 0.2F, radius, duration, 6, 44.0F, 0.055F, color, 0, false);
                addExpandingRing(fx, "Photon Trampoline Wave Halo", 0.2F, radius, duration, 6, 28.0F, 0.095F, tint(color, 0.55F), 2, false);
                addExpandingRing(fx, "Photon Trampoline Wave Sparks", 0.2F, radius, duration, 6, 18.0F, 0.035F, 0xFFE9FFFF, 4, false);
            }
            case TERRAIN_SCAN -> {
                float radius = 62.5F * safeScale;
                addExpandingRing(fx, "Photon Terrain Scan Outer", 0.2F, radius, 70, 6, 56.0F, 0.045F, color, 0, false);
                addExpandingRing(fx, "Photon Terrain Scan Glow", 0.2F, radius, 70, 6, 38.0F, 0.075F, tint(color, 0.65F), 1, false);
                addExpandingRing(fx, "Photon Terrain Scan Core", 0.2F, radius, 70, 6, 24.0F, 0.035F, 0xFFFFFFFF, 2, false);
            }
            case VORTEX -> {
                addVortexLayer(fx, "Photon Vortex Outer Cloud", 88.0F, 25.0F, -4.0F,
                        4.0F, 0.14F, 0xFF651016, 0.55F, 42, true);
                addVortexLayer(fx, "Photon Vortex Mid Cloud", 68.0F, 22.0F, 1.5F,
                        4.0F, 0.17F, 0xFFB12413, 0.82F, 36, true);
                addVortexLayer(fx, "Photon Vortex Inner Plasma", 46.0F, 15.0F, 4.0F,
                        3.0F, 0.20F, 0xFFFF5414, 1.05F, 28, true);
                addVortexLayer(fx, "Photon Vortex Hot Core", 18.0F, 8.0F, 0.0F,
                        3.0F, 0.28F, 0xFFFFD49A, 1.20F, 14, false);
            }
            case PORTAL -> {
                // El frente crece durante la misma ventana de apertura del portal.
                float radius = 6.2F * safeScale;
                addExpandingRing(fx, "Photon Portal Outer Energy Ring", 0.2F, radius, 72, 6, 48.0F, 0.055F, 0xFF55DFFF, 0, false);
                addExpandingRing(fx, "Photon Portal Middle Energy Ring", 0.2F, radius * 0.80F, 72, 6, 36.0F, 0.075F, 0xFF9EEFFF, 2, false);
                addExpandingRing(fx, "Photon Portal Inner Energy Ring", 0.2F, radius * 0.62F, 72, 6, 28.0F, 0.040F, 0xFFFFFFFF, 4, false);
                addRing(fx, "Photon Portal Orbiting Shards", 5.5F * safeScale, 0.0F, 3.0F, 54, 0.24F, 0.045F, 0xFFFFFFFF, 0);
            }
            case BLACK_HOLE -> {
                // El disco para agujeros colocados permanece casi horizontal sobre el horizonte.
                addRing(fx, "Photon Accretion Outer", 2.95F * safeScale, 0.0F, 4.0F, 95, 0.08F, 0.16F, 0xFFFFA34A, 0);
                addRing(fx, "Photon Accretion Inner", 2.0F * safeScale, 0.0F, 3.0F, 85, 0.04F, 0.11F, 0xFFFFF1CE, 0);
            }
            case CONFETTI -> addConfettiBurst(fx,
                    new int[]{0xFFFF3D72, 0xFFFFB52E, 0xFFFFFF43, 0xFF45E878,
                            0xFF36D9FF, 0xFF6E68FF, 0xFFE86BFF, 0xFFFFFFFF},
                    "Photon Confetti Cannon");
            case CONFETTI_CYAN -> addConfettiBurst(fx,
                    new int[]{0xFFBDF7FF, 0xFF80E8FF, 0xFF42CCFF, 0xFF20AFFF,
                            0xFFDDFBFF, 0xFF62D5EA, 0xFF9EECFF, 0xFF36BCE8},
                    "Photon Cyan Confetti Cannon");
            case FLAMES -> addFlameBurst(fx);
            case POINT_ZERO -> addPointZeroBurst(fx, 1.0F);
            case MINI_POINT_ZERO -> addPointZeroBurst(fx, (2.5F / 194.0F) / 2.0F);
            case ANOMALY -> addAnomalyColumn(fx);
            case SMOKE_WAVE -> addSmokeWave(fx);
            case BLACK_HOLE_SKY -> {
                // En el cielo, el disco se orienta hacia el observador y coincide con la escala del shader.
                addRing(fx, "Photon Sky Accretion Outer", 4.05F * safeScale, 0.0F, 6.0F, 95, 0.08F, 0.16F, 0xFFFFA34A, 0);
                addRing(fx, "Photon Sky Accretion Mid", 3.70F * safeScale, 0.0F, 4.5F, 88, 0.06F, 0.13F, 0xFFFFB95F, 0);
                addRing(fx, "Photon Sky Accretion Inner", 2.60F * safeScale, 0.0F, 3.0F, 80, 0.04F, 0.11F, 0xFFFFF1CE, 0);
            }
        }

        PhotonInstance instance = new PhotonInstance(fx, level, position, orientationFor(preset));
        instance.start();
        return new Handle(instance);
    }


    /**
     * Descarga cósmica inspirada en la explosión del Punto Cero de Fortnite.
     * Mini Punto Cero limita también la velocidad y el volumen de emisión, no solo
     * los radios de sus ondas, para que ninguna capa escape de su escala reducida.
     */
    private static void addPointZeroBurst(FX fx, float spatialScale) {
        float visualScale = pointZeroVisualScale(spatialScale);

        addPointZeroSphericalWave(fx, "Photon Punto Cero Spherical Shockwave",
                168.0F * spatialScale, 34, 10, 16.0F, 0, 0xFF8DEBFF, visualScale, spatialScale);
        addPointZeroRingWave(fx, "Photon Punto Cero Horizontal Wave",
                192.0F * spatialScale, 38, 9, 22.0F, 0, 0, 0xFF63D9FF, visualScale, spatialScale);
        addPointZeroRingWave(fx, "Photon Punto Cero Vertical Wave A",
                174.0F * spatialScale, 36, 9, 22.0F, 4, 1, 0xFFB4F4FF, visualScale, spatialScale);
        addPointZeroRingWave(fx, "Photon Punto Cero Vertical Wave B",
                182.0F * spatialScale, 37, 9, 22.0F, 8, 2, 0xFF9AAEFF, visualScale, spatialScale);
        addPointZeroTranslucentWave(fx, spatialScale, visualScale);

        if (spatialScale >= 0.99F) {
            addPointZeroDestructionWave(fx);
            addPointZeroDebrisBurst(fx);
        }

        addPointZeroRayLayer(fx, "Photon Punto Cero Azure Rays",
                68.0F * spatialScale, 23.0F, 58, 0, 0xFF48CFFF, 0.090F, 72, spatialScale);
        addPointZeroRayLayer(fx, "Photon Punto Cero Ice Rays",
                78.0F * spatialScale, 13.0F, 54, 2, 0xFFEAFBFF, 0.060F, 74, spatialScale);
        addPointZeroRayLayer(fx, "Photon Punto Cero Indigo Rays",
                60.0F * spatialScale, 14.0F, 64, 5, 0xFF657BFF, 0.055F, 78, spatialScale);
    }

    private static float pointZeroVisualScale(float spatialScale) {
        float relativeScale = spatialScale / (2.5F / 194.0F);
        return Math.max(0.20F, Math.min(1.0F, relativeScale));
    }

    private static float pointZeroMotionScale(float spatialScale) {
        float relativeScale = spatialScale / (2.5F / 194.0F);
        return Math.max(0.05F, Math.min(1.0F, relativeScale));
    }

    /**
     * Cinta energética sólida construida con mallas 3D del renderer Model de Photon.
     * Las capas de color usan ruido y velocidad vertical mínima para ondular como fuego.
     */
    /**
     * Rama de realidad: varios filamentos de Photon nacen bajo el suelo y ascienden
     * por trayectorias curvas. Las esferas suaves, el ruido y las estelas evitan la
     * silueta cúbica del modelo anterior y producen un movimiento parecido al fuego.
     */
    private static void addAnomalyColumn(FX fx) {
        addAnomalyBranchLayer(fx, "Photon Anomaly Cyan Root",
                -0.28F, -1.55F, 0.04F, 0.62F, 4.15F, -0.35F,
                0.22F, 0xFF8CEBFF, 0, 142, 2.6F, 0.055F);
        addAnomalyBranchLayer(fx, "Photon Anomaly Blue Core",
                -0.12F, -1.40F, 0.18F, 0.36F, 3.75F, -0.08F,
                0.17F, 0xFF4CCEFF, 8, 136, 2.2F, 0.045F);
        addAnomalyBranchLayer(fx, "Photon Anomaly Violet Tendril",
                0.02F, -0.95F, -0.16F, -1.05F, 3.05F, 0.82F,
                0.15F, 0xFFB77BFF, 15, 126, 1.7F, 0.075F);
        addAnomalyBranchLayer(fx, "Photon Anomaly Pink Split",
                0.16F, 0.10F, 0.12F, 1.18F, 2.72F, -0.68F,
                0.13F, 0xFFF47BC7, 27, 120, 1.4F, 0.065F);
    }

    private static void addAnomalyBranchLayer(
            FX fx, String name,
            float startX, float startY, float startZ,
            float endX, float endY, float endZ,
            float radius, int color, int delay, int lifetime,
            float emissionRate, float turbulence
    ) {
        int duration = 108;
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        emitter.setDelay(delay);

        ParticleConfig config = emitter.config;
        config.setDuration(duration);
        config.setLooping(true);
        config.setStartLifetime(NumberFunction.constant(lifetime));
        config.setStartSpeed(NumberFunction.constant(0.0F));
        config.setStartSize(new NumberFunction3(0.18F, 0.23F, 0.18F));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(120);
        config.emission.setEmissionRate(NumberFunction.constant(emissionRate));

        Sphere shape = new Sphere();
        shape.setRadius(1.0F);
        shape.setRadiusThickness(0.72F);
        config.shape.setShape(shape);

        // La raíz empieza enterrada. Cada curva avanza a una velocidad distinta,
        // arqueando el recorrido en lugar de formar una columna vertical recta.
        Curve xPath = new Curve(0.0F, duration, startX, endX,
                0.8F, "duration", name + " curved x");
        xPath.setCurves(new ECBCurves(0.0F, 0.0F, 1.0F, 1.0F,
                0.12F, 0.02F, 0.78F, 0.96F));
        Curve yPath = new Curve(0.0F, duration, startY, endY,
                0.8F, "duration", name + " rise from ground");
        yPath.setCurves(new ECBCurves(0.0F, 0.0F, 1.0F, 1.0F,
                0.22F, 0.02F, 0.82F, 0.98F));
        Curve zPath = new Curve(0.0F, duration, startZ, endZ,
                0.8F, "duration", name + " curved z");
        zPath.setCurves(new ECBCurves(0.0F, 0.0F, 1.0F, 1.0F,
                0.08F, 0.12F, 0.92F, 0.88F));
        config.shape.setPosition(new NumberFunction3(xPath, yPath, zPath));
        config.shape.setScale(new NumberFunction3(radius, radius * 1.25F, radius));

        config.renderer.setRenderMode(RendererSetting.Particle.Mode.Billboard);
        config.material.setMaterial(new TextureMaterial(new ResourceLocation(
                "vfxshadersmod", "textures/effects/anomaly_glow.png")));

        // El ruido y la corriente vertical ondulan los filamentos como fuego.
        config.noise.setEnable(true);
        config.noise.setFrequency(0.34F);
        config.noise.setPosition(new NumberFunction3(
                turbulence, turbulence * 1.25F, turbulence));
        config.noise.setRotation(NumberFunction.constant(3.0F));
        config.noise.setSize(NumberFunction.constant(turbulence * 0.62F));
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(new NumberFunction3(0.018F, 0.065F, -0.012F));

        config.trails.setEnable(true);
        config.trails.setRatio(0.76F);
        config.trails.setLifetime(NumberFunction.constant(0.48F));
        config.trails.setInheritParticleColor(true);
        config.trails.setSizeAffectsWidth(false);
        config.trails.config.setTime(16);
        config.trails.config.setMinVertexDistance(0.025F);
        config.trails.config.setWidthOverTrail(NumberFunction.constant(0.065F));
        config.trails.config.setColorOverTrail(NumberFunction.color(color));

        enableParticleFadeOut(config);
        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /**
     * Tsunami de humo: Photon emite una pared circular horizontal, no una columna.
     * La textura translúcida y las tres alturas crean una masa con cresta irregular.
     */
    private static void addSmokeWave(FX fx) {
        // Tres capas ligeras conservan el frente de la ola sin llenar el mundo de humo.
        addSmokeWaveLayer(fx, "Photon Smoke Tsunami Lower Body",
                2.6F, 13.0F, 4.2F, 0xB91D222B, 0.12F, 180, 0.34F);
        addSmokeWaveLayer(fx, "Photon Smoke Tsunami Main Body",
                6.8F, 14.0F, 4.5F, 0xBA2A303B, 0.12F, 180, 0.38F);
        addSmokeWaveLayer(fx, "Photon Smoke Tsunami Crest",
                10.9F, 11.5F, 3.3F, 0xA85B606C, 0.09F, 180, 0.30F);
    }

    private static void addSmokeWaveLayer(
            FX fx, String name, float y, float particleSize, float emissionRate,
            int color, float bandThickness, int duration, float turbulence
    ) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        ParticleConfig config = emitter.config;
        config.setDuration(duration);
        config.setLooping(false);
        config.setStartLifetime(NumberFunction.constant(82));
        config.setStartSpeed(NumberFunction.constant(0.018F));
        config.setStartSize(new NumberFunction3(
                particleSize, particleSize * 1.24F, particleSize));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(260);
        config.emission.setEmissionRate(NumberFunction.constant(emissionRate));

        Circle circle = new Circle();
        circle.setRadius(1.0F);
        circle.setRadiusThickness(bandThickness);
        config.shape.setShape(circle);
        config.shape.setPosition(new NumberFunction3(0.0F, y, 0.0F));

        Curve radiusCurve = new Curve(0.0F, duration, 0.8F, 200.0F,
                0.8F, "duration", "smoke tsunami radius");
        radiusCurve.setCurves(new ECBCurves(0.0F, 0.0F, 1.0F, 1.0F,
                0.10F, 0.10F, 0.90F, 0.90F));
        config.shape.setScale(new NumberFunction3(
                radiusCurve, NumberFunction.constant(1.0F), radiusCurve));

        // Textura de humo con bordes suaves; la turbulencia no aplica gravedad,
        // así que la nube se desplaza con el frente horizontal y no asciende sola.
        config.material.setMaterial(new TextureMaterial(new ResourceLocation(
                "vfxshadersmod", "textures/effects/smoke_cloud.png")));
        config.renderer.setRenderMode(RendererSetting.Particle.Mode.Billboard);
        config.noise.setEnable(true);
        config.noise.setFrequency(0.40F);
        config.noise.setPosition(new NumberFunction3(
                turbulence, turbulence * 0.82F, turbulence));
        config.noise.setRotation(NumberFunction.constant(2.7F));
        config.noise.setSize(NumberFunction.constant(turbulence * 0.55F));

        enableParticleFadeOut(config);
        config.renderer.setBloomEffect(false);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /**
     * Onda de choque de destrucción masiva: un frente de polvo cálido y fragmentos
     * minerales acompaña a las ondas azules sin sustituirlas.
     */
    private static void addPointZeroDestructionWave(FX fx) {
        addPointZeroRingWave(fx, "Photon Punto Cero Destruction Dust Front",
                188.0F, 42, 13, 13.0F, 3, 0, 0xFFB9A18A, 1.0F, 1.0F);
        addPointZeroRingWave(fx, "Photon Punto Cero Ember Shock Front",
                172.0F, 36, 10, 9.0F, 7, 0, 0xFFFFC078, 1.0F, 1.0F);
    }

    /**
     * Tres capas de fragmentos y polvo salen disparadas desde el núcleo.
     * Solo se añade al Punto Cero original; Mini Punto Cero no pasa por aquí.
     */
    private static void addPointZeroDebrisBurst(FX fx) {
        int[] colors = {0xFF6B7782, 0xFF9B8E82, 0xFFC1B8AC, 0xFFFFC078};
        float[] speeds = {22.0F, 28.0F, 18.0F, 24.0F};
        for (int i = 0; i < colors.length; i++) {
            ParticleEmitter emitter = new ParticleEmitter();
            emitter.setName("Photon Punto Cero Destruction Debris " + (i + 1));
            emitter.setDelay(2 + i * 3);
            ParticleConfig config = emitter.config;
            config.setDuration(24 + i * 3);
            config.setLooping(false);
            config.setStartLifetime(NumberFunction.constant(42 + i * 5));
            config.setStartSpeed(NumberFunction.constant(speeds[i]));
            config.setStartSize(new NumberFunction3(0.10F + i * 0.025F,
                    0.16F + i * 0.025F, 0.10F + i * 0.025F));
            config.setStartColor(NumberFunction.color(colors[i]));
            config.setMaxParticles(220);
            config.emission.setEmissionRate(NumberFunction.constant(5.0F + i * 1.5F));

            Sphere sphere = new Sphere();
            sphere.setRadius(1.0F);
            sphere.setRadiusThickness(0.92F);
            config.shape.setShape(sphere);
            config.shape.setPosition(new NumberFunction3(0.0F, 0.0F, 0.0F));
            config.shape.setScale(new NumberFunction3(0.8F, 0.65F, 0.8F));

            config.physics.setEnable(true);
            config.physics.setHasCollision(false);
            config.physics.setGravity(NumberFunction.constant(0.48F + i * 0.08F));
            config.physics.setFriction(NumberFunction.constant(0.986F));

            config.noise.setEnable(true);
            config.noise.setFrequency(0.32F);
            config.noise.setPosition(new NumberFunction3(0.08F, 0.06F, 0.08F));
            config.noise.setRotation(NumberFunction.constant(2.6F));
            config.noise.setSize(NumberFunction.constant(0.035F));

            config.trails.setEnable(i == 3);
            config.trails.setRatio(0.72F);
            config.trails.setLifetime(NumberFunction.constant(0.28F));
            config.trails.setInheritParticleColor(true);
            config.trails.setSizeAffectsWidth(false);
            config.trails.config.setTime(12);
            config.trails.config.setMinVertexDistance(0.04F);
            config.trails.config.setWidthOverTrail(NumberFunction.constant(0.045F));
            config.trails.config.setColorOverTrail(NumberFunction.color(colors[i]));
            config.renderer.setBloomEffect(true);
            config.renderer.setBloomColor(colors[i]);
            fx.getMainFX().objects().add(emitter);
        }
    }

    /**
     * Onda circular de baja opacidad que crece junto con la descarga principal.
     * El alpha inicial es tenue y el gradiente de Photon la desvanece gradualmente.
     */
    private static void addPointZeroTranslucentWave(FX fx, float spatialScale, float visualScale) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName("Photon Punto Cero 3D Translucent Cyan Sphere");
        emitter.setDelay(1);
        ParticleConfig config = emitter.config;

        // La envolvente es una esfera hueca: conserva únicamente una capa muy fina
        // en la superficie y expande el radio por igual en X, Y y Z.
        config.setDuration(44);
        config.setLooping(false);
        config.setStartLifetime(NumberFunction.constant(12));
        config.setStartSpeed(NumberFunction.constant(0.0F));
        config.setStartSize(new NumberFunction3(0.42F * visualScale, 0.42F * visualScale, 0.42F * visualScale));
        config.setStartColor(NumberFunction.color(0x557CEBFF));
        config.setMaxParticles(Math.max(48, Math.round(1800.0F * visualScale)));
        config.emission.setEmissionRate(NumberFunction.constant(125.0F * visualScale));

        Sphere sphere = new Sphere();
        sphere.setRadius(1.0F);
        sphere.setRadiusThickness(0.045F);
        config.shape.setShape(sphere);
        config.shape.setPosition(new NumberFunction3(0.0F, 0.0F, 0.0F));

        Curve radiusCurve = new Curve(0.0F, 44.0F, 0.8F * spatialScale, 194.0F * spatialScale,
                0.8F, "duration", "translucent 3D shockwave radius");
        radiusCurve.setCurves(new ECBCurves(0.0F, 0.0F, 1.0F, 1.0F,
                0.10F, 0.10F, 0.90F, 0.90F));
        config.shape.setScale(new NumberFunction3(radiusCurve, radiusCurve, radiusCurve));

        // Una turbulencia mínima evita que la superficie parezca una esfera rígida.
        config.noise.setEnable(true);
        config.noise.setFrequency(0.18F);
        config.noise.setPosition(new NumberFunction3(0.012F * visualScale, 0.012F * visualScale, 0.012F * visualScale));
        config.noise.setRotation(NumberFunction.constant(0.8F));
        config.noise.setSize(NumberFunction.constant(0.018F * visualScale));

        enableParticleFadeOut(config);
        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(0xFF7CEBFF);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /**
     * Aplica un desvanecimiento por partícula durante su último tercio de vida.
     * Photon calcula la opacidad gradualmente; las estelas heredan este alfa y
     * también se atenúan antes de que el runtime se limpie.
     */
    private static void enableParticleFadeOut(ParticleConfig config) {
        Gradient fade = new Gradient();
        fade.getGradientColor().deserializeNBT(new GradientColor(
                0xFFFFFFFF, 0xFFFFFFFF, 0xD0FFFFFF, 0x00FFFFFF
        ).serializeNBT());
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(fade);
    }

    /**
     * Envolvente esférica: el tamaño de la Sphere aumenta mediante una curva de Photon.
     * Las partículas tienen poca vida para que el frente se lea como una onda móvil.
     */
    private static void addPointZeroSphericalWave(
            FX fx, String name, float endRadius, int duration, int particleLifetime,
            float rate, int delay, int color, float visualScale, float spatialScale
    ) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        emitter.setDelay(delay);
        ParticleConfig config = emitter.config;
        config.setDuration(duration);
        config.setLooping(false);
        config.setStartLifetime(NumberFunction.constant(particleLifetime));
        config.setStartSpeed(NumberFunction.constant(0.0F));
        config.setStartSize(new NumberFunction3(0.095F * visualScale, 0.095F * visualScale, 0.095F * visualScale));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(Math.max(24, Math.round(260.0F * visualScale)));
        config.emission.setEmissionRate(NumberFunction.constant(rate * visualScale));

        Sphere sphere = new Sphere();
        sphere.setRadius(1.0F);
        sphere.setRadiusThickness(0.965F);
        config.shape.setShape(sphere);
        config.shape.setPosition(new NumberFunction3(0.0F, 0.0F, 0.0F));

        Curve radiusCurve = new Curve(0.0F, duration, 1.2F * spatialScale, endRadius,
                1.2F, "duration", "shockwave radius");
        radiusCurve.setCurves(new ECBCurves(0.0F, 0.0F, 1.0F, 1.0F,
                0.12F, 0.12F, 0.88F, 0.88F));
        config.shape.setScale(new NumberFunction3(radiusCurve, radiusCurve, radiusCurve));

        config.trails.setEnable(true);
        config.trails.setRatio(0.90F);
        config.trails.setLifetime(NumberFunction.constant(0.60F));
        config.trails.setInheritParticleColor(true);
        config.trails.setSizeAffectsWidth(false);
        config.trails.config.setTime(Math.max(1, Math.round(16.0F * visualScale)));
        config.trails.config.setMinVertexDistance(Math.max(0.008F, 0.035F * visualScale));
        config.trails.config.setWidthOverTrail(NumberFunction.constant(0.085F * visualScale));
        config.trails.config.setColorOverTrail(NumberFunction.color(color));

        enableParticleFadeOut(config);
        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /**
     * Onda circular expandible en un plano configurable. Photon anima el radio y
     * mantiene el movimiento orbital, dejando arcos luminosos en el frente.
     * plane 0 = XZ, 1 = XY, 2 = YZ.
     */
    private static void addPointZeroRingWave(
            FX fx, String name, float endRadius, int duration, int particleLifetime,
            float rate, int delay, int plane, int color, float visualScale, float spatialScale
    ) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        emitter.setDelay(delay);
        ParticleConfig config = emitter.config;
        config.setDuration(duration);
        config.setLooping(false);
        config.setStartLifetime(NumberFunction.constant(particleLifetime));
        config.setStartSpeed(NumberFunction.constant(0.0F));
        config.setStartSize(new NumberFunction3(0.105F * visualScale, 0.105F * visualScale, 0.105F * visualScale));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(Math.max(24, Math.round(280.0F * visualScale)));
        config.emission.setEmissionRate(NumberFunction.constant(rate * visualScale));

        Circle circle = new Circle();
        circle.setRadius(1.0F);
        circle.setRadiusThickness(0.035F);
        config.shape.setShape(circle);
        config.shape.setPosition(new NumberFunction3(0.0F, 0.0F, 0.0F));
        config.shape.setRotation(new NumberFunction3(
                plane == 1 ? 90.0F : 0.0F,
                0.0F,
                plane == 2 ? 90.0F : 0.0F));

        Curve radiusCurve = new Curve(0.0F, duration, 0.8F * spatialScale, endRadius,
                0.8F, "duration", "radial wave radius");
        radiusCurve.setCurves(new ECBCurves(0.0F, 0.0F, 1.0F, 1.0F,
                0.10F, 0.10F, 0.90F, 0.90F));
        config.shape.setScale(new NumberFunction3(radiusCurve, NumberFunction.constant(1.0F), radiusCurve));

        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setOrbitalMode(
                com.lowdragmc.photon.client.gameobject.emitter.data.VelocityOverLifetimeSetting.OrbitalMode.AngularVelocity);
        config.velocityOverLifetime.setOrbital(switch (plane) {
            case 1 -> new NumberFunction3(0.13F, 0.0F, 0.0F);
            case 2 -> new NumberFunction3(0.0F, 0.0F, 0.13F);
            default -> new NumberFunction3(0.0F, 0.13F, 0.0F);
        });

        config.trails.setEnable(true);
        config.trails.setRatio(0.94F);
        config.trails.setLifetime(NumberFunction.constant(0.72F));
        config.trails.setInheritParticleColor(true);
        config.trails.setSizeAffectsWidth(false);
        config.trails.config.setTime(Math.max(1, Math.round(20.0F * visualScale)));
        config.trails.config.setMinVertexDistance(Math.max(0.008F, 0.035F * visualScale));
        config.trails.config.setWidthOverTrail(NumberFunction.constant(0.095F * visualScale));
        config.trails.config.setColorOverTrail(NumberFunction.color(color));

        config.noise.setEnable(true);
        config.noise.setFrequency(0.28F);
        config.noise.setPosition(new NumberFunction3(0.025F, 0.025F, 0.025F));
        config.noise.setRotation(NumberFunction.constant(1.4F));
        config.noise.setSize(NumberFunction.constant(0.012F));

        enableParticleFadeOut(config);
        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /**
     * Ráfaga radial de Photon. La forma Sphere orienta las partículas hacia fuera;
     * sus estelas largas se leen como rayos de energía que salen del núcleo.
     */
    private static void addPointZeroRayLayer(
            FX fx, String name, float speed, float rate, int lifetime,
            int delay, int color, float trailWidth, int trailTime, float spatialScale
    ) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        emitter.setDelay(delay);
        ParticleConfig config = emitter.config;
        config.setDuration(15);
        config.setLooping(false);
        config.setStartLifetime(NumberFunction.constant(Math.max(1.0F, lifetime * spatialScale)));
        float visualScale = pointZeroVisualScale(spatialScale);
        float motionScale = pointZeroMotionScale(spatialScale);
        config.setStartSpeed(NumberFunction.constant(speed * motionScale));
        config.setStartSize(new NumberFunction3(0.060F * visualScale, 0.060F * visualScale, 0.060F * visualScale));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(Math.max(32, Math.round(360.0F * visualScale)));
        config.emission.setEmissionRate(NumberFunction.constant(rate * visualScale));

        Sphere sphere = new Sphere();
        sphere.setRadius(1.0F);
        sphere.setRadiusThickness(0.985F);
        config.shape.setShape(sphere);
        config.shape.setPosition(new NumberFunction3(0.0F, 0.0F, 0.0F));
        config.shape.setScale(new NumberFunction3(1.35F * motionScale, 1.35F * motionScale, 1.35F * motionScale));

        config.noise.setEnable(true);
        config.noise.setFrequency(0.42F);
        config.noise.setPosition(new NumberFunction3(0.055F * visualScale, 0.055F * visualScale, 0.055F * visualScale));
        config.noise.setRotation(NumberFunction.constant(3.0F));
        config.noise.setSize(NumberFunction.constant(0.024F * visualScale));

        config.trails.setEnable(true);
        config.trails.setRatio(0.99F);
        config.trails.setLifetime(NumberFunction.constant(Math.max(0.02F, 1.55F * spatialScale)));
        config.trails.setInheritParticleColor(true);
        config.trails.setSizeAffectsWidth(false);
        config.trails.config.setTime(Math.max(1, Math.round(trailTime * spatialScale)));
        config.trails.config.setMinVertexDistance(Math.max(0.006F, 0.025F * visualScale));
        config.trails.config.setWidthOverTrail(NumberFunction.constant(trailWidth * visualScale));
        config.trails.config.setColorOverTrail(NumberFunction.color(color));

        enableParticleFadeOut(config);
        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /**
     * Cañón de confeti: la forma Cone orienta la velocidad inicial hacia arriba.
     * Photon aplica gravedad por partícula, de modo que los papeles suben, pierden
     * impulso y vuelven a caer en vez de quedarse flotando en un abanico horizontal.
     */
    private static void addConfettiBurst(FX fx, int[] colors, String emitterName) {
        for (int i = 0; i < colors.length; i++) {
            ParticleEmitter emitter = new ParticleEmitter();
            emitter.setName(emitterName + " " + (i + 1));
            emitter.setDelay(i % 4);
            ParticleConfig config = emitter.config;
            config.setDuration(22);
            config.setLooping(false);
            config.setStartLifetime(NumberFunction.constant(90));
            config.setStartSpeed(NumberFunction.constant(15.0F + (i % 4) * 2.0F));
            config.setStartSize(new NumberFunction3(0.16F, 0.11F, 0.045F));
            config.setStartColor(NumberFunction.color(colors[i]));
            config.setMaxParticles(320);
            config.emission.setEmissionRate(NumberFunction.constant(1.45F));

            Cone cone = new Cone();
            cone.setAngle(24.0F);
            cone.setRadius(0.42F);
            cone.setRadiusThickness(1.0F);
            config.shape.setShape(cone);
            config.shape.setPosition(new NumberFunction3(0.0F, 0.08F, 0.0F));
            config.shape.setScale(new NumberFunction3(0.28F, 0.045F, 0.28F));

            // La física real de Photon transforma el impulso hacia arriba en un arco
            // balístico; el leve rebote de los primeros contactos evita una caída rígida.
            config.physics.setEnable(true);
            config.physics.setHasCollision(true);
            config.physics.setRemovedWhenCollided(false);
            config.physics.setGravity(NumberFunction.constant(0.82F));
            config.physics.setFriction(NumberFunction.constant(0.992F));
            config.physics.setBounceChance(NumberFunction.constant(0.18F));
            config.physics.setBounceRate(NumberFunction.constant(0.14F));
            config.physics.setBounceSpreadRate(NumberFunction.constant(0.06F));

            config.noise.setEnable(true);
            config.noise.setFrequency(0.30F);
            config.noise.setPosition(new NumberFunction3(0.075F, 0.035F, 0.075F));
            config.noise.setRotation(NumberFunction.constant(3.2F));
            config.noise.setSize(NumberFunction.constant(0.018F));
            config.renderer.setBloomEffect(true);
            config.renderer.setBloomColor(colors[i]);
            fx.getMainFX().objects().add(emitter);
        }
    }

    /**
     * Cañón pirotécnico de escenario. El cono estrecho lanza las chispas en una
     * columna vertical; las estelas y el brillo cálido mantienen el efecto visible
     * durante varios segundos sin colocar fuego real en el mundo.
     */
    private static void addFlameBurst(FX fx) {
        int[] colors = {0xFFFF3508, 0xFFFF6810, 0xFFFFA91F, 0xFFFFE17A, 0xFFFFF4C5};
        float[] sizes = {0.14F, 0.125F, 0.105F, 0.085F, 0.065F};
        float[] speeds = {14.0F, 15.0F, 16.5F, 17.5F, 18.0F};

        for (int i = 0; i < colors.length; i++) {
            ParticleEmitter emitter = new ParticleEmitter();
            emitter.setName("Photon Stage Flame Cannon " + (i + 1));
            emitter.setDelay(i);
            ParticleConfig config = emitter.config;
            config.setDuration(26);
            config.setLooping(false);
            config.setStartLifetime(NumberFunction.constant(52 + i * 2));
            config.setStartSpeed(NumberFunction.constant(speeds[i]));
            config.setStartSize(new NumberFunction3(sizes[i], sizes[i] * 1.5F, sizes[i]));
            config.setStartColor(NumberFunction.color(colors[i]));
            config.setMaxParticles(420);
            config.emission.setEmissionRate(NumberFunction.constant(7.5F));

            Cone cone = new Cone();
            cone.setAngle(13.0F + i * 1.7F);
            cone.setRadius(0.34F);
            cone.setRadiusThickness(1.0F);
            config.shape.setShape(cone);
            config.shape.setPosition(new NumberFunction3(0.0F, 0.12F, 0.0F));
            config.shape.setScale(new NumberFunction3(0.20F, 0.035F, 0.20F));

            config.physics.setEnable(true);
            config.physics.setHasCollision(false);
            config.physics.setGravity(NumberFunction.constant(0.62F));
            config.physics.setFriction(NumberFunction.constant(0.985F));

            config.noise.setEnable(true);
            config.noise.setFrequency(0.43F);
            config.noise.setPosition(new NumberFunction3(0.065F, 0.075F, 0.065F));
            config.noise.setRotation(NumberFunction.constant(2.8F));
            config.noise.setSize(NumberFunction.constant(0.024F));

            config.trails.setEnable(true);
            config.trails.setRatio(0.92F);
            config.trails.setLifetime(NumberFunction.constant(0.36F));
            config.trails.setInheritParticleColor(true);
            config.trails.setSizeAffectsWidth(false);
            config.trails.config.setTime(13);
            config.trails.config.setMinVertexDistance(0.028F);
            config.trails.config.setWidthOverTrail(NumberFunction.constant(0.05F + i * 0.006F));
            config.trails.config.setColorOverTrail(NumberFunction.color(colors[i]));

            config.renderer.setBloomEffect(true);
            config.renderer.setBloomColor(colors[i]);
            fx.getMainFX().objects().add(emitter);
        }
    }

    /**
     * Los emisores se crean en el plano XZ (normal Y); rota cada efecto compuesto
     * para que el disco Photon coincida con el plano de su geometría principal.
     */
    private static Quaternionf orientationFor(Preset preset) {
        Vec3 normal = switch (preset) {
            case VORTEX -> CloudVortexEffect.centerOffset().normalize();
            case PORTAL -> SkyPortalEffect.portalNormal();
            case BLACK_HOLE -> BlackHoleVfxRenderer.diskNormal();
            case BLACK_HOLE_SKY -> BlackHoleSkyEffect.diskNormal();
            default -> new Vec3(0.0D, 1.0D, 0.0D);
        };
        Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f target = new Vector3f((float) normal.x, (float) normal.y, (float) normal.z).normalize();
        return new Quaternionf().rotationTo(up, target);
    }

    private static void addRing(FX fx, String name, float radius, float y, float rate,
                                int lifetime, float speed, float size, int color) {
        addRing(fx, name, radius, y, rate, lifetime, speed, size, color, 0);
    }

    /**
     * Crea un anillo con una orientación 3D y movimiento orbital calculado por Photon.
     * plane 0 = XZ, 1 = XY, 2 = YZ.
     */
    private static void addRing(FX fx, String name, float radius, float y, float rate,
                                int lifetime, float speed, float size, int color, int plane) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        ParticleConfig config = emitter.config;
        config.setDuration(120);
        config.setLooping(true);
        config.setStartLifetime(NumberFunction.constant(lifetime));
        config.setStartSpeed(NumberFunction.constant(speed));
        config.setStartSize(new NumberFunction3(size, size, size));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(1200);
        config.emission.setEmissionRate(NumberFunction.constant(rate));

        Circle circle = new Circle();
        circle.setRadius(1.0F);
        circle.setRadiusThickness(0.88F);
        config.shape.setShape(circle);
        config.shape.setPosition(new NumberFunction3(0.0F, y, 0.0F));
        config.shape.setRotation(new NumberFunction3(
                plane == 1 ? 90.0F : 0.0F, 0.0F, plane == 2 ? 90.0F : 0.0F));
        config.shape.setScale(new NumberFunction3(radius, 1.0F, radius));
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setOrbitalMode(
                com.lowdragmc.photon.client.gameobject.emitter.data.VelocityOverLifetimeSetting.OrbitalMode.AngularVelocity);
        config.velocityOverLifetime.setOrbital(switch (plane) {
            case 1 -> new NumberFunction3(0.0F, 0.0F, 0.14F);
            case 2 -> new NumberFunction3(0.14F, 0.0F, 0.0F);
            default -> new NumberFunction3(0.0F, 0.14F, 0.0F);
        });
        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        config.trails.setEnable(true);
        config.trails.setRatio(0.58F);
        config.trails.setLifetime(NumberFunction.constant(0.34F));
        config.trails.setInheritParticleColor(true);
        config.trails.setSizeAffectsWidth(false);
        config.trails.config.setTime(16);
        config.trails.config.setMinVertexDistance(0.055F);
        config.trails.config.setWidthOverTrail(NumberFunction.constant(Math.max(0.025F, size * 0.55F)));
        config.trails.config.setColorOverTrail(NumberFunction.color(color));
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /**
     * Capa de un vórtice volumétrico basada en partículas esféricas de Photon,
     * con ruido, rotación orbital y estelas que se curvan alrededor del núcleo.
     */
    private static void addVortexLayer(
            FX fx, String name, float radius, float height, float y,
            float rate, float size, int color, float orbitalSpeed, int trailTime, boolean withTrails
    ) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        emitter.setDelay((int) (radius / 10.0F) % 7);
        ParticleConfig config = emitter.config;
        config.setDuration(120);
        config.setLooping(true);
        config.setStartLifetime(NumberFunction.constant(76));
        config.setStartSpeed(NumberFunction.constant(0.0F));
        config.setStartSize(new NumberFunction3(size, size, size));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(900);
        config.emission.setEmissionRate(NumberFunction.constant(rate));

        Sphere sphere = new Sphere();
        sphere.setRadius(1.0F);
        sphere.setRadiusThickness(0.34F);
        config.shape.setShape(sphere);
        config.shape.setPosition(new NumberFunction3(0.0F, y, 0.0F));
        config.shape.setScale(new NumberFunction3(radius, height, radius));

        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setOrbitalMode(
                com.lowdragmc.photon.client.gameobject.emitter.data.VelocityOverLifetimeSetting.OrbitalMode.AngularVelocity);
        config.velocityOverLifetime.setOrbital(new NumberFunction3(0.0F, orbitalSpeed, 0.0F));

        config.noise.setEnable(true);
        config.noise.setFrequency(0.22F);
        config.noise.setPosition(new NumberFunction3(0.22F, 0.16F, 0.22F));
        config.noise.setRotation(NumberFunction.constant(4.0F));
        config.noise.setSize(NumberFunction.constant(0.06F));

        if (withTrails) {
            config.trails.setEnable(true);
            config.trails.setRatio(0.82F);
            config.trails.setLifetime(NumberFunction.constant(0.48F));
            config.trails.setInheritParticleColor(true);
            config.trails.setSizeAffectsWidth(false);
            config.trails.config.setTime(trailTime);
            config.trails.config.setMinVertexDistance(0.07F);
            config.trails.config.setWidthOverTrail(NumberFunction.constant(Math.max(0.07F, size * 0.9F)));
            config.trails.config.setColorOverTrail(NumberFunction.color(color));
        }

        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /**
     * Una banda de la aurora es un emisor circular nativo de Photon con partículas
     * orbitando y estelas largas. Las bandas se apilan en altura y usan una paleta espectral.
     */
    private static void addAuroraTrailRing(FX fx, int layer, int color) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName("Photon Aurora Trail Band " + (layer + 1));
        emitter.setDelay(layer * 4);
        ParticleConfig config = emitter.config;
        config.setDuration(100);
        config.setLooping(true);
        config.setStartLifetime(NumberFunction.constant(70));
        config.setStartSpeed(NumberFunction.constant(0.0F));
        config.setStartSize(new NumberFunction3(0.055F, 0.055F, 0.055F));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(180);
        config.emission.setEmissionRate(NumberFunction.constant(2.0F));

        Circle circle = new Circle();
        circle.setRadius(1.0F);
        circle.setRadiusThickness(0.025F);
        config.shape.setShape(circle);
        config.shape.setPosition(new NumberFunction3(0.0F, 9.0F + layer * 3.2F, 0.0F));
        float radius = 74.0F + layer * 1.65F;
        config.shape.setScale(new NumberFunction3(radius, 1.0F, radius));

        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setOrbitalMode(
                com.lowdragmc.photon.client.gameobject.emitter.data.VelocityOverLifetimeSetting.OrbitalMode.AngularVelocity);
        config.velocityOverLifetime.setOrbital(
                new NumberFunction3(0.0F, 0.72F + layer * 0.035F, 0.0F));

        config.trails.setEnable(true);
        config.trails.setRatio(0.95F);
        config.trails.setLifetime(NumberFunction.constant(0.42F));
        config.trails.setInheritParticleColor(true);
        config.trails.setSizeAffectsWidth(false);
        config.trails.config.setTime(44);
        config.trails.config.setMinVertexDistance(0.04F);
        config.trails.config.setWidthOverTrail(NumberFunction.constant(0.075F));
        config.trails.config.setColorOverTrail(NumberFunction.color(color));

        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /**
     * Ecualizador circular compuesto por emisores Box de Photon. Cada columna tiene
     * un color fijo por ángulo y una curva de altura con fase desfasada respecto a las demás.
     */
    private static void addHorizonBars(FX fx) {
        final int barCount = 96;
        final int duration = 100;
        final float radius = 42.0F;
        final int[] palette = {
                0xFFFF5555, 0xFFFF973D, 0xFFFFFF55, 0xFF65FF72,
                0xFF4FEAFF, 0xFF6680FF, 0xFFE874FF
        };

        for (int i = 0; i < barCount; i++) {
            double angle = Math.PI * 2.0D * i / barCount;
            float x = (float) (Math.cos(angle) * radius);
            float z = (float) (Math.sin(angle) * radius);
            int color = palette[i * palette.length / barCount];

            ParticleEmitter emitter = new ParticleEmitter();
            emitter.setName("Photon Horizon Bar " + (i + 1));
            emitter.setDelay(i * duration / barCount);
            ParticleConfig config = emitter.config;
            config.setDuration(duration);
            config.setLooping(true);
            config.setStartLifetime(NumberFunction.constant(5));
            config.setStartSpeed(NumberFunction.constant(0.0F));
            config.setStartSize(new NumberFunction3(0.22F, 0.22F, 0.22F));
            config.setStartColor(NumberFunction.color(color));
            config.setMaxParticles(24);
            config.emission.setEmissionRate(NumberFunction.constant(3.0F));

            Box box = new Box();
            box.setEmitFrom(Box.Type.Volume);
            config.shape.setShape(box);

            Curve heightCurve = new Curve(0.0F, duration, 0.75F, 7.25F,
                    2.5F, "duration", "bar height");
            heightCurve.setCurves(horizonPulseCurve());
            Curve centerCurve = new Curve(0.0F, duration, -0.625F, 2.625F,
                    0.625F, "duration", "bar center");
            centerCurve.setCurves(horizonPulseCurve());

            config.shape.setPosition(new NumberFunction3(
                    NumberFunction.constant(x), centerCurve, NumberFunction.constant(z)));
            config.shape.setScale(new NumberFunction3(
                    NumberFunction.constant(1.05F), heightCurve, NumberFunction.constant(0.68F)));
            config.renderer.setBloomEffect(true);
            config.renderer.setBloomColor(color);
            config.physics.setEnable(false);
            fx.getMainFX().objects().add(emitter);
        }
    }

    private static ECBCurves horizonPulseCurve() {
        return new ECBCurves(
                0.0F, 0.18F, 0.25F, 0.98F, 0.06F, 0.18F, 0.18F, 0.98F,
                0.25F, 0.98F, 0.50F, 0.34F, 0.32F, 0.98F, 0.43F, 0.34F,
                0.50F, 0.34F, 0.75F, 0.88F, 0.57F, 0.34F, 0.68F, 0.88F,
                0.75F, 0.88F, 1.0F, 0.18F, 0.82F, 0.88F, 0.94F, 0.18F
        );
    }

    /**
     * Anillo de partículas impulsado por la curva temporal de escala de Photon.
     * El radio crece en la propia ShapeSetting: no se anima una malla dibujada por el mod.
     */
    private static void addExpandingRing(
            FX fx, String name, float startRadius, float endRadius,
            int duration, int particleLifetime, float rate, float size, int color,
            int emitterDelay, boolean looping
    ) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        emitter.setDelay(emitterDelay);
        ParticleConfig config = emitter.config;
        config.setDuration(duration);
        config.setLooping(looping);
        config.setStartLifetime(NumberFunction.constant(particleLifetime));
        config.setStartSpeed(NumberFunction.constant(0.0F));
        config.setStartSize(new NumberFunction3(size, size, size));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(1800);
        config.emission.setEmissionRate(NumberFunction.constant(rate));

        Circle circle = new Circle();
        circle.setRadius(1.0F);
        // Photon interpreta thickness como el grosor relativo de la banda exterior.
        // Un valor pequeño deja un anillo fino y evita rellenar el disco interior.
        circle.setRadiusThickness(0.035F);
        config.shape.setShape(circle);
        config.shape.setPosition(new NumberFunction3(0.0F, 0.14F, 0.0F));

        Curve radiusCurve = new Curve(0.0F, duration, startRadius, endRadius,
                startRadius, "duration", "radius");
        // ECBCurves recibe primero los extremos y después los dos puntos de control.
        radiusCurve.setCurves(new ECBCurves(0.0F, 0.0F, 1.0F, 1.0F,
                0.1F, 0.1F, 0.9F, 0.9F));
        config.shape.setScale(new NumberFunction3(radiusCurve,
                NumberFunction.constant(1.0F), radiusCurve));

        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    /** Emisor nativo de Photon para estrellas descendentes con estelas persistentes. */
    private static void addFallingStarEmitter(FX fx, float scale, int color, float rate, float layerOffset) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName("Photon Falling Stars and Trails");
        ParticleConfig config = emitter.config;
        config.setDuration(120);
        config.setLooping(true);
        config.setStartLifetime(NumberFunction.constant(32));
        config.setStartSpeed(NumberFunction.constant(0.12F));
        config.setStartSize(new NumberFunction3(0.075F, 0.075F, 0.075F));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(360);
        config.emission.setEmissionRate(NumberFunction.constant(rate));

        Circle circle = new Circle();
        circle.setRadius(1.0F);
        circle.setRadiusThickness(1.0F);
        config.shape.setShape(circle);
        config.shape.setPosition(new NumberFunction3(layerOffset, 20.0F + layerOffset, -layerOffset));
        config.shape.setScale(new NumberFunction3(22.0F * scale, 1.0F, 22.0F * scale));

        // La velocidad vertical y la estela se simulan dentro del sistema de partículas de Photon.
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(new NumberFunction3(0.0F, -10.0F, 0.0F));

        config.trails.setEnable(true);
        config.trails.setRatio(0.94F);
        config.trails.setInheritParticleColor(true);
        config.trails.setSizeAffectsWidth(false);
        config.trails.config.setTime(14);
        config.trails.config.setMinVertexDistance(0.03F);
        config.trails.config.setWidthOverTrail(NumberFunction.constant(0.12F));
        config.trails.config.setColorOverTrail(NumberFunction.color(color));

        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        // Photon detecta la colisión con el terreno y retira la estrella al tocarlo.
        // Su estela se desvanece después, sin una comprobación de suelo del renderer propio.
        config.physics.setEnable(true);
        config.physics.setHasCollision(true);
        config.physics.setRemovedWhenCollided(true);
        fx.getMainFX().objects().add(emitter);
    }

    /** Campo de velocidad estelar creado por Photon; las partículas salen del volumen esférico y dejan estelas. */
    private static void addStarsspeedEmitter(FX fx, float scale, int color) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName("Photon Starsspeed Warp Field");
        ParticleConfig config = emitter.config;
        config.setDuration(120);
        config.setLooping(true);
        config.setStartLifetime(NumberFunction.constant(84));
        config.setStartSpeed(NumberFunction.constant(4.0F));
        config.setStartSize(new NumberFunction3(0.045F, 0.045F, 0.045F));
        config.setStartColor(NumberFunction.color(color));
        config.setMaxParticles(1000);
        config.emission.setEmissionRate(NumberFunction.constant(9.0F));

        Sphere sphere = new Sphere();
        sphere.setRadius(1.0F);
        sphere.setRadiusThickness(0.96F);
        config.shape.setShape(sphere);
        config.shape.setPosition(new NumberFunction3(0.0F, 10.0F, 0.0F));
        config.shape.setScale(new NumberFunction3(58.0F * scale, 42.0F * scale, 58.0F * scale));

        config.trails.setEnable(true);
        config.trails.setRatio(0.98F);
        config.trails.setInheritParticleColor(true);
        config.trails.setSizeAffectsWidth(false);
        config.trails.config.setTime(12);
        config.trails.config.setMinVertexDistance(0.025F);
        config.trails.config.setWidthOverTrail(NumberFunction.constant(0.075F));
        config.trails.config.setColorOverTrail(NumberFunction.color(color));

        config.renderer.setBloomEffect(true);
        config.renderer.setBloomColor(color);
        config.physics.setEnable(false);
        fx.getMainFX().objects().add(emitter);
    }

    private static int tint(int color, float factor) {
        int red = Math.min(255, Math.round(((color >> 16) & 255) * factor));
        int green = Math.min(255, Math.round(((color >> 8) & 255) * factor));
        int blue = Math.min(255, Math.round((color & 255) * factor));
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
    }

    public static final class Handle implements AutoCloseable {
        private final PhotonInstance instance;

        private Handle(PhotonInstance instance) {
            this.instance = instance;
        }

        private Handle() {
            this.instance = null;
        }

        private static Handle empty() {
            return new Handle();
        }

        public void moveTo(Vec3 position) {
            if (instance != null) {
                instance.moveTo(position);
            }
        }

        public boolean isRunning() {
            return instance != null && instance.isRunning();
        }

        /** Detiene nuevas emisiones y deja que las partículas existentes terminen su fade. */
        public void finish() {
            if (instance != null) {
                instance.finish();
            }
        }

        @Override
        public void close() {
            if (instance != null) {
                instance.stopNow();
            }
        }
    }

    private static final class PhotonInstance extends FXEffect {
        private Vec3 position;
        private final Quaternionf rotation;

        private PhotonInstance(FX fx, Level level, Vec3 position, Quaternionf rotation) {
            super(fx, level);
            this.position = position;
            this.rotation = new Quaternionf(rotation);
        }

        @Override
        public void start() {
            runtime = fx.createRuntime();
            LIVE_INSTANCES.add(this);
            try {
                runtime.getRoot().updatePos(toVector(position));
                runtime.getRoot().updateRotation(new Quaternionf(rotation));
                runtime.getRoot().updateScale(new Vector3f(1.0F, 1.0F, 1.0F));
                runtime.emmit(this);
            } catch (RuntimeException exception) {
                stopNow();
                throw exception;
            }
        }

        private void moveTo(Vec3 position) {
            this.position = position;
            if (runtime != null) {
                runtime.getRoot().updatePos(toVector(position));
            }
        }

        private void finish() {
            if (runtime != null) {
                runtime.destroy(false);
            }
        }

        private void stopNow() {
            var current = runtime;
            runtime = null;
            if (current != null) {
                try {
                    current.destroy(true);
                } finally {
                    LIVE_INSTANCES.remove(this);
                }
            } else {
                LIVE_INSTANCES.remove(this);
            }
        }

        private boolean isRunning() {
            return runtime != null && runtime.isAlive();
        }

        private static Vector3f toVector(Vec3 position) {
            return new Vector3f((float) position.x, (float) position.y, (float) position.z);
        }
    }
}
