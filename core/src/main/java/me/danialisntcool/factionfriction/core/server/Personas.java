package me.danialisntcool.factionfriction.core.server;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Personas {
    private static final String FIRST = "default";

    private final Realm realm;
    private final Map<UUID, Set<String>> seen = new HashMap<>();

    Personas(Realm realm) {
        this.realm = realm;
    }

    public UUID persona(UUID account, String current, Set<String> names) {
        Map<String, UUID> known = realm.profiles.get(account);
        if (known == null) {
            known = new HashMap<>();
            known.put(names.contains(FIRST) ? FIRST : current, account);
            realm.profiles.put(account, known);
            realm.touch();
        }
        Set<String> before = seen.get(account);
        if (!names.equals(before)) {
            if (before != null) {
                followRename(known, before, names);
            }
            seen.put(account, Set.copyOf(names));
        }
        UUID persona = known.get(current);
        if (persona == null) {
            persona = UUID.randomUUID();
            known.put(current, persona);
            realm.touch();
        }
        return persona;
    }

    private void followRename(Map<String, UUID> known, Set<String> before, Set<String> names) {
        var gone = new HashSet<>(before);
        gone.removeAll(names);
        var fresh = new HashSet<>(names);
        fresh.removeAll(before);
        if (gone.size() != 1 || fresh.size() != 1) {
            return;
        }
        UUID persona = known.remove(gone.iterator().next());
        if (persona != null) {
            known.put(fresh.iterator().next(), persona);
            realm.touch();
        }
    }
}
