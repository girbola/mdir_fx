package common.utils;

import com.girbola.MDir_Stylesheets_Constants;
import com.girbola.Main;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javafx.collections.ObservableList;
import javafx.scene.Scene;

public final class StylesheetUtils {
    private StylesheetUtils() {}

    public static void applyStylesheets(
            Scene scene,
            String themePath,
            MDir_Stylesheets_Constants... stylesheets) {
        applyStylesheets(scene.getStylesheets(), themePath, stylesheets);
    }

    public static void applyStylesheets(
            ObservableList<String> target,
            String themePath,
            MDir_Stylesheets_Constants... stylesheets) {
        Objects.requireNonNull(target, "Stylesheet list must not be null");
        if (themePath == null) {
            throw new IllegalStateException("Theme path is not configured");
        }

        String palette = resolve(themePath, MDir_Stylesheets_Constants.PALETTE);
        List<String> updatedStylesheets = new ArrayList<>();
        updatedStylesheets.add(palette);
        for (String existing : target) {
            if (!palette.equals(existing)) {
                updatedStylesheets.add(existing);
            }
        }
        for (MDir_Stylesheets_Constants stylesheet : stylesheets) {
            if (stylesheet != MDir_Stylesheets_Constants.PALETTE) {
                String resolved = resolve(themePath, stylesheet);
                if (!updatedStylesheets.contains(resolved)) {
                    updatedStylesheets.add(resolved);
                }
            }
        }

        if (!target.equals(updatedStylesheets)) {
            target.setAll(updatedStylesheets);
        }
    }

    private static String resolve(String themePath, MDir_Stylesheets_Constants stylesheet) {
        String path = themePath + Objects.requireNonNull(stylesheet, "Stylesheet must not be null").getType();
        URL resource = Main.class.getResource(path);
        if (resource == null) {
            throw new IllegalStateException("Stylesheet not found: " + path);
        }
        return resource.toExternalForm();
    }
}
