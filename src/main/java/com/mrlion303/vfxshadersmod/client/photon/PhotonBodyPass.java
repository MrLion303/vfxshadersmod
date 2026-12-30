package com.mrlion303.vfxshadersmod.client.photon;

import com.lowdragmc.photon.client.gameobject.particle.TileParticle;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mrlion303.vfxshadersmod.client.render.VfxBufferSource;
import com.mrlion303.vfxshadersmod.client.render.VfxRenderTypes;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/**
 * Respaldo del cuerpo de las partículas con bloom al relanzar un preset.
 * Consume los vértices de Photon, sin volver a emitir ni simular partículas.
 */
final class PhotonBodyPass implements VertexConsumer, AutoCloseable {
    private final RenderLevelStageEvent event;
    private VertexConsumer sink;
    private int count;
    private double x, y, z;
    private int r = 255, g = 255, b = 255, a = 255;

    PhotonBodyPass(RenderLevelStageEvent event) { this.event = event; }
    boolean full() { return count >= 8192; }

    void draw(TileParticle tile) {
        if (sink == null) sink = VfxBufferSource.get().getBuffer(VfxRenderTypes.colorQuadsOnParticlesTarget());
        tile.render(this, event.getCamera(), event.getPartialTick());
        count++;
    }

    public VertexConsumer vertex(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    public VertexConsumer color(int r, int g, int b, int a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        return this;
    }

    public void endVertex() {
        sink.vertex(event.getPoseStack().last().pose(), (float)x, (float)y, (float)z)
                .color(r, g, b, a).endVertex();
    }

    public VertexConsumer uv(float u, float v) { return this; }
    public VertexConsumer overlayCoords(int u, int v) { return this; }
    public VertexConsumer uv2(int u, int v) { return this; }
    public VertexConsumer normal(float x, float y, float z) { return this; }
    public void defaultColor(int r, int g, int b, int a) { color(r,g,b,a); }
    public void unsetDefaultColor() {}

    @Override
    public void close() {
        if (sink != null) VfxBufferSource.get().endBatch(VfxRenderTypes.colorQuadsOnParticlesTarget());
    }
}
