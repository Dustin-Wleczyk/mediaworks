package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.casting.OperatorUtils;
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction;
import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.utils.MediaHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.BiFunction;

final class MediaActions {
    static final ConstMediaAction CLOAK = action(0, (args, env) -> {
        var caster = env.getCastingEntity();
        if (caster != null && caster.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof MagicCloak cloak) {
            var value = cloak.readIota(caster.getItemBySlot(EquipmentSlot.HEAD));
            if (value != null) return value;
        }
        return new NullIota();
    });

    static final ConstMediaAction ENTITY = action(1, (args, env) -> {
        var entity = OperatorUtils.getEntity(args, env.getWorld(), 0, 1);
        if (entity instanceof ServerPlayer player) return dust(playerMedia(player));
        if (entity instanceof ItemEntity item) return dust(stackMedia(item.getItem()));
        return dust(0);
    });

    static final ConstMediaAction POSITION = action(1, (args, env) -> {
        var pos = BlockPos.containing(OperatorUtils.getVec3(args, 0, 1));
        var entity = env.getWorld().getBlockEntity(pos);
        if (entity instanceof BlockEntityAbstractImpetus impetus) return dust(impetus.getMedia());
        if (!(entity instanceof Container container)) return dust(0);
        double total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            var stack = container.getItem(slot);
            if (MediaHelper.isMediaItem(stack)) total += stackMedia(stack);
        }
        return dust(total);
    });

    private static double playerMedia(ServerPlayer player) {
        return MediaHelper.scanPlayerForMediaStuff(player).stream().mapToDouble(holder -> holder.withdrawMedia(-1, true)).sum();
    }

    private static long stackMedia(ItemStack stack) {
        var holder = HexAPI.instance().findMediaHolder(stack);
        return holder == null ? 0 : holder.withdrawMedia(-1, true);
    }

    private static DoubleIota dust(double media) {
        return new DoubleIota(media / MediaConstants.DUST_UNIT);
    }

    private static ConstMediaAction action(int argc, BiFunction<List<Iota>, CastingEnvironment, Iota> body) {
        return new ConstMediaAction() {
            @Override public int getArgc() { return argc; }

            @Override
            public List<Iota> execute(List<? extends Iota> args, CastingEnvironment env) {
                return List.of(body.apply(List.copyOf(args), env));
            }

        };
    }
}
