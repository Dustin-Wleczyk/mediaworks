package io.github.artynova.mediaworks.casting.pattern.spell.great;

import at.petrak.hexcasting.api.casting.OperatorUtils;
import at.petrak.hexcasting.api.casting.ParticleSpray;
import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster;
import at.petrak.hexcasting.api.casting.mishaps.MishapImmuneEntity;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import at.petrak.hexcasting.common.lib.hex.HexImageComponents;
import io.github.artynova.mediaworks.logic.projection.AstralProjectionServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

public final class OpAstralProjection {
    private OpAstralProjection() {}

    public static final Action INSTANCE = (env, image, continuation) -> {
        if (image.getStack().isEmpty()) throw new MishapNotEnoughArgs(1, 0);
        double duration = OperatorUtils.getPositiveDouble(image.getStack().takeRight(1), 0, 1);
        if (!(env.getCastingEntity() instanceof ServerPlayer player)) throw new MishapBadCaster();
        if (AstralProjectionServer.isProjecting(player)) throw new MishapImmuneEntity(player);
        long cost = (long) (duration * (2 * MediaConstants.DUST_UNIT));
        if (env.extractMedia(cost, true) > 0) throw new MishapNotEnoughMedia(cost);

        var effects = new ArrayList<OperatorSideEffect>();
        if (cost > 0) effects.add(new OperatorSideEffect.ConsumeMedia(cost));
        if (env.isEnlightened()) {
            var ravenmind = image.getComponent(HexImageComponents.RAVENMIND.get());
            int ticks = (int) (duration * 20);
            effects.add(new OperatorSideEffect.AttemptSpell(
                ignored -> AstralProjectionServer.start(player, ticks, ravenmind), true, true));
        }
        effects.add(new OperatorSideEffect.Particles(ParticleSpray.burst(player.position(), 1.0, 20)));
        var result = image.copy(image.getStack().dropRight(1), 0, image.getParenthesized(),
            image.getEscapeNext(), image.getSimulateNext(), image.getOpsConsumed() + 1, image.getComponents());
        return new OperationResult(result, effects, continuation, HexEvalSounds.SPELL.get());
    };

    public static final Action POSITION = new Query(false);
    public static final Action LOOK = new Query(true);

    private record Query(boolean look) implements ConstMediaAction {
        @Override public int getArgc() { return 0; }

        @Override
        public List<Iota> execute(List<? extends Iota> args, CastingEnvironment env) {
            if (!(env.getCastingEntity() instanceof ServerPlayer player)) return List.of(new NullIota());
            var state = AstralProjectionServer.state(player).orElse(null);
            if (state == null) return List.of(new NullIota());
            var position = state.position();
            return List.of(new Vec3Iota(look ? position.look() : position.coordinates().add(0, player.getEyeHeight(), 0)));
        }
    }
}
