package me.danialisntcool.factionfriction.core.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class Toml {
    static String write(Collection<Option<?>> options) {
        var out = new StringBuilder();
        String section = null;
        for (Option<?> option : options) {
            if (!option.section.equals(section)) {
                section = option.section;
                out.append(out.length() == 0 ? "" : "\n").append('[').append(section).append("]\n");
            }
            out.append("# ").append(option.comment).append('\n');
            if (option.type == Option.Type.NUMBER) {
                out.append("# ").append((long) option.min).append(" to ").append((long) option.max).append('\n');
            } else if (option.type == Option.Type.DECIMAL) {
                out.append("# ").append(option.min).append(" to ").append(option.max).append('\n');
            } else if (option.type == Option.Type.CHOICE) {
                out.append("# ").append(String.join(", ", option.choices)).append('\n');
            }
            out.append(option.key).append(" = ").append(format(option)).append('\n');
        }
        return out.toString();
    }

    private static String format(Option<?> option) {
        return switch (option.type) {
            case TOGGLE, NUMBER, DECIMAL -> option.raw();
            case CHOICE, TEXT -> quote(option.raw());
            case LIST -> "[" + String.join(", ", ((List<?>) option.get()).stream().map(entry -> quote(String.valueOf(entry))).toList()) + "]";
        };
    }

    private static String quote(String text) {
        return '"' + text.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    static Map<String, String> read(String text) {
        var values = new LinkedHashMap<String, String>();
        String section = "general";
        String pendingKey = null;
        var pending = new StringBuilder();
        for (String line : text.split("\\R")) {
            String body = stripComment(line).strip();
            if (body.isEmpty()) {
                continue;
            }
            if (pendingKey != null) {
                pending.append(' ').append(body);
                if (closed(pending)) {
                    values.put(pendingKey, value(pending.toString()));
                    pendingKey = null;
                }
                continue;
            }
            if (body.startsWith("[") && body.endsWith("]")) {
                section = body.substring(1, body.length() - 1).strip();
                continue;
            }
            int split = body.indexOf('=');
            if (split < 0) {
                continue;
            }
            String path = section + "." + body.substring(0, split).strip();
            pending.setLength(0);
            pending.append(body.substring(split + 1).strip());
            if (closed(pending)) {
                values.put(path, value(pending.toString()));
            } else {
                pendingKey = path;
            }
        }
        return values;
    }

    private static boolean closed(CharSequence body) {
        return body.length() == 0 || body.charAt(0) != '[' || body.charAt(body.length() - 1) == ']';
    }

    private static String stripComment(String line) {
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && quoted) {
                i++;
            } else if (c == '"') {
                quoted = !quoted;
            } else if (c == '#' && !quoted) {
                return line.substring(0, i);
            }
        }
        return line;
    }

    private static String value(String body) {
        if (!body.startsWith("[") && !body.startsWith("\"")) {
            return body;
        }
        var entries = new ArrayList<String>();
        var entry = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (quoted && c == '\\' && i + 1 < body.length()) {
                entry.append(body.charAt(++i));
            } else if (c == '"') {
                if (quoted) {
                    entries.add(entry.toString());
                    entry.setLength(0);
                }
                quoted = !quoted;
            } else if (quoted) {
                entry.append(c);
            }
        }
        return body.startsWith("[") ? String.join("\n", entries) : entries.isEmpty() ? "" : entries.get(0);
    }

    private Toml() {}
}
