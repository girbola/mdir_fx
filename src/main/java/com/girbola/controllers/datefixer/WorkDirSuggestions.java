package com.girbola.controllers.datefixer;

import com.girbola.fileinfo.FileInfo;
import org.sqlite.SQLiteConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class WorkDirSuggestions {
    record Selection(Path source, long date, long size) {
        static Selection from(FileInfo file) {
            return new Selection(Path.of(file.getOrgPath()), file.getDate(), file.getSize());
        }
    }

    record Duplicate(Path source, Path destination) {}

    record Result(List<String> events, List<String> locations, List<String> users,
                  List<Duplicate> duplicates, List<Path> unreadableSources, boolean databaseFound) {}

    private record Metadata(String event, String location, String user) {}

    static Result search(Path workDir, String databaseName, List<Selection> selections)
            throws SQLException, IOException {
        if (!Files.isDirectory(workDir)) {
            throw new IOException("Work directory is not available: " + workDir);
        }
        Path database = workDir.resolve(databaseName);
        if (Files.notExists(database)) {
            return new Result(List.of(), List.of(), List.of(), List.of(), List.of(), false);
        }

        Set<Metadata> sameHour = new LinkedHashSet<>();
        Set<Metadata> sameDay = new LinkedHashSet<>();
        Set<Duplicate> duplicates = new LinkedHashSet<>();
        Set<Path> unreadableSources = new LinkedHashSet<>();
        SQLiteConfig config = new SQLiteConfig();
        config.setReadOnly(true);
        String sql = "SELECT date, size, destination_Path, event, location, user FROM fileinfo "
                + "WHERE (date >= ? AND date < ?) OR size = ? ORDER BY date, destination_Path";
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database, config.toProperties());
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (Selection selection : selections) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new IOException("Work directory lookup interrupted");
                }
                boolean readable = Files.isRegularFile(selection.source()) && Files.isReadable(selection.source());
                if (!readable) {
                    unreadableSources.add(selection.source());
                }
                long size = readable ? Files.size(selection.source()) : selection.size();
                LocalDateTime selectedDate = LocalDateTime.ofInstant(Instant.ofEpochMilli(selection.date()), ZoneOffset.UTC);
                LocalDate day = selectedDate.toLocalDate();
                long start = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
                long end = day.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
                statement.setLong(1, start);
                statement.setLong(2, end);
                statement.setLong(3, size);
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        Path destination = destination(workDir, rows.getString("destination_Path"));
                        if (destination == null || !Files.isRegularFile(destination)) {
                            continue;
                        }
                        long date = rows.getLong("date");
                        if (selection.date() != 0 && date >= start && date < end) {
                            Metadata metadata = new Metadata(rows.getString("event"),
                                    rows.getString("location"), rows.getString("user"));
                            LocalDateTime candidate = LocalDateTime.ofInstant(Instant.ofEpochMilli(date), ZoneOffset.UTC);
                            (candidate.getHour() == selectedDate.getHour() ? sameHour : sameDay).add(metadata);
                        }
                        if (readable && rows.getLong("size") == size && Files.size(destination) == size
                                && Files.mismatch(selection.source(), destination) == -1) {
                            duplicates.add(new Duplicate(selection.source(), destination));
                        }
                    }
                }
            }
        }
        sameHour.addAll(sameDay);
        Set<String> events = new LinkedHashSet<>();
        Set<String> locations = new LinkedHashSet<>();
        Set<String> users = new LinkedHashSet<>();
        for (Metadata metadata : sameHour) {
            addValue(events, metadata.event());
            addValue(locations, metadata.location());
            addValue(users, metadata.user());
        }
        return new Result(new ArrayList<>(events), new ArrayList<>(locations), new ArrayList<>(users),
                new ArrayList<>(duplicates), new ArrayList<>(unreadableSources), true);
    }

    private static void addValue(Set<String> values, String value) {
        if (value != null && !value.isBlank()) {
            values.add(value);
        }
    }

    private static Path destination(Path workDir, String stored) {
        if (stored == null || stored.isBlank()) {
            return null;
        }
        Path root = workDir.toAbsolutePath().normalize();
        Path path = Path.of(stored);
        if (path.isAbsolute() && path.normalize().startsWith(root)) {
            path = path.normalize();
            return path;
        }
        if (path.getRoot() != null && path.getRoot().toString().contains(":")) {
            return null;
        }
        // Destination paths are stored relative to the workdir, often with a leading separator.
        String relative = stored.replaceFirst("^[\\\\/]+", "");
        path = root.resolve(relative).normalize();
        return path.startsWith(root) ? path : null;
    }
}
