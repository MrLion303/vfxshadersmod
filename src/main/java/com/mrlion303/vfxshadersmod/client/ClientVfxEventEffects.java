package com.mrlion303.vfxshadersmod.client;

import com.mrlion303.vfxshadersmod.client.photon.PhotonEffectBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Control de los efectos de evento que se renderizan con el runtime de Photon. */
public final class ClientVfxEventEffects {
    private static final List<PhotonEffectBridge.Handle> ANOMALIES = new ArrayList<>();
    private static final List<PhotonEffectBridge.Handle> SMOKE_WAVES = new ArrayList<>();

    private ClientVfxEventEffects() {}

    public static void startAnomaly(Vec3 position) {
        start(ANOMALIES, PhotonEffectBridge.Preset.ANOMALY, position);
    }

    public static void fadeAllAnomalies() {
        for (PhotonEffectBridge.Handle anomaly : ANOMALIES) {
            anomaly.finish();
        }
    }

    public static void startSmokeWave(Vec3 position) {
        start(SMOKE_WAVES, PhotonEffectBridge.Preset.SMOKE_WAVE, position);
    }

    private static void start(
            List<PhotonEffectBridge.Handle> active,
            PhotonEffectBridge.Preset preset,
            Vec3 position
    ) {
        Level level = Minecraft.getInstance().level;
        if (level == null || !level.isClientSide()) return;

        PhotonEffectBridge.Handle handle = PhotonEffectBridge.play(
                level, position, preset, 0, 1.0F);
        if (handle.isRunning()) active.add(handle);
    }

    public static void tick(Level level) {
        if (level == null || !level.isClientSide()) return;
        removeFinished(ANOMALIES);
        removeFinished(SMOKE_WAVES);
    }

    private static void removeFinished(List<PhotonEffectBridge.Handle> active) {
        Iterator<PhotonEffectBridge.Handle> iterator = active.iterator();
        while (iterator.hasNext()) {
            PhotonEffectBridge.Handle handle = iterator.next();
            if (!handle.isRunning()) {
                handle.close();
                iterator.remove();
            }
        }
    }

    public static void clear() {
        closeAll(ANOMALIES);
        closeAll(SMOKE_WAVES);
    }

    private static void closeAll(List<PhotonEffectBridge.Handle> active) {
        for (PhotonEffectBridge.Handle handle : active) {
            handle.close();
        }
        active.clear();
    }
}
