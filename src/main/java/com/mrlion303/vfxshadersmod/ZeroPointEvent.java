package com.mrlion303.vfxshadersmod;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mrlion303.vfxshadersmod.network.VfxCommandPacket;
import com.mrlion303.vfxshadersmod.network.VfxNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;


/** Un Punto Cero global durante la sesión. El servidor solo conserva su estado inicial. */
@Mod.EventBusSubscriber(modid = VfxShadersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ZeroPointEvent {
    private static VfxCommandPacket active;

    private ZeroPointEvent() {}

    static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("punto_cero")
                .then(position(true))
                .then(Commands.literal("pulso")
                        .executes(c -> pulse(c.getSource(), 1))
                        .then(Commands.argument("numero", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 3))
                                .executes(c -> pulse(c.getSource(),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "numero")))))
                .then(Commands.literal("normal").then(position(false)))
                .then(Commands.literal("sobrecarga").executes(c -> change(c.getSource(), true)))
                .then(Commands.literal("restaurar").executes(c -> change(c.getSource(), false)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Coordinates> position(boolean overload) {
        return Commands.argument("posicion", Vec3Argument.vec3())
                .executes(c -> start(c.getSource(), Vec3Argument.getVec3(c, "posicion"), 50, overload, true))
                .then(Commands.argument("radio", FloatArgumentType.floatArg(8, 128))
                        .executes(c -> start(c.getSource(), Vec3Argument.getVec3(c, "posicion"),
                                FloatArgumentType.getFloat(c, "radio"), overload, true))
                        .then(Commands.argument("destello", BoolArgumentType.bool())
                                .executes(c -> start(c.getSource(), Vec3Argument.getVec3(c, "posicion"),
                                        FloatArgumentType.getFloat(c, "radio"), overload,
                                        BoolArgumentType.getBool(c, "destello")))));
    }

    private static int pulse(CommandSourceStack source, int number) {
        if (active == null) {
            source.sendFailure(Component.literal("Coloca antes el Punto Cero con /vfxevento punto_cero normal."));
            return 0;
        }
        return burst(source, active.position(), active.diameter(), "pulso" + number);
    }

    static int burst(CommandSourceStack source, Vec3 center, float diameter, String mode) {
        VfxNetwork.broadcast(new VfxCommandPacket(VfxCommandPacket.ZERO_BURST, mode, VfxCommandPacket.GLOBAL,
                diameter, center, Long.toString(source.getLevel().getGameTime())));
        source.sendSuccess(() -> Component.literal("Efecto global de Punto Cero activado (" + mode + ")."), true);
        return 1;
    }

    private static int change(CommandSourceStack source, boolean overload) {
        VfxCommandPacket current = active;
        if (current == null) {
            source.sendFailure(Component.literal("No hay un Punto Cero activo en el servidor."));
            return 0;
        }
        return start(source, current.position(), current.diameter() * 0.5F, overload,
                !current.effect().endsWith("_suave"));
    }

    private static int start(CommandSourceStack source, Vec3 center, float radius, boolean overload, boolean flash) {
        ServerLevel level = source.getLevel();
        String phase = overload ? "sobrecarga" : "normal";
        VfxCommandPacket packet = new VfxCommandPacket(VfxCommandPacket.EVENT_ZERO_POINT,
                flash ? phase : phase + "_suave", VfxCommandPacket.GLOBAL, radius * 2,
                center, Long.toString(level.getGameTime()));
        active = packet;
        VfxNetwork.broadcast(packet);
        source.sendSuccess(() -> Component.literal("Punto Cero en fase " + phase
                + " con radio de " + radius + " bloques."), true);
        return 1;
    }

    static int stop(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        active = null;
        VfxNetwork.broadcast(new VfxCommandPacket(VfxCommandPacket.EVENT_ZERO_POINT,
                "quitar", VfxCommandPacket.GLOBAL, 0, Vec3.ZERO));
        source.sendSuccess(() -> Component.literal("Punto Cero desactivado en el servidor."), true);
        return 1;
    }

    private static void sync(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        VfxCommandPacket packet = active;
        if (packet != null) VfxNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sync(event);
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sync(event);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sync(event);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        active = null;
    }
}
