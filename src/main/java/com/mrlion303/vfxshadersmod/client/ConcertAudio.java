package com.mrlion303.vfxshadersmod.client;

import com.mojang.blaze3d.audio.OggAudioStream;
import com.mrlion303.vfxshadersmod.network.SpectrumPacket;
import com.mrlion303.vfxshadersmod.network.VfxNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import java.io.IOException;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

import static com.mrlion303.vfxshadersmod.network.SpectrumPacket.BANDS;

/** El cliente elegido analiza recursos del juego. Todos interpolan las mismas bandas de retorno. */
public final class ConcertAudio {
    private static final float[] impulses = new float[BANDS];
    private static final float[] target = new float[BANDS];
    private static final float[] display = new float[BANDS];
    private static String driver = "";
    private static volatile Track track;
    private static SoundInstance music;
    private static long musicStart;
    private static int ticks;

    private ConcertAudio() {}

    public static void driver(String id) {
        if (!id.equals(driver)) {
            driver = id;
            track = null;
            Arrays.fill(impulses, 0);
            Arrays.fill(target, 0);
        }
    }

    private static boolean leading(Minecraft mc) {
        return mc.player != null && !driver.isEmpty() && driver.equals(mc.player.getUUID().toString());
    }

    public static void sound(SoundInstance sound, boolean streamed) {
        Minecraft mc = Minecraft.getInstance();
        if (sound == null) return;
        mc.execute(() -> {
            if (mc.level == null) return;
            if (sound.getSource() == SoundSource.RECORDS || sound.getSource() == SoundSource.MUSIC
                    || (streamed && (music == null || !mc.getSoundManager().isActive(music)))) {
                music = sound;
                musicStart = mc.level.getGameTime();
                track = null;
            }
            if (!leading(mc)) return;
            float volume = Mth.clamp(sound.getVolume() * mc.options.getSoundSourceVolume(sound.getSource()), 0, 1);
            int tone = Mth.clamp(Math.round((sound.getPitch() - .5F) * 7), 0, 11);
            for (int i = 0; i < BANDS; i++) {
                float k = Math.max(0, 1 - Math.abs(i - tone) * .27F);
                impulses[i] = Math.min(1, impulses[i] + volume * (.17F + .83F * k * k));
            }
        });
    }

    public static void tick(Minecraft mc) {
        for (int i = 0; i < BANDS; i++) {
            display[i] += (target[i] - display[i]) * .55F;
            target[i] *= .87F;
        }
        if (music != null && mc.level.getGameTime() - musicStart > 3 && !mc.getSoundManager().isActive(music)) {
            music = null;
            track = null;
        }
        if (!leading(mc) || mc.isPaused() || mc.getConnection() == null) return;
        if (music != null && track == null && music.getSound() != null) {
            Track current = new Track(music);
            track = current;
            Thread thread = new Thread(current, "VFX - bandas del juego");
            thread.setDaemon(true);
            thread.start();
        }
        if (track != null) {
            float[] signal = track.at((mc.level.getGameTime() - musicStart) * music.getPitch());
            if (signal != null) {
                float volume = Math.min(1, music.getVolume() * mc.options.getSoundSourceVolume(music.getSource()));
                for (int i = 0; i < BANDS; i++) impulses[i] = Math.max(impulses[i], signal[i] * volume);
            }
        }
        if (++ticks % 2 != 0) return;
        byte[] data = new byte[BANDS];
        boolean audible = false;
        for (int i = 0; i < BANDS; i++) {
            data[i] = (byte) Math.round(255 * Mth.clamp(impulses[i], 0, 1));
            audible |= data[i] != 0;
            impulses[i] *= .57F;
        }
        if (audible) VfxNetwork.CHANNEL.sendToServer(new SpectrumPacket(data));
    }

    public static void receive(byte[] data) {
        for (int i = 0; i < BANDS; i++) target[i] = (data[i] & 255) / 255F;
    }

    public static void uniforms(ShaderInstance s) {
        s.safeGetUniform("Bass").set(display[0], display[1], display[2], display[3]);
        s.safeGetUniform("Mids").set(display[4], display[5], display[6], display[7]);
        s.safeGetUniform("Highs").set(display[8], display[9], display[10], display[11]);
    }

    public static void clear() {
        driver("");
        music = null;
        track = null;
        Arrays.fill(display, 0);
    }

    /** Ventanas de 50 ms. La lectura y el análisis nunca bloquean los hilos del juego o de OpenAL. */
    private static final class Track implements Runnable {
        private final SoundInstance sound;
        private final ArrayBlockingQueue<float[]> pending = new ArrayBlockingQueue<>(18);
        private int index = -1;
        private float[] current;

        Track(SoundInstance sound) { this.sound = sound; }

        float[] at(float time) {
            while (index < (int) time) {
                float[] next = pending.poll();
                if (next == null) return null;
                current = next;
                index++;
            }
            return current;
        }

        public void run() {
            try (var source = Minecraft.getInstance().getResourceManager().open(sound.getSound().getPath());
                 var stream = new OggAudioStream(source)) {
                int channels = stream.getFormat().getChannels();
                int rate = (int) stream.getFormat().getSampleRate();
                float[] frame = new float[rate / 20];
                int offset = 0;
                while (track == this) {
                    var pcm = stream.read(8192).order(ByteOrder.nativeOrder()).asShortBuffer();
                    if (!pcm.hasRemaining()) break;
                    while (pcm.remaining() >= channels && track == this) {
                        float sample = 0;
                        for (int c = 0; c < channels; c++) sample += pcm.get();
                        frame[offset++] = sample / (32768F * channels);
                        if (offset != frame.length) continue;
                        float[] bands = analyze(frame, rate);
                        while (track == this && !pending.offer(bands, 200, TimeUnit.MILLISECONDS)) {
                            // Espera acotada para poder cancelar al detener la reproducción.
                        }
                        offset = 0;
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException | RuntimeException ignored) {
                // Los sonidos dinámicos sin OGG siguen generando impulsos por volumen y tono.
            }
        }
    }

    // Filtros Goertzel de 55 Hz a 8 kHz.
    static float[] analyze(float[] samples, int rate) {
        float[] values = new float[BANDS];
        for (int b = 0; b < BANDS; b++) {
            double frequency = 55 * Math.pow(1.57, b);
            if (frequency >= rate * .5) break;
            double k = 2 * Math.cos(2 * Math.PI * frequency / rate);
            double a = 0, z = 0;
            for (float s : samples) {
                double v = s + k * a - z;
                z = a;
                a = v;
            }
            double magnitude = Math.sqrt(Math.max(0, a*a + z*z - k*a*z)) / samples.length;
            values[b] = (float) Math.min(1, Math.sqrt(magnitude * (24 + b * 6)));
        }
        return values;
    }
}
