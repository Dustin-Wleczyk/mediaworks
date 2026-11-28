package io.github.artynova.mediaworks.mixin;

import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.mod.HexConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.artynova.mediaworks.Mediaworks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerMediaShield {
    private static final ResourceKey<Enchantment> MEDIAWORKS_SHIELD = ResourceKey.create(Registries.ENCHANTMENT,
            Mediaworks.id("media_shield"));

    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/player/Player;getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float mediaworks$absorbBeforeArmor(Player player, DamageSource source, float damage,
            Operation<Float> original) {
        if (damage <= 0 || source.is(DamageTypeTags.BYPASSES_ARMOR) || !(player instanceof ServerPlayer server)) {
            return original.call(player, source, damage);
        }
        var cloak = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!cloak.is(Mediaworks.CLOAK.get())) return original.call(player, source, damage);
        var shield = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(MEDIAWORKS_SHIELD);
        if (shield.isEmpty()) return original.call(player, source, damage);
        int level = Math.min(4, EnchantmentHelper.getItemEnchantmentLevel(shield.get(), cloak));
        if (level == 0) return original.call(player, source, damage);

        double ratio = HexConfig.common().mediaToHealthRate();
        long cost = (long) (damage * 0.1f * level * ratio);
        if (cost == 0) return original.call(player, source, damage);
        var env = new StaffCastEnv(server, InteractionHand.OFF_HAND);
        long unpaid = Math.max(0, env.extractMediaEnvironment(cost, false));
        float reduced = (float) Math.max(0, damage - (cost - unpaid) / ratio);
        return original.call(player, source, reduced);
    }
}
