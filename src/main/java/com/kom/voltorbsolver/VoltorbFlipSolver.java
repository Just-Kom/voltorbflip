package com.kom.voltorbsolver;

import com.barto.cobblemonminigames.client.ui.core.LogicalViewport;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipController;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipGame;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipSession;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipScreen;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.DistExecutor;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.util.List;

@Mod(VoltorbFlipSolver.MODID)
public final class VoltorbFlipSolver {
    public static final String MODID = "voltorbflipsolver";

    public VoltorbFlipSolver(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SolverConfig.SPEC);
        DistExecutor.safeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientConfigScreen.register(container));
    }

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ClientBindings {
        public static final KeyMapping TOGGLE_AUTO_FLIP = new KeyMapping(
                "key.voltorbflipsolver.toggle_auto_flip",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                "key.categories.voltorbflipsolver"
        );

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE_AUTO_FLIP);
        }
    }

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static final class ClientOverlay {
        private static final Field VIEWPORT_FIELD = findViewportField();
        private static volatile boolean autoFlipRunning;
        private static volatile boolean actionQueued;
        private static long nextActionTick;
        private static long clientTick;

        private static Field findViewportField() {
            try {
                Field field = VoltorbFlipScreen.class.getDeclaredField("viewport");
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        @SubscribeEvent
        public static void clientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            clientTick++;

            if (!(mc.screen instanceof VoltorbFlipScreen)) {
                autoFlipRunning = false;
                actionQueued = false;
                return;
            }

            while (ClientBindings.TOGGLE_AUTO_FLIP.consumeClick()) {
                autoFlipRunning = !autoFlipRunning;
                nextActionTick = clientTick;
            }

            if (!autoFlipRunning || actionQueued || clientTick < nextActionTick) return;

            MinecraftServer server = mc.getSingleplayerServer();
            if (server == null || mc.player == null) {
                autoFlipRunning = false;
                return;
            }

            int delay = SolverConfig.INSTANCE.autoFlipDelayTicks.get();
            nextActionTick = clientTick + delay;
            actionQueued = true;

            server.execute(() -> {
                try {
                    ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
                    if (player == null) {
                        autoFlipRunning = false;
                        return;
                    }

                    VoltorbFlipSession session =
                            VoltorbFlipController.INSTANCE.getSession$cobblemonminigames_common(player);
                    if (session == null || !session.getScreenOpen()) {
                        autoFlipRunning = false;
                        return;
                    }

                    VoltorbFlipGame game = session.getGame();
                    if (game == null || !game.getActive()) {
                        autoFlipRunning = false;
                        return;
                    }

                    List<Integer> values = game.getValues();
                    List<Integer> revealed = game.getPublicValues();
                    if (values == null || revealed == null
                            || values.size() != 25 || revealed.size() != 25) {
                        autoFlipRunning = false;
                        return;
                    }

                    boolean flipTwos = SolverConfig.INSTANCE.flipTwos.get();
                    boolean flipThrees = SolverConfig.INSTANCE.flipThrees.get();

                    for (int i = 0; i < 25; i++) {
                        if (revealed.get(i) != -1) continue;

                        int value = values.get(i);
                        if ((value == 2 && flipTwos) || (value == 3 && flipThrees)) {
                            // Use the minigame's own controller action on the integrated-server thread.
                            // This avoids screen-coordinate clicks and never targets a Voltorb or a 1.
                            session.setWriteValue(0);
                            session.setCursorX(i % 5);
                            session.setCursorY(i / 5);
                            VoltorbFlipController.INSTANCE.handleAction(player, 0, -1);
                            return;
                        }
                    }

                    // No unrevealed 2s or 3s remain on this board.
                    autoFlipRunning = false;
                } finally {
                    actionQueued = false;
                }
            });
        }

        @SubscribeEvent
        public static void render(ScreenEvent.Render.Post event) {
            if (!(event.getScreen() instanceof VoltorbFlipScreen screen)) return;

            Minecraft mc = Minecraft.getInstance();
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

                if (SolverConfig.INSTANCE.showOverlay.get()) {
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
                        g.drawCenteredString(mc.font, label, centerX,
                                centerY - mc.font.lineHeight / 2, textColor);
                    }
                }

                String status = autoFlipRunning ? "Auto-Flip: ON (G to stop)" : "Auto-Flip: OFF (G to start)";
                g.drawString(mc.font, status, 8, 8, autoFlipRunning ? 0xFF55FF77 : 0xFFFFFFFF, true);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Keep the minigame usable if its screen or session is not ready.
            }
        }
    }
}
