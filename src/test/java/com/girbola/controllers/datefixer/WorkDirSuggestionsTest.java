package com.girbola.controllers.datefixer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorkDirSuggestionsTest {
    @TempDir
    Path workDir;

    @Test
    void ranksSameHourAndChecksIdenticalFilesByContentAcrossDates() throws Exception {
        Path source = Files.write(workDir.resolve("source.jpg"), new byte[]{1, 2, 3});
        Path same = Files.write(workDir.resolve("duplicate.jpg"), new byte[]{1, 2, 3});
        Files.write(workDir.resolve("different.jpg"), new byte[]{3, 2, 1});
        Files.write(workDir.resolve("hour.jpg"), new byte[]{4});
        Files.write(workDir.resolve("day.jpg"), new byte[]{5});
        long date = date(2020, 3, 2, 10);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + workDir.resolve("work.db"));
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE fileinfo (date INTEGER, size INTEGER, destination_Path TEXT, "
                    + "event TEXT, location TEXT, user TEXT)");
            insert(connection, date(2020, 3, 2, 8), 1, File.separator + "day.jpg", "Day", "Day place", "Day user");
            insert(connection, date(2020, 3, 2, 10), 1, File.separator + "hour.jpg", "Hour", "Hour place", "Hour user");
            insert(connection, date(2020, 3, 2, 10), 3, File.separator + "different.jpg", "Hour", null, "");
            insert(connection, date(2019, 3, 2, 10), 3, File.separator + "duplicate.jpg", "Old", "Old", "Old");
            insert(connection, date(2020, 3, 2, 10), 3, File.separator + "missing.jpg", "Missing", "Missing", "Missing");
        }

        WorkDirSuggestions.Result result = WorkDirSuggestions.search(workDir, "work.db",
                List.of(new WorkDirSuggestions.Selection(source, date, 3)));

        assertEquals(List.of("Hour", "Day"), result.events());
        assertEquals(List.of("Hour place", "Day place"), result.locations());
        assertEquals(List.of("Hour user", "Day user"), result.users());
        assertEquals(List.of(new WorkDirSuggestions.Duplicate(source, same)), result.duplicates());
        assertTrue(result.unreadableSources().isEmpty());
    }

    @Test
    void combinesMultipleSelectionsAndReportsMissingSources() throws Exception {
        Path source = Files.write(workDir.resolve("source.jpg"), new byte[]{1});
        Path missing = workDir.resolve("missing-source.jpg");
        Files.write(workDir.resolve("a.jpg"), new byte[]{2});
        Files.write(workDir.resolve("b.jpg"), new byte[]{3});
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + workDir.resolve("work.db"));
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE fileinfo (date INTEGER, size INTEGER, destination_Path TEXT, "
                    + "event TEXT, location TEXT, user TEXT)");
            insert(connection, date(2020, 3, 2, 10), 1, File.separator + "a.jpg", "A", "", "");
            insert(connection, date(2020, 3, 3, 10), 1, File.separator + "b.jpg", "B", "", "");
        }
        WorkDirSuggestions.Result result = WorkDirSuggestions.search(workDir, "work.db", List.of(
                new WorkDirSuggestions.Selection(source, date(2020, 3, 2, 10), 1),
                new WorkDirSuggestions.Selection(missing, date(2020, 3, 3, 10), 1)));
        assertEquals(List.of("A", "B"), result.events());
        assertEquals(List.of(missing), result.unreadableSources());
        assertTrue(result.duplicates().isEmpty());
    }

    @Test
    void absentDatabaseDoesNotGetCreated() throws Exception {
        WorkDirSuggestions.Result result = WorkDirSuggestions.search(workDir, "missing.db", List.of());
        assertTrue(result.events().isEmpty());
        assertFalse(result.databaseFound());
        assertFalse(Files.exists(workDir.resolve("missing.db")));
    }

    private static long date(int year, int month, int day, int hour) {
        return LocalDateTime.of(year, month, day, hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    private static void insert(Connection connection, long date, long size, String destination,
                               String event, String location, String user) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO fileinfo VALUES (?, ?, ?, ?, ?, ?)")) {
            statement.setLong(1, date);
            statement.setLong(2, size);
            statement.setString(3, destination);
            statement.setString(4, event);
            statement.setString(5, location);
            statement.setString(6, user);
            statement.executeUpdate();
        }
    }
}
