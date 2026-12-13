package com.mrlion303.vfxshadersmod.network;

import net.minecraft.world.phys.Vec3;

/** Una muestra de posición y orientación de la cámara dentro de una cinemática. */
public record VfxCameraFrame(double x, double y, double z, float yaw, float pitch) {
    public Vec3 position() {
        return new Vec3(x, y, z);
    }
}
