package com.mrlion303.vfxshadersmod.client;

import com.mrlion303.vfxshadersmod.client.photon.PhotonEffectBridge;
import com.mrlion303.vfxshadersmod.client.render.AnomalyBranchRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Control de los efectos de evento que se renderizan en cada cliente de la dimensión. */
public final class ClientVfxEventEffects {
    private static final int MAX_ANOMALIES = 24;
    private static final List<AnomalyBranchRenderer> ANOMALIES = new ArrayList<>();
    private static final List<PhotonEffectBridge.Handle> SMOKE_WAVES = new ArrayList<>();

    private ClientVfxEventEffects() {}

    /** Inicia una rama volumétrica 3D anclada al suelo; no crea emisores ni partículas. */
    public static void startAnomaly(Vec3 position) {
        Level level = Minecraft.getInstance().level;
        if (level == null || !level.isClientSide()) return;
        while (ANOMALIES.size() >= MAX_ANOMALIES) ANOMALIES.remove(0);
        ANOMALIES.add(new AnomalyBranchRenderer(level, position));
    }

    /** Todas las ramas se desvanecen juntas, manteniendo una salida gradual. */
    public static void fadeAllAnomalies() {
        for (AnomalyBranchRenderer anomaly : ANOMALIES) anomaly.fadeOut();
    }

    /** El tsunami de humo conserva su implementación Photon sin cambios. */
    public static void startSmokeWave(Vec3 position) {
        Level level = Minecraft.getInstance().level;
        if (level == null || !level.isClientSide()) return;
        PhotonEffectBridge.Handle handle = PhotonEffectBridge.play(
                level, position, PhotonEffectBridge.Preset.SMOKE_WAVE, 0, 1.0F);
        if (handle.isRunning()) SMOKE_WAVES.add(handle);
    }

    public static void tick(Level level) {
        if (level == null || !level.isClientSide()) return;
        Iterator<AnomalyBranchRenderer> anomalies = ANOMALIES.iterator();
        while (anomalies.hasNext()) {
            AnomalyBranchRenderer anomaly = anomalies.next();
            anomaly.tick();
            if (anomaly.isFinished()) anomalies.remove();
        }
        removeFinished(SMOKE_WAVES);
    }

    public static void render(RenderLevelStageEvent event) {
        for (AnomalyBranchRenderer anomaly : ANOMALIES) anomaly.render(event);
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
        ANOMALIES.clear();
        closeAll(SMOKE_WAVES);
    }

    private static void closeAll(List<PhotonEffectBridge.Handle> active) {
        for (PhotonEffectBridge.Handle handle : active) handle.close();
        active.clear();
    }
}
