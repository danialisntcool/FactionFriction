package me.danialisntcool.factionfriction.mixin.compat;

import me.danialisntcool.factionfriction.compat.XaeroMinimapLink;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.common.minimap.highlight.HighlighterRegistry;

@Mixin(value = HighlighterRegistry.class, remap = false)
abstract class XaeroMinimapRegistryMixin {
    @Inject(method = "end", at = @At("HEAD"), remap = false)
    private void factionfriction$addClaims(CallbackInfo info) {
        XaeroMinimapLink.register((HighlighterRegistry) (Object) this);
    }
}
