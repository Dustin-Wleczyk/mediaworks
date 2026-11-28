package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.casting.iota.Iota;
import net.minecraft.network.chat.Component;
import ram.talia.moreiotas.api.casting.iota.StringIota;

import java.util.regex.Pattern;

final class StringVisageAdapter {
    private static final Pattern FORMATTING = Pattern.compile("&([1-9a-fk-orA-FK-OR])");

    private StringVisageAdapter() {}

    static Component capture(Iota input) {
        return input instanceof StringIota string
                ? Component.literal(FORMATTING.matcher(string.getString()).replaceAll("§$1")) : null;
    }
}
