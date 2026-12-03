package com.girbola.controllers.imageViewer;

import com.girbola.Main;
import com.girbola.fileinfo.FileInfo;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ImageViewerControllerTest {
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
    void loadsHeicAndNavigatesAroundBothEnds(@TempDir Path directory) throws Exception {
        Path png = directory.resolve("landscape.jpg");
        ImageIO.write(new BufferedImage(600, 300, BufferedImage.TYPE_INT_RGB), "jpg", png.toFile());
        FileInfo heic = image(Path.of("src", "test", "resources", "test-material", "IMG_5436.HEIC"));
        FileInfo regular = image(png);
        Fixture fixture = onFx(() -> new Fixture(List.of(heic, regular), heic));
        try {
            awaitImage(fixture, 1000);
            onFx(() -> {
                fixture.next.fire();
                return null;
            });
            awaitImage(fixture, 600);
            onFx(() -> {
                assertTrue(fixture.stage.getWidth() > fixture.stage.getHeight());
                fixture.next.fire();
                return null;
            });
            awaitImage(fixture, 1000);
            onFx(() -> {
                fixture.previous.fire();
                return null;
            });
            awaitImage(fixture, 600);
        } finally {
            onFx(() -> {
                fixture.close();
                return null;
            });
        }
    }

    @Test
    void reportsFailedImageAndDoesNotShowAnEarlierRequest(@TempDir Path directory) throws Exception {
        FileInfo heic = image(Path.of("src", "test", "resources", "test-material", "IMG_5436.HEIC"));
        FileInfo missing = image(directory.resolve("missing.jpg"));
        Fixture fixture = onFx(() -> {
            Fixture created = new Fixture(List.of(heic, missing), heic);
            created.next.fire();
            return created;
        });
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
            while (!onFx(() -> fixture.error.isVisible()) && System.nanoTime() < deadline) {
                Thread.sleep(25);
            }
            Thread.sleep(1000);
            onFx(() -> {
                assertTrue(fixture.error.isVisible());
                assertTrue(fixture.error.getText().contains("missing.jpg"));
                assertNull(fixture.image.getImage());
                return null;
            });
        } finally {
            onFx(() -> {
                fixture.close();
                return null;
            });
        }
    }

    @Test
    void sizesRotatedImagesUsingTheirDisplayedDimensions(@TempDir Path directory) throws Exception {
        Path png = directory.resolve("rotated.png");
        ImageIO.write(new BufferedImage(600, 300, BufferedImage.TYPE_INT_RGB), "png", png.toFile());
        FileInfo rotated = image(png);
        rotated.setOrientation(6);
        Fixture fixture = onFx(() -> new Fixture(List.of(rotated), rotated));
        try {
            awaitImage(fixture, 600);
            onFx(() -> {
                assertEquals(90, fixture.image.getRotate());
                assertTrue(fixture.stage.getWidth() < fixture.stage.getHeight());
                assertFalse(fixture.next.isVisible());
                assertFalse(fixture.previous.isVisible());
                return null;
            });
        } finally {
            onFx(() -> {
                fixture.close();
                return null;
            });
        }
    }

    @Test
    void opensDngAndNavigatesToRegularImage(@TempDir Path directory) throws Exception {
        Path jpeg = directory.resolve("next.jpg");
        ImageIO.write(new BufferedImage(600, 300, BufferedImage.TYPE_INT_RGB), "jpg", jpeg.toFile());
        FileInfo raw = image(Path.of("src", "test", "resources", "test-material", "IMG_4246.DNG"));
        raw.setImage(false);
        raw.setRaw(true);
        FileInfo regular = image(jpeg);
        Fixture fixture = onFx(() -> new Fixture(List.of(raw, regular), raw));
        try {
            awaitImage(fixture, 1000);
            onFx(() -> {
                assertFalse(fixture.error.isVisible());
                fixture.next.fire();
                return null;
            });
            awaitImage(fixture, 600);
            onFx(() -> {
                assertEquals(600, fixture.image.getImage().getWidth());
                return null;
            });
        } finally {
            onFx(() -> {
                fixture.close();
                return null;
            });
        }
    }

    @Test
    void reportsInvalidRawFile(@TempDir Path directory) throws Exception {
        FileInfo raw = image(directory.resolve("missing.dng"));
        raw.setImage(false);
        raw.setRaw(true);
        Fixture fixture = onFx(() -> new Fixture(List.of(raw), raw));
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
            while (!onFx(() -> fixture.error.isVisible()) && System.nanoTime() < deadline) {
                Thread.sleep(25);
            }
            onFx(() -> {
                assertTrue(fixture.error.isVisible());
                assertTrue(fixture.error.getText().contains("missing.dng"));
                assertNull(fixture.image.getImage());
                return null;
            });
        } finally {
            onFx(() -> {
                fixture.close();
                return null;
            });
        }
    }

    private static FileInfo image(Path path) {
        FileInfo file = new FileInfo();
        file.setOrgPath(path.toAbsolutePath().toString());
        file.setImage(true);
        return file;
    }

    private static void awaitImage(Fixture fixture, double expectedWidth) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (System.nanoTime() < deadline) {
            if (onFx(() -> fixture.image.getImage() != null
                    && fixture.image.getImage().getWidth() >= expectedWidth)) {
                return;
            }
            Thread.sleep(25);
        }
        fail("Image did not load at expected width " + expectedWidth);
    }

    private static <T> T onFx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(30, TimeUnit.SECONDS);
    }

    private static class Fixture {
        final Stage stage = new Stage();
        final ImageViewerController controller;
        final ImageView image;
        final Label error;
        final Button next;
        final Button previous;
        final ResourceBundle previousBundle = Main.bundle;

        Fixture(List<FileInfo> files, FileInfo current) throws Exception {
            Main.bundle = ResourceBundle.getBundle("bundle.lang");
            FXMLLoader loader = new FXMLLoader(Main.class.getResource("fxml/imageView/ImageViewer.fxml"), Main.bundle);
            Parent root = loader.load();
            controller = loader.getController();
            image = (ImageView) loader.getNamespace().get("imageView");
            error = (Label) loader.getNamespace().get("image_error");
            next = (Button) loader.getNamespace().get("view_next");
            previous = (Button) loader.getNamespace().get("view_prev");
            Scene scene = new Scene(root);
            stage.setScene(scene);
            controller.init(files, current, scene, stage);
        }

        void close() {
            controller.closeWindow();
            Main.bundle = previousBundle;
        }
    }
}
