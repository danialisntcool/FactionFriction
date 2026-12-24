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
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;
import me.danialisntcool.factionfriction.core.server.Actor;
import me.danialisntcool.factionfriction.core.server.FactionServer;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.List;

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
                .then(literal("create").then(argument("name", StringArgumentType.greedyString())
                    .executes(context -> as(context, actor -> core().membership.create(actor, text(context, "name"), "",
                        actor.persona().hashCode() & 0xFFFFFF, new byte[0]) != null))))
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
                .then(literal("admin").requires(Mc::operator)
                    .then(literal("bypass").executes(context -> as(context, actor -> {
                        boolean on = FactionMod.toggleBypass(actor.account());
                        context.getSource().sendSystemMessage(Component.literal(on ? "Claim protection no longer applies to you" : "Claim protection applies to you again"));
                        return true;
                    })))
                    .then(literal("reload").executes(context -> say(context, FactionMod.reloadRules() ? "Rules reloaded" : "Rules could not be read, see the log")))
                    .then(literal("save").executes(context -> {
                        FactionMod.save();
                        return say(context, "Faction data saved");
                    }))
                    .then(literal("disband").then(argument("name", StringArgumentType.greedyString()).suggests(FACTIONS)
                        .executes(context -> withFaction(context, faction -> core().membership.dissolve(faction, "disbanded")))))
                    .then(literal("endsieges").executes(context -> {
                        int count = core().realm.sieges.size();
                        for (Siege siege : List.copyOf(core().realm.sieges.values())) {
                            core().conflict.cancelAll(core().realm.faction(siege.attacker));
                        }
                        return say(context, "Ended " + count + " sieges");
                    }))
                    .then(literal("release").executes(context -> as(context, actor -> {
                        Faction owner = core().realm.faction(core().realm.claims.owner(actor.chunk()));
                        return owner != null && core().territory.release(owner, actor.chunk());
                    })))
                    .then(literal("rule").then(argument("rule", StringArgumentType.word()).suggests(RULES)
                        .executes(context -> {
                            var option = core().rules.find(text(context, "rule"));
                            return say(context, option == null ? "Unknown rule" : option.path() + " = " + option.raw() + "\n" + option.comment);
                        })
                        .then(argument("value", StringArgumentType.greedyString()).executes(context -> {
                            var option = core().rules.find(text(context, "rule"));
                            if (option == null || !option.accept(text(context, "value"))) {
                                return say(context, "That value does not work");
                            }
                            core().rulesChanged();
                            return say(context, option.path() + " = " + option.raw());
                        }))))));
        }
    }

    private static String text(CommandContext<CommandSourceStack> context, String key) {
        return StringArgumentType.getString(context, key);
    }

    private static int as(CommandContext<CommandSourceStack> context, Action action) throws CommandSyntaxException {
        Actor actor = FactionMod.bridge().describe(context.getSource().getPlayerOrException());
        return action.run(actor) ? 1 : 0;
    }

    private static int say(CommandContext<CommandSourceStack> context, String text) {
        context.getSource().sendSystemMessage(Component.literal(text));
        return 1;
    }

    private static boolean open(Actor actor, ToClient.Page page) {
        core().sync.open(actor.account(), page);
        return true;
    }

    private static boolean land(Actor actor, LandAction action) {
        ChunkRef chunk = actor.chunk();
        return core().territory.change(actor, action, chunk.world(), List.of(chunk.packed())) > 0;
    }

    private static int withFaction(CommandContext<CommandSourceStack> context, java.util.function.Consumer<Faction> action) {
        Faction faction = core().realm.named(text(context, "name"));
        if (faction == null) {
            return say(context, "Unknown faction");
        }
        action.accept(faction);
        return say(context, "Done");
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        var factions = core().realm.factions.values();
        if (factions.isEmpty()) {
            return say(context, "No factions yet");
        }
        for (Faction faction : factions) {
            context.getSource().sendSystemMessage(NameTags.faction(faction.id.toString(), faction.tag, faction.color)
                .append(Component.literal(" " + faction.name + ", " + faction.members.size() + " members, "
                    + core().realm.claims.count(faction.id) + " chunks").withStyle(style -> style.withColor(0xD8D2C4))));
        }
        return factions.size();
    }

    private FactionCommands() {}
}
