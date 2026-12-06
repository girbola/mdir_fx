package com.girbola.controllers.operate;

import com.girbola.fileinfo.FileInfo;
import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CopyDryRun {

    public enum Status {
        COPY,
        RENAME,
        DUPLICATE,
        INVALID
    }

    public record PreviewEntry(String source, String destination, Status status, String detail) {
    }

    private CopyDryRun() {
    }

    public static List<PreviewEntry> inspect(List<FileInfo> files) throws IOException {
        List<PreviewEntry> entries = new ArrayList<>();
        Map<Path, Path> plannedDestinations = new LinkedHashMap<>();

        for (FileInfo fileInfo : files) {
            String sourceText = fileInfo == null ? "" : fileInfo.getOrgPath();
            if (fileInfo == null || isBlank(sourceText) || isBlank(fileInfo.getWorkDir())
                    || isBlank(fileInfo.getDestination_Path())) {
                entries.add(new PreviewEntry(sourceText, "", Status.INVALID,
                        "Source, workdir, or destination path is missing."));
                continue;
            }

            try {
                Path source = Paths.get(sourceText);
                Path workDir = Paths.get(fileInfo.getWorkDir());
                if (!java.nio.file.Files.isDirectory(workDir)) {
                    entries.add(new PreviewEntry(sourceText, "", Status.INVALID,
                            "Workdir does not exist or is not a directory: " + workDir));
                    continue;
                }
                if (!java.nio.file.Files.isRegularFile(source)) {
                    entries.add(new PreviewEntry(sourceText, "", Status.INVALID,
                            "Source does not exist or is not a regular file."));
                    continue;
                }

                Path requestedDestination = Paths.get(fileInfo.getWorkDir() + fileInfo.getDestination_Path());
                Path plannedDestination = CopyHelper.resolveDestinationPath(
                        source, requestedDestination, plannedDestinations);

                if (plannedDestination == null) {
                    entries.add(new PreviewEntry(sourceText, requestedDestination.toString(), Status.DUPLICATE,
                            "Identical file already exists at the destination."));
                    continue;
                }

                Status status = plannedDestination.equals(requestedDestination) ? Status.COPY : Status.RENAME;
                String detail = status == Status.RENAME
                        ? "Destination exists with different content; will use the renamed path."
                        : "Ready to copy.";
                entries.add(new PreviewEntry(sourceText, plannedDestination.toString(), status, detail));
                plannedDestinations.put(plannedDestination.toAbsolutePath().normalize(), source);
            } catch (InvalidPathException e) {
                entries.add(new PreviewEntry(sourceText, "", Status.INVALID, "Invalid path: " + e.getMessage()));
            }
        }

        return List.copyOf(entries);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
