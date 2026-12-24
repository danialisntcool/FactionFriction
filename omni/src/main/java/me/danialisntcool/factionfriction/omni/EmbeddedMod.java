package me.danialisntcool.factionfriction.omni;

import cpw.mods.niofs.union.UnionFileSystem;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipFile;

public record EmbeddedMod(Path outer, Path mod) {
    private static final String CACHE = ".cache/factionfriction";
    private static final String NAMES = "(?i).*(ff-ml|faction.?friction).*[.]jar";

    public static List<EmbeddedMod> all(Path game, Path mods, String target) {
        var found = new ArrayList<EmbeddedMod>();
        try {
            Path own = own();
            EmbeddedMod current = unpack(own, game, target);
            if (current == null) {
                throw new IllegalStateException("The Faction Friction file is incomplete. Download it again");
            }
            found.add(current);
            if (Files.isDirectory(mods)) {
                try (var files = Files.newDirectoryStream(mods, file -> file.getFileName().toString().matches(NAMES))) {
                    for (Path file : files) {
                        EmbeddedMod other = Files.isSameFile(file, own) ? null : unpack(file, game, target);
                        if (other != null) {
                            found.add(other);
                        }
                    }
                }
            }
            tidy(found, target);
        } catch (IOException | URISyntaxException failure) {
            throw new IllegalStateException("Could not open the Faction Friction file", failure);
        }
        return found;
    }

    private static Path own() throws URISyntaxException {
        Path root = Path.of(EmbeddedMod.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return root.getFileSystem() == FileSystems.getDefault() ? root : ((UnionFileSystem) root.getFileSystem()).getPrimaryPath();
    }

    private static EmbeddedMod unpack(Path outer, Path game, String target) throws IOException {
        byte[] content;
        String name;
        try (var zip = new ZipFile(outer.toFile())) {
            var entry = zip.getEntry("META-INF/jars/factionfriction-" + target + ".jar");
            if (entry == null) {
                return null;
            }
            name = "factionfriction-" + target + "-" + Long.toHexString(entry.getCrc()) + ".jar";
            try (var stream = zip.getInputStream(entry)) {
                content = stream.readAllBytes();
            }
        }
        Path folder = Files.createDirectories(game.resolve(CACHE));
        Path mod = folder.resolve(name);
        if (!Files.isRegularFile(mod) || !Arrays.equals(content, Files.readAllBytes(mod))) {
            Path partial = Files.createTempFile(folder, "factionfriction", ".part");
            Files.write(partial, content);
            Files.move(partial, mod, StandardCopyOption.REPLACE_EXISTING);
        }
        return new EmbeddedMod(outer, mod);
    }

    private static void tidy(List<EmbeddedMod> used, String target) throws IOException {
        try (var files = Files.newDirectoryStream(used.get(0).mod.getParent(), "factionfriction-" + target + "-*.jar")) {
            for (Path file : files) {
                if (used.stream().noneMatch(kept -> kept.mod.equals(file)) && !file.toFile().delete()) {
                    file.toFile().deleteOnExit();
                }
            }
        }
    }
}
