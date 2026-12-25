package me.danialisntcool.factionfriction.core;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class LanguageTest {
    private static final Path FOLDER = Path.of("..", "minecraft", "common", "src", "main", "resources", "assets", "factionfriction", "lang");
    private static final Pattern ENTRY = Pattern.compile("^  \"([^\"]+)\": \"((?:[^\"\\\\]|\\\\.)*)\",?$");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?[s%]|%.?");

    private static Map<String, String> texts(Path file) throws IOException {
        var texts = new LinkedHashMap<String, String>();
        for (String line : Files.readAllLines(file)) {
            var entry = ENTRY.matcher(line);
            if (entry.matches()) {
                assertNull(texts.put(entry.group(1), entry.group(2)), entry.group(1) + " appears twice in " + file.getFileName());
            } else {
                assertTrue(line.equals("{") || line.equals("}") || line.isEmpty(), file.getFileName() + ": " + line);
            }
        }
        return texts;
    }

    private static Map<String, Long> placeholders(String text) {
        return PLACEHOLDER.matcher(text).results().map(match -> match.group().replaceAll("\\d+\\$", ""))
            .collect(Collectors.groupingBy(place -> place, Collectors.counting()));
    }

    @Test
    void everyLanguageHasTheSameTextsAndPlaceholders() throws IOException {
        var english = texts(FOLDER.resolve("en_us.json"));
        assertTrue(english.size() > 500);
        List<Path> files;
        try (var listing = Files.list(FOLDER)) {
            files = listing.sorted().toList();
        }
        assertTrue(files.size() > 1);
        for (Path file : files) {
            var texts = texts(file);
            assertEquals(new TreeSet<>(english.keySet()), new TreeSet<>(texts.keySet()), file.getFileName().toString());
            texts.forEach((key, text) -> {
                assertFalse(text.isBlank(), file.getFileName() + " " + key);
                assertEquals(placeholders(english.get(key)), placeholders(text), file.getFileName() + " " + key);
            });
        }
    }
}
