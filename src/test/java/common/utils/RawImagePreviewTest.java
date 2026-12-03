package common.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RawImagePreviewTest {
    @Test
    void readsColourDngPreviewWithoutStoredThumbnailOffsets() throws IOException {
        BufferedImage image = new RawImagePreview().read(
                Path.of("src", "test", "resources", "test-material", "IMG_4246.DNG"));
        assertTrue(image.getWidth() > 1000);
        assertTrue(image.getHeight() > 1000);
        assertTrue(image.getColorModel().getNumColorComponents() >= 3);
    }

    @Test
    void selectsColourPreviewRatherThanCr2SensorData() throws IOException {
        BufferedImage image = new RawImagePreview().read(
                Path.of("src", "test", "resources", "test-material", "IMG_4312.CR2"));
        assertEquals(604, image.getWidth());
        assertEquals(396, image.getHeight());
        assertTrue(image.getColorModel().getNumColorComponents() >= 3);
    }

    @Test
    void selectsEmbeddedColourPageInTiffBasedDng(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("camera.dng");
        ImageWriter writer = ImageIO.getImageWritersByFormatName("TIFF").next();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(file.toFile())) {
            writer.setOutput(output);
            writer.prepareWriteSequence(null);
            writer.writeToSequence(new IIOImage(new BufferedImage(800, 600, BufferedImage.TYPE_USHORT_GRAY), null, null), null);
            writer.writeToSequence(new IIOImage(new BufferedImage(320, 240, BufferedImage.TYPE_INT_RGB), null, null), null);
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
        BufferedImage preview = new RawImagePreview().read(file);
        assertEquals(320, preview.getWidth());
        assertEquals(240, preview.getHeight());
        assertEquals(3, preview.getColorModel().getNumColorComponents());
    }

    @Test
    void invalidRawFileReportsFailure(@TempDir Path directory) throws IOException {
        Path file = Files.writeString(directory.resolve("invalid.dng"), "not an image");
        assertThrows(IOException.class, () -> new RawImagePreview().read(file));
    }

    @Test
    void cancelledReaderDoesNotStart() {
        RawImagePreview reader = new RawImagePreview();
        reader.cancel();
        assertThrows(IOException.class, () -> reader.read(Path.of("missing.dng")));
    }
}
