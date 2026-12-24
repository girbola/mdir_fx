package com.girbola.controllers.folderanalyzer;

import java.nio.file.attribute.FileTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class AnalyzedFileInfo {
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private final String name;
    private final String relativePath;
    private final String type; // File or Folder
    private final String extension;
    private final long sizeBytes;
    private final String lastModified;

    public AnalyzedFileInfo(String name, String relativePath, boolean isDirectory, String extension,
                            long sizeBytes, FileTime lastModifiedTime) {
        this.name = name;
        this.relativePath = relativePath;
        this.type = isDirectory ? "Folder" : "File";
        this.extension = isDirectory ? "-" : (extension.isEmpty() ? "(no ext)" : extension);
        this.sizeBytes = sizeBytes;
        this.lastModified = lastModifiedTime != null ? FORMATTER.format(lastModifiedTime.toInstant()) : "-";
    }

    public String getName() {
        return name;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public String getType() {
        return type;
    }

    public String getExtension() {
        return extension;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getFormattedSize() {
        return formatBytes(sizeBytes);
    }

    public String getLastModified() {
        return lastModified;
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        String[] units = {"KB", "MB", "GB", "TB"};
        double value = bytes;
        int unitIndex = -1;
        while (value >= 1024 && unitIndex < units.length - 1) {
            value /= 1024.0;
            unitIndex++;
        }
        return String.format("%.2f %s", value, units[unitIndex]);
    }
}
