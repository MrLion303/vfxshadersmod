package com.mrlion303.vfxshadersmod;

import com.mrlion303.vfxshadersmod.network.VfxCommandPacket;
import com.mrlion303.vfxshadersmod.network.VfxNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Comandos de los efectos de evento de cada dimensión. */
@Mod.EventBusSubscriber(modid = VfxShadersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VfxEventCommands {
    private VfxEventCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vfxevento")
                .requires(source -> source.hasPermission(2))
                .then(ZeroPointEvent.command())
                .then(Commands.literal("anomalia")
                        .then(Commands.argument("posicion", Vec3Argument.vec3())
                                .executes(context -> start(context.getSource(),
                                        Vec3Argument.getVec3(context, "posicion"), true))))
                .then(Commands.literal("humo")
                        .then(Commands.argument("posicion", Vec3Argument.vec3())
                                .executes(context -> start(context.getSource(),
                                        Vec3Argument.getVec3(context, "posicion"), false)))));

        event.getDispatcher().register(Commands.literal("vfxevento-disable")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("punto_cero")
                        .executes(context -> ZeroPointEvent.stop(context.getSource())))
                .then(Commands.literal("anomalia")
                        .executes(context -> stopAnomalies(context.getSource()))));
    }

    private static int start(CommandSourceStack source, Vec3 position, boolean anomaly) {
        ServerLevel level = source.getLevel();
        String operation = anomaly
                ? VfxCommandPacket.EVENT_ANOMALY_START
                : VfxCommandPacket.EVENT_SMOKE_WAVE;
        String name = anomaly ? "Anomalía" : "Tsunami de Humo";
        VfxNetwork.sendToDimension(level, new VfxCommandPacket(
                operation, anomaly ? "anomalia" : "humo",
                level.dimension().location(), 0.0F, position));
        source.sendSuccess(() -> Component.literal(String.format(
                java.util.Locale.ROOT, "%s iniciado en (%.1f, %.1f, %.1f).",
                name, position.x, position.y, position.z)), true);
        return 1;
    }

    private static int stopAnomalies(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        VfxNetwork.sendToDimension(level, new VfxCommandPacket(
                VfxCommandPacket.EVENT_ANOMALY_STOP, "anomalia",
                level.dimension().location(), 0.0F, Vec3.ZERO));
        source.sendSuccess(() -> Component.literal(
                "Se está desvaneciendo la totalidad de las anomalías de esta dimensión."), true);
        return 1;
    }
}
