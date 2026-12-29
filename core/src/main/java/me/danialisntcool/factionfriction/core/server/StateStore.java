package me.danialisntcool.factionfriction.core.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import me.danialisntcool.factionfriction.core.claim.Claim;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Member;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.core.war.SiegeRecord;
import me.danialisntcool.factionfriction.core.war.War;
import me.danialisntcool.factionfriction.core.war.WarRecord;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class StateStore {
    private static final int VERSION = 1;

    private final Path file;
    private final Path backup;

    public StateStore(Path file) {
        this.file = file;
        this.backup = file.resolveSibling(file.getFileName() + ".bak");
    }

    public Realm load() throws IOException {
        if (!Files.exists(file) && !Files.exists(backup)) {
            return new Realm();
        }
        try {
            return read(Files.exists(file) ? file : backup);
        } catch (RuntimeException damaged) {
            if (!Files.exists(backup)) {
                throw new IOException("Faction data in " + file + " cannot be read", damaged);
            }
            try {
                Realm realm = read(backup);
                Files.copy(file, file.resolveSibling(file.getFileName() + ".damaged"), StandardCopyOption.REPLACE_EXISTING);
                realm.touch();
                return realm;
            } catch (RuntimeException alsoDamaged) {
                damaged.addSuppressed(alsoDamaged);
                throw new IOException("Faction data in " + file + " and its backup cannot be read", damaged);
            }
        }
    }

    private static Realm read(Path source) throws IOException {
        return fromJson(JsonParser.parseString(Files.readString(source, StandardCharsets.UTF_8)).getAsJsonObject());
    }

    public void save(Realm realm) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path staged = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(staged, toJson(realm).toString(), StandardCharsets.UTF_8);
        if (Files.exists(file)) {
            Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.move(staged, file, StandardCopyOption.REPLACE_EXISTING);
    }

    static JsonObject toJson(Realm realm) {
        var root = new JsonObject();
        root.addProperty("version", VERSION);
        root.addProperty("heartbeat", realm.heartbeat);
        var retired = new JsonObject();
        realm.retired.forEach((persona, name) -> retired.addProperty(persona.toString(), name));
        root.add("retired", retired);
        var factions = new JsonArray();
        realm.factions.values().forEach(faction -> factions.add(faction(faction, realm)));
        root.add("factions", factions);
        var sieges = new JsonArray();
        realm.sieges.values().forEach(siege -> sieges.add(siege(siege)));
        root.add("sieges", sieges);
        var wars = new JsonArray();
        realm.wars.values().forEach(war -> wars.add(war(war)));
        root.add("wars", wars);
        var warLog = new JsonArray();
        realm.warLog.forEach(record -> warLog.add(record(record)));
        root.add("warLog", warLog);
        var camps = new JsonArray();
        realm.pendingCamps.forEach((site, faction) -> {
            var entry = site(site);
            entry.addProperty("faction", faction.toString());
            camps.add(entry);
        });
        root.add("pendingCamps", camps);
        var log = new JsonArray();
        realm.log.forEach(record -> log.add(record(record)));
        root.add("log", log);
        var cooldowns = new JsonObject();
        realm.cooldowns.forEach(cooldowns::addProperty);
        root.add("cooldowns", cooldowns);
        var bindings = new JsonObject();
        realm.bindings.forEach((entity, faction) -> bindings.addProperty(entity.toString(), faction.toString()));
        root.add("bindings", bindings);
        var profiles = new JsonObject();
        realm.profiles.forEach((account, personas) -> {
            var names = new JsonObject();
            personas.forEach((name, persona) -> names.addProperty(name, persona.toString()));
            profiles.add(account.toString(), names);
        });
        root.add("profiles", profiles);
        return root;
    }

    private static JsonObject faction(Faction faction, Realm realm) {
        var tag = new JsonObject();
        tag.addProperty("id", faction.id.toString());
        tag.addProperty("name", faction.name);
        tag.addProperty("tag", faction.tag);
        tag.addProperty("motto", faction.motto);
        tag.addProperty("color", faction.color);
        tag.addProperty("flag", Base64.getEncoder().encodeToString(FlagArt.encode(faction.flag)));
        tag.addProperty("founder", faction.founder.toString());
        tag.addProperty("createdAt", faction.createdAt);
        tag.addProperty("shieldUntil", faction.shieldUntil);
        tag.addProperty("activeSeconds", faction.activeSeconds);
        tag.addProperty("wins", faction.wins);
        tag.addProperty("losses", faction.losses);
        tag.addProperty("bonusLand", faction.bonusLand);
        tag.addProperty("tableDamage", faction.tableDamage);
        tag.addProperty("activeAt", faction.activeAt);
        if (faction.lastTable != null) {
            tag.add("lastTable", site(faction.lastTable));
            tag.addProperty("lastTurn", faction.lastTurn);
            tag.addProperty("tableBy", faction.tableBy);
        }
        if (faction.table != null) {
            tag.add("table", site(faction.table));
        }
        var ranks = new JsonArray();
        for (Rank rank : faction.ranks.values()) {
            var entry = new JsonObject();
            entry.addProperty("id", rank.id.toString());
            entry.addProperty("kind", rank.kind.name());
            entry.addProperty("name", rank.name);
            entry.addProperty("color", rank.color);
            entry.addProperty("weight", rank.weight);
            entry.addProperty("permissions", rank.permissions);
            ranks.add(entry);
        }
        tag.add("ranks", ranks);
        var members = new JsonArray();
        for (Member member : faction.members.values()) {
            var entry = new JsonObject();
            entry.addProperty("persona", member.persona.toString());
            entry.addProperty("account", member.account.toString());
            entry.addProperty("name", member.name);
            entry.addProperty("rank", member.rank.toString());
            entry.addProperty("joinedAt", member.joinedAt);
            entry.addProperty("lastSeen", member.lastSeen);
            members.add(entry);
        }
        tag.add("members", members);
        var offers = new JsonArray();
        faction.offers.forEach(offer -> offers.add(offer.toString()));
        tag.add("offers", offers);
        var inbox = new JsonArray();
        faction.inbox.forEach(letter -> inbox.add(letter(letter)));
        tag.add("inbox", inbox);
        var land = new JsonObject();
        for (ChunkRef chunk : realm.claims.land(faction.id)) {
            if (!land.has(chunk.world())) {
                land.add(chunk.world(), new JsonArray());
            }
            var cells = land.getAsJsonArray(chunk.world());
            cells.add(chunk.x());
            cells.add(chunk.z());
            cells.add(realm.claims.at(chunk).forced() ? 1 : 0);
        }
        tag.add("land", land);
        return tag;
    }

    private static void put(JsonObject tag, String key, UUID id) {
        if (id != null) {
            tag.addProperty(key, id.toString());
        }
    }

    private static UUID maybe(JsonObject tag, String key) {
        return tag.has(key) ? id(tag, key) : null;
    }

    private static JsonArray ids(java.util.Collection<UUID> ids) {
        var tag = new JsonArray();
        ids.forEach(id -> tag.add(id.toString()));
        return tag;
    }

    private static List<UUID> ids(JsonObject tag, String key) {
        var ids = new java.util.ArrayList<UUID>();
        tag.getAsJsonArray(key).forEach(id -> ids.add(UUID.fromString(id.getAsString())));
        return ids;
    }

    private static JsonObject letter(Letter letter) {
        var tag = new JsonObject();
        put(tag, "id", letter.id);
        tag.addProperty("kind", letter.kind.name());
        put(tag, "from", letter.from);
        tag.addProperty("fromName", letter.fromName);
        put(tag, "to", letter.to);
        tag.addProperty("toName", letter.toName);
        tag.addProperty("author", letter.author);
        tag.addProperty("sentAt", letter.sentAt);
        tag.addProperty("title", letter.title);
        tag.addProperty("text", letter.text);
        var args = new JsonArray();
        letter.args.forEach(args::add);
        tag.add("args", args);
        put(tag, "about", letter.about);
        tag.addProperty("status", letter.status.name());
        tag.add("readBy", ids(letter.readBy));
        return tag;
    }

    private static Letter readLetter(JsonObject tag) {
        var args = new java.util.ArrayList<String>();
        tag.getAsJsonArray("args").forEach(arg -> args.add(arg.getAsString()));
        var letter = new Letter(id(tag, "id"), Letter.Kind.valueOf(tag.get("kind").getAsString()), maybe(tag, "from"),
            tag.get("fromName").getAsString(), maybe(tag, "to"), tag.get("toName").getAsString(), tag.get("author").getAsString(),
            tag.get("sentAt").getAsLong(), tag.get("title").getAsString(), tag.get("text").getAsString(), args, maybe(tag, "about"),
            Letter.Status.valueOf(tag.get("status").getAsString()));
        letter.readBy.addAll(ids(tag, "readBy"));
        return letter;
    }

    private static JsonObject war(War war) {
        var tag = new JsonObject();
        put(tag, "id", war.id);
        put(tag, "attacker", war.attacker);
        put(tag, "defender", war.defender);
        tag.addProperty("reason", war.reason);
        tag.addProperty("author", war.author);
        tag.addProperty("declaredAt", war.declaredAt);
        tag.addProperty("stage", war.stage.name());
        tag.addProperty("startedAt", war.startedAt);
        put(tag, "peaceOffer", war.peaceOffer);
        tag.addProperty("attackWins", war.attackWins);
        tag.addProperty("defenseWins", war.defenseWins);
        tag.add("attackAllies", ids(war.attackAllies));
        tag.add("defendAllies", ids(war.defendAllies));
        return tag;
    }

    private static War readWar(JsonObject tag) {
        var war = new War(id(tag, "id"), id(tag, "attacker"), id(tag, "defender"), tag.get("reason").getAsString(),
            tag.get("author").getAsString(), tag.get("declaredAt").getAsLong());
        war.stage = War.Stage.valueOf(tag.get("stage").getAsString());
        war.startedAt = tag.get("startedAt").getAsLong();
        war.peaceOffer = maybe(tag, "peaceOffer");
        war.attackWins = tag.get("attackWins").getAsInt();
        war.defenseWins = tag.get("defenseWins").getAsInt();
        war.attackAllies.addAll(ids(tag, "attackAllies"));
        war.defendAllies.addAll(ids(tag, "defendAllies"));
        return war;
    }

    private static JsonObject record(WarRecord record) {
        var tag = new JsonObject();
        put(tag, "id", record.id());
        tag.addProperty("outcome", record.outcome().name());
        put(tag, "attacker", record.attacker());
        tag.addProperty("attackerName", record.attackerName());
        put(tag, "defender", record.defender());
        tag.addProperty("defenderName", record.defenderName());
        tag.addProperty("reason", record.reason());
        tag.addProperty("attackWins", record.attackWins());
        tag.addProperty("defenseWins", record.defenseWins());
        tag.addProperty("declaredAt", record.declaredAt());
        tag.addProperty("endedAt", record.endedAt());
        return tag;
    }

    private static JsonArray list(JsonObject tag, String key) {
        return tag.has(key) ? tag.getAsJsonArray(key) : new JsonArray();
    }

    private static JsonObject site(Site site) {
        var tag = new JsonObject();
        tag.addProperty("world", site.world());
        tag.addProperty("x", site.x());
        tag.addProperty("y", site.y());
        tag.addProperty("z", site.z());
        return tag;
    }

    private static Site site(JsonObject tag) {
        return new Site(tag.get("world").getAsString(), tag.get("x").getAsInt(), tag.get("y").getAsInt(), tag.get("z").getAsInt());
    }

    private static JsonObject siege(Siege siege) {
        var tag = new JsonObject();
        tag.addProperty("id", siege.id.toString());
        tag.addProperty("war", siege.war.toString());
        tag.add("camp", site(siege.camp));
        tag.addProperty("targetWorld", siege.target.world());
        tag.addProperty("targetX", siege.target.x());
        tag.addProperty("targetZ", siege.target.z());
        tag.addProperty("attacker", siege.attacker.toString());
        tag.addProperty("defender", siege.defender.toString());
        tag.addProperty("startsAt", siege.startsAt);
        tag.addProperty("endsAt", siege.endsAt);
        tag.addProperty("goal", siege.goal);
        tag.addProperty("breachRadius", siege.breachRadius);
        tag.addProperty("combatRadius", siege.combatRadius);
        tag.addProperty("campStrength", siege.campStrength);
        tag.addProperty("campHealth", siege.campHealth);
        tag.addProperty("attackScore", siege.attackScore);
        tag.addProperty("defenseScore", siege.defenseScore);
        tag.addProperty("holdSeconds", siege.holdSeconds);
        tag.addProperty("started", siege.started);
        put(tag, "awaited", siege.awaited);
        tag.addProperty("returnBy", siege.returnBy);
        tag.addProperty("pausedAt", siege.pausedAt);
        var patience = new JsonObject();
        siege.patience.forEach((side, left) -> patience.addProperty(side.toString(), left));
        tag.add("patience", patience);
        tag.add("returned", ids(siege.returned));
        return tag;
    }

    private static JsonObject record(SiegeRecord record) {
        var tag = new JsonObject();
        tag.addProperty("id", record.id().toString());
        tag.addProperty("outcome", record.outcome().name());
        tag.addProperty("attacker", record.attacker().toString());
        tag.addProperty("attackerName", record.attackerName());
        tag.addProperty("defender", record.defender().toString());
        tag.addProperty("defenderName", record.defenderName());
        tag.addProperty("attackScore", record.attackScore());
        tag.addProperty("defenseScore", record.defenseScore());
        tag.addProperty("world", record.world());
        tag.addProperty("x", record.x());
        tag.addProperty("z", record.z());
        tag.addProperty("endedAt", record.endedAt());
        return tag;
    }

    static Realm fromJson(JsonObject root) {
        if (root.get("version").getAsInt() > VERSION) {
            throw new JsonParseException("Faction data was written by a newer version");
        }
        var realm = new Realm();
        for (JsonElement element : root.getAsJsonArray("factions")) {
            readFaction(element.getAsJsonObject(), realm);
        }
        realm.factions.values().forEach(faction -> faction.offers.removeIf(offer -> !realm.factions.containsKey(offer)));
        for (JsonElement element : list(root, "wars")) {
            War war = readWar(element.getAsJsonObject());
            if (realm.factions.containsKey(war.attacker) && realm.factions.containsKey(war.defender)) {
                war.attackAllies.retainAll(realm.factions.keySet());
                war.defendAllies.retainAll(realm.factions.keySet());
                realm.wars.put(war.id, war);
            }
        }
        for (JsonElement element : list(root, "warLog")) {
            var tag = element.getAsJsonObject();
            realm.warLog.addLast(new WarRecord(id(tag, "id"), War.Outcome.valueOf(tag.get("outcome").getAsString()), id(tag, "attacker"),
                tag.get("attackerName").getAsString(), id(tag, "defender"), tag.get("defenderName").getAsString(), tag.get("reason").getAsString(),
                tag.get("attackWins").getAsInt(), tag.get("defenseWins").getAsInt(), tag.get("declaredAt").getAsLong(), tag.get("endedAt").getAsLong()));
        }
        for (JsonElement element : root.getAsJsonArray("sieges")) {
            if (!element.getAsJsonObject().has("war")) {
                continue;
            }
            Siege siege = readSiege(element.getAsJsonObject());
            if (realm.wars.containsKey(siege.war) && realm.factions.containsKey(siege.attacker) && siege.defender.equals(realm.claims.owner(siege.target))) {
                realm.sieges.put(siege.id, siege);
            }
        }
        for (JsonElement element : root.getAsJsonArray("pendingCamps")) {
            var entry = element.getAsJsonObject();
            UUID faction = id(entry, "faction");
            if (realm.factions.containsKey(faction)) {
                realm.pendingCamps.put(site(entry), faction);
            }
        }
        for (JsonElement element : root.getAsJsonArray("log")) {
            var tag = element.getAsJsonObject();
            realm.log.addLast(new SiegeRecord(id(tag, "id"), Siege.Outcome.valueOf(tag.get("outcome").getAsString()),
                id(tag, "attacker"), tag.get("attackerName").getAsString(), id(tag, "defender"),
                tag.get("defenderName").getAsString(), tag.get("attackScore").getAsInt(), tag.get("defenseScore").getAsInt(),
                tag.get("world").getAsString(), tag.get("x").getAsInt(), tag.get("z").getAsInt(), tag.get("endedAt").getAsLong()));
        }
        root.getAsJsonObject("cooldowns").entrySet().forEach(entry -> realm.cooldowns.put(entry.getKey(), entry.getValue().getAsLong()));
        root.getAsJsonObject("bindings").entrySet().forEach(entry -> {
            UUID faction = UUID.fromString(entry.getValue().getAsString());
            if (realm.factions.containsKey(faction)) {
                realm.bindings.put(UUID.fromString(entry.getKey()), faction);
            }
        });
        realm.heartbeat = root.has("heartbeat") ? root.get("heartbeat").getAsLong() : 0;
        if (root.has("retired")) {
            root.getAsJsonObject("retired").entrySet()
                .forEach(entry -> realm.retired.put(UUID.fromString(entry.getKey()), entry.getValue().getAsString()));
        }
        var profiles = root.has("profiles") ? root.getAsJsonObject("profiles") : new JsonObject();
        profiles.entrySet().forEach(entry -> {
            var personas = new java.util.HashMap<String, UUID>();
            entry.getValue().getAsJsonObject().entrySet()
                .forEach(profile -> personas.put(profile.getKey(), UUID.fromString(profile.getValue().getAsString())));
            realm.profiles.put(UUID.fromString(entry.getKey()), personas);
        });
        realm.takeDirty();
        return realm;
    }

    private static UUID id(JsonObject tag, String key) {
        return UUID.fromString(tag.get(key).getAsString());
    }

    private static void readFaction(JsonObject tag, Realm realm) {
        int color = tag.get("color").getAsInt();
        int[] flag = FlagArt.sanitize(FlagArt.decode(Base64.getDecoder().decode(tag.get("flag").getAsString())), color);
        var faction = new Faction(id(tag, "id"), tag.get("name").getAsString(), tag.get("tag").getAsString(), color, flag,
            tag.get("createdAt").getAsLong());
        faction.motto = tag.get("motto").getAsString();
        faction.founder = id(tag, "founder");
        faction.shieldUntil = tag.get("shieldUntil").getAsLong();
        faction.activeSeconds = tag.get("activeSeconds").getAsLong();
        faction.wins = tag.get("wins").getAsInt();
        faction.losses = tag.get("losses").getAsInt();
        faction.bonusLand = tag.has("bonusLand") ? tag.get("bonusLand").getAsInt() : 0;
        faction.tableDamage = tag.has("tableDamage") ? tag.get("tableDamage").getAsInt() : 0;
        list(tag, "inbox").forEach(letter -> faction.inbox.addLast(readLetter(letter.getAsJsonObject())));
        faction.table = tag.has("table") ? site(tag.getAsJsonObject("table")) : null;
        faction.activeAt = tag.has("activeAt") ? tag.get("activeAt").getAsLong() : 0;
        if (tag.has("lastTable")) {
            faction.lastTable = site(tag.getAsJsonObject("lastTable"));
            faction.lastTurn = tag.get("lastTurn").getAsInt();
            faction.tableBy = tag.get("tableBy").getAsLong();
        }
        for (JsonElement element : tag.getAsJsonArray("ranks")) {
            var entry = element.getAsJsonObject();
            var rank = new Rank(id(entry, "id"), Rank.Kind.valueOf(entry.get("kind").getAsString()), entry.get("name").getAsString(),
                entry.get("color").getAsInt(), entry.get("weight").getAsInt(), entry.get("permissions").getAsInt());
            faction.ranks.put(rank.id, rank);
        }
        for (JsonElement element : tag.getAsJsonArray("members")) {
            var entry = element.getAsJsonObject();
            var member = new Member(id(entry, "persona"), id(entry, "account"), entry.get("name").getAsString(), id(entry, "rank"),
                entry.get("joinedAt").getAsLong(), entry.get("lastSeen").getAsLong());
            faction.members.put(member.persona, member);
        }
        tag.getAsJsonArray("offers").forEach(offer -> faction.offers.add(UUID.fromString(offer.getAsString())));
        realm.add(faction);
        Map<String, JsonArray> land = new HashMap<>();
        tag.getAsJsonObject("land").entrySet().forEach(entry -> land.put(entry.getKey(), entry.getValue().getAsJsonArray()));
        land.forEach((world, cells) -> {
            for (int i = 0; i + 2 < cells.size(); i += 3) {
                realm.claims.put(new ChunkRef(world, cells.get(i).getAsInt(), cells.get(i + 1).getAsInt()),
                    new Claim(faction.id, cells.get(i + 2).getAsInt() == 1));
            }
        });
    }

    private static Siege readSiege(JsonObject tag) {
        var siege = new Siege(id(tag, "id"), id(tag, "war"), site(tag.getAsJsonObject("camp")),
            new ChunkRef(tag.get("targetWorld").getAsString(), tag.get("targetX").getAsInt(), tag.get("targetZ").getAsInt()),
            id(tag, "attacker"), id(tag, "defender"), tag.get("startsAt").getAsLong(), tag.get("endsAt").getAsLong(),
            tag.get("goal").getAsInt(), tag.get("breachRadius").getAsInt(), tag.get("combatRadius").getAsInt(),
            tag.get("campStrength").getAsInt());
        siege.campHealth = tag.get("campHealth").getAsInt();
        siege.attackScore = tag.get("attackScore").getAsInt();
        siege.defenseScore = tag.get("defenseScore").getAsInt();
        siege.holdSeconds = tag.get("holdSeconds").getAsInt();
        siege.started = tag.get("started").getAsBoolean();
        if (tag.has("patience")) {
            siege.awaited = maybe(tag, "awaited");
            siege.returnBy = tag.get("returnBy").getAsLong();
            siege.pausedAt = tag.get("pausedAt").getAsLong();
            tag.getAsJsonObject("patience").entrySet()
                .forEach(entry -> siege.patience.put(UUID.fromString(entry.getKey()), entry.getValue().getAsLong()));
            siege.returned.addAll(ids(tag, "returned"));
        }
        return siege;
    }
}
