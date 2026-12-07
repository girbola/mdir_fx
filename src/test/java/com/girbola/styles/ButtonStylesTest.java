package com.girbola.styles;

import common.utils.StylesheetUtils;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.css.PseudoClass;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Objects;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static com.girbola.MDir_Stylesheets_Constants.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ButtonStylesTest {
    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
            if (!started.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("JavaFX did not start");
            }
        } catch (IllegalStateException alreadyStarted) {
            if (!"Toolkit already initialized".equals(alreadyStarted.getMessage())) {
                throw alreadyStarted;
            }
        }
    }

    @Test
    void mainSceneRetainsPaletteWhenReturningFromDateFixer() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            Logger cssLogger = Logger.getLogger("javafx.scene.CssStyleHelper");
            List<String> warnings = new ArrayList<>();
            Handler handler = new Handler() {
                @Override public void publish(LogRecord record) { warnings.add(record.getMessage()); }
                @Override public void flush() {}
                @Override public void close() {}
            };
            cssLogger.addHandler(handler);
            Platform.setImplicitExit(false);
            Stage stage = new Stage();
            try {
                TableView<String> table = new TableView<>();
                TableColumn<String, String> column = new TableColumn<>("Name");
                column.setCellValueFactory(value -> new SimpleStringProperty(value.getValue()));
                table.getColumns().add(column);
                table.getItems().add("Test");
                HBox mainRoot = new HBox(table);
                Scene mainScene = new Scene(mainRoot);
                StylesheetUtils.applyStylesheets(mainScene, "/themes/dark/", PALETTE, MAINSTYLE);
                HBox dateRoot = new HBox(new Button("Date"));
                Scene dateScene = new Scene(dateRoot);
                StylesheetUtils.applyStylesheets(dateScene, "/themes/dark/", PALETTE, DATEFIXER);

                stage.setScene(mainScene);
                stage.show();
                mainRoot.applyCss();
                mainRoot.layout();
                stage.setScene(dateScene);
                dateRoot.applyCss();
                stage.setScene(mainScene);
                StylesheetUtils.applyStylesheets(mainScene, "/themes/dark/", PALETTE, MAINSTYLE);
                mainRoot.applyCss();
                mainRoot.layout();

                assertEquals(2, mainScene.getStylesheets().size());
                assertEquals(List.of(), warnings);
            } finally {
                stage.close();
                cssLogger.removeHandler(handler);
            }
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void directActionUsesDefinedDarkPaletteColor() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            Button button = new Button("Test");
            button.getStyleClass().addAll("action-button", "direct-action");
            HBox root = new HBox(button);
            Scene scene = new Scene(root);
            scene.getStylesheets().add(Objects.requireNonNull(
                    getClass().getResource("/themes/dark/dateFixer.css")).toExternalForm());
            root.setStyle("-color-direct-action: #123456;");
            root.applyCss();
            assertEquals(Color.web("#123456"), button.getBackground().getFills().get(0).getFill());
            root.setStyle("");
            root.applyCss();
            assertEquals(Color.web("#2b3038"), button.getBackground().getFills().get(0).getFill());
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void sharedStylesApplyToMainDateFixerAndDialogs() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            for (String theme : new String[]{"dark", "light"}) {
                Color background = Color.web(theme.equals("dark") ? "#343a42" : "#ffffff");
                Color hover = Color.web(theme.equals("dark") ? "#414b57" : "#e8f2fb");
                for (String stylesheet : new String[]{"mainStyle.css", "dateFixer.css", "dialogs.css"}) {
                    Button button = new Button("Test");
                    button.getStyleClass().add("bottomButton");
                    HBox root = new HBox(button);
                    root.getStyleClass().add("bottomBar");
                    Scene scene = new Scene(root);
                    scene.getStylesheets().add(Objects.requireNonNull(
                            getClass().getResource("/themes/" + theme + "/" + stylesheet)).toExternalForm());
                    root.applyCss();
                    assertEquals(background, button.getBackground().getFills().get(0).getFill(), theme + " " + stylesheet);
                    button.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), true);
                    root.applyCss();
                    assertEquals(hover, button.getBackground().getFills().get(0).getFill(), theme + " " + stylesheet + " hover");
                    button.pseudoClassStateChanged(PseudoClass.getPseudoClass("armed"), true);
                    root.applyCss();
                    assertEquals(Color.web(theme.equals("dark") ? "#2a3038" : "#d3e2ef"),
                            button.getBackground().getFills().get(0).getFill(), theme + " " + stylesheet + " armed");
                    button.pseudoClassStateChanged(PseudoClass.getPseudoClass("armed"), false);
                    button.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), false);
                    button.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), true);
                    root.applyCss();
                    assertEquals(Color.web(theme.equals("dark") ? "#7ba5ca" : "#438ac1"),
                            button.getBorder().getStrokes().get(0).getTopStroke(), theme + " " + stylesheet + " focused");
                    button.pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), false);
                    button.getStyleClass().add("primary");
                    root.applyCss();
                    assertEquals(Color.web("#245f91"), button.getBackground().getFills().get(0).getFill(),
                            theme + " " + stylesheet + " primary");
                    button.getStyleClass().remove("primary");
                    button.getStyleClass().add("destructive");
                    root.applyCss();
                    assertEquals(Color.web("#793b40"), button.getBackground().getFills().get(0).getFill(),
                            theme + " " + stylesheet + " destructive");
                    button.setStyle("-fx-background-color: magenta;");
                    root.applyCss();
                    assertEquals(Color.MAGENTA, button.getBackground().getFills().get(0).getFill(),
                            theme + " " + stylesheet + " custom");
                    button.setDisable(true);
                    root.applyCss();
                    assertEquals(0.48, button.getOpacity(), 0.001, theme + " " + stylesheet + " disabled");
                }
            }
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void screenStylesCanOverrideDefaultAndAddCustomVariants() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            for (String theme : new String[]{"dark", "light"}) {
                Button button = new Button("Test");
                button.getStyleClass().add("bottomButton");
                HBox root = new HBox(button);
                root.getStyleClass().add("bottomBar");
                Scene scene = new Scene(root);
                scene.getStylesheets().add(Objects.requireNonNull(
                        getClass().getResource("/themes/" + theme + "/mainStyle.css")).toExternalForm());
                scene.getStylesheets().add(Objects.requireNonNull(
                        getClass().getResource("/styles/button-overrides.css")).toExternalForm());
                root.applyCss();
                assertEquals(Color.RED, button.getBackground().getFills().get(0).getFill());
                button.getStyleClass().add("custom");
                root.applyCss();
                assertEquals(Color.BLUE, button.getBackground().getFills().get(0).getFill());
            }
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void screenStylesheetsImportTheSharedDefaults() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            for (String theme : new String[]{"dark", "light"}) {
                for (String stylesheet : new String[]{"controls.css", "mainStyle.css", "dateFixer.css",
                        "dialogs.css", "vlcPlayer.css"}) {
                    Button button = new Button("Test");
                    HBox root = new HBox(button);
                    Scene scene = new Scene(root);
                    scene.getStylesheets().add(Objects.requireNonNull(
                            getClass().getResource("/themes/" + theme + "/" + stylesheet)).toExternalForm());
                    root.applyCss();
                    assertEquals(Color.web(theme.equals("dark") ? "#343a42" : "#ffffff"),
                            button.getBackground().getFills().get(0).getFill(), theme + " " + stylesheet);
                }
            }
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void darkPaletteControlsMainAndButtonColors() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            Button button = new Button("Test");
            HBox root = new HBox(button);
            Scene scene = new Scene(root);
            scene.getStylesheets().add(Objects.requireNonNull(
                    getClass().getResource("/themes/dark/mainStyle.css")).toExternalForm());
            root.setStyle("-color-workspace-background: #123456; -color-button-background: #654321;");
            root.applyCss();
            assertEquals(Color.web("#123456"), root.getBackground().getFills().get(0).getFill());
            assertEquals(Color.web("#654321"), button.getBackground().getFills().get(0).getFill());
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void darkButtonPaletteWorksOnDialogPaneStylesheets() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            Button button = new Button("Test");
            DialogPane pane = new DialogPane();
            pane.setContent(button);
            HBox root = new HBox(pane);
            new Scene(root);
            pane.getStylesheets().add(Objects.requireNonNull(
                    getClass().getResource("/themes/dark/controls.css")).toExternalForm());
            root.applyCss();
            assertEquals(Color.web("#343a42"), button.getBackground().getFills().get(0).getFill());
            pane.setStyle("-color-button-background: #654321;");
            root.applyCss();
            assertEquals(Color.web("#654321"), button.getBackground().getFills().get(0).getFill());
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void darkPaletteControlsDateFixerText() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            Label label = new Label("Test");
            HBox root = new HBox(label);
            Scene scene = new Scene(root);
            scene.getStylesheets().add(Objects.requireNonNull(
                    getClass().getResource("/themes/dark/dateFixer.css")).toExternalForm());
            root.setStyle("-color-text-main: #123456;");
            root.applyCss();
            assertEquals(Color.web("#123456"), label.getTextFill());
            return null;
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }
}
