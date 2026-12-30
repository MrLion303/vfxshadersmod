package com.mrlion303.vfxshadersmod;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mrlion303.vfxshadersmod.network.TeleportFlashPacket;
import com.mrlion303.vfxshadersmod.network.VfxNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.RotationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;

@Mod.EventBusSubscriber(modid = VfxShadersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VfxTeleportCommands {
    private VfxTeleportCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vfxtp").requires(s -> s.hasPermission(2))
                .then(Commands.argument("objetivos", EntityArgument.entities())
                        .then(Commands.argument("destino", Vec3Argument.vec3())
                                .executes(c -> teleport(c, false))
                                .then(Commands.argument("rotacion", RotationArgument.rotation())
                                        .executes(c -> teleport(c, true)))))
                .then(Commands.argument("destino", Vec3Argument.vec3())
                        .then(Commands.argument("objetivos", EntityArgument.entities())
                                .executes(c -> teleport(c, false)))
                        .then(Commands.argument("rotacion", RotationArgument.rotation())
                                .then(Commands.argument("objetivos", EntityArgument.entities())
                                        .executes(c -> teleport(c, true))))));
    }

    private static int teleport(CommandContext<CommandSourceStack> c, boolean rotate) throws CommandSyntaxException {
        var source = c.getSource();
        var level = source.getLevel();
        Vec3 to = Vec3Argument.getVec3(c, "destino");
        if (!Level.isInSpawnableBounds(BlockPos.containing(to)) || !Double.isFinite(to.lengthSqr())) {
            source.sendFailure(Component.literal("Destino fuera de los límites del mundo."));
            return 0;
        }
        Vec2 rotation = rotate ? RotationArgument.getRotation(c, "rotacion").getRotation(source) : null;
        int total = 0;
        for (Entity entity : EntityArgument.getEntities(c, "objetivos")) {
            float yaw = rotation == null ? entity.getYRot() : Mth.wrapDegrees(rotation.y);
            float pitch = rotation == null ? entity.getXRot() : Mth.clamp(rotation.x, -90, 90);
            var visual = new TeleportFlashPacket(entity.getId(), entity.getUUID(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), entity.position(), to,
                    entity.getBbWidth(), entity.getBbHeight(), entity.getYRot(), level.getGameTime());
            if (entity.teleportTo(level, to.x, to.y, to.z, Set.of(), yaw, pitch)) {
                entity.setYHeadRot(yaw);
                VfxNetwork.broadcast(visual);
                total++;
            }
        }
        int moved = total;
        source.sendSuccess(() -> Component.literal("Entidades teletransportadas con VFX: " + moved), true);
        return moved;
    }
}
