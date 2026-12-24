package me.danialisntcool.factionfriction.core.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PersonasTest {
    private final UUID account = new UUID(1, 1);
    private final Realm realm = new Realm();
    private final Personas personas = new Personas(realm);

    @Test
    void theOriginalProfileKeepsTheAccountWhenAnotherIsSeenFirst() {
        UUID second = personas.persona(account, "understudy", Set.of("default", "understudy"));
        assertNotEquals(account, second);
        assertEquals(account, personas.persona(account, "default", Set.of("default", "understudy")));
        assertEquals(second, personas.persona(account, "understudy", Set.of("default", "understudy")));
        assertEquals(Set.of(account, second), Set.copyOf(realm.personas(account)));
    }

    @Test
    void renamingAProfileKeepsItsIdentity() {
        UUID second = personas.persona(account, "understudy", Set.of("default", "understudy"));
        assertEquals(second, personas.persona(account, "knight", Set.of("default", "knight")));
        assertEquals(account, personas.persona(account, "king", Set.of("king", "knight")));
        assertNotEquals(second, personas.persona(account, "understudy", Set.of("king", "knight", "understudy")));
    }

    @Test
    void aDeletedProfileIsNotHandedToTheNextOne() {
        UUID second = personas.persona(account, "understudy", Set.of("default", "understudy"));
        personas.persona(account, "default", Set.of("default"));
        assertNotEquals(second, personas.persona(account, "squire", Set.of("default", "squire")));
        assertEquals(second, personas.persona(account, "understudy", Set.of("default", "squire", "understudy")));
    }

    @Test
    void anAccountWithoutTheOriginalProfileUsesItsCurrentOne() {
        assertEquals(account, personas.persona(account, "knight", Set.of("knight", "squire")));
        assertNotEquals(account, personas.persona(account, "squire", Set.of("knight", "squire")));
    }

    @Test
    void identitiesSurviveARestart(@TempDir Path folder) throws Exception {
        UUID second = personas.persona(account, "understudy", Set.of("default", "understudy"));
        var store = new StateStore(folder.resolve("factions.json"));
        store.save(realm);
        var restarted = new Personas(store.load());
        assertEquals(second, restarted.persona(account, "understudy", Set.of("default", "understudy")));
        assertEquals(account, restarted.persona(account, "default", Set.of("default", "understudy")));
    }
}
