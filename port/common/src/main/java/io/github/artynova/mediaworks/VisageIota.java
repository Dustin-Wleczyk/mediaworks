package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Objects;

public final class VisageIota extends Iota {
    public static final int UNBOUNDED = -1;
    private static final Codec<Integer> SIZE = Codec.intRange(UNBOUNDED, Integer.MAX_VALUE);
    private static final MapCodec<VisageIota> CODEC = RecordCodecBuilder.<VisageIota>mapCodec(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("text").forGetter(VisageIota::text),
            SIZE.fieldOf("width").forGetter(VisageIota::width),
            SIZE.fieldOf("height").forGetter(VisageIota::height)
    ).apply(instance, VisageIota::new)).validate(visage ->
            (visage.width == UNBOUNDED) == (visage.height == UNBOUNDED)
                    ? DataResult.success(visage) : DataResult.error(() -> "Both unbounded visage dimensions must be unset"));
    private static final StreamCodec<RegistryFriendlyByteBuf, VisageIota> WIRE =
            ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());
    public static final IotaType<VisageIota> TYPE = new IotaType<>() {
        @Override public MapCodec<VisageIota> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, VisageIota> streamCodec() { return WIRE; }
        @Override public int color() { return 0xffaa00; }
    };

    private final Component text;
    private final int width;
    private final int height;

    VisageIota(Component text, int width, int height) {
        super(() -> TYPE);
        this.text = text;
        this.width = width;
        this.height = height;
    }

    public Component text() { return text; }
    public int width() { return width; }
    public int height() { return height; }

    @Override public boolean isTruthy(CastingEnvironment env) { return true; }
    @Override public int hashCode() { return Objects.hash(text, width, height); }

    @Override
    protected boolean toleratesOther(Iota other) {
        return other instanceof VisageIota visage && text.equals(visage.text)
                && width == visage.width && height == visage.height;
    }

    @Override
    public Component display() {
        var label = width == UNBOUNDED ? Component.translatable("mediaworks.visage.text.unbounded")
                : Component.translatable("mediaworks.visage.text.bounded", width, height);
        return label.withStyle(ChatFormatting.GOLD);
    }
}
