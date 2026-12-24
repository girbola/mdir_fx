package com.girbola.controllers.main.merge;

import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.controllers.main.tables.tabletype.TableType;
import com.girbola.fileinfo.FileInfo;
import common.utils.FileUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MergeMoveWorkflowTest {

    @TempDir
    Path tempDir;

    private final MergeMoveWorkflow workflow = new MergeMoveWorkflow(
            new MergeMoveService(), destination -> { });

    @Test
    void movesMultipleSourcesIntoSelectedTableWithoutDeletingOtherFiles() throws IOException {
        Path firstDir = Files.createDirectory(tempDir.resolve("first"));
        Path secondDir = Files.createDirectory(tempDir.resolve("second"));
        Path destinationDir = Files.createDirectory(tempDir.resolve("destination"));
        Path firstPath = Files.writeString(firstDir.resolve("first.jpg"), "first");
        Path secondPath = Files.writeString(secondDir.resolve("second.jpg"), "second");
        Path database = Files.writeString(firstDir.resolve("mdir.db"), "database");
        Path unknown = Files.writeString(firstDir.resolve("unknown.dat"), "unknown");
        FileInfo firstFile = file(firstPath);
        FileInfo secondFile = file(secondPath);
        FolderInfo first = folder(firstDir, firstFile);
        FolderInfo second = folder(secondDir, secondFile);
        FolderInfo unselectedEmpty = folder(tempDir.resolve("unselected"));
        FolderInfo destination = folder(destinationDir);
        List<FolderInfo> sourceTable = new ArrayList<>(List.of(first, second, unselectedEmpty));
        List<FolderInfo> destinationTable = new ArrayList<>();

        MergeMoveWorkflow.Result result = execute(
                List.of(first, second), sourceTable, destinationTable, destination,
                info -> Path.of(Path.of(info.getOrgPath()).getFileName().toString()), () -> false);

        assertEquals(2, result.move().movedFiles());
        assertTrue(result.move().errors().isEmpty());
        assertEquals(List.of(first, second), result.removedSources());
        assertEquals(List.of(unselectedEmpty), sourceTable);
        assertEquals(List.of(destination), destinationTable);
        assertEquals(TableType.SORTED.getType(), destination.getTableType());
        assertEquals(List.of(firstFile, secondFile), destination.getFileInfoList());
        assertEquals(destinationDir.resolve("first.jpg").toString(), firstFile.getOrgPath());
        assertEquals(destinationDir.resolve("second.jpg").toString(), secondFile.getOrgPath());
        assertEquals("first", Files.readString(destinationDir.resolve("first.jpg")));
        assertEquals("second", Files.readString(destinationDir.resolve("second.jpg")));
        assertFalse(Files.exists(firstPath));
        assertFalse(Files.exists(secondPath));
        assertEquals("database", Files.readString(database));
        assertEquals("unknown", Files.readString(unknown));
    }

    @Test
    void mergesIntoExistingDestinationRowInsteadOfAddingAnother() throws IOException {
        Path sourceDir = Files.createDirectory(tempDir.resolve("source"));
        Path destinationDir = Files.createDirectory(tempDir.resolve("destination"));
        FileInfo moved = file(Files.writeString(sourceDir.resolve("new.jpg"), "new"));
        FileInfo existingFile = file(Files.writeString(destinationDir.resolve("existing.jpg"), "existing"));
        FolderInfo source = folder(sourceDir, moved);
        FolderInfo destination = folder(destinationDir, file(destinationDir.resolve("existing.jpg")));
        FolderInfo existing = folder(destinationDir, existingFile);
        List<FolderInfo> sourceTable = new ArrayList<>(List.of(source));
        List<FolderInfo> destinationTable = new ArrayList<>(List.of(existing));

        MergeMoveWorkflow.Result result = execute(
                List.of(source), sourceTable, destinationTable, destination,
                info -> Path.of("new.jpg"), () -> false);

        assertEquals(1, result.move().movedFiles());
        assertTrue(sourceTable.isEmpty());
        assertEquals(1, destinationTable.size());
        assertSame(existing, destinationTable.get(0));
        assertEquals(List.of(existingFile, moved), existing.getFileInfoList());
        assertEquals(2, existing.getFolderFiles());
    }

    @Test
    void movesBetweenFoldersInSameTable() throws IOException {
        Path sourceDir = Files.createDirectory(tempDir.resolve("source"));
        Path destinationDir = Files.createDirectory(tempDir.resolve("destination"));
        FileInfo sourceFile = file(Files.writeString(sourceDir.resolve("photo.jpg"), "photo"));
        FolderInfo source = folder(sourceDir, sourceFile);
        FolderInfo destination = folder(destinationDir);
        List<FolderInfo> table = new ArrayList<>(List.of(source));

        MergeMoveWorkflow.Result result = execute(
                List.of(source), table, table, destination, info -> Path.of("photo.jpg"), () -> false);

        assertEquals(1, result.move().movedFiles());
        assertEquals(List.of(source), result.removedSources());
        assertEquals(List.of(destination), table);
        assertEquals(List.of(sourceFile), destination.getFileInfoList());
        assertEquals("photo", Files.readString(destinationDir.resolve("photo.jpg")));
    }

    @Test
    void sameSizeConflictKeepsBothFilesAndSourceRow() throws IOException {
        Path sourceDir = Files.createDirectory(tempDir.resolve("source"));
        Path destinationDir = Files.createDirectory(tempDir.resolve("destination"));
        Path sourcePath = Files.writeString(sourceDir.resolve("photo.jpg"), "one!");
        Path destinationPath = Files.writeString(destinationDir.resolve("photo.jpg"), "two!");
        FileInfo sourceFile = file(sourcePath);
        sourceFile.setDestination_Path("old-destination");
        sourceFile.setWorkDir("old-work-dir");
        sourceFile.setWorkDirDriveSerialNumber("old-serial");
        FolderInfo source = folder(sourceDir, sourceFile);
        FolderInfo destination = folder(destinationDir);
        List<FolderInfo> sourceTable = new ArrayList<>(List.of(source));
        List<FolderInfo> destinationTable = new ArrayList<>();

        MergeMoveWorkflow.Result result = execute(
                List.of(source), sourceTable, destinationTable, destination,
                info -> {
                    info.setDestination_Path("new-destination");
                    info.setWorkDir("new-work-dir");
                    info.setWorkDirDriveSerialNumber("new-serial");
                    return Path.of("photo.jpg");
                }, () -> false);

        assertTrue(result.move().stopped());
        assertEquals(0, result.move().movedFiles());
        assertEquals(1, result.move().errors().size());
        assertTrue(result.removedSources().isEmpty());
        assertEquals(List.of(source), sourceTable);
        assertTrue(destinationTable.isEmpty());
        assertEquals(List.of(sourceFile), source.getFileInfoList());
        assertEquals("old-destination", sourceFile.getDestination_Path());
        assertEquals("old-work-dir", sourceFile.getWorkDir());
        assertEquals("old-serial", sourceFile.getWorkDirDriveSerialNumber());
        assertEquals("one!", Files.readString(sourcePath));
        assertEquals("two!", Files.readString(destinationPath));
    }

    @Test
    void scansDestinationBeforeMovingAndPreservesDifferentSizeConflict() throws IOException {
        Path sourceDir = Files.createDirectory(tempDir.resolve("source"));
        Path destinationDir = Files.createDirectory(tempDir.resolve("destination"));
        Path sourcePath = Files.writeString(sourceDir.resolve("photo.jpg"), "new content");
        Path destinationPath = Files.writeString(destinationDir.resolve("photo.jpg"), "old");
        FileInfo sourceFile = file(sourcePath);
        FileInfo existingFile = file(destinationPath);
        FolderInfo source = folder(sourceDir, sourceFile);
        FolderInfo destination = folder(destinationDir);
        List<FolderInfo> sourceTable = new ArrayList<>(List.of(source));
        List<FolderInfo> destinationTable = new ArrayList<>();
        MergeMoveWorkflow scanningWorkflow = new MergeMoveWorkflow(new MergeMoveService(),
                scanned -> scanned.getFileInfoList().add(existingFile));

        MergeMoveWorkflow.Result result = scanningWorkflow.execute(new MergeMoveWorkflow.Request(
                List.of(source), sourceTable, destinationTable, destination, TableType.SORTED.getType(),
                "", "", "", info -> Path.of("photo.jpg"), () -> false));

        Path renamed = destinationDir.resolve("photo_1.jpg");
        assertEquals(1, result.move().movedFiles());
        assertEquals(List.of(existingFile, sourceFile), destination.getFileInfoList());
        assertEquals(renamed.toString(), sourceFile.getOrgPath());
        assertEquals("old", Files.readString(destinationPath));
        assertEquals("new content", Files.readString(renamed));
        assertFalse(Files.exists(sourcePath));
    }

    @Test
    void failedMoveKeepsMissingEntryAndUpdatesPartiallyMovedSource() throws IOException {
        Path sourceDir = Files.createDirectory(tempDir.resolve("source"));
        Path destinationDir = Files.createDirectory(tempDir.resolve("destination"));
        Path missingPath = sourceDir.resolve("missing.jpg");
        Path goodPath = Files.writeString(sourceDir.resolve("good.jpg"), "good");
        FileInfo missing = file(missingPath);
        FileInfo good = file(goodPath);
        FolderInfo source = folder(sourceDir, missing, good);
        FolderInfo destination = folder(destinationDir);
        List<FolderInfo> sourceTable = new ArrayList<>(List.of(source));
        List<FolderInfo> destinationTable = new ArrayList<>();

        MergeMoveWorkflow.Result result = execute(
                List.of(source), sourceTable, destinationTable, destination,
                info -> Path.of(Path.of(info.getOrgPath()).getFileName().toString()), () -> false);

        assertEquals(1, result.move().movedFiles());
        assertEquals(1, result.move().errors().size());
        assertTrue(result.removedSources().isEmpty());
        assertEquals(List.of(source), sourceTable);
        assertEquals(List.of(missing), source.getFileInfoList());
        assertEquals(missingPath.toString(), missing.getOrgPath());
        assertEquals(1, source.getFolderFiles());
        assertEquals(List.of(good), destination.getFileInfoList());
        assertEquals("good", Files.readString(destinationDir.resolve("good.jpg")));
    }

    @Test
    void cancellationAfterFirstMovePreservesRemainingFileAndSourceRow() throws IOException {
        Path sourceDir = Files.createDirectory(tempDir.resolve("source"));
        Path destinationDir = Files.createDirectory(tempDir.resolve("destination"));
        Path firstPath = Files.writeString(sourceDir.resolve("first.jpg"), "first");
        Path secondPath = Files.writeString(sourceDir.resolve("second.jpg"), "second");
        FileInfo first = file(firstPath);
        FileInfo second = file(secondPath);
        FolderInfo source = folder(sourceDir, first, second);
        FolderInfo destination = folder(destinationDir);
        List<FolderInfo> sourceTable = new ArrayList<>(List.of(source));
        List<FolderInfo> destinationTable = new ArrayList<>();
        int[] checks = {0};

        MergeMoveWorkflow.Result result = execute(
                List.of(source), sourceTable, destinationTable, destination,
                info -> Path.of(Path.of(info.getOrgPath()).getFileName().toString()),
                () -> ++checks[0] >= 3);

        assertTrue(result.move().stopped());
        assertEquals(1, result.move().movedFiles());
        assertTrue(result.removedSources().isEmpty());
        assertEquals(List.of(source), sourceTable);
        assertEquals(List.of(second), source.getFileInfoList());
        assertEquals(List.of(first), destination.getFileInfoList());
        assertEquals("second", Files.readString(secondPath));
        assertEquals("first", Files.readString(destinationDir.resolve("first.jpg")));
    }

    @Test
    void productionFilenameResolverMovesInsideDestination() throws IOException {
        Path sourceDir = Files.createDirectory(tempDir.resolve("source"));
        Path destinationDir = Files.createDirectory(tempDir.resolve("destination"));
        Path sourcePath = Files.writeString(sourceDir.resolve("photo.jpg"), "photo");
        FileInfo sourceFile = file(sourcePath);
        sourceFile.setDate(1_700_000_000_000L);
        FolderInfo source = folder(sourceDir, sourceFile);
        FolderInfo destination = folder(destinationDir);

        MergeMoveWorkflow.Result result = execute(
                List.of(source), new ArrayList<>(List.of(source)), new ArrayList<>(), destination,
                info -> FileUtils.getFileNameDateWithEventAndLocation(info, destinationDir.toString()),
                () -> false);

        Path moved = Path.of(sourceFile.getOrgPath());
        assertEquals(1, result.move().movedFiles());
        assertTrue(moved.startsWith(destinationDir));
        assertEquals("photo", Files.readString(moved));
        assertFalse(Files.exists(sourcePath));
    }

    private MergeMoveWorkflow.Result execute(
            List<FolderInfo> sources, List<FolderInfo> sourceTable, List<FolderInfo> destinationTable,
            FolderInfo destination, Function<FileInfo, Path> resolver, BooleanSupplier cancelled) {
        return workflow.execute(new MergeMoveWorkflow.Request(
                sources, sourceTable, destinationTable, destination, TableType.SORTED.getType(),
                "event", "location", "user", resolver, cancelled));
    }

    private static FileInfo file(Path path) throws IOException {
        FileInfo file = new FileInfo();
        file.setOrgPath(path.toString());
        file.setSize(Files.exists(path) ? Files.size(path) : 0);
        file.setImage(true);
        return file;
    }

    private static FolderInfo folder(Path path, FileInfo... files) {
        FolderInfo folder = new FolderInfo(path);
        folder.setFileInfoList(new ArrayList<>(List.of(files)));
        return folder;
    }
}
