package com.mrlion303.vfxshadersmod.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Bloqueo local de controles de movimiento; la mirada y los controles de cámara permanecen activos. */
public final class ClientPlayerMovementLock {
    private static boolean frozen;

    private ClientPlayerMovementLock() {
    }

    public static boolean isFrozen() {
        return frozen;
    }

    public static void setFrozen(boolean enabled) {
        frozen = enabled;
    }

    public static void clear() {
        frozen = false;
    }

    public static void tick(LocalPlayer player) {
        if (!frozen || player == null) return;
        player.setDeltaMovement(Vec3.ZERO);
        player.setSprinting(false);
        player.fallDistance = 0.0F;
    }
}
