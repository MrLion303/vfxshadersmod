package com.mrlion303.vfxshadersmod.network;

import com.mrlion303.vfxshadersmod.VfxServerCommands;
import com.mrlion303.vfxshadersmod.client.ConcertAudio;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Doce valores de amplitud de 8 bits, sin audio ni identificadores del recurso. */
public record SpectrumPacket(byte[] levels) {
    public static final int BANDS = 12;
    public void encode(FriendlyByteBuf buffer) { buffer.writeBytes(levels, 0, BANDS); }

    public static SpectrumPacket decode(FriendlyByteBuf buffer) {
        byte[] data = new byte[BANDS];
        buffer.readBytes(data);
        return new SpectrumPacket(data);
    }

    public static void handle(SpectrumPacket packet, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        if (context.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
            context.enqueueWork(() -> {
                if (VfxServerCommands.acceptsSpectrum(context.getSender())) VfxNetwork.broadcast(packet);
            });
        } else if (context.getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ConcertAudio.receive(packet.levels)));
        }
        context.setPacketHandled(true);
    }
}
