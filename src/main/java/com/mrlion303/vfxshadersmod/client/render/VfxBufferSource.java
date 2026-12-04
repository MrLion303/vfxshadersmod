package com.mrlion303.vfxshadersmod.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * Fuente de geometría privada de VFXShaderMod.
 *
 * No se obtiene desde Minecraft.renderBuffers(): Oculus puede sustituir esa
 * fuente global durante LevelRenderer.renderLevel y diferir sus endBatch.
 * Cada renderer VFX debe terminar los RenderType que utiliza antes de salir.
 */
public final class VfxBufferSource {
    private static final MultiBufferSource.BufferSource BUFFERS =
            MultiBufferSource.immediate(new BufferBuilder(256));

    private VfxBufferSource() {
    }

    public static MultiBufferSource.BufferSource get() {
        return BUFFERS;
    }
}
