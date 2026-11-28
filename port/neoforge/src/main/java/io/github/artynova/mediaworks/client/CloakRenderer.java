package io.github.artynova.mediaworks.client;

import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.constant.DataTickets;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoArmorRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.TextureLayerGeoLayer;
import io.github.artynova.mediaworks.MagicCloak;
import io.github.artynova.mediaworks.Mediaworks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class CloakRenderer extends GeoArmorRenderer<MagicCloak, HumanoidRenderState> {
    private static final Identifier BODY = Mediaworks.id("textures/models/armor/magic_cloak.png");
    private static final Identifier OVERLAY = Mediaworks.id("textures/models/armor/magic_cloak_overlay.png");

    private CloakRenderer() {
        super(new GeoModel<>() {
            @Override public Identifier getModelResource(GeoRenderState state) { return Mediaworks.id("magic_cloak"); }
            @Override public Identifier getTextureResource(GeoRenderState state) { return BODY; }
            @Override public Identifier getAnimationResource(MagicCloak cloak) { return Mediaworks.id("magic_cloak"); }
        });
        withOverlay();
    }

    public static GeoRenderProvider provider() {
        return new GeoRenderProvider() {
            private CloakRenderer renderer;

            @Override
            public GeoArmorRenderer<?, ?> getGeoArmorRenderer(ItemStack stack, EquipmentSlot slot) {
                if (slot != EquipmentSlot.HEAD) return null;
                if (renderer == null) renderer = new CloakRenderer();
                return renderer;
            }
        };
    }

    @Override
    public List<ArmorSegment> getSegmentsForSlot(HumanoidRenderState state, EquipmentSlot slot) {
        return slot == EquipmentSlot.HEAD ? List.of(ArmorSegment.HEAD, ArmorSegment.CHEST) : List.of();
    }

    @Override
    public String getBoneNameForSegment(HumanoidRenderState state, ArmorSegment segment) {
        return switch (segment) {
            case HEAD -> "armorHead";
            case CHEST -> "armorBody";
            default -> super.getBoneNameForSegment(state, segment);
        };
    }

    @Override
    public int getRenderColor(MagicCloak item, RenderData data, float partialTick) {
        return MagicCloak.tint(data.itemStack());
    }

    @Override
    public RenderType getRenderType(HumanoidRenderState state, Identifier texture) {
        return RenderTypes.entityCutout(texture);
    }

    // GeckoLib's client mixin adds GeoRenderState to the vanilla state supplied by the armor layer.
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void withOverlay() {
        withRenderLayer(new TextureLayerGeoLayer(this, OVERLAY, texture -> RenderTypes.entityCutout((Identifier) texture)) {
            @Override
            public void submitRenderTask(RenderPassInfo pass, SubmitNodeCollector collector) {
                var state = (GeoRenderState) pass.renderState();
                int prior = pass.renderColor();
                state.addGeckolibData(DataTickets.RENDER_COLOR, -1);
                try {
                    super.submitRenderTask(pass, collector);
                } finally {
                    state.addGeckolibData(DataTickets.RENDER_COLOR, prior);
                }
            }
        });
    }
}
