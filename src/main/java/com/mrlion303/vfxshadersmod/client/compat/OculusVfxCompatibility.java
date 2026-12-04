package com.mrlion303.vfxshadersmod.client.compat;

import net.minecraftforge.fml.ModList;

/**
 * Ajustes visuales acotados para el pipeline de Oculus.
 *
 * Oculus permanece activo: únicamente se compensan las capas de VFX que se
 * ven excesivamente intensas cuando su pipeline de renderizado está presente.
 */
public final class OculusVfxCompatibility {
    private static final boolean OCULUS_LOADED = ModList.get().isLoaded("oculus");
    private static final float POINT_ZERO_BLOOM_FACTOR = 0.42F;

    private OculusVfxCompatibility() {
    }

    public static boolean isOculusLoaded() {
        return OCULUS_LOADED;
    }

    /**
     * Reduce solo la contribución del color al framebuffer de bloom de Punto Cero.
     * El color principal de las partículas y la intensidad del efecto sin Oculus
     * permanecen intactos.
     */
    public static int adjustPointZeroBloomColor(int argb) {
        if (!OCULUS_LOADED) {
            return argb;
        }

        int alpha = (argb >>> 24) & 0xFF;
        int red = scaleChannel((argb >>> 16) & 0xFF);
        int green = scaleChannel((argb >>> 8) & 0xFF);
        int blue = scaleChannel(argb & 0xFF);
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    private static int scaleChannel(int channel) {
        return Math.round(channel * POINT_ZERO_BLOOM_FACTOR);
    }
}
