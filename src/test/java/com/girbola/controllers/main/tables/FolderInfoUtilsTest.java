package com.girbola.controllers.main.tables;

import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.fileinfo.FileInfo;
import com.girbola.utils.FileInfoUtils;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FolderInfoUtilsTest {

    @Test
    void correctsBadSourceDateFromUniqueSameSizeConfirmedDestination() {
        long correctedDate = 1_700_000_000_000L;
        FileInfo sourceFile = badFile(1024);
        FileInfo destinationFile = goodFile(1024, correctedDate);
        FolderInfo source = folder("source", sourceFile);
        FolderInfo destination = folder("destination", destinationFile);

        int correctedCount = FolderInfoUtils.matchAndCorrectBadDates(source, destination);

        assertEquals(1, correctedCount);
        assertEquals(correctedDate, sourceFile.getDate());
        assertFalse(sourceFile.isBad());
        assertTrue(sourceFile.isGood());
        assertTrue(sourceFile.isConfirmed());
        assertTrue(source.getChanged());
    }

    @Test
    void leavesSourceUnchangedWhenDestinationHasAmbiguousSameSizeMatches() {
        FileInfo sourceFile = badFile(1024);
        FolderInfo source = folder("source", sourceFile);
        FolderInfo destination = folder(
                "destination",
                goodFile(1024, 1_700_000_000_000L),
                goodFile(1024, 1_710_000_000_000L));

        int correctedCount = FolderInfoUtils.matchAndCorrectBadDates(source, destination);

        assertEquals(0, correctedCount);
        assertEquals(0, sourceFile.getDate());
        assertTrue(sourceFile.isBad());
    }

    @Test
    void doesNotMatchDifferentSizesOrUnconfirmedDestinationFiles() {
        FileInfo sourceFile = badFile(1024);
        FileInfo unconfirmedDestination = new FileInfo();
        unconfirmedDestination.setSize(1024);
        unconfirmedDestination.setDate(1_700_000_000_000L);
        FolderInfo source = folder("source", sourceFile);
        FolderInfo destination = folder("destination", goodFile(2048, 1_700_000_000_000L), unconfirmedDestination);

        int correctedCount = FolderInfoUtils.matchAndCorrectBadDates(source, destination);

        assertEquals(0, correctedCount);
        assertEquals(0, sourceFile.getDate());
        assertTrue(sourceFile.isBad());
    }

    private static FileInfo badFile(long size) {
        FileInfo fileInfo = new FileInfo();
        fileInfo.setSize(size);
        fileInfo.setDate(0);
        FileInfoUtils.setBad(fileInfo);
        return fileInfo;
    }

    private static FileInfo goodFile(long size, long date) {
        FileInfo fileInfo = new FileInfo();
        fileInfo.setSize(size);
        fileInfo.setDate(date);
        fileInfo.setGood(true);
        fileInfo.setConfirmed(true);
        return fileInfo;
    }

    private static FolderInfo folder(String name, FileInfo... files) {
        FolderInfo folderInfo = new FolderInfo(Path.of(name));
        folderInfo.setFileInfoList(new ArrayList<>(List.of(files)));
        return folderInfo;
    }
}
