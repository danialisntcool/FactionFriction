package me.danialisntcool.factionfriction.smoke;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

final class SmokeShim {
    static void shot(String name) {
        var minecraft = Minecraft.getInstance();
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.gameRenderer.mainRenderTarget(), 1, message -> {});
    }

    static void command(ServerPlayer player, String command) {
        player.level().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS).withSuppressedOutput(), command);
    }

    static void place(ServerPlayer player, Block block, BlockPos pos) {
        var state = block.defaultBlockState();
        player.level().setBlock(pos, state, Block.UPDATE_ALL);
        block.setPlacedBy(player.level(), pos, state, player, new net.minecraft.world.item.ItemStack(block));
    }

    static void allowCommands(ServerPlayer player) {
        player.level().getServer().getPlayerList().op(player.nameAndId());
    }

    static void tabList(boolean shown) {
        Minecraft.getInstance().options.keyPlayerList.setDown(shown);
    }

    static void stranger(java.util.UUID id, String name, double x, double y, double z) {
        var minecraft = Minecraft.getInstance();
        var player = new net.minecraft.client.player.RemotePlayer(minecraft.level, new com.mojang.authlib.GameProfile(id, name));
        player.setPos(x, y, z);
        player.xo = x;
        player.yo = y;
        player.zo = z;
        player.setId(900000 + name.length());
        minecraft.level.addEntity(player);
    }

    static void thirdPerson() {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
    }

    static Screen current() {
        return Minecraft.getInstance().gui.screen();
    }

    static void rightClick(Screen screen, double x, double y) {
        var event = new MouseButtonEvent(x, y, new MouseButtonInfo(1, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    static void screen(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    private SmokeShim() {}
}
