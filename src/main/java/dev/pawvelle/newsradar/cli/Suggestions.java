package dev.pawvelle.newsradar.cli;

import java.util.ArrayList;
import java.util.List;

/** 斜杠命令和来源标识的补全候选。 */
public final class Suggestions {
    private static final List<String> COMMANDS = List.of(
            "/crawl", "/list", "/search", "/show", "/sources", "/sub", "/subscriptions",
            "/stats", "/export", "/help", "/clear", "/exit", "/quit"
    );

    private Suggestions() {
    }

    public static List<String> complete(String buffer, List<String> sourceIds) {
        String text = buffer == null ? "" : buffer;
        if (!text.startsWith("/")) {
            return List.of();
        }
        String[] parts = text.split(" ", -1);
        if (parts.length <= 1) {
            return startingWith(COMMANDS, text);
        }
        String command = parts[0];
        String prefix = parts[parts.length - 1];
        if ("/sources".equals(command) && parts.length == 2) {
            return startingWith(List.of("enable", "disable", "add"), prefix);
        }
        boolean sourceArgument = ("/crawl".equals(command) && parts.length == 2)
                || ("/sources".equals(command) && parts.length == 3
                && ("enable".equals(parts[1]) || "disable".equals(parts[1])));
        if (sourceArgument) {
            return startingWith(sourceIds == null ? List.of() : sourceIds, prefix);
        }
        return List.of();
    }

    private static List<String> startingWith(List<String> values, String prefix) {
        List<String> matched = new ArrayList<>();
        String needle = prefix == null ? "" : prefix;
        for (String value : values) {
            if (value != null && value.startsWith(needle)) {
                matched.add(value);
            }
        }
        return List.copyOf(matched);
    }
}
