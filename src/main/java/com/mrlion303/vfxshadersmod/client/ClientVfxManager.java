package com.mrlion303.vfxshadersmod.client;

import com.mojang.logging.LogUtils;
import com.mrlion303.vfxshadersmod.client.postprocess.BlackHoleLensingPass;
import com.mrlion303.vfxshadersmod.client.postprocess.TrampolineWaveDistortionPass;
import com.mrlion303.vfxshadersmod.client.effect.TrampolineWaveEffect;
import com.mrlion303.vfxshadersmod.client.effect.ConcertLayers;
import com.mrlion303.vfxshadersmod.client.effect.RainbowAuroraEffect;
import com.mrlion303.vfxshadersmod.client.photon.PhotonEffectBridge;
import com.mrlion303.vfxshadersmod.client.render.ClientVfxRenderer;
import com.mrlion303.vfxshadersmod.client.render.ClientWorldVfxRendererRegistry;
import com.mrlion303.vfxshadersmod.core.effect.EffectContext;
import com.mrlion303.vfxshadersmod.core.effect.EffectId;
import com.mrlion303.vfxshadersmod.core.effect.EffectRegistry;
import com.mrlion303.vfxshadersmod.core.effect.VfxEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Runtime de efectos globales. Las apariciones colocadas se administran por separado. */
public final class ClientVfxManager {
    private static final Set<EffectId> STOPPING = new LinkedHashSet<>();
    private static final Map<EffectId, Float> OPACITY = new LinkedHashMap<>();
    private static final Set<String> FADE_EFFECTS = Set.of("rainbow_aurora", "ground_aurora", "demo_orbit",
            "rainbow_aurora_photon", "falling_stars", "blackhole_sky", "sky_portal");
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<EffectId, VfxEffect> ACTIVE = new LinkedHashMap<>();
    private static final Map<EffectId, PhotonEffectBridge.Handle> PHOTON_ACTIVE = new LinkedHashMap<>();

    private ClientVfxManager() {
    }

    public enum Result {
        SUCCESS,
        ALREADY_ACTIVE,
        NOT_ACTIVE,
        UNKNOWN_EFFECT,
        NO_WORLD
    }

    public static Result enable(EffectId id) {
        return enable(id, null);
    }

    public static Result enable(EffectId id, Vec3 activationOrigin) {
        return enable(id, activationOrigin, 0);
    }

    static Result enable(EffectId id, Vec3 activationOrigin, float stageHeight) {
        if (!EffectRegistry.ids().contains(id)) {
            return Result.UNKNOWN_EFFECT;
        }
        if (STOPPING.remove(id)) stopNow(id);
        if (stageHeight > 0 && ACTIVE.get(id) instanceof ConcertLayers layer) {
            layer.position(activationOrigin, stageHeight);
            return Result.SUCCESS;
        }
        if (isActive(id)) {
            return Result.ALREADY_ACTIVE;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null) {
            return Result.NO_WORLD;
        }

        VfxEffect effect = EffectRegistry.create(id).orElse(null);
        if (effect == null) {
            return Result.UNKNOWN_EFFECT;
        }

        EffectContext context = EffectContext.fromLevel(level);
        configureActivationOrigin(id, activationOrigin);
        if (effect instanceof ConcertLayers layer) layer.position(activationOrigin, stageHeight);
        try {
            effect.onStart(context);
            ACTIVE.put(id, effect);
            if (FADE_EFFECTS.contains(id.location().getPath())) OPACITY.put(id, 0F);
            try {
                String effectPath = id.location().getPath();
                PhotonEffectBridge.Handle photonHandle =
                        PhotonEffectBridge.playForEffect(effectPath, level, activationOrigin);
                if (PhotonEffectBridge.requiresPhotonForVisibility(effectPath)
                        && !photonHandle.isRunning()) {
                    throw new IllegalStateException("Photon no creó un runtime activo para " + effectPath);
                }
                PHOTON_ACTIVE.put(id, photonHandle);
            } catch (RuntimeException photonException) {
                LOGGER.error("No se pudo iniciar el preset Photon para {}", id, photonException);
                if (PhotonEffectBridge.requiresPhotonForVisibility(id.location().getPath())) {
                    ACTIVE.remove(id);
                    OPACITY.remove(id);
                    try {
                        effect.onStop(context);
                    } catch (RuntimeException stopException) {
                        LOGGER.warn("No se pudo limpiar {} tras fallar Photon", id, stopException);
                    }
                    return Result.UNKNOWN_EFFECT;
                }
            }
            return Result.SUCCESS;
        } catch (RuntimeException exception) {
            LOGGER.error("No se pudo iniciar el efecto VFX {}", id, exception);
            return Result.UNKNOWN_EFFECT;
        }
    }

    public static Result disable(EffectId id) {
        if (ACTIVE.containsKey(id) && OPACITY.containsKey(id)) {
            STOPPING.add(id);
            return Result.SUCCESS;
        }
        return stopNow(id);
    }

    private static Result stopNow(EffectId id) {
        OPACITY.remove(id);
        STOPPING.remove(id);
        VfxEffect effect = ACTIVE.remove(id);
        stopPhoton(id);
        Level level = Minecraft.getInstance().level;
        if (effect != null && level != null) {
            try {
                effect.onStop(EffectContext.fromLevel(level));
            } catch (RuntimeException exception) {
                LOGGER.error("Error al detener el efecto VFX {}", id, exception);
            }
        }

        int removedInstances = ClientWorldVfxInstances.removeByEffect(id);
        if (effect == null && removedInstances == 0) {
            return Result.NOT_ACTIVE;
        }
        return Result.SUCCESS;
    }

    public static Result toggle(EffectId id) {
        return toggle(id, null);
    }

    public static Result toggle(EffectId id, Vec3 activationOrigin) {
        if (!EffectRegistry.ids().contains(id)) {
            return Result.UNKNOWN_EFFECT;
        }
        return isActive(id) ? disable(id) : enable(id, activationOrigin);
    }

    private static void configureActivationOrigin(EffectId id, Vec3 activationOrigin) {
        if (activationOrigin == null) return;
        switch (id.location().getPath()) {
            case "rainbow_aurora" -> RainbowAuroraEffect.configureActivationOrigin(activationOrigin);
            default -> {
                // Otros efectos usan un origen propio o siguen intencionalmente al jugador/cámara.
            }
        }
    }

    public static int disableAll() {
        int count = ACTIVE.size() + ClientWorldVfxInstances.size();
        for (EffectId id : new ArrayList<>(ACTIVE.keySet())) disable(id);
        ClientWorldVfxInstances.fadeAll();
        PhotonEffectBridge.clearOneShots();
        return count;
    }

    /** Limpia los efectos y libera buffers auxiliares al abandonar el mundo. */
    public static void clear() {
        PhotonEffectBridge.clearOneShots();
        for (EffectId id : new ArrayList<>(PHOTON_ACTIVE.keySet())) {
            stopPhoton(id);
        }
        Level level = Minecraft.getInstance().level;
        if (level != null) {
            EffectContext context = EffectContext.fromLevel(level);
            for (Map.Entry<EffectId, VfxEffect> entry : new ArrayList<>(ACTIVE.entrySet())) {
                try {
                    entry.getValue().onStop(context);
                } catch (RuntimeException exception) {
                    LOGGER.error("Error al limpiar el efecto VFX {}", entry.getKey(), exception);
                }
            }
        }
        ACTIVE.clear();
        STOPPING.clear();
        OPACITY.clear();
        ClientWorldVfxInstances.clear();
        if (level == null) PhotonEffectBridge.clearAllRuntimes();
        BlackHoleLensingPass.releaseTarget();
        TrampolineWaveDistortionPass.releaseTarget();
    }

    public static void tick(Level level) {
        if (level == null || level != Minecraft.getInstance().level) {
            return;
        }

        EffectContext context = EffectContext.fromLevel(level);
        for (EffectId id : new ArrayList<>(OPACITY.keySet())) {
            boolean closing = STOPPING.contains(id);
            if (!closing && OPACITY.get(id) >= 1F) continue;
            float alpha = Math.max(0, Math.min(1, OPACITY.get(id) + (closing ? -.0625F : .0625F)));
            if (closing && alpha == 0) {
                stopNow(id);
                continue;
            }
            OPACITY.put(id, alpha);
            var handle = PHOTON_ACTIVE.get(id);
            if (handle != null) handle.opacity(alpha);
        }
        var iterator = ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<EffectId, VfxEffect> entry = iterator.next();
            try {
                VfxEffect effect = entry.getValue();
                effect.tick(context);
                PhotonEffectBridge.updateForEffect(entry.getKey().location().getPath(),
                        PHOTON_ACTIVE.get(entry.getKey()), level);
                if (effect.isFinished()) {
                    effect.onStop(context);
                    stopPhoton(entry.getKey());
                    OPACITY.remove(entry.getKey());
                    STOPPING.remove(entry.getKey());
                    iterator.remove();
                }
            } catch (RuntimeException exception) {
                LOGGER.error("El efecto VFX {} falló y será desactivado", entry.getKey(), exception);
                try {
                    entry.getValue().onStop(context);
                } catch (RuntimeException stopException) {
                    LOGGER.warn("No se pudo limpiar {} después del error de tick", entry.getKey(), stopException);
                }
                stopPhoton(entry.getKey());
                STOPPING.remove(entry.getKey());
                OPACITY.remove(entry.getKey());
                iterator.remove();
            }
        }
        ClientWorldVfxInstances.tick(level);
    }

    public static void render(RenderLevelStageEvent event) {
        if (!ACTIVE.isEmpty()) {
            for (Map.Entry<EffectId, VfxEffect> entry : new ArrayList<>(ACTIVE.entrySet())) {
                if (!(entry.getValue() instanceof ClientVfxRenderer renderer)) {
                    continue;
                }

                // Cuando Photon ya está ejecutando el preset como renderer principal,
                // no dibujamos también la versión antigua del efecto.
                String effectPath = entry.getKey().location().getPath();
                PhotonEffectBridge.Handle photonHandle = PHOTON_ACTIVE.get(entry.getKey());
                if (PhotonEffectBridge.usesPhotonAsPrimaryRenderer(effectPath)
                        && photonHandle != null && photonHandle.isRunning()) {
                    continue;
                }

                try {
                    if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL
                            && entry.getValue() instanceof TrampolineWaveEffect trampoline) {
                        TrampolineWaveDistortionPass.render(event, trampoline);
                    }
                    Float fade = OPACITY.get(entry.getKey());
                    if (fade == null) {
                        renderer.render(event, event.getPartialTick());
                    } else {
                        var color = com.mojang.blaze3d.systems.RenderSystem.getShaderColor().clone();
                        try {
                            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, fade);
                            renderer.render(event, event.getPartialTick());
                        } finally {
                            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
                        }
                    }
                } catch (RuntimeException exception) {
                    LOGGER.error("El renderizado del efecto VFX {} falló; se desactivará",
                            entry.getKey(), exception);
                    disable(entry.getKey());
                }
            }
        }

        ClientWorldVfxRendererRegistry.render(event);
    }

    private static void stopPhoton(EffectId id) {
        PhotonEffectBridge.Handle handle = PHOTON_ACTIVE.remove(id);
        if (handle != null) {
            try {
                handle.close();
            } catch (RuntimeException exception) {
                LOGGER.warn("No se pudo detener el runtime Photon para {}", id, exception);
            }
        }
    }

    /** Indica si el efecto dispone de un runtime Photon vivo en este cliente. */
    public static boolean isPhotonRunning(EffectId id) {
        PhotonEffectBridge.Handle handle = PHOTON_ACTIVE.get(id);
        return handle != null && handle.isRunning();
    }

    public static boolean isActive(EffectId id) {
        return (ACTIVE.containsKey(id) && !STOPPING.contains(id)) || ClientWorldVfxInstances.hasInstances(id);
    }

    public static int activeCount() {
        return ACTIVE.size();
    }

    public static Set<EffectId> activeIds() {
        Set<EffectId> ids = new LinkedHashSet<>(ACTIVE.keySet());
        ids.removeAll(STOPPING);
        for (EffectRegistry.Definition definition : EffectRegistry.definitions()) {
            if (ClientWorldVfxInstances.hasInstances(definition.id())) {
                ids.add(definition.id());
            }
        }
        return Collections.unmodifiableSet(ids);
    }
}
