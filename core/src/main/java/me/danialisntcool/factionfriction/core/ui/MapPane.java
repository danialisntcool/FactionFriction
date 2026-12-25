package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.client.Terrain;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Tint;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class MapPane {
    private static final int GROUND = 0xFF2A2E2B;
    private static final int CONFIRM_FROM = 16;

    private final ClientState state;
    private double centerX;
    private double centerZ;
    private double fromX;
    private double fromZ;
    private boolean placed;
    private LandAction mode = LandAction.CLAIM;
    private boolean dragging;
    private boolean opposite;
    private int startX;
    private int startZ;
    private final boolean admin;
    private UUID receiver;

    public MapPane(ClientState state, boolean admin) {
        this.state = state;
        this.admin = admin;
    }

    private static LandAction reverse(LandAction action) {
        return switch (action) {
            case CLAIM -> LandAction.UNCLAIM;
            case UNCLAIM -> LandAction.CLAIM;
            case FORCE -> LandAction.UNFORCE;
            case UNFORCE -> LandAction.FORCE;
        };
    }

    public void draw(Ui ui, Rect area) {
        ui.look.panel(ui, area);
        ui.look.columns(ui, area.inset(1).top(25));
        Rect tools = area.inset(5, 4, 5, 0).top(18);
        if (admin) {
            owners(ui, tools);
        } else {
            toolbar(ui, tools);
        }
        Rect map = area.inset(1, 26, 1, 17);
        String world = state.port.world();
        if (!placed) {
            recenter();
        }
        double size = ui.prefs.mapScale.get();
        double wheel = ui.wheel(map);
        if (wheel != 0) {
            double next = Math.max(4, Math.min(48, size + Math.signum(wheel) * Math.max(1, Math.floor(size / 8))));
            centerX += (ui.mouseX - map.x() - map.w() / 2.0) * (1 / size - 1 / next);
            centerZ += (ui.mouseY - map.y() - map.h() / 2.0) * (1 / size - 1 / next);
            size = next;
            ui.prefs.mapScale.accept(Integer.toString((int) next));
        }
        pan(ui, map, size);
        int cell = (int) size;
        int midX = (int) Math.floor(centerX);
        int midZ = (int) Math.floor(centerZ);
        int originX = map.x() + map.w() / 2 - (int) Math.round((centerX - midX) * cell);
        int originZ = map.y() + map.h() / 2 - (int) Math.round((centerZ - midZ) * cell);
        int left = midX - (originX - map.x()) / cell - 1;
        int top = midZ - (originZ - map.y()) / cell - 1;
        int columns = map.w() / cell + 3;
        int rows = map.h() / cell + 3;
        ui.clip(map);
        ui.g.fill(map.x(), map.y(), map.w(), map.h(), GROUND);
        if (ui.prefs.mapTerrain.get()) {
            terrain(ui, world, midX, midZ, originX, originZ, cell);
        }
        if (ui.prefs.mapGrid.get() && cell >= 8) {
            for (int i = 0; i <= columns; i++) {
                ui.g.fill(originX + (left + i - midX) * cell, map.y(), 1, map.h(), 0x18000000);
            }
            for (int i = 0; i <= rows; i++) {
                ui.g.fill(map.x(), originZ + (top + i - midZ) * cell, map.w(), 1, 0x18000000);
            }
        }
        claims(ui, world, left, top, columns, rows, midX, midZ, originX, originZ, cell);
        sieges(ui, world, midX, midZ, originX, originZ, cell);
        int hoverX = midX + Math.floorDiv(ui.mouseX - originX, cell);
        int hoverZ = midZ + Math.floorDiv(ui.mouseY - originZ, cell);
        select(ui, map, world, hoverX, hoverZ, midX, midZ, originX, originZ, cell);
        int playerX = originX + (int) Math.round((state.port.playerX() / 16 - midX) * cell);
        int playerZ = originZ + (int) Math.round((state.port.playerZ() / 16 - midZ) * cell);
        Icons.draw(ui.g, "player", playerX - 4, playerZ - 3, 0xFF000000);
        Icons.draw(ui.g, "player", playerX - 4, playerZ - 4, 0xFFFFFFFF);
        ui.unclip();
        ui.look.columns(ui, new Rect(map.x(), map.bottom(), map.w(), 16));
        ui.g.fill(map.x(), map.bottom(), map.w(), 1, ui.look.line);
        footer(ui, new Rect(map.x() + 6, map.bottom() + 4, map.w() - 12, 10), world, hoverX, hoverZ, ui.hover(map));
    }

    private void recenter() {
        placed = true;
        centerX = state.port.playerX() / 16;
        centerZ = state.port.playerZ() / 16;
    }

    private void pan(Ui ui, Rect map, double size) {
        if (ui.pressed(map, 2)) {
            fromX = centerX;
            fromZ = centerZ;
        }
        if (ui.grab("map:pan", map, 2)) {
            centerX = fromX - ui.dragX() / size;
            centerZ = fromZ - ui.dragY() / size;
        }
        if (!ui.typing()) {
            centerX += ui.take(Keys.RIGHT) ? 2 : ui.take(Keys.LEFT) ? -2 : 0;
            centerZ += ui.take(Keys.DOWN) ? 2 : ui.take(Keys.UP) ? -2 : 0;
        }
    }

    private void owners(Ui ui, Rect area) {
        FactionCard card = state.card(receiver);
        int right = area.right();
        right = ui.choice("map:center", right, area.y(), ui.t("map.center_short"), Ui.Tone.QUIET, true, this::recenter);
        String label = ui.t("admin.owner", card == null ? ui.t("admin.nobody") : card.name());
        if (card != null) {
            ui.flag(card.texture(), new Rect(area.x() + 2, area.y() + 1, 16, 16), false);
        }
        int x = area.x() + (card == null ? 2 : 24);
        int width = Math.min(ui.g.textWidth(ui.t("admin.pick_owner")) + 14, 110);
        ui.text(label, x, area.y() + 5, right - x - width - 80, ui.look.heading);
        if (ui.button("map:owner", new Rect(right - width, area.y(), width, 17), ui.t("admin.pick_owner"), Ui.Tone.PRIMARY, !state.cards().isEmpty())) {
            FactionSheet.choose(ui, state, ui.t("admin.pick_owner"), found -> true, id -> receiver = id);
        }
        if (receiver != null) {
            ui.choice("map:nobody", right - width - 3, area.y(), ui.t("admin.nobody"), Ui.Tone.QUIET, true, () -> receiver = null);
        }
    }

    private void toolbar(Ui ui, Rect area) {
        int texts = 0;
        for (LandAction action : LandAction.values()) {
            texts += ui.g.textWidth(ui.t("map." + action.name().toLowerCase(Locale.ROOT)));
        }
        boolean icons = area.w() < texts + 66 || area.w() >= texts + 122;
        boolean narrow = area.w() < texts + 66;
        int x = area.x();
        for (LandAction action : LandAction.values()) {
            boolean allowed = state.can(action == LandAction.CLAIM || action == LandAction.UNCLAIM ? Permission.CLAIM : Permission.FORCE_LOAD);
            String key = action.name().toLowerCase(Locale.ROOT);
            String label = ui.t("map." + key);
            int width = narrow ? 18 : ui.g.textWidth(label) + (icons ? 24 : 10);
            Rect button = new Rect(x, area.y(), width, 18);
            boolean active = mode == action;
            boolean hot = allowed && ui.hover(button);
            Ui.Tone tone = active ? Ui.Tone.PRIMARY : Ui.Tone.QUIET;
            ui.look.button(ui, button, tone, allowed, hot);
            int ink = ui.look.buttonText(tone, allowed, hot);
            if (icons) {
                Icons.draw(ui.g, key, x + (narrow ? 4 : 5), area.y() + 5, ink);
            }
            if (!narrow) {
                ui.g.text(label, x + (icons ? 18 : 5), area.y() + 5, ink, false);
            }
            ui.tip(button, label + "\n" + ui.t("map." + key + ".detail"));
            if (allowed && ui.pressed(button, 0)) {
                mode = action;
                ui.sound();
            }
            x += width + 2;
        }
        Rect right = area.end(18);
        if (ui.iconButton("map:center", right, "player", ui.t("map.center"), false, true)) {
            recenter();
        }
    }

    private void terrain(Ui ui, String world, int midX, int midZ, int originX, int originZ, int cell) {
        state.terrain.prepare(world, midX, midZ);
        int left = midX - Terrain.COLUMNS / 2;
        int top = midZ - Terrain.COLUMNS / 2;
        for (int x = 0; x < Terrain.COLUMNS; ) {
            int u = Math.floorMod(left + x, Terrain.COLUMNS);
            int w = Math.min(Terrain.COLUMNS - x, Terrain.COLUMNS - u);
            for (int z = 0; z < Terrain.COLUMNS; ) {
                int v = Math.floorMod(top + z, Terrain.COLUMNS);
                int h = Math.min(Terrain.COLUMNS - z, Terrain.COLUMNS - v);
                ui.g.image(Terrain.TEXTURE, originX + (left + x - midX) * cell, originZ + (top + z - midZ) * cell, w * cell, h * cell,
                    u / (float) Terrain.COLUMNS, v / (float) Terrain.COLUMNS, (u + w) / (float) Terrain.COLUMNS, (v + h) / (float) Terrain.COLUMNS, 0xFFFFFFFF);
                z += h;
            }
            x += w;
        }
    }

    private void claims(Ui ui, String world, int left, int top, int columns, int rows, int midX, int midZ, int originX, int originZ, int cell) {
        int alpha = ui.prefs.claimOpacity.get() * 255 / 100 << 24;
        for (int j = 0; j < rows; j++) {
            int z = top + j;
            int y = originZ + (z - midZ) * cell;
            for (int i = 0; i < columns; ) {
                UUID owner = state.land.owner(world, left + i, z);
                int run = 1;
                while (i + run < columns && java.util.Objects.equals(owner, state.land.owner(world, left + i + run, z))) {
                    run++;
                }
                FactionCard card = state.card(owner);
                if (card != null) {
                    int x = originX + (left + i - midX) * cell;
                    ui.g.fill(x, y, run * cell, cell, alpha | card.color());
                    border(ui, world, owner, left + i, z, run, x, y, cell, 0xFF000000 | Tint.legible(card.color()));
                }
                i += run;
            }
        }
        for (FactionCard card : state.cards()) {
            if (card.table() != null && card.table().world().equals(world)) {
                int x = originX + (int) ((card.table().x() / 16.0 - midX) * cell);
                int y = originZ + (int) ((card.table().z() / 16.0 - midZ) * cell);
                ui.g.fill(x - 7, y - 7, 14, 14, 0xFF1A1714);
                ui.flag(card.texture(), new Rect(x - 6, y - 6, 12, 12), false);
            }
        }
    }

    private void border(Ui ui, String world, UUID owner, int chunkX, int z, int run, int x, int y, int cell, int color) {
        ui.g.fill(x, y, 1, cell, color);
        ui.g.fill(x + run * cell - 1, y, 1, cell, color);
        for (int k = 0; k < run; k++) {
            int at = x + k * cell;
            if (!owner.equals(state.land.owner(world, chunkX + k, z - 1))) {
                ui.g.fill(at, y, cell, 1, color);
            }
            if (!owner.equals(state.land.owner(world, chunkX + k, z + 1))) {
                ui.g.fill(at, y + cell - 1, cell, 1, color);
            }
            if (state.land.forced(world, chunkX + k, z)) {
                if (cell >= 11) {
                    Icons.draw(ui.g, "force", at + (cell - 9) / 2 + 1, y + (cell - 9) / 2 + 1, 0xA0000000);
                    Icons.draw(ui.g, "force", at + (cell - 9) / 2, y + (cell - 9) / 2, 0xFFFFFFFF);
                } else {
                    ui.g.fill(at + cell / 2 - 1, y + cell / 2 - 1, 2, 2, 0xFFFFFFFF);
                }
            }
        }
    }

    private void sieges(Ui ui, String world, int midX, int midZ, int originX, int originZ, int cell) {
        for (ToClient.SiegeView siege : state.sieges()) {
            if (!siege.camp().world().equals(world)) {
                continue;
            }
            ChunkRef camp = siege.camp().chunk();
            zone(ui, camp, siege.combat(), 0xFFB08BE0, midX, midZ, originX, originZ, cell);
            zone(ui, camp, siege.breach(), 0xFFF2A24C, midX, midZ, originX, originZ, cell);
            int x = originX + (siege.target().x() - midX) * cell;
            int y = originZ + (siege.target().z() - midZ) * cell;
            ui.g.fill(x, y, cell, cell, 0x60E0453A);
            Icons.draw(ui.g, "target", x + (cell - 9) / 2, y + (cell - 9) / 2, 0xFFFFFFFF);
            Icons.draw(ui.g, "war", originX + (camp.x() - midX) * cell + (cell - 9) / 2, originZ + (camp.z() - midZ) * cell + (cell - 9) / 2, 0xFFFFD98A);
        }
    }

    private void zone(Ui ui, ChunkRef center, int radius, int color, int midX, int midZ, int originX, int originZ, int cell) {
        int side = (radius * 2 + 1) * cell;
        ui.look.outline(ui, new Rect(originX + (center.x() - radius - midX) * cell, originZ + (center.z() - radius - midZ) * cell, side, side), color);
    }

    private boolean affects(LandAction action, String world, int x, int z) {
        UUID owner = state.land.owner(world, x, z);
        UUID own = state.self().faction();
        if (admin) {
            return !java.util.Objects.equals(owner, receiver);
        }
        return switch (action) {
            case CLAIM -> owner == null;
            case UNCLAIM -> own != null && own.equals(owner);
            case FORCE -> own != null && own.equals(owner) && !state.land.forced(world, x, z);
            case UNFORCE -> own != null && own.equals(owner) && state.land.forced(world, x, z);
        };
    }

    private void select(Ui ui, Rect map, String world, int x, int z, int midX, int midZ, int originX, int originZ, int cell) {
        if (!dragging && (ui.grab("map:select", map, 0) || ui.grab("map:select", map, 1))) {
            dragging = true;
            opposite = ui.pressed1() && !admin;
            startX = x;
            startZ = z;
        }
        LandAction action = dragging && opposite ? reverse(mode) : mode;
        if (!dragging) {
            if (ui.hover(map)) {
                ui.look.outline(ui, new Rect(originX + (x - midX) * cell, originZ + (z - midZ) * cell, cell + 1, cell + 1), 0xFFFFFFFF);
            }
            return;
        }
        int minX = Math.min(startX, x);
        int maxX = Math.max(startX, x);
        int minZ = Math.min(startZ, z);
        int maxZ = Math.max(startZ, z);
        long total = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
        int limit = state.rules.batch.get();
        var chosen = new ArrayList<Long>();
        if (total <= limit) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                for (int cx = minX; cx <= maxX; cx++) {
                    boolean valid = affects(action, world, cx, cz);
                    if (valid) {
                        chosen.add(ChunkRef.pack(cx, cz));
                    }
                    ui.g.fill(originX + (cx - midX) * cell, originZ + (cz - midZ) * cell, cell, cell, valid ? 0x70FFFFFF : 0x40000000);
                }
            }
        }
        Rect box = new Rect(originX + (minX - midX) * cell, originZ + (minZ - midZ) * cell, (maxX - minX + 1) * cell + 1, (maxZ - minZ + 1) * cell + 1);
        ui.look.outline(ui, box, total <= limit ? 0xFFFFFFFF : 0xFFE0453A);
        String label = total > limit ? ui.t("map.too_many", limit) : admin ? state.port.count("menu.chunks", chosen.size(), chosen.size())
            : ui.t("map." + action.name().toLowerCase(Locale.ROOT)) + ": " + chosen.size();
        int width = ui.g.textWidth(label) + 8;
        int labelX = Math.max(map.x() + 2, Math.min(map.right() - width - 2, ui.mouseX + 8));
        int labelY = Math.max(map.y() + 2, Math.min(map.bottom() - 16, ui.mouseY - 16));
        ui.look.tooltip(ui, new Rect(labelX, labelY, width, 14));
        ui.g.text(label, labelX + 4, labelY + 3, ui.look.tipText, false);
        if (ui.dropped("map:select") || !ui.holding("map:select")) {
            dragging = false;
            if (!chosen.isEmpty()) {
                apply(ui, action, world, chosen);
            }
        }
    }

    private void apply(Ui ui, LandAction action, String world, List<Long> chosen) {
        if (admin) {
            state.send(new ToServer.AdminLand(receiver, world, chosen));
            return;
        }
        Permission needed = action == LandAction.CLAIM || action == LandAction.UNCLAIM ? Permission.CLAIM : Permission.FORCE_LOAD;
        if (!state.can(needed)) {
            return;
        }
        Runnable send = () -> state.send(new ToServer.Land(action, world, chosen));
        if (action == LandAction.UNCLAIM && chosen.size() >= CONFIRM_FROM) {
            FactionCard own = state.own();
            Dialogs.confirm(ui, ui.t("map.unclaim_title", chosen.size()), ui.t("map.unclaim_detail"), ui.t("map.unclaim"), true,
                own == null ? 0x888888 : own.color(), send);
        } else {
            send.run();
        }
    }

    private void footer(Ui ui, Rect area, String world, int x, int z, boolean hovering) {
        var self = state.self();
        String limits = admin ? "" : ui.t("map.limits", self.claims(), self.claimLimit(), self.forced(), self.forceLimit());
        ui.textEnd(limits, area.right(), area.y() + 1, ui.look.text);
        int room = area.w() - ui.g.textWidth(limits) - 8;
        if (!hovering) {
            ui.text(ui.t(admin ? "admin.map_help" : "map.help"), area.x(), area.y() + 1, room, ui.look.muted);
            return;
        }
        FactionCard card = state.card(state.land.owner(world, x, z));
        String place = "X " + ((x << 4) + 8) + "  Z " + ((z << 4) + 8);
        ui.text(place + "  " + (card == null ? ui.t("map.wilderness") : card.name()), area.x(), area.y() + 1, room, ui.look.text);
    }
}
