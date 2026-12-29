package me.danialisntcool.factionfriction.core.client;

import me.danialisntcool.factionfriction.core.ModInfo;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.AdminView;
import me.danialisntcool.factionfriction.core.ui.CampView;
import me.danialisntcool.factionfriction.core.ui.Icons;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.core.ui.SettleView;
import me.danialisntcool.factionfriction.core.war.SiegeRecord;
import me.danialisntcool.factionfriction.core.war.WarRecord;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ClientState {
    public record Call(ToClient.Rally rally, long until) {}

    public record Toast(String text, ToClient.Tone tone, long shownAt, long since, int times) {}

    private static final int TOAST_LIMIT = 5;
    private static final ToClient.Self NOBODY = new ToClient.Self(null, new UUID(0, 0), List.of(), List.of(), List.of(), List.of(), 0, 0, 0, 0, 0);

    public final ClientPort port;
    public final Prefs prefs;
    public final Rules rules = new Rules();
    public final LandMap land = new LandMap();
    public final Terrain terrain;
    public final Deque<Toast> toasts = new ArrayDeque<>();
    private final Map<UUID, FactionCard> cards = new LinkedHashMap<>();
    private final Map<UUID, ToClient.Identity> identities = new HashMap<>();
    private ToClient.Self self = NOBODY;
    private List<ToClient.SiegeView> sieges = List.of();
    private long siegesAt;
    private List<SiegeRecord> log = List.of();
    private List<ToClient.WarView> wars = List.of();
    private List<WarRecord> warLog = List.of();
    private final Map<UUID, ToClient.LetterView> letters = new HashMap<>();
    private final Map<UUID, Call> calls = new LinkedHashMap<>();
    private ToClient.Dossier dossier;
    private boolean operator;
    private boolean bypass;
    private boolean connected;
    private UUID standingIn;
    private long titleAt;

    public ClientState(ClientPort port, Prefs prefs) {
        this.port = port;
        this.prefs = prefs;
        this.terrain = new Terrain(port);
    }

    public void hello() {
        send(new ToServer.Hello(ModInfo.PROTOCOL));
    }

    public void send(ToServer message) {
        port.send(ToServer.encode(message));
    }

    public void reset() {
        cards.keySet().forEach(id -> port.dropTexture(FactionCard.texture(id)));
        cards.clear();
        identities.clear();
        land.clear();
        terrain.clear();
        toasts.clear();
        self = NOBODY;
        sieges = List.of();
        log = List.of();
        wars = List.of();
        warLog = List.of();
        letters.clear();
        calls.clear();
        dossier = null;
        operator = false;
        connected = false;
        standingIn = null;
        rules.all().forEach(me.danialisntcool.factionfriction.core.config.Option::reset);
    }

    public void receive(ToClient message) {
        if (message instanceof ToClient.RuleSet it) {
            var values = new HashMap<String, String>();
            it.values().forEach(setting -> values.put(setting.path(), setting.value()));
            rules.apply(values);
            operator = it.operator();
            bypass = it.bypass();
            if (!connected) {
                Icons.upload(port);
            }
            connected = true;
        } else if (message instanceof ToClient.Card it) {
            card(FactionCard.of(it));
        } else if (message instanceof ToClient.Gone it) {
            cards.remove(it.id());
            port.dropTexture(FactionCard.texture(it.id()));
        } else if (message instanceof ToClient.Identities it) {
            if (it.replace()) {
                identities.clear();
            }
            it.entries().forEach(identity -> identities.put(identity.account(), identity));
        } else if (message instanceof ToClient.Self it) {
            self = it;
        } else if (message instanceof ToClient.Region it) {
            land.apply(it);
        } else if (message instanceof ToClient.ClearLand) {
            land.clear();
        } else if (message instanceof ToClient.SiegeBoard it) {
            sieges = it.sieges();
            siegesAt = System.nanoTime();
        } else if (message instanceof ToClient.SiegeLog it) {
            log = it.records();
        } else if (message instanceof ToClient.WarBoard it) {
            wars = it.wars();
        } else if (message instanceof ToClient.WarLog it) {
            warLog = it.records();
        } else if (message instanceof ToClient.Mail it) {
            if (it.replace()) {
                letters.clear();
            }
            it.letters().forEach(letter -> letters.put(letter.id(), letter));
        } else if (message instanceof ToClient.MailGone it) {
            it.letters().forEach(letters::remove);
        } else if (message instanceof ToClient.Dossier it) {
            dossier = it;
        } else if (message instanceof ToClient.Settle it) {
            port.show(new SettleView(this, it.table()));
        } else if (message instanceof ToClient.Camp it) {
            port.show(new CampView(this, it));
        } else if (message instanceof ToClient.Notice it) {
            notice(it);
        } else if (message instanceof ToClient.Talk it) {
            if (cards.containsKey(it.faction())) {
                port.talk(cards.get(it.faction()), it.name(), it.text());
            }
        } else if (message instanceof ToClient.Rally it) {
            calls.remove(it.account());
            calls.put(it.account(), new Call(it, System.currentTimeMillis() + it.seconds() * 1000L));
        } else if (message instanceof ToClient.Open it) {
            port.show(switch (it.page()) {
                case ADMIN -> new AdminView(this);
                case MAP -> new MainView(this, MainView.Tab.LAND);
                case INBOX -> new MainView(this, MainView.Tab.INBOX);
                case MENU -> new MainView(this, MainView.Tab.OVERVIEW);
            });
        }
    }

    private void card(FactionCard card) {
        FactionCard previous = cards.put(card.id(), card);
        if (previous == null || !Arrays.equals(previous.flag(), card.flag())) {
            port.texture(card.texture(), FlagArt.SIZE, FlagArt.SIZE, card.flag());
        }
        if (previous != null && (previous.color() != card.color() || !previous.name().equals(card.name()))) {
            land.recolored(card.id());
        }
    }

    private void notice(ToClient.Notice notice) {
        boolean single = !notice.args().isEmpty() && notice.args().get(0).equals("1");
        notify(port.count("notice." + notice.key(), single ? 1 : 2, notice.args().toArray()), notice.tone());
    }

    public void notify(String text, ToClient.Tone tone) {
        long now = System.currentTimeMillis();
        Toast same = toasts.stream().filter(toast -> toast.text().equals(text)).findFirst().orElse(null);
        if (same != null) {
            toasts.remove(same);
            toasts.addLast(new Toast(text, tone, now, same.since(), same.times() + 1));
            return;
        }
        toasts.addLast(new Toast(text, tone, now, now, 1));
        while (toasts.size() > TOAST_LIMIT) {
            toasts.removeFirst();
        }
        if (prefs.noticeSounds.get() && prefs.notices.get()) {
            port.chime(tone);
        }
        if (prefs.noticeChat.get()) {
            port.announce(text, switch (tone) {
                case INFO -> 0xD8D2C4;
                case GOOD -> 0x8FCB7E;
                case BAD -> 0xE8836B;
                case WAR -> 0xF2B24C;
            });
        }
    }

    public void tell(String key, ToClient.Tone tone, Object... args) {
        notify(port.translate("notice." + key, args), tone);
    }
    public void tick() {
        if (prefs.mapTerrain.get()) {
            terrain.wander();
        }
        UUID here = land.owner(port.world(), (int) Math.floor(port.playerX()) >> 4, (int) Math.floor(port.playerZ()) >> 4);
        if (!java.util.Objects.equals(here, standingIn)) {
            standingIn = here;
            titleAt = System.currentTimeMillis();
        }
    }

    public boolean connected() {
        return connected;
    }

    public boolean operator() {
        return operator;
    }

    public boolean bypass() {
        return bypass;
    }

    public UUID standingIn() {
        return standingIn;
    }

    public long titleAt() {
        return titleAt;
    }

    public ToClient.Self self() {
        return self;
    }

    public FactionCard own() {
        return self.faction() == null ? null : cards.get(self.faction());
    }

    public FactionCard card(UUID id) {
        return id == null ? null : cards.get(id);
    }

    public Collection<FactionCard> cards() {
        return List.copyOf(cards.values());
    }

    public ToClient.Identity identity(UUID account) {
        return identities.get(account);
    }

    public List<ToClient.SiegeView> sieges() {
        return sieges;
    }

    public int secondsLeft(ToClient.SiegeView siege) {
        return (int) Math.max(0, siege.seconds() - (System.nanoTime() - siegesAt) / 1_000_000_000L);
    }

    public List<ToClient.Rally> rallies() {
        if (calls.isEmpty() || !prefs.rallies.get() || own() == null) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        calls.values().removeIf(call -> call.until() <= now);
        String world = port.world();
        return calls.values().stream().map(Call::rally).filter(rally -> rally.place().world().equals(world)).toList();
    }

    public ToClient.SiegeView ownSiege() {
        return sieges.stream().filter(ToClient.SiegeView::participant).findFirst().orElse(null);
    }

    public List<ToClient.WarView> wars() {
        return wars;
    }

    public ToClient.WarView war(UUID id) {
        return wars.stream().filter(war -> war.id().equals(id)).findFirst().orElse(null);
    }

    public List<ToClient.WarView> ownWars() {
        return self.faction() == null ? List.of() : wars.stream().filter(war -> war.side(self.faction()) != null).toList();
    }

    public ToClient.WarView warWith(UUID faction) {
        return self.faction() == null || faction == null ? null
            : wars.stream().filter(war -> war.leads(self.faction()) && war.leads(faction)).findFirst().orElse(null);
    }

    public List<WarRecord> warLog() {
        return warLog;
    }

    public List<ToClient.LetterView> letters() {
        return letters.values().stream().sorted(java.util.Comparator.comparingLong(ToClient.LetterView::sentAt).reversed()
            .thenComparing(ToClient.LetterView::id)).toList();
    }

    public ToClient.LetterView letter(UUID id) {
        return id == null ? null : letters.get(id);
    }

    public int unread() {
        return (int) letters.values().stream().filter(letter -> !letter.read() || letter.status() == Letter.Status.OPEN).count();
    }

    public ToClient.Dossier dossier(UUID faction) {
        return dossier != null && dossier.faction().equals(faction) ? dossier : null;
    }

    public List<SiegeRecord> log() {
        return log;
    }

    public Rank rank() {
        for (ToClient.MemberView member : self.members()) {
            if (member.persona().equals(self.persona())) {
                return rank(member.rank());
            }
        }
        return null;
    }

    public Rank rank(UUID id) {
        return self.ranks().stream().filter(rank -> rank.id().equals(id)).findFirst().map(ToClient.RankView::rank).orElse(null);
    }

    public String rankName(String name) {
        Rank.Kind kind = Rank.Kind.titled(name);
        return kind == null ? name : port.translate("rank." + kind.name().toLowerCase(java.util.Locale.ROOT));
    }

    public boolean can(Permission permission) {
        Rank rank = rank();
        return rank != null && rank.has(permission);
    }

    public ToClient.Stance stance(UUID faction) {
        return self.stances().stream().filter(view -> view.faction().equals(faction)).findFirst()
            .map(ToClient.StanceView::stance).orElse(ToClient.Stance.NEUTRAL);
    }

    public boolean teammate(UUID account) {
        var identity = identities.get(account);
        return identity != null && self.faction() != null && self.faction().equals(identity.faction());
    }

    public boolean glows(UUID account) {
        if (!prefs.glow.get() || !rules.glow.get() || account.equals(port.account())) {
            return false;
        }
        var siege = ownSiege();
        var identity = siege == null ? null : identities.get(account);
        if (identity == null || identity.faction() == null) {
            return false;
        }
        ToClient.WarView war = war(siege.war());
        return identity.faction().equals(self.faction())
            || war != null && war.side(self.faction()) != null && war.side(self.faction()).equals(war.side(identity.faction()));
    }

    public int glowColor(UUID account) {
        FactionCard card = card(identities.get(account).faction());
        return card == null ? 0xFFFFFF : me.danialisntcool.factionfriction.core.model.Tint.legible(card.color());
    }
}
