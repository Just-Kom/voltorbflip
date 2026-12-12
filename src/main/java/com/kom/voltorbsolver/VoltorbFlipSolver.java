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
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
import java.util.List;

@Mod(VoltorbFlipSolver.MODID)
public final class VoltorbFlipSolver {
    public static final String MODID = "voltorbflipsolver";
    public VoltorbFlipSolver() { NeoForge.EVENT_BUS.register(this); }

    @Mod.EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static final class ClientOverlay {
        private static final int CELL = 32, BOARD_W = 256, BOARD_H = 192;
        @SubscribeEvent
        public static void render(RenderGuiEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (!(mc.screen instanceof VoltorbFlipScreen) || mc.getSingleplayerServer() == null || mc.player == null) return;
            try {
                ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                if (sp == null) return;
                VoltorbFlipSession session = VoltorbFlipController.INSTANCE.getSession$cobblemonminigames_common(sp);
                if (session == null || session.getGame() == null) return;
                VoltorbFlipGame game = session.getGame();
                List<Integer> values = game.getValues();
                if (!game.getActive() || values == null || values.size() != 25) return;
                float scale = Math.min((float) mc.getWindow().getGuiScaledWidth() / BOARD_W, (float) mc.getWindow().getGuiScaledHeight() / BOARD_H);
                float left = (mc.getWindow().getGuiScaledWidth() - BOARD_W * scale) / 2.0f;
                float top = (mc.getWindow().getGuiScaledHeight() - BOARD_H * scale) / 2.0f;
                GuiGraphics g = event.getGuiGraphics();
                for (int i = 0; i < 25; i++) {
                    int value = values.get(i), col = i % 5, row = i / 5;
                    int x = Math.round(left + col * CELL * scale), y = Math.round(top + row * CELL * scale);
                    int size = Math.max(1, Math.round(CELL * scale));
                    g.fill(x + 2, y + 2, x + size - 2, y + size - 2, value == 0 ? 0x88FF2020 : 0x8830D878);
                    String label = value == 0 ? "V" : Integer.toString(value);
                    g.drawString(mc.font, label, x + (size - mc.font.width(label)) / 2, y + (size - 8) / 2, value == 0 ? 0xFFFF5555 : 0xFFFFFFFF, true);
                }
            } catch (Throwable ignored) { }
        }
    }
}
