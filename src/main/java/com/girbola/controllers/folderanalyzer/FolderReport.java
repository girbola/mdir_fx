package com.girbola.controllers.folderanalyzer;

import java.util.List;
import java.util.Map;

public record FolderReport(
        String rootPath,
        List<AnalyzedFileInfo> items,
        long totalFiles,
        long totalFolders,
        long totalSizeBytes,
        Map<String, Long> extensionCounts,
        Map<String, Long> extensionSizes
) {}
