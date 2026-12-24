package me.danialisntcool.factionfriction.smoke;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class FabricSmoke implements ModInitializer {
    @Override
    public void onInitialize() {
        String seed = System.getProperty("ff.smoke.seed");
        if (seed != null) {
            plant(Path.of(seed));
        }
        ServerTickEvents.END_SERVER_TICK.register(ServerSmoke::serverTick);
    }

    private static void plant(Path seed) {
        try (var files = Files.walk(seed)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                Path target = Path.of("").toAbsolutePath().resolve(seed.relativize(file).toString());
                Files.createDirectories(target.getParent());
                Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }
}
