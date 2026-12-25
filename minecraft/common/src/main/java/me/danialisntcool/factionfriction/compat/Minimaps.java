package me.danialisntcool.factionfriction.compat;

import com.mamiyaotaru.voxelmap.VoxelConstants;
import me.danialisntcool.factionfriction.core.config.Prefs;
import net.minecraft.client.Minecraft;
import xaero.hud.minimap.BuiltInHudModules;

import java.util.ArrayList;
import java.util.List;

public final class Minimaps {
    private static final int MARGIN = 5;

    private record Box(double x, double y, double width, double height) {}

    private interface Source {
        Box box(int width, int height, double scale) throws ReflectiveOperationException;
    }

    private static final List<Source> sources = new ArrayList<>();

    static void add(String mod) {
        sources.add(switch (mod) {
            case "xaerominimap" -> Xaero::box;
            case "journeymap" -> new Journey();
            default -> Voxel::box;
        });
    }

    public static int inset(Prefs.Corner corner, int width, int height) {
        boolean right = corner == Prefs.Corner.TOP_RIGHT || corner == Prefs.Corner.BOTTOM_RIGHT;
        boolean bottom = corner == Prefs.Corner.BOTTOM_LEFT || corner == Prefs.Corner.BOTTOM_RIGHT;
        if (corner == Prefs.Corner.TOP || corner == Prefs.Corner.HIDDEN) {
            return 0;
        }
        double used = 0;
        for (Source source : List.copyOf(sources)) {
            try {
                Box box = source.box(width, height, Minecraft.getInstance().getWindow().getGuiScale());
                if (box != null && box.x + box.width / 2 > width / 2.0 == right && box.y + box.height / 2 > height / 2.0 == bottom) {
                    used = Math.max(used, bottom ? height - box.y : box.y + box.height);
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException changed) {
                sources.remove(source);
            }
        }
        return used == 0 ? 0 : Math.min(height / 2, (int) Math.ceil(used) + MARGIN);
    }

    private static final class Xaero {
        private static final int INFO = 12;

        private static Box box(int width, int height, double scale) {
            var session = BuiltInHudModules.MINIMAP.getCurrentSession();
            return session == null || !session.isActive() ? null : new Box(session.getEffectiveX(width, scale), session.getEffectiveY(height, scale),
                session.getWidth(scale), session.getHeight(scale) + INFO);
        }
    }

    private static final class Voxel {
        private static final int SIDE = 74;
        private static final int INFO = 14;

        private static Box box(int width, int height, double scale) {
            var options = VoxelConstants.getVoxelMapInstance().getMapOptions();
            if (options.hide || !options.minimapAllowed) {
                return null;
            }
            double wide = width * scale;
            double high = height * scale;
            int zoom = 1;
            while (wide / (zoom + 1) >= 320 && high / (zoom + 1) >= 240) {
                zoom++;
            }
            double side = SIDE * Math.max(1, zoom + options.sizeModifier) / scale;
            boolean right = options.mapCorner == 1 || options.mapCorner == 2;
            boolean bottom = options.mapCorner == 2 || options.mapCorner == 3;
            return new Box(right ? width - side : 0, bottom ? height - side - INFO : 0, side, side + INFO);
        }
    }

    private static final class Journey implements Source {
        private static final int INFO = 30;

        private static double read(Object target, String name) throws ReflectiveOperationException {
            var field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return ((Number) field.get(target)).doubleValue();
        }

        @Override
        public Box box(int width, int height, double scale) throws ReflectiveOperationException {
            Class<?> manager = Class.forName("journeymap.client.ui.UIManager");
            Object screens = manager.getField("INSTANCE").get(null);
            if (!(boolean) manager.getMethod("isMiniMapEnabled").invoke(screens)) {
                return null;
            }
            Object minimap = manager.getMethod("getMiniMap").invoke(screens);
            Object place = minimap == null ? null : minimap.getClass().getMethod("getDisplayVars").invoke(minimap);
            return place == null ? null : new Box(read(place, "textureX") / scale, read(place, "textureY") / scale,
                read(place, "minimapWidth") / scale, (read(place, "minimapHeight") + INFO) / scale);
        }
    }

    private Minimaps() {}
}
