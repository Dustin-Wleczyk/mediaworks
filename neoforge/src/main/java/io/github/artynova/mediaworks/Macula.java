package io.github.artynova.mediaworks;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;

public final class Macula {
    static final int MAX_VISAGES = 32;
    static final int MAX_LIFETIME = 24000;
    public static final int FADE_TICKS = 20;
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Mediaworks.ID);
    private static final Codec<List<Entry>> VISAGES = Entry.CODEC.listOf(0, MAX_VISAGES);
    private static final net.neoforged.neoforge.registries.DeferredHolder<AttachmentType<?>, AttachmentType<List<Entry>>> CONTENT =
            ATTACHMENTS.register("macula", () -> AttachmentType.<List<Entry>>builder(() -> List.of())
                    .serialize(VISAGES.fieldOf("entries"), entries -> !entries.isEmpty())
                    .sync((holder, viewer) -> holder == viewer, ByteBufCodecs.fromCodecWithRegistries(VISAGES)).build());
    private static final net.neoforged.neoforge.registries.DeferredHolder<AttachmentType<?>, AttachmentType<Viewport>> VIEWPORT =
            ATTACHMENTS.register("macula_viewport", () -> AttachmentType.builder(() -> new Viewport(480, 270)).build());

    private Macula() {}

    static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
        bus.addListener((RegisterPayloadHandlersEvent event) ->
                event.registrar("1").playToServer(Viewport.TYPE, Viewport.CODEC, (viewport, context) -> {
                    if (viewport.width() > 0 && viewport.height() > 0) context.player().setData(VIEWPORT, viewport);
                }));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone event) -> {
            var player = event.getEntity();
            player.setData(VIEWPORT, event.getOriginal().getData(VIEWPORT));
        });
    }

    static Viewport viewport(ServerPlayer player) { return player.getData(VIEWPORT); }

    public static List<Entry> visible(Player player, long time) {
        var entries = player.getExistingData(CONTENT).orElseGet(List::of);
        var visible = entries.stream().filter(entry -> !entry.expired(time)).toList();
        if (player instanceof ServerPlayer && visible.size() != entries.size()) player.setData(CONTENT, visible);
        return visible;
    }

    static boolean full(ServerPlayer player) {
        return visible(player, player.level().getGameTime()).size() >= MAX_VISAGES;
    }

    static void add(ServerPlayer player, Entry entry) {
        long time = player.level().getGameTime();
        var current = new ArrayList<>(visible(player, time));
        if (current.size() < MAX_VISAGES && !entry.expired(time)) {
            current.add(entry);
            player.setData(CONTENT, List.copyOf(current));
        }
    }

    static void clear(ServerPlayer player) {
        player.setData(CONTENT, List.of());
    }

    public record Entry(VisageIota visage, BlockPos origin, long start, long end) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.<Entry>create(instance -> instance.group(
                VisageIota.TYPE.codec().codec().fieldOf("visage").forGetter(Entry::visage),
                BlockPos.CODEC.fieldOf("origin").forGetter(Entry::origin),
                Codec.LONG.fieldOf("start").forGetter(Entry::start),
                Codec.LONG.fieldOf("end").forGetter(Entry::end)
        ).apply(instance, Entry::new)).validate(entry -> entry.start >= 0 && (entry.end == -1 || entry.end >= entry.start)
                ? DataResult.success(entry) : DataResult.error(() -> "Invalid Macula lifetime"));

        public boolean expired(long time) { return end >= 0 && end <= time; }
    }

    public record Viewport(int width, int height) implements CustomPacketPayload {
        private static final Type<Viewport> TYPE = new Type<>(Mediaworks.id("macula_dimensions"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Viewport> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Viewport::width, ByteBufCodecs.VAR_INT, Viewport::height, Viewport::new);

        @Override public Type<Viewport> type() { return TYPE; }
    }
}
