package common.utils;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifDirectoryBase;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.ExifThumbnailDirectory;
import com.girbola.messages.Messages;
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
import java.util.Locale;

public class RawImagePreview {
    private ImageReader activeReader;
    private boolean cancelled;

    public BufferedImage read(Path path) throws IOException {
        return read(path, 0, 0);
    }

    public BufferedImage read(Path path, int thumbnailOffset, int thumbnailLength) throws IOException {
        checkCancelled();
        IOException failure = new IOException("No decodable colour preview in RAW file " + path);
        if (path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".cr2")) {
            BufferedImage fullPreview = readCr2JpegPreview(path, failure);
            if (fullPreview != null) {
                return fullPreview;
            }
        }
        if (thumbnailOffset > 0 && thumbnailLength > 0) {
            try (RandomAccessFile file = new RandomAccessFile(path.toFile(), "r")) {
                BufferedImage known = readSlice(file, thumbnailOffset, thumbnailLength);
                if (known != null) {
                    return known;
                }
            } catch (IOException | RuntimeException e) {
                failure.addSuppressed(e);
            }
        }
        BufferedImage embedded = readEmbeddedPreview(path, failure);
        if (embedded != null) {
            return embedded;
        }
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
                        Messages.sprintf("RawImagePreview read() - returning preview width: " + preview.getWidth() + " height: " + preview.getHeight());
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
        throw failure;
    }

    private BufferedImage readCr2JpegPreview(Path path, IOException failure) throws IOException {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(path.toFile());
            ExifIFD0Directory directory = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (directory == null || !Integer.valueOf(6).equals(directory.getInteger(ExifDirectoryBase.TAG_COMPRESSION))) {
                return null;
            }
            Long offset = directory.getLongObject(ExifDirectoryBase.TAG_STRIP_OFFSETS);
            Long length = directory.getLongObject(ExifDirectoryBase.TAG_STRIP_BYTE_COUNTS);
            if (offset == null || length == null) {
                return null;
            }
            try (RandomAccessFile file = new RandomAccessFile(path.toFile(), "r")) {
                return readSlice(file, offset, length);
            }
        } catch (ImageProcessingException | IOException | RuntimeException e) {
            checkCancelled();
            failure.addSuppressed(e);
            return null;
        }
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
                        if (offset == null || length == null) {
                            continue;
                        }
                        try {
                            BufferedImage image = readSlice(file, offset, length);
                            if (image != null) {
                                return image;
                            }
                        } catch (IOException | RuntimeException e) {
                            failure.addSuppressed(e);
                        }
                    }
                }
            }
        } catch (ImageProcessingException | IOException e) {
            checkCancelled();
            failure.addSuppressed(e);
        }
        return null;
    }

    private BufferedImage readSlice(RandomAccessFile file, long offset, long length) throws IOException {
        if (offset < 0 || length <= 0 || offset > file.length() || length > file.length() - offset) {
            return null;
        }
        file.seek(offset);
        InputStream bounded = new InputStream() {
            private long remaining = length;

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
                int read = file.read(bytes, start, (int) Math.min(count, remaining));
                if (read > 0) {
                    remaining -= read;
                }
                return read;
            }
        };
        BufferedImage image = ImageIO.read(bounded);
        checkCancelled();
        return image;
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
