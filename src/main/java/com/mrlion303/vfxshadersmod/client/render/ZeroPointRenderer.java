package com.mrlion303.vfxshadersmod.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import com.mrlion303.vfxshadersmod.client.shader.VfxShaderLibrary;
import com.mrlion303.vfxshadersmod.network.VfxCommandPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.slf4j.Logger;

/** Compone luz y transparencia sobre el mundo. Nunca lee del framebuffer de destino. */
public final class ZeroPointRenderer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final ResourceLocation dimension;
    private final Vec3 origin;
    private final float radius;
    private final long startTick;
    private final boolean overload;
    private final boolean flash;
    private final int mode;
    private long stopTick = -1;
    private static TextureTarget depthCopy;
    private boolean failed;

    private ZeroPointRenderer(VfxCommandPacket packet, long startTick) {
        dimension = packet.dimension();
        origin = packet.position();
        radius = packet.diameter() * 0.5F;
        this.startTick = startTick;
        overload = packet.effect().startsWith("sobrecarga");
        flash = !packet.effect().endsWith("_suave");
        mode = switch (packet.effect()) {
            case "pulso1" -> 1;
            case "pulso2" -> 2;
            case "pulso3" -> 3;
            case "explosion" -> 4;
            case "explosion_sin_apagon" -> 5;
            default -> 0;
        };
    }

    public static ZeroPointRenderer fromPacket(VfxCommandPacket packet) {
        if (!Float.isFinite(packet.diameter()) || packet.diameter() < 16 || packet.diameter() > 256) return null;
        if (!Double.isFinite(packet.x()) || !Double.isFinite(packet.y()) || !Double.isFinite(packet.z())) return null;
        try {
            return switch (packet.effect()) {
                case "normal", "normal_suave", "sobrecarga", "sobrecarga_suave",
                     "pulso1", "pulso2", "pulso3", "explosion", "explosion_sin_apagon" ->
                        new ZeroPointRenderer(packet, Long.parseLong(packet.option()));
                default -> null;
            };
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public boolean inLevel(Level level) {
        return level != null && (dimension.equals(VfxCommandPacket.GLOBAL)
                || dimension.equals(level.dimension().location()));
    }

    public void fade(long now) {
        if (stopTick < 0) stopTick = now;
    }

    private boolean explosion() {
        return mode == 4 || mode == 5;
    }

    public boolean finished(long now) {
        return (stopTick >= 0 && now - stopTick >= 12)
                || (mode != 0 && now - startTick >= (explosion() ? 340 : 102));
    }

    public static void beginFrame() {
        copied = false;
    }

    private static boolean copied;

    public void render(RenderLevelStageEvent event) {
        if (failed || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        Minecraft mc = Minecraft.getInstance();
        ShaderInstance shader = explosion() ? VfxShaderLibrary.zeroExplosion() : VfxShaderLibrary.zeroPoint();
        if (!inLevel(mc.level) || shader == null) return;
        RenderTarget main = mc.getMainRenderTarget();
        if (main.width <= 0 || main.height <= 0 || main.getDepthTextureId() <= 0) return;

        Vec3 relative = origin.subtract(event.getCamera().getPosition());
        float reach = Math.max(320, radius * 6);
        if (!explosion() && relative.lengthSqr() >= reach * reach) return;
        ZeroPointTimeline phase = ZeroPointTimeline.sample(
                mc.level.getGameTime() - startTick, event.getPartialTick(), overload, flash);
        float age = Math.max(0, mc.level.getGameTime() - startTick + event.getPartialTick()) / 20.0F;
        float opacity = mode == 0 ? Math.min(1, age * 2) : 1;
        if (stopTick >= 0) opacity *= Math.max(0, 1 - (mc.level.getGameTime() - stopTick + event.getPartialTick()) / 12);
        if (mode >= 1 && mode <= 3) phase = new ZeroPointTimeline(age + (mode == 1 ? .25F : mode == 2 ? 5.25F : 13.25F),
                age, 0, 0, 0);
        int texture = RenderSystem.getShaderTexture(0);
        ShaderInstance previous = RenderSystem.getShader();
        try {
            // Copiar solo la profundidad evita muestrear una textura unida al framebuffer activo.
            if (depthCopy == null || depthCopy.isStencilEnabled() != main.isStencilEnabled()) {
                releaseTarget();
                depthCopy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
                if (main.isStencilEnabled()) depthCopy.enableStencil();
            } else if (depthCopy.width != main.width || depthCopy.height != main.height) {
                depthCopy.resize(main.width, main.height, Minecraft.ON_OSX);
            }
            if (!copied) {
                depthCopy.copyDepthFrom(main);
                copied = true;
            }
            main.bindWrite(true);

            // En AFTER_LEVEL de Forge 1.20.1 el PoseStack lleva la proyección, no la vista.
            Matrix4f inverse = new Matrix4f(RenderSystem.getInverseViewRotationMatrix())
                    .mul(new Matrix4f(event.getProjectionMatrix()).invert());
            // La tercera columna da el ojo en coordenadas homogéneas, incluido el balanceo.
            Vector4f eye = inverse.getColumn(2, new Vector4f());
            if (Math.abs(eye.w) < 1.0E-6F) return;
            eye.div(eye.w);
            inverse.translateLocal(-eye.x, -eye.y, -eye.z);
            shader.safeGetUniform("ClipToWorld").set(inverse);
            shader.safeGetUniform("CenterRadius").set((float) (relative.x - eye.x),
                    (float) (relative.y - eye.y), (float) (relative.z - eye.z), radius);
            shader.safeGetUniform("Phase").set(phase.time(), phase.pulseAge(), phase.charge(), phase.dome());
            shader.safeGetUniform("Flash").set(phase.flash());
            shader.safeGetUniform("Control").set((float) mode, opacity, age);

            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, depthCopy.getDepthTextureId());
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
            BufferBuilder builder = Tesselator.getInstance().getBuilder();
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            builder.vertex(-1, -1, 0).uv(0, 0).endVertex();
            builder.vertex( 1, -1, 0).uv(1, 0).endVertex();
            builder.vertex( 1,  1, 0).uv(1, 1).endVertex();
            builder.vertex(-1,  1, 0).uv(0, 1).endVertex();
            BufferUploader.drawWithShader(builder.end());
        } catch (RuntimeException exception) {
            failed = true;
            LOGGER.error("Error al dibujar el Punto Cero. Se suspende hasta la siguiente activación.", exception);
        } finally {
            main.bindWrite(true);
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShader(() -> previous);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    public static void releaseTarget() {
        if (depthCopy != null) depthCopy.destroyBuffers();
        depthCopy = null;
    }
}
