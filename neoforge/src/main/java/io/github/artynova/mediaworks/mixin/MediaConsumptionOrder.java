package io.github.artynova.mediaworks.mixin;

import at.petrak.hexcasting.api.addldata.ADMediaHolder;
import at.petrak.hexcasting.api.utils.MediaHelper;
import java.util.Collections;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MediaHelper.class, remap = false)
abstract class MediaConsumptionOrder {
    @Inject(method = "compareMediaItem", at = @At("HEAD"), cancellable = true)
    private static void mediaworks$prioritizeCategory(ADMediaHolder first, ADMediaHolder second,
                                                      CallbackInfoReturnable<Integer> callback) {
        callback.setReturnValue(Integer.compare(first.getConsumptionPriority(), second.getConsumptionPriority()));
    }

    @ModifyArg(method = "scanPlayerForMediaStuff", index = 0, at = @At(value = "INVOKE",
        target = "Lkotlin/collections/CollectionsKt;sortWith(Ljava/util/List;Ljava/util/Comparator;)V"))
    private static List<ADMediaHolder> mediaworks$preserveDiscoveryOrder(List<ADMediaHolder> sources) {
        // The base reverses its ascending sort. Keep the original discovery order inside equal-priority groups.
        Collections.reverse(sources);
        return sources;
    }
}
