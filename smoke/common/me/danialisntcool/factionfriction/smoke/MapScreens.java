package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.Platform;
import me.danialisntcool.factionfriction.client.FactionClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;

final class MapScreens {
    static boolean open(String mod) {
        if (!Platform.get().loaded(mod)) {
            return false;
        }
        var minecraft = Minecraft.getInstance();
        try {
            if (mod.equals("voxelmap")) {
                SmokeShim.screen((Screen) Class.forName("com.mamiyaotaru.voxelmap.persistent.GuiPersistentMap").getConstructor(Screen.class).newInstance((Screen) null));
            } else if (mod.equals("journeymap")) {
                Class<?> manager = Class.forName("journeymap.client.ui.UIManager");
                for (int attempt = 0; attempt < 2; attempt++) {
                    manager.getMethod("getOrOpenFullscreenMap").invoke(manager.getField("INSTANCE").get(null));
                }
            } else {
                Class<?> sessions = Class.forName("xaero.map.WorldMapSession");
                Object session = sessions.getMethod("getCurrentSession").invoke(null);
                Class<?> processor = Class.forName("xaero.map.MapProcessor");
                SmokeShim.screen((Screen) Class.forName("xaero.map.gui.GuiMap")
                    .getConstructor(Screen.class, Screen.class, processor, Entity.class)
                    .newInstance(null, null, sessions.getMethod("getMapProcessor").invoke(session), minecraft.player));
            }
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException(changed);
        }
        return true;
    }

    static boolean shown(String mod) {
        return Platform.get().loaded(mod) && SmokeShim.current() != null;
    }

    static boolean current(String mod, boolean claimed) {
        var state = FactionClient.state();
        return claimed == (state.land.owner(state.port.world(), -1, -1) != null) && (!mod.equals("xaeroworldmap") || XaeroRegions.current());
    }

    static void rightClick() {
        Screen screen = SmokeShim.current();
        if (screen != null) {
            double x = screen.width * 0.55;
            double y = screen.height * 0.5;
            screen.mouseMoved(x, y);
            SmokeShim.rightClick(screen, x, y);
        }
    }

    private MapScreens() {}
}
