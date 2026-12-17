package com.girbola;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StartupSplashTest {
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
    void showsWorkerStatusAndProgressAcrossStartupStages() throws Exception {
        onFx(() -> {
            StartupSplash splash = new StartupSplash();
            StubTask first = new StubTask();
            StubTask second = new StubTask();
            try {
                splash.bind(first, "Preparing");
                splash.show();
                Stage stage = (Stage) Window.getWindows().stream()
                        .filter(window -> window.getScene() != null
                                && window.getScene().lookup("#startup-status") != null)
                        .findFirst().orElseThrow();
                Label status = (Label) stage.getScene().lookup("#startup-status");
                ProgressBar progress = (ProgressBar) stage.getScene().lookup("#startup-progress");
                assertTrue(stage.isShowing());
                assertEquals("Preparing", status.getText());
                assertEquals(ProgressBar.INDETERMINATE_PROGRESS, progress.getProgress());
                first.report("Loading", 1, 4);
                assertEquals("Loading", status.getText());
                assertEquals(0.25, progress.getProgress());

                splash.bind(second, "Restoring");
                assertEquals("Restoring", status.getText());
                assertEquals(ProgressBar.INDETERMINATE_PROGRESS, progress.getProgress());
                first.report("Old task", 4, 4);
                assertEquals("Restoring", status.getText());
                second.report("Folders", 3, 4);
                assertEquals("Folders", status.getText());
                assertEquals(0.75, progress.getProgress());
                splash.close();
                assertFalse(stage.isShowing());
            } finally {
                splash.close();
            }
            return null;
        });
    }

    private static <T> T onFx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(10, TimeUnit.SECONDS);
    }

    private static final class StubTask extends Task<Void> {
        @Override
        protected Void call() {
            return null;
        }

        void report(String message, long done, long total) {
            updateMessage(message);
            updateProgress(done, total);
        }
    }
}
