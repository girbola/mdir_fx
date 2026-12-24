package com.girbola.controllers.folderanalyzer;

import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class FolderAnalyzerService {

    public FolderReport analyze(Path root, boolean recursive) throws IOException {
        if (root == null || !Files.isDirectory(root)) {
            throw new IllegalArgumentException("Selected path is not a valid directory: " + root);
        }

        List<AnalyzedFileInfo> items = new ArrayList<>();
        Map<String, Long> extCounts = new HashMap<>();
        Map<String, Long> extSizes = new HashMap<>();
        final long[] totalFiles = {0};
        final long[] totalFolders = {0};
        final long[] totalSize = {0};

        int maxDepth = recursive ? Integer.MAX_VALUE : 1;

        Files.walkFileTree(root, EnumSet.noneOf(FileVisitOption.class), maxDepth, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (!dir.equals(root)) {
                    totalFolders[0]++;
                    String rel = root.relativize(dir).toString();
                    items.add(new AnalyzedFileInfo(
                            dir.getFileName().toString(),
                            rel,
                            true,
                            "",
                            0L,
                            attrs.lastModifiedTime()
                    ));
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                totalFiles[0]++;
                long size = attrs.size();
                totalSize[0] += size;

                String name = file.getFileName().toString();
                String ext = extractExtension(name);
                String rel = root.relativize(file).toString();

                items.add(new AnalyzedFileInfo(name, rel, false, ext, size, attrs.lastModifiedTime()));

                String extKey = ext.isEmpty() ? "(no ext)" : ext.toLowerCase(Locale.ROOT);
                extCounts.merge(extKey, 1L, Long::sum);
                extSizes.merge(extKey, size, Long::sum);

                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                // Skip unreadable files/folders gracefully
                return FileVisitResult.CONTINUE;
            }
        });

        items.sort(Comparator.comparing(AnalyzedFileInfo::getType).reversed()
                .thenComparing(AnalyzedFileInfo::getRelativePath, String.CASE_INSENSITIVE_ORDER));

        return new FolderReport(
                root.toAbsolutePath().normalize().toString(),
                items,
                totalFiles[0],
                totalFolders[0],
                totalSize[0],
                extCounts,
                extSizes
        );
    }

    private String extractExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot > 0 && lastDot < fileName.length() - 1) {
            return fileName.substring(lastDot + 1);
        }
        return "";
    }
}
