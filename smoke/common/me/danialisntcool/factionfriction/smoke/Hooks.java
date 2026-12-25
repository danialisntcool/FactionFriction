package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.Platform;

import java.util.Arrays;

final class Hooks {
    static void check(String mod, String target) {
        if (Platform.get().loaded(mod)) {
            merged(target);
        }
    }

    private static void merged(String target) {
        boolean merged = false;
        try {
            Class<?> type = Class.forName(target, true, Hooks.class.getClassLoader());
            merged = Arrays.stream(type.getDeclaredMethods()).anyMatch(method -> method.getName().contains("factionfriction$"));
        } catch (Throwable broken) {
            me.danialisntcool.factionfriction.FactionMod.LOGGER.error("SMOKE hook {}", target, broken);
        }
        Smoke.check("hook." + target.substring(target.lastIndexOf('.') + 1), merged);
    }

    static void server() {
        check("create", "com.simibubi.create.content.contraptions.AbstractContraptionEntity");
        check("create", "com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity");
        check("create", "com.simibubi.create.content.kinetics.deployer.DeployerHandler");
        check("superbwarfare", "com.atsuishio.superbwarfare.tools.CustomExplosion");
        check("superbwarfare", "com.atsuishio.superbwarfare.tools.SeekTool");
        check("superbwarfare", "com.atsuishio.superbwarfare.entity.vehicle.utils.VehicleMotionUtils");
    }

    static void ships(net.minecraft.server.level.ServerLevel level) {
        if (!Platform.get().loaded("sable")) {
            return;
        }
        var pos = new net.minecraft.core.BlockPos(8, 100, 8);
        Smoke.check("ships.position", me.danialisntcool.factionfriction.compat.Compat.worldPosition(level, pos).equals(pos)
            && me.danialisntcool.factionfriction.compat.Compat.ship(level, pos) == null);
        Smoke.check("ships.active", me.danialisntcool.factionfriction.compat.Compat.shipsActive());
    }

    static void client() {
        merged(Ask.receiver());
        check("xaeroworldmap", "xaero.map.highlight.HighlighterRegistry");
        check("xaeroworldmap", "xaero.map.gui.GuiMap");
        check("xaerominimap", "xaero.common.minimap.highlight.HighlighterRegistry");
    }

    private Hooks() {}
}