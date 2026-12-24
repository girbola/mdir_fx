package com.girbola.controllers.main.merge;

import com.girbola.controllers.main.tables.FolderInfoUtils;
import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.fileinfo.FileInfo;
import common.utils.FileUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

public class MergeMoveService {

    public record MoveResult(int movedFiles, int correctedDates, boolean stopped, List<String> errors) {
    }

    public Path createDestinationDirectory(Path destinationPath) throws IOException {
        return Files.createDirectories(destinationPath);
    }

    public MoveResult moveSelectedFiles(
            List<FolderInfo> sourceFolders,
            FolderInfo destinationFolder,
            String eventName,
            String locationName,
            String userName,
            Function<FileInfo, Path> destinationPathResolver,
            BooleanSupplier cancellationRequested) {
        if (destinationFolder.getFileInfoList() == null) {
            destinationFolder.setFileInfoList(new ArrayList<>());
        }

        int correctedDates = 0;
        for (FolderInfo sourceFolder : sourceFolders) {
            correctedDates += FolderInfoUtils.matchAndCorrectBadDates(sourceFolder, destinationFolder);
        }

        int movedFiles = 0;
        boolean stopped = false;
        List<String> errors = new ArrayList<>();

        for (FolderInfo sourceFolder : sourceFolders) {
            if (stopped) {
                break;
            }
            if (cancellationRequested.getAsBoolean()) {
                stopped = true;
                errors.add("Merge move was cancelled");
                break;
            }
            if (sourceFolder.getFileInfoList() == null) {
                continue;
            }

            Iterator<FileInfo> sourceFiles = sourceFolder.getFileInfoList().iterator();
            while (sourceFiles.hasNext()) {
                if (cancellationRequested.getAsBoolean()) {
                    stopped = true;
                    errors.add("Merge move was cancelled");
                    break;
                }

                FileInfo fileInfo = sourceFiles.next();
                String originalPath = fileInfo.getOrgPath();
                String originalEvent = fileInfo.getEvent();
                String originalLocation = fileInfo.getLocation();
                String originalUser = fileInfo.getUser();
                String originalDestination = fileInfo.getDestination_Path();
                String originalWorkDir = fileInfo.getWorkDir();
                String originalWorkDirSerial = fileInfo.getWorkDirDriveSerialNumber();
                Optional<Path> movedPath;
                try {
                    movedPath = moveFile(
                            fileInfo,
                            Path.of(destinationFolder.getFolderPath()),
                            eventName,
                            locationName,
                            userName,
                            destinationPathResolver);
                } catch (IOException e) {
                    restoreSourceMetadata(fileInfo, originalPath, originalEvent, originalLocation, originalUser,
                            originalDestination, originalWorkDir, originalWorkDirSerial);
                    errors.add("Cannot move " + originalPath + ": " + e.getMessage());
                    continue;
                }

                if (movedPath.isEmpty()) {
                    restoreSourceMetadata(fileInfo, originalPath, originalEvent, originalLocation, originalUser,
                            originalDestination, originalWorkDir, originalWorkDirSerial);
                    errors.add("Destination already contains a same-size file for " + originalPath);
                    stopped = true;
                    break;
                }

                Path path = movedPath.get();
                if (!Files.exists(path)) {
                    errors.add("Moved file does not exist at destination: " + path);
                    continue;
                }

                sourceFiles.remove();
                sourceFolder.setChanged(true);
                fileInfo.setOrgPath(path.toString());
                fileInfo.setEvent(eventName);
                fileInfo.setLocation(locationName);
                fileInfo.setUser(userName);
                fileInfo.setCopied(false);
                fileInfo.setFileHistories(FileUtils.updateFileHistories(
                        fileInfo, "Moved from: " + originalPath + " to: " + path));
                if (!destinationFolder.getFileInfoList().contains(fileInfo)) {
                    destinationFolder.getFileInfoList().add(fileInfo);
                }
                destinationFolder.setChanged(true);
                movedFiles++;
            }
        }

        return new MoveResult(movedFiles, correctedDates, stopped, List.copyOf(errors));
    }

    private void restoreSourceMetadata(
            FileInfo fileInfo, String originalPath, String originalEvent, String originalLocation, String originalUser,
            String originalDestination, String originalWorkDir, String originalWorkDirSerial) {
        fileInfo.setOrgPath(originalPath);
        fileInfo.setEvent(originalEvent);
        fileInfo.setLocation(originalLocation);
        fileInfo.setUser(originalUser);
        fileInfo.setDestination_Path(originalDestination);
        fileInfo.setWorkDir(originalWorkDir);
        fileInfo.setWorkDirDriveSerialNumber(originalWorkDirSerial);
    }

    public Optional<Path> moveFile(
            FileInfo fileInfo,
            Path destinationDirectory,
            String eventName,
            String locationName,
            String userName,
            Function<FileInfo, Path> destinationPathResolver) throws IOException {
        fileInfo.setEvent(eventName);
        fileInfo.setLocation(locationName);
        fileInfo.setUser(userName);

        Path destinationPath = Path.of(
                destinationDirectory.toString(),
                destinationPathResolver.apply(fileInfo).toString());
        Optional<Path> movedPath = moveFile(Path.of(fileInfo.getOrgPath()), destinationPath);
        movedPath.ifPresent(path -> fileInfo.setOrgPath(path.toString()));
        return movedPath;
    }

    public Optional<Path> moveFile(Path sourcePath, Path destinationPath) throws IOException {
        Files.createDirectories(destinationPath.getParent());

        if (Files.exists(destinationPath)) {
            if (Files.size(sourcePath) == Files.size(destinationPath)) {
                return Optional.empty();
            }
            destinationPath = findAvailableName(destinationPath);
        }

        return Optional.of(Files.move(sourcePath, destinationPath));
    }

    private Path findAvailableName(Path destinationPath) {
        String fileName = destinationPath.getFileName().toString();
        int extensionSeparator = fileName.lastIndexOf('.');
        String name = extensionSeparator > 0 ? fileName.substring(0, extensionSeparator) : fileName;
        String extension = extensionSeparator > 0 ? fileName.substring(extensionSeparator) : "";

        for (int suffix = 1; ; suffix++) {
            Path candidate = destinationPath.resolveSibling(name + "_" + suffix + extension);
            if (Files.notExists(candidate)) {
                return candidate;
            }
        }
    }
}
