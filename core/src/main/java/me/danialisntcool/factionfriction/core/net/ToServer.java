package me.danialisntcool.factionfriction.core.net;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.war.War;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

public interface ToServer {
    int FLAG_BYTES = 6000;

    enum LandAction { CLAIM, UNCLAIM, FORCE, UNFORCE }

    enum AllyAction { OFFER, ACCEPT, DECLINE, WITHDRAW, END }

    enum WarAction { WITHDRAW, CALL_ALLIES, OFFER_PEACE, WITHDRAW_PEACE, SURRENDER, STOP_HELPING }

    enum AdminAction {
        APPROVE_WAR, DENY_WAR, END_WAR, END_SIEGE, INSPECT, RENAME, RETAG, SET_FOUNDER, KICK, BONUS_LAND, SHIELD, CLEAR_LAND, DISBAND,
        VISIT, BROADCAST, BYPASS
    }

    void write(Wire.Out out);

    record Hello(int protocol) implements ToServer {
        public void write(Wire.Out out) { out.var(protocol); }
    }

    record Create(Site table, String name, String tag, int color, byte[] flag) implements ToServer {
        public void write(Wire.Out out) { out.site(table).text(name).text(tag).int32(color).blob(flag); }
    }

    record Edit(String name, String tag, String motto, int color, byte[] flag) implements ToServer {
        public void write(Wire.Out out) { out.text(name).text(tag).text(motto).int32(color).blob(flag); }
    }

    record Disband(String confirmation) implements ToServer {
        public void write(Wire.Out out) { out.text(confirmation); }
    }

    record Leave() implements ToServer {
        public void write(Wire.Out out) {}
    }

    record Invite(String player) implements ToServer {
        public void write(Wire.Out out) { out.text(player); }
    }

    record AnswerInvite(UUID faction, boolean accept) implements ToServer {
        public void write(Wire.Out out) { out.id(faction).flag(accept); }
    }

    record Kick(UUID member) implements ToServer {
        public void write(Wire.Out out) { out.id(member); }
    }

    record AssignRank(UUID member, UUID rank) implements ToServer {
        public void write(Wire.Out out) { out.id(member).id(rank); }
    }

    record SaveRank(UUID rank, String name, int color, int weight, int permissions) implements ToServer {
        public void write(Wire.Out out) { out.optionalId(rank).text(name).int32(color).var(weight).var(permissions); }
    }

    record DeleteRank(UUID rank) implements ToServer {
        public void write(Wire.Out out) { out.id(rank); }
    }

    record Transfer(UUID member) implements ToServer {
        public void write(Wire.Out out) { out.id(member); }
    }

    record Land(LandAction action, String world, List<Long> chunks) implements ToServer {
        public void write(Wire.Out out) { out.choice(action).text(world).list(chunks, Wire.Out::int64); }
    }

    record Alliance(UUID faction, AllyAction action) implements ToServer {
        public void write(Wire.Out out) { out.id(faction).choice(action); }
    }

    record DeclareWar(UUID faction, String reason) implements ToServer {
        public void write(Wire.Out out) { out.id(faction).text(reason); }
    }

    record WarOrder(UUID war, WarAction action) implements ToServer {
        public void write(Wire.Out out) { out.id(war).choice(action); }
    }

    record SendLetter(UUID faction, String title, String text) implements ToServer {
        public void write(Wire.Out out) { out.optionalId(faction).text(title).text(text); }
    }

    record AnswerLetter(UUID letter, boolean accept) implements ToServer {
        public void write(Wire.Out out) { out.id(letter).flag(accept); }
    }

    record ReadLetter(UUID letter) implements ToServer {
        public void write(Wire.Out out) { out.optionalId(letter); }
    }

    record DeleteLetter(UUID letter) implements ToServer {
        public void write(Wire.Out out) { out.id(letter); }
    }

    record Admin(AdminAction action, UUID subject, UUID member, String title, String text, int value) implements ToServer {
        public void write(Wire.Out out) { out.choice(action).optionalId(subject).optionalId(member).text(title).text(text).int32(value); }

        public static Admin of(AdminAction action, UUID subject) { return new Admin(action, subject, null, "", "", 0); }
    }

    record AdminLand(UUID faction, String world, List<Long> chunks) implements ToServer {
        public void write(Wire.Out out) { out.optionalId(faction).text(world).list(chunks, Wire.Out::int64); }
    }

    record StartSiege(Site camp, ChunkRef target) implements ToServer {
        public void write(Wire.Out out) { out.site(camp).chunk(target); }
    }

    record SetRule(String path, String value) implements ToServer {
        public void write(Wire.Out out) { out.text(path).text(value); }
    }

    record Rally() implements ToServer {
        public void write(Wire.Out out) {}
    }

    List<Class<? extends ToServer>> TYPES = List.of(Hello.class, Create.class, Edit.class, Disband.class, Leave.class,
        Invite.class, AnswerInvite.class, Kick.class, AssignRank.class, SaveRank.class, DeleteRank.class, Transfer.class,
        Land.class, Alliance.class, StartSiege.class, SetRule.class, DeclareWar.class,
        WarOrder.class, SendLetter.class, AnswerLetter.class, ReadLetter.class, DeleteLetter.class, Admin.class, AdminLand.class,
        Rally.class);

    List<Function<Wire.In, ToServer>> READERS = List.of(
        in -> new Hello(in.var()),
        in -> new Create(in.site(), in.text(64), in.text(16), in.int32(), in.blob(FLAG_BYTES)),
        in -> new Edit(in.text(64), in.text(16), in.text(128), in.int32(), in.blob(FLAG_BYTES)),
        in -> new Disband(in.text(64)),
        in -> new Leave(),
        in -> new Invite(in.text(32)),
        in -> new AnswerInvite(in.id(), in.flag()),
        in -> new Kick(in.id()),
        in -> new AssignRank(in.id(), in.id()),
        in -> new SaveRank(in.optionalId(), in.text(64), in.int32(), in.var(), in.var()),
        in -> new DeleteRank(in.id()),
        in -> new Transfer(in.id()),
        in -> new Land(in.choice(LandAction.class), in.text(128), in.list(4096, Wire.In::int64)),
        in -> new Alliance(in.id(), in.choice(AllyAction.class)),
        in -> new StartSiege(in.site(), in.chunk()),
        in -> new SetRule(in.text(128), in.text(8192)),
        in -> new DeclareWar(in.id(), in.text(War.REASON_LIMIT)),
        in -> new WarOrder(in.id(), in.choice(WarAction.class)),
        in -> new SendLetter(in.optionalId(), in.text(Letter.TITLE_LIMIT), in.text(Letter.TEXT_LIMIT)),
        in -> new AnswerLetter(in.id(), in.flag()),
        in -> new ReadLetter(in.optionalId()),
        in -> new DeleteLetter(in.id()),
        in -> new Admin(in.choice(AdminAction.class), in.optionalId(), in.optionalId(), in.text(64), in.text(Letter.TEXT_LIMIT), in.int32()),
        in -> new AdminLand(in.optionalId(), in.text(128), in.list(4096, Wire.In::int64)),
        in -> new Rally());

    static byte[] encode(ToServer message) {
        var out = new Wire.Out().var(TYPES.indexOf(message.getClass()));
        message.write(out);
        return out.done();
    }

    static ToServer decode(byte[] bytes) {
        try {
            var in = new Wire.In(bytes);
            ToServer message = READERS.get(in.var()).apply(in);
            if (!in.finished()) {
                throw new IllegalArgumentException("Unexpected trailing data");
            }
            return message;
        } catch (java.nio.BufferUnderflowException | IndexOutOfBoundsException invalid) {
            throw new IllegalArgumentException("Malformed message", invalid);
        }
    }
}
