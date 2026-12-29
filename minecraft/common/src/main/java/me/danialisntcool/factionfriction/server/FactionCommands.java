package me.danialisntcool.factionfriction.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.net.ToServer.AdminAction;
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;
import me.danialisntcool.factionfriction.core.server.Actor;
import me.danialisntcool.factionfriction.core.server.FactionServer;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class FactionCommands {
    private static final SuggestionProvider<CommandSourceStack> FACTIONS = (context, builder) ->
        SharedSuggestionProvider.suggest(core().realm.factions.values().stream().map(faction -> faction.name), builder);
    private static final SuggestionProvider<CommandSourceStack> RULES = (context, builder) ->
        SharedSuggestionProvider.suggest(core().rules.snapshot().keySet(), builder);

    private interface Action {
        boolean run(Actor actor);
    }

    private static FactionServer core() {
        return FactionMod.server();
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String name : List.of("faction", "ff")) {
            dispatcher.register(literal(name)
                .executes(context -> as(context, actor -> open(actor, ToClient.Page.MENU)))
                .then(literal("map").executes(context -> as(context, actor -> open(actor, ToClient.Page.MAP))))
                .then(literal("inbox").executes(context -> as(context, actor -> open(actor, ToClient.Page.INBOX))))
                .then(literal("invite").then(argument("player", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(context.getSource().getOnlinePlayerNames(), builder))
                    .executes(context -> as(context, actor -> core().membership.invite(actor, text(context, "player"))))))
                .then(literal("join").then(argument("name", StringArgumentType.greedyString()).suggests(FACTIONS)
                    .executes(context -> as(context, actor -> {
                        Faction faction = core().realm.named(text(context, "name"));
                        return faction == null ? core().sync.deny(actor, "invite_gone") : core().membership.answer(actor, faction.id, true);
                    }))))
                .then(literal("leave").executes(context -> as(context, actor -> core().membership.leave(actor))))
                .then(literal("claim").executes(context -> as(context, actor -> land(actor, LandAction.CLAIM))))
                .then(literal("unclaim").executes(context -> as(context, actor -> land(actor, LandAction.UNCLAIM))))
                .then(literal("list").executes(FactionCommands::list))
                .then(literal("rally").executes(context -> as(context, actor -> core().comms.rally(actor))))
                .then(literal("chat").executes(context -> as(context, actor -> core().comms.toggle(actor)))
                    .then(argument("message", StringArgumentType.greedyString()).executes(FactionCommands::chat)))
                .then(literal("admin").requires(Mc::operator)
                    .then(literal("panel").executes(context -> as(context, actor -> {
                        core().sync.open(actor.account(), ToClient.Page.ADMIN);
                        return true;
                    })))
                    .then(literal("bypass").executes(context -> as(context, actor -> order(actor, AdminAction.BYPASS, null))))
                    .then(literal("unclaim").executes(context -> as(context, actor ->
                        core().admin.land(actor, null, actor.chunk().world(), List.of(actor.chunk().packed())))))
                    .then(literal("disband").then(argument("name", StringArgumentType.greedyString()).suggests(FACTIONS)
                        .executes(FactionCommands::disband)))
                    .then(literal("reload").executes(FactionCommands::reload))
                    .then(literal("save").executes(context -> {
                        FactionMod.save();
                        return say(context, "saved");
                    }))
                    .then(literal("rule").then(argument("rule", StringArgumentType.word()).suggests(RULES)
                        .executes(context -> rule(context, null))
                        .then(argument("value", StringArgumentType.greedyString())
                            .executes(context -> rule(context, text(context, "value"))))))));
        }
        dispatcher.register(literal("fc").executes(context -> as(context, actor -> core().comms.toggle(actor)))
            .then(argument("message", StringArgumentType.greedyString()).executes(FactionCommands::chat)));
    }

    private static int chat(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return as(context, actor -> core().comms.say(actor, text(context, "message")));
    }

    private static String text(CommandContext<CommandSourceStack> context, String key) {
        return StringArgumentType.getString(context, key);
    }

    private static int as(CommandContext<CommandSourceStack> context, Action action) throws CommandSyntaxException {
        Actor actor = FactionMod.bridge().describe(context.getSource().getPlayerOrException());
        return action.run(actor) ? 1 : 0;
    }

    private static int say(CommandContext<CommandSourceStack> context, String key, Object... args) {
        context.getSource().sendSystemMessage(Component.translatable("factionfriction.command." + key, args));
        return 1;
    }

    private static boolean open(Actor actor, ToClient.Page page) {
        if (core().realm.factionOf(actor.persona()) == null && core().membership.invites(actor.persona()).isEmpty()) {
            core().sync.notice(actor.account(), "found_first", ToClient.Tone.INFO);
            return false;
        }
        core().sync.open(actor.account(), page);
        return true;
    }

    private static boolean land(Actor actor, LandAction action) {
        ChunkRef chunk = actor.chunk();
        return core().territory.change(actor, action, chunk.world(), List.of(chunk.packed())) > 0;
    }

    private static boolean order(Actor actor, AdminAction action, UUID subject) {
        return core().admin.run(actor, new ToServer.Admin(action, subject, null, "", "", 0));
    }

    private static int disband(CommandContext<CommandSourceStack> context) {
        Faction faction = core().realm.named(text(context, "name"));
        if (faction == null) {
            return say(context, "no_faction", text(context, "name"));
        }
        core().membership.dissolve(faction, "disbanded");
        return say(context, "disbanded", faction.name);
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        try {
            List<String> problems = FactionMod.reloadRules();
            return problems.isEmpty() ? say(context, "reloaded") : say(context, "reload_problems", String.join(", ", problems));
        } catch (IOException failed) {
            FactionMod.LOGGER.error("Could not read the server settings", failed);
            return say(context, "reload_failed");
        }
    }

    private static int rule(CommandContext<CommandSourceStack> context, String value) {
        String path = text(context, "rule");
        var option = core().rules.find(path);
        if (option == null) {
            return say(context, "rule_unknown", path);
        }
        if (value != null) {
            if (!option.accept(value)) {
                return say(context, "rule_refused", value, path);
            }
            core().rulesChanged();
        }
        say(context, "rule", Component.translatable("factionfriction.rule." + option.path()), option.raw());
        context.getSource().sendSystemMessage(Component.translatable("factionfriction.rule." + option.path() + ".detail"));
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        var factions = core().realm.factions.values();
        if (factions.isEmpty()) {
            return say(context, "empty");
        }
        for (Faction faction : factions) {
            say(context, "list", faction.name, faction.tag, faction.members.size(), core().realm.claims.count(faction.id));
        }
        return factions.size();
    }

    private FactionCommands() {}
}
