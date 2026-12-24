package me.danialisntcool.factionfriction.server;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.model.Tint;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class NameTags {
    public static final String FONT = "flag/";
    public static final char GLYPH = '\uE000';
    private static final Pattern PART = Pattern.compile("\\{(flag|tag|faction|rank|name)}");
    private static final Map<String, List<String>> FORMATS = new ConcurrentHashMap<>();
    private static final int PLAIN = 0xC9C2B4;

    public record Badge(String id, String tag, String name, int color, String rank, int rankColor) {}

    private static List<String> split(String format) {
        var parts = new ArrayList<String>();
        var matcher = PART.matcher(format);
        int at = 0;
        while (matcher.find()) {
            if (matcher.start() > at) {
                parts.add(format.substring(at, matcher.start()));
            }
            parts.add(matcher.group());
            at = matcher.end();
        }
        if (at < format.length()) {
            parts.add(format.substring(at));
        }
        return List.copyOf(parts);
    }

    private static MutableComponent colored(String text, int color) {
        return Component.literal(text).withStyle(style -> style.withColor(Tint.legible(color)));
    }

    public static MutableComponent faction(String id, String tag, int color) {
        return Component.empty().append(Mc.glyph(FONT + id, GLYPH)).append(colored(" [" + tag + "]", color));
    }

    public static Component decorate(String format, Badge badge, Component name) {
        MutableComponent result = Component.empty();
        for (String part : FORMATS.computeIfAbsent(format, NameTags::split)) {
            result.append(switch (part) {
                case "{flag}" -> Mc.glyph(FONT + badge.id, GLYPH);
                case "{tag}" -> colored(badge.tag, badge.color);
                case "{faction}" -> colored(badge.name, badge.color);
                case "{rank}" -> colored(badge.rank, badge.rankColor);
                case "{name}" -> Component.empty().withStyle(style -> style.withColor(Tint.legible(badge.color))).append(name);
                default -> colored(part, part.isBlank() ? PLAIN : badge.color);
            });
        }
        return result;
    }

    public static Component chat(ServerPlayer player, Component name) {
        var server = FactionMod.server();
        if (server == null || !server.rules.chatNames.get() || !FactionMod.bridge().present(player)) {
            return name;
        }
        var persona = Compat.persona(player);
        Faction faction = server.realm.factionOf(persona);
        if (faction == null) {
            return name;
        }
        Rank rank = faction.rankOf(persona);
        return decorate(server.rules.chatFormat.get(), new Badge(faction.id.toString(), faction.tag, faction.name, faction.color,
            rank.name, rank.color), name);
    }

    private NameTags() {}
}
