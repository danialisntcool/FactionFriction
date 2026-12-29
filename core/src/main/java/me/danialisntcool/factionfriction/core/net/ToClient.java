package me.danialisntcool.factionfriction.core.net;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.core.war.SiegeRecord;
import me.danialisntcool.factionfriction.core.war.War;
import me.danialisntcool.factionfriction.core.war.WarRecord;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

public interface ToClient {
    int MANY = 1 << 20;

    enum Tone { INFO, GOOD, BAD, WAR }

    enum Page { MENU, MAP, INBOX, ADMIN }

    enum Stance { NEUTRAL, ALLIED, SENT, RECEIVED }

    void write(Wire.Out out);

    record Setting(String path, String value) {
        static void write(Wire.Out out, Setting it) { out.text(it.path).text(it.value); }
        static Setting read(Wire.In in) { return new Setting(in.text(128), in.text(16384)); }
    }

    record RuleSet(List<Setting> values, boolean operator, boolean bypass) implements ToClient {
        public void write(Wire.Out out) { out.list(values, Setting::write).flag(operator).flag(bypass); }
    }

    record Card(UUID id, String name, String tag, String motto, int color, byte[] flag, String founder, int members,
                int land, int wins, int losses, long createdAt, Site table) implements ToClient {
        public void write(Wire.Out out) {
            out.id(id).text(name).text(tag).text(motto).int32(color).blob(flag).text(founder).var(members).var(land)
                .var(wins).var(losses).int64(createdAt).flag(table != null);
            if (table != null) {
                out.site(table);
            }
        }
    }

    record Gone(UUID id) implements ToClient {
        public void write(Wire.Out out) { out.id(id); }
    }

    record Identity(UUID account, UUID faction, String rank, int rankColor) {
        static void write(Wire.Out out, Identity it) { out.id(it.account).optionalId(it.faction).text(it.rank).int32(it.rankColor); }
        static Identity read(Wire.In in) { return new Identity(in.id(), in.optionalId(), in.text(64), in.int32()); }
    }

    record Identities(boolean replace, List<Identity> entries) implements ToClient {
        public void write(Wire.Out out) { out.flag(replace).list(entries, Identity::write); }
    }

    record MemberView(UUID persona, UUID account, String name, UUID rank, boolean online, long joinedAt, long lastSeen) {
        static void write(Wire.Out out, MemberView it) {
            out.id(it.persona).id(it.account).text(it.name).id(it.rank).flag(it.online).int64(it.joinedAt).int64(it.lastSeen);
        }
        static MemberView read(Wire.In in) {
            return new MemberView(in.id(), in.id(), in.text(64), in.id(), in.flag(), in.int64(), in.int64());
        }
    }

    record RankView(UUID id, Rank.Kind kind, String name, int color, int weight, int permissions) {
        static void write(Wire.Out out, RankView it) {
            out.id(it.id).choice(it.kind).text(it.name).int32(it.color).var(it.weight).var(it.permissions);
        }
        static RankView read(Wire.In in) {
            return new RankView(in.id(), in.choice(Rank.Kind.class), in.text(64), in.int32(), in.var(), in.var());
        }
        public Rank rank() { return new Rank(id, kind, name, color, weight, permissions); }
    }

    record StanceView(UUID faction, Stance stance) {
        static void write(Wire.Out out, StanceView it) { out.id(it.faction).choice(it.stance); }
        static StanceView read(Wire.In in) { return new StanceView(in.id(), in.choice(Stance.class)); }
    }

    record Self(UUID faction, UUID persona, List<MemberView> members, List<RankView> ranks, List<StanceView> stances,
                List<UUID> invites, int claims, int claimLimit, int forced, int forceLimit, long shieldSeconds) implements ToClient {
        public void write(Wire.Out out) {
            out.optionalId(faction).id(persona).list(members, MemberView::write).list(ranks, RankView::write)
                .list(stances, StanceView::write).list(invites, Wire.Out::id).var(claims).var(claimLimit).var(forced)
                .var(forceLimit).int64(shieldSeconds);
        }
    }

    record ClaimCell(int index, int owner, boolean forced) {
        static void write(Wire.Out out, ClaimCell it) { out.var(it.index).var(it.owner << 1 | (it.forced ? 1 : 0)); }
        static ClaimCell read(Wire.In in) {
            int index = in.var();
            int packed = in.var();
            return new ClaimCell(index, packed >>> 1, (packed & 1) != 0);
        }
    }

    record Region(String world, int x, int z, List<UUID> owners, List<ClaimCell> cells) implements ToClient {
        public void write(Wire.Out out) { out.text(world).int32(x).int32(z).list(owners, Wire.Out::id).list(cells, ClaimCell::write); }
    }

    record ClearLand() implements ToClient {
        public void write(Wire.Out out) {}
    }

    record SiegeView(UUID id, UUID war, Site camp, ChunkRef target, UUID attacker, UUID defender, boolean preparing, int seconds,
                     int attackScore, int defenseScore, int goal, int breach, int combat, int campHealth, int campStrength,
                     Siege.Hold hold, int holdSeconds, boolean participant, boolean capital, boolean tableInReach, int tableLeft, UUID awaited) {
        static void write(Wire.Out out, SiegeView it) {
            out.id(it.id).id(it.war).site(it.camp).chunk(it.target).id(it.attacker).id(it.defender).flag(it.preparing).var(it.seconds)
                .var(it.attackScore).var(it.defenseScore).var(it.goal).var(it.breach).var(it.combat).var(it.campHealth)
                .var(it.campStrength).choice(it.hold).var(it.holdSeconds).flag(it.participant)
                .flag(it.capital).flag(it.tableInReach).var(it.tableLeft).optionalId(it.awaited);
        }
        static SiegeView read(Wire.In in) {
            return new SiegeView(in.id(), in.id(), in.site(), in.chunk(), in.id(), in.id(), in.flag(), in.var(), in.var(), in.var(),
                in.var(), in.var(), in.var(), in.var(), in.var(), in.choice(Siege.Hold.class), in.var(), in.flag(), in.flag(), in.flag(),
                in.var(), in.optionalId());
        }
    }

    record SiegeBoard(List<SiegeView> sieges) implements ToClient {
        public void write(Wire.Out out) { out.list(sieges, SiegeView::write); }
    }

    record SiegeLog(List<SiegeRecord> records) implements ToClient {
        public void write(Wire.Out out) {
            out.list(records, (o, it) -> o.id(it.id()).choice(it.outcome()).id(it.attacker()).text(it.attackerName())
                .id(it.defender()).text(it.defenderName()).var(it.attackScore()).var(it.defenseScore()).text(it.world())
                .int32(it.x()).int32(it.z()).int64(it.endedAt()));
        }
        static SiegeRecord read(Wire.In in) {
            return new SiegeRecord(in.id(), in.choice(Siege.Outcome.class), in.id(), in.text(64), in.id(), in.text(64),
                in.var(), in.var(), in.text(128), in.int32(), in.int32(), in.int64());
        }
    }

    record WarView(UUID id, UUID attacker, UUID defender, String reason, String author, War.Stage stage, long declaredAt,
                   long siegesAt, UUID peaceOffer, int attackWins, int defenseWins, List<UUID> attackAllies, List<UUID> defendAllies,
                   List<UUID> asked) {
        static void write(Wire.Out out, WarView it) {
            out.id(it.id).id(it.attacker).id(it.defender).text(it.reason).text(it.author).choice(it.stage).int64(it.declaredAt)
                .int64(it.siegesAt).optionalId(it.peaceOffer).var(it.attackWins).var(it.defenseWins).list(it.attackAllies, Wire.Out::id)
                .list(it.defendAllies, Wire.Out::id).list(it.asked, Wire.Out::id);
        }

        static WarView read(Wire.In in) {
            return new WarView(in.id(), in.id(), in.id(), in.text(War.REASON_LIMIT), in.text(64), in.choice(War.Stage.class), in.int64(),
                in.int64(), in.optionalId(), in.var(), in.var(), in.list(MANY, Wire.In::id), in.list(MANY, Wire.In::id), in.list(MANY, Wire.In::id));
        }

        public UUID side(UUID faction) {
            return attacker.equals(faction) || attackAllies.contains(faction) ? attacker
                : defender.equals(faction) || defendAllies.contains(faction) ? defender : null;
        }

        public boolean leads(UUID faction) {
            return attacker.equals(faction) || defender.equals(faction);
        }
    }

    record WarBoard(List<WarView> wars) implements ToClient {
        public void write(Wire.Out out) { out.list(wars, WarView::write); }
    }

    record WarLog(List<WarRecord> records) implements ToClient {
        public void write(Wire.Out out) {
            out.list(records, (o, it) -> o.id(it.id()).choice(it.outcome()).id(it.attacker()).text(it.attackerName()).id(it.defender())
                .text(it.defenderName()).text(it.reason()).var(it.attackWins()).var(it.defenseWins()).int64(it.declaredAt()).int64(it.endedAt()));
        }

        static WarRecord read(Wire.In in) {
            return new WarRecord(in.id(), in.choice(War.Outcome.class), in.id(), in.text(64), in.id(), in.text(64),
                in.text(War.REASON_LIMIT), in.var(), in.var(), in.int64(), in.int64());
        }
    }

    record LetterView(UUID id, Letter.Kind kind, Letter.Status status, UUID from, String fromName, UUID to, String toName, String author,
                      long sentAt, String title, String text, List<String> args, UUID about, boolean read) {
        static void write(Wire.Out out, LetterView it) {
            out.id(it.id).choice(it.kind).choice(it.status).optionalId(it.from).text(it.fromName).optionalId(it.to).text(it.toName)
                .text(it.author).int64(it.sentAt).text(it.title).text(it.text).list(it.args, Wire.Out::text).optionalId(it.about).flag(it.read);
        }

        static LetterView read(Wire.In in) {
            return new LetterView(in.id(), in.choice(Letter.Kind.class), in.choice(Letter.Status.class), in.optionalId(), in.text(64),
                in.optionalId(), in.text(64), in.text(64), in.int64(), in.text(64), in.text(Letter.TEXT_LIMIT), in.list(16, i -> i.text(512)),
                in.optionalId(), in.flag());
        }
    }

    record Mail(boolean replace, List<LetterView> letters) implements ToClient {
        public void write(Wire.Out out) { out.flag(replace).list(letters, LetterView::write); }
    }

    record MailGone(List<UUID> letters) implements ToClient {
        public void write(Wire.Out out) { out.list(letters, Wire.Out::id); }
    }

    record Settle(Site table) implements ToClient {
        public void write(Wire.Out out) { out.site(table); }
    }

    record Dossier(UUID faction, List<MemberView> members, List<RankView> ranks, int claims, int claimLimit, int forced, int forceLimit,
                   int bonusLand, long shieldSeconds) implements ToClient {
        public void write(Wire.Out out) {
            out.id(faction).list(members, MemberView::write).list(ranks, RankView::write).var(claims).var(claimLimit).var(forced)
                .var(forceLimit).int32(bonusLand).int64(shieldSeconds);
        }
    }

    record Target(ChunkRef chunk, UUID defender, String problem) {
        static void write(Wire.Out out, Target it) { out.chunk(it.chunk).id(it.defender).text(it.problem); }
        static Target read(Wire.In in) { return new Target(in.chunk(), in.id(), in.text(64)); }
    }

    record Camp(Site site, List<Target> targets) implements ToClient {
        public void write(Wire.Out out) { out.site(site).list(targets, Target::write); }
    }

    record Notice(String key, Tone tone, List<String> args) implements ToClient {
        public void write(Wire.Out out) { out.text(key).choice(tone).list(args, Wire.Out::text); }
    }

    record Talk(UUID faction, String name, String rank, int rankColor, String text) implements ToClient {
        public void write(Wire.Out out) { out.id(faction).text(name).text(rank).int32(rankColor).text(text); }
    }

    record Rally(UUID account, String name, Site place, int seconds) implements ToClient {
        public void write(Wire.Out out) { out.id(account).text(name).site(place).var(seconds); }
    }

    record Open(Page page) implements ToClient {
        public void write(Wire.Out out) { out.choice(page); }
    }

    List<Class<? extends ToClient>> TYPES = List.of(RuleSet.class, Card.class, Gone.class, Identities.class, Self.class,
        Region.class, ClearLand.class, SiegeBoard.class, SiegeLog.class, Camp.class, Notice.class, Open.class,
        WarBoard.class, WarLog.class, Mail.class, MailGone.class, Settle.class, Dossier.class, Talk.class, Rally.class);

    List<Function<Wire.In, ToClient>> READERS = List.of(
        in -> new RuleSet(in.list(1024, Setting::read), in.flag(), in.flag()),
        in -> new Card(in.id(), in.text(64), in.text(16), in.text(128), in.int32(), in.blob(ToServer.FLAG_BYTES), in.text(64),
            in.var(), in.var(), in.var(), in.var(), in.int64(), in.flag() ? in.site() : null),
        in -> new Gone(in.id()),
        in -> new Identities(in.flag(), in.list(MANY, Identity::read)),
        in -> new Self(in.optionalId(), in.id(), in.list(MANY, MemberView::read), in.list(256, RankView::read),
            in.list(MANY, StanceView::read), in.list(MANY, Wire.In::id), in.var(), in.var(), in.var(), in.var(), in.int64()),
        in -> new Region(in.text(128), in.int32(), in.int32(), in.list(1024, Wire.In::id), in.list(1024, ClaimCell::read)),
        in -> new ClearLand(),
        in -> new SiegeBoard(in.list(MANY, SiegeView::read)),
        in -> new SiegeLog(in.list(256, SiegeLog::read)),
        in -> new Camp(in.site(), in.list(16, Target::read)),
        in -> new Notice(in.text(64), in.choice(Tone.class), in.list(16, i -> i.text(512))),
        in -> new Open(in.choice(Page.class)),
        in -> new WarBoard(in.list(MANY, WarView::read)),
        in -> new WarLog(in.list(256, WarLog::read)),
        in -> new Mail(in.flag(), in.list(MANY, LetterView::read)),
        in -> new MailGone(in.list(MANY, Wire.In::id)),
        in -> new Settle(in.site()),
        in -> new Dossier(in.id(), in.list(MANY, MemberView::read), in.list(256, RankView::read), in.var(), in.var(), in.var(), in.var(),
            in.int32(), in.int64()),
        in -> new Talk(in.id(), in.text(64), in.text(64), in.int32(), in.text(1024)),
        in -> new Rally(in.id(), in.text(64), in.site(), in.var()));

    static byte[] encode(ToClient message) {
        var out = new Wire.Out().var(TYPES.indexOf(message.getClass()));
        message.write(out);
        return out.done();
    }

    static ToClient decode(byte[] bytes) {
        var in = new Wire.In(bytes);
        return READERS.get(in.var()).apply(in);
    }
}
