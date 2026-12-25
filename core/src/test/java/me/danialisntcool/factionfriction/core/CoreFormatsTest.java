package me.danialisntcool.factionfriction.core;

import me.danialisntcool.factionfriction.core.claim.Rectangles;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Names;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CoreFormatsTest {
    @Test
    void flagsRoundTripWithFewAndManyColors() {
        assertArrayEquals(FlagArt.standard(0xAA3311), FlagArt.decode(FlagArt.encode(FlagArt.standard(0xAA3311))));
        int[] noise = new Random(4).ints(FlagArt.PIXELS).map(color -> color | 0xFF000000).toArray();
        byte[] encoded = FlagArt.encode(noise);
        assertArrayEquals(noise, FlagArt.decode(encoded));
        assertTrue(encoded.length <= ToServer.FLAG_BYTES);
        assertNull(FlagArt.decode(new byte[] {1, 2, 3}));
    }

    @Test
    void acronymsComeFromTheName() {
        assertEquals("USE", Names.acronym("United States of Earth", 3));
        assertEquals("USE", Names.acronym("United States of Earth", 5));
        assertEquals("AVA", Names.acronym("Avalon", 5));
    }

    @Test
    void rulesSurviveTheConfigFile(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("rules.toml");
        var rules = new Rules();
        rules.claimBase.accept("7");
        rules.defeat.accept("CAPTURE");
        rules.price.accept("minecraft:iron_ingot=8\nminecraft:gold_ingot=1");
        rules.chatFormat.accept("{flag} \"{tag}\" # {name}");
        rules.save(file);
        var loaded = new Rules();
        assertTrue(loaded.load(file).isEmpty());
        assertEquals(rules.snapshot(), loaded.snapshot());
        Files.writeString(file, "[claims]\nbaseLimit = lots\nperMember = 3\n");
        assertEquals(List.of("claims.baseLimit"), loaded.load(file));
        assertEquals(3, loaded.claimPerMember.get());
        assertEquals(48, loaded.claimBase.get());
        assertTrue(new Prefs().snapshot().size() > 10);
    }

    @Test
    void messagesRoundTripAndRejectDamage() {
        var land = new ToServer.Land(ToServer.LandAction.FORCE, "minecraft:overworld", List.of(ChunkRef.pack(-3, 9), 5L));
        assertEquals(land, ToServer.decode(ToServer.encode(land)));
        assertThrows(IllegalArgumentException.class, () -> ToServer.decode(new byte[] {12, 1}));
        assertThrows(IllegalArgumentException.class, () -> ToServer.decode(new byte[] {99}));
        assertThrows(IllegalArgumentException.class, () -> ToServer.decode(new byte[0]));
        var self = new ToClient.Self(new UUID(1, 2), new UUID(3, 4), List.of(), List.of(), List.of(), List.of(new UUID(5, 6)), 1, 2, 3, 4, 5);
        assertEquals(self, ToClient.decode(ToClient.encode(self)));
        assertEquals(ToServer.TYPES.size(), ToServer.READERS.size());
        assertEquals(ToClient.TYPES.size(), ToClient.READERS.size());
    }

    @Test
    void rectanglesCoverExactlyTheLand() {
        var land = List.of(new ChunkRef("w", 0, 0), new ChunkRef("w", 1, 0), new ChunkRef("w", 0, 1), new ChunkRef("w", 1, 1), new ChunkRef("w", 4, 1), new ChunkRef("n", 0, 0));
        var merged = Rectangles.merge(land, "w");
        assertEquals(2, merged.size());
        assertEquals(5, merged.stream().mapToInt(r -> (r.endX() - r.minX()) * (r.endZ() - r.minZ())).sum());
    }

    @Test
    void packedChunksKeepTheirSign() {
        long packed = ChunkRef.pack(-7, -1);
        assertEquals(-7, ChunkRef.unpackX(packed));
        assertEquals(-1, ChunkRef.unpackZ(packed));
    }

    @Test
    void outlinesFollowTheBorderAndKeepHoles() {
        var ring = new java.util.ArrayList<ChunkRef>();
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                if (x != 2 || z != 2) {
                    ring.add(new ChunkRef("w", x, z));
                }
            }
        }
        ring.add(new ChunkRef("w", 5, 5));
        ring.add(new ChunkRef("other", 9, 9));
        var plots = me.danialisntcool.factionfriction.core.claim.Outlines.trace(ring, "w");
        assertEquals(2, plots.size());
        var big = plots.stream().filter(plot -> !plot.holes().isEmpty()).findFirst().orElseThrow();
        assertEquals(4, big.edge().size());
        assertEquals(1, big.holes().size());
        assertEquals(4, big.holes().get(0).size());
        var pinched = me.danialisntcool.factionfriction.core.claim.Outlines.trace(List.of(new ChunkRef("w", 0, 0), new ChunkRef("w", 1, 0),
            new ChunkRef("w", 0, 1), new ChunkRef("w", 0, 2), new ChunkRef("w", 1, 2), new ChunkRef("w", 2, 2), new ChunkRef("w", 2, 1)), "w");
        assertEquals(1, pinched.size());
        assertEquals(1, pinched.get(0).holes().size() + (pinched.get(0).edge().size() > 8 ? 1 : 0));
    }
}
