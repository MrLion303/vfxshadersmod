package com.mrlion303.vfxshadersmod.network;

import com.mrlion303.vfxshadersmod.VfxShadersMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Canal para sincronizar las órdenes de VFX y los recorridos de cámara. */
public final class VfxNetwork {
    private static final String PROTOCOL_VERSION = "7";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(VfxShadersMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static boolean registered;

    private VfxNetwork() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }

        CHANNEL.registerMessage(
                0,
                VfxCommandPacket.class,
                VfxCommandPacket::encode,
                VfxCommandPacket::decode,
                VfxCommandPacket::handle,
                Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                1,
                VfxCameraCinematicPacket.class,
                VfxCameraCinematicPacket::encode,
                VfxCameraCinematicPacket::decode,
                VfxCameraCinematicPacket::handle,
                Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(2, TeleportFlashPacket.class, TeleportFlashPacket::encode,
                TeleportFlashPacket::decode, TeleportFlashPacket::handle,
                Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(3, SpectrumPacket.class, SpectrumPacket::encode,
                SpectrumPacket::decode, SpectrumPacket::handle, Optional.empty());
        registered = true;
    }

    /** Margen común de dos ticks para que los clientes preparen la misma orden. */
    public static long cueTick(ServerLevel level) {
        return level.getGameTime() + 2L;
    }

    public static void broadcastCue(ServerLevel level, VfxCommandPacket packet) {
        broadcast(packet.at(cueTick(level)));
    }

    public static void broadcast(Object packet) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), packet);
    }

    public static void sendToDimension(ServerLevel level, VfxCommandPacket packet) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), packet);
    }
}
