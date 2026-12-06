package com.girbola.controllers.datefixer;

import com.girbola.Main;
import com.girbola.configuration.Configuration;
import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.fileinfo.FileInfo;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AskEventDialogControllerTest {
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
    }

    @Test
    void showsSuggestionsAndDuplicateAndAppliesSelectedUser(@TempDir Path workDir) throws Exception {
        Path source = Files.write(workDir.resolve("source.jpg"), new byte[]{1, 2, 3});
        Path duplicate = Files.write(workDir.resolve("copy.jpg"), new byte[]{1, 2, 3});
        long date = LocalDateTime.of(2020, 3, 2, 10, 0).toInstant(ZoneOffset.UTC).toEpochMilli();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + workDir.resolve("work.db"));
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE fileinfo (date INTEGER, size INTEGER, destination_Path TEXT, "
                    + "event TEXT, location TEXT, user TEXT)");
            try (PreparedStatement insert = connection.prepareStatement("INSERT INTO fileinfo VALUES (?, ?, ?, ?, ?, ?)")) {
                insert.setLong(1, date);
                insert.setInt(2, 3);
                insert.setString(3, File.separator + "copy.jpg");
                insert.setString(4, "Event");
                insert.setString(5, "Location");
                insert.setString(6, "Person");
                insert.executeUpdate();
            }
        }

        Configuration originalConfiguration = Main.conf;
        ResourceBundle originalBundle = Main.bundle;
        boolean originalChanged = Main.getChanged();
        Stage originalMainStage = Main.getMain_stage();
        CountDownLatch finished = new CountDownLatch(1);
        FileInfo file = new FileInfo();
        file.setOrgPath(source.toString());
        file.setDate(date);
        file.setSize(3);
        file.setEvent("Original event");
        file.setLocation("Original location");
        file.setUser("Original user");
        FolderInfo folder = mock(FolderInfo.class);
        Stage[] stage = new Stage[1];
        FXMLLoader[] loader = new FXMLLoader[1];
        try {
            runFx(() -> {
                Main.conf = mock(Configuration.class);
                when(Main.conf.getWorkDir()).thenReturn(workDir.toString());
                when(Main.conf.getWorkDir_db_fileName()).thenReturn("work.db");
                when(Main.conf.getProgramName()).thenReturn("MDir");
                Main.setMain_stage(new Stage());
                Main.bundle = ResourceBundle.getBundle("bundle.lang", Locale.US);
                ModelDatefix model = mock(ModelDatefix.class);
                SelectionModel selection = new SelectionModel();
                VBox node = new VBox();
                node.setUserData(file);
                selection.getSelectionList().add(node);
                when(model.getSelectionModel()).thenReturn(selection);
                when(model.getFolderInfo_full()).thenReturn(folder);
                loader[0] = new FXMLLoader(Main.class.getResource("fxml/datefixer/AskEventDialog.fxml"), Main.bundle);
                Parent root = loader[0].load();
                Label status = (Label) loader[0].getNamespace().get("workdir_status_lbl");
                status.textProperty().addListener((observable, oldValue, newValue) -> {
                    if (!newValue.equals(Main.bundle.getString("workdirLookupSearching"))) {
                        finished.countDown();
                    }
                });
                AskEventDialogController controller = loader[0].getController();
                controller.init(null, model);
                stage[0] = new Stage();
                stage[0].setScene(new Scene(root));
                stage[0].show();
                return null;
            });
            assertTrue(finished.await(20, TimeUnit.SECONDS), "workdir lookup did not finish");
            runFx(() -> {
                @SuppressWarnings("unchecked")
                ComboBox<String> event = (ComboBox<String>) loader[0].getNamespace().get("event_cmb");
                @SuppressWarnings("unchecked")
                ComboBox<String> location = (ComboBox<String>) loader[0].getNamespace().get("location_cmb");
                @SuppressWarnings("unchecked")
                ComboBox<String> user = (ComboBox<String>) loader[0].getNamespace().get("user_cmb");
                assertEquals("Event", event.getItems().getFirst());
                assertEquals("Location", location.getItems().getFirst());
                assertEquals("Person", user.getItems().getFirst());
                TextArea paths = (TextArea) loader[0].getNamespace().get("duplicate_paths");
                assertTrue(paths.isVisible());
                assertTrue(paths.getText().contains(source.toString()));
                assertTrue(paths.getText().contains(duplicate.toString()));
                user.getSelectionModel().select("Person");
                ((Button) loader[0].getNamespace().get("apply_btn")).fire();
                assertEquals("Person", file.getUser());
                assertEquals("Original event", file.getEvent());
                assertEquals("Original location", file.getLocation());
                verify(folder).setChanged(true);
                return null;
            });
        } finally {
            runFx(() -> {
                if (stage[0] != null) {
                    stage[0].close();
                }
                Main.setChanged(originalChanged);
                return null;
            });
            runFx(() -> {
                if (Main.getMain_stage() != null && Main.getMain_stage() != originalMainStage) {
                    Main.getMain_stage().close();
                }
                Main.setMain_stage(originalMainStage);
                Main.conf = originalConfiguration;
                Main.bundle = originalBundle;
                return null;
            });
        }
    }

    private static <T> T runFx(java.util.concurrent.Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }
}
