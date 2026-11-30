package com.girbola.controllers.importimages;

import com.girbola.fileinfo.FileInfo;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CreateDateListTest {

    @Test
    void groupsDatesAndPreservesFileOrderWithinEachGroup() {
        FileInfo first = fileOn(2024, 5, 2, 10);
        FileInfo anotherDay = fileOn(2024, 5, 1, 12);
        FileInfo second = fileOn(2024, 5, 2, 18);

        Map<String, List<FileInfo>> groups = new CreateDateList(List.of(first, anotherDay, second)).call();

        assertEquals(2, groups.size());
        assertEquals(2, groups.get("2024-05-02").size());
        assertSame(first, groups.get("2024-05-02").get(0));
        assertSame(second, groups.get("2024-05-02").get(1));
        assertSame(anotherDay, groups.get("2024-05-01").get(0));
    }

    @Test
    void returnsEmptyMapForEmptyInput() {
        assertTrue(new CreateDateList(List.of()).call().isEmpty());
    }

    private static FileInfo fileOn(int year, int month, int day, int hour) {
        FileInfo file = new FileInfo();
        file.setDate(LocalDate.of(year, month, day).atTime(hour, 0)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
        return file;
    }
}
