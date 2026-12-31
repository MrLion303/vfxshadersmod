package com.mrlion303.vfxshadersmod;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mrlion303.vfxshadersmod.network.VfxCommandPacket;
import com.mrlion303.vfxshadersmod.network.VfxNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Variante de servidor de /vfx. Permite usar activaciones desde command blocks
 * y comunica las órdenes a todos los clientes del servidor.
 */
@Mod.EventBusSubscriber(modid = VfxShadersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VfxServerCommands {
    private static final Set<String> EFFECTS = Set.of(
            "demo_orbit",
            "music_horizon_bars",
            "music_sync_bars",
            "rainbow_aurora",
            "rainbow_aurora_photon",
            "rainbow_sky",
            "blackhole",
            "blackhole_sky",
            "cloud_vortex",
            "starsspeed", "starspeed", "galactic_sky",
            "oscilloscope", "milkdrop", "starfield",
            "ground_aurora",
            "falling_stars",
            "sky_portal"
    );
    private static final Set<String> ACTIVE = new HashSet<>();
    private static final Map<String, VfxCommandPacket> SNAPSHOTS = new HashMap<>();
    private static UUID conductor;
    private static long lastSample = -1;

    private VfxServerCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vfx")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("help").executes(VfxServerCommands::help))
                .then(Commands.literal("list").executes(VfxServerCommands::list))
                .then(ConcertStage.enable(VfxServerCommands::enableStage)
                        .then(Commands.literal("starspeed")
                                .executes(c -> enableConfigured(c, "starsspeed", "white", Vec3.ZERO)))
                        .then(Commands.literal("blackhole")
                                .executes(VfxServerCommands::blackHoleUsage)
                                .then(Commands.argument("diameter", FloatArgumentType.floatArg(1.0F, 100.0F))
                                        .then(Commands.argument("position", Vec3Argument.vec3())
                                                .executes(VfxServerCommands::placeBlackHole))))
                        .then(Commands.literal("starsspeed")
                                .executes(context -> enableConfigured(context, "starsspeed", "white", Vec3.ZERO))
                                .then(Commands.argument("color", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                com.mrlion303.vfxshadersmod.util.VfxColors.names(), builder))
                                        .executes(context -> enableConfigured(context, "starsspeed",
                                                StringArgumentType.getString(context, "color"), Vec3.ZERO))))
                        .then(Commands.literal("ground_aurora")
                                .then(Commands.argument("position", Vec3Argument.vec3())
                                        .then(Commands.argument("color", StringArgumentType.word())
                                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                        com.mrlion303.vfxshadersmod.util.VfxColors.names(), builder))
                                                .executes(context -> enableConfigured(context, "ground_aurora",
                                                        StringArgumentType.getString(context, "color"),
                                                        Vec3Argument.getVec3(context, "position"))))))
                        .then(Commands.argument("effect", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggest(EFFECTS.stream()
                                                .filter(id -> !id.equals("blackhole"))
                                                .toList(), builder))
                                .executes(VfxServerCommands::enable)))
                .then(Commands.literal("disable")
                        .then(Commands.literal("all").executes(VfxServerCommands::disableAll))
                        .then(Commands.literal("blackhole").executes(VfxServerCommands::clearBlackHoles))
                        .then(Commands.argument("effect", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggest(EFFECTS, builder))
                                .executes(VfxServerCommands::disable)))
                .then(Commands.literal("toggle")
                        .then(Commands.argument("effect", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggest(EFFECTS, builder))
                                .executes(VfxServerCommands::toggle)))
                .then(Commands.literal("status")
                        .then(Commands.argument("effect", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggest(EFFECTS, builder))
                                .executes(VfxServerCommands::status))));
    }

    private static String canonical(String name) {
        return "starspeed".equals(name) ? "starsspeed" : name;
    }

    private static int enableStage(CommandSourceStack source, String effect, Vec3 anchor) {
        var level = source.getLevel();
        Vec3 at = source.getPosition();
        Vec3 base = anchor != null ? anchor : new Vec3(at.x, level.getMinBuildHeight(), at.z);
        float height = ConcertStage.height(base.y, level.getMaxBuildHeight());
        if (!Double.isFinite(base.lengthSqr()) || !Float.isFinite(height)
                || Math.abs(base.x) > 30_000_000 || Math.abs(base.z) > 30_000_000 || Math.abs(base.y) > 4096) {
            source.sendFailure(Component.literal("Centro de concierto fuera de los límites del mundo."));
            return 0;
        }
        if ("music_sync_bars".equals(effect)) {
            conductor = source.getEntity() instanceof ServerPlayer p ? p.getUUID() : null;
        }
        // El campo de tamaño del paquete representa la altura del escenario en bloques.
        send(level, VfxCommandPacket.ENABLE, effect, height, base);
        ACTIVE.add(effect);
        source.sendSuccess(() -> Component.literal(effect + " para todos con base en " + base
                + " y techo en Y=" + (base.y + height)), true);
        return 1;
    }

    private static VfxCommandPacket driverPacket() {
        return new VfxCommandPacket(VfxCommandPacket.AUDIO_DRIVER, "music_sync_bars",
                VfxCommandPacket.GLOBAL, 0, Vec3.ZERO, conductor == null ? "" : conductor.toString());
    }

    private static void chooseConductor(ServerLevel level) {
        var players = level.getServer().getPlayerList();
        if (!SNAPSHOTS.containsKey("music_sync_bars")) conductor = null;
        else if (conductor == null || players.getPlayer(conductor) == null) {
            conductor = players.getPlayers().stream().map(ServerPlayer::getUUID).findFirst().orElse(null);
        }
        lastSample = -1;
        VfxNetwork.broadcast(driverPacket());
    }

    public static boolean acceptsSpectrum(ServerPlayer sender) {
        if (sender == null || !sender.getUUID().equals(conductor)
                || !SNAPSHOTS.containsKey("music_sync_bars")) return false;
        long tick = sender.serverLevel().getGameTime();
        if (lastSample >= 0 && tick - lastSample < 2) return false;
        lastSample = tick;
        return true;
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        for (var packet : SNAPSHOTS.values()) {
            VfxNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), packet);
        }
        VfxForceFieldSystem.forEachBlackHole((center, diameter) ->
                VfxNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                        new VfxCommandPacket(VfxCommandPacket.PLACE_BLACKHOLE, "blackhole",
                                VfxCommandPacket.GLOBAL, diameter.floatValue(), center, "")));
        if (conductor == null) chooseConductor(p.serverLevel());
        else VfxNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), driverPacket());
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.getUUID().equals(conductor)) return;
        conductor = p.serverLevel().getServer().getPlayerList().getPlayers().stream()
                .filter(player -> player != p).map(ServerPlayer::getUUID).findFirst().orElse(null);
        lastSample = -1;
        VfxNetwork.broadcast(driverPacket());
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> Component.literal("VFX Shaders Mod — comandos de servidor/command block"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfx enable <efecto> — activa el efecto en los clientes del servidor"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfx enable blackhole <tamaño> <x> <y> <z> — coloca un agujero negro"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfx enable blackhole_sky — activa el agujero celeste fijo a 50 grados sobre el horizonte"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfx disable <efecto> — desactiva el efecto"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfx disable blackhole — elimina los agujeros negros colocados"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfx disable all — limpia los efectos globales y las instancias colocadas"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfx enable starsspeed <color> — estelas sobre el cielo actual"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfx enable ground_aurora <x> <y> <z> <color> — ondas sobre el terreno"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxonce scan <x> <y> <z> <color> — escaneo de un solo uso"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxonce trampolin <x> <y> <z> [potencia] [radio] [velocidad] — onda circular que deforma visualmente el suelo y lanza a los jugadores"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxonce confeti_celeste <x> <y> <z> — cañón de confeti celeste"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxonce punto_cero <x> <y> <z> — descarga cósmica gigante con ondas y rayos Photon"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxmove moonjump enable|disable <jugadores>"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxmove waterwalk enable|disable <jugadores>"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxmove empujon <jugadores> — impulsa a los jugadores seleccionados"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxmove volar <segundos> <jugadores> — postura flotante temporal, sin vuelo real"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxplayer ondas|aura enable|disable <jugadores>"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfx enable music_horizon_bars|music_sync_bars|oscilloscope|milkdrop|starfield [Y] o [X Y Z]"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxonce puntocero_explosion_sin_apagon <x> <y> <z>"), false);
        context.getSource().sendSuccess(() -> Component.literal("/vfxtp <objetivos> <x> <y> <z> [yaw pitch]"), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        Set<String> active = ACTIVE;
        context.getSource().sendSuccess(() -> Component.literal("Efectos disponibles para command blocks:"), false);
        for (String effect : EFFECTS) {
            String state = active.contains(canonical(effect)) ? "ACTIVO (última orden del servidor)" : "INACTIVO (última orden del servidor)";
            context.getSource().sendSuccess(() -> Component.literal("[" + state + "] " + effect), false);
        }
        return EFFECTS.size();
    }

    private static int blackHoleUsage(CommandContext<CommandSourceStack> context) {
        context.getSource().sendFailure(Component.literal(
                "Uso: /vfx enable blackhole <tamaño> <x> <y> <z>. El tamaño es el diámetro en bloques."));
        return 0;
    }

    private static int enable(CommandContext<CommandSourceStack> context) {
        String effect = canonical(StringArgumentType.getString(context, "effect"));
        if (!isSupported(effect) || effect.equals("blackhole")) {
            context.getSource().sendFailure(Component.literal("Efecto inválido o requiere coordenadas: " + effect));
            return 0;
        }
        send(context.getSource().getLevel(), VfxCommandPacket.ENABLE,
                effect, 0.0F, context.getSource().getPosition());
        ACTIVE.add(effect);
        context.getSource().sendSuccess(() -> Component.literal("Se activó " + effect + " en los clientes del servidor."), true);
        return 1;
    }

    private static int enableConfigured(
            CommandContext<CommandSourceStack> context, String effect, String colorName, Vec3 position
    ) {
        Integer rgb = com.mrlion303.vfxshadersmod.util.VfxColors.parse(colorName);
        if (rgb == null) {
            context.getSource().sendFailure(Component.literal(
                    "Color inválido. " + com.mrlion303.vfxshadersmod.util.VfxColors.describeOptions()));
            return 0;
        }
        if (!isSupported(effect)) {
            context.getSource().sendFailure(Component.literal("Efecto no soportado: " + effect));
            return 0;
        }
        ServerLevel level = context.getSource().getLevel();
        send(level, VfxCommandPacket.ENABLE_CONFIGURED, effect, 0.0F, position, colorName);
        ACTIVE.add(effect);
        context.getSource().sendSuccess(() -> Component.literal(
                "Se activó " + effect + " con color " + colorName + " en los clientes del servidor."), true);
        return 1;
    }

    private static int placeBlackHole(CommandContext<CommandSourceStack> context) {
        float diameter = FloatArgumentType.getFloat(context, "diameter");
        Vec3 position = Vec3Argument.getVec3(context, "position");
        ServerLevel level = context.getSource().getLevel();
        VfxForceFieldSystem.addBlackHole(level, position, diameter);
        send(level, VfxCommandPacket.PLACE_BLACKHOLE, "blackhole", diameter, position);
        ACTIVE.add("blackhole");
        context.getSource().sendSuccess(() -> Component.literal(String.format(
                java.util.Locale.ROOT,
                "Agujero negro enviado a los clientes: diámetro %.1f en (%.1f, %.1f, %.1f).",
                diameter, position.x, position.y, position.z)), true);
        return 1;
    }

    private static int disable(CommandContext<CommandSourceStack> context) {
        String effect = canonical(StringArgumentType.getString(context, "effect"));
        if (!isSupported(effect)) {
            context.getSource().sendFailure(Component.literal("No existe el efecto " + effect + ". Usa /vfx list."));
            return 0;
        }
        if (effect.equals("blackhole")) {
            return clearBlackHoles(context);
        }
        send(context.getSource().getLevel(), VfxCommandPacket.DISABLE, effect, 0.0F, Vec3.ZERO);
        ACTIVE.remove(effect);
        context.getSource().sendSuccess(() -> Component.literal("Se desactivó " + effect + " en los clientes del servidor."), true);
        return 1;
    }

    private static int clearBlackHoles(CommandContext<CommandSourceStack> context) {
        context.getSource().getServer().getAllLevels().forEach(VfxForceFieldSystem::clearBlackHoles);
        send(context.getSource().getLevel(), VfxCommandPacket.CLEAR_BLACKHOLES, "blackhole", 0.0F, Vec3.ZERO);
        ACTIVE.remove("blackhole");
        context.getSource().sendSuccess(() -> Component.literal("Se eliminaron los agujeros negros de los clientes del servidor."), true);
        return 1;
    }

    private static int disableAll(CommandContext<CommandSourceStack> context) {
        context.getSource().getServer().getAllLevels().forEach(VfxForceFieldSystem::clearBlackHoles);
        send(context.getSource().getLevel(), VfxCommandPacket.DISABLE_ALL, "", 0.0F, Vec3.ZERO);
        ACTIVE.clear();
        context.getSource().sendSuccess(() -> Component.literal("Se limpiaron los efectos globales y las instancias colocadas de los clientes del servidor."), true);
        return 1;
    }

    private static int toggle(CommandContext<CommandSourceStack> context) {
        String effect = canonical(StringArgumentType.getString(context, "effect"));
        if (!isSupported(effect) || effect.equals("blackhole")) {
            context.getSource().sendFailure(Component.literal(
                    "No se puede alternar ese efecto. Para blackhole usa /vfx enable blackhole <tamaño> <x> <y> <z>."));
            return 0;
        }

        Set<String> active = ACTIVE;
        boolean enable = !active.contains(effect);
        if (enable && ConcertStage.EFFECTS.contains(effect)) {
            return enableStage(context.getSource(), effect, null);
        }
        send(context.getSource().getLevel(), enable ? VfxCommandPacket.ENABLE : VfxCommandPacket.DISABLE,
                effect, 0.0F, enable ? context.getSource().getPosition() : Vec3.ZERO);
        if (enable) {
            active.add(effect);
        } else {
            active.remove(effect);
        }
        context.getSource().sendSuccess(
                () -> Component.literal(effect + (enable ? " activado." : " desactivado.")), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        String effect = canonical(StringArgumentType.getString(context, "effect"));
        if (!isSupported(effect)) {
            context.getSource().sendFailure(Component.literal("No existe el efecto " + effect + ". Usa /vfx list."));
            return 0;
        }
        boolean isActive = ACTIVE.contains(effect);
        VfxCommandPacket stage = SNAPSHOTS.get(effect);
        if (isActive && stage != null && ConcertStage.EFFECTS.contains(effect)) {
            context.getSource().sendSuccess(() -> Component.literal(effect + " ACTIVO, base " + stage.position()
                    + ", techo Y=" + (stage.y() + stage.diameter())), false);
            return 1;
        }
        context.getSource().sendSuccess(
                () -> Component.literal(effect + ": " + (isActive ? "ACTIVO" : "INACTIVO")
                        + " según la última orden ejecutada en el servidor."), false);
        return 1;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        SNAPSHOTS.clear();
        conductor = null;
        lastSample = -1;
    }

    private static boolean isSupported(String effect) {
        return EFFECTS.contains(effect);
    }

    private static void send(ServerLevel level, String operation, String effect, float diameter, Vec3 position) {
        send(level, operation, effect, diameter, position, "");
    }

    private static void send(ServerLevel level, String operation, String effect, float diameter, Vec3 position, String option) {
        VfxCommandPacket packet = new VfxCommandPacket(operation, effect, VfxCommandPacket.GLOBAL,
                diameter, position, option);
        switch (operation) {
            case VfxCommandPacket.ENABLE, VfxCommandPacket.ENABLE_CONFIGURED -> SNAPSHOTS.put(effect, packet);
            case VfxCommandPacket.DISABLE -> SNAPSHOTS.remove(effect);
            case VfxCommandPacket.DISABLE_ALL -> SNAPSHOTS.clear();
        }
        VfxNetwork.broadcast(packet);
        if ("music_sync_bars".equals(effect) || operation.equals(VfxCommandPacket.DISABLE_ALL)) {
            chooseConductor(level);
        }
    }
}
