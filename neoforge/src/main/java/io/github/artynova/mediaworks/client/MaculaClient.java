package io.github.artynova.mediaworks.client;

import io.github.artynova.mediaworks.Macula;
import io.github.artynova.mediaworks.Mediaworks;
import io.github.artynova.mediaworks.VisageIota;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Comparator;

@EventBusSubscriber(modid = Mediaworks.ID, value = Dist.CLIENT)
public final class MaculaClient {
    private static ClientPacketListener previousConnection;
    private static int previousWidth;
    private static int previousHeight;

    private MaculaClient() {}

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Mediaworks.id("macula"), (gui, ticks) -> render(gui));
    }

    @SubscribeEvent
    public static void sendViewport(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        var connection = game.getConnection();
        if (connection == null || game.player == null) {
            previousConnection = null;
            return;
        }
        int width = game.getWindow().getGuiScaledWidth();
        int height = game.getWindow().getGuiScaledHeight();
        if (connection != previousConnection || width != previousWidth || height != previousHeight) {
            ClientPacketDistributor.sendToServer(new Macula.Viewport(width, height));
            previousConnection = connection;
            previousWidth = width;
            previousHeight = height;
        }
    }

    private static void render(GuiGraphicsExtractor gui) {
        var game = Minecraft.getInstance();
        if (game.player == null || game.level == null) return;
        var font = game.font;
        long time = game.level.getGameTime();
        var entries = Macula.visible(game.player, time).stream()
                .sorted(Comparator.comparingInt(entry -> entry.origin().getZ())).toList();
        for (var entry : entries) {
            var visage = entry.visage();
            int width = visage.width() == VisageIota.UNBOUNDED ? font.width(visage.text()) : visage.width();
            if (width <= 0) continue;
            var lines = font.split(visage.text(), width);
            int count = visage.height() == VisageIota.UNBOUNDED ? lines.size()
                    : Math.min(lines.size(), visage.height() / font.lineHeight);
            int alpha = 255;
            if (entry.end() >= 0 && entry.end() - entry.start() > Macula.FADE_TICKS) {
                alpha = (int) Math.min(255, (entry.end() - time) * 255 / Macula.FADE_TICKS);
            }
            if (alpha < 9) continue;
            int color = alpha << 24 | 0xffffff;
            for (int row = 0; row < count; row++) {
                gui.text(font, lines.get(row), entry.origin().getX(),
                        entry.origin().getY() + row * font.lineHeight, color, true);
            }
        }
    }
}
