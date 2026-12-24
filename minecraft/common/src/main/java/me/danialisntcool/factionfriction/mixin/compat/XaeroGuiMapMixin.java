package me.danialisntcool.factionfriction.mixin.compat;

import me.danialisntcool.factionfriction.compat.XaeroMapLink;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.gui.GuiMap;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.MapTileSelection;
import xaero.map.gui.dropdown.rightclick.RightClickOption;

import java.util.ArrayList;

@Mixin(value = GuiMap.class, remap = false)
abstract class XaeroGuiMapMixin {
    @Shadow(remap = false) private ResourceKey<Level> rightClickDim;
    @Shadow(remap = false) private MapTileSelection mapTileSelection;

    @Inject(method = "getRightClickOptions", at = @At("RETURN"), remap = false)
    private void factionfriction$addClaimOptions(CallbackInfoReturnable<ArrayList<RightClickOption>> result) {
        XaeroMapLink.addOptions((IRightClickableElement) (Object) this, result.getReturnValue(), rightClickDim, mapTileSelection);
    }
}
