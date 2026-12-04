package com.mrlion303.vfxshadersmod.client.render;

import com.mrlion303.vfxshadersmod.client.render.VfxBufferSource;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Rama de energía orgánica: tubos 3D con ondas viajeras, no sprites ni partículas. */
public final class AnomalyBranchRenderer {
    private static final int SEGMENTS = 24;
    private static final int SIDES = 10;
    private static final int GROW_TICKS = 46;
    private static final int FADE_TICKS = 58;
    private static final double MAX_RENDER_DISTANCE = 144.0D;

    private final Vec3 root;
    private final float phase;
    private int age;
    private int fadeAge = -1;

    public AnomalyBranchRenderer(Level level, Vec3 requestedPosition) {
        root = resolveGroundPosition(level, requestedPosition);
        phase = (float) (Math.sin(requestedPosition.x * 12.9898D
                + requestedPosition.z * 78.233D) * 2.4D);
    }

    public void tick() {
        age++;
        if (fadeAge >= 0) fadeAge++;
    }

    public void fadeOut() {
        if (fadeAge < 0) fadeAge = 0;
    }

    public boolean isFinished() {
        return fadeAge >= FADE_TICKS;
    }

    public void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;

        Vec3 camera = event.getCamera().getPosition();
        if (camera.distanceToSqr(root) > MAX_RENDER_DISTANCE * MAX_RENDER_DISTANCE) return;

        float partialTick = event.getPartialTick();
        float time = age + partialTick;
        float growth = smoothStep(clamp(time / GROW_TICKS));
        float fade = fadeAge < 0 ? 1.0F : 1.0F - clamp((fadeAge + partialTick) / FADE_TICKS);
        if (growth <= 0.001F || fade <= 0.001F) return;

        TubePath trunk = new TubePath(
                new Vec3(0.0D, -0.22D, 0.0D),
                new Vec3(-0.48D, 2.35D, 0.28D),
                new Vec3(0.88D, 5.25D, -0.42D),
                new Vec3(0.12D, 8.9D, 0.18D),
                0.76D, 0.0F, phase, 0x344CC8, 0x48E5FF);

        TubePath left = branch(trunk, 0.43D, time,
                new Vec3(-0.72D, 0.74D, 0.18D), new Vec3(-2.05D, 1.55D, 0.58D),
                new Vec3(-3.38D, 2.50D, 0.92D), 0.43D, 0.43F, phase + 0.9F,
                0x3F55D8, 0xBB76FF);
        TubePath right = branch(trunk, 0.57D, time,
                new Vec3(0.74D, 0.52D, -0.30D), new Vec3(2.00D, 1.20D, -0.72D),
                new Vec3(3.45D, 2.18D, -1.14D), 0.40D, 0.57F, phase + 2.1F,
                0x287BD8, 0xFF77D2);
        TubePath rear = branch(trunk, 0.69D, time,
                new Vec3(-0.22D, 0.76D, -0.45D), new Vec3(-0.92D, 1.62D, -1.35D),
                new Vec3(-1.42D, 2.35D, -2.10D), 0.33D, 0.69F, phase + 3.0F,
                0x5745B8, 0x70E9FF);
        TubePath front = branch(trunk, 0.77D, time,
                new Vec3(0.30D, 0.58D, 0.45D), new Vec3(1.18D, 1.26D, 1.55D),
                new Vec3(2.02D, 1.93D, 2.46D), 0.30D, 0.77F, phase + 4.2F,
                0x7845B9, 0xFFA0D9);
        TubePath[] paths = {trunk, left, right, rear, front};

        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource buffers = VfxBufferSource.get();

        RenderType glowType = VfxRenderTypes.anomalyQuadsOnParticlesTarget();
        VertexConsumer glow = buffers.getBuffer(glowType);
        for (TubePath path : paths) {
            float visible = reveal(path, growth);
            if (visible > 0.001F) {
                drawTube(glow, pose, path, visible, time, root, camera,
                        2.05D, path.startColor, path.endColor, 0.105F * fade);
            }
        }
        buffers.endBatch(glowType);

        RenderType bodyType = VfxRenderTypes.colorQuadsOnParticlesTarget();
        VertexConsumer body = buffers.getBuffer(bodyType);
        for (TubePath path : paths) {
            float visible = reveal(path, growth);
            if (visible > 0.001F) {
                drawTube(body, pose, path, visible, time, root, camera,
                        1.0D, path.startColor, path.endColor, 0.88F * fade);
            }
        }
        buffers.endBatch(bodyType);

        RenderType coreType = VfxRenderTypes.anomalyQuadsOnParticlesTarget();
        VertexConsumer core = buffers.getBuffer(coreType);
        for (TubePath path : paths) {
            float visible = reveal(path, growth);
            if (visible > 0.001F) {
                drawTube(core, pose, path, visible, time, root, camera,
                        0.22D, 0xBFF8FF, 0xFFE9FF, 0.92F * fade);
            }
        }
        buffers.endBatch(coreType);
    }

    private static TubePath branch(
            TubePath trunk, double attach, float time, Vec3 firstControl,
            Vec3 secondControl, Vec3 end, double radius, float revealStart,
            float phase, int startColor, int endColor
    ) {
        Vec3 start = centerAt(trunk, attach, time);
        return new TubePath(start, start.add(firstControl), start.add(secondControl),
                start.add(end), radius, revealStart, phase, startColor, endColor);
    }

    private static float reveal(TubePath path, float growth) {
        if (path.revealStart <= 0.0F) return growth;
        return clamp((growth - path.revealStart) / (1.0F - path.revealStart));
    }

    private static void drawTube(
            VertexConsumer vertices, PoseStack.Pose pose, TubePath path,
            float visibleProgress, float time, Vec3 root, Vec3 camera,
            double radiusScale, int startColor, int endColor, float alpha
    ) {
        int segmentCount = Math.max(2, (int) Math.ceil(SEGMENTS * visibleProgress));
        for (int segment = 0; segment < segmentCount; segment++) {
            double u0 = visibleProgress * segment / segmentCount;
            double u1 = visibleProgress * (segment + 1) / segmentCount;
            Vec3 center0 = root.add(centerAt(path, u0, time));
            Vec3 center1 = root.add(centerAt(path, u1, time));
            Vec3 tangent0 = tangentAt(path, u0, time);
            Vec3 tangent1 = tangentAt(path, u1, time);
            Vec3 side0 = perpendicular(tangent0);
            Vec3 side1 = perpendicular(tangent1);
            Vec3 depth0 = tangent0.cross(side0).normalize();
            Vec3 depth1 = tangent1.cross(side1).normalize();
            double radius0 = tubeRadius(path, u0, time, radiusScale);
            double radius1 = tubeRadius(path, u1, time, radiusScale);
            int color = blendColor(startColor, endColor, (float) ((u0 + u1) * 0.5D));

            for (int side = 0; side < SIDES; side++) {
                double angle0 = Math.PI * 2.0D * side / SIDES;
                double angle1 = Math.PI * 2.0D * (side + 1) / SIDES;
                Vec3 p00 = surfacePoint(center0, side0, depth0, radius0, angle0, u0, time, path.phase);
                Vec3 p01 = surfacePoint(center0, side0, depth0, radius0, angle1, u0, time, path.phase);
                Vec3 p11 = surfacePoint(center1, side1, depth1, radius1, angle1, u1, time, path.phase);
                Vec3 p10 = surfacePoint(center1, side1, depth1, radius1, angle0, u1, time, path.phase);
                Vec3 v00 = p00.subtract(camera);
                Vec3 v01 = p01.subtract(camera);
                Vec3 v11 = p11.subtract(camera);
                Vec3 v10 = p10.subtract(camera);
                VfxGeometry.quad(vertices, pose,
                        v00.x, v00.y, v00.z, v01.x, v01.y, v01.z,
                        v11.x, v11.y, v11.z, v10.x, v10.y, v10.z, color, alpha);
            }
        }
    }

    private static double tubeRadius(TubePath path, double progress, float time, double scale) {
        double taper = 0.18D + 0.82D * Math.pow(1.0D - progress, 0.72D);
        double pulse = 1.0D + 0.13D * Math.sin(time * 0.15D - progress * 10.8D + path.phase);
        return path.radius * scale * taper * pulse;
    }

    private static Vec3 surfacePoint(
            Vec3 center, Vec3 side, Vec3 depth, double radius,
            double angle, double progress, float time, float phase
    ) {
        double ripple = 1.0D + 0.075D
                * Math.sin(time * 0.17D - progress * 12.0D + phase + angle * 2.0D);
        return center.add(side.scale(Math.cos(angle) * radius * ripple))
                .add(depth.scale(Math.sin(angle) * radius * ripple));
    }

    /** El centro de la curva se desplaza lateralmente mediante ondas que avanzan hacia la punta. */
    private static Vec3 centerAt(TubePath path, double progress, float time) {
        double u = clamp(progress);
        Vec3 base = bezier(path, u);
        Vec3 tangent = bezierTangent(path, u).normalize();
        Vec3 side = perpendicular(tangent);
        Vec3 depth = tangent.cross(side).normalize();
        double envelope = Math.sin(u * Math.PI * 0.5D);
        double waveA = Math.sin(time * 0.115D - u * 8.6D + path.phase);
        double waveB = Math.sin(time * 0.074D - u * 5.3D + path.phase * 1.7D);
        double waveDepth = Math.sin(time * 0.092D - u * 7.2D + path.phase * 0.63D);
        return base.add(side.scale(envelope * (waveA * 0.39D + waveB * 0.13D)))
                .add(depth.scale(envelope * waveDepth * 0.22D));
    }

    private static Vec3 tangentAt(TubePath path, double progress, float time) {
        double before = Math.max(0.0D, progress - 0.006D);
        double after = Math.min(1.0D, progress + 0.006D);
        Vec3 tangent = centerAt(path, after, time).subtract(centerAt(path, before, time));
        return tangent.lengthSqr() < 1.0E-8D
                ? new Vec3(0.0D, 1.0D, 0.0D) : tangent.normalize();
    }

    private static Vec3 perpendicular(Vec3 tangent) {
        Vec3 reference = Math.abs(tangent.y) < 0.92D
                ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 side = tangent.cross(reference);
        if (side.lengthSqr() < 1.0E-8D) {
            side = tangent.cross(new Vec3(0.0D, 0.0D, 1.0D));
        }
        return side.normalize();
    }

    private static Vec3 bezier(TubePath path, double t) {
        double inverse = 1.0D - t;
        return path.start.scale(inverse * inverse * inverse)
                .add(path.control1.scale(3.0D * inverse * inverse * t))
                .add(path.control2.scale(3.0D * inverse * t * t))
                .add(path.end.scale(t * t * t));
    }

    private static Vec3 bezierTangent(TubePath path, double t) {
        double inverse = 1.0D - t;
        return path.control1.subtract(path.start).scale(3.0D * inverse * inverse)
                .add(path.control2.subtract(path.control1).scale(6.0D * inverse * t))
                .add(path.end.subtract(path.control2).scale(3.0D * t * t));
    }

    private static int blendColor(int from, int to, float amount) {
        float t = clamp(amount);
        int red = Math.round(((from >> 16) & 0xFF) * (1.0F - t) + ((to >> 16) & 0xFF) * t);
        int green = Math.round(((from >> 8) & 0xFF) * (1.0F - t) + ((to >> 8) & 0xFF) * t);
        int blue = Math.round((from & 0xFF) * (1.0F - t) + (to & 0xFF) * t);
        return (red << 16) | (green << 8) | blue;
    }

    private static Vec3 resolveGroundPosition(Level level, Vec3 requested) {
        int x = (int) Math.floor(requested.x);
        int z = (int) Math.floor(requested.z);
        BlockPos sample = BlockPos.containing(requested.x, requested.y, requested.z);
        if (level.hasChunkAt(sample)) {
            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(surfaceY - requested.y) <= 8.0D) {
                return new Vec3(requested.x, surfaceY + 0.035D, requested.z);
            }
        }
        return requested.add(0.0D, 0.035D, 0.0D);
    }

    private static float smoothStep(float value) {
        return value * value * (3.0F - 2.0F * value);
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static double clamp(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private record TubePath(
            Vec3 start, Vec3 control1, Vec3 control2, Vec3 end,
            double radius, float revealStart, float phase, int startColor, int endColor
    ) {
    }
}
