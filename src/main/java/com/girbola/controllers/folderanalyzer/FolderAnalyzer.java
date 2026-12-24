package com.girbola.controllers.folderanalyzer;

import com.girbola.MDir_Stylesheets_Constants;
import com.girbola.Main;
import common.utils.StylesheetUtils;
import java.io.IOException;
import java.nio.file.Path;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import static com.girbola.Main.conf;

public class FolderAnalyzer {

    public static void folderAnalyzer(Stage stage, Path folderPath) {
        // Implementation of folder analysis logic goes here
        try {
            FXMLLoader loader = new FXMLLoader(Main.class.getResource("fxml/folderanalyzer/FolderAnalyzer.fxml"), Main.bundle);
            Parent parent = loader.load();

            FolderAnalyzerController controller = (FolderAnalyzerController) loader.getController();

            Scene scene = new Scene(parent, 1000, 680);
            controller.init(folderPath);

            StylesheetUtils.applyStylesheets(
                    scene,
                    conf.getThemePath(),
                    MDir_Stylesheets_Constants.PALETTE,
                    MDir_Stylesheets_Constants.MAINSTYLE);

            stage.setTitle("Folder Content Analyzer");
            stage.setMinWidth(800);
            stage.setMinHeight(540);
            stage.setScene(scene);
            stage.show();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
