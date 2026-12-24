package me.danialisntcool.factionfriction.core.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public class Options {
    private final Map<String, Option<?>> all = new LinkedHashMap<>();
    private String section = "general";

    protected final void section(String name) {
        section = name;
    }

    private <T> Option<T> add(Option<T> option) {
        all.put(option.path(), option);
        return option;
    }

    protected final Option<Boolean> toggle(String key, boolean standard, String comment) {
        return add(new Option<>(section, key, comment, Option.Type.TOGGLE, standard, 0, 1, List.of(), s -> true));
    }

    protected final Option<Integer> number(String key, int standard, int min, int max, String comment) {
        return add(new Option<>(section, key, comment, Option.Type.NUMBER, standard, min, max, List.of(), s -> true));
    }

    protected final Option<Double> decimal(String key, double standard, double min, double max, String comment) {
        return add(new Option<>(section, key, comment, Option.Type.DECIMAL, standard, min, max, List.of(), s -> true));
    }

    protected final <E extends Enum<E>> Option<E> choice(String key, E standard, String comment) {
        var names = Arrays.stream(standard.getDeclaringClass().getEnumConstants()).map(Enum::name).toList();
        return add(new Option<>(section, key, comment, Option.Type.CHOICE, standard, 0, 0, names, s -> true));
    }

    protected final Option<String> text(String key, String standard, String comment) {
        return add(new Option<>(section, key, comment, Option.Type.TEXT, standard, 0, 0, List.of(), s -> true));
    }

    protected final Option<List<String>> list(String key, List<String> standard, Predicate<String> rule, String comment) {
        return add(new Option<>(section, key, comment, Option.Type.LIST, standard, 0, 0, List.of(), rule));
    }

    public Collection<Option<?>> all() {
        return all.values();
    }

    public Option<?> find(String path) {
        return all.get(path);
    }

    public Map<String, String> snapshot() {
        var values = new LinkedHashMap<String, String>();
        all.forEach((path, option) -> values.put(path, option.raw()));
        return values;
    }

    public void apply(Map<String, String> values) {
        values.forEach((path, raw) -> {
            Option<?> option = all.get(path);
            if (option != null) {
                option.accept(raw);
            }
        });
    }

    public List<String> load(Path file) throws IOException {
        var problems = new ArrayList<String>();
        if (Files.exists(file)) {
            all.values().forEach(Option::reset);
            Toml.read(Files.readString(file, StandardCharsets.UTF_8)).forEach((path, raw) -> {
                Option<?> option = all.get(path);
                if (option != null && !option.accept(raw)) {
                    problems.add(path);
                }
            });
        }
        if (problems.isEmpty()) {
            save(file);
        }
        return problems;
    }

    public void save(Path file) throws IOException {
        String text = Toml.write(all.values());
        if (Files.exists(file) && Files.readString(file, StandardCharsets.UTF_8).equals(text)) {
            return;
        }
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path staged = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(staged, text, StandardCharsets.UTF_8);
        Files.move(staged, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
