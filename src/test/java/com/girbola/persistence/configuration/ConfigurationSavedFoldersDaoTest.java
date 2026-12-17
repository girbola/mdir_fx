package com.girbola.persistence.configuration;

import com.girbola.controllers.main.SQLTableEnums;
import com.girbola.controllers.main.tables.model.FolderInfo;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigurationSavedFoldersDaoTest {

    @Test
    void upgradesExistingSavedFoldersTableWithDriveIdentityColumns() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE %s (
                        path TEXT PRIMARY KEY,
                        justFolderName TEXT,
                        tableType TEXT NOT NULL,
                        connected BOOLEAN
                    )
                    """.formatted(SQLTableEnums.SAVED_FOLDERS.getType()));

            assertTrue(ConfigurationSavedFoldersDao.createSavedFoldersIntoConfigurationDatabase(connection));

            Set<String> columns = new HashSet<>();
            try (ResultSet resultSet = statement.executeQuery(
                    "PRAGMA table_info(" + SQLTableEnums.SAVED_FOLDERS.getType() + ")")) {
                while (resultSet.next()) {
                    columns.add(resultSet.getString("name"));
                }
            }

            assertTrue(columns.containsAll(Set.of(
                    "driveIdentifier", "driveSerial", "driveSize", "partitionUuid", "partitionIdentification")));
        }
    }

    @Test
    void deletesOnlyTheExactPathWithinTheCallersTransaction() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement statement = connection.createStatement()) {
            assertTrue(ConfigurationSavedFoldersDao.createSavedFoldersIntoConfigurationDatabase(connection));
            statement.execute("INSERT INTO saved_folders (path, tableType) VALUES ('folder''s path', 'sortit'), ('other', 'sortit')");
            connection.setAutoCommit(false);
            assertEquals(1, ConfigurationSavedFoldersDao.deleteSavedFolder(connection, "folder's path"));
            assertEquals(0, ConfigurationSavedFoldersDao.deleteSavedFolder(connection, "missing"));
            try (ResultSet rows = statement.executeQuery("SELECT path FROM saved_folders")) {
                assertTrue(rows.next());
                assertEquals("other", rows.getString(1));
                assertFalse(rows.next());
            }
            connection.rollback();
            try (ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM saved_folders")) {
                assertTrue(rows.next());
                assertEquals(2, rows.getInt(1));
            }
        }
    }

    @Test
    void rejectsInvalidArgumentsAndReportsSqlFailures() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            assertThrows(IllegalArgumentException.class,
                    () -> ConfigurationSavedFoldersDao.deleteSavedFolder(null, "folder"));
            assertThrows(IllegalArgumentException.class,
                    () -> ConfigurationSavedFoldersDao.deleteSavedFolder(connection, " "));
            assertThrows(java.sql.SQLException.class,
                    () -> ConfigurationSavedFoldersDao.deleteSavedFolder(connection, "folder"));
        }
    }

    @Test
    void rollsBackAllDeletesOnFailure() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement statement = connection.createStatement()) {
            assertTrue(ConfigurationSavedFoldersDao.createSavedFoldersIntoConfigurationDatabase(connection));
            statement.execute("INSERT INTO saved_folders (path, tableType) VALUES ('first', 'sortit'), ('blocked', 'sortit')");
            statement.execute("CREATE TRIGGER prevent_delete BEFORE DELETE ON saved_folders "
                    + "WHEN OLD.path = 'blocked' BEGIN SELECT RAISE(ABORT, 'blocked'); END");
            assertThrows(java.sql.SQLException.class,
                    () -> ConfigurationSavedFoldersDao.deleteSavedFoldersInTransaction(connection,
                            List.of(new FolderInfo(Path.of("first")), new FolderInfo(Path.of("blocked")))));
            try (ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM saved_folders")) {
                assertTrue(rows.next());
                assertEquals(2, rows.getInt(1));
            }
        }
    }

}
