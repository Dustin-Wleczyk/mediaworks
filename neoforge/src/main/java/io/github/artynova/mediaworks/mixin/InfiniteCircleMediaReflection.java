package io.github.artynova.mediaworks.mixin;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.common.casting.actions.environment.OpGetMedia;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(OpGetMedia.class)
abstract class InfiniteCircleMediaReflection {
    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private void mediaworks$readInfiniteCircle(List<? extends Iota> args, CastingEnvironment env,
        CallbackInfoReturnable<List<Iota>> result) {
        if (env instanceof CircleCastEnv circle && circle.getImpetus() != null) {
            long balance = circle.getImpetus().getMedia();
            if (balance < 0) {
                // Mediaworks originally read the impetus balance, including its unlimited-media sentinel.
                result.setReturnValue(List.of(new DoubleIota((double) balance / MediaConstants.DUST_UNIT)));
            }
        }
    }
}
