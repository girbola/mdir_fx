package com.girbola.utils.folderscanner;

import com.girbola.Main;
import com.girbola.configuration.ConfigurationUtils;
import com.girbola.controllers.folderscanner.ModelFolderScanner;
import com.girbola.controllers.folderscanner.SelectedFolder;
import com.girbola.controllers.main.ModelMain;
import com.girbola.controllers.main.tables.FolderInfoUtils;
import com.girbola.controllers.main.tables.TableUtils;
import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.controllers.main.tables.tabletype.TableType;
import com.girbola.controllers.loading.LoadingProcessTask;
import com.girbola.drive.DriveInfo;
import com.girbola.fileinfo.FileInfo;
import com.girbola.messages.Messages;
import com.girbola.messages.customdialogs.DisconnectedDrivesDialog;
import com.girbola.persistence.folderinfo.FolderInfoDao;
import com.girbola.utils.FileInfoUtils;
import common.utils.FileUtils;
import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.TableView;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static com.girbola.controllers.main.tables.TableUtils.resolveTableTypeByPath;

public final class SelectedFoldersScanUtils {

    private final ModelMain modelMain;
    private final ModelFolderScanner modelFolderScanner;
    private final LoadingProcessTask loadingProcessTask;
    private final TableView<SelectedFolder> selectedFolderTableView;

    private SelectedFoldersScanUtils(
            ModelMain modelMain,
            ModelFolderScanner modelFolderScanner,
            LoadingProcessTask loadingProcessTask,
            TableView<SelectedFolder> selectedFolderTableView) {
        this.modelMain = modelMain;
        this.modelFolderScanner = modelFolderScanner;
        this.loadingProcessTask = loadingProcessTask;
        this.selectedFolderTableView = selectedFolderTableView;
    }

    public static Task<List<FolderInfo>> createScanTask(
            ModelMain modelMain,
            ModelFolderScanner modelFolderScanner,
            LoadingProcessTask loadingProcessTask,
            TableView<SelectedFolder> selectedFolderTableView) {
        return new SelectedFoldersScanUtils(
                modelMain, modelFolderScanner, loadingProcessTask, selectedFolderTableView).createScanTask();
    }

    private Task<List<FolderInfo>> createScanTask() {
        return new Task<>() {
            @Override
            protected List<FolderInfo> call() throws Exception {
                Messages.sprintf("createScanTask start");
                List<FolderInfo> folderInfos = new ArrayList<>();
                Consumer<String> status = message -> {
                    updateMessage(message);
                    loadingProcessTask.updateTextArea(message);
                };

                status.accept("Scanning folders...");
                ScanBuckets buckets = collectScanBuckets();

                status.accept("Iterating through media files...");
                processRemovedFolders(buckets.removedList);
                processNewFolders(buckets.newLists, buckets.updateLists, folderInfos, status);

                status.accept("Iterating through existing table media files...");
                processUpdatedFolders(buckets.updateLists);

                return folderInfos;
            }

            @Override
            protected void succeeded() {
                super.succeeded();
                updateMessage("Finished scanning folders. Adding new media files to tables...");
                loadingProcessTask.updateTextArea("Finished scanning folders. Adding new media files to tables...");

                addNewFolderInfosToTables(getValue());

                ConfigurationUtils.saveTablesToConfigurationDatabase(modelMain, loadingProcessTask, true);
                updateMessage("Finished scanning folders. Saving tables to configuration");
                loadingProcessTask.updateTextArea("Finished scanning folders. Saving tables to configuration");
            }

            @Override
            protected void failed() {
                super.failed();
                Throwable exception = getException();
                Messages.sprintfError("Folder scanning failed: " + exception.getMessage());
                updateMessage("Folder scanning failed: " + exception.getMessage());
                loadingProcessTask.closeStage();
                exception.printStackTrace();
            }

            @Override
            protected void cancelled() {
                super.cancelled();
                Messages.sprintf("Folder scanningn cancelled");
                loadingProcessTask.closeStage();
            }
        };
    }

    private ScanBuckets collectScanBuckets() throws Exception {
        List<Path> newLists = new ArrayList<>();
        List<Path> updateLists = new ArrayList<>();
        List<Path> notConnected = new ArrayList<>();
        List<Path> removedList = new ArrayList<>();

        Messages.sprintf("collectScanBuckets() selectedFolders size: "
                + modelMain.getSelectedFolders().getSelectedFolderScanner_obs().size());

        for (SelectedFolder selectedFolder : modelMain.getSelectedFolders().getSelectedFolderScanner_obs()) {
            Messages.sprintf("##########getSelectedFolderScanner_obs folder: " + selectedFolder.getFolder()
                    + " isSelected: " + selectedFolder.isSelected());

            Path resolvedPath = resolveSelectedFolderPathBySerial(selectedFolder);
            selectedFolder.setConnected(resolvedPath != null);

            if (selectedFolder.isSelected() && !selectedFolder.isIgnored()) {
                if (resolvedPath != null) {
                    addScanTargetsForFolder(selectedFolder, resolvedPath, newLists, updateLists);
                } else {
                    notConnected.add(Paths.get(selectedFolder.getFolder()));
                }
            } else {
                Messages.sprintf("added to removedList: " + selectedFolder.getFolder());
                removedList.add(Paths.get(selectedFolder.getFolder()));
            }
        }

        return new ScanBuckets(newLists, updateLists, notConnected, removedList);
    }

    private void addScanTargetsForFolder(
            SelectedFolder selectedFolder, Path resolvedPath, List<Path> newLists, List<Path> updateLists)
            throws Exception {
        if (hasInIgnoredListMain(Main.conf.getIgnoredFoldersScanList(), selectedFolder.getFolder())) {
            return;
        }

        List<Path> subFolders = FolderScanner.scanFolders(resolvedPath);
        for (Path subFolder : subFolders) {
            Messages.sprintf("---***SELECTED folder to scan: " + subFolder);
            if (!TableUtils.checkTableDuplicates(modelMain.tables(), subFolder)) {
                newLists.add(subFolder);
                Messages.sprintf("##########newLists Selected folder to scan: " + subFolder);
            } else {
                updateLists.add(subFolder);
                Messages.sprintf("##########updateLists Selected folder to scan: " + subFolder);
            }
        }
    }

    private boolean hasInIgnoredListMain(ObservableList<Path> ignoredList, String path) {
        for (Path ignored : ignoredList) {
            if (ignored.toString().equals(path)) {
                return true;
            }
        }
        return false;
    }

    private void processRemovedFolders(List<Path> removedList) {
        for (Path path : removedList) {
            Messages.sprintf("##########removedList Selected folder to scan: " + path);
            TableUtils.removeFolderFromTables(modelMain.tables(), path);
        }
    }

    private void processNewFolders(
            List<Path> newLists, List<Path> updateLists, List<FolderInfo> folderInfos, Consumer<String> status) {
        for (Path path : newLists) {
            status.accept("Iterating through media files...: " + path.getFileName() + "\n");
            Messages.sprintf("#### FOLDER IS NEW and SELECTED: " + path);

            TableType tableType = resolveTableTypeByPath(path);
            Messages.sprintf("#### FOLDER IS NEW and SELECTED: " + path + " tableType: " + tableType);
            FolderInfo folderInfo = FolderInfoDao.loadFolderInfo(path);
            if (folderInfo == null) {
                folderInfo = new FolderInfo(path);
                folderInfo.setTableType(tableType.getType());

                List<FileInfo> fileInfoList = FileInfoUtils.createFileInfo_list(folderInfo);
                if (fileInfoList != null && !fileInfoList.isEmpty()) {
                    folderInfo.setFileInfoList(fileInfoList);
                    FolderInfoUtils.calculateFolderInfoStatus(folderInfo);
                    folderInfo.setChanged(true);
                    Main.setChanged(true);
                    folderInfos.add(folderInfo);
                }
            } else {
                boolean added = modelMain.tables().addToTable(folderInfo);
                if (added) {
                    updateLists.add(path);
                }
            }
        }
    }

    private void processUpdatedFolders(List<Path> updateLists) throws Exception {
        for (Path updateFile : updateLists) {
            Messages.sprintf("##########updateLists Selected folder to scan: " + updateFile);
            if (Main.getProcessCancelled()) {
                Messages.sprintf("processUpdatedFolders cancelled");
                return;
            }
            FolderInfo folderInfo = TableUtils.findTableValues(updateFile, modelMain.tables());

            Messages.sprintf("##########updateLists folderInfo: " + folderInfo);
            if (folderInfo != null && folderInfo.getFileInfoList() != null
                    && !folderInfo.getFileInfoList().isEmpty()) {
                List<FileInfo> existsFileInfos = new ArrayList<>();
                List<FileInfo> fileInfoList = folderInfo.getFileInfoList();
                List<Path> currentFolderMediaFilesOnly =
                        FileUtils.getCurrentFolderMediaFilesOnly(updateFile, FileUtils.filter_directories);

                Iterator<Path> mediaFiles = currentFolderMediaFilesOnly.iterator();
                while (mediaFiles.hasNext()) {
                    if (Main.getProcessCancelled()) {
                        Messages.sprintf("processUpdatedFolders cancelled");
                        return;
                    }
                    Path currentFile = mediaFiles.next();
                    Optional<FileInfo> fileInfo = FileInfoUtils.findFileInfo(currentFile, fileInfoList);
                    if (fileInfo != null && fileInfo.isPresent()) {
                        existsFileInfos.add(fileInfo.get());
                    } else {
                        FileInfo newFileInfo = FileInfoUtils.createFileInfo(currentFile);
                        if (newFileInfo != null) {
                            existsFileInfos.add(newFileInfo);
                            folderInfo.setChanged(true);
                            Messages.sprintf("[DEBUG] FileInfo - adding new: " + currentFile);
                        } else {
                            Messages.sprintfError("Could not create fileinfo: " + currentFile);
                        }
                    }
                }
            } else {
                Messages.sprintfError("Cannot find correct folderinfo: " + updateFile);
            }
        }
    }

    private void addNewFolderInfosToTables(List<FolderInfo> newFolderInfos) {
        for (FolderInfo newFolderInfo : newFolderInfos) {
            String tableType = newFolderInfo.getTableType();
            if (tableType.equals(TableType.SORTIT.getType())) {
                modelMain.tables().getSortIt_table().getItems().add(newFolderInfo);
            } else if (tableType.equals(TableType.SORTED.getType())) {
                modelMain.tables().getSorted_table().getItems().add(newFolderInfo);
            } else if (tableType.equals(TableType.ASITIS.getType())) {
                modelMain.tables().getAsItIs_table().getItems().add(newFolderInfo);
            }
        }
    }

    private void notifyDisconnectedIfNeeded(List<Path> notConnected) {
        if (!notConnected.isEmpty()) {
            List<Path> disconnectedPaths = new ArrayList<>(new LinkedHashSet<>(notConnected));
            Platform.runLater(() -> showDisconnectedDrivesDialog(disconnectedPaths));
        }
    }

    private void showDisconnectedDrivesDialog(List<Path> missingPaths) {
        if (missingPaths == null || missingPaths.isEmpty()) {
            return;
        }

        DisconnectedDrivesDialog dialog =
                new DisconnectedDrivesDialog(missingPaths, modelFolderScanner.getScanDrives());
        dialog.showAndWait().ifPresent(response -> {
            if (response.getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                List<Path> stillMissing = rescanAndCollectDisconnectedPaths();
                if (!stillMissing.isEmpty()) {
                    showDisconnectedDrivesDialog(stillMissing);
                }
            }
        });
    }

    private List<Path> rescanAndCollectDisconnectedPaths() {
        if (modelFolderScanner != null && modelFolderScanner.getScanDrives() != null) {
            modelFolderScanner.getScanDrives().restart();
        }
        if (modelMain != null && modelMain.getMonitorExternalDriveConnectivity() != null) {
            modelMain.getMonitorExternalDriveConnectivity().restart();
        }
        return refreshConnectivityAndCollectDisconnectedPaths();
    }

    private List<Path> refreshConnectivityAndCollectDisconnectedPaths() {
        List<Path> disconnected = new ArrayList<>();
        for (SelectedFolder selectedFolder : modelMain.getSelectedFolders().getSelectedFolderScanner_obs()) {
            if (!selectedFolder.isSelected() || selectedFolder.isIgnored()) {
                continue;
            }

            Path resolvedPath = resolveSelectedFolderPathBySerial(selectedFolder);
            selectedFolder.setConnected(resolvedPath != null);
            if (resolvedPath == null) {
                disconnected.add(Paths.get(selectedFolder.getFolder()));
            }
        }

        if (selectedFolderTableView != null) {
            selectedFolderTableView.refresh();
        }
        return new ArrayList<>(new LinkedHashSet<>(disconnected));
    }

    private Path resolveSelectedFolderPathBySerial(SelectedFolder selectedFolder) {
        Path currentPath = Paths.get(selectedFolder.getFolder());
        if (Files.exists(currentPath)) {
            return currentPath;
        }

        String serial = selectedFolder.getDriveSerialNumber();
        if (serial == null || serial.isBlank()) {
            return null;
        }

        Path oldRoot = currentPath.getRoot();
        if (oldRoot == null) {
            return null;
        }

        Path relativePath;
        try {
            relativePath = oldRoot.relativize(currentPath);
        } catch (IllegalArgumentException ex) {
            return null;
        }

        for (DriveInfo driveInfo : modelMain.driveInfos()) {
            if (!driveInfo.isConnected() || !matchesDriveIdentity(serial, driveInfo)) {
                continue;
            }

            Path candidate = Paths.get(driveInfo.getDrivePath()).resolve(relativePath).normalize();
            if (Files.exists(candidate) && !oldRoot.toString().equalsIgnoreCase(driveInfo.getDrivePath())) {
                if (askUserForDriveRemapApproval(selectedFolder.getFolder(), candidate.toString())) {
                    selectedFolder.setFolder(candidate.toString());
                    return candidate;
                }
                return null;
            }
        }
        return null;
    }

    private boolean matchesDriveIdentity(String selectedIdentity, DriveInfo driveInfo) {
        if (selectedIdentity == null || selectedIdentity.isBlank() || driveInfo == null) {
            return false;
        }
        return selectedIdentity.equals(Objects.toString(driveInfo.getIdentifier(), "").trim())
                || selectedIdentity.equals(Objects.toString(driveInfo.getPartitionUuid(), "").trim())
                || selectedIdentity.equals(Objects.toString(driveInfo.getPartitionIdentification(), "").trim())
                || selectedIdentity.equals(Objects.toString(driveInfo.getSerial(), "").trim());
    }

    private boolean askUserForDriveRemapApproval(String oldPath, String newPath) {
        AtomicReference<Boolean> userApproved = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);

        Platform.runLater(() -> {
            String message = String.format(
                    "Drive location has changed:\n\nFrom: %s\nTo:   %s\n\nDo you want to use the new location?",
                    oldPath, newPath);

            javafx.scene.control.Alert alert =
                    new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION);
            alert.setTitle("Drive Location Changed");
            alert.setHeaderText("Folder Location Remapped");
            alert.setContentText(message);

            Optional<javafx.scene.control.ButtonType> result = alert.showAndWait();
            userApproved.set(result.isPresent() && result.get() == javafx.scene.control.ButtonType.OK);
            latch.countDown();
        });

        try {
            latch.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
        return Boolean.TRUE.equals(userApproved.get());
    }

    private static final class ScanBuckets {
        private final List<Path> newLists;
        private final List<Path> updateLists;
        private final List<Path> notConnected;
        private final List<Path> removedList;

        private ScanBuckets(List<Path> newLists, List<Path> updateLists, List<Path> notConnected, List<Path> removedList) {
            this.newLists = newLists;
            this.updateLists = updateLists;
            this.notConnected = notConnected;
            this.removedList = removedList;
        }
    }
}
