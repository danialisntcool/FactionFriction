package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Member;
import me.danialisntcool.factionfriction.core.model.Names;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.net.ToServer;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class Membership {
    private static final long MINUTE = 60_000L;
    private static final long DAY = 86_400_000L;

    private final FactionServer server;
    private final Map<UUID, Map<UUID, Long>> invites = new HashMap<>();

    Membership(FactionServer server) {
        this.server = server;
    }

    public List<UUID> invites(UUID persona) {
        return List.copyOf(invites.getOrDefault(persona, Map.of()).keySet());
    }

    void expireInvites() {
        long now = server.port.now();
        for (Actor actor : server.port.online()) {
            var pending = invites.get(actor.persona());
            if (pending != null && pending.values().removeIf(expiry -> expiry <= now)) {
                server.sync.self(actor);
            }
        }
        invites.values().removeIf(Map::isEmpty);
    }

    public Faction create(Actor actor, Site table, String rawName, String rawTag, int color, byte[] art) {
        var realm = server.realm;
        if (realm.factionOf(actor.persona()) != null) {
            server.sync.deny(actor, "already_member");
            return null;
        }
        if (!actor.chunk().within(table.chunk(), 1) || server.territory.tableOwner(table) != null || !server.port.tableStands(table)) {
            server.sync.deny(actor, "table_needed");
            return null;
        }
        String unsettled = server.territory.settleProblem(actor, table);
        if (unsettled != null) {
            server.sync.deny(actor, unsettled);
            return null;
        }
        String name = Names.tidy(rawName);
        String tag = Names.tidy(rawTag);
        if (!nameAllowed(actor, name, null)) {
            return null;
        }
        tag = tag.isEmpty() ? freeAcronym(name) : tag.toUpperCase(Locale.ROOT);
        if (!tagAllowed(actor, tag, null)) {
            return null;
        }
        long now = server.port.now();
        var founder = new Member(actor.persona(), actor.account(), actor.name(), null, now, now);
        int[] flag = readFlag(art, color);
        var faction = Faction.found(UUID.randomUUID(), name, tag, color, flag, founder, now);
        faction.shieldUntil = now + server.rules.newShield.get() * MINUTE;
        realm.add(faction);
        server.territory.settle(faction, table);
        invites.remove(actor.persona());
        server.sync.mail(actor);
        server.sync.card(faction);
        server.sync.identity(actor);
        server.sync.markSelf(faction.id);
        if (server.rules.announceFounding.get()) {
            server.tellEveryone("founded", Tone.GOOD, actor.name(), name);
        } else {
            server.sync.notice(actor.account(), "founded", Tone.GOOD, actor.name(), name);
        }
        return faction;
    }

    private static int[] readFlag(byte[] art, int color) {
        int[] decoded = art.length == 0 ? null : FlagArt.decode(art);
        int[] clean = FlagArt.sanitize(decoded, color);
        return FlagArt.isEmpty(clean) ? FlagArt.standard(color) : clean;
    }

    private String freeAcronym(String name) {
        int limit = server.rules.tagMax.get();
        String base = Names.acronym(name, limit);
        String tag = base;
        for (int suffix = 2; server.realm.tagged(tag) != null && suffix < 100000; suffix++) {
            String digits = Integer.toString(suffix);
            tag = Names.clip(base, Math.max(0, limit - digits.length())) + digits;
        }
        return tag;
    }

    private boolean nameAllowed(Actor actor, String name, Faction self) {
        if (!Names.validName(name, server.rules.nameMin.get(), server.rules.nameMax.get()) || blocked(name)) {
            return server.sync.deny(actor, "invalid_name", server.rules.nameMin.get(), server.rules.nameMax.get());
        }
        Faction taken = server.realm.named(name);
        return taken == null || taken == self || server.sync.deny(actor, "taken_name");
    }

    private boolean tagAllowed(Actor actor, String tag, Faction self) {
        if (!Names.validTag(tag, server.rules.tagMax.get()) || blocked(tag)) {
            return server.sync.deny(actor, "invalid_tag", server.rules.tagMax.get());
        }
        Faction taken = server.realm.tagged(tag);
        return taken == null || taken == self || server.sync.deny(actor, "taken_tag");
    }

    private boolean blocked(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return server.rules.blockedNames.get().stream().anyMatch(word -> lower.contains(word.toLowerCase(Locale.ROOT)));
    }

    Faction require(Actor actor, Permission permission) {
        Faction faction = server.realm.factionOf(actor.persona());
        if (faction == null) {
            server.sync.deny(actor, "no_faction");
            return null;
        }
        if (!faction.permits(actor.persona(), permission)) {
            server.sync.deny(actor, "no_permission");
            return null;
        }
        return faction;
    }

    private Faction requireFounder(Actor actor) {
        Faction faction = server.realm.factionOf(actor.persona());
        if (faction == null) {
            server.sync.deny(actor, "no_faction");
            return null;
        }
        if (!actor.persona().equals(faction.founder)) {
            server.sync.deny(actor, "founder_only");
            return null;
        }
        return faction;
    }

    private boolean rosterLocked(Actor actor, Faction faction) {
        return !server.realm.siegesOf(faction.id).isEmpty() && !server.sync.deny(actor, "roster_locked");
    }

    public boolean edit(Actor actor, String rawName, String rawTag, String motto, int color, byte[] art) {
        Faction faction = require(actor, Permission.EDIT_FACTION);
        if (faction == null) {
            return false;
        }
        String name = Names.tidy(rawName);
        String tag = Names.tidy(rawTag).toUpperCase(Locale.ROOT);
        if (tag.isEmpty()) {
            tag = name.equals(faction.name) ? faction.tag : freeAcronym(name);
        }
        if (!name.equals(faction.name) && !nameAllowed(actor, name, faction)
            || !tag.equals(faction.tag) && !tagAllowed(actor, tag, faction)) {
            return false;
        }
        int[] decoded = art.length == 0 ? null : FlagArt.decode(art);
        if (decoded != null) {
            int[] clean = FlagArt.sanitize(decoded, color);
            faction.flag = FlagArt.isEmpty(clean) ? FlagArt.standard(color) : clean;
        }
        faction.name = name;
        faction.tag = tag;
        faction.motto = Names.clip(Names.tidy(motto), Faction.MOTTO_LIMIT);
        faction.color = color & 0xFFFFFF;
        server.realm.touch();
        server.sync.card(faction);
        server.sync.notice(actor.account(), "saved", Tone.GOOD);
        return true;
    }

    public boolean disband(Actor actor, String confirmation) {
        Faction faction = requireFounder(actor);
        if (faction == null || rosterLocked(actor, faction)) {
            return false;
        }
        if (!server.wars.led(faction.id).isEmpty()) {
            return server.sync.deny(actor, "disband_at_war");
        }
        if (!Names.tidy(confirmation).equalsIgnoreCase(faction.name)) {
            return server.sync.deny(actor, "confirm_name");
        }
        dissolve(faction, "disbanded");
        return true;
    }

    public void dissolve(Faction faction, String noticeKey) {
        dissolve(faction, noticeKey, server.rules.announceFounding.get());
    }

    void dissolve(Faction faction, String noticeKey, boolean everyone) {
        var realm = server.realm;
        server.wars.disbanded(faction);
        for (ChunkRef chunk : List.copyOf(realm.claims.land(faction.id))) {
            server.territory.set(chunk, null);
        }
        var online = server.port.online().stream().filter(actor -> faction.members.containsKey(actor.persona())).toList();
        if (everyone) {
            server.tellEveryone(noticeKey, Tone.BAD, faction.name);
        } else {
            server.tell(faction, noticeKey, Tone.BAD, faction.name);
        }
        realm.drop(faction);
        invites.values().forEach(pending -> pending.remove(faction.id));
        server.sync.gone(faction.id);
        for (Actor actor : online) {
            server.sync.identity(actor);
            server.sync.self(actor);
            server.sync.mail(actor);
        }
        realm.factions.keySet().forEach(server.sync::markSelf);
    }

    void retireInactive() {
        long limit = server.rules.inactiveDays.get() * DAY;
        if (limit == 0) {
            return;
        }
        for (Faction faction : List.copyOf(server.realm.factions.values())) {
            if (server.port.now() - faction.activeAt < limit || !server.realm.siegesOf(faction.id).isEmpty()) {
                continue;
            }
            faction.members.keySet().forEach(persona -> server.realm.retired.put(persona, faction.name));
            server.port.audit("Removed the faction " + faction.name + " after " + server.rules.inactiveDays.get() + " days without any member online");
            dissolve(faction, "faction_retired");
        }
    }

    public boolean leave(Actor actor) {
        Faction faction = server.realm.factionOf(actor.persona());
        if (faction == null) {
            return server.sync.deny(actor, "no_faction");
        }
        if (rosterLocked(actor, faction)) {
            return false;
        }
        if (actor.persona().equals(faction.founder)) {
            if (faction.members.size() > 1) {
                return server.sync.deny(actor, "founder_leave");
            }
            return disband(actor, faction.name);
        }
        server.realm.leave(faction, actor.persona());
        departed(faction, actor);
        server.tell(faction, "member_left", Tone.INFO, actor.name());
        server.mail.news(faction, "member_left", actor.name());
        server.sync.notice(actor.account(), "you_left", Tone.INFO, faction.name);
        return true;
    }

    private void departed(Faction faction, Actor actor) {
        server.sync.card(faction);
        server.sync.markSelf(faction.id);
        server.sync.identity(actor);
        server.sync.self(actor);
        server.sync.mail(actor);
    }

    public boolean invite(Actor actor, String playerName) {
        Faction faction = require(actor, Permission.INVITE);
        if (faction == null) {
            return false;
        }
        Actor guest = server.port.online().stream().filter(other -> other.name().equalsIgnoreCase(playerName.strip()))
            .findFirst().orElse(null);
        if (guest == null) {
            return server.sync.deny(actor, "player_offline", playerName.strip());
        }
        if (server.realm.factionOf(guest.persona()) != null) {
            return server.sync.deny(actor, "player_taken", guest.name());
        }
        if (faction.members.size() >= server.rules.memberLimit.get()) {
            return server.sync.deny(actor, "faction_full", server.rules.memberLimit.get());
        }
        invites.computeIfAbsent(guest.persona(), key -> new HashMap<>())
            .put(faction.id, server.port.now() + server.rules.inviteMinutes.get() * MINUTE);
        server.sync.self(guest);
        server.sync.notice(guest.account(), "invited", Tone.GOOD, actor.name(), faction.name);
        server.sync.notice(actor.account(), "invite_sent", Tone.GOOD, guest.name());
        return true;
    }

    public boolean answer(Actor actor, UUID factionId, boolean accept) {
        var pending = invites.getOrDefault(actor.persona(), Map.of());
        Long expiry = pending.get(factionId);
        Faction faction = server.realm.faction(factionId);
        if (expiry == null || faction == null || expiry <= server.port.now()) {
            return server.sync.deny(actor, "invite_gone");
        }
        if (!accept) {
            pending.remove(factionId);
            server.sync.self(actor);
            return true;
        }
        if (server.realm.factionOf(actor.persona()) != null) {
            return server.sync.deny(actor, "already_member");
        }
        if (rosterLocked(actor, faction)) {
            return false;
        }
        if (faction.members.size() >= server.rules.memberLimit.get()) {
            return server.sync.deny(actor, "faction_full", server.rules.memberLimit.get());
        }
        invites.remove(actor.persona());
        long now = server.port.now();
        server.realm.join(faction, new Member(actor.persona(), actor.account(), actor.name(),
            faction.standard(Rank.Kind.CIVILIAN).id, now, now));
        server.sync.card(faction);
        server.sync.markSelf(faction.id);
        server.sync.identity(actor);
        server.sync.mail(actor);
        server.tell(faction, "member_joined", Tone.GOOD, actor.name(), faction.name);
        server.mail.news(faction, "member_joined", actor.name(), faction.name);
        return true;
    }

    private boolean outranks(Actor actor, Faction faction, int weight) {
        return faction.rankOf(actor.persona()).weight > weight || server.sync.deny(actor, "outranked");
    }

    public boolean kick(Actor actor, UUID persona) {
        Faction faction = require(actor, Permission.KICK);
        if (faction == null || rosterLocked(actor, faction)) {
            return false;
        }
        Member target = faction.members.get(persona);
        if (target == null || persona.equals(actor.persona())) {
            return server.sync.deny(actor, "unknown_member");
        }
        if (!outranks(actor, faction, faction.rankOf(persona).weight)) {
            return false;
        }
        remove(actor, faction, target);
        return true;
    }

    boolean expel(Actor admin, Faction faction, UUID persona) {
        Member target = persona == null ? null : faction.members.get(persona);
        if (target == null || persona.equals(faction.founder)) {
            return server.sync.deny(admin, "unknown_member");
        }
        remove(admin, faction, target);
        return true;
    }

    private void remove(Actor actor, Faction faction, Member target) {
        UUID persona = target.persona;
        server.realm.leave(faction, persona);
        server.sync.card(faction);
        server.sync.markSelf(faction.id);
        server.tell(faction, "member_kicked", Tone.INFO, target.name, actor.name());
        server.mail.news(faction, "member_kicked", target.name, actor.name());
        Actor online = server.port.actor(target.account);
        if (online != null && online.persona().equals(persona)) {
            departed(faction, online);
            server.sync.notice(online.account(), "you_were_kicked", Tone.BAD, faction.name);
        }
    }

    boolean rename(Actor admin, Faction faction, boolean wholeName, String raw) {
        String value = wholeName ? Names.tidy(raw) : Names.tidy(raw).toUpperCase(Locale.ROOT);
        if (!(wholeName ? nameAllowed(admin, value, faction) : tagAllowed(admin, value, faction))) {
            return false;
        }
        if (wholeName) {
            faction.name = value;
        } else {
            faction.tag = value;
        }
        return true;
    }

    boolean crown(Actor admin, Faction faction, UUID persona) {
        Member heir = persona == null ? null : faction.members.get(persona);
        if (heir == null || persona.equals(faction.founder)) {
            return server.sync.deny(admin, "unknown_member");
        }
        handOver(faction, faction.members.get(faction.founder), heir);
        return true;
    }

    public boolean assign(Actor actor, UUID persona, UUID rankId) {
        Faction faction = require(actor, Permission.ASSIGN_RANKS);
        if (faction == null) {
            return false;
        }
        Member target = faction.members.get(persona);
        Rank rank = faction.ranks.get(rankId);
        if (target == null || rank == null || persona.equals(actor.persona()) || rank.kind == Rank.Kind.FOUNDER) {
            return server.sync.deny(actor, "unknown_member");
        }
        if (!outranks(actor, faction, Math.max(faction.rankOf(persona).weight, rank.weight))) {
            return false;
        }
        target.rank = rank.id;
        server.realm.touch();
        server.sync.markSelf(faction.id);
        server.tell(faction, "rank_assigned", Tone.INFO, target.name, rank.name);
        refreshIdentity(target);
        return true;
    }

    private void refreshIdentity(Member member) {
        Actor online = server.port.actor(member.account);
        if (online != null && online.persona().equals(member.persona)) {
            server.sync.identity(online);
        }
    }

    public boolean saveRank(Actor actor, ToServer.SaveRank request) {
        Faction faction = require(actor, Permission.EDIT_RANKS);
        if (faction == null) {
            return false;
        }
        String name = Names.tidy(request.name());
        if (!Names.validName(name, 1, Rank.NAME_LIMIT)
            || faction.ranks.values().stream().anyMatch(rank -> !rank.id.equals(request.rank()) && rank.name.equalsIgnoreCase(name))) {
            return server.sync.deny(actor, "invalid_rank_name", Rank.NAME_LIMIT);
        }
        Rank own = faction.rankOf(actor.persona());
        Rank existing = request.rank() == null ? null : faction.ranks.get(request.rank());
        if (request.rank() != null && existing == null) {
            return server.sync.deny(actor, "unknown_rank");
        }
        if (existing == null && faction.customRanks() >= server.rules.customRanks.get()) {
            return server.sync.deny(actor, "rank_limit", server.rules.customRanks.get());
        }
        if (existing != null && !existing.kind.editable()) {
            return server.sync.deny(actor, "rank_locked");
        }
        if (existing != null && !outranks(actor, faction, existing.weight)) {
            return false;
        }
        int before = existing == null ? 0 : existing.permissions;
        int wanted = request.permissions() & Permission.ALL;
        if (((wanted ^ before) & ~own.permissions) != 0) {
            return server.sync.deny(actor, "rank_exceeds");
        }
        int weight = existing != null && existing.kind == Rank.Kind.CIVILIAN ? existing.weight
            : Math.max(Rank.CUSTOM_FLOOR, Math.min(Rank.CUSTOM_CEILING, request.weight()));
        if (weight >= own.weight) {
            return server.sync.deny(actor, "outranked");
        }
        if (existing == null) {
            Rank created = new Rank(UUID.randomUUID(), Rank.Kind.CUSTOM, name, request.color(), weight, wanted);
            faction.ranks.put(created.id, created);
        } else {
            existing.name = name;
            existing.color = request.color() & 0xFFFFFF;
            existing.weight = weight;
            existing.permissions = wanted;
        }
        server.realm.touch();
        server.sync.markSelf(faction.id);
        faction.members.values().forEach(this::refreshIdentity);
        server.sync.notice(actor.account(), "saved", Tone.GOOD);
        return true;
    }

    public boolean deleteRank(Actor actor, UUID rankId) {
        Faction faction = require(actor, Permission.EDIT_RANKS);
        if (faction == null) {
            return false;
        }
        Rank rank = faction.ranks.get(rankId);
        if (rank == null) {
            return server.sync.deny(actor, "unknown_rank");
        }
        if (!rank.kind.removable()) {
            return server.sync.deny(actor, "rank_locked");
        }
        if (!outranks(actor, faction, rank.weight)) {
            return false;
        }
        UUID civilian = faction.standard(Rank.Kind.CIVILIAN).id;
        faction.ranks.remove(rankId);
        faction.members.values().stream().filter(member -> rankId.equals(member.rank)).forEach(member -> {
            member.rank = civilian;
            refreshIdentity(member);
        });
        server.realm.touch();
        server.sync.markSelf(faction.id);
        return true;
    }

    public boolean transfer(Actor actor, UUID persona) {
        Faction faction = requireFounder(actor);
        if (faction == null) {
            return false;
        }
        Member heir = faction.members.get(persona);
        if (heir == null || persona.equals(actor.persona())) {
            return server.sync.deny(actor, "unknown_member");
        }
        handOver(faction, faction.members.get(actor.persona()), heir);
        return true;
    }

    private void handOver(Faction faction, Member former, Member heir) {
        former.rank = faction.standard(Rank.Kind.CO_FOUNDER).id;
        heir.rank = faction.standard(Rank.Kind.FOUNDER).id;
        faction.founder = heir.persona;
        server.realm.touch();
        server.sync.card(faction);
        server.sync.markSelf(faction.id);
        refreshIdentity(former);
        refreshIdentity(heir);
        server.tell(faction, "transferred", Tone.INFO, heir.name, faction.name);
        server.mail.news(faction, "transferred", heir.name, faction.name);
    }
}
