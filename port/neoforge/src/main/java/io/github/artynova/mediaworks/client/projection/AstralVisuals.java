package io.github.artynova.mediaworks.client.projection;

import at.petrak.hexcasting.common.lib.HexAttributes;
import io.github.artynova.mediaworks.Mediaworks;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = Mediaworks.ID, value = Dist.CLIENT)
public final class AstralVisuals {
    public static final Identifier POST_EFFECT = Mediaworks.id("astral");
    private static final float FOG_COLOR = .588f;
    private static final int CLOSE_OVERLAY = 0x00888888;
    private static final int FAR_OVERLAY = 0xee111111;

    private AstralVisuals() {}

    private static float ambit(Minecraft minecraft) {
        return Math.max(1f, (float) minecraft.player.getAttributeValue(HexAttributes.AMBIT_RADIUS));
    }

    private static double squaredDistance(Minecraft minecraft) {
        return minecraft.getCameraEntity().position().distanceToSqr(minecraft.player.getEyePosition());
    }

    private static float curve(double point, double start, double end) {
        return 1f - (float) Math.pow(10, -Mth.clamp((point - start) / (end - start), 0, 1));
    }

    @SubscribeEvent
    static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (!AstralProjectionClient.isDissociated()) return;
        event.setRed(FOG_COLOR);
        event.setGreen(FOG_COLOR);
        event.setBlue(FOG_COLOR);
    }

    @SubscribeEvent
    static void fogDistance(ViewportEvent.RenderFog event) {
        if (!AstralProjectionClient.isDissociated()) return;
        var minecraft = Minecraft.getInstance();
        float ambit = ambit(minecraft);
        float fog = Math.min(ambit, event.getFarPlaneDistance());
        float limit = (ambit + 1) * (ambit + 1);
        if (squaredDistance(minecraft) > ambit * ambit) {
            fog = Mth.lerp(curve(squaredDistance(minecraft), ambit * ambit, limit), fog, Math.min(fog, 16f));
        }
        event.setNearPlaneDistance(fog * .25f);
        event.setFarPlaneDistance(fog);
        event.getFogData().skyEnd = fog * .8f;
        event.getFogData().cloudEnd = Math.min(event.getFogData().cloudEnd, fog);
    }

    @SubscribeEvent
    static void veil(RenderGuiEvent.Post event) {
        if (!AstralProjectionClient.isDissociated()) return;
        var minecraft = Minecraft.getInstance();
        float ambit = ambit(minecraft);
        float progress = curve(squaredDistance(minecraft), 0, ambit * ambit);
        int rgb = Math.round(Mth.lerp(progress, (float) ((CLOSE_OVERLAY >> 16) & 255), (float) ((FAR_OVERLAY >> 16) & 255)));
        int alpha = Math.round((FAR_OVERLAY >>> 24) * progress);
        var graphics = event.getGuiGraphics();
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(),
            alpha << 24 | rgb << 16 | rgb << 8 | rgb);
    }
}
