package com.girbola.controllers.operate;

import com.girbola.fileinfo.FileInfo;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CopyDryRunTest {

    @TempDir
    Path tempDirectory;

    @Test
    void reportsIdenticalExistingFileAsDuplicateWithoutModifyingWorkdir() throws IOException {
        Path source = Files.writeString(tempDirectory.resolve("source.jpg"), "same content");
        Path destination = Files.writeString(tempDirectory.resolve("photo.jpg"), "same content");
        FileInfo fileInfo = fileInfo(source, "photo.jpg");

        List<CopyDryRun.PreviewEntry> entries = CopyDryRun.inspect(List.of(fileInfo));

        assertEquals(CopyDryRun.Status.DUPLICATE, entries.get(0).status());
        assertEquals(destination.toString(), entries.get(0).destination());
        assertFalse(Files.exists(tempDirectory.resolve("photo_1.jpg")));
    }

    @Test
    void reportsRenameForExistingDifferentContentAndForCollisionsInInputBatch() throws IOException {
        Path existingSource = Files.writeString(tempDirectory.resolve("first.jpg"), "first");
        Files.writeString(tempDirectory.resolve("photo.jpg"), "existing");
        Path secondSource = Files.writeString(tempDirectory.resolve("second.jpg"), "second");
        FileInfo first = fileInfo(existingSource, "photo.jpg");
        FileInfo second = fileInfo(secondSource, "photo.jpg");

        List<CopyDryRun.PreviewEntry> entries = CopyDryRun.inspect(List.of(first, second));

        assertEquals(CopyDryRun.Status.RENAME, entries.get(0).status());
        assertEquals(tempDirectory.resolve("photo_1.jpg").toString(), entries.get(0).destination());
        assertEquals(CopyDryRun.Status.RENAME, entries.get(1).status());
        assertEquals(tempDirectory.resolve("photo_2.jpg").toString(), entries.get(1).destination());
        assertFalse(Files.exists(tempDirectory.resolve("photo_1.jpg")));
        assertFalse(Files.exists(tempDirectory.resolve("photo_2.jpg")));
    }

    private FileInfo fileInfo(Path source, String destinationName) {
        FileInfo fileInfo = new FileInfo(source.toString(), 1);
        fileInfo.setWorkDir(tempDirectory.toString() + File.separator);
        fileInfo.setDestination_Path(File.separator + destinationName);
        return fileInfo;
    }
}
