package common.utils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import org.bytedeco.javacpp.Loader;

public class ImageHeic {

    private Process process;
    private boolean cancelled;

    public static BufferedImage readHeic(File input) throws IOException {
        return new ImageHeic().read(input.toPath());
    }

    public BufferedImage read(Path input) throws IOException {
        String executable = Loader.load(org.bytedeco.ffmpeg.ffmpeg.class);
        Process running;
        synchronized (this) {
            if (cancelled) {
                throw new IOException("HEIC decoding cancelled");
            }
            running = new ProcessBuilder(executable, "-v", "error", "-nostdin", "-noautorotate",
                    "-i", input.toAbsolutePath().toString(), "-frames:v", "1",
                    "-f", "image2pipe", "-vcodec", "png", "-compression_level", "0", "pipe:1")
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start();
            process = running;
        }

        try {
            BufferedImage image;
            try (InputStream output = running.getInputStream()) {
                image = ImageIO.read(output);
            }
            int exit = running.waitFor();
            if (exit != 0 || image == null) {
                throw new IOException("FFmpeg could not decode HEIC image " + input + " (exit " + exit + ")");
            }
            return image;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("HEIC decoding interrupted for " + input, e);
        } finally {
            running.destroyForcibly();
            synchronized (this) {
                if (process == running) {
                    process = null;
                }
            }
        }
    }

    public synchronized void cancel() {
        cancelled = true;
        if (process != null) {
            process.destroyForcibly();
        }
    }
}
