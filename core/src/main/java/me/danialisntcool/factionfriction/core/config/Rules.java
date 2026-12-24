package me.danialisntcool.factionfriction.core.config;

import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class Rules extends Options {
    public enum Tie { DEFENDERS, ATTACKERS, DRAW }

    public enum CapitalFate { COLLAPSE, CAPTURE, LAST_STAND }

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

    { section("conflict"); }
    public final Option<Boolean> sieges = toggle("enabled", true, "Allow sieges.");
    public final Option<Integer> onlinePercent = number("onlinePercent", 50, 0, 100, "Share of each roster that must be online to declare a siege.");
    public final Option<Integer> prepSeconds = number("preparationSeconds", 300, 0, 86400, "Seconds between the declaration and the fighting.");
    public final Option<Integer> siegeSeconds = number("durationSeconds", 900, 10, 86400, "Seconds a siege lasts.");
    public final Option<Integer> goal = number("pointsToWin", 15, 1, 10000, "Points that end a siege early.");
    public final Option<Integer> killPoints = number("killPoints", 1, 0, 1000, "Points for a kill inside the combat zone.");
    public final Option<Integer> repeatKill = number("repeatKillSeconds", 20, 0, 3600, "Seconds before killing the same player scores again.");
    public final Option<Integer> holdSeconds = number("holdSeconds", 30, 0, 3600, "Seconds of holding the target chunk that earn points. 0 turns this off.");
    public final Option<Integer> holdPoints = number("holdPoints", 1, 0, 1000, "Points for holding the target chunk.");
    public final Option<Integer> campHealth = number("campStrength", 5, 0, 1000, "Times defenders must break the Siege Camp to win. 0 makes it unbreakable.");
    public final Option<Integer> breachRadius = number("breachRadius", 1, 0, 8, "Chunks around the camp where both sides can build and break.");
    public final Option<Integer> combatRadius = number("combatRadius", 2, 0, 16, "Chunks around the camp where kills score.");
    public final Option<Boolean> lockZone = toggle("lockCombatZone", true, "Stop outsiders from building and fighting in the combat zone.");
    public final Option<Integer> captureRadius = number("captureRadius", 0, 0, 16, "Defender chunks around the target that change hands with it.");
    public final Option<Boolean> needBorder = toggle("needSharedBorder", true, "The target must touch the attacker's land.");
    public final Option<Integer> siegeLimit = number("siegesPerFaction", 1, 1, 64, "Sieges a faction can take part in at once.");
    public final Option<Boolean> allyJoin = toggle("alliesJoin", true, "Allies can fight and score for the side they support.");
    public final Option<Integer> cooldown = number("cooldownMinutes", 60, 0, 100000, "Minutes before the same faction can be attacked again by the same attacker.");
    public final Option<Integer> lossShield = number("lossShieldMinutes", 30, 0, 100000, "Minutes of immunity after losing land.");
    public final Option<Integer> newShield = number("newFactionShieldMinutes", 60, 0, 100000, "Minutes of immunity for a new faction.");
    public final Option<Tie> tie = choice("tie", Tie.DEFENDERS, "Who wins when the score is level at the end.");
    public final Option<CapitalFate> capital = choice("capital", CapitalFate.COLLAPSE, "COLLAPSE disbands a faction whose Faction Table chunk falls. CAPTURE treats it like other land. LAST_STAND protects it until it is the last claim.");
    public final Option<Boolean> surrender = toggle("surrender", true, "Either side can surrender.");
    public final Option<Boolean> broadcast = toggle("announceToEveryone", true, "Announce sieges to the whole server.");
    public final Option<Boolean> glow = toggle("teammateGlow", true, "Teammates glow in the faction color during a siege.");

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
    public final Option<Boolean> friendlyServants = toggle("friendlyServants", true, "Pets, Goety servants and Superb Warfare targeting treat faction members and allies as friends.");
}
