package com.girbola.controllers.main.merge;

import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.fileinfo.FileInfo;
import com.girbola.utils.FileInfoUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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

    @Test
    void movesSelectedFilesAndUpdatesSourceAndDestinationFolderLists() throws IOException {
        Path sourcePath = Files.writeString(tempDir.resolve("source.txt"), "content");
        Path destinationPath = Files.createDirectory(tempDir.resolve("destination"));
        FileInfo sourceFile = new FileInfo();
        sourceFile.setOrgPath(sourcePath.toString());
        sourceFile.setSize(Files.size(sourcePath));
        sourceFile.setFileHistories(List.of("original history"));
        FolderInfo sourceFolder = folder(tempDir.resolve("source-folder"), sourceFile);
        FolderInfo destinationFolder = folder(destinationPath);

        MergeMoveService.MoveResult result = mergeMoveService.moveSelectedFiles(
                List.of(sourceFolder),
                destinationFolder,
                "event",
                "location",
                "user",
                fileInfo -> Path.of("moved.txt"),
                () -> false);

        Path movedPath = destinationPath.resolve("moved.txt");
        assertEquals(1, result.movedFiles());
        assertEquals(0, result.correctedDates());
        assertFalse(result.stopped());
        assertTrue(result.errors().isEmpty());
        assertTrue(sourceFolder.getFileInfoList().isEmpty());
        assertEquals(List.of(sourceFile), destinationFolder.getFileInfoList());
        assertEquals(movedPath.toString(), sourceFile.getOrgPath());
        assertEquals("original history", sourceFile.getFileHistories().get(0));
        assertEquals(2, sourceFile.getFileHistories().size());
        assertTrue(sourceFile.getFileHistories().stream()
                .anyMatch(history -> history.contains(sourcePath.toString())
                        && history.contains(movedPath.toString())));
    }

    @Test
    void correctsBadSourceDateBeforeMovingWhenUniqueSameSizeDestinationMatchExists() throws IOException {
        Path sourcePath = Files.writeString(tempDir.resolve("source.jpg"), "same-content");
        Path destinationPath = Files.createDirectory(tempDir.resolve("destination"));
        long correctedDate = 1_700_000_000_000L;

        FileInfo sourceFile = new FileInfo();
        sourceFile.setOrgPath(sourcePath.toString());
        sourceFile.setSize(Files.size(sourcePath));
        FileInfoUtils.setBad(sourceFile);
        FolderInfo sourceFolder = folder(tempDir.resolve("source-folder"), sourceFile);

        FileInfo matchedDestinationFile = new FileInfo();
        matchedDestinationFile.setSize(sourceFile.getSize());
        matchedDestinationFile.setDate(correctedDate);
        matchedDestinationFile.setGood(true);
        matchedDestinationFile.setConfirmed(true);
        FolderInfo destinationFolder = folder(destinationPath, matchedDestinationFile);

        MergeMoveService.MoveResult result = mergeMoveService.moveSelectedFiles(
                List.of(sourceFolder),
                destinationFolder,
                "event",
                "location",
                "user",
                fileInfo -> Path.of("moved-" + fileInfo.getDate() + ".jpg"),
                () -> false);

        assertEquals(1, result.correctedDates());
        assertEquals(1, result.movedFiles());
        assertEquals(correctedDate, sourceFile.getDate());
        assertTrue(sourceFile.isConfirmed());
        assertEquals(0, sourceFolder.getFileInfoList().size());
        assertTrue(Files.exists(destinationPath.resolve("moved-" + correctedDate + ".jpg")));
    }

    @Test
    void stopsBeforeMovingFilesWhenCancellationIsRequested() throws IOException {
        Path sourcePath = Files.writeString(tempDir.resolve("source.txt"), "content");
        Path destinationPath = Files.createDirectory(tempDir.resolve("destination"));
        FileInfo sourceFile = new FileInfo();
        sourceFile.setOrgPath(sourcePath.toString());
        FolderInfo sourceFolder = folder(tempDir.resolve("source-folder"), sourceFile);
        FolderInfo destinationFolder = folder(destinationPath);

        MergeMoveService.MoveResult result = mergeMoveService.moveSelectedFiles(
                List.of(sourceFolder),
                destinationFolder,
                "",
                "",
                "",
                fileInfo -> Path.of("moved.txt"),
                () -> true);

        assertTrue(result.stopped());
        assertEquals(0, result.movedFiles());
        assertEquals(List.of(sourceFile), sourceFolder.getFileInfoList());
        assertTrue(Files.exists(sourcePath));
        assertTrue(destinationFolder.getFileInfoList().isEmpty());
    }

    @Test
    void movesFilesFromMultipleSourceFolders() throws IOException {
        Path firstSourcePath = Files.writeString(tempDir.resolve("first.txt"), "first");
        Path secondSourcePath = Files.writeString(tempDir.resolve("second.txt"), "second");
        Path destinationPath = Files.createDirectory(tempDir.resolve("destination"));
        FileInfo firstFile = fileInfo(firstSourcePath);
        FileInfo secondFile = fileInfo(secondSourcePath);
        FolderInfo firstSource = folder(tempDir.resolve("first-folder"), firstFile);
        FolderInfo secondSource = folder(tempDir.resolve("second-folder"), secondFile);
        FolderInfo destination = folder(destinationPath);

        MergeMoveService.MoveResult result = mergeMoveService.moveSelectedFiles(
                List.of(firstSource, secondSource),
                destination,
                "event",
                "location",
                "user",
                fileInfo -> Path.of(Path.of(fileInfo.getOrgPath()).getFileName().toString()),
                () -> false);

        assertEquals(2, result.movedFiles());
        assertTrue(result.errors().isEmpty());
        assertTrue(firstSource.getFileInfoList().isEmpty());
        assertTrue(secondSource.getFileInfoList().isEmpty());
        assertEquals(2, destination.getFileInfoList().size());
        assertFalse(Files.exists(firstSourcePath));
        assertFalse(Files.exists(secondSourcePath));
        assertTrue(Files.exists(destinationPath.resolve("first.txt")));
        assertTrue(Files.exists(destinationPath.resolve("second.txt")));
    }

    @Test
    void continuesAfterIoFailureAndMovesLaterFiles() throws IOException {
        Path missingSourcePath = tempDir.resolve("missing.txt");
        Path validSourcePath = Files.writeString(tempDir.resolve("valid.txt"), "valid");
        Path destinationPath = Files.createDirectory(tempDir.resolve("destination"));
        FileInfo missingFile = fileInfo(missingSourcePath);
        missingFile.setEvent("original-event");
        missingFile.setLocation("original-location");
        missingFile.setUser("original-user");
        FileInfo validFile = fileInfo(validSourcePath);
        FolderInfo source = folder(tempDir.resolve("source-folder"), missingFile, validFile);
        FolderInfo destination = folder(destinationPath);

        MergeMoveService.MoveResult result = mergeMoveService.moveSelectedFiles(
                List.of(source),
                destination,
                "new-event",
                "new-location",
                "new-user",
                fileInfo -> Path.of(Path.of(fileInfo.getOrgPath()).getFileName().toString()),
                () -> false);

        assertEquals(1, result.movedFiles());
        assertFalse(result.stopped());
        assertEquals(1, result.errors().size());
        assertTrue(result.errors().get(0).contains(missingSourcePath.toString()));
        assertEquals(List.of(missingFile), source.getFileInfoList());
        assertEquals(List.of(validFile), destination.getFileInfoList());
        assertEquals("original-event", missingFile.getEvent());
        assertEquals("original-location", missingFile.getLocation());
        assertEquals("original-user", missingFile.getUser());
        assertTrue(Files.exists(validSourcePath.resolveSibling("destination").resolve("valid.txt")));
    }

    @Test
    void stopsOnSameSizeDestinationConflictAndKeepsSourceUnchanged() throws IOException {
        Path sourcePath = Files.writeString(tempDir.resolve("source.txt"), "same");
        Path destinationPath = Files.createDirectory(tempDir.resolve("destination"));
        Files.writeString(destinationPath.resolve("same.txt"), "also");
        FileInfo sourceFile = fileInfo(sourcePath);
        sourceFile.setEvent("old-event");
        sourceFile.setLocation("old-location");
        sourceFile.setUser("old-user");
        FolderInfo source = folder(tempDir.resolve("source-folder"), sourceFile);
        FolderInfo destination = folder(destinationPath);

        MergeMoveService.MoveResult result = mergeMoveService.moveSelectedFiles(
                List.of(source),
                destination,
                "new-event",
                "new-location",
                "new-user",
                fileInfo -> Path.of("same.txt"),
                () -> false);

        assertTrue(result.stopped());
        assertEquals(0, result.movedFiles());
        assertEquals(1, result.errors().size());
        assertEquals(List.of(sourceFile), source.getFileInfoList());
        assertTrue(destination.getFileInfoList().isEmpty());
        assertTrue(Files.exists(sourcePath));
        assertEquals(sourcePath.toString(), sourceFile.getOrgPath());
        assertEquals("old-event", sourceFile.getEvent());
        assertEquals("old-location", sourceFile.getLocation());
        assertEquals("old-user", sourceFile.getUser());
    }

    @Test
    void usesNextAvailableSuffixWhenMultipleDestinationNamesAlreadyExist() throws IOException {
        Path sourcePath = Files.writeString(tempDir.resolve("source.txt"), "source content");
        Path destinationPath = Files.createDirectory(tempDir.resolve("destination"));
        Files.writeString(destinationPath.resolve("file.txt"), "first");
        Files.writeString(destinationPath.resolve("file_1.txt"), "second");

        Optional<Path> movedPath = mergeMoveService.moveFile(
                sourcePath, destinationPath.resolve("file.txt"));

        Path expectedPath = destinationPath.resolve("file_2.txt");
        assertEquals(Optional.of(expectedPath), movedPath);
        assertFalse(Files.exists(sourcePath));
        assertEquals("source content", Files.readString(expectedPath));
        assertEquals("first", Files.readString(destinationPath.resolve("file.txt")));
        assertEquals("second", Files.readString(destinationPath.resolve("file_1.txt")));
    }

    @Test
    void cancellationAfterFirstMovePreservesUnprocessedFiles() throws IOException {
        Path firstSourcePath = Files.writeString(tempDir.resolve("first.txt"), "first");
        Path secondSourcePath = Files.writeString(tempDir.resolve("second.txt"), "second");
        Path destinationPath = Files.createDirectory(tempDir.resolve("destination"));
        FileInfo firstFile = fileInfo(firstSourcePath);
        FileInfo secondFile = fileInfo(secondSourcePath);
        FolderInfo source = folder(tempDir.resolve("source-folder"), firstFile, secondFile);
        FolderInfo destination = folder(destinationPath);
        int[] cancellationChecks = {0};

        MergeMoveService.MoveResult result = mergeMoveService.moveSelectedFiles(
                List.of(source),
                destination,
                "",
                "",
                "",
                fileInfo -> Path.of(Path.of(fileInfo.getOrgPath()).getFileName().toString()),
                () -> ++cancellationChecks[0] >= 3);

        assertTrue(result.stopped());
        assertEquals(1, result.movedFiles());
        assertTrue(Files.exists(destinationPath.resolve("first.txt")));
        assertFalse(Files.exists(firstSourcePath));
        assertTrue(Files.exists(secondSourcePath));
        assertEquals(List.of(secondFile), source.getFileInfoList());
        assertEquals(List.of(firstFile), destination.getFileInfoList());
    }

    @Test
    void skipsNullSourceListsAndContinuesWithRemainingFolders() throws IOException {
        Path sourcePath = Files.writeString(tempDir.resolve("source.txt"), "source");
        Path destinationPath = Files.createDirectory(tempDir.resolve("destination"));
        FolderInfo sourceWithoutList = folder(tempDir.resolve("empty"));
        sourceWithoutList.setFileInfoList(null);
        FileInfo sourceFile = fileInfo(sourcePath);
        FolderInfo sourceWithFile = folder(tempDir.resolve("source-folder"), sourceFile);
        FolderInfo destination = folder(destinationPath);

        MergeMoveService.MoveResult result = mergeMoveService.moveSelectedFiles(
                List.of(sourceWithoutList, sourceWithFile),
                destination,
                "",
                "",
                "",
                fileInfo -> Path.of("source.txt"),
                () -> false);

        assertEquals(1, result.movedFiles());
        assertFalse(result.stopped());
        assertEquals(List.of(sourceFile), destination.getFileInfoList());
        assertTrue(sourceWithFile.getFileInfoList().isEmpty());
        assertTrue(result.errors().isEmpty());
    }

    private static FileInfo fileInfo(Path path) throws IOException {
        FileInfo fileInfo = new FileInfo();
        fileInfo.setOrgPath(path.toString());
        fileInfo.setSize(Files.exists(path) ? Files.size(path) : 0);
        return fileInfo;
    }

    private static FolderInfo folder(Path path, FileInfo... files) {
        FolderInfo folder = new FolderInfo(path);
        folder.setFileInfoList(new ArrayList<>(List.of(files)));
        return folder;
    }
}
