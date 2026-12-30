package com.mrlion303.vfxshadersmod.network;

import com.mrlion303.vfxshadersmod.client.TeleportStars;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** Las coordenadas originales viajan en el paquete aunque el cliente ya haya movido la entidad. */
public record TeleportFlashPacket(int entityId, UUID uuid, ResourceLocation type, Vec3 from, Vec3 to,
                                  float width, float height, float yaw, long tick) {
    public void encode(FriendlyByteBuf b) {
        b.writeVarInt(entityId);
        b.writeUUID(uuid);
        b.writeResourceLocation(type);
        b.writeDouble(from.x).writeDouble(from.y).writeDouble(from.z);
        b.writeDouble(to.x).writeDouble(to.y).writeDouble(to.z);
        b.writeFloat(width).writeFloat(height).writeFloat(yaw);
        b.writeLong(tick);
    }

    public static TeleportFlashPacket decode(FriendlyByteBuf b) {
        return new TeleportFlashPacket(b.readVarInt(), b.readUUID(), b.readResourceLocation(),
                new Vec3(b.readDouble(), b.readDouble(), b.readDouble()),
                new Vec3(b.readDouble(), b.readDouble(), b.readDouble()),
                b.readFloat(), b.readFloat(), b.readFloat(), b.readLong());
    }

    public static void handle(TeleportFlashPacket packet, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TeleportStars.start(packet)));
        context.setPacketHandled(true);
    }
}
