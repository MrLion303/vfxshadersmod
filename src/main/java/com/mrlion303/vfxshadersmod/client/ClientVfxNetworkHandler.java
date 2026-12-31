package com.mrlion303.vfxshadersmod.client;

import com.mrlion303.vfxshadersmod.VfxShadersMod;
import com.mrlion303.vfxshadersmod.client.effect.BlackHoleEffect;
import com.mrlion303.vfxshadersmod.client.effect.BlackHolePlacement;
import com.mrlion303.vfxshadersmod.client.effect.GroundAuroraEffect;
import com.mrlion303.vfxshadersmod.client.effect.ConcertLayers;
import com.mrlion303.vfxshadersmod.client.effect.TerrainScanEffect;
import com.mrlion303.vfxshadersmod.client.effect.TerrainScanPortalEffect;
import com.mrlion303.vfxshadersmod.client.effect.TrampolineWaveEffect;
import com.mrlion303.vfxshadersmod.client.photon.PhotonEffectBridge;
import com.mrlion303.vfxshadersmod.core.effect.EffectId;
import com.mrlion303.vfxshadersmod.network.VfxCommandPacket;
import com.mrlion303.vfxshadersmod.util.VfxColors;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

/** Aplica en el hilo del cliente las órdenes enviadas por comandos de servidor. */
public final class ClientVfxNetworkHandler {
    private record Pending(long tick, Runnable action) {}
    private static final ArrayDeque<Pending> QUEUE = new ArrayDeque<>();

    // Solo se invoca desde el hilo del cliente. Mantener el orden de los bloques encadenados.
    public static void schedule(long tick, Runnable action) {
        var level = Minecraft.getInstance().level;
        if (tick < 0) {
            action.run();
            return;
        }
        QUEUE.addLast(new Pending(tick, action));
        if (level != null) runDue(level.getGameTime());
    }

    static void runDue(long now) {
        while (!QUEUE.isEmpty() && QUEUE.peekFirst().tick() <= now) {
            QUEUE.removeFirst().action().run();
        }
    }

    static void clear() {
        QUEUE.clear();
    }

    private ClientVfxNetworkHandler() {
    }

    public static void handle(VfxCommandPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }

        // Las cámaras son globales: la posición de la cámara puede estar en otra
        // dimensión distinta a la del jugador que recibe el paquete.
        boolean cameraCommand = VfxCommandPacket.CAMERA_CONTROL.equals(packet.operation());
        if (!cameraCommand && !VfxCommandPacket.GLOBAL.equals(packet.dimension())
                && !minecraft.level.dimension().location().equals(packet.dimension())) {
            return;
        }

        ClientVfxCatalog.registerDefaults();
        switch (packet.operation()) {
            case VfxCommandPacket.ZERO_BURST -> ClientVfxEventEffects.burst(packet);
            case VfxCommandPacket.AUDIO_DRIVER -> ConcertAudio.driver(packet.option());
            case VfxCommandPacket.PLAYER_FREEZE -> ClientPlayerMovementLock.setFrozen(
                    "enable".equalsIgnoreCase(packet.option()));
            case VfxCommandPacket.PLAYER_EFFECT -> ClientPlayerMovementEffects.setEnabled(
                    packet.effect(), "enable".equalsIgnoreCase(packet.option()));
            case VfxCommandPacket.PLAYER_ANIMATION -> ClientPlayerVfxRenderer.setFlyingPose(
                    (int) Math.round(packet.x()), "enable".equalsIgnoreCase(packet.option()));
            case VfxCommandPacket.PLAYER_VFX -> ClientPlayerVfxRenderer.setPlayerEffect(
                    (int) Math.round(packet.x()), packet.effect(),
                    "enable".equalsIgnoreCase(packet.option()));
            case VfxCommandPacket.ENABLE -> ClientVfxManager.enable(
                    effectId(packet.effect()), packet.position());
            case VfxCommandPacket.DISABLE -> ClientVfxManager.disable(effectId(packet.effect()));
            case VfxCommandPacket.TOGGLE -> ClientVfxManager.toggle(
                    effectId(packet.effect()), packet.position());
            case VfxCommandPacket.DISABLE_ALL -> ClientVfxManager.disableAll();
            case VfxCommandPacket.PLACE_BLACKHOLE ->
                    BlackHolePlacement.placeAt(packet.diameter(), new Vec3(packet.x(), packet.y(), packet.z()));
            case VfxCommandPacket.CLEAR_BLACKHOLES -> ClientVfxManager.disable(BlackHoleEffect.ID);
            case VfxCommandPacket.ENABLE_CONFIGURED -> configureAndEnable(packet);
            case VfxCommandPacket.SCAN_ONCE -> {
                int color = VfxColors.parseOrDefault(packet.option(), 0x3478FF);
                switch (packet.effect()) {
                    case "scan" -> {
                        TerrainScanEffect.configure(packet.position(), color);
                        ClientVfxManager.disable(TerrainScanEffect.ID);
                        ClientVfxManager.enable(TerrainScanEffect.ID);
                    }
                    case "scan_portal" -> {
                        TerrainScanPortalEffect.configure(packet.position(), color);
                        ClientVfxManager.disable(TerrainScanPortalEffect.ID);
                        ClientVfxManager.enable(TerrainScanPortalEffect.ID);
                    }
                    default -> {
                        // Ignora variantes de escaneo desconocidas.
                    }
                }
            }
            case VfxCommandPacket.TRAMPOLIN_ONCE -> startTrampolineWave(packet);
            case VfxCommandPacket.PHOTON_ONCE ->
                    PhotonEffectBridge.playOneShot(packet.effect(), minecraft.level, packet.position());
            case VfxCommandPacket.EVENT_ANOMALY_START -> ClientVfxEventEffects.startAnomaly(packet.position());
            case VfxCommandPacket.EVENT_ANOMALY_STOP -> ClientVfxEventEffects.fadeAllAnomalies();
            case VfxCommandPacket.EVENT_SMOKE_WAVE -> ClientVfxEventEffects.startSmokeWave(packet.position());
            case VfxCommandPacket.EVENT_ZERO_POINT -> ClientVfxEventEffects.updateZeroPoint(packet);
            case VfxCommandPacket.CAMERA_CONTROL -> applyCameraCommand(packet);
            default -> {
                // Ignora operaciones desconocidas para permitir añadir mensajes en futuras versiones.
            }
        }
    }

    private static void applyCameraCommand(VfxCommandPacket packet) {
        switch (packet.effect()) {
            case "shoulder" -> ClientVfxCameraController.shoulder(packet.diameter());
            case "fixed" -> ClientVfxCameraController.fixed(
                    packet.position(), packet.diameter(), packet.option());
            case "fixed_angles" -> applyNumericFixedCamera(packet);
            case "return" -> ClientVfxCameraController.returnToPlayer(packet.diameter());
            default -> {
                // Ignora modos de cámara desconocidos por compatibilidad.
            }
        }
    }

    private static void applyNumericFixedCamera(VfxCommandPacket packet) {
        String[] rotation = packet.option().split(",", -1);
        if (rotation.length != 2) return;

        try {
            float yaw = Float.parseFloat(rotation[0]);
            float pitch = Float.parseFloat(rotation[1]);
            if (Float.isFinite(yaw) && Float.isFinite(pitch)) {
                ClientVfxCameraController.fixed(packet.position(), packet.diameter(), yaw, pitch);
            }
        } catch (NumberFormatException ignored) {
            // Ignora paquetes con una rotación numérica mal formada.
        }
    }

    private static void startTrampolineWave(VfxCommandPacket packet) {
        String[] settings = packet.option().split(";", -1);
        if (settings.length != 2) {
            return;
        }

        try {
            double radius = Double.parseDouble(settings[0]);
            double speed = Double.parseDouble(settings[1]);
            TrampolineWaveEffect.configure(packet.position(), packet.diameter(), radius, speed);
            ClientVfxManager.disable(TrampolineWaveEffect.ID);
            ClientVfxManager.enable(TrampolineWaveEffect.ID);
        } catch (NumberFormatException exception) {
            // Ignora opciones mal formadas en vez de iniciar una simulación inválida.
        }
    }

    private static void configureAndEnable(VfxCommandPacket packet) {
        int color = VfxColors.parseOrDefault(packet.option(), 0x3478FF);
        EffectId id = effectId(packet.effect());
        switch (packet.effect()) {
            case "starsspeed" -> ConcertLayers.configureColor(color);
            case "ground_aurora" -> GroundAuroraEffect.configure(packet.position(), color);
            default -> {
                // Los efectos sin opciones usan su configuración normal.
            }
        }
        ClientVfxManager.disable(id);
        ClientVfxManager.enable(id);
    }

    private static EffectId effectId(String effect) {
        return EffectId.of(VfxShadersMod.MOD_ID, effect);
    }
}
