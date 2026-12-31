package com.mrlion303.vfxshadersmod.network;

import com.mrlion303.vfxshadersmod.client.ClientVfxCameraController;
import com.mrlion303.vfxshadersmod.client.ClientVfxNetworkHandler;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Envía a cada cliente la trayectoria completa de una cámara simulada. */
public record VfxCameraCinematicPacket(String name, List<VfxCameraFrame> frames, int fadeInTicks, long startTick) {
    public static final int MAX_FRAMES = 6001;
    public static final int MAX_FADE_IN_TICKS = 600;

    public VfxCameraCinematicPacket {
        if (name == null || name.length() > 32) {
            throw new IllegalArgumentException("Nombre de cinemática inválido.");
        }
        if (frames == null || frames.size() < 2 || frames.size() > MAX_FRAMES) {
            throw new IllegalArgumentException("Cantidad de muestras de cámara inválida.");
        }
        if (fadeInTicks < 0 || fadeInTicks > MAX_FADE_IN_TICKS) {
            throw new IllegalArgumentException("Duración de entrada de cámara inválida.");
        }
        frames = List.copyOf(frames);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(name, 32);
        buffer.writeVarInt(fadeInTicks);
        buffer.writeLong(startTick);
        buffer.writeVarInt(frames.size());
        for (VfxCameraFrame frame : frames) {
            buffer.writeDouble(frame.x());
            buffer.writeDouble(frame.y());
            buffer.writeDouble(frame.z());
            buffer.writeFloat(frame.yaw());
            buffer.writeFloat(frame.pitch());
        }
    }

    public static VfxCameraCinematicPacket decode(FriendlyByteBuf buffer) {
        String name = buffer.readUtf(32);
        int fadeInTicks = buffer.readVarInt();
        long startTick = buffer.readLong();
        if (fadeInTicks < 0 || fadeInTicks > MAX_FADE_IN_TICKS) {
            throw new DecoderException("Duración de entrada de cámara fuera de rango: " + fadeInTicks);
        }
        int count = buffer.readVarInt();
        if (count < 2 || count > MAX_FRAMES) {
            throw new DecoderException("Cantidad de muestras de cámara fuera de rango: " + count);
        }

        List<VfxCameraFrame> frames = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            frames.add(new VfxCameraFrame(
                    buffer.readDouble(),
                    buffer.readDouble(),
                    buffer.readDouble(),
                    buffer.readFloat(),
                    buffer.readFloat()
            ));
        }
        return new VfxCameraCinematicPacket(name, frames, fadeInTicks, startTick);
    }

    public static void handle(
            VfxCameraCinematicPacket packet,
            Supplier<NetworkEvent.Context> contextSupplier
    ) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> ClientVfxNetworkHandler.schedule(packet.startTick(),
                        () -> ClientVfxCameraController.playCinematic(
                                packet.frames(), packet.fadeInTicks(), packet.startTick()))
        ));
        context.setPacketHandled(true);
    }
}
