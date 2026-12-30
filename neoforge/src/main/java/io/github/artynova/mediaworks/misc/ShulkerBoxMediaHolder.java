package io.github.artynova.mediaworks.misc;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.addldata.ADMediaHolder;
import at.petrak.hexcasting.forge.cap.HexCapabilities;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public final class ShulkerBoxMediaHolder implements ADMediaHolder {
    private static final int SLOT_COUNT = 27;
    private static final int PRIORITY = 500;
    private final ItemStack box;

    private ShulkerBoxMediaHolder(ItemStack box) {
        this.box = box;
    }

    public static void register(RegisterCapabilitiesEvent event) {
        var items = new ArrayList<>(Items.DYED_SHULKER_BOX.asList());
        items.add(Items.SHULKER_BOX);
        event.registerItem(HexCapabilities.Item.MEDIA, (stack, context) -> new ShulkerBoxMediaHolder(stack),
                items.toArray(Item[]::new));
    }

    private static boolean isShulkerBox(Item item) {
        return item instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock;
    }

    @Override public long getMedia() { return withdrawMedia(-1, true); }
    @Override public long getMaxMedia() { return getMedia(); }
    @Override public void setMedia(long media) {}
    @Override public boolean canRecharge() { return false; }
    @Override public boolean canProvide() { return true; }
    @Override public boolean canConstructBattery() { return false; }
    @Override public int getConsumptionPriority() { return PRIORITY; }
    @Override public long insertMedia(long amount, boolean simulate) { return 0; }

    @Override
    public long withdrawMedia(long cost, boolean simulate) {
        var contents = box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        if (cost == 0 || contents.size() > SLOT_COUNT) return 0;
        var slots = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        contents.copyInto(slots);
        var holders = slots.stream()
                .filter(stack -> !stack.isEmpty() && !isShulkerBox(stack.getItem()))
                .map(stack -> HexAPI.instance().findMediaHolder(stack))
                .filter(Objects::nonNull)
                .filter(ADMediaHolder::canProvide)
                .sorted(Comparator.comparingInt(ADMediaHolder::getConsumptionPriority).reversed())
                .toList();

        long withdrawn = 0;
        for (var holder : holders) {
            var amount = holder.withdrawMedia(cost < 0 ? -1 : cost - withdrawn, simulate);
            if (amount > 0) withdrawn += Math.min(amount, Long.MAX_VALUE - withdrawn);
            if (cost >= 0 && withdrawn >= cost) break;
        }
        if (!simulate && withdrawn > 0) box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
        return withdrawn;
    }
}
