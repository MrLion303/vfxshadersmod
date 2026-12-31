package com.mrlion303.vfxshadersmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mrlion303.vfxshadersmod.client.render.VfxBufferSource;
import com.mrlion303.vfxshadersmod.client.render.VfxGeometry;
import com.mrlion303.vfxshadersmod.client.render.VfxRenderTypes;
import com.mrlion303.vfxshadersmod.network.TeleportFlashPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** La malla se captura una sola vez y nunca se añade una entidad fantasma al mundo. */
public final class TeleportStars {
    private static final List<Trace> TRACES = new ArrayList<>();
    private record Edge(Vec3 a, Vec3 b) {}
    private record Trace(TeleportFlashPacket data, Set<Edge> edges, Set<Vec3> points, long start) {}

    private TeleportStars() {}
    public static void clear() { TRACES.clear(); }

    public static void start(TeleportFlashPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (TRACES.size() >= 96) TRACES.remove(0);
        Mesh mesh = new Mesh();
        try {
            Entity entity = mc.level.getEntity(p.entityId());
            if (entity == null || !entity.getUUID().equals(p.uuid())) {
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(p.type());
                entity = type == EntityType.PLAYER ? mc.player : type.create(mc.level);
            }
            if (entity != null) {
                // También admite modelos ajenos al mod que emitan vértices convencionales.
                mc.getEntityRenderDispatcher().getRenderer(entity).render(entity, p.yaw(), 1,
                        new PoseStack(), type -> mesh, LightTexture.FULL_BRIGHT);
            }
        } catch (RuntimeException ignored) {
            // Algunos renderizadores necesitan un buffer nativo o una entidad ya cargada.
        }
        if (mesh.edges.size() < 4) mesh.outline(p.width(), p.height());
        // Un paquete atrasado no debe consumir todo el destello antes de dibujarlo.
        long now = mc.level.getGameTime();
        long start = Math.max(now - 2, Math.min(now, p.tick()));
        TRACES.add(new Trace(p, mesh.edges, mesh.points, start));
    }

    private static final class Mesh implements VertexConsumer {
        final Set<Edge> edges = new LinkedHashSet<>();
        final Set<Vec3> points = new LinkedHashSet<>();
        final Vec3[] face = new Vec3[4];
        int index;
        Vec3 point;

        public VertexConsumer vertex(double x, double y, double z) {
            point = new Vec3(x,y,z);
            return this;
        }
        public VertexConsumer color(int r, int g, int b, int a) { return this; }
        public VertexConsumer uv(float u, float v) { return this; }
        public VertexConsumer overlayCoords(int u, int v) { return this; }
        public VertexConsumer uv2(int u, int v) { return this; }
        public VertexConsumer normal(float x, float y, float z) { return this; }
        public void defaultColor(int r, int g, int b, int a) {}
        public void unsetDefaultColor() {}

        public void endVertex() {
            if (point == null || edges.size() >= 360 || !Double.isFinite(point.lengthSqr())) return;
            face[index++] = point;
            if (index < 4) return;
            index = 0;
            for (int i = 0; i < 4; i++) connect(face[i], face[(i + 1) % 4]);
            connect(face[0], face[2]);
        }

        private void connect(Vec3 a, Vec3 b) {
            if (a.distanceToSqr(b) < .0004 || edges.contains(new Edge(b,a))) return;
            edges.add(new Edge(a,b));
            points.add(a);
            points.add(b);
        }

        void outline(float width, float height) {
            for (int i = 0; i < 14; i++) {
                double a = Math.PI * i / 7;
                Vec3 side = new Vec3(width * .5 * Math.cos(a), height*.5, width * .5 * Math.sin(a));
                connect(new Vec3(0, height, 0), side);
                connect(side, Vec3.ZERO);
            }
        }
    }

    public static void render(RenderLevelStageEvent event) {
        if (TRACES.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        TRACES.removeIf(trace -> level.getGameTime() - trace.start() >= 26);
        if (TRACES.isEmpty()) return;
        var buffers = VfxBufferSource.get();
        var type = VfxRenderTypes.additiveQuadsOnParticlesTarget();
        var brush = new Brush(buffers.getBuffer(type), event.getPoseStack().last(),
                new Vec3(event.getCamera().getLeftVector()).scale(-1), new Vec3(event.getCamera().getUpVector()));
        Vec3 camera = event.getCamera().getPosition();
        for (Trace trace : TRACES) {
            var p = trace.data;
            float age = Math.max(0, level.getGameTime() - trace.start() + event.getPartialTick());
            float fade = Mth.clamp(1 - age / 26, 0, 1);
            Vec3 origin = p.from().subtract(camera);
            Vec3 from = origin.add(0, p.height()*.55, 0);
            Vec3 to = p.to().subtract(camera).add(0, p.height()*.55, 0);
            double size = Mth.clamp(p.height()*.5, .34, 4);
            if (origin.lengthSqr() < 256*256) {
                for (Edge e : trace.edges) {
                    brush.beam(origin.add(e.a), origin.add(e.b), .005 * size, 0x50DFFF, fade*.64F);
                }
                int i = 0;
                for (Vec3 v : trace.points) {
                    double r = size * (.021 + .013 * Math.sin(i++ * 14 + age*.43));
                    brush.star(origin.add(v), r, 0xB1F7FF, fade);
                }
            }
            if (age < 11) {
                float k = Math.min(1, (11-age)/7);
                brush.beam(from,to,.125*size,0x4668FF,.29F*k);
                brush.beam(from,to,.043*size,0x45DCFF,.92F*k);
                brush.beam(from,to,.012*size,0xFFFFFF,k);
                for (int i = 0; i < 32; i++) {
                    double u = (i/32.0 + age*.125) % 1.0;
                    Vec3 spark = from.lerp(to,u).add(0,.093*Math.sin(17*u+age),.084*Math.cos(27*u));
                    brush.star(spark,.021*size,0xABEFFF,k);
                }
            }
            if (age < 10 && to.lengthSqr() < 256*256) {
                float k = 1-age*.1F;
                // El destello a la altura del pecho queda debajo de los ojos en primera persona.
                var viewer = event.getCamera().getEntity();
                if (viewer != null && !event.getCamera().isDetached() && viewer.getUUID().equals(p.uuid())
                        && to.lengthSqr() < 9) {
                    Vec3 forward = new Vec3(event.getCamera().getLookVector()).scale(.52);
                    for (int i = 0; i < 44; i++) {
                        double angle = i * 2.39996 + age * .09;
                        double radius = (.055 + .28 * i / 44.) * (1. + age * .12);
                        Vec3 star = forward.add(brush.right.scale(radius * Math.cos(angle)))
                                .add(brush.up.scale(radius * Math.sin(angle)));
                        brush.star(star, (.002 + .002 * (i % 3)) * k,
                                i % 3 == 0 ? 0xB39AFF : 0x80EFFF, k * .86F);
                    }
                }
                brush.star(to, size*.49*k, 0xC4FAFF, k);
                brush.beam(to.add(brush.right.scale(-size*1.6)),to.add(brush.right.scale(size*1.6)),
                        size*.035*k,0xF8FCFF,k);
                for (int i = 0; i < 100; i++) {
                    double u=i/100., r=size*(.16+u)*(.46+age*.107);
                    double a=i*Math.PI + 6*u + age*.28 + Math.sin(i*17)*.23;
                    Vec3 star = to.add(r*Math.cos(a), r*.44*Math.sin(a+.6)+.19*Math.cos(21*i), r*Math.sin(a));
                    brush.star(star, size*(.019+.03*k), i%3==0?0xBC72FF:0x72DFFF,k);
                }
            }
        }
        buffers.endBatch(type);
    }

    private record Brush(VertexConsumer sink, PoseStack.Pose pose, Vec3 right, Vec3 up) {
        void star(Vec3 p, double r, int color, float alpha) {
            Vec3 x=right.scale(r), y=up.scale(r);
            quad(p.subtract(x.scale(2.6)),p.subtract(y.scale(2.6)),p.add(x.scale(2.6)),p.add(y.scale(2.6)),color,alpha*.21F);
            quad(p.subtract(x),p.subtract(y),p.add(x),p.add(y),color,alpha);
        }
        void beam(Vec3 a, Vec3 b, double width, int color, float alpha) {
            Vec3 n=b.subtract(a).cross(a).normalize().scale(width);
            quad(a.add(n),a.subtract(n),b.subtract(n),b.add(n),color,alpha);
        }
        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float alpha) {
            VfxGeometry.quad(sink,pose,a.x,a.y,a.z,b.x,b.y,b.z,c.x,c.y,c.z,d.x,d.y,d.z,rgb,alpha);
        }
    }
}
