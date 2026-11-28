package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.item.HexHolderItem;
import at.petrak.hexcasting.api.item.IotaHolderItem;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import at.petrak.hexcasting.common.lib.HexDataComponents;
import com.geckolib.animatable.GeoItem;
import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import io.github.artynova.mediaworks.client.CloakRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class MagicCloak extends Item implements GeoItem, IotaHolderItem, HexHolderItem {
    public static final int DEFAULT_COLOR = 0x5B4533;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public MagicCloak(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> output, TooltipFlag flag) {
        var tooltip = new ArrayList<Component>();
        IotaHolderItem.appendHoverText(this, stack, tooltip, flag);
        tooltip.forEach(output);
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(CloakRenderer.provider());
    }

    @Override public boolean writeable(ItemStack stack) { return true; }
    @Override public boolean canWrite(ItemStack stack, Iota datum) { return true; }
    @Override public Iota emptyIota(ItemStack stack) { return new NullIota(); }

    @Override
    public void writeDatum(ItemStack stack, Iota datum) {
        if (datum == null) stack.remove(HexDataComponents.IOTA_HOLDER_IOTA.get());
        else stack.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), datum);
    }

    @Override public boolean canDrawMediaFromInventory(ItemStack stack) { return true; }
    @Override public boolean hasHex(ItemStack stack) { return readIota(stack) != null; }

    @Override
    public List<Iota> getHex(ItemStack stack, ServerLevel level) {
        var iota = readIota(stack);
        if (iota instanceof ListIota list) return List.copyOf(list.getList());
        return iota == null ? null : List.of(iota);
    }

    @Override
    public void writeHex(ItemStack stack, List<Iota> program, FrozenPigment pigment, long media) {
        writeDatum(stack, new ListIota(program));
    }

    @Override public void clearHex(ItemStack stack) { writeDatum(stack, null); }
    @Override public FrozenPigment getPigment(ItemStack stack) { return null; }
    @Override public long getMedia(ItemStack stack) { return 0; }
    @Override public long getMaxMedia(ItemStack stack) { return 0; }
    @Override public void setMedia(ItemStack stack, long media) {}
    @Override public boolean canProvideMedia(ItemStack stack) { return false; }
    @Override public boolean canRecharge(ItemStack stack) { return false; }

    public static int tint(ItemStack stack) {
        var dyed = stack.get(DataComponents.DYED_COLOR);
        return 0xff000000 | (dyed == null ? DEFAULT_COLOR : dyed.rgb());
    }
}
