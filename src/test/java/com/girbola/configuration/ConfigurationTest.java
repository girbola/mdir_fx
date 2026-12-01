package com.girbola.configuration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationTest {
    @Test
    void appliesPersistedSettingsWithoutReplacingBoundProperties() {
        Configuration live = new Configuration();
        Configuration loaded = new Configuration();
        var workDirProperty = live.workDirProperty();
        var vlcPathProperty = live.vlcPath_property();

        loaded.setWorkDir("C:\\Photos");
        loaded.setVlcPath("C:\\VLC");
        loaded.setShowHints(false);
        loaded.setWindowStartWidth(900);
        loaded.setId_counter(42);
        live.applyPersistedSettings(loaded);

        assertSame(workDirProperty, live.workDirProperty());
        assertSame(vlcPathProperty, live.vlcPath_property());
        assertEquals("C:\\Photos", live.getWorkDir());
        assertEquals("C:\\VLC", live.getVlcPath());
        assertFalse(live.isShowHints());
        assertEquals(900, live.getWindowStartWidth());
        assertEquals(42, live.getId_counter().get());
    }
}
