package common.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RawImagePreviewTest {
    @Test
    void usesKnownThumbnailOffsetBeforeReadingRawMetadata(@TempDir Path directory) throws IOException {
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(73, 51, BufferedImage.TYPE_INT_RGB), "jpg", jpeg));
        Path raw = directory.resolve("camera.dng");
        byte[] content = new byte[8 + jpeg.size()];
        System.arraycopy(jpeg.toByteArray(), 0, content, 8, jpeg.size());
        Files.write(raw, content);
        BufferedImage image = new RawImagePreview().read(raw, 8, jpeg.size());
        assertEquals(73, image.getWidth());
        assertEquals(51, image.getHeight());
    }

    @Test
    void readsColourDngPreviewWithoutStoredThumbnailOffsets() throws IOException {
        BufferedImage image = new RawImagePreview().read(
                Path.of("src", "test", "resources", "test-material", "IMG_4246.DNG"));
        assertTrue(image.getWidth() > 1000);
        assertTrue(image.getHeight() > 1000);
        assertTrue(image.getColorModel().getNumColorComponents() >= 3);
    }

    @Test
    void selectsFullSizeCr2JpegInsteadOfKnownSmallThumbnail() throws IOException {
        BufferedImage image = new RawImagePreview().read(
                Path.of("src", "test", "resources", "test-material", "IMG_4312.CR2"), 46344, 7290);
        assertEquals(4752, image.getWidth());
        assertEquals(3168, image.getHeight());
        assertTrue(image.getColorModel().getNumColorComponents() >= 3);
    }

    @Test
    void fallsBackToSmallThumbnailWhenCr2PreviewIsDamaged(@TempDir Path directory) throws IOException {
        Path source = Path.of("src", "test", "resources", "test-material", "IMG_4312.CR2");
        Path damaged = Files.copy(source, directory.resolve("damaged.CR2"));
        try (RandomAccessFile file = new RandomAccessFile(damaged.toFile(), "rw")) {
            file.seek(53636);
            file.write(new byte[]{0, 0, 0});
        }
        BufferedImage image = new RawImagePreview().read(damaged, 46344, 7290);
        assertEquals(160, image.getWidth());
        assertEquals(120, image.getHeight());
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
