package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.FactionMod;

import java.util.ArrayList;
import java.util.List;

final class Smoke {
    static final List<String> failures = new ArrayList<>();

    static void check(String name, boolean passed) {
        FactionMod.LOGGER.info("SMOKE {} {}", passed ? "PASS" : "FAIL", name);
        if (!passed) {
            failures.add(name);
        }
    }

    private Smoke() {}
}
