package dev.pawvelle.newsradar.cli;

import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Scanner;

public final class LineReader implements LineSource {
    private final Scanner scanner;

    public LineReader(Scanner scanner) {
        this.scanner = scanner;
    }

    public Optional<String> readLine() {
        try {
            if (!scanner.hasNextLine()) {
                return Optional.empty();
            }
            return Optional.of(scanner.nextLine());
        } catch (NoSuchElementException | IllegalStateException ex) {
            return Optional.empty();
        }
    }
}
