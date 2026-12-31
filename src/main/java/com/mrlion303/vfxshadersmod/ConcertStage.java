package com.mrlion303.vfxshadersmod;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

import java.util.Set;

/** Una sola altura absoluta para todos los horizontes, independiente de X y Z. */
public final class ConcertStage {
    public static final Set<String> EFFECTS = Set.of(
            "music_horizon_bars", "music_sync_bars", "oscilloscope", "milkdrop", "starfield");
    public static final double HORIZON_DISTANCE = 192.0;

    private ConcertStage() {}

    public static float offset(double eyeY, double baseY) {
        return (float) ((eyeY - baseY) / HORIZON_DISTANCE);
    }

    @FunctionalInterface
    public interface Activation {
        int run(CommandSourceStack source, String effect, Double y);
    }

    /** Al omitir Y, la base se fija en el límite inferior de la dimensión de origen. */
    public static LiteralArgumentBuilder<CommandSourceStack> enable(Activation activation) {
        var root = Commands.literal("enable");
        for (String effect : EFFECTS) {
            root.then(Commands.literal(effect)
                    .executes(c -> activation.run(c.getSource(), effect, null))
                    .then(Commands.argument("y", DoubleArgumentType.doubleArg(-4096, 4096))
                            .executes(c -> activation.run(c.getSource(), effect,
                                    DoubleArgumentType.getDouble(c, "y")))));
        }
        return root;
    }
}
