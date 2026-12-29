package me.danialisntcool.factionfriction.mc;

import com.mojang.blaze3d.font.GlyphProvider;
import me.danialisntcool.factionfriction.client.FactionScreen;
import me.danialisntcool.factionfriction.client.HostScreen;
import me.danialisntcool.factionfriction.core.client.Eye;
import me.danialisntcool.factionfriction.core.ui.View;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontOption;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class McClient {
    public static KeyMapping key(String name, int code) {
        return new KeyMapping(name, code, "key.categories.factionfriction");
    }

    public static Screen screen() {
        return Minecraft.getInstance().screen;
    }

    public static void show(View view) {
        if (screen() instanceof FactionScreen open) {
            open.show(view);
        } else {
            Minecraft.getInstance().setScreen(new HostScreen(view));
        }
    }

    public static void closeScreen() {
        Minecraft.getInstance().setScreen(null);
    }

    public static void chat(Component message) {
        Minecraft.getInstance().gui.getChat().addMessage(message);
    }

    public static Eye eye() {
        var minecraft = Minecraft.getInstance();
        var camera = minecraft.gameRenderer.getMainCamera();
        var at = camera.getPosition();
        return new Eye(at.x, at.y, at.z, camera.getYRot(), camera.getXRot(), minecraft.options.fov().get());
    }

    public static int modifiers() {
        return (Screen.hasShiftDown() ? 1 : 0) | (Screen.hasControlDown() ? 2 : 0) | (Screen.hasAltDown() ? 4 : 0);
    }

    public static ResourceLocation skin(UUID account) {
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(account);
        return info == null ? DefaultPlayerSkin.get(account).texture() : info.getSkin().texture();
    }

    public static UUID account(net.minecraft.client.multiplayer.PlayerInfo info) {
        return info.getProfile().getId();
    }

    public static List<String> onlineNames() {
        var connection = Minecraft.getInstance().getConnection();
        return connection == null ? List.of() : connection.getOnlinePlayers().stream().map(info -> info.getProfile().getName()).sorted().toList();
    }

    public static FontSet fontSet(ResourceLocation id, GlyphProvider provider) {
        var set = new FontSet(Minecraft.getInstance().getTextureManager(), id);
        set.reload(List.of(new GlyphProvider.Conditional(provider, FontOption.Filter.ALWAYS_PASS)), Set.of());
        return set;
    }

    public static int waterColor(ClientLevel level, BlockPos pos) {
        return BiomeColors.getAverageWaterColor(level, pos);
    }

    public static int grassColor(ClientLevel level, BlockPos pos) {
        return BiomeColors.getAverageGrassColor(level, pos);
    }

    public static int leafColor(ClientLevel level, BlockPos pos) {
        return BiomeColors.getAverageFoliageColor(level, pos);
    }

    private McClient() {}
}
