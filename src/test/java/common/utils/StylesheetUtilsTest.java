package common.utils;

import com.girbola.MDir_Stylesheets_Constants;
import com.girbola.Main;
import java.util.List;
import java.util.Objects;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.Group;
import javafx.scene.Scene;
import org.junit.jupiter.api.Test;

import static com.girbola.MDir_Stylesheets_Constants.*;
import static org.junit.jupiter.api.Assertions.*;

class StylesheetUtilsTest {
    @Test
    void reapplyingDoesNotRemovePaletteOrDuplicateStylesheets() {
        String path = "/themes/dark/";
        ObservableList<String> stylesheets = FXCollections.observableArrayList();
        StylesheetUtils.applyStylesheets(stylesheets, path, PALETTE, MAINSTYLE);
        String palette = resource(path, PALETTE);
        stylesheets.addListener((ListChangeListener<String>) change ->
                assertEquals(palette, stylesheets.getFirst()));

        StylesheetUtils.applyStylesheets(stylesheets, path, PALETTE, MAINSTYLE);
        assertEquals(List.of(palette, resource(path, MAINSTYLE)), stylesheets);
    }

    @Test
    void sceneAndListUsePaletteFirstInBothThemes() {
        for (String theme : List.of("dark", "light")) {
            String path = "/themes/" + theme + "/";
            Scene scene = new Scene(new Group());
            StylesheetUtils.applyStylesheets(scene, path, MAINSTYLE, PALETTE, DIALOGS);
            assertEquals(List.of(resource(path, PALETTE), resource(path, MAINSTYLE), resource(path, DIALOGS)),
                    scene.getStylesheets());

            ObservableList<String> stylesheets = FXCollections.observableArrayList("existing");
            StylesheetUtils.applyStylesheets(stylesheets, path, CONTROLS);
            assertEquals(List.of(resource(path, PALETTE), "existing", resource(path, CONTROLS)), stylesheets);
        }
    }

    @Test
    void existingPaletteIsMovedToFrontWithoutDuplicates() {
        String path = "/themes/dark/";
        String palette = resource(path, PALETTE);
        ObservableList<String> stylesheets = FXCollections.observableArrayList("existing", palette, palette);
        StylesheetUtils.applyStylesheets(stylesheets, path, PALETTE, MAINSTYLE);
        assertEquals(List.of(palette, "existing", resource(path, MAINSTYLE)), stylesheets);
    }

    @Test
    void missingResourceDoesNotModifyExistingStylesheets() {
        ObservableList<String> stylesheets = FXCollections.observableArrayList("existing");
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> StylesheetUtils.applyStylesheets(stylesheets, "/stylesheet-test/", PALETTE, MAINSTYLE));
        assertTrue(error.getMessage().contains("/stylesheet-test/mainStyle.css"));
        assertEquals(List.of("existing"), stylesheets);
        assertThrows(IllegalStateException.class,
                () -> StylesheetUtils.applyStylesheets(stylesheets, null, MAINSTYLE));
        assertEquals(List.of("existing"), stylesheets);
    }

    private String resource(String themePath, MDir_Stylesheets_Constants stylesheet) {
        return Objects.requireNonNull(Main.class.getResource(themePath + stylesheet.getType())).toExternalForm();
    }
}
