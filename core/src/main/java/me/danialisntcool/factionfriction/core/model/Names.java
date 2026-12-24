package me.danialisntcool.factionfriction.core.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Names {
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} '&._-]*");
    private static final Pattern TAG = Pattern.compile("[\\p{L}\\p{N}]+");

    public static String tidy(String raw) {
        return raw == null ? "" : raw.strip().replaceAll("\\s+", " ");
    }

    public static boolean validName(String name, int min, int max) {
        int length = name.codePointCount(0, name.length());
        return length >= min && length <= max && NAME.matcher(name).matches();
    }

    public static boolean validTag(String tag, int max) {
        int length = tag.codePointCount(0, tag.length());
        return length >= 1 && length <= max && TAG.matcher(tag).matches();
    }

    public static String acronym(String name, int max) {
        String[] words = tidy(name).split("[^\\p{L}\\p{N}]+");
        if (Arrays.stream(words).filter(Names::leads).count() >= 2) {
            words = Arrays.stream(words).filter(Names::leads).toArray(String[]::new);
        }
        var initials = new StringBuilder();
        int count = 0;
        String longest = "";
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            count++;
            initials.appendCodePoint(word.codePointAt(0));
            if (word.length() > longest.length()) {
                longest = word;
            }
        }
        String source = count >= 2 ? initials.toString() : longest;
        int limit = count >= 2 ? max : Math.min(3, max);
        int end = source.offsetByCodePoints(0, Math.min(limit, source.codePointCount(0, source.length())));
        return source.substring(0, end).toUpperCase(Locale.ROOT);
    }

    private static boolean leads(String word) {
        return !word.isEmpty() && !Character.isLowerCase(word.codePointAt(0));
    }

    public static String clip(String text, int limit) {
        return text.length() <= limit ? text : text.substring(0, limit);
    }

    private Names() {}
}
