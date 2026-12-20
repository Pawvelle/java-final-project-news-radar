package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.service.Radar;
import org.jline.reader.Candidate;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.jline.utils.AttributedString;
import org.jline.utils.Status;

import java.util.List;
import java.util.Optional;

/**
 * 真实终端上的行编辑：方向键历史、Tab 补全。打不开终端时返回空，调用方改用逐行读取。
 */
public final class EditingLineReader implements LineSource, AutoCloseable {
    private final Terminal terminal;
    private final LineReader reader;
    private final Status status;

    private EditingLineReader(Terminal terminal, LineReader reader, Status status) {
        this.terminal = terminal;
        this.reader = reader;
        this.status = status;
    }

    public static EditingLineReader tryOpen(Radar radar) {
        Terminal terminal = null;
        try {
            terminal = TerminalBuilder.builder()
                    .system(true)
                    .dumb(false)
                    .jna(false)
                    .jansi(false)
                    .build();
            if (terminal.getType() == null || "dumb".equalsIgnoreCase(terminal.getType())) {
                terminal.close();
                return null;
            }
            LineReader reader = LineReaderBuilder.builder()
                    .terminal(terminal)
                    .appName("news-radar")
                    .completer((lineReader, line, candidates) -> {
                        List<String> ids = radar.sources().stream().map(SourceDefinition::id).toList();
                        for (String item : Suggestions.complete(line.line(), ids)) {
                            candidates.add(new Candidate(item));
                        }
                    })
                    .build();
            reader.option(LineReader.Option.DISABLE_EVENT_EXPANSION, true);
            return new EditingLineReader(terminal, reader, Status.getStatus(terminal));
        } catch (Exception ex) {
            if (terminal != null) {
                try {
                    terminal.close();
                } catch (Exception ignored) {
                    // 终端已经不可用，退回逐行读取。
                }
            }
            return null;
        }
    }

    @Override
    public boolean editing() {
        return true;
    }

    @Override
    public Optional<String> readLine() {
        return readLine("", "");
    }

    @Override
    public Optional<String> readLine(String prompt, String statusText) {
        try {
            if (status != null && statusText != null && !statusText.isBlank()) {
                status.update(List.of(AttributedString.fromAnsi(statusText)));
            }
            String line = reader.readLine(prompt == null ? "" : prompt);
            return Optional.ofNullable(line);
        } catch (UserInterruptException ex) {
            return Optional.of("");
        } catch (EndOfFileException ex) {
            return Optional.empty();
        } finally {
            if (status != null) {
                status.update(List.of());
            }
        }
    }

    @Override
    public void close() {
        try {
            terminal.close();
        } catch (Exception ignored) {
            // 关闭失败不影响已经读完的命令。
        }
    }
}
