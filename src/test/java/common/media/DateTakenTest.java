package common.media;

import com.drew.metadata.Directory;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.mov.QuickTimeDirectory;
import com.drew.metadata.mp4.media.Mp4VideoDirectory;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Date;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DateTakenTest {

    @Test
    public void returnsExifOriginalDateForImagePath() {
        Metadata metadata = new Metadata();
        ExifSubIFDDirectory exifDirectory = new ExifSubIFDDirectory();
        Date expectedDate = new Date(1700000000000L);
        exifDirectory.setDate(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL, expectedDate);
        metadata.addDirectory(exifDirectory);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, Paths.get("image.jpg"));

        assertEquals(expectedDate.getTime(), actualDate);
    }

    @Test
    public void returnsDateFromOtherDirectoryWhenExifDirectoryIsMissingForImagePath() {
        Metadata metadata = new Metadata();
        TestDirectory directory = new TestDirectory();
        Date expectedDate = new Date(1700000001000L);
        directory.setDate(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL, expectedDate);
        metadata.addDirectory(directory);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, Paths.get("image.jpeg"));

        assertEquals(expectedDate.getTime(), actualDate);
    }

    @Test
    public void prefersExifOriginalDateOverVideoCreationDates() {
        Metadata metadata = new Metadata();
        TestDirectory directory = new TestDirectory();
        Date exifDate = new Date(1700000002000L);
        directory.setDate(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL, exifDate);
        directory.setDate(QuickTimeDirectory.TAG_CREATION_TIME, new Date(1700000003000L));
        directory.setDate(Mp4VideoDirectory.TAG_CREATION_TIME, new Date(1700000004000L));
        metadata.addDirectory(directory);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, Paths.get("video.mp4"));

        assertEquals(exifDate.getTime(), actualDate);
    }

    @Test
    public void returnsQuickTimeCreationDateWhenExifDateIsMissingForVideoPath() {
        Metadata metadata = new Metadata();
        TestDirectory directory = new TestDirectory();
        Date quickTimeDate = new Date(1700000005000L);
        directory.setDate(QuickTimeDirectory.TAG_CREATION_TIME, quickTimeDate);
        directory.setDate(Mp4VideoDirectory.TAG_CREATION_TIME, new Date(1700000006000L));
        metadata.addDirectory(directory);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, Paths.get("clip.mov"));

        assertEquals(quickTimeDate.getTime(), actualDate);
    }

    @Test
    public void returnsMp4CreationDateWhenExifAndQuickTimeDatesAreMissing() {
        Metadata metadata = new Metadata();
        TestDirectory directory = new TestDirectory();
        Date mp4Date = new Date(1700000007000L);
        directory.setDate(Mp4VideoDirectory.TAG_CREATION_TIME, mp4Date);
        metadata.addDirectory(directory);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, Paths.get("movie.mp4"));

        assertEquals(mp4Date.getTime(), actualDate);
    }

    @Test
    public void returnsZeroForUnsupportedFileTypeEvenWhenMetadataContainsDate() {
        Metadata metadata = new Metadata();
        ExifSubIFDDirectory exifDirectory = new ExifSubIFDDirectory();
        exifDirectory.setDate(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL, new Date(1700000008000L));
        metadata.addDirectory(exifDirectory);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, Paths.get("notes.txt"));

        assertEquals(0L, actualDate);
    }

    @Test
    public void returnsZeroWhenNoRelevantDateTagsExistForSupportedType() {
        Metadata metadata = new Metadata();
        metadata.addDirectory(new TestDirectory());

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, Paths.get("image.png"));

        assertEquals(0L, actualDate);
    }

    @Test
    public void returnsExifDigitizedDateWhenOriginalDateIsMissingForImagePath() {
        Metadata metadata = new Metadata();
        ExifSubIFDDirectory exifDirectory = new ExifSubIFDDirectory();
        Date expectedDate = new Date(1700000009000L);
        exifDirectory.setDate(ExifSubIFDDirectory.TAG_DATETIME_DIGITIZED, expectedDate);
        metadata.addDirectory(exifDirectory);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, Paths.get("image.jpg"));

        assertEquals(expectedDate.getTime(), actualDate);
    }

    @Test
    public void returnsIfd0DateWhenSubIfdDatesAreMissingForImagePath() {
        Metadata metadata = new Metadata();
        ExifIFD0Directory ifd0Directory = new ExifIFD0Directory();
        Date expectedDate = new Date(1700000010000L);
        ifd0Directory.setDate(ExifIFD0Directory.TAG_DATETIME, expectedDate);
        metadata.addDirectory(ifd0Directory);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, Paths.get("image.jpg"));

        assertEquals(expectedDate.getTime(), actualDate);
    }

    @Test
    public void returnsZeroWhenMetadataIsNull() {
        long actualDate = DateTaken.getMetaDataCreationDate(null, Paths.get("image.jpg"));

        assertEquals(0L, actualDate);
    }

    @Test
    public void returnsZeroWhenPathIsNull() {
        long actualDate = DateTaken.getMetaDataCreationDate(new Metadata(), null);

        assertEquals(0L, actualDate);
    }

    @Test
    public void returnsPositiveDateForRealImageMetadata() {
        Path path = Paths.get("src", "test", "resources", "in", "20220413_160023.jpg");
        Metadata metadata = DateTaken.readMetaData(path);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, path);

        assertTrue(actualDate > 0L);
    }

    private static class TestDirectory extends Directory {
        private static final HashMap<Integer, String> TAG_NAME_MAP = new HashMap<>();

        @Override
        public String getName() {
            return "TestDirectory";
        }

        @Override
        protected HashMap<Integer, String> getTagNameMap() {
            return TAG_NAME_MAP;
        }
    }

    @Test
    public void returnsPositiveDateForRealImageMetadataHeic() {
        Path path = Paths.get("src", "test", "resources", "test-material", "IMG_7002.HEIC");
        Metadata metadata = DateTaken.readMetaData(path);

        long actualDate = DateTaken.getMetaDataCreationDate(metadata, path);
        System.out.println("Actual date: " + actualDate);

        assertTrue(actualDate > 0L);
    }


}

