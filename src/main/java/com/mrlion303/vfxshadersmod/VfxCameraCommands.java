package com.mrlion303.vfxshadersmod;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mrlion303.vfxshadersmod.network.VfxCommandPacket;
import com.mrlion303.vfxshadersmod.network.VfxNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;

/** Comandos de cámara globales: sin selector se aplican a todos los jugadores conectados. */
@Mod.EventBusSubscriber(modid = VfxShadersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VfxCameraCommands {
    private static final float MAX_SECONDS = 30.0F;
    private static final Map<UUID, CameraMode> MODES = new HashMap<>();
    private static final Set<UUID> FROZEN_PLAYERS = new HashSet<>();
    private static final Map<UUID, Boolean> PREVIOUS_NO_GRAVITY = new HashMap<>();
    private static final Map<UUID, LockedRotation> LOCKED_ROTATIONS = new HashMap<>();

    private VfxCameraCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vfxcamara")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("congelarjugador")
                        .then(Commands.argument("objetivos", EntityArgument.players())
                                .executes(VfxCameraCommands::toggleFrozenPlayers)))
                .then(Commands.literal("hombro")
                        .executes(ctx -> toggleShoulder(ctx, allPlayers(ctx)))
                        .then(Commands.argument("objetivos", EntityArgument.entities())
                                .executes(ctx -> toggleShoulder(ctx, EntityArgument.getEntities(ctx, "objetivos")))))
                .then(fixedCameraCommand())
                .then(Commands.literal("fijadesactivar")
                        .then(Commands.argument("tiempo", StringArgumentType.word())
                                .executes(ctx -> deactivate(ctx, allPlayers(ctx)))
                                .then(Commands.argument("objetivos", EntityArgument.entities())
                                        .executes(ctx -> deactivate(ctx,
                                                EntityArgument.getEntities(ctx, "objetivos"))))))
                .then(Commands.literal("fija-simulado")
                        .then(Commands.literal("create")
                                .then(Commands.argument("nombre", StringArgumentType.word())
                                        .executes(VfxCameraCinematics::create)))
                        .then(Commands.literal("grabar")
                                .then(Commands.argument("cinematica", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                VfxCameraCinematics.names(ctx.getSource().getServer()), builder))
                                        .then(Commands.argument("segundos",
                                                        FloatArgumentType.floatArg(
                                                                0.05F, VfxCameraCinematics.MAX_SECONDS))
                                                .executes(VfxCameraCinematics::record))))
                        .then(Commands.literal("play")
                                .then(Commands.argument("objetivos", EntityArgument.entities())
                                        .then(Commands.argument("cinematica", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        VfxCameraCinematics.names(ctx.getSource().getServer()), builder))
                                                .executes(ctx -> VfxCameraCinematics.play(
                                                        ctx, EntityArgument.getEntities(ctx, "objetivos"), 0.0F))
                                                .then(Commands.argument("fade_in",
                                                                FloatArgumentType.floatArg(0.0F, MAX_SECONDS))
                                                        .executes(ctx -> VfxCameraCinematics.play(
                                                                ctx,
                                                                EntityArgument.getEntities(ctx, "objetivos"),
                                                                FloatArgumentType.getFloat(ctx, "fade_in"))))))
                                .then(Commands.argument("cinematica", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                VfxCameraCinematics.names(ctx.getSource().getServer()), builder))
                                        .executes(ctx -> VfxCameraCinematics.play(ctx, allPlayers(ctx), 0.0F))
                                        .then(Commands.argument("fade_in",
                                                        FloatArgumentType.floatArg(0.0F, MAX_SECONDS))
                                                .executes(ctx -> VfxCameraCinematics.play(
                                                        ctx, allPlayers(ctx),
                                                        FloatArgumentType.getFloat(ctx, "fade_in"))))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> fixedCameraCommand() {
        var legacyDirection = Commands.argument("tiempo", StringArgumentType.word())
                .then(Commands.argument("direccion", StringArgumentType.string())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                List.of("arriba", "abajo", "norte", "sur", "este", "oeste",
                                        "noreste", "noroeste", "sureste", "suroeste",
                                        "abajo,sur", "arriba,norte"), builder))
                        .executes(ctx -> fix(ctx, allPlayers(ctx)))
                        .then(Commands.argument("objetivos", EntityArgument.entities())
                                .executes(ctx -> fix(ctx,
                                        EntityArgument.getEntities(ctx, "objetivos")))));

        var numericSeconds = Commands.argument("segundos",
                        FloatArgumentType.floatArg(0.0F, MAX_SECONDS))
                .executes(ctx -> fixAngles(ctx, allPlayers(ctx),
                        FloatArgumentType.getFloat(ctx, "segundos")))
                .then(Commands.argument("objetivos", EntityArgument.players())
                        .executes(ctx -> fixAngles(ctx,
                                EntityArgument.getPlayers(ctx, "objetivos"),
                                FloatArgumentType.getFloat(ctx, "segundos"))));

        var instantRotation = Commands.literal("false")
                .executes(ctx -> fixAngles(ctx, allPlayers(ctx), -1.0F))
                .then(Commands.argument("objetivos", EntityArgument.players())
                        .executes(ctx -> fixAngles(ctx,
                                EntityArgument.getPlayers(ctx, "objetivos"), -1.0F)));

        var numericRotation = Commands.argument("yaw", FloatArgumentType.floatArg())
                .then(Commands.argument("pitch", FloatArgumentType.floatArg())
                        .then(numericSeconds)
                        .then(instantRotation));

        return Commands.literal("fija")
                .then(Commands.argument("posicion", Vec3Argument.vec3())
                        .then(legacyDirection)
                        .then(numericRotation));
    }

    private static Collection<? extends Entity> allPlayers(CommandContext<CommandSourceStack> context) {
        return context.getSource().getServer().getPlayerList().getPlayers();
    }

    private static Float transition(CommandContext<CommandSourceStack> ctx) {
        String value = StringArgumentType.getString(ctx, "tiempo").toLowerCase(Locale.ROOT);
        if ("false".equals(value)) {
            return -1.0F;
        }
        try {
            float seconds = Float.parseFloat(value);
            return Float.isFinite(seconds) && seconds >= 0.0F && seconds <= MAX_SECONDS
                    ? seconds : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static int toggleFrozenPlayers(CommandContext<CommandSourceStack> ctx) {
        Collection<ServerPlayer> targets;
        try {
            targets = EntityArgument.getPlayers(ctx, "objetivos");
        } catch (Exception exception) {
            ctx.getSource().sendFailure(Component.literal("No se encontraron jugadores válidos."));
            return 0;
        }

        int frozen = 0;
        int unfrozen = 0;
        for (ServerPlayer player : targets) {
            UUID id = player.getUUID();
            if (FROZEN_PLAYERS.remove(id)) {
                boolean previousNoGravity = PREVIOUS_NO_GRAVITY.getOrDefault(id, false);
                PREVIOUS_NO_GRAVITY.remove(id);
                LOCKED_ROTATIONS.remove(id);
                player.setNoGravity(previousNoGravity);
                player.setDeltaMovement(Vec3.ZERO);
                player.setSprinting(false);
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
                sendFrozenState(player, false);
                unfrozen++;
            } else {
                PREVIOUS_NO_GRAVITY.put(id, player.isNoGravity());
                LOCKED_ROTATIONS.put(id, new LockedRotation(player.getYRot(), player.getXRot()));
                FROZEN_PLAYERS.add(id);
                player.setNoGravity(true);
                player.setDeltaMovement(Vec3.ZERO);
                player.setSprinting(false);
                player.fallDistance = 0.0F;
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
                sendFrozenState(player, true);
                frozen++;
            }
        }

        if (frozen + unfrozen == 0) {
            ctx.getSource().sendFailure(Component.literal("No se encontraron jugadores conectados."));
            return 0;
        }
        String message = "Movimiento congelado para " + frozen + " y restaurado para " + unfrozen
                + " jugadores. Ejecuta el comando otra vez para alternar el estado.";
        ctx.getSource().sendSuccess(() -> Component.literal(message), true);
        return frozen + unfrozen;
    }

    private static void sendFrozenState(ServerPlayer player, boolean frozen) {
        VfxNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new VfxCommandPacket(
                        VfxCommandPacket.PLAYER_FREEZE,
                        "freeze",
                        player.serverLevel().dimension().location(),
                        0.0F,
                        player.position(),
                        frozen ? "enable" : "disable"
                )
        );
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.level().isClientSide || !FROZEN_PLAYERS.contains(player.getUUID())) {
            return;
        }
        if (!player.isNoGravity()) player.setNoGravity(true);
        LockedRotation rotation = LOCKED_ROTATIONS.get(player.getUUID());
        if (rotation != null) {
            player.setYRot(rotation.yaw());
            player.setXRot(rotation.pitch());
            player.setYHeadRot(rotation.yaw());
        }
        if (player.getDeltaMovement().lengthSqr() > 1.0E-8D) {
            player.setDeltaMovement(Vec3.ZERO);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
        player.setSprinting(false);
        player.fallDistance = 0.0F;
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && FROZEN_PLAYERS.contains(player.getUUID())) {
            player.setNoGravity(true);
            player.setDeltaMovement(Vec3.ZERO);
            sendFrozenState(player, true);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && FROZEN_PLAYERS.contains(player.getUUID())) {
            player.setNoGravity(true);
            player.setDeltaMovement(Vec3.ZERO);
            sendFrozenState(player, true);
        }
    }

    private static int toggleShoulder(
            CommandContext<CommandSourceStack> ctx,
            Collection<? extends Entity> targets
    ) {
        int count = 0;
        int enabled = 0;
        for (Entity entity : targets) {
            if (!(entity instanceof ServerPlayer player)) {
                continue;
            }
            if (MODES.get(player.getUUID()) == CameraMode.SHOULDER) {
                MODES.remove(player.getUUID());
                send(player, "return", 1.5F, player.position(), "");
            } else {
                MODES.put(player.getUUID(), CameraMode.SHOULDER);
                send(player, "shoulder", 1.5F, player.position(), "");
                enabled++;
            }
            count++;
        }

        if (count == 0) {
            ctx.getSource().sendFailure(Component.literal("No se encontraron jugadores conectados para cambiar la cámara."));
            return 0;
        }

        String state = enabled == count ? "activada" : enabled == 0 ? "desactivada" : "alternada";
        String message = "Vista de hombro " + state + " para " + count
                + (count == 1 ? " jugador." : " jugadores.");
        ctx.getSource().sendSuccess(() -> Component.literal(message), true);
        return count;
    }

    private static int fix(CommandContext<CommandSourceStack> ctx, Collection<? extends Entity> targets) {
        String direction = StringArgumentType.getString(ctx, "direccion");
        if (VfxCameraDirection.parse(direction).isEmpty()) {
            ctx.getSource().sendFailure(Component.literal(
                    "Dirección inválida. Usa arriba, abajo, un rumbo cardinal o una combinación como abajo, sur."));
            return 0;
        }
        return fixWithCameraOption(ctx, targets, "fixed", direction, "mirando hacia " + direction);
    }

    private static int fixAngles(
            CommandContext<CommandSourceStack> ctx,
            Collection<? extends Entity> targets,
            float seconds
    ) {
        float yaw = FloatArgumentType.getFloat(ctx, "yaw");
        float pitch = FloatArgumentType.getFloat(ctx, "pitch");
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            ctx.getSource().sendFailure(Component.literal("La rotación debe contener dos números válidos (yaw y pitch)."));
            return 0;
        }

        String option = Float.toString(yaw) + "," + Float.toString(pitch);
        String orientation = "con yaw " + fmt(yaw) + " y pitch " + fmt(pitch);
        return fixWithCameraOption(ctx, targets, "fixed_angles", option, orientation, seconds);
    }

    private static int fixWithCameraOption(
            CommandContext<CommandSourceStack> ctx,
            Collection<? extends Entity> targets,
            String mode,
            String option,
            String orientation
    ) {
        return fixWithCameraOption(ctx, targets, mode, option, orientation, transition(ctx));
    }

    private static int fixWithCameraOption(
            CommandContext<CommandSourceStack> ctx,
            Collection<? extends Entity> targets,
            String mode,
            String option,
            String orientation,
            Float seconds
    ) {
        Vec3 position = Vec3Argument.getVec3(ctx, "posicion");
        if (seconds == null) {
            ctx.getSource().sendFailure(Component.literal("El tiempo debe ser false o un número entre 0 y 30 segundos."));
            return 0;
        }

        int count = 0;
        for (Entity entity : targets) {
            if (!(entity instanceof ServerPlayer player)) {
                continue;
            }
            MODES.put(player.getUUID(), CameraMode.FIXED);
            send(player, mode, seconds, position, option);
            count++;
        }

        if (count == 0) {
            ctx.getSource().sendFailure(Component.literal("No hay jugadores conectados que puedan recibir la cámara fija."));
            return 0;
        }

        String timing = seconds < 0.0F || seconds == 0.0F
                ? "instantáneamente" : "en " + seconds + " segundos";
        String message = "Cámara fijada en (" + fmt(position.x) + ", " + fmt(position.y) + ", " + fmt(position.z)
                + "), " + orientation + ", " + timing + ". Jugadores: " + count + ".";
        ctx.getSource().sendSuccess(() -> Component.literal(message), true);
        return count;
    }

    private static int deactivate(
            CommandContext<CommandSourceStack> ctx,
            Collection<? extends Entity> targets
    ) {
        Float seconds = transition(ctx);
        if (seconds == null) {
            ctx.getSource().sendFailure(Component.literal("El tiempo debe ser false o un número entre 0 y 30 segundos."));
            return 0;
        }

        int count = 0;
        for (Entity entity : targets) {
            if (!(entity instanceof ServerPlayer player)) {
                continue;
            }
            MODES.remove(player.getUUID());
            send(player, "return", seconds, player.position(), "");
            count++;
        }

        if (count == 0) {
            ctx.getSource().sendFailure(Component.literal("No hay jugadores conectados cuya cámara se pueda restaurar."));
            return 0;
        }

        String message = "Cámara devuelta al jugador para "
                + count + (count == 1 ? " jugador." : " jugadores.");
        ctx.getSource().sendSuccess(() -> Component.literal(message), true);
        return count;
    }

    static void clearToggleState(ServerPlayer player) {
        MODES.remove(player.getUUID());
    }

    private static void send(ServerPlayer player, String mode, float seconds, Vec3 position, String option) {
        VfxNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new VfxCommandPacket(
                        VfxCommandPacket.CAMERA_CONTROL,
                        mode,
                        player.serverLevel().dimension().location(),
                        seconds,
                        position,
                        option
                )
        );
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        MODES.remove(id);
        FROZEN_PLAYERS.remove(id);
        PREVIOUS_NO_GRAVITY.remove(id);
        LOCKED_ROTATIONS.remove(id);
    }

    private record LockedRotation(float yaw, float pitch) {
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private enum CameraMode {
        SHOULDER,
        FIXED
    }
}
