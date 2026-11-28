package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.casting.OperatorUtils;
import at.petrak.hexcasting.api.casting.RenderedSpell;
import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction;
import at.petrak.hexcasting.api.casting.castables.SpellAction;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import at.petrak.hexcasting.api.utils.TreeList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.DyeColor;

import java.util.List;

final class MaculaActions {
    private static final Add LASTING = new Add(2);
    private static final Add FLEETING = new Add(3);

    static final Action ADD = (env, image, continuation) -> {
        var stack = image.getStack();
        var action = stack.size() > 2 && stack.getLast() instanceof DoubleIota ? FLEETING : LASTING;
        return action.operate(env, image, continuation);
    };

    static final SpellAction CLEAR = new SpellAction() {
        @Override public int getArgc() { return 0; }

        @Override
        public Result execute(List<? extends Iota> args, CastingEnvironment env) throws Mishap {
            var player = caster(env);
            return spell(ignored -> Macula.clear(player));
        }
    };

    static final ConstMediaAction DIMENSIONS = new ConstMediaAction() {
        @Override public int getArgc() { return 0; }

        @Override
        public List<Iota> execute(List<? extends Iota> args, CastingEnvironment env) throws Mishap {
            var viewport = Macula.viewport(caster(env));
            return List.of(new DoubleIota(viewport.width()), new DoubleIota(viewport.height()));
        }
    };

    private static ServerPlayer caster(CastingEnvironment env) throws MishapBadCaster {
        if (env.getCastingEntity() instanceof ServerPlayer player) return player;
        throw new MishapBadCaster();
    }

    private static SpellAction.Result spell(RenderedSpell effect) {
        return new SpellAction.Result(effect, MaculaRules.ACTION_COST, List.of(), 1);
    }

    private record Add(int argc) implements SpellAction {
        @Override public int getArgc() { return argc; }

        @Override
        public Result execute(List<? extends Iota> args, CastingEnvironment env) throws Mishap {
            var player = caster(env);
            if (Macula.full(player)) throw new BlackEye("visage_cap");
            var values = List.copyOf(args);
            var position = OperatorUtils.getVec3(values, 0, argc);
            if (!(values.get(1) instanceof VisageIota visage)) {
                throw MishapInvalidIota.ofType(values.get(1), argc - 2, "mediaworks:visage");
            }
            var origin = new BlockPos(MaculaRules.roundedCoordinate(position.x), MaculaRules.roundedCoordinate(position.y),
                    MaculaRules.roundedCoordinate(position.z));
            double duration = argc == 3 ? OperatorUtils.getPositiveDouble(values, 2, argc) * 20 : -1;
            if (duration > Macula.MAX_LIFETIME) throw new BlackEye("duration_cap");
            long now = player.level().getGameTime();
            var entry = new Macula.Entry(visage, origin, now, MaculaRules.expiration(now, duration));
            return spell(ignored -> Macula.add(player, entry));
        }
    }

    private static final class BlackEye extends Mishap {
        private final String reason;

        private BlackEye(String reason) { this.reason = reason; }

        @Override public FrozenPigment accentColor(CastingEnvironment env, Context errorCtx) {
            return dyeColor(DyeColor.BLACK);
        }

        @Override protected Component errorMessage(CastingEnvironment env, Context errorCtx) {
            return error("black_eye." + reason, actionName(errorCtx.getName()));
        }

        @Override public TreeList<Iota> execute(CastingEnvironment env, Context errorCtx, TreeList<Iota> stack) {
            if (env.getCastingEntity() instanceof ServerPlayer player) {
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200));
                Macula.clear(player);
            }
            return stack;
        }
    }
}
