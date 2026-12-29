package me.danialisntcool.factionfriction.mc;

import me.danialisntcool.factionfriction.client.FactionScreen;
import me.danialisntcool.factionfriction.core.client.Eye;
import me.danialisntcool.factionfriction.core.ui.View;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.List;
import java.util.UUID;

public final class McClient {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Mc.resource("main"));

    public static KeyMapping key(String name, int code) {
        return new KeyMapping(name, code, CATEGORY);
    }

    public static Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    public static void show(View view) {
        if (screen() instanceof FactionScreen open) {
            open.show(view);
        } else {
            Minecraft.getInstance().gui.setScreen(new FactionScreen(view));
        }
    }

    public static void closeScreen() {
        Minecraft.getInstance().gui.setScreen(null);
    }

    public static void chat(Component message) {
        Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(message);
    }

    public static boolean hudHidden() {
        return Minecraft.getInstance().gui.hud.isHidden();
    }

    public static Eye eye() {
        var minecraft = Minecraft.getInstance();
        var camera = minecraft.gameRenderer.mainCamera();
        var at = camera.position();
        return new Eye(at.x, at.y, at.z, camera.yRot(), camera.xRot(), camera.getFov());
    }

    public static int modifiers() {
        var minecraft = Minecraft.getInstance();
        return (minecraft.hasShiftDown() ? 1 : 0) | (minecraft.hasControlDown() ? 2 : 0) | (minecraft.hasAltDown() ? 4 : 0);
    }

    public static PlayerSkin skin(UUID account) {
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(account);
        return info == null ? DefaultPlayerSkin.get(account) : info.getSkin();
    }

    public static UUID account(PlayerInfo info) {
        return info.getProfile().id();
    }

    public static List<String> onlineNames() {
        var connection = Minecraft.getInstance().getConnection();
        return connection == null ? List.of() : connection.getOnlinePlayers().stream().map(info -> info.getProfile().name()).sorted().toList();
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
