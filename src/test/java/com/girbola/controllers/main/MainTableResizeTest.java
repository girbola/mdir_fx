package com.girbola.controllers.main;

import com.girbola.Main;
import com.girbola.configuration.Configuration;
import com.girbola.controllers.main.sql.ConfigurationSQLHandler;
import com.girbola.sql.SQL_Utils;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ResourceBundle;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class MainTableResizeTest {
    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
            assertTrue(started.await(10, TimeUnit.SECONDS));
        } catch (IllegalStateException alreadyStarted) {
            if (!"Toolkit already initialized".equals(alreadyStarted.getMessage())) {
                throw alreadyStarted;
            }
        }
        Platform.setImplicitExit(false);
    }

    @Test
    void tablesShrinkGrowAndKeepCollapsedControlsManaged(@TempDir Path tempDir) throws Exception {
        Fixture fixture = onFx(() -> {
            Configuration oldConfiguration = Main.conf;
            ResourceBundle oldBundle = Main.bundle;
            Stage oldStage = Main.getMain_stage();
            Main.conf = new Configuration();
            Main.conf.setAppDataPath(tempDir);
            Main.bundle = ResourceBundle.getBundle("bundle.lang", Locale.of("en", "EN"));
            FXMLLoader loader = new FXMLLoader(Main.class.getResource("fxml/main/Main.fxml"), Main.bundle);
            Parent root = loader.load();
            MainController controller = loader.getController();
            ModelMain model = new ModelMain();
            controller.initialize(model);
            Scene scene = new Scene(root, 1800, 800);
            scene.getStylesheets().add(Main.class.getResource("/themes/dark/palette.css").toExternalForm());
            scene.getStylesheets().add(Main.class.getResource("/themes/dark/mainStyle.css").toExternalForm());
            Stage stage = new Stage();
            Main.setMain_stage(stage);
            stage.setScene(scene);
            stage.show();
            HBox tables = (HBox) loader.getNamespace().get("tables_hbox");
            AnchorPane first = (AnchorPane) loader.getNamespace().get("sortit_table_parent");
            AnchorPane second = (AnchorPane) loader.getNamespace().get("sorted_table_parent");
            return new Fixture(root, stage, controller, tables, first, second, oldConfiguration, oldBundle, oldStage);
        });
        try {
            onFx(() -> {
                fixture.stage.setWidth(1700);
                layout(fixture);
                return null;
            });
            double largeWidth = onFx(() -> fixture.controller.sortitController.getTable().getWidth());

            onFx(() -> {
                fixture.stage.setWidth(1050);
                layout(fixture);
                return null;
            });
            onFx(() -> {
                double smallWidth = fixture.controller.sortitController.getTable().getWidth();
                assertTrue(smallWidth < largeWidth - 100, "table should shrink with the window");
                assertEquals(fixture.first.getWidth(), fixture.second.getWidth(), 2);
                assertTrue(fixture.first.getBoundsInParent().getMaxX()
                        <= fixture.tables.getWidth() + 1);
                FlowPane toolbar = (FlowPane) fixture.first.lookup("#topMenuButtonFlowPane");
                assertTrue(toolbar.getWidth() < 420, "toolbar should fit the narrow table");
                assertTrue(toolbar.getHeight() > 30, "toolbar controls should wrap instead of being clipped");
                return null;
            });

            onFx(() -> {
                fixture.controller.sortitController.hide_btn.fire();
                return null;
            });
            onFx(() -> {
                layout(fixture);
                assertFalse(fixture.controller.sortitController.getTable().isManaged());
                assertTrue(fixture.controller.sortitController.hide_btn.isManaged());
                assertEquals(34, fixture.first.getWidth(), 1);
                return null;
            });
            onFx(() -> {
                fixture.controller.sortitController.hide_btn.fire();
                return null;
            });
            onFx(() -> {
                layout(fixture);
                FlowPane toolbar = (FlowPane) fixture.first.lookup("#topMenuButtonFlowPane");
                assertTrue(toolbar.getWidth() < 420);
                assertTrue(toolbar.getHeight() > 30, "restored toolbar should still wrap");
                return null;
            });
            onFx(() -> {
                fixture.stage.setWidth(1600);
                layout(fixture);
                return null;
            });
            waitForWidth(fixture, 400);
            onFx(() -> {
                layout(fixture);
                assertTrue(fixture.controller.sortitController.getTable().isManaged());
                assertTrue(fixture.controller.sortitController.getTable().getWidth() > 400,
                        "restored table should grow with the window");
                assertEquals(fixture.first.getWidth(), fixture.second.getWidth(), 2);
                return null;
            });
        } finally {
            onFx(() -> {
                fixture.stage.close();
                SQL_Utils.closeConnection(ConfigurationSQLHandler.getConnection());
                Main.conf = fixture.oldConfiguration;
                Main.bundle = fixture.oldBundle;
                Main.setMain_stage(fixture.oldStage);
                return null;
            });
        }
    }

    private static void waitForWidth(Fixture fixture, double minimum) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            if (onFx(() -> {
                layout(fixture);
                return fixture.controller.sortitController.getTable().getWidth() > minimum;
            })) {
                return;
            }
            Thread.sleep(25);
        }
    }

    private static void layout(Fixture fixture) {
        fixture.root.applyCss();
        fixture.root.layout();
    }

    private static <T> T onFx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }

    private record Fixture(Parent root, Stage stage, MainController controller, HBox tables,
                           AnchorPane first, AnchorPane second, Configuration oldConfiguration,
                           ResourceBundle oldBundle, Stage oldStage) {}
}
