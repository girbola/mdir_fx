package common.utils;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifThumbnailDirectory;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

public class RawImagePreview {
    private ImageReader activeReader;
    private boolean cancelled;

    public BufferedImage read(Path path) throws IOException {
        checkCancelled();
        IOException failure = new IOException("No decodable colour preview in RAW file " + path);
        try (ImageInputStream input = ImageIO.createImageInputStream(path.toFile())) {
            if (input == null) {
                throw new IOException("Cannot open RAW file " + path);
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            while (readers.hasNext()) {
                checkCancelled();
                ImageReader reader = readers.next();
                synchronized (this) {
                    if (cancelled) {
                        reader.dispose();
                        throw new IOException("RAW preview decoding cancelled");
                    }
                    activeReader = reader;
                }
                try {
                    input.seek(0);
                    reader.setInput(input);
                    BufferedImage preview = readBestPreview(reader, failure);
                    if (preview != null) {
                        return preview;
                    }
                } catch (IOException | RuntimeException e) {
                    failure.addSuppressed(e);
                } finally {
                    synchronized (this) {
                        activeReader = null;
                    }
                    reader.dispose();
                }
            }
        }
        checkCancelled();
        BufferedImage embedded = readEmbeddedPreview(path, failure);
        if (embedded != null) {
            return embedded;
        }
        throw failure;
    }

    private BufferedImage readBestPreview(ImageReader reader, IOException failure) throws IOException {
        List<Integer> candidates = new ArrayList<>();
        int count = reader.getNumImages(true);
        for (int i = 0; i < count; i++) {
            checkCancelled();
            try {
                ImageTypeSpecifier type = reader.getRawImageType(i);
                if (type == null || (type.getColorModel().getNumColorComponents() >= 3
                        && type.getSampleModel().getNumBands() >= 3)) {
                    candidates.add(i);
                }
            } catch (IOException | RuntimeException e) {
                failure.addSuppressed(e);
            }
        }
        List<PreviewCandidate> previews = new ArrayList<>();
        for (int index : candidates) {
            try {
                previews.add(new PreviewCandidate(index, (long) reader.getWidth(index) * reader.getHeight(index)));
            } catch (IOException | RuntimeException e) {
                failure.addSuppressed(e);
            }
        }
        previews.sort(Comparator.comparingLong(PreviewCandidate::pixels).reversed());
        for (PreviewCandidate candidate : previews) {
            checkCancelled();
            try {
                BufferedImage image = reader.read(candidate.index());
                if (image != null && image.getColorModel().getNumColorComponents() >= 3) {
                    checkCancelled();
                    return image;
                }
            } catch (IOException | RuntimeException e) {
                failure.addSuppressed(e);
            }
        }
        return null;
    }

    private BufferedImage readEmbeddedPreview(Path path, IOException failure) throws IOException {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(path.toFile());
            try (RandomAccessFile file = new RandomAccessFile(path.toFile(), "r")) {
                for (ExifThumbnailDirectory directory : metadata.getDirectoriesOfType(ExifThumbnailDirectory.class)) {
                    Integer length = directory.getInteger(ExifThumbnailDirectory.TAG_THUMBNAIL_LENGTH);
                    Integer adjusted = directory.getAdjustedThumbnailOffset();
                    Integer raw = directory.getInteger(ExifThumbnailDirectory.TAG_THUMBNAIL_OFFSET);
                    for (Integer offset : new Integer[]{adjusted, raw}) {
                        checkCancelled();
                        if (offset == null || length == null || offset < 0 || length <= 0
                                || (long) offset + length > file.length()) {
                            continue;
                        }
                        try {
                            file.seek(offset);
                            InputStream bounded = new InputStream() {
                                private int remaining = length;

                                @Override
                                public int read() throws IOException {
                                    if (remaining == 0) {
                                        return -1;
                                    }
                                    int value = file.read();
                                    if (value >= 0) {
                                        remaining--;
                                    }
                                    return value;
                                }

                                @Override
                                public int read(byte[] bytes, int start, int count) throws IOException {
                                    if (count == 0) {
                                        return 0;
                                    }
                                    if (remaining == 0) {
                                        return -1;
                                    }
                                    int read = file.read(bytes, start, Math.min(count, remaining));
                                    if (read > 0) {
                                        remaining -= read;
                                    }
                                    return read;
                                }
                            };
                            BufferedImage image = ImageIO.read(bounded);
                            if (image != null) {
                                return image;
                            }
                        } catch (IOException | RuntimeException e) {
                            failure.addSuppressed(e);
                        }
                    }
                }
            }
        } catch (ImageProcessingException e) {
            failure.addSuppressed(e);
        }
        return null;
    }

    public synchronized void cancel() {
        cancelled = true;
        if (activeReader != null) {
            activeReader.abort();
        }
    }

    private synchronized void checkCancelled() throws IOException {
        if (cancelled || Thread.currentThread().isInterrupted()) {
            throw new IOException("RAW preview decoding cancelled");
        }
    }

    private record PreviewCandidate(int index, long pixels) {}
}
