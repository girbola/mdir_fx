package common.utils;

import com.girbola.fileinfo.FileInfo;
import org.junit.jupiter.api.Test;

import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FileNameParseUtilsTest {

    @Test
    void testTryParseDateTimeAsLongWithValidDateTime() {
        FileInfo fileInfo = new FileInfo("IMG_20230915_120101.jpg", 1);
        long timestamp = FileNameParseUtils.tryParseDateTimeAsLong(fileInfo);
        assertEquals(epochMillis(2023, 9, 15, 12, 1, 1), timestamp);
        assertEquals(timestamp, fileInfo.getDate());
    }

    @Test
    void testTryParseDateTimeAsLongWithValidDateOnly() {
        FileInfo fileInfo = new FileInfo("IMG_20230915.jpg", 1);
        long timestamp = FileNameParseUtils.tryParseDateTimeAsLong(fileInfo);
        assertEquals(epochMillis(2023, 9, 15, 12, 0, 0), timestamp);
    }

    @Test
    void testTryParseDateTimeAsLongWithValidDateWithSplittedText() {
        FileInfo fileInfo = new FileInfo("Screenshot 2024-02-28 at 13.27.10 (3).png", 1);
        long timestamp = FileNameParseUtils.tryParseDateTimeAsLong(fileInfo);
        assertEquals(epochMillis(2024, 2, 28, 13, 27, 10), timestamp);
    }

    @Test
    void testTryParseDateTimeAsLongWithNoDate() {
        FileInfo fileInfo = new FileInfo("IMG_no_date.jpg", 1);
        fileInfo.setDate(123456L);
        long timestamp = FileNameParseUtils.tryParseDateTimeAsLong(fileInfo);
        assertEquals(0L, timestamp);
        assertEquals(123456L, fileInfo.getDate());
    }

    @Test
    void testGetFileNameRunningNumber() {
        String fileName = "IMG_1234";
        Integer expected = 1234;
        Integer actual = FileNameParseUtils.getFileNameRunningNumber(fileName);
        assertEquals(expected, actual);
    }

    @Test
    void testGetFileNameRunningNumberWithNoDigits() {
        String fileName = "IMG";
        Integer expected = 0;
        Integer actual = FileNameParseUtils.getFileNameRunningNumber(fileName);
        assertEquals(expected, actual);
    }

    @Test
    void extractDateFromFileNameWithValidDateAndTime() {
        String fileName = "Screenshot 2024-02-28 at 13.27.10.png";
        String expected = "2024-02-28 13.27.10";
        String actual = FileNameParseUtils.extractDateFromFileName(fileName);
        assertEquals(expected, actual);
    }

    @Test
    void extractDateFromFileNameWithValidDateOnly() {
        String fileName = "Document 2024-02-28.pdf";
        String expected = "2024-02-28";
        String actual = FileNameParseUtils.extractDateFromFileName(fileName);
        assertEquals(expected, actual);
    }

    @Test
    void extractDateFromFileNameWithNoDate() {
        String fileName = "random_file_name.txt";
        String actual = FileNameParseUtils.extractDateFromFileName(fileName);
        assertNull(actual);
    }

    @Test
    void extractDateFromFileNameWithExtraTextAroundDate() {
        String fileName = "Some text before 2024-02-28 at 13.27.10 and after.png";
        String expected = "2024-02-28 13.27.10";
        String actual = FileNameParseUtils.extractDateFromFileName(fileName);
        assertEquals(expected, actual);
    }

    @Test
    void extractDateFromFileNameWithMultipleDates() {
        String fileName = "2024-02-28 at 13.27.10 and 2023-01-01 at 12.00.00.png";
        String expected = "2024-02-28 13.27.10"; // Should match the first occurrence
        String actual = FileNameParseUtils.extractDateFromFileName(fileName);
        assertEquals(expected, actual);
    }

    @Test
    void testHasFileNameDateRejectsInvalidCalendarDate() {
        long timestamp = FileNameParseUtils.hasFileNameDate(Paths.get("IMG_2023-02-29_10-11-12.jpg"));
        assertEquals(0L, timestamp);
    }

    @Test
    void testHasFileNameDateAcceptsLeapDay() {
        long timestamp = FileNameParseUtils.hasFileNameDate(Paths.get("IMG_2024-02-29_10-11-12.jpg"));
        assertEquals(epochMillis(2024, 2, 29, 10, 11, 12), timestamp);
    }

    @Test
    void testHasFileNameDateRejectsInvalidMonth() {
        long timestamp = FileNameParseUtils.hasFileNameDate(Paths.get("IMG_2024-13-01_10-11-12.jpg"));
        assertEquals(0L, timestamp);
    }

    @Test
    void testHasFileNameDateSkipsInvalidDateBeforeValidDate() {
        long timestamp = FileNameParseUtils.hasFileNameDate(
                Paths.get("IMG_2023-02-29_then_2024-02-29.jpg"));
        assertEquals(epochMillis(2024, 2, 29, 12, 0, 0), timestamp);
    }

    @Test
    void testTryParseDateTimeAsLongWithEuropeanDateTimeFormat() {
        FileInfo fileInfo = new FileInfo("holiday_28.02.2024 13.27.10.jpg", 1);
        long timestamp = FileNameParseUtils.tryParseDateTimeAsLong(fileInfo);
        assertEquals(epochMillis(2024, 2, 28, 13, 27, 10), timestamp);
    }

    private static long epochMillis(int year, int month, int day, int hour, int minute, int second) {
        return LocalDateTime.of(year, month, day, hour, minute, second)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();
    }
}
