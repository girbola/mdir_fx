package com.girbola.controllers.main.merge;

import com.girbola.fileinfo.FileInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Function;

public class MergeMoveService {

    public Path createDestinationDirectory(Path destinationPath) throws IOException {
        return Files.createDirectories(destinationPath);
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
