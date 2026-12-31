package com.mrlion303.vfxshadersmod;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** El servidor fija la base y la altura una vez, incluso para clientes en otra dimensión. */
public final class ConcertStage {
    public static final Set<String> EFFECTS = Set.of(
            "music_horizon_bars", "music_sync_bars", "oscilloscope", "milkdrop", "starfield");
    public static final float RADIUS = 192F;

    private ConcertStage() {}

    public static float height(double base, int ceiling) {
        return (float) Math.max(RADIUS, ceiling - base);
    }

    @FunctionalInterface
    public interface Activation {
        int run(CommandSourceStack source, String effect, Vec3 anchor);
    }

    /** Un ancla nula solicita el mínimo de la dimensión del ejecutor. */
    public static LiteralArgumentBuilder<CommandSourceStack> enable(Activation activation) {
        var root = Commands.literal("enable");
        for (String effect : EFFECTS) {
            root.then(Commands.literal(effect)
                    .executes(c -> activation.run(c.getSource(), effect, null))
                    .then(Commands.argument("y", DoubleArgumentType.doubleArg(-4096, 4096))
                            .executes(c -> {
                                Vec3 source = c.getSource().getPosition();
                                return activation.run(c.getSource(), effect, new Vec3(source.x,
                                        DoubleArgumentType.getDouble(c, "y"), source.z));
                            }))
                    .then(Commands.argument("centro", Vec3Argument.vec3(false))
                            .executes(c -> activation.run(c.getSource(), effect,
                                    Vec3Argument.getVec3(c, "centro")))));
        }
        return root;
    }
}
