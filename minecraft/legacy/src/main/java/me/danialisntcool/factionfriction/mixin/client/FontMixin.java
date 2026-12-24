package me.danialisntcool.factionfriction.mixin.client;

import me.danialisntcool.factionfriction.client.FlagFonts;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Font.class)
abstract class FontMixin {
    @Inject(method = "getFontSet", at = @At("HEAD"), cancellable = true)
    private void factionfriction$flagGlyph(ResourceLocation id, CallbackInfoReturnable<FontSet> result) {
        FontSet flag = FlagFonts.find(id);
        if (flag != null) {
            result.setReturnValue(flag);
        }
    }
}
