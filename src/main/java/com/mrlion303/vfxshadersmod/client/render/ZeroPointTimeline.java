package com.mrlion303.vfxshadersmod.client.render;

/** Segundos desde el inicio de la sobrecarga, independientes de los FPS y del ciclo de día. */
public record ZeroPointTimeline(float time, float pulseAge, float charge, float dome, float flash) {
    public static ZeroPointTimeline sample(long ticks, float partial, boolean overload, boolean flashEnabled) {
        double elapsed = Math.max(0, (ticks + (double) partial) / 20.0);
        // Las órbitas tienen frecuencias múltiplos de 0,1 rad/s. Evita perder precisión tras horas.
        float time = (float) (elapsed % (20 * Math.PI));
        if (!overload) return new ZeroPointTimeline(time, -1, 0, 0, 0);

        float t = (float) Math.min(elapsed, 19);
        float pulse = t - (t >= 13.25F ? 13.25F : t >= 5.25F ? 5.25F : 0.25F);
        if (pulse < 0 || pulse > 5) pulse = -1;
        float dome = smooth(14.7F, 16.5F, t);
        float charge = smooth(6.2F, 13.6F, t) * (1 - dome);
        float flash = flashEnabled ? smooth(14, 14.75F, t) * (1 - smooth(16.7F, 18, t)) : 0;
        return new ZeroPointTimeline(time, pulse, charge, dome, flash);
    }

    private static float smooth(float start, float end, float t) {
        float x = Math.min(1, Math.max(0, (t - start) / (end - start)));
        return x * x * (3 - 2 * x);
    }
}
