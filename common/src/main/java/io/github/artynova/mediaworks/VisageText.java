package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.casting.iota.Iota;
import net.minecraft.network.chat.Component;

import java.util.ServiceLoader;

public interface VisageText {
    Component capture(Iota input);

    final class Provider {
        static final VisageText INSTANCE = ServiceLoader.load(VisageText.class, VisageText.class.getClassLoader())
                .findFirst().orElseThrow();

        private Provider() {}
    }
}
