package com.mrlion303.vfxshadersmod;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mrlion303.vfxshadersmod.network.VfxCameraCinematicPacket;
import com.mrlion303.vfxshadersmod.network.VfxCameraFrame;
import com.mrlion303.vfxshadersmod.network.VfxNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Grabación, almacenamiento y reproducción de recorridos de cámara. */
@Mod.EventBusSubscriber(modid = VfxShadersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VfxCameraCinematics {
    public static final int MAX_SECONDS = 300;
    private static final String DATA_NAME = "vfxshadersmod_camera_cinematics";
    private static final Map<UUID, Recording> RECORDINGS = new HashMap<>();

    private VfxCameraCinematics() {
    }

    public static int create(CommandContext<CommandSourceStack> context) {
        String name = normalizeName(StringArgumentType.getString(context, "nombre"));
        if (name == null) {
            context.getSource().sendFailure(Component.literal(
                    "Nombre inválido. Usa de 1 a 32 caracteres: letras, números, guion, guion bajo o punto."));
            return 0;
        }

        CinematicsData data = getData(context.getSource().getServer());
        if (data.contains(name)) {
            context.getSource().sendFailure(Component.literal(
                    "Ya existe una cinemática llamada '" + name + "'. Usa otro nombre para no sobrescribirla."));
            return 0;
        }

        data.create(name);
        context.getSource().sendSuccess(
                () -> Component.literal("Cinemática '" + name + "' creada. Ahora puedes grabarla."),
                true
        );
        return 1;
    }

    public static int record(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (source.getEntity() instanceof ServerPlayer player) return record(context, player);
        // Un bloque no tiene ojos propios. Usar al jugador más próximo en su dimensión.
        Vec3 origin = source.getPosition();
        ServerPlayer nearest = source.getLevel().players().stream()
                .min(java.util.Comparator.comparingDouble(p -> p.position().distanceToSqr(origin)))
                .orElse(null);
        if (nearest == null) {
            source.sendFailure(Component.literal("Indica un jugador para grabar la trayectoria."));
            return 0;
        }
        return record(context, nearest);
    }

    public static int record(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        String name = normalizeName(StringArgumentType.getString(context, "cinematica"));
        if (name == null) {
            context.getSource().sendFailure(Component.literal("Nombre de cinemática inválido."));
            return 0;
        }

        MinecraftServer server = context.getSource().getServer();
        CinematicsData data = getData(server);
        if (!data.contains(name)) {
            context.getSource().sendFailure(Component.literal(
                    "No existe la cinemática '" + name + "'. Créala primero con /vfxcamara fija-simulado create " + name + "."));
            return 0;
        }
        if (RECORDINGS.containsKey(player.getUUID())) {
            context.getSource().sendFailure(Component.literal(
                    "El jugador ya tiene una grabación de cámara en curso. Espera a que termine."));
            return 0;
        }
        if (RECORDINGS.values().stream().anyMatch(recording -> recording.name.equals(name))) {
            context.getSource().sendFailure(Component.literal(
                    "La cinemática '" + name + "' ya se está grabando."));
            return 0;
        }

        float seconds = FloatArgumentType.getFloat(context, "segundos");
        int durationTicks = Math.max(1, (int) Math.ceil(seconds * 20.0F));
        List<VfxCameraFrame> frames = new ArrayList<>(durationTicks + 1);
        frames.add(sample(player));

        RECORDINGS.put(player.getUUID(), new Recording(
                name,
                player.serverLevel().dimension().location(),
                frames,
                durationTicks
        ));

        player.sendSystemMessage(Component.literal(String.format(
                Locale.ROOT,
                "Grabación de '%s' iniciada durante %.2f segundos. Mantén el recorrido de cámara; se guardará automáticamente al terminar.",
                name, seconds)));
        return 1;
    }

    public static int play(
            CommandContext<CommandSourceStack> context,
            Iterable<? extends Entity> targets,
            float fadeInSeconds
    ) {
        String name = normalizeName(StringArgumentType.getString(context, "cinematica"));
        if (name == null) {
            context.getSource().sendFailure(Component.literal("Nombre de cinemática inválido."));
            return 0;
        }
        if (!Float.isFinite(fadeInSeconds) || fadeInSeconds < 0.0F || fadeInSeconds > 30.0F) {
            context.getSource().sendFailure(Component.literal(
                    "El fade in debe ser un número entre 0 y 30 segundos."));
            return 0;
        }

        int fadeInTicks = Math.max(0, (int) Math.ceil(fadeInSeconds * 20.0F));
        List<VfxCameraFrame> frames = getData(context.getSource().getServer()).frames(name);
        if (frames == null) {
            context.getSource().sendFailure(Component.literal("No existe la cinemática '" + name + "'."));
            return 0;
        }
        if (frames.size() < 2) {
            context.getSource().sendFailure(Component.literal(
                    "La cinemática '" + name + "' todavía no tiene una grabación. Usa el comando grabar primero."));
            return 0;
        }

        var playback = new VfxCameraCinematicPacket(name, frames, fadeInTicks,
                VfxNetwork.cueTick(context.getSource().getLevel()));
        int count = 0;
        for (Entity entity : targets) {
            if (!(entity instanceof ServerPlayer player)) {
                continue;
            }
            VfxCameraCommands.clearToggleState(player);
            VfxNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    playback
            );
            count++;
        }

        if (count == 0) {
            context.getSource().sendFailure(Component.literal("No se encontraron jugadores para reproducir la cinemática."));
            return 0;
        }

        String message = "Reproduciendo la cinemática '" + name + "' para "
                + count + (count == 1 ? " jugador." : " jugadores.")
                + (fadeInTicks > 0
                        ? " Entrada de cámara: " + String.format(Locale.ROOT, "%.2f", fadeInTicks / 20.0F) + " s."
                        : "")
                + " La cámara permanecerá en el último fotograma hasta usar /vfxcamara fijadesactivar.";
        context.getSource().sendSuccess(() -> Component.literal(message), true);
        return count;
    }

    public static List<String> names(MinecraftServer server) {
        return getData(server).names();
    }

    private static String normalizeName(String name) {
        if (name == null || !name.matches("[A-Za-z0-9_.-]{1,32}")) {
            return null;
        }
        return name.toLowerCase(Locale.ROOT);
    }

    private static VfxCameraFrame sample(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        return new VfxCameraFrame(eye.x, eye.y, eye.z, player.getYRot(), player.getXRot());
    }

    private static CinematicsData getData(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                CinematicsData::load,
                CinematicsData::new,
                DATA_NAME
        );
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RECORDINGS.isEmpty()) {
            return;
        }

        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, Recording>> iterator = RECORDINGS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Recording> entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Recording recording = entry.getValue();

            if (player == null) {
                iterator.remove();
                continue;
            }
            if (!player.serverLevel().dimension().location().equals(recording.dimension)) {
                player.sendSystemMessage(Component.literal(
                        "Grabación de '" + recording.name + "' cancelada porque cambiaste de dimensión."));
                iterator.remove();
                continue;
            }

            recording.frames.add(sample(player));
            recording.remainingTicks--;
            if (recording.remainingTicks <= 0) {
                getData(server).replace(recording.name, recording.frames);
                player.sendSystemMessage(Component.literal(
                        "Grabación de '" + recording.name + "' terminada y guardada ("
                                + recording.frames.size() + " muestras)."));
                iterator.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        RECORDINGS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RECORDINGS.clear();
    }

    private static final class Recording {
        private final String name;
        private final ResourceLocation dimension;
        private final List<VfxCameraFrame> frames;
        private int remainingTicks;

        private Recording(
                String name,
                ResourceLocation dimension,
                List<VfxCameraFrame> frames,
                int remainingTicks
        ) {
            this.name = name;
            this.dimension = dimension;
            this.frames = frames;
            this.remainingTicks = remainingTicks;
        }
    }

    /** Datos persistentes del mundo: los recorridos sobreviven al reinicio del servidor. */
    private static final class CinematicsData extends net.minecraft.world.level.saveddata.SavedData {
        private final Map<String, List<VfxCameraFrame>> cinematics = new HashMap<>();

        private static CinematicsData load(CompoundTag tag) {
            CinematicsData data = new CinematicsData();
            if (!tag.contains("Cinematics", Tag.TAG_COMPOUND)) {
                return data;
            }

            CompoundTag stored = tag.getCompound("Cinematics");
            for (String name : stored.getAllKeys()) {
                ListTag storedFrames = stored.getList(name, Tag.TAG_COMPOUND);
                if (storedFrames.size() > VfxCameraCinematicPacket.MAX_FRAMES) {
                    continue;
                }

                List<VfxCameraFrame> frames = new ArrayList<>(storedFrames.size());
                for (int i = 0; i < storedFrames.size(); i++) {
                    CompoundTag frame = storedFrames.getCompound(i);
                    frames.add(new VfxCameraFrame(
                            frame.getDouble("X"),
                            frame.getDouble("Y"),
                            frame.getDouble("Z"),
                            frame.getFloat("Yaw"),
                            frame.getFloat("Pitch")
                    ));
                }
                data.cinematics.put(name, List.copyOf(frames));
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            CompoundTag stored = new CompoundTag();
            for (Map.Entry<String, List<VfxCameraFrame>> entry : cinematics.entrySet()) {
                ListTag frames = new ListTag();
                for (VfxCameraFrame frame : entry.getValue()) {
                    CompoundTag savedFrame = new CompoundTag();
                    savedFrame.putDouble("X", frame.x());
                    savedFrame.putDouble("Y", frame.y());
                    savedFrame.putDouble("Z", frame.z());
                    savedFrame.putFloat("Yaw", frame.yaw());
                    savedFrame.putFloat("Pitch", frame.pitch());
                    frames.add(savedFrame);
                }
                stored.put(entry.getKey(), frames);
            }
            tag.put("Cinematics", stored);
            return tag;
        }

        private boolean contains(String name) {
            return cinematics.containsKey(name);
        }

        private void create(String name) {
            cinematics.put(name, List.of());
            setDirty();
        }

        private void replace(String name, List<VfxCameraFrame> frames) {
            cinematics.put(name, List.copyOf(frames));
            setDirty();
        }

        private List<VfxCameraFrame> frames(String name) {
            return cinematics.get(name);
        }

        private List<String> names() {
            return cinematics.keySet().stream().sorted().toList();
        }
    }
}
