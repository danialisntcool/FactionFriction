package me.danialisntcool.factionfriction.core.config;

import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class Rules extends Options {
    public enum Tie { DEFENDERS, ATTACKERS, DRAW }

    public enum Defeat { COLLAPSE, CAPTURE }

    public enum MapVisibility { EVERYONE, ALLIES, OWN }

    private static final Predicate<String> ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_/.-]+").asMatchPredicate();
    private static final Predicate<String> PRICE = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_/.-]+=[1-9][0-9]{0,3}").asMatchPredicate();

    { section("factions"); }
    public final Option<Integer> nameMin = number("nameMin", 3, 1, 32, "Shortest allowed faction name.");
    public final Option<Integer> nameMax = number("nameMax", 24, 3, 48, "Longest allowed faction name.");
    public final Option<Integer> tagMax = number("acronymMax", 5, 1, 8, "Longest allowed acronym.");
    public final Option<Integer> memberLimit = number("memberLimit", 50, 1, 1000, "Members a faction can have.");
    public final Option<Integer> customRanks = number("customRanks", 8, 0, 32, "Extra ranks a faction can add besides the standard ones.");
    public final Option<Integer> inviteMinutes = number("inviteMinutes", 15, 1, 10080, "Minutes before an invitation expires.");
    public final Option<Integer> allyLimit = number("allyLimit", 8, 0, 256, "Alliances a faction can hold at once.");
    public final Option<Boolean> announceFounding = toggle("announceFounding", true, "Tell everyone when a faction is founded or disbanded.");
    public final Option<Integer> inactiveDays = number("inactiveDays", 7, 0, 3650, "Days without any member online before a faction is removed and its land is freed. 0 turns this off.");
    public final Option<Integer> tableMinutes = number("tableMoveMinutes", 5, 1, 1440, "Minutes to put a picked up Faction Table somewhere else before it goes back.");
    public final Option<List<String>> blockedNames = list("blockedNames", List.of(), s -> true, "Words that cannot appear in a faction name or acronym.");

    { section("claims"); }
    public final Option<Integer> claimBase = number("baseLimit", 48, 0, 100000, "Chunks every faction can claim.");
    public final Option<Integer> claimPerMember = number("perMember", 12, 0, 10000, "Extra chunks for each member.");
    public final Option<Integer> claimPerHour = number("perActiveHour", 0, 0, 1000, "Extra chunks for each hour the faction had someone online.");
    public final Option<Integer> claimTableBonus = number("tableBonus", 16, 0, 10000, "Extra chunks while the Faction Table stands in claimed land.");
    public final Option<Integer> claimMax = number("maxLimit", 256, 1, 100000, "Upper bound on claims per faction.");
    public final Option<Integer> forceBase = number("forceLoadBase", 4, 0, 10000, "Chunks every faction can keep loaded.");
    public final Option<Integer> forcePerMember = number("forceLoadPerMember", 1, 0, 1000, "Extra force loaded chunks for each member.");
    public final Option<Integer> forceMax = number("forceLoadMax", 16, 0, 10000, "Upper bound on force loaded chunks per faction.");
    public final Option<Boolean> forceOffline = toggle("forceLoadOffline", false, "Keep force loading while no member is online.");
    public final Option<Boolean> connected = toggle("mustConnect", false, "New claims must share an edge with existing ones.");
    public final Option<Integer> buffer = number("buffer", 0, 0, 16, "Empty chunks required between two factions.");
    public final Option<Integer> reach = number("reach", 64, 0, 100000, "How many chunks away from you land can be claimed. 0 removes the limit.");
    public final Option<Integer> batch = number("selectionLimit", 1024, 1, 4000, "Chunks a single drag selection can change.");
    public final Option<List<String>> price = list("price", List.of(), PRICE, "Items consumed for each new claim, written as namespace:item=amount.");
    public final Option<List<String>> blockedWorlds = list("blockedDimensions", List.of(), ID, "Dimensions where land cannot be claimed.");
    public final Option<MapVisibility> visibility = choice("mapVisibility", MapVisibility.EVERYONE, "Whose claims players can see on maps.");

    { section("protection"); }
    public final Option<Boolean> guardBlocks = toggle("blocks", true, "Stop outsiders from breaking and placing blocks.");
    public final Option<Boolean> guardUse = toggle("interaction", true, "Stop outsiders from using doors, buttons and other blocks.");
    public final Option<Boolean> guardContainers = toggle("containers", true, "Stop outsiders from opening containers.");
    public final Option<Boolean> guardEntities = toggle("entities", true, "Protect animals, villagers, item frames, armor stands and vehicles.");
    public final Option<Boolean> guardExplosions = toggle("explosions", true, "Stop explosions from outsiders and mobs.");
    public final Option<Boolean> guardFire = toggle("fire", true, "Stop fire from crossing into claims.");
    public final Option<Boolean> guardFluids = toggle("fluids", true, "Stop fluids from crossing into claims.");
    public final Option<Boolean> guardPistons = toggle("pistons", true, "Stop pistons from crossing claim borders.");
    public final Option<Boolean> guardGriefing = toggle("mobGriefing", true, "Stop mobs from changing blocks in claims.");
    public final Option<Boolean> guardWilderness = toggle("wilderness", false, "Treat unclaimed land as protected.");
    public final Option<Boolean> claimPvp = toggle("pvpInClaims", false, "Allow fighting inside claims outside of a siege.");
    public final Option<Boolean> friendlyFire = toggle("friendlyFire", false, "Members of one faction can hurt each other.");
    public final Option<Boolean> allyFire = toggle("allyFire", false, "Allied factions can hurt each other.");
    public final Option<Boolean> allyUse = toggle("alliesInteract", true, "Allies can use doors and buttons.");
    public final Option<Boolean> allyContainers = toggle("alliesOpenContainers", false, "Allies can open containers.");
    public final Option<Boolean> allyBuild = toggle("alliesBuild", false, "Allies can break and place blocks.");
    public final Option<List<String>> openBlocks = list("publicBlocks", List.of("minecraft:crafting_table", "minecraft:ender_chest"), ID, "Blocks everyone can use inside claims.");
    public final Option<Boolean> flagLand = toggle("flagsNeedOwnLand", true, "Faction flags can only be placed in your own claims.");

    { section("war"); }
    public final Option<Boolean> wars = toggle("enabled", true, "Allow factions to declare war.");
    public final Option<Boolean> approval = toggle("adminApproval", false, "An operator must approve each declaration before the war begins.");
    public final Option<Integer> reasonMin = number("reasonMin", 5, 0, 100, "Shortest reason that can be given for a war.");
    public final Option<Integer> warLimit = number("warsPerFaction", 3, 1, 64, "Wars a faction can lead at once.");
    public final Option<Integer> graceMinutes = number("graceMinutes", 0, 0, 10080, "Minutes between the start of a war and the first siege.");
    public final Option<Integer> warDays = number("maxDays", 14, 0, 365, "Days before a war ends in a draw. 0 removes the limit.");
    public final Option<Integer> tableStrength = number("tableBreaks", 5, 1, 100, "Times the enemy must break the Faction Table in one siege to win the war.");
    public final Option<Defeat> defeat = choice("defeat", Defeat.COLLAPSE, "COLLAPSE disbands the faction whose Faction Table is broken. CAPTURE gives the winner the land around it instead.");
    public final Option<Integer> defeatRadius = number("defeatRadius", 1, 0, 32, "Chunks around the broken Faction Table that go to the winner.");
    public final Option<Boolean> allyJoin = toggle("alliesCanHelp", true, "Alliances can be asked to join a war.");
    public final Option<Integer> callMinutes = number("requestMinutes", 1440, 1, 100000, "Minutes an alliance has to answer a request for help.");
    public final Option<Boolean> surrender = toggle("surrender", true, "The leaders of a war can surrender.");
    public final Option<Integer> cooldown = number("cooldownMinutes", 60, 0, 100000, "Minutes before the same two factions can go to war again.");
    public final Option<Integer> lossShield = number("lossShieldMinutes", 60, 0, 100000, "Minutes a faction cannot be attacked after losing a war.");
    public final Option<Integer> newShield = number("newFactionShieldMinutes", 60, 0, 100000, "Minutes a new faction cannot be attacked.");
    public final Option<Boolean> broadcast = toggle("announceToEveryone", true, "Announce wars and sieges to the whole server.");

    { section("sieges"); }
    public final Option<Boolean> sieges = toggle("enabled", true, "Allow sieges during a war.");
    public final Option<Integer> onlinePercent = number("onlinePercent", 50, 0, 100, "Share of each faction that must be online to start a siege.");
    public final Option<Integer> returnMinutes = number("returnMinutes", 1440, 0, 43200, "Minutes a faction has to come back after everyone in it left a siege. It loses the siege after that. 0 turns this off.");
    public final Option<Integer> logoutSeconds = number("logoutSeconds", 60, 5, 3600, "Seconds nobody of a faction must be online before the siege pauses.");
    public final Option<Integer> prepSeconds = number("preparationSeconds", 300, 0, 86400, "Seconds between starting a siege and the fighting.");
    public final Option<Integer> siegeSeconds = number("durationSeconds", 900, 10, 86400, "Seconds a siege lasts.");
    public final Option<Integer> goal = number("pointsToWin", 15, 1, 10000, "Points that end a siege early.");
    public final Option<Integer> killPoints = number("killPoints", 1, 0, 1000, "Points for a kill inside the combat zone.");
    public final Option<Integer> repeatKill = number("repeatKillSeconds", 20, 0, 3600, "Seconds before killing the same player scores again.");
    public final Option<Integer> holdSeconds = number("holdSeconds", 30, 0, 3600, "Seconds of holding the target chunk that earn points. 0 turns this off.");
    public final Option<Integer> holdPoints = number("holdPoints", 1, 0, 1000, "Points for holding the target chunk.");
    public final Option<Integer> campHealth = number("campStrength", 5, 0, 1000, "Times defenders must break the Siege Camp to win. 0 makes it unbreakable.");
    public final Option<Integer> breachRadius = number("breachRadius", 1, 0, 8, "Chunks around the camp where both sides can build and break.");
    public final Option<Boolean> breachAll = toggle("breachAllLand", false, "Attackers can build and break in all land of the defender during a siege.");
    public final Option<Integer> combatRadius = number("combatRadius", 2, 0, 16, "Chunks around the camp where kills score.");
    public final Option<Boolean> lockZone = toggle("lockCombatZone", true, "Stop outsiders from building and fighting in the combat zone.");
    public final Option<Integer> captureRadius = number("captureRadius", 0, 0, 16, "Defender chunks around the target that change hands with it.");
    public final Option<Boolean> needBorder = toggle("needSharedBorder", false, "The target must touch the attacker's land.");
    public final Option<Integer> siegeLimit = number("siegesPerFaction", 1, 1, 64, "Sieges a faction can take part in at once.");
    public final Option<Integer> pause = number("pauseMinutes", 10, 0, 100000, "Minutes between two sieges by the same attacker in one war.");
    public final Option<Tie> tie = choice("tie", Tie.DEFENDERS, "Who wins when the score is level at the end.");
    public final Option<Boolean> glow = toggle("teammateGlow", true, "Teammates glow in the faction color during a siege.");

    { section("messages"); }
    public final Option<Integer> inboxLimit = number("inboxLimit", 100, 10, 1000, "Messages kept in the inbox of a faction.");
    public final Option<Boolean> letters = toggle("betweenFactions", true, "Factions can send messages to each other.");
    public final Option<Integer> letterPause = number("cooldownSeconds", 5, 0, 3600, "Seconds between two messages from the same player.");
    public final Option<Boolean> factionChat = toggle("factionChat", true, "Members can use a private faction chat.");
    public final Option<Boolean> rally = toggle("rally", true, "Members can call their faction to where they stand.");
    public final Option<Integer> rallySeconds = number("rallySeconds", 60, 5, 600, "Seconds a rally marker stays visible.");
    public final Option<Integer> rallyPause = number("rallyCooldownSeconds", 10, 0, 3600, "Seconds before the same player can rally again.");

    { section("names"); }
    public final Option<Boolean> chatNames = toggle("chat", true, "Show faction flags and colors in chat.");
    public final Option<Boolean> headNames = toggle("aboveHeads", true, "Show faction flags and colors above players.");
    public final Option<Boolean> tabNames = toggle("tabList", true, "Show faction flags and colors in the player list.");
    public final Option<String> chatFormat = text("chatFormat", "{flag} [{tag}] {name}", "Available parts are {flag}, {tag}, {faction}, {rank} and {name}.");
    public final Option<String> headFormat = text("aboveHeadFormat", "{flag} [{tag}] {name}", "Available parts are {flag}, {tag}, {faction}, {rank} and {name}.");
    public final Option<String> tabFormat = text("tabFormat", "{flag} [{tag}] {name}", "Available parts are {flag}, {tag}, {faction}, {rank} and {name}.");

    { section("compatibility"); }
    public final Option<Boolean> bindContraptions = toggle("bindContraptions", true, "Create contraptions belong to the faction that assembled them.");
    public final Option<Boolean> guardContraptions = toggle("protectContraptions", true, "Outsiders cannot control or take apart another faction's contraptions.");
    public final Option<Boolean> shipsInClaims = toggle("protectShipsInClaims", true, "Create Aeronautics ships are protected while they are inside claims.");
    public final Option<Boolean> shipsOutside = toggle("protectShipsOutsideClaims", false, "Create Aeronautics ships stay protected by their own faction outside claims.");
    public final Option<Boolean> switchyProfiles = toggle("switchyProfiles", true, "Each Switchy profile has its own faction membership.");
    public final Option<Boolean> blueMap = toggle("blueMap", true, "Show claims and Faction Tables on BlueMap.");
    public final Option<Boolean> squaremap = toggle("squaremap", true, "Show claims and Faction Tables on squaremap.");
    public final Option<Boolean> pl3xMap = toggle("pl3xMap", true, "Show claims and Faction Tables on Pl3xMap.");
    public final Option<Boolean> dynmap = toggle("dynmap", true, "Show claims and Faction Tables on Dynmap.");
    public final Option<Boolean> friendlyServants = toggle("friendlyServants", true, "Pets, Goety servants and Superb Warfare targeting treat faction members and allies as friends.");
}
