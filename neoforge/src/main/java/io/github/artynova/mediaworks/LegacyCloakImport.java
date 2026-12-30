package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.casting.eval.vm.LegacyContinuationNbt;
import at.petrak.hexcasting.api.casting.iota.BooleanIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.common.lib.HexDataComponents;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

final class LegacyCloakImport {
    private static final String OLD_CLOAK_IOTA = "mediaworks:iota";

    private LegacyCloakImport() {}

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mediaworks").then(Commands.literal("import_cloak")
                .executes(context -> {
                    var source = context.getSource();
                    var stack = source.getPlayerOrException().getMainHandItem();
                    var custom = stack.get(DataComponents.CUSTOM_DATA);
                    if (!(stack.getItem() instanceof MagicCloak cloak) || custom == null
                            || stack.has(HexDataComponents.IOTA_HOLDER_IOTA.get())) {
                        source.sendFailure(Component.literal("Hold a historical Mediaworks cloak with no native iota."));
                        return 0;
                    }
                    var tag = custom.copyTag();
                    var legacy = tag.getCompound(OLD_CLOAK_IOTA).orElse(null);
                    var value = legacy == null ? null : decode(legacy);
                    if (value == null) {
                        source.sendFailure(Component.literal("The historical cloak iota is missing or unsupported."));
                        return 0;
                    }
                    cloak.writeDatum(stack, value);
                    tag.remove(OLD_CLOAK_IOTA);
                    CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
                    source.sendSuccess(() -> Component.literal("Imported the historical cloak iota."), false);
                    return 1;
                })));
    }

    private static Iota decode(CompoundTag envelope) {
        try {
            var iota = new Decoder().read(envelope, 0);
            return IotaType.isTooLargeToSerialize(List.of(iota)) ? null : iota;
        } catch (IllegalArgumentException | NoSuchElementException | JsonParseException ignored) {
            return null;
        }
    }

    private static final class Decoder {
        private int visited;

        private Iota read(CompoundTag envelope, int depth) {
            if (++visited >= IotaType.MAX_SERIALIZATION_TOTAL || depth >= IotaType.MAX_SERIALIZATION_DEPTH) {
                throw new IllegalArgumentException("Historical cloak iota exceeds native serialization limits");
            }
            var type = envelope.getString("hexcasting:type").orElseThrow();
            var data = envelope.get("hexcasting:data");
            if (data == null) throw new IllegalArgumentException("Missing historical cloak iota payload");
            return switch (type) {
                case "hexcasting:null" -> new NullIota();
                case "hexcasting:boolean" -> new BooleanIota(require(data, ByteTag.class).asBoolean().orElseThrow());
                case "hexcasting:double", "hexcasting:pattern" -> {
                    var single = new ListTag();
                    single.add(envelope);
                    var normalized = LegacyContinuationNbt.iotas(single).get(0);
                    yield IotaType.TYPED_CODEC.parse(NbtOps.INSTANCE, normalized).result().orElseThrow();
                }
                case "hexcasting:vec3" -> readVector(data);
                case "hexcasting:list" -> {
                    var members = new ArrayList<Iota>();
                    for (var member : LegacyContinuationNbt.requireList(data, "historical cloak list")) {
                        members.add(read(require(member, CompoundTag.class), depth + 1));
                    }
                    yield new ListIota(members);
                }
                case "mediaworks:visage" -> readVisage(require(data, CompoundTag.class));
                default -> throw new IllegalArgumentException("Unknown historical cloak iota type");
            };
        }
    }

    private static Vec3Iota readVector(Tag value) {
        if (value instanceof LongArrayTag original) {
            var bits = original.getAsLongArray();
            if (bits.length != 3) throw new IllegalArgumentException("Malformed historical cloak vector");
            return new Vec3Iota(new Vec3(Double.longBitsToDouble(bits[0]), Double.longBitsToDouble(bits[1]),
                    Double.longBitsToDouble(bits[2])));
        }
        var vector = require(value, CompoundTag.class);
        return new Vec3Iota(new Vec3(vector.getDouble("x").orElseThrow(), vector.getDouble("y").orElseThrow(),
                vector.getDouble("z").orElseThrow()));
    }

    private static VisageIota readVisage(CompoundTag value) {
        if (!value.getStringOr("type", "").equals("mediaworks:text")) {
            throw new IllegalArgumentException("Unknown historical visage type");
        }
        var data = value.getCompound("data").orElseThrow();
        var text = ComponentSerialization.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(data.getString("text").orElseThrow())).result().orElseThrow();
        int width = data.getInt("width").orElseThrow();
        int height = data.getInt("height").orElseThrow();
        if (width < -1 || height < -1) throw new IllegalArgumentException("Invalid historical visage dimensions");
        return width == -1 || height == -1 ? new VisageIota(text, -1, -1) : new VisageIota(text, width, height);
    }

    private static <T extends Tag> T require(Tag value, Class<T> type) {
        if (!type.isInstance(value)) throw new IllegalArgumentException("Malformed historical cloak iota");
        return type.cast(value);
    }
}
