package dev.pawvelle.newsradar.cli;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record Arguments(
        Path config,
        Path database,
        boolean noColor,
        boolean help,
        String command,
        List<String> positionals,
        Map<String, String> flags
) {
    private static final Set<String> VALUE_FLAGS = Set.of(
            "--config", "--db", "--source", "--page", "--size", "--sort", "--limit",
            "--format", "--out", "--type", "--id", "--name", "--url", "--pagination",
            "--max-pages", "--item", "--title", "--link", "--date", "--detail",
            "--content", "--enabled"
    );

    public static Arguments parse(String[] args) {
        Path config = null;
        Path database = null;
        boolean noColor = false;
        boolean help = false;
        String command = null;
        List<String> positionals = new ArrayList<>();
        Map<String, String> flags = new LinkedHashMap<>();
        for (int index = 0; index < args.length; index++) {
            String token = args[index];
            if ("--help".equals(token) || "-h".equals(token)) {
                help = true;
                continue;
            }
            if ("--no-color".equals(token)) {
                noColor = true;
                continue;
            }
            if ("--fetch-detail".equals(token)) {
                flags.put("fetch-detail", "true");
                continue;
            }
            if ("--no-fetch-detail".equals(token)) {
                flags.put("fetch-detail", "false");
                continue;
            }
            if (VALUE_FLAGS.contains(token)) {
                if (index + 1 >= args.length || args[index + 1].startsWith("--")) {
                    throw new UsageException("选项缺少参数：" + token);
                }
                String value = args[++index];
                switch (token) {
                    case "--config" -> config = Path.of(value);
                    case "--db" -> database = Path.of(value);
                    default -> flags.put(token.substring(2), value);
                }
                continue;
            }
            if (token.startsWith("-")) {
                throw new UsageException("未知选项：" + token);
            }
            if (command == null) {
                command = token;
            } else {
                positionals.add(token);
            }
        }
        return new Arguments(config, database, noColor, help, command, List.copyOf(positionals), Map.copyOf(flags));
    }
}
