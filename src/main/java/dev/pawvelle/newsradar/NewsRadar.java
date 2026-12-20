package dev.pawvelle.newsradar;

import dev.pawvelle.newsradar.cli.CommandLine;

/**
 * 资讯雷达入口。
 */
public final class NewsRadar {
    private NewsRadar() {
    }

    public static void main(String[] args) {
        int code = new CommandLine().execute(args, System.in, System.out, System.err);
        if (code != 0) {
            System.exit(code);
        }
    }
}
