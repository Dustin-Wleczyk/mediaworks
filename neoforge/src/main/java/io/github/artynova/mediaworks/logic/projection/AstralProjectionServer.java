package io.github.artynova.mediaworks.logic.projection;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.casting.ParticleSpray;
import at.petrak.hexcasting.common.msgs.MsgCastParticleS2C;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.artynova.mediaworks.Mediaworks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Optional;

public final class AstralProjectionServer {
    public static final int CAST_COOLDOWN_TICKS = 10;
    private static final double SQUARED_BODY_MOVEMENT_LIMIT = 9.0;
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Mediaworks.ID);
    private static final net.neoforged.neoforge.registries.DeferredHolder<MobEffect, ProjectionEffect> EFFECT = EFFECTS.register("astral_projection", ProjectionEffect::new);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Mediaworks.ID);
    public static final java.util.function.Supplier<SoundEvent> AMBIENCE = SOUNDS.register("astral.ambience",
        () -> SoundEvent.createVariableRangeEvent(Mediaworks.id("astral.ambience")));
    private static final java.util.function.Supplier<SoundEvent> RETURN = SOUNDS.register("astral.return",
        () -> SoundEvent.createVariableRangeEvent(Mediaworks.id("astral.return")));
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Mediaworks.ID);
    private static final net.neoforged.neoforge.registries.DeferredHolder<AttachmentType<?>, AttachmentType<Optional<State>>> STATE = ATTACHMENTS.register("astral_projection", () -> AttachmentType.<Optional<State>>builder(Optional::empty)
        .serialize(State.CODEC.optionalFieldOf("state"), Optional::isPresent).build());
    private static final net.neoforged.neoforge.registries.DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> COOLDOWN = ATTACHMENTS.register("astral_cast_cooldown", () -> AttachmentType.builder(() -> 0).build());

    private AstralProjectionServer() {}

    private static final class ProjectionEffect extends MobEffect {
        ProjectionEffect() { super(MobEffectCategory.NEUTRAL, 0x8760b2); }
    }

    public record State(Identifier dimension, Vec3 origin, AstralPosition position, Optional<Iota> ravenmind) {
        private static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("dimension").forGetter(State::dimension),
            Vec3.CODEC.fieldOf("origin").forGetter(State::origin),
            AstralPosition.CODEC.fieldOf("position").forGetter(State::position),
            IotaType.TYPED_CODEC.optionalFieldOf("ravenmind").forGetter(State::ravenmind)
        ).apply(instance, State::new));
    }

    public static void register(IEventBus bus) {
        EFFECTS.register(bus);
        SOUNDS.register(bus);
        ATTACHMENTS.register(bus);
        bus.addListener(AstralProjectionServer::registerNetwork);
        NeoForge.EVENT_BUS.addListener(AstralProjectionServer::tick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && state(player).isPresent()) end(player, true);
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && state(player).isPresent()) end(player, false);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                state(player).filter(state -> player.hasEffect(EFFECT)).ifPresent(state -> sync(player, Optional.of(state.position())));
            }
        });
    }

    public static Optional<State> state(ServerPlayer player) { return player.getExistingData(STATE).flatMap(value -> value); }
    public static boolean isProjecting(ServerPlayer player) { return player.hasEffect(EFFECT) && state(player).isPresent(); }

    public static void start(ServerPlayer player, int ticks, Iota ravenmind) {
        if (!player.isAlive() || player.isSpectator() || isProjecting(player) || ticks <= 0) return;
        if (!player.addEffect(new MobEffectInstance(EFFECT, ticks, 0, false, false))) return;
        var position = new AstralPosition(player.position().add(0, .5, 0), player.getYHeadRot(), player.getXRot());
        player.setData(STATE, Optional.of(new State(player.level().dimension().identifier(), player.position(),
            position, Optional.ofNullable(ravenmind))));
        player.setData(COOLDOWN, 0);
        sync(player, Optional.of(position));
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var active = state(player).orElse(null);
        if (active == null) return;
        if (!player.hasEffect(EFFECT) || player.isSpectator()) end(player, false);
        else if (!active.dimension().equals(player.level().dimension().identifier())
            || active.origin().distanceToSqr(player.position()) > SQUARED_BODY_MOVEMENT_LIMIT) end(player, true);
        else if (player.getData(COOLDOWN) > 0) player.setData(COOLDOWN, player.getData(COOLDOWN) - 1);
    }

    public static boolean move(ServerPlayer player, AstralPosition position) {
        var active = state(player).orElse(null);
        if (active == null || !isProjecting(player) || !position.valid()) return false;
        var env = new StaffCastEnv(player, InteractionHand.MAIN_HAND);
        if (!active.dimension().equals(player.level().dimension().identifier())
            || !env.isVecInRangeEnvironment(position.coordinates())
            || !player.level().getWorldBorder().isWithinBounds(position.coordinates())) {
            end(player, true);
            return false;
        }
        player.setData(STATE, Optional.of(new State(active.dimension(), active.origin(), position, active.ravenmind())));
        if (!position.coordinates().equals(active.position().coordinates())) {
            var eye = position.coordinates().add(0, player.getEyeHeight(), 0);
            var particles = new MsgCastParticleS2C(ParticleSpray.cloud(eye, 1, 3), HexAPI.instance().getPigment(player));
            for (var viewer : player.level().players()) {
                if (viewer != player && viewer.position().distanceToSqr(eye) < 128 * 128) {
                    HexAPI.instance().sendPacketToPlayer(viewer, particles);
                }
            }
        }
        return true;
    }

    public static void end(ServerPlayer player, boolean abrupt) {
        if (state(player).isEmpty()) return;
        player.removeData(STATE);
        player.removeData(COOLDOWN);
        player.removeEffect(EFFECT);
        sync(player, Optional.empty());
        player.level().playSound(null, player.blockPosition(), RETURN.get(), SoundSource.PLAYERS, 1, 1);
        if (abrupt) player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 4));
    }

    public static boolean cast(ServerPlayer player) {
        var active = state(player).orElse(null);
        if (active == null || !isProjecting(player) || !player.isAlive() || player.getData(COOLDOWN) > 0) return false;
        player.setData(COOLDOWN, CAST_COOLDOWN_TICKS);
        HexAPI.instance().setStaffcastImage(player, null);
        HexAPI.instance().setPatterns(player, List.of());
        var ravenmind = active.ravenmind().orElse(null);
        if (ravenmind == null) return false;
        var vm = new CastingVM(new CastingImage(), new StaffCastEnv(player, InteractionHand.MAIN_HAND));
        var result = ravenmind instanceof ListIota list
            ? vm.queueExecuteAndWrapIotas(list.getList(), player.level())
            : vm.queueExecuteAndWrapIota(ravenmind, player.level());
        HexAPI.instance().setStaffcastImage(player, null);
        HexAPI.instance().setPatterns(player, List.of());
        if (!result.getResolutionType().getSuccess()) end(player, true);
        return result.getResolutionType().getSuccess();
    }

    private static void sync(ServerPlayer player, Optional<AstralPosition> position) {
        if (player.connection != null) HexAPI.instance().sendPacketToPlayer(player, new Sync(position));
    }

    private static void registerNetwork(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Move.TYPE, Move.CODEC, (message, context) -> {
            if (context.player() instanceof ServerPlayer player) move(player, message.position());
        });
        registrar.playToServer(Input.TYPE, Input.CODEC, (message, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                if (message.cancel()) end(player, false);
                else cast(player);
            }
        });
        registrar.playToClient(Sync.TYPE, Sync.CODEC);
    }

    public record Sync(Optional<AstralPosition> position) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Mediaworks.id("astral_projection_sync"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC =
            net.minecraft.network.codec.ByteBufCodecs.optional(AstralPosition.STREAM_CODEC).map(Sync::new, Sync::position);
        @Override public Type<Sync> type() { return TYPE; }
    }

    public record Move(AstralPosition position) implements CustomPacketPayload {
        public static final Type<Move> TYPE = new Type<>(Mediaworks.id("astral_projection_move"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Move> CODEC = AstralPosition.STREAM_CODEC.map(Move::new, Move::position);
        @Override public Type<Move> type() { return TYPE; }
    }

    public record Input(boolean cancel) implements CustomPacketPayload {
        public static final Type<Input> TYPE = new Type<>(Mediaworks.id("astral_projection_input"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Input> CODEC =
            net.minecraft.network.codec.ByteBufCodecs.BOOL.map(Input::new, Input::cancel).cast();
        @Override public Type<Input> type() { return TYPE; }
    }
}
