package com.girbola.persistence.thumbinfo;

import com.girbola.thumbinfo.ThumbInfo;
import common.utils.RawImagePreview;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.*;

class RawPreviewCacheTest {
    @Test
    void completesPartialMigrationWithoutReplacingExistingData() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE thumbinfo (id INTEGER PRIMARY KEY, filepath STRING UNIQUE NOT NULL, "
                    + "BIGTHUMBNAIL BLOB)");
            statement.execute("INSERT INTO thumbinfo(id, filepath, BIGTHUMBNAIL) VALUES (1, 'photo.dng', x'010203')");

            ThumbInfoDao.prepareBigThumbnailCache(connection);
            ThumbInfoDao.prepareBigThumbnailCache(connection);

            Map<String, String> columns = new HashMap<>();
            try (ResultSet result = statement.executeQuery("PRAGMA table_info(thumbinfo)")) {
                while (result.next()) {
                    columns.put(result.getString("name").toLowerCase(java.util.Locale.ROOT), result.getString("type"));
                }
            }
            assertEquals("BLOB", columns.get("bigthumbnail"));
            assertEquals("INTEGER", columns.get("bigthumbnail_size"));
            assertEquals("TEXT", columns.get("bigthumbnail_modified"));
            assertEquals("TEXT", columns.get("bigthumbnail_filekey"));
            assertEquals("INTEGER", columns.get("bigthumbnail_version"));
            try (ResultSet result = statement.executeQuery("SELECT BIGTHUMBNAIL FROM thumbinfo WHERE id = 1")) {
                assertTrue(result.next());
                assertArrayEquals(new byte[]{1, 2, 3}, result.getBytes(1));
            }
        }
    }

    @Test
    void migratesOldTablePersistsAndInvalidatesCache(@TempDir Path directory) throws Exception {
        Path database = directory.resolve("thumbs.sqlite");
        Path raw = directory.resolve("photo.dng");
        ImageIO.write(new BufferedImage(80, 60, BufferedImage.TYPE_INT_RGB), "png", raw.toFile());
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE thumbinfo (id INTEGER PRIMARY KEY, filepath STRING UNIQUE NOT NULL, "
                    + "thumb_width DOUBLE, thumb_height DOUBLE, thumb_fast_width DOUBLE, thumb_fast_height DOUBLE, "
                    + "orientation INTEGER, image_0 BLOB, image_1 BLOB, image_2 BLOB, image_3 BLOB, image_4 BLOB)");
            statement.execute("INSERT INTO thumbinfo(id, filepath, image_0) VALUES (7, '" +
                    raw.toString().replace("'", "''") + "', x'010203')");
        }
        RawPreviewCache cache = new RawPreviewCache(database);
        RawPreviewCache.Preview first = cache.load(raw, raw.toString(), new RawImagePreview());
        assertFalse(first.cached());
        cache.save(raw, raw.toString(), 7, first);
        RawImagePreview cancelled = new RawImagePreview();
        cancelled.cancel();
        RawPreviewCache.Preview cached = new RawPreviewCache(database).load(raw, raw.toString(), cancelled);
        assertTrue(cached.cached());
        assertEquals(80, cached.image().getWidth());
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT image_0 FROM thumbinfo WHERE id=7")) {
            assertTrue(result.next());
            assertArrayEquals(new byte[]{1, 2, 3}, result.getBytes(1));
        }
        Files.setLastModifiedTime(raw, FileTime.fromMillis(Files.getLastModifiedTime(raw).toMillis() + 2000));
        assertThrows(java.io.IOException.class, () -> cache.load(raw, raw.toString(), cancelled));
        RawPreviewCache.Preview changed = cache.load(raw, raw.toString(), new RawImagePreview());
        assertFalse(changed.cached());
        cache.save(raw, raw.toString(), 7, changed);
        assertTrue(cache.load(raw, raw.toString(), cancelled).cached());
    }

    @Test
    void gridThumbnailUpdatePreservesLargePreview(@TempDir Path directory) throws Exception {
        Path database = directory.resolve("thumbs.sqlite");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database)) {
            ThumbInfoDao.prepareBigThumbnailCache(connection);
            ThumbInfoDao.saveBigThumbnail(connection, 1, "photo.dng", 123, "date", "key", new byte[]{7, 8});
            ThumbInfo grid = new ThumbInfo("photo.dng", 1);
            grid.setThumbs(new ArrayList<>(List.of(new byte[]{3, 4})));
            assertTrue(ThumbInfoDao.insertThumbInfoListToDatabase(connection, List.of(grid)));
            connection.commit();
            assertArrayEquals(new byte[]{7, 8}, ThumbInfoDao.loadBigThumbnail(connection, "photo.dng", 123, "date", "key"));
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT image_0 FROM thumbinfo WHERE id=1")) {
                assertTrue(result.next());
                assertArrayEquals(new byte[]{3, 4}, result.getBytes(1));
            }
            ThumbInfo renamed = new ThumbInfo("other.dng", 1);
            renamed.setThumbs(new ArrayList<>(List.of(new byte[]{5})));
            assertTrue(ThumbInfoDao.insertThumbInfoListToDatabase(connection, List.of(renamed)));
            connection.commit();
            assertNull(ThumbInfoDao.loadBigThumbnail(connection, "other.dng", 123, "date", "key"));
        }
    }

    @Test
    void changedSourceIsNotCached(@TempDir Path directory) throws Exception {
        Path database = Files.createFile(directory.resolve("thumbs.sqlite"));
        Path source = directory.resolve("photo.dng");
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", source.toFile());
        RawPreviewCache cache = new RawPreviewCache(database);
        RawPreviewCache.Preview preview = cache.load(source, source.toString(), new RawImagePreview());
        Files.setLastModifiedTime(source, FileTime.fromMillis(Files.getLastModifiedTime(source).toMillis() + 2000));
        cache.save(source, source.toString(), 1, preview);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database)) {
            ThumbInfoDao.prepareBigThumbnailCache(connection);
            assertNull(ThumbInfoDao.loadBigThumbnail(connection, source.toString(),
                    preview.version().size(), preview.version().modified(), preview.version().fileKey()));
        }

    }

    @Test
    void corruptCachedPreviewIsDecodedAgain(@TempDir Path directory) throws Exception {
        Path database = Files.createFile(directory.resolve("thumbs.sqlite"));
        Path source = directory.resolve("photo.dng");
        ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "png", source.toFile());
        RawPreviewCache.SourceVersion version = RawPreviewCache.SourceVersion.read(source);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database)) {
            ThumbInfoDao.prepareBigThumbnailCache(connection);
            ThumbInfoDao.saveBigThumbnail(connection, 1, source.toString(), version.size(),
                    version.modified(), version.fileKey(), new byte[]{1, 2, 3});
        }
        RawPreviewCache cache = new RawPreviewCache(database);
        RawPreviewCache.Preview preview = cache.load(source, source.toString(), new RawImagePreview());
        assertFalse(preview.cached());
        assertEquals(40, preview.image().getWidth());
        cache.save(source, source.toString(), 1, preview);
        RawImagePreview cancelled = new RawImagePreview();
        cancelled.cancel();
        assertTrue(cache.load(source, source.toString(), cancelled).cached());
    }

    @Test
    void oldCacheVersionIsReplacedWithFullSizeCr2Preview(@TempDir Path directory) throws Exception {
        Path database = Files.createFile(directory.resolve("thumbs.sqlite"));
        Path source = Path.of("src", "test", "resources", "test-material", "IMG_4312.CR2").toAbsolutePath();
        RawPreviewCache.SourceVersion version = RawPreviewCache.SourceVersion.read(source);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database)) {
            ThumbInfoDao.prepareBigThumbnailCache(connection);
            java.io.ByteArrayOutputStream old = new java.io.ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(160, 120, BufferedImage.TYPE_INT_RGB), "png", old);
            ThumbInfoDao.saveBigThumbnail(connection, 1, source.toString(), version.size(),
                    version.modified(), version.fileKey(), old.toByteArray());
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("UPDATE thumbinfo SET bigthumbnail_version=NULL");
            }
        }
        RawPreviewCache cache = new RawPreviewCache(database);
        RawPreviewCache.Preview preview = cache.load(source, source.toString(), new RawImagePreview(), 46344, 7290);
        assertFalse(preview.cached());
        assertEquals(4752, preview.image().getWidth());
        assertEquals(3168, preview.image().getHeight());
        cache.save(source, source.toString(), 1, preview);
        RawImagePreview cancelled = new RawImagePreview();
        cancelled.cancel();
        RawPreviewCache.Preview cached = cache.load(source, source.toString(), cancelled);
        assertTrue(cached.cached());
        assertEquals(4752, cached.image().getWidth());
        assertEquals(3168, cached.image().getHeight());
    }
}
