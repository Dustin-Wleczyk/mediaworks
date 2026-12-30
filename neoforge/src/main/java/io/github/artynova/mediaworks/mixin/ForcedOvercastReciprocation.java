package io.github.artynova.mediaworks.mixin;

import at.petrak.hexcasting.forge.casting.MishapDamage;
import io.github.artynova.mediaworks.Reciprocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MishapDamage.class, remap = false)
abstract class ForcedOvercastReciprocation {
    // Native damage events cover the ordinary branch. Reaching this call means Hex applied
    // direct health damage after the normal damage pipeline declined the hit.
    @Inject(method = "hurt", at = @At(value = "INVOKE", target =
            "Lat/petrak/hexcasting/ktxt/AccessorWrappers;playHurtSound(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private static void mediaworks$afterForcedOvercast(LivingEntity entity, DamageSource source, float amount, CallbackInfo ci) {
        Reciprocation.afterForcedOvercast(entity, source, amount);
    }
}
