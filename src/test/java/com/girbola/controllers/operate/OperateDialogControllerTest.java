package com.girbola.controllers.operate;

import com.girbola.Main;
import com.girbola.configuration.Configuration;
import com.girbola.controllers.main.ModelOperate;
import com.girbola.controllers.main.sql.WorkDirSQL;
import com.girbola.fileinfo.FileInfo;
import java.nio.file.Path;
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
import javafx.scene.control.Button;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
