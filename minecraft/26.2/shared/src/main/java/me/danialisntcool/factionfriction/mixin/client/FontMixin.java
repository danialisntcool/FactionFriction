package me.danialisntcool.factionfriction.mixin.client;

import me.danialisntcool.factionfriction.client.FlagFonts;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.network.chat.FontDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Font.class)
abstract class FontMixin {
    @Inject(method = "getGlyphSource", at = @At("HEAD"), cancellable = true)
    private void factionfriction$flagGlyph(FontDescription font, CallbackInfoReturnable<GlyphSource> result) {
        GlyphSource flag = FlagFonts.find(font);
        if (flag != null) {
            result.setReturnValue(flag);
        }
    }
}
