package com.girbola;

import java.util.Objects;

public final class ThemeStyles {
    private ThemeStyles() {
    }

    public static String controls() {
        String path = Main.conf.getThemePath() + "controls.css";
        return Objects.requireNonNull(Main.class.getResource(path), "Missing controls stylesheet: " + path)
                .toExternalForm();
    }
}
