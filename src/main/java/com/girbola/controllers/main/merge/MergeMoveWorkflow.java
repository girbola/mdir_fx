package com.girbola.controllers.main.merge;

import com.girbola.controllers.main.tables.FolderInfoUtils;
import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.fileinfo.FileInfo;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

final class MergeMoveWorkflow {

    record Request(
            List<FolderInfo> sources,
            List<FolderInfo> sourceTable,
            List<FolderInfo> destinationTable,
            FolderInfo destination,
            String tableType,
            String event,
            String location,
            String user,
            Function<FileInfo, Path> destinationPathResolver,
            BooleanSupplier cancellationRequested) {
    }

    record Result(MergeMoveService.MoveResult move, List<FolderInfo> removedSources) {
    }

    private final MergeMoveService moveService;
    private final Consumer<FolderInfo> scanDestination;

    MergeMoveWorkflow(MergeMoveService moveService, Consumer<FolderInfo> scanDestination) {
        this.moveService = moveService;
        this.scanDestination = scanDestination;
    }

    Result execute(Request request) {
        FolderInfo destination = request.destination();
        destination.setTableType(request.tableType());
        scanDestination.accept(destination);

        List<FolderInfo> sources = request.sources().stream()
                .filter(source -> source.getFileInfoList() != null)
                .toList();
        MergeMoveService.MoveResult result = moveService.moveSelectedFiles(
                sources, destination, request.event(), request.location(), request.user(),
                request.destinationPathResolver(), request.cancellationRequested());

        List<FolderInfo> removedSources = new ArrayList<>();
        for (FolderInfo source : sources) {
            if (source.getFileInfoList().isEmpty()) {
                if (request.sourceTable().remove(source)) {
                    removedSources.add(source);
                }
            } else if (source.getChanged()) {
                FolderInfoUtils.calculateFolderInfoStatus(source);
            }
        }

        if (!destination.getFileInfoList().isEmpty()) {
            FolderInfoUtils.calculateFolderInfoStatus(destination);
            addDestination(request.destinationTable(), destination);
        }
        return new Result(result, List.copyOf(removedSources));
    }

    private void addDestination(List<FolderInfo> destinationTable, FolderInfo destination) {
        for (FolderInfo existing : destinationTable) {
            if (existing.getFolderPath().equals(destination.getFolderPath())) {
                if (existing == destination) {
                    return;
                }
                if (existing.getFileInfoList() == null) {
                    existing.setFileInfoList(new ArrayList<>());
                }
                for (FileInfo fileInfo : destination.getFileInfoList()) {
                    if (existing.getFileInfoList().stream().noneMatch(
                            current -> sameFilePath(current, fileInfo))) {
                        existing.getFileInfoList().add(fileInfo);
                    }
                }
                existing.setChanged(true);
                FolderInfoUtils.calculateFolderInfoStatus(existing);
                return;
            }
        }
        destinationTable.add(destination);
    }

    private boolean sameFilePath(FileInfo first, FileInfo second) {
        if (first == second) {
            return true;
        }
        String firstPath = first.getOrgPath();
        String secondPath = second.getOrgPath();
        return firstPath != null && !firstPath.isBlank()
                && secondPath != null && !secondPath.isBlank()
                && Path.of(firstPath).toAbsolutePath().normalize()
                        .equals(Path.of(secondPath).toAbsolutePath().normalize());
    }
}
