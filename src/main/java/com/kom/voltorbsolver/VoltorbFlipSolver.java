package com.kom.voltorbsolver;

import com.barto.cobblemonminigames.client.ui.core.LogicalViewport;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipActions;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipController;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipGame;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipSession;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipScreen;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;

@Mod(VoltorbFlipSolver.MODID)
public final class VoltorbFlipSolver {
    public static final String MODID = "voltorbflipsolver";

    public VoltorbFlipSolver(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SolverConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    public static final class SolverConfig {
        private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

        public static final ModConfigSpec.BooleanValue SHOW_OVERLAY;
        public static final ModConfigSpec.BooleanValue AUTO_FLIP_ENABLED;
        public static final ModConfigSpec.BooleanValue FLIP_TWOS;
        public static final ModConfigSpec.BooleanValue FLIP_THREES;
        public static final ModConfigSpec.IntValue FLIP_DELAY_MS;
        public static final ModConfigSpec.IntValue CONTINUE_DELAY_MS;
        public static final ModConfigSpec SPEC;

        static {
            BUILDER.push("overlay");
            SHOW_OVERLAY = BUILDER
                    .comment("Show the hidden tile values on the Voltorb Flip board.")
                    .translation("config.voltorbflipsolver.show_overlay")
                    .define("showOverlay", true);
            BUILDER.pop();

            BUILDER.push("autoFlip");
            AUTO_FLIP_ENABLED = BUILDER
                    .comment("Allow Auto-Flip to be started with the configured toggle key while a Voltorb Flip board is open.")
                    .translation("config.voltorbflipsolver.auto_flip_enabled")
                    .define("autoFlipEnabled", true);
            FLIP_TWOS = BUILDER
                    .comment("Automatically flip tiles whose hidden value is 2.")
                    .translation("config.voltorbflipsolver.flip_twos")
                    .define("flipTwos", true);
            FLIP_THREES = BUILDER
                    .comment("Automatically flip tiles whose hidden value is 3.")
                    .translation("config.voltorbflipsolver.flip_threes")
                    .define("flipThrees", true);
            FLIP_DELAY_MS = BUILDER
                    .comment("Delay between automatic flips, in milliseconds.")
                    .translation("config.voltorbflipsolver.flip_delay_ms")
                    .defineInRange("flipDelayMs", 400, 150, 3000);
            CONTINUE_DELAY_MS = BUILDER
                    .comment("Wait after pressing Continue before starting the next board, in milliseconds.")
                    .translation("config.voltorbflipsolver.continue_delay_ms")
                    .defineInRange("continueDelayMs", 2000, 500, 10000);
            BUILDER.pop();

            SPEC = BUILDER.build();
        }
    }

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static final class ClientOverlay {
        private static final Field VIEWPORT_FIELD = findViewportField();
        private static final Method SEND_METHOD = findSendMethod();
        private static final Field PHASE_FIELD = findPhaseField();

        // This is a persistent mode toggle, not a per-board start/stop switch.
        private static boolean toggleRequested;
        private static boolean autoFlipEnabled;
        private static long nextFlipAt;
        private static int autoFlipBoardId = -1;
        private static boolean continuePending;

        private static Field findViewportField() {
            try {
                Field field = VoltorbFlipScreen.class.getDeclaredField("viewport");
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        private static Method findSendMethod() {
            try {
                Method method = VoltorbFlipScreen.class.getDeclaredMethod("send", int.class, int.class);
                method.setAccessible(true);
                return method;
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        private static Field findPhaseField() {
            try {
                Field field = VoltorbFlipScreen.class.getDeclaredField("phase");
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        @SubscribeEvent
        public static void onKeyInput(InputEvent.Key event) {
            Minecraft mc = Minecraft.getInstance();
            if (event.getAction() != GLFW.GLFW_PRESS
                    || !(mc.screen instanceof VoltorbFlipScreen)) {
                return;
            }

            if (AutoFlipKeybind.TOGGLE.matches(event.getKey(), event.getScanCode())) {
                toggleRequested = true;
            }
        }

        @SubscribeEvent
        public static void clientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (!(mc.screen instanceof VoltorbFlipScreen screen)
                    || mc.getSingleplayerServer() == null || mc.player == null) {
                // Keep the mode enabled when leaving a board. It will resume on the next board.
                autoFlipBoardId = -1;
                continuePending = false;
                toggleRequested = false;
                return;
            }

            if (toggleRequested) {
                toggleRequested = false;
                if (!SolverConfig.AUTO_FLIP_ENABLED.get()) {
                    autoFlipEnabled = false;
                    mc.player.displayClientMessage(Component.literal("Auto-Flip is disabled in the mod config."), true);
                } else {
                    autoFlipEnabled = !autoFlipEnabled;
                    autoFlipBoardId = -1;
                    continuePending = false;
                    mc.player.displayClientMessage(
                            Component.literal(autoFlipEnabled
                                    ? "Auto-Flip enabled. It will keep running on new boards."
                                    : "Auto-Flip disabled."), true);
                }
            }

            if (!autoFlipEnabled || !SolverConfig.AUTO_FLIP_ENABLED.get()
                    || System.currentTimeMillis() < nextFlipAt) return;

            try {
                ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                if (sp == null) return;

                VoltorbFlipSession session =
                        VoltorbFlipController.INSTANCE.getSession$cobblemonminigames_common(sp);
                if (session == null || !session.getScreenOpen() || session.getGame() == null) return;

                VoltorbFlipGame game = session.getGame();
                int boardId = game.getBoardId();

                // A cleared board is no longer "active" in the game model, but its
                // result dialog remains open. Handle Continue before checking getActive().
                int phase = PHASE_FIELD.getInt(screen);
                if (phase == 1) {
                    // Only issue Continue once. Keep the guard set until the result dialog
                    // has actually closed, even if the server changes the board ID early.
                    if (!continuePending) {
                        SEND_METHOD.invoke(screen, 0, -1);
                        continuePending = true;
                        nextFlipAt = System.currentTimeMillis() + SolverConfig.CONTINUE_DELAY_MS.get();
                    }
                    return;
                }

                // The result dialog has closed. Start the next board only after the
                // configured transition delay has elapsed.
                if (continuePending) {
                    continuePending = false;
                    nextFlipAt = Math.max(nextFlipAt,
                            System.currentTimeMillis() + SolverConfig.CONTINUE_DELAY_MS.get());
                    return;
                }

                // Do not try to flip tiles outside the active board phase.
                if (phase != 0 || !game.getActive()) return;

                if (boardId != autoFlipBoardId) {
                    autoFlipBoardId = boardId;
                    nextFlipAt = System.currentTimeMillis() + SolverConfig.FLIP_DELAY_MS.get();
                }

                List<Integer> hiddenValues = game.getValues();
                List<Integer> publicValues = game.getPublicValues();
                if (hiddenValues == null || publicValues == null
                        || hiddenValues.size() != 25 || publicValues.size() != 25) {
                    return;
                }

                for (int index = 0; index < 25; index++) {
                    int value = hiddenValues.get(index);
                    boolean target = (value == 2 && SolverConfig.FLIP_TWOS.get())
                            || (value == 3 && SolverConfig.FLIP_THREES.get());
                    if (target && publicValues.get(index) == -1) {
                        SEND_METHOD.invoke(screen, VoltorbFlipActions.CONFIRM, index);
                        nextFlipAt = System.currentTimeMillis() + SolverConfig.FLIP_DELAY_MS.get();
                        return;
                    }
                }

                // No more configured 2/3 tiles remain. Wait for the game to show its
                // result dialog; the next tick will auto-continue if the board was cleared.
                nextFlipAt = System.currentTimeMillis() + 250L;
            } catch (InvocationTargetException e) {
                autoFlipEnabled = false;
                Throwable cause = e.getCause() == null ? e : e.getCause();
                mc.player.displayClientMessage(
                        Component.literal("Auto-Flip disabled after an error: " + cause.getClass().getSimpleName()
                                + (cause.getMessage() == null ? "" : " - " + cause.getMessage())), true);
            } catch (ReflectiveOperationException | RuntimeException e) {
                autoFlipEnabled = false;
                mc.player.displayClientMessage(
                        Component.literal("Auto-Flip disabled after an error: " + e.getClass().getSimpleName()
                                + (e.getMessage() == null ? "" : " - " + e.getMessage())), true);
            }
        }

        @SubscribeEvent
        public static void render(ScreenEvent.Render.Post event) {
            if (!(event.getScreen() instanceof VoltorbFlipScreen screen)) return;

            Minecraft mc = Minecraft.getInstance();
            if (!SolverConfig.SHOW_OVERLAY.get()) return;
            if (mc.getSingleplayerServer() == null || mc.player == null) return;

            try {
                ServerPlayer sp = mc.getSingleplayerServer().getPlayerList()
                        .getPlayer(mc.player.getUUID());
                if (sp == null) return;

                VoltorbFlipSession session =
                        VoltorbFlipController.INSTANCE.getSession$cobblemonminigames_common(sp);
                if (session == null || session.getGame() == null) return;

                VoltorbFlipGame game = session.getGame();
                List<Integer> values = game.getValues();
                if (!game.getActive() || values == null || values.size() != 25) return;

                LogicalViewport viewport = (LogicalViewport) VIEWPORT_FIELD.get(screen);
                float scale = viewport.getScale();
                int originX = viewport.getOriginX();
                int originY = viewport.getOriginY();
                GuiGraphics g = event.getGuiGraphics();

                for (int i = 0; i < 25; i++) {
                    int value = values.get(i);
                    int col = i % 5;
                    int row = i / 5;

                    float leftF = originX + (8 + col * 32) * scale;
                    float topF = originY + (8 + row * 32) * scale;
                    float sizeF = 24 * scale;
                    int left = Math.round(leftF);
                    int top = Math.round(topF);
                    int right = Math.round(leftF + sizeF);
                    int bottom = Math.round(topF + sizeF);
                    int centerX = Math.round(leftF + sizeF / 2.0f);
                    int centerY = Math.round(topF + sizeF / 2.0f);

                    int inset = Math.max(2, Math.round(2 * scale));
                    int fill = value == 0 ? 0x88D82020 : 0x7730D878;
                    int textColor = value == 0 ? 0xFFFF7777 : 0xFFFFFFFF;
                    String label = value == 0 ? "V" : Integer.toString(value);

                    g.fill(left + inset, top + inset, right - inset, bottom - inset, fill);
                    g.drawCenteredString(mc.font, label, centerX, centerY - mc.font.lineHeight / 2, textColor);
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Keep the minigame usable if its screen or session is not ready.
            }
        }
    }

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class AutoFlipKeybind {
        private static final KeyMapping TOGGLE = new KeyMapping(
                "key.voltorbflipsolver.toggle_auto_flip",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_O,
                "key.categories.voltorbflipsolver"
        );

        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE);
        }
    }
}
