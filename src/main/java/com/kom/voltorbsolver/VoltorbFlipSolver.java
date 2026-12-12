package com.kom.voltorbsolver;

import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipController;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipGame;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipSession;
import com.barto.cobblemonminigames.games.voltorbflip.VoltorbFlipScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import java.util.List;

@Mod(VoltorbFlipSolver.MODID)
public final class VoltorbFlipSolver {
    public static final String MODID = "voltorbflipsolver";

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static final class ClientOverlay {
        // Measured from the Voltorb Flip board in the user's screenshot at GUI scale 2.
        private static final float BOARD_CENTER_X_OFFSET = 24.0f;
        private static final float BOARD_CENTER_Y_OFFSET = -28.0f;
        private static final float CELL_PITCH = 59.5f;
        private static final float TILE_SIZE = 47.0f;

        @SubscribeEvent
        public static void render(ScreenEvent.Render.Post event) {
            if (!(event.getScreen() instanceof VoltorbFlipScreen screen)) return;

            Minecraft mc = Minecraft.getInstance();
            if (mc.getSingleplayerServer() == null || mc.player == null) return;

            try {
                ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                if (sp == null) return;

                VoltorbFlipSession session =
                        VoltorbFlipController.INSTANCE.getSession$cobblemonminigames_common(sp);
                if (session == null || session.getGame() == null) return;

                VoltorbFlipGame game = session.getGame();
                List<Integer> values = game.getValues();
                if (!game.getActive() || values == null || values.size() != 25) return;

                GuiGraphics g = event.getGuiGraphics();
                float centerX = screen.width / 2.0f + BOARD_CENTER_X_OFFSET;
                float centerY = screen.height / 2.0f + BOARD_CENTER_Y_OFFSET;

                for (int i = 0; i < 25; i++) {
                    int value = values.get(i);
                    int col = i % 5;
                    int row = i / 5;

                    float tileCenterX = centerX + (col - 2) * CELL_PITCH;
                    float tileCenterY = centerY + (row - 2) * CELL_PITCH;
                    int left = Math.round(tileCenterX - TILE_SIZE / 2.0f);
                    int top = Math.round(tileCenterY - TILE_SIZE / 2.0f);
                    int right = Math.round(tileCenterX + TILE_SIZE / 2.0f);
                    int bottom = Math.round(tileCenterY + TILE_SIZE / 2.0f);

                    int color = value == 0 ? 0x88FF2020 : 0x8830D878;
                    String label = value == 0 ? "V" : Integer.toString(value);
                    int textColor = value == 0 ? 0xFFFF5555 : 0xFFFFFFFF;

                    g.fill(left, top, right, bottom, color);
                    g.drawCenteredString(mc.font, label,
                            Math.round(tileCenterX), Math.round(tileCenterY - 4.0f), textColor);
                }
            } catch (Exception e) {
                // Avoid breaking the minigame screen if its session is temporarily unavailable.
            }
        }
    }
}
