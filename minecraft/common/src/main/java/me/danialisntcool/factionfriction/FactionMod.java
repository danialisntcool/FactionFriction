package me.danialisntcool.factionfriction;

import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.core.ModInfo;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.server.Actor;
import me.danialisntcool.factionfriction.core.server.FactionServer;
import me.danialisntcool.factionfriction.core.server.StateStore;
import me.danialisntcool.factionfriction.server.Guard;
import me.danialisntcool.factionfriction.server.ServerBridge;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

public final class FactionMod {
    public static final Logger LOGGER = LoggerFactory.getLogger(ModInfo.NAME);
    private static final int SAVE_TICKS = 1200;
    private static final int MESSAGES_PER_SECOND = 40;

    private static FactionServer server;
    private static ServerBridge bridge;
    private static StateStore store;
    private static final Queue<Runnable> later = new ArrayDeque<>();
    private static final Map<UUID, Integer> traffic = new HashMap<>();
    private static final Set<UUID> bypassing = new HashSet<>();

    public static FactionServer server() {
        return server;
    }

    public static ServerBridge bridge() {
        return bridge;
    }

    private static Path rulesFile() {
        return Platform.get().configFolder().resolve(ModInfo.ID).resolve("server.toml");
    }

    public static void start(MinecraftServer minecraft) {
        var rules = new Rules();
        try {
            loadRules(rules);
            store = new StateStore(minecraft.getWorldPath(LevelResource.ROOT).resolve("data").resolve(ModInfo.ID).resolve("factions.json"));
            bridge = new ServerBridge(minecraft);
            server = new FactionServer(bridge, rules, store.load());
        } catch (IOException failed) {
            throw new IllegalStateException("Faction Friction stopped the server so that faction data is not overwritten", failed);
        }
        server.start();
        Compat.serverStarted(minecraft);
    }

    private static List<String> loadRules(Rules rules) throws IOException {
        var problems = rules.load(rulesFile());
        if (!problems.isEmpty()) {
            LOGGER.warn("Using defaults for invalid values in {}: {}", rulesFile(), String.join(", ", problems));
        }
        return problems;
    }

    public static List<String> reloadRules() throws IOException {
        List<String> problems = loadRules(server.rules);
        server.rulesChanged();
        return problems;
    }

    public static void saveRules() {
        try {
            server.rules.save(rulesFile());
        } catch (IOException failed) {
            LOGGER.error("Could not write {}", rulesFile(), failed);
        }
    }

    public static void tick() {
        if (server == null) {
            return;
        }
        Guard.resetActions();
        for (int waiting = later.size(); waiting > 0; waiting--) {
            later.poll().run();
        }
        server.tick();
        long ticks = bridge.ticks();
        if (ticks % 20 == 0) {
            traffic.clear();
            Compat.second(server);
        }
        if (ticks % SAVE_TICKS == 0) {
            save();
        }
    }

    public static void later(Runnable task) {
        later.add(task);
    }

    public static void save() {
        if (server == null || !server.realm.isDirty()) {
            return;
        }
        try {
            store.save(server.realm);
            server.realm.takeDirty();
        } catch (IOException failed) {
            LOGGER.error("Could not save faction data", failed);
        }
    }

    public static void stop() {
        if (server == null) {
            return;
        }
        Compat.serverStopped();
        server.stopping();
        save();
        server = null;
        bridge = null;
        store = null;
        later.clear();
        traffic.clear();
        bypassing.clear();
    }

    public static void joined(ServerPlayer player) {
        if (server != null) {
            server.joined(player.getUUID());
        }
    }

    public static void left(ServerPlayer player) {
        if (server != null) {
            Actor actor = bridge.describe(player);
            bypassing.remove(player.getUUID());
            later(() -> server.left(actor));
        }
    }

    public static void receive(ServerPlayer player, byte[] payload) {
        if (server == null) {
            return;
        }
        int sent = traffic.merge(player.getUUID(), 1, Integer::sum);
        if (sent > MESSAGES_PER_SECOND) {
            if (sent == MESSAGES_PER_SECOND + 1) {
                LOGGER.warn("Ignoring excess faction messages from {}", player.getScoreboardName());
            }
            return;
        }
        try {
            server.handle(player.getUUID(), ToServer.decode(payload));
            server.sync.flush();
        } catch (IllegalArgumentException malformed) {
            LOGGER.warn("Ignoring a malformed faction message from {}", player.getScoreboardName(), malformed);
        }
    }

    public static boolean divertsChat(ServerPlayer player, String text) {
        if (server == null || !server.comms.tuned(player.getUUID())) {
            return false;
        }
        bridge.minecraft().execute(() -> {
            if (server != null && bridge.present(player)) {
                server.comms.say(bridge.describe(player), text);
            }
        });
        return true;
    }

    public static boolean bypassing(UUID account) {
        return bypassing.contains(account);
    }

    public static boolean toggleBypass(UUID account) {
        if (bypassing.remove(account)) {
            return false;
        }
        return bypassing.add(account);
    }

    private FactionMod() {}
}
