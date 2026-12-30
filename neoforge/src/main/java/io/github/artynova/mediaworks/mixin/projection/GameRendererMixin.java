package io.github.artynova.mediaworks.mixin.projection;

import java.util.ArrayList;
import java.util.List;
import io.github.artynova.mediaworks.client.projection.AstralProjectionClient;
import io.github.artynova.mediaworks.client.projection.AstralVisuals;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "getRequestedPostEffects", at = @At("RETURN"), cancellable = true)
    private void mediaworks$addAstralPostEffect(CallbackInfoReturnable<List<Identifier>> callback) {
        if (!AstralProjectionClient.isDissociated() || callback.getReturnValue().contains(AstralVisuals.POST_EFFECT)) return;
        var effects = new ArrayList<>(callback.getReturnValue());
        effects.add(AstralVisuals.POST_EFFECT);
        callback.setReturnValue(effects);
    }
}
