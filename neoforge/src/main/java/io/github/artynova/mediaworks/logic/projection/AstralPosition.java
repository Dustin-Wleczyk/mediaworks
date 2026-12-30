package io.github.artynova.mediaworks.logic.projection;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

public record AstralPosition(Vec3 coordinates, float yaw, float pitch) {
    public static final Codec<AstralPosition> CODEC = RecordCodecBuilder.<AstralPosition>create(instance -> instance.group(
        Vec3.CODEC.fieldOf("coords").forGetter(AstralPosition::coordinates),
        Codec.FLOAT.fieldOf("yaw").forGetter(AstralPosition::yaw),
        Codec.FLOAT.fieldOf("pitch").forGetter(AstralPosition::pitch)
    ).apply(instance, AstralPosition::new)).validate(value ->
        value.valid() ? DataResult.success(value) : DataResult.error(() -> "Invalid astral position"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AstralPosition> STREAM_CODEC = StreamCodec.composite(
        Vec3.STREAM_CODEC, AstralPosition::coordinates, ByteBufCodecs.FLOAT, AstralPosition::yaw,
        ByteBufCodecs.FLOAT, AstralPosition::pitch, AstralPosition::new);

    public boolean valid() {
        return Double.isFinite(coordinates.x) && Double.isFinite(coordinates.y) && Double.isFinite(coordinates.z)
            && Float.isFinite(yaw) && Float.isFinite(pitch) && pitch >= -90 && pitch <= 90;
    }

    public Vec3 look() { return Vec3.directionFromRotation(pitch, yaw); }
}
