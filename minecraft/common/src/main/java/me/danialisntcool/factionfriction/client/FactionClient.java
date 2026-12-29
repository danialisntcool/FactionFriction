package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.platform.InputConstants;
import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.Platform;
import me.danialisntcool.factionfriction.compat.ClientCompat;
import me.danialisntcool.factionfriction.compat.Minimaps;
import me.danialisntcool.factionfriction.core.ModInfo;
import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.Canvas;
import me.danialisntcool.factionfriction.core.ui.Hud;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.mc.McClient;
import me.danialisntcool.factionfriction.server.NameTags;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Consumer;

public final class FactionClient {
    private static final int KEY_G = 71;
    private static final int KEY_PERIOD = 46;
    private static final int EFFECT_ROW = 26;

    private static KeyMapping menuKey;
    private static KeyMapping mapKey;
    private static KeyMapping inboxKey;
    private static KeyMapping rallyKey;
    private static ClientState state;
    private static Consumer<byte[]> sender;

    public static void prepare(Consumer<byte[]> toServer) {
        sender = toServer;
        var prefs = new Prefs();
        try {
            var problems = prefs.load(prefsFile());
            if (!problems.isEmpty()) {
                FactionMod.LOGGER.warn("Using defaults for invalid values in {}: {}", prefsFile(), String.join(", ", problems));
            }
        } catch (IOException failed) {
            FactionMod.LOGGER.warn("Could not read {}", prefsFile(), failed);
        }
        state = new ClientState(new ClientBridge(), prefs);
    }

    public static KeyMapping[] keys() {
        if (menuKey == null) {
            menuKey = McClient.key("key.factionfriction.open", KEY_G);
            inboxKey = McClient.key("key.factionfriction.inbox", InputConstants.UNKNOWN.getValue());
            mapKey = McClient.key("key.factionfriction.map", InputConstants.UNKNOWN.getValue());
            rallyKey = McClient.key("key.factionfriction.rally", KEY_PERIOD);
        }
        return new KeyMapping[] {menuKey, mapKey, inboxKey, rallyKey};
    }

    private static Path prefsFile() {
        return Platform.get().configFolder().resolve(ModInfo.ID).resolve("client.toml");
    }

    static void savePrefs() {
        try {
            state.prefs.save(prefsFile());
        } catch (IOException failed) {
            FactionMod.LOGGER.warn("Could not write {}", prefsFile(), failed);
        }
    }

    static void send(byte[] payload) {
        sender.accept(payload);
    }

    public static ClientState state() {
        return state;
    }

    public static void connected() {
        state.reset();
        state.hello();
    }

    public static void disconnected() {
        state.reset();
    }

    public static void receive(byte[] payload) {
        try {
            state.receive(ToClient.decode(payload));
        } catch (IllegalArgumentException | IndexOutOfBoundsException | java.nio.BufferUnderflowException malformed) {
            FactionMod.LOGGER.warn("Ignoring a malformed faction message from the server", malformed);
        }
    }

    public static void tick() {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        state.tick();
        ClientCompat.tick();
        Borders.tick(state, minecraft);
        while (menuKey.consumeClick()) {
            open(MainView.Tab.OVERVIEW);
        }
        while (mapKey.consumeClick()) {
            open(MainView.Tab.LAND);
        }
        while (inboxKey.consumeClick()) {
            open(MainView.Tab.INBOX);
        }
        while (rallyKey.consumeClick()) {
            if (state.own() == null) {
                state.tell("found_first", ToClient.Tone.INFO);
            } else {
                state.send(new ToServer.Rally());
            }
        }
    }

    public static void drawHud(Canvas canvas, int width, int height) {
        if (state != null && !(McClient.screen() instanceof FactionScreen)) {
            int inset = state.toasts.isEmpty() ? 0 : Math.max(effects(), Minimaps.inset(state.prefs.noticeCorner.get(), width, height));
            Hud.draw(canvas, state, width, height, Minecraft.getInstance().options.keyPlayerList.isDown(), inset);
        }
    }

    private static int effects() {
        var player = Minecraft.getInstance().player;
        if (player == null || state.prefs.noticeCorner.get() != Prefs.Corner.TOP_RIGHT) {
            return 0;
        }
        int rows = 0;
        for (var effect : player.getActiveEffects()) {
            if (effect.showIcon()) {
                rows |= Mc.beneficial(effect) ? 1 : 3;
            }
        }
        return Integer.bitCount(rows) * EFFECT_ROW;
    }

    public static void open(MainView.Tab tab) {
        if (!state.connected()) {
            McClient.chat(Component.translatable("factionfriction.menu.unavailable"));
        } else if (state.own() == null && state.self().invites().isEmpty()) {
            state.tell("found_first", ToClient.Tone.INFO);
        } else {
            state.port.show(new MainView(state, tab));
        }
    }

    public static boolean menuKey(InputConstants.Key key) {
        return menuKey != null && !menuKey.isUnbound() && menuKey.saveString().equals(key.getName());
    }

    public static Component headName(Player player, Component name) {
        return state != null && state.rules.headNames.get() ? named(player.getUUID(), state.rules.headFormat.get(), name) : name;
    }

    public static Component tabName(UUID account, Component name) {
        return state != null && state.rules.tabNames.get() ? named(account, state.rules.tabFormat.get(), name) : name;
    }

    private static Component named(UUID account, String format, Component name) {
        var identity = state.identity(account);
        FactionCard card = identity == null ? null : state.card(identity.faction());
        if (card == null) {
            return name;
        }
        return NameTags.decorate(format, new NameTags.Badge(card.id().toString(), card.tag(), card.name(), card.color(),
            state.rankName(identity.rank()), identity.rankColor()), name);
    }

    public static boolean glows(Entity entity) {
        return state != null && entity instanceof Player && state.glows(entity.getUUID());
    }

    public static int glowColor(Entity entity) {
        return state.glowColor(entity.getUUID());
    }

    private FactionClient() {}
}
