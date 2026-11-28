package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.casting.eval.env.PackagedItemCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.pigment.FrozenPigment;
import at.petrak.hexcasting.common.lib.HexDamageTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.ArrayDeque;

public final class Reciprocation {
    private static final int MAX_OVERCAST_REPETITIONS = 50;
    private static final ResourceKey<Enchantment> ENCHANTMENT =
            ResourceKey.create(Registries.ENCHANTMENT, Mediaworks.id("reciprocation"));
    private static final ThreadLocal<ArrayDeque<ActiveCast>> ACTIVE_CASTS = new ThreadLocal<>();

    private Reciprocation() {}

    static void afterDamage(LivingDamageEvent.Post event) {
        if (event.getInflictedDamage() > 0) respond(event.getEntity(), event.getSource());
    }

    public static void afterForcedOvercast(LivingEntity entity, DamageSource source, float damage) {
        if (damage > 0 && source.is(HexDamageTypes.OVERCAST)) respond(entity, source);
    }

    private static void respond(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof ServerPlayer player) || !player.isAlive()) return;
        var equipped = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!(equipped.getItem() instanceof MagicCloak cloak)) return;
        var enchantment = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ENCHANTMENT);
        if (enchantment.isEmpty() || EnchantmentHelper.getItemEnchantmentLevel(enchantment.get(), equipped) == 0) return;
        var program = cloak.getHex(equipped, player.level());
        if (program == null || program.isEmpty()) return;

        var active = ACTIVE_CASTS.get();
        int repetitions = 0;
        if (active != null && source.is(HexDamageTypes.OVERCAST)) {
            for (var casting : active) {
                if (casting.player() == player) {
                    repetitions = casting.repetitions() + 1;
                    break;
                }
            }
        }
        if (repetitions >= MAX_OVERCAST_REPETITIONS) return;
        if (active == null) {
            active = new ArrayDeque<>();
            ACTIVE_CASTS.set(active);
        }
        active.push(new ActiveCast(player, repetitions));
        try {
            var env = new PackagedItemCastEnv(player, InteractionHand.OFF_HAND) {
                @Override
                public long extractMediaEnvironment(long cost, boolean simulate) {
                    return player.isCreative() ? 0 : extractMediaFromInventory(cost, canOvercast(), simulate);
                }

                @Override
                public FrozenPigment getPigment() {
                    return HexAPI.instance().getPigment(player);
                }
            };
            new CastingVM(new CastingImage(), env).queueExecuteAndWrapIotas(program, player.level());
        } finally {
            active.pop();
            if (active.isEmpty()) ACTIVE_CASTS.remove();
        }
    }

    private record ActiveCast(ServerPlayer player, int repetitions) {}
}
