package com.mrlion303.vfxshadersmod.client.effect;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mrlion303.vfxshadersmod.VfxShadersMod;
import com.mrlion303.vfxshadersmod.ConcertStage;
import com.mrlion303.vfxshadersmod.client.ConcertAudio;
import com.mrlion303.vfxshadersmod.client.shader.VfxShaderLibrary;
import com.mrlion303.vfxshadersmod.core.effect.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Un pase sobre el cielo existente y un baño de luz opcional al acabar el mundo. */
public final class ConcertLayers implements VfxEffect {
    private static final Map<String, String> NAMES = Map.of(
            "music_horizon_bars", "Ecualizador del horizonte",
            "music_sync_bars", "Ecualizador global de sonido",
            "oscilloscope", "Ondas y figura de Lissajous",
            "milkdrop", "Espiral de luz",
            "starfield", "Lluvia estelar desde el cenit",
            "starsspeed", "Estelas de este a oeste",
            "cloud_vortex", "Vórtice solar",
            "rainbow_sky", "Cielo arcoíris",
            "galactic_sky", "Vía Láctea");
    private static final Map<String, ConcertLayers> LAYERS = new HashMap<>();
    private static int trailColor = 0xFFFFFF;
    private final EffectId id;
    private final String name;
    private double baseY = Double.NaN;
    private boolean active;
    private float opacity;

    private ConcertLayers(String name, EffectId id) {
        this.name = name;
        this.id = id;
    }

    public static boolean supports(String name) { return NAMES.containsKey(name); }

    public static void register() {
        NAMES.forEach((name, title) -> {
            EffectId id = EffectId.of(VfxShadersMod.MOD_ID, name);
            EffectRegistry.register(id, title, title, VfxEffectCategory.ENVIRONMENT, () -> new ConcertLayers(name, id));
        });
    }

    public static void configureColor(int rgb) { trailColor = rgb; }
    public void position(Vec3 origin) {
        if (origin != null) baseY = origin.y;
    }
    public EffectId id() { return id; }
    public void tick(EffectContext context) {}

    public void onStart(EffectContext context) {
        if (ConcertStage.EFFECTS.contains(name) && !Double.isFinite(baseY)) {
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            baseY = level.getMinBuildHeight();
        }
        ConcertLayers previous = LAYERS.put(name, this);
        if (previous != null) opacity = previous.opacity;
        active = true;
    }

    public void onStop(EffectContext context) { active = false; }

    public static void tickLayers(Minecraft mc) {
        LAYERS.values().removeIf(layer -> {
            layer.opacity = Math.max(0, Math.min(1, layer.opacity + (layer.active ? .0625F : -.0625F)));
            return !layer.active && layer.opacity <= 0;
        });
    }

    public static void clear() { LAYERS.clear(); trailColor = 0xFFFFFF; }

    private static float amount(String name) {
        ConcertLayers l = LAYERS.get(name);
        if (l == null) return 0;
        float v = l.opacity;
        return v * v * (3 - 2 * v);
    }

    private static void horizon(ShaderInstance shader, String uniform, String name, double eyeY) {
        var layer = LAYERS.get(name);
        if (layer != null) shader.safeGetUniform(uniform).set(ConcertStage.offset(eyeY, layer.baseY));
    }

    public static void render(RenderLevelStageEvent event) {
        boolean tint = event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL;
        if (LAYERS.isEmpty() || (!tint && event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY)) return;
        var level = Minecraft.getInstance().level;
        ShaderInstance shader = VfxShaderLibrary.concert();
        if (level == null || shader == null) return;
        float bars = amount("music_horizon_bars"), sync = amount("music_sync_bars");
        float osc = amount("oscilloscope"), milk = amount("milkdrop"), stars = amount("starfield");
        if (tint && bars + sync + osc + milk + stars == 0) return;
        double eyeY = event.getCamera().getPosition().y;
        float clock = ((level.getGameTime() % 72000) + event.getPartialTick()) / 20;
        shader.safeGetUniform("ClipToWorld").set(new Matrix4f(RenderSystem.getInverseViewRotationMatrix())
                .mul(new Matrix4f(event.getProjectionMatrix()).invert()));
        shader.safeGetUniform("Shows").set(bars, sync, osc, milk);
        shader.safeGetUniform("Sky").set(stars, amount("starsspeed"), amount("cloud_vortex"), amount("galactic_sky"));
        shader.safeGetUniform("Params").set(clock, tint ? 1F : 0F);
        if (!tint) {
            horizon(shader, "BaseBars", "music_horizon_bars", eyeY);
            horizon(shader, "BaseSync", "music_sync_bars", eyeY);
            horizon(shader, "BaseScope", "oscilloscope", eyeY);
            horizon(shader, "BaseMilk", "milkdrop", eyeY);
            horizon(shader, "BaseField", "starfield", eyeY);
        }
        shader.safeGetUniform("TrailColor").set(((trailColor >> 16) & 255) / 255F,
                ((trailColor >> 8) & 255) / 255F, (trailColor & 255) / 255F, amount("rainbow_sky"));
        ConcertAudio.uniforms(shader);
        ShaderInstance previous = RenderSystem.getShader();
        try {
            RenderSystem.setShader(() -> shader);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            b.vertex(-1,-1,0).uv(0,0).endVertex();
            b.vertex( 1,-1,0).uv(1,0).endVertex();
            b.vertex( 1, 1,0).uv(1,1).endVertex();
            b.vertex(-1, 1,0).uv(0,1).endVertex();
            BufferUploader.drawWithShader(b.end());
        } finally {
            RenderSystem.setShader(() -> previous);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }
}
