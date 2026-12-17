package com.girbola;

import java.util.Objects;
import javafx.beans.binding.Bindings;
import javafx.concurrent.Worker;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

final class StartupSplash {
    private final Stage stage = new Stage(StageStyle.UNDECORATED);
    private final Label status = new Label();
    private final ProgressBar progress = new ProgressBar();

    StartupSplash() {
        ImageView artwork = new ImageView(new Image(Objects.requireNonNull(
                Main.class.getResourceAsStream("/img/mdir_m2_icon.png"))));
        artwork.setFitWidth(150);
        artwork.setFitHeight(150);
        artwork.setPreserveRatio(true);

        Label title = new Label("MDir");
        title.getStyleClass().add("splash-title");
        Label description = new Label("Image & Video Organizer");
        description.getStyleClass().add("splash-description");
        Label version = new Label(Main.APP_VERSION);
        version.getStyleClass().add("splash-version");
        VBox branding = new VBox(4, title, description, version);
        branding.setAlignment(Pos.CENTER_LEFT);
        HBox heading = new HBox(24, artwork, branding);
        heading.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(branding, Priority.ALWAYS);

        status.setId("startup-status");
        status.getStyleClass().add("splash-status");
        status.setMaxWidth(Double.MAX_VALUE);
        progress.setId("startup-progress");
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        VBox root = new VBox(18, heading, status, progress);
        root.getStyleClass().add("startup-splash");
        root.setPadding(new Insets(30));

        Scene scene = new Scene(root, 520, 285);
        scene.getStylesheets().add(Objects.requireNonNull(
                Main.class.getResource("/themes/startup-splash.css")).toExternalForm());
        stage.setScene(scene);
        stage.setTitle(Main.APP_NAME);
    }

    void show() {
        stage.show();
        stage.centerOnScreen();
    }

    void bind(Worker<?> worker, String fallbackMessage) {
        status.textProperty().unbind();
        progress.progressProperty().unbind();
        status.textProperty().bind(Bindings.when(worker.messageProperty().isEmpty())
                .then(fallbackMessage).otherwise(worker.messageProperty()));
        progress.progressProperty().bind(worker.progressProperty());
    }

    void toFront() {
        stage.toFront();
    }

    void close() {
        status.textProperty().unbind();
        progress.progressProperty().unbind();
        stage.close();
    }
}
