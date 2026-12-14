package com.mrlion303.vfxshadersmod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Bloqueo local de movimiento y orientación del jugador sin interferir con cámaras cinematográficas. */
public final class ClientPlayerMovementLock {
    private static boolean frozen;
    private static float lockedYaw;
    private static float lockedPitch;

    private ClientPlayerMovementLock() {
    }

    public static boolean isFrozen() {
        return frozen;
    }

    public static void setFrozen(boolean enabled) {
        if (enabled && !frozen) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                lockedYaw = player.getYRot();
                lockedPitch = player.getXRot();
            }
        }
        frozen = enabled;
    }

    public static void clear() {
        frozen = false;
    }

    public static void tick(LocalPlayer player) {
        if (!frozen || player == null) return;
        player.setDeltaMovement(Vec3.ZERO);
        player.setYRot(lockedYaw);
        player.setXRot(lockedPitch);
        player.setYHeadRot(lockedYaw);
        player.yRotO = lockedYaw;
        player.xRotO = lockedPitch;
        player.setSprinting(false);
        player.fallDistance = 0.0F;
    }
}
