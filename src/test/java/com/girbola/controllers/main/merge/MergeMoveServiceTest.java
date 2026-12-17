package com.girbola.controllers.main.merge;

import com.girbola.fileinfo.FileInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MergeMoveServiceTest {

    @TempDir
    Path tempDir;

    private final MergeMoveService mergeMoveService = new MergeMoveService();

    @Test
    void createsNestedDestinationDirectory() throws IOException {
        Path destination = tempDir.resolve("one").resolve("two");

        assertEquals(destination, mergeMoveService.createDestinationDirectory(destination));
        assertTrue(Files.isDirectory(destination));
    }

    @Test
    void movesFileAndCreatesDestinationParents() throws IOException {
        Path source = Files.writeString(tempDir.resolve("source.txt"), "source");
        Path destination = tempDir.resolve("nested").resolve("destination.txt");

        Optional<Path> movedPath = mergeMoveService.moveFile(source, destination);

        assertEquals(Optional.of(destination), movedPath);
        assertFalse(Files.exists(source));
        assertEquals("source", Files.readString(destination));
    }

    @Test
    void renamesFileWhenDestinationExistsWithDifferentSize() throws IOException {
        Path source = Files.writeString(tempDir.resolve("source.txt"), "different size");
        Path destination = tempDir.resolve("destination.txt");
        Files.writeString(destination, "existing");

        Optional<Path> movedPath = mergeMoveService.moveFile(source, destination);

        Path renamedDestination = tempDir.resolve("destination_1.txt");
        assertEquals(Optional.of(renamedDestination), movedPath);
        assertFalse(Files.exists(source));
        assertEquals("different size", Files.readString(renamedDestination));
        assertEquals("existing", Files.readString(destination));
    }

    @Test
    void skipsFileWhenExistingDestinationHasSameSize() throws IOException {
        Path source = Files.writeString(tempDir.resolve("source.txt"), "same");
        Path destination = Files.writeString(tempDir.resolve("destination.txt"), "also");

        Optional<Path> movedPath = mergeMoveService.moveFile(source, destination);

        assertTrue(movedPath.isEmpty());
        assertTrue(Files.exists(source));
        assertEquals("also", Files.readString(destination));
    }

    @Test
    void appliesMetadataAndMovesUsingResolvedDestinationPath() throws IOException {
        Path source = Files.writeString(tempDir.resolve("source.txt"), "content");
        FileInfo fileInfo = new FileInfo();
        fileInfo.setOrgPath(source.toString());

        Optional<Path> movedPath = mergeMoveService.moveFile(
                fileInfo,
                tempDir.resolve("destination"),
                "event",
                "location",
                "user",
                info -> Path.of(info.getEvent(), info.getLocation(), info.getUser() + ".txt"));

        Path expectedPath = tempDir.resolve("destination").resolve("event").resolve("location").resolve("user.txt");
        assertEquals(Optional.of(expectedPath), movedPath);
        assertEquals("event", fileInfo.getEvent());
        assertEquals("location", fileInfo.getLocation());
        assertEquals("user", fileInfo.getUser());
        assertEquals(expectedPath.toString(), fileInfo.getOrgPath());
        assertEquals("content", Files.readString(expectedPath));
    }
}
