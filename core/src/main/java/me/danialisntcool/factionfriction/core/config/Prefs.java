package me.danialisntcool.factionfriction.core.config;

import java.util.List;
import java.util.regex.Pattern;

public final class Prefs extends Options {
    public enum BorderHeight { HALF_BLOCK, FULL_BLOCK }

    public enum Corner { TOP, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, HIDDEN }

    { section("menu"); }
    public final Option<Boolean> motion = toggle("animations", true, "Wave flags and animate the menu.");
    public final Option<Boolean> sounds = toggle("sounds", true, "Play interface sounds.");
    public final Option<Integer> dim = number("backgroundDim", 60, 0, 100, "Percent the world is darkened behind the menu.");

    { section("map"); }
    public final Option<Integer> mapScale = number("chunkSize", 12, 4, 48, "Size of a chunk on the claim map.");
    public final Option<Boolean> mapGrid = toggle("grid", true, "Draw chunk lines on the claim map.");
    public final Option<Boolean> mapTerrain = toggle("terrain", true, "Draw terrain behind the claims.");
    public final Option<Integer> claimOpacity = number("claimOpacity", 45, 5, 100, "Percent opacity of claims on maps.");
    public final Option<Boolean> xaero = toggle("xaero", true, "Show and edit claims on Xaero's maps.");
    public final Option<Boolean> journeyMap = toggle("journeyMap", true, "Show and edit claims on JourneyMap.");
    public final Option<Boolean> voxelMap = toggle("voxelMap", true, "Show claims on VoxelMap.");

    { section("hud"); }
    public final Option<Corner> siegeHud = choice("siegeScore", Corner.TOP, "Where the siege score is shown.");
    public final Option<Boolean> borderNotice = toggle("territoryNotice", true, "Show whose land you are entering.");
    public final Option<Boolean> glow = toggle("teammateGlow", true, "Outline teammates during a siege.");
    public final Option<Boolean> rallies = toggle("rallyMarkers", true, "Show markers when a faction member rallies.");

    { section("notifications"); }
    public final Option<Boolean> notices = toggle("enabled", true, "Show notifications.");
    public final Option<Corner> noticeCorner = choice("position", Corner.TOP_RIGHT, "Corner where notifications appear.");
    public final Option<Integer> noticeSeconds = number("seconds", 5, 2, 30, "Seconds a notification stays on screen.");
    public final Option<Boolean> noticeSounds = toggle("sounds", true, "Play a sound for important notifications.");
    public final Option<Boolean> noticeChat = toggle("copyToChat", false, "Also write notifications in chat.");

    { section("borders"); }
    public final Option<Boolean> borders = toggle("enabled", true, "Show glowing borders around faction land.");
    public final Option<BorderHeight> borderHeight = choice("height", BorderHeight.FULL_BLOCK, "Height of the glowing borders.");
    public final Option<Integer> borderOpacity = number("opacity", 45, 5, 100, "Percent opacity of the glowing borders.");
    public final Option<Integer> borderRange = number("range", 5, 1, 12, "Chunks around you where borders are shown.");
    { section("flag"); }
    public final Option<Boolean> flagGrid = toggle("grid", true, "Draw pixel lines in the flag editor.");
    public final Option<List<String>> recentColors = list("recentColors", List.of("FFFFFF", "1D1D21", "B02E26", "F9801D", "FED83D", "5E7C16", "3C44AA", "8932B8"),
        Pattern.compile("[0-9A-Fa-f]{6}").asMatchPredicate(), "Colors last used in the flag editor.");
}
