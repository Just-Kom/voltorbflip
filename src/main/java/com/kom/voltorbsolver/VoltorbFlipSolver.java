package com.kom.voltorbsolver;

import com.barto.cobblemonminigames.client.ui.core.LogicalViewport;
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

import java.lang.reflect.Field;
import java.util.List;

@Mod(VoltorbFlipSolver.MODID)
public final class VoltorbFlipSolver {
    public static final String MODID = "voltorbflipsolver";

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static final class ClientOverlay {
        private static final Field VIEWPORT_FIELD = findViewportField();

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

                // The minigame renders its board in a 256x192 logical viewport.
                // Cards are drawn at (8 + column*32, 8 + row*32), each 24x24.
                // Reuse that viewport's actual transform instead of estimating screen offsets.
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
}
