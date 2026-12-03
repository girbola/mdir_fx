package common.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ImageHeicTest {
    @Test
    void decodesFullSizeHeicWithBundledFfmpeg() throws IOException {
        Path path = Path.of("src", "test", "resources", "test-material", "IMG_5436.HEIC");
        BufferedImage image = ImageHeic.readHeic(path.toFile());
        assertTrue(image.getWidth() > 1000);
        assertTrue(image.getHeight() > 1000);
    }

    @Test
    void decodesLowercaseHeic() throws IOException {
        Path path = Path.of("src", "test", "resources", "test-material", "IMG_7002.heic");
        BufferedImage image = ImageHeic.readHeic(path.toFile());
        assertTrue(image.getWidth() > 1000);
        assertTrue(image.getHeight() > 1000);
    }

    @Test
    void reportsInvalidInput(@TempDir Path directory) throws IOException {
        Path invalid = Files.writeString(directory.resolve("invalid.heic"), "invalid image");
        assertThrows(IOException.class, () -> ImageHeic.readHeic(invalid.toFile()));
    }

    @Test
    void cancellationBeforeStartingPreventsDecode() {
        ImageHeic decoder = new ImageHeic();
        decoder.cancel();
        assertThrows(IOException.class, () -> decoder.read(Path.of("unused.heic")));
    }
}
