package com.mrlion303.vfxshadersmod.client;

import com.mrlion303.vfxshadersmod.VfxShadersMod;
import com.mrlion303.vfxshadersmod.client.photon.PhotonEffectBridge;
import com.mrlion303.vfxshadersmod.client.effect.ConcertLayers;
import net.minecraftforge.client.event.sound.PlayStreamingSourceEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Eventos que solo existen en el cliente. */
@Mod.EventBusSubscriber(
        modid = VfxShadersMod.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT
)
public final class ClientVfxEvents {
    private ClientVfxEvents() {
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        ClientVfxCatalog.registerDefaults();
        ClientVfxCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onLocalSoundStarted(PlaySoundSourceEvent event) {
        ConcertAudio.sound(event.getSound(), false);
    }

    @SubscribeEvent
    public static void onStreamingSound(PlayStreamingSourceEvent event) {
        ConcertAudio.sound(event.getSound(), true);
    }

    @SubscribeEvent
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        if (event.getEntity() instanceof LocalPlayer && ClientPlayerMovementLock.isFrozen()) {
            event.getInput().forwardImpulse = 0.0F;
            event.getInput().leftImpulse = 0.0F;
            event.getInput().jumping = false;
            event.getInput().shiftKeyDown = false;
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof LocalPlayer player) {
            ClientPlayerMovementEffects.tick(player);
            ClientPlayerMovementLock.tick(player);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            ClientVfxCameraController.reset();
            ClientVfxManager.clear();
        } else {
            ClientVfxNetworkHandler.runDue(minecraft.level.getGameTime());
            ClientVfxCameraController.tick(minecraft.player);
            ConcertAudio.tick(minecraft);
            ConcertLayers.tickLayers(minecraft);
            ClientVfxManager.tick(minecraft.level);
            ClientVfxEventEffects.tick(minecraft.level);
            ClientPlayerVfxRenderer.tick(minecraft.level);
            PhotonEffectBridge.tickOneShots();
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        ClientVfxCameraController.applyCameraAngles(event);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (ClientVfxCameraController.shouldHideHand()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderLevel(RenderLevelStageEvent event) {
        ConcertLayers.render(event);
        ClientVfxManager.render(event);
        TeleportStars.render(event);
        PhotonEffectBridge.renderCores(event);
        ClientVfxEventEffects.render(event);
        ClientPlayerVfxRenderer.render(event);
        // La lente antigua copiaba la pantalla completa y podía dejar el framebuffer negro.
        // El agujero negro ahora usa una superficie local y no procesa toda la imagen.
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientVfxNetworkHandler.clear();
        ClientPlayerMovementLock.clear();
        ClientVfxEventEffects.clear();
        ClientPlayerVfxRenderer.clear();
        ClientVfxCameraController.reset();
        PhotonEffectBridge.clearOneShots();
        ClientVfxManager.clear();
        ConcertLayers.clear();
        ConcertAudio.clear();
        TeleportStars.clear();
        PhotonEffectBridge.clearAllRuntimes();
    }
}
