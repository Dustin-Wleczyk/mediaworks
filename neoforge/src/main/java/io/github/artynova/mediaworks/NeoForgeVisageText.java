package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.casting.iota.Iota;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

public final class NeoForgeVisageText implements VisageText {
    @Override
    public Component capture(Iota input) {
        return ModList.get().isLoaded("moreiotas") ? StringVisageAdapter.capture(input) : null;
    }
}
