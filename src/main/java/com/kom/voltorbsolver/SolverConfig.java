package com.kom.voltorbsolver;

import net.neoforged.neoforge.common.ModConfigSpec;
import com.mojang.datafixers.util.Pair;

public final class SolverConfig {
    public static final SolverConfig INSTANCE;
    public static final ModConfigSpec SPEC;

    static {
        Pair<SolverConfig, ModConfigSpec> pair =
                new ModConfigSpec.Builder().configure(SolverConfig::new);
        INSTANCE = pair.getLeft();
        SPEC = pair.getRight();
    }

    public final ModConfigSpec.BooleanValue showOverlay;
    public final ModConfigSpec.BooleanValue flipTwos;
    public final ModConfigSpec.BooleanValue flipThrees;
    public final ModConfigSpec.IntValue autoFlipDelayTicks;

    private SolverConfig(ModConfigSpec.Builder builder) {
        builder.push("overlay");
        showOverlay = builder
                .comment("Show the hidden tile values on the Voltorb Flip board.")
                .translation("voltorbflipsolver.configuration.show_overlay")
                .define("show_overlay", true);
        builder.pop();

        builder.push("auto_flip");
        flipTwos = builder
                .comment("Allow Auto-Flip to flip tiles with a value of 2.")
                .translation("voltorbflipsolver.configuration.flip_twos")
                .define("flip_twos", true);
        flipThrees = builder
                .comment("Allow Auto-Flip to flip tiles with a value of 3.")
                .translation("voltorbflipsolver.configuration.flip_threes")
                .define("flip_threes", true);
        autoFlipDelayTicks = builder
                .comment("Ticks to wait between flips. 20 ticks equals one second.")
                .translation("voltorbflipsolver.configuration.auto_flip_delay_ticks")
                .defineInRange("auto_flip_delay_ticks", 8, 2, 40);
        builder.pop();
    }

    private SolverConfig() {
        throw new UnsupportedOperationException();
    }
}
