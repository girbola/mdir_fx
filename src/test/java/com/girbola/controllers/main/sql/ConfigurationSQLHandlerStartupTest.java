package com.girbola.controllers.main.sql;

import com.girbola.Main;
import com.girbola.configuration.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationSQLHandlerStartupTest {
    @Test
    void createsAndLoadsConfigurationOnFirstRun(@TempDir Path directory) {
        Configuration original = Main.conf;
        try {
            Main.conf = new Configuration();
            Main.conf.setAppDataPath(directory);
            Main.conf.setWorkDir("C:\\FirstRun");
            Configuration snapshot = new Configuration();

            assertTrue(ConfigurationSQLHandler.loadConfiguration(snapshot));
            assertEquals("C:\\FirstRun", snapshot.getWorkDir());
        } finally {
            ConfigurationSQLHandler.closeConnection();
            Main.conf = original;
        }
    }

    @Test
    void loadsPersistedConfigurationIntoSeparateSnapshot(@TempDir Path directory) {
        Configuration original = Main.conf;
        try {
            Main.conf = new Configuration();
            Main.conf.setAppDataPath(directory);
            Main.conf.setWorkDir("C:\\SavedPhotos");
            Main.conf.setShowHints(false);

            assertTrue(ConfigurationSQLHandler.createConfigurationDatabase());
            ConfigurationSQLHandler.closeConnection();

            Main.conf.setWorkDir("C:\\CurrentPhotos");
            Main.conf.setShowHints(true);
            Configuration snapshot = new Configuration();

            assertTrue(ConfigurationSQLHandler.loadConfiguration(snapshot));
            assertEquals("C:\\SavedPhotos", snapshot.getWorkDir());
            assertFalse(snapshot.isShowHints());
            assertEquals("C:\\CurrentPhotos", Main.conf.getWorkDir());
            assertTrue(Main.conf.isShowHints());
        } finally {
            ConfigurationSQLHandler.closeConnection();
            Main.conf = original;
        }
    }
}
