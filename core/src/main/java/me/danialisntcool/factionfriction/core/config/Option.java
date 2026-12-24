package me.danialisntcool.factionfriction.core.config;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class Option<T> {
    public enum Type { TOGGLE, NUMBER, DECIMAL, CHOICE, TEXT, LIST }

    private static final int TEXT_LIMIT = 512;
    private static final int LIST_LIMIT = 256;

    public final String section;
    public final String key;
    public final String comment;
    public final Type type;
    public final T standard;
    public final double min;
    public final double max;
    public final List<String> choices;
    private final Predicate<String> entryRule;
    private volatile T value;

    Option(String section, String key, String comment, Type type, T standard, double min, double max,
           List<String> choices, Predicate<String> entryRule) {
        this.section = section;
        this.key = key;
        this.comment = comment;
        this.type = type;
        this.standard = standard;
        this.min = min;
        this.max = max;
        this.choices = choices;
        this.entryRule = entryRule;
        this.value = standard;
    }

    public String path() {
        return section + "." + key;
    }

    public T get() {
        return value;
    }

    public void reset() {
        value = standard;
    }

    public String raw() {
        return value instanceof List<?> list ? String.join("\n", list.stream().map(String::valueOf).toList())
            : value instanceof Enum<?> choice ? choice.name() : String.valueOf(value);
    }

    @SuppressWarnings("unchecked")
    public boolean accept(String raw) {
        Object parsed = parse(raw);
        if (parsed == null) {
            return false;
        }
        value = (T) parsed;
        return true;
    }

    private Object parse(String raw) {
        try {
            switch (type) {
                case TOGGLE:
                    return raw.equals("true") ? Boolean.TRUE : raw.equals("false") ? Boolean.FALSE : null;
                case NUMBER: {
                    long number = Long.parseLong(raw.strip());
                    return number < min || number > max ? null : (Object) (int) number;
                }
                case DECIMAL: {
                    double number = Double.parseDouble(raw.strip());
                    return !(number >= min && number <= max) ? null : (Object) number;
                }
                case CHOICE: {
                    String wanted = raw.strip().toUpperCase(Locale.ROOT);
                    for (Object constant : standard.getClass().isEnum() ? standard.getClass().getEnumConstants()
                        : ((Enum<?>) standard).getDeclaringClass().getEnumConstants()) {
                        if (((Enum<?>) constant).name().equals(wanted)) {
                            return constant;
                        }
                    }
                    return null;
                }
                case TEXT:
                    return raw.length() > TEXT_LIMIT || raw.indexOf('\n') >= 0 || !entryRule.test(raw) ? null : raw;
                default: {
                    if (raw.isBlank()) {
                        return List.of();
                    }
                    var entries = Pattern.compile("\n").splitAsStream(raw).map(String::strip).filter(s -> !s.isEmpty()).toList();
                    return entries.size() > LIST_LIMIT || !entries.stream().allMatch(entryRule) ? null : entries;
                }
            }
        } catch (NumberFormatException invalid) {
            return null;
        }
    }
}
