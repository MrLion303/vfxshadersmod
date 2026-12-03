package com.mrlion303.vfxshadersmod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Renderizado ligero, local y sincronizado por el servidor de los VFX de evento. */
public final class ClientVfxEventEffects {
    private static final List<Anomaly> ANOMALIES = new ArrayList<>();
    private static final List<SmokeWave> SMOKE_WAVES = new ArrayList<>();
    private static final Random RANDOM = new Random();

    private ClientVfxEventEffects() {}

    public static void startAnomaly(Vec3 position) {
        ANOMALIES.add(new Anomaly(position));
    }

    public static void fadeAllAnomalies() {
        for (Anomaly anomaly : ANOMALIES) {
            if (anomaly.fadeAge < 0) anomaly.fadeAge = 0;
        }
    }

    public static void startSmokeWave(Vec3 position) {
        SMOKE_WAVES.add(new SmokeWave(position));
    }

    public static void clear() {
        ANOMALIES.clear();
        SMOKE_WAVES.clear();
    }

    public static void tick(Level level) {
        if (level == null || !level.isClientSide()) return;
        tickAnomalies(level);
        tickSmokeWaves(level);
    }

    private static void tickAnomalies(Level level) {
        Iterator<Anomaly> iterator = ANOMALIES.iterator();
        while (iterator.hasNext()) {
            Anomaly anomaly = iterator.next();
            anomaly.age++;
            if (anomaly.fadeAge >= 0) anomaly.fadeAge++;
            if (anomaly.fadeAge >= 32) {
                iterator.remove();
                continue;
            }
            double grow = Math.min(1.0D, anomaly.age / 55.0D);
            double height = 8.0D * grow;
            double fade = anomaly.fadeAge < 0 ? 1.0D : 1.0D - anomaly.fadeAge / 32.0D;
            if (Minecraft.getInstance().player == null
                    || Minecraft.getInstance().player.distanceToSqr(anomaly.position.x,
                    anomaly.position.y, anomaly.position.z) > 150.0D * 150.0D) continue;

            // Varias curvas entrelazadas dan una silueta de tentáculo/llama viva.
            for (int strand = 0; strand < 3; strand++) {
                double phase = anomaly.age * 0.105D + strand * Math.PI * 2.0D / 3.0D;
                double sway = 0.42D + 0.28D * Math.sin(anomaly.age * 0.055D + strand);
                double x = anomaly.position.x + Math.cos(phase) * sway;
                double z = anomaly.position.z + Math.sin(phase) * sway;
                double y = anomaly.position.y + 0.15D + height * (0.20D + strand * 0.025D);
                for (int segment = 0; segment < 5; segment++) {
                    double t = (segment + RANDOM.nextDouble() * 0.6D) / 5.0D;
                    double sy = anomaly.position.y + height * t;
                    double curl = Math.sin(phase + t * 3.4D) * (0.25D + t * 0.55D);
                    double sx = anomaly.position.x + Math.cos(phase + t * 1.7D) * curl;
                    double sz = anomaly.position.z + Math.sin(phase + t * 1.7D) * curl;
                    level.addParticle(ParticleTypes.END_ROD, sx, sy, sz,
                            (sx - anomaly.position.x) * 0.018D, 0.035D * fade, (sz - anomaly.position.z) * 0.018D);
                    if (RANDOM.nextFloat() < 0.55F) {
                        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, sx, sy, sz,
                                (sx - anomaly.position.x) * 0.025D, 0.055D * fade,
                                (sz - anomaly.position.z) * 0.025D);
                    }
                }
            }
            if (anomaly.age < 55 && RANDOM.nextFloat() < 0.65F) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                        anomaly.position.x, anomaly.position.y + height, anomaly.position.z,
                        0.0D, 0.08D, 0.0D);
            }
            if (anomaly.fadeAge >= 0 && RANDOM.nextFloat() < 0.8F) {
                level.addParticle(ParticleTypes.CLOUD, anomaly.position.x,
                        anomaly.position.y + height * RANDOM.nextDouble(),
                        anomaly.position.z, 0.0D, 0.025D, 0.0D);
            }
        }
    }

    private static void tickSmokeWaves(Level level) {
        Iterator<SmokeWave> iterator = SMOKE_WAVES.iterator();
        while (iterator.hasNext()) {
            SmokeWave wave = iterator.next();
            wave.age++;
            double radius = Math.min(200.0D, wave.age * 2.5D);
            if (radius >= 200.0D && wave.age > 90) {
                iterator.remove();
                continue;
            }
            var player = Minecraft.getInstance().player;
            if (player == null || player.distanceToSqr(wave.origin.x, wave.origin.y,
                    wave.origin.z) > 270.0D * 270.0D) continue;
            // Un frente por tick con muestreo angular fijo: densidad acotada y coste predecible.
            for (int degrees = 0; degrees < 360; degrees += 6) {
                double angle = Math.toRadians(degrees);
                int x = (int) Math.floor(wave.origin.x + Math.cos(angle) * radius);
                int z = (int) Math.floor(wave.origin.z + Math.sin(angle) * radius);
                int groundY = findNaturalGround(level, x, z);
                if (groundY == Integer.MIN_VALUE) continue;
                double y = groundY + 0.35D + RANDOM.nextDouble() * 13.8D;
                double dx = Math.cos(angle);
                double dz = Math.sin(angle);
                level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        x + 0.5D, y, z + 0.5D, dx * 0.12D, 0.025D, dz * 0.12D);
                if ((degrees % 12) == 0) {
                    level.addParticle(ParticleTypes.LARGE_SMOKE,
                            x + 0.5D, y + 1.0D, z + 0.5D, dx * 0.16D, 0.035D, dz * 0.16D);
                }
            }
        }
    }

    /**
     * Busca suelo natural bajo la superficie sin usar la copa de árboles ni estructuras
     * como altura de referencia. Nunca fuerza la carga de chunks.
     */
    private static int findNaturalGround(Level level, int x, int z) {
        if (!level.hasChunkAt(new BlockPos(x, level.getMinBuildHeight(), z))) return Integer.MIN_VALUE;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int min = Math.max(level.getMinBuildHeight(), top - 48);
        for (int y = top - 1; y >= min; y--) {
            BlockState state = level.getBlockState(new BlockPos(x, y, z));
            if (isNaturalGround(state)) return y + 1;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean isNaturalGround(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.MUD) || state.is(Blocks.MUDDY_MANGROVE_ROOTS)
                || state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.ANDESITE) || state.is(Blocks.DIORITE)
                || state.is(Blocks.GRANITE) || state.is(Blocks.TUFF)
                || state.is(Blocks.CALCITE) || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
                || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.ICE) || state.is(Blocks.NETHERRACK)
                || state.is(Blocks.END_STONE);
    }

    private static final class Anomaly {
        private final Vec3 position;
        private int age;
        private int fadeAge = -1;
        private Anomaly(Vec3 position) { this.position = position; }
    }

    private static final class SmokeWave {
        private final Vec3 origin;
        private int age;
        private SmokeWave(Vec3 origin) { this.origin = origin; }
    }
}
