package com.girbola.persistence.thumbinfo;

import common.utils.RawImagePreview;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RawPreviewCache {
    private static final Logger LOG = Logger.getLogger(RawPreviewCache.class.getName());
    private final Path database;

    public RawPreviewCache(Path database) {
        this.database = database;
    }

    public record SourceVersion(long size, String modified, String fileKey) {
        public static SourceVersion read(Path path) throws IOException {
            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
            return new SourceVersion(attributes.size(), attributes.lastModifiedTime().toString(),
                    attributes.fileKey() == null ? null : attributes.fileKey().toString());
        }
    }

    public record Preview(BufferedImage image, SourceVersion version, boolean cached) {}

    public Preview load(Path source, String databasePath, RawImagePreview decoder) throws IOException {
        return load(source, databasePath, decoder, 0, 0);
    }

    public Preview load(Path source, String databasePath, RawImagePreview decoder, int offset, int length) throws IOException {
        SourceVersion version = SourceVersion.read(source);
        if (database != null) {
            try (Connection connection = open()) {
                ThumbInfoDao.prepareBigThumbnailCache(connection);
                byte[] bytes = ThumbInfoDao.loadBigThumbnail(connection, databasePath, version.size(),
                        version.modified(), version.fileKey());
                if (bytes != null) {
                    BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
                    if (image != null && version.equals(SourceVersion.read(source))) {
                        return new Preview(image, version, true);
                    }
                    LOG.warning("Invalid or stale cached RAW preview for " + source);
                }
            } catch (SQLException | IOException e) {
                LOG.log(Level.WARNING, "Cannot read RAW preview cache for " + source, e);
            }
        }
        BufferedImage image = decoder.read(source, offset, length);
        if (!version.equals(SourceVersion.read(source))) {
            throw new IOException("RAW file changed while loading preview: " + source);
        }
        return new Preview(image, version, false);
    }

    public void save(Path source, String databasePath, int id, Preview preview) {
        if (database == null || preview.cached()) {
            return;
        }
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!ImageIO.write(preview.image(), "png", output)) {
                throw new IOException("No PNG writer available");
            }
            if (!preview.version().equals(SourceVersion.read(source))) {
                LOG.warning("RAW file changed before its preview could be cached: " + source);
                return;
            }
            try (Connection connection = open()) {
                ThumbInfoDao.prepareBigThumbnailCache(connection);
                ThumbInfoDao.saveBigThumbnail(connection, id, databasePath, preview.version().size(),
                        preview.version().modified(), preview.version().fileKey(), output.toByteArray());
                LOG.info("Saved RAW preview for " + source + " in " + database
                        + " (" + output.size() + " bytes)");
            }
        } catch (IOException | SQLException e) {
            LOG.log(Level.WARNING, "Cannot save RAW preview cache for " + source, e);
        }
    }

    private Connection open() throws SQLException, IOException {
        if (!Files.isRegularFile(database)) {
            throw new IOException("Thumbnail database does not exist: " + database);
        }
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database.toAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout=5000");
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
        return connection;
    }
}
