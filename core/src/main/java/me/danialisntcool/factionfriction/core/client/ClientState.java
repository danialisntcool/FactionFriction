package me.danialisntcool.factionfriction.core.client;

import me.danialisntcool.factionfriction.core.ModInfo;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.CampView;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.core.war.SiegeRecord;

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
    public record Toast(String text, ToClient.Tone tone, long shownAt) {}

    public static final long TOAST_MILLIS = 5000;
    private static final int TOAST_LIMIT = 4;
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
    private boolean operator;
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
        } else if (message instanceof ToClient.Camp it) {
            port.show(new CampView(this, it));
        } else if (message instanceof ToClient.Notice it) {
            notice(it);
        } else if (message instanceof ToClient.Open it) {
            port.show(new MainView(this, it.page() == ToClient.Page.MAP ? MainView.Tab.LAND : MainView.Tab.OVERVIEW));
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
        String text = port.count("notice." + notice.key(), single ? 1 : 2, notice.args().toArray());
        toasts.addLast(new Toast(text, notice.tone(), System.currentTimeMillis()));
        while (toasts.size() > TOAST_LIMIT) {
            toasts.removeFirst();
        }
        port.announce(text, switch (notice.tone()) {
            case INFO -> 0xD8D2C4;
            case GOOD -> 0x8FCB7E;
            case BAD -> 0xE8836B;
            case WAR -> 0xF2B24C;
        });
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

    public ToClient.SiegeView ownSiege() {
        return sieges.stream().filter(ToClient.SiegeView::participant).findFirst().orElse(null);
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
        return identity.faction().equals(self.faction())
            || rules.allyJoin.get() && stance(identity.faction()) == ToClient.Stance.ALLIED;
    }

    public int glowColor(UUID account) {
        FactionCard card = card(identities.get(account).faction());
        return card == null ? 0xFFFFFF : me.danialisntcool.factionfriction.core.model.Tint.legible(card.color());
    }
}
