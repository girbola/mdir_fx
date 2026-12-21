package com.girbola.controllers.operate;

import com.girbola.Main;
import com.girbola.SceneSwitcher;
import com.girbola.configuration.Configuration;
import com.girbola.controllers.main.ModelMain;
import com.girbola.controllers.main.ModelOperate;
import com.girbola.controllers.main.Tables;
import com.girbola.controllers.main.TableStatistic;
import com.girbola.controllers.main.sql.WorkDirSQL;
import com.girbola.fileinfo.FileInfo;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.application.Platform;
import javafx.animation.Timeline;
import javafx.fxml.FXMLLoader;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OperateDialogControllerTest {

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
    void closeAndCancelFollowCopyLifecycle() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            Configuration oldConfiguration = Main.conf;
            ResourceBundle oldBundle = Main.bundle;
            boolean wasCancelled = Main.getProcessCancelled();
            try {
                Main.conf = mock(Configuration.class);
                when(Main.conf.getWorkDir()).thenReturn("workdir");
                Main.bundle = ResourceBundle.getBundle("bundle.lang", Locale.US);
                FXMLLoader loader = new FXMLLoader(Main.class.getResource("fxml/operate/OperateDialog.fxml"), Main.bundle);
                loader.load();
                OperateDialogController controller = loader.getController();
                ModelOperate model = new ModelOperate();
                controller.init(model, List.of(new FileInfo()));

                Button start = (Button) loader.getNamespace().get("start_btn");
                Button dryRun = (Button) loader.getNamespace().get("dry_run_btn");
                Button closeOrCancel = (Button) loader.getNamespace().get("cancel_btn");
                assertSame(closeOrCancel, model.getCancel_btn());
                AtomicInteger closeCount = new AtomicInteger();
                AtomicInteger cancelCount = new AtomicInteger();

                controller.readyToCopy(true, closeCount::incrementAndGet);
                assertEquals(Main.bundle.getString("close"), closeOrCancel.getText());
                assertFalse(start.isDisabled());
                assertFalse(dryRun.isDisabled());
                closeOrCancel.fire();
                assertEquals(1, closeCount.get());

                controller.copying(cancelCount::incrementAndGet);
                assertEquals(Main.bundle.getString("cancel"), closeOrCancel.getText());
                assertTrue(start.isDisabled());
                assertTrue(dryRun.isDisabled());
                closeOrCancel.fire();
                assertEquals(1, cancelCount.get());
                assertTrue(closeOrCancel.isDisabled());
                closeOrCancel.fire();
                assertEquals(1, cancelCount.get());

                controller.copyFinished(closeCount::incrementAndGet);
                assertEquals(Main.bundle.getString("close"), closeOrCancel.getText());
                assertFalse(closeOrCancel.isDisabled());
                assertTrue(start.isDisabled());
                assertTrue(dryRun.isDisabled());
                closeOrCancel.fire();
                assertEquals(2, closeCount.get());

                controller.readyToCopy(false, closeCount::incrementAndGet);
                assertTrue(start.isDisabled());
                assertTrue(dryRun.isDisabled());
                assertFalse(closeOrCancel.isDisabled());
                return null;
            } finally {
                Main.conf = oldConfiguration;
                Main.bundle = oldBundle;
                Main.setProcessCancelled(wasCancelled);
            }
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void closingOperateRestoresDateFixSceneAndCloseHandler(@TempDir Path workDir) throws Exception {
        Configuration oldConfiguration = Main.conf;
        ResourceBundle oldBundle = Main.bundle;
        SceneSwitcher oldSceneManager = Main.sceneManager;
        boolean wasCancelled = Main.getProcessCancelled();
        Stage[] stage = new Stage[1];
        Scene[] dateFixScene = new Scene[1];
        Scene[] mainScene = new Scene[1];
        @SuppressWarnings("unchecked")
        EventHandler<WindowEvent>[] dateFixCloseHandler = new EventHandler[1];
        try {
            runFx(() -> {
                Main.conf = mock(Configuration.class);
                when(Main.conf.getWorkDir()).thenReturn(workDir.toString());
                when(Main.conf.getWorkDir_db_fileName()).thenReturn("work.db");
                when(Main.conf.getThemePath()).thenReturn("/themes/dark/");
                Main.bundle = ResourceBundle.getBundle("bundle.lang", Locale.US);
                Main.sceneManager = new SceneSwitcher();
                stage[0] = new Stage();
                dateFixScene[0] = new Scene(new StackPane());
                mainScene[0] = new Scene(new StackPane());
                Main.sceneManager.setWindow(stage[0]);
                Main.sceneManager.setScene_dateFixer(dateFixScene[0]);
                Main.sceneManager.setScene_main(mainScene[0]);
                stage[0].setScene(dateFixScene[0]);
                dateFixCloseHandler[0] = event -> {
                    event.consume();
                    stage[0].setScene(mainScene[0]);
                };
                stage[0].setOnCloseRequest(dateFixCloseHandler[0]);
                new OperateFiles(List.of(new FileInfo()), true, null, "datefixer");
                return null;
            });
            runFx(() -> {
                Button close = (Button) stage[0].getScene().getRoot().lookup("#cancel_btn");
                close.fire();
                assertSame(dateFixScene[0], stage[0].getScene());
                assertSame(dateFixCloseHandler[0], stage[0].getOnCloseRequest());
                stage[0].getOnCloseRequest().handle(new WindowEvent(stage[0], WindowEvent.WINDOW_CLOSE_REQUEST));
                assertSame(mainScene[0], stage[0].getScene());

                stage[0].setScene(dateFixScene[0]);
                new OperateFiles(List.of(new FileInfo()), true, null, "datefixer");
                return null;
            });
            runFx(() -> {
                Event.fireEvent(stage[0], new WindowEvent(stage[0], WindowEvent.WINDOW_CLOSE_REQUEST));
                assertSame(dateFixScene[0], stage[0].getScene());
                assertSame(dateFixCloseHandler[0], stage[0].getOnCloseRequest());
                Event.fireEvent(stage[0], new WindowEvent(stage[0], WindowEvent.WINDOW_CLOSE_REQUEST));
                assertSame(mainScene[0], stage[0].getScene());
                return null;
            });
        } finally {
            runFx(() -> {
                if (stage[0] != null) {
                    stage[0].setOnCloseRequest(null);
                    stage[0].close();
                }
                Main.sceneManager = oldSceneManager;
                Main.conf = oldConfiguration;
                Main.bundle = oldBundle;
                Main.setProcessCancelled(wasCancelled);
                return null;
            });
        }
    }

    @Test
    void successfulCopyKeepsOperateCloseAction() throws Exception {
        Configuration oldConfiguration = Main.conf;
        ResourceBundle oldBundle = Main.bundle;
        boolean wasCancelled = Main.getProcessCancelled();
        CountDownLatch backgroundUpdateFinished = new CountDownLatch(1);
        AtomicInteger closeCount = new AtomicInteger();
        AtomicInteger databaseCloseCount = new AtomicInteger();
        Button[] buttons = new Button[2];
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            connection.setAutoCommit(false);
            runFx(() -> {
                Main.conf = mock(Configuration.class);
                when(Main.conf.getWorkDir()).thenReturn("workdir");
                Main.bundle = ResourceBundle.getBundle("bundle.lang", Locale.US);
                FXMLLoader loader = new FXMLLoader(Main.class.getResource("fxml/operate/OperateDialog.fxml"), Main.bundle);
                loader.load();
                OperateDialogController controller = loader.getController();
                ModelOperate model = new ModelOperate();
                controller.init(model, List.of(new FileInfo()));
                buttons[0] = model.getStart_btn();
                buttons[1] = model.getCancel_btn();
                controller.copying(() -> {});
                controller.copyFinished(closeCount::incrementAndGet);

                Tables tables = mock(Tables.class);
                when(tables.getSortIt_table()).thenReturn(new TableView<>());
                when(tables.getSorted_table()).thenReturn(new TableView<>());
                when(tables.getAsItIs_table()).thenReturn(new TableView<>());
                when(tables.getTableStatisticByType(org.mockito.ArgumentMatchers.nullable(String.class)))
                        .thenReturn(mock(TableStatistic.class));
                ModelMain mainModel = mock(ModelMain.class);
                when(mainModel.tables()).thenReturn(tables);
                WorkDirSQL database = mock(WorkDirSQL.class);
                when(database.getConnection()).thenReturn(connection);
                doAnswer(invocation -> {
                    if (databaseCloseCount.incrementAndGet() == 2) {
                        backgroundUpdateFinished.countDown();
                    }
                    return null;
                }).when(database).closeConnection();
                new Copy(new ArrayList<>(), model, mainModel, "datefixer", true, database).succeeded();
                return null;
            });
            assertTrue(backgroundUpdateFinished.await(20, TimeUnit.SECONDS));
            runFx(() -> {
                assertTrue(buttons[0].isDisabled());
                assertFalse(buttons[1].isDisabled());
                assertEquals(Main.bundle.getString("close"), buttons[1].getText());
                buttons[1].fire();
                assertEquals(1, closeCount.get());
                return null;
            });
        } finally {
            runFx(() -> {
                Main.conf = oldConfiguration;
                Main.bundle = oldBundle;
                Main.setProcessCancelled(wasCancelled);
                return null;
            });
        }
    }

    private static <T> T runFx(java.util.concurrent.Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }

    @Test
    @SuppressWarnings("unchecked")
    void previewShowsSortableColumnsAndFiltersByStatus() throws Exception {
        runFx(() -> {
            CopyDryRun.PreviewEntry duplicate = new CopyDryRun.PreviewEntry(
                    "z-source", "z-destination", CopyDryRun.Status.DUPLICATE, "Already exists");
            CopyDryRun.PreviewEntry copy = new CopyDryRun.PreviewEntry(
                    "a-source", "a-destination", CopyDryRun.Status.COPY, "Ready to copy");
            CopyDryRun.PreviewEntry invalid = new CopyDryRun.PreviewEntry(
                    null, "", CopyDryRun.Status.INVALID, "Missing source");
            VBox content = OperateDialogController.createPreviewContent(List.of(duplicate, copy, invalid));
            Label summary = (Label) content.getChildren().get(0);
            HBox filterRow = (HBox) content.getChildren().get(1);
            ComboBox<String> filter = (ComboBox<String>) filterRow.getChildren().get(1);
            TableView<CopyDryRun.PreviewEntry> table =
                    (TableView<CopyDryRun.PreviewEntry>) content.getChildren().get(2);

            assertTrue(summary.getText().contains("Files: 3 | Copies: 1 | Renames: 0 | Duplicates: 1 | Issues: 1"));
            assertEquals(List.of("Status", "Source", "Destination", "Details"),
                    table.getColumns().stream().map(TableColumn::getText).toList());
            assertEquals(3, table.getItems().size());
            assertEquals("z-source", table.getColumns().get(1).getCellObservableValue(0).getValue());
            assertEquals("z-destination", table.getColumns().get(2).getCellObservableValue(0).getValue());

            filter.setValue("DUPLICATE");
            assertEquals(List.of(duplicate), table.getItems());
            filter.setValue("All");
            TableColumn<CopyDryRun.PreviewEntry, ?> sourceColumn = table.getColumns().get(1);
            sourceColumn.setSortType(TableColumn.SortType.ASCENDING);
            table.getSortOrder().add(sourceColumn);
            table.sort();
            assertEquals(List.of(invalid, copy, duplicate), table.getItems());
            return null;
        });
    }

    @Test
    void emptyPreviewShowsZeroCounts() throws Exception {
        runFx(() -> {
            VBox content = OperateDialogController.createPreviewContent(List.of());
            Label summary = (Label) content.getChildren().get(0);
            TableView<?> table = (TableView<?>) content.getChildren().get(2);
            assertTrue(summary.getText().contains("Files: 0"));
            assertTrue(table.getItems().isEmpty());
            assertEquals("No files to display.", ((Label) table.getPlaceholder()).getText());
            return null;
        });
    }

    @Test
    void cancellationDuringDuplicateScanStopsBeforeProcessingNextFile(@TempDir Path workDir) throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            Configuration oldConfiguration = Main.conf;
            boolean wasCancelled = Main.getProcessCancelled();
            try {
                Main.conf = mock(Configuration.class);
                when(Main.conf.getWorkDir()).thenReturn(workDir.toString());
                Main.setProcessCancelled(false);

                ModelOperate model = mock(ModelOperate.class);
                when(model.getTimeline()).thenReturn(mock(Timeline.class));
                WorkDirSQL database = mock(WorkDirSQL.class);
                FileInfo first = mock(FileInfo.class);
                FileInfo second = mock(FileInfo.class);
                when(database.findDuplicateByExactDate(first)).thenAnswer(invocation -> {
                    Main.setProcessCancelled(true);
                    return List.of();
                });
                Copy copy = new Copy(new ArrayList<>(List.of(first, second)), model, null, "", false, database) {
                    @Override
                    protected void cancelled() {
                    }
                };

                copy.call();

                assertTrue(copy.isCancelled());
                verify(database).findDuplicateByExactDate(first);
                verify(database, never()).findDuplicateByExactDate(second);
                verify(database, never()).insertFileInfo(first);
                return null;
            } finally {
                Main.conf = oldConfiguration;
                Main.setProcessCancelled(wasCancelled);
            }
        });
        Platform.runLater(task);
        task.get(20, TimeUnit.SECONDS);
    }
}
