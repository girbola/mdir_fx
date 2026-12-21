package com.girbola.controllers.folderscanner;

import com.girbola.Main;
import com.girbola.concurrency.ConcurrencyUtils;
import com.girbola.controllers.folderscanner.folderpicker.SelectionPropagation;
import com.girbola.controllers.loading.LoadingProcessTask;
import com.girbola.controllers.main.ModelMain;
import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.dialogs.Dialogs;
import com.girbola.messages.Messages;
import com.girbola.persistence.selectedfolderinfo.SelectedFolderInfoDao;
import com.girbola.utils.folderscanner.SelectedFoldersScanUtils;
import common.utils.FileUtils;
import java.io.File;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.DirectoryChooser;
import javafx.util.Callback;

import static com.girbola.Main.bundle;
import static com.girbola.messages.Messages.sprintf;

public class SelectedFoldersController {

    private final String ERROR = SelectedFoldersController.class.getName();

    private ModelMain modelMain;
    private ModelFolderScanner model_folderScanner;

    //@formatter:off
    @FXML private TableColumn<SelectedFolder, Boolean> folder_selected_col;
    @FXML private TableColumn<SelectedFolder, String> folder_col;
    @FXML private TableColumn<SelectedFolder, Boolean> folder_connected_col;
    @FXML private TableColumn<SelectedFolder, Boolean> hasMedia_col;
    @FXML private TableColumn<SelectedFolder, Boolean> remove_row_col;

    @FXML private Button selectedFolders_ok_btn;
    @FXML private Button selectedFolders_cancel_btn;
    @FXML private Button selectedFolders_select_folder;
    @FXML private TableView<SelectedFolder> selectedFolder_TableView;
    //@formatter:on
    private List<SelectedFolder> selectedFolderScannerOriginal = new ArrayList<>();

    Callback<TableColumn<SelectedFolder, Boolean>, TableCell<SelectedFolder, Boolean>> selectedFoldersCellFactory = p -> new CheckBoxSelectFolderTableCell(modelMain, model_folderScanner);
    Callback<TableColumn<SelectedFolder, Boolean>, TableCell<SelectedFolder, Boolean>> removeRowCellFactory = p -> new CheckBoxRemoveRowTableCell(modelMain, model_folderScanner);

    @FXML
    private void selectedFolders_ok_action(ActionEvent event) {
        Messages.sprintf("selectedFolders_ok_action pressed");
        Main.setProcessCancelled(false);
        modelMain.getTabPaneMain().getSelectionModel().select(0); // Selecting tabMain
        LoadingProcessTask loadingProcessTask = new LoadingProcessTask(Main.sceneManager.getWindow());

        if (model_folderScanner != null && model_folderScanner.getScanDrives() != null) {
            model_folderScanner.getScanDrives().stop();
        }
        if (modelMain != null && modelMain.getMonitorExternalDriveConnectivity() != null) {
            modelMain.getMonitorExternalDriveConnectivity().cancel();
        }


        Task<Void> prepareTask = prepareForFolderScanTask();
        loadingProcessTask.setTask(prepareTask);
        loadingProcessTask.bind();

        prepareTask.setOnSucceeded(e -> {
            Task<List<FolderInfo>> scanTask = SelectedFoldersScanUtils.createScanTask(
                    modelMain, model_folderScanner, loadingProcessTask, selectedFolder_TableView);
            loadingProcessTask.unbind();
            loadingProcessTask.setTask(scanTask);
            loadingProcessTask.bind();

            Thread scanThread = new Thread(scanTask, "selected-folders-scan");
            scanThread.setDaemon(true);
            scanThread.start();
        });

        prepareTask.setOnFailed(e -> {
            Throwable exception = prepareTask.getException();
            Messages.sprintf("Preparation task failed: " + exception.getMessage());
            loadingProcessTask.closeStage();
        });

        prepareTask.setOnCancelled(e -> {
            Messages.sprintf("Preparation task cancelled");
            loadingProcessTask.closeStage();
        });

        // 2. Start the prepare task on a background thread
        Thread prepareThread = new Thread(prepareTask, "selected-folders-prepare");
//        prepareThread.setDaemon(true);
        prepareThread.start();
    }
    private Task<Void> prepareForFolderScanTask() {
        Messages.sprintf("[debug] prepareForFolderScanTask");
        return new Task<>() {
            @Override
            protected Void call() throws Exception {
                updateMessage("Preparing folder scan...");
//                if (model_folderScanner != null && model_folderScanner.getScanDrives() != null) {
//                    model_folderScanner.getScanDrives().stop();
//                }
//                if (modelMain != null && modelMain.getMonitorExternalDriveConnectivity() != null) {
//                    modelMain.getMonitorExternalDriveConnectivity().cancel();
//                }

                for (SelectedFolder sf : modelMain.getSelectedFolders().getSelectedFolderScanner_obs()) {
                    Messages.sprintf("----selectedFolders size" + sf.getFolder());
                }
                SelectedFolderInfoDao.saveSelectedFoldersToConfigDb(modelMain);

                modelMain.getSelectedFolders().getSelectedFolderScanner_obs().forEach(selectedFolder ->
                        Messages.sprintf("getSelectedFolders Selected folder to scan: " + selectedFolder.getFolder()
                                + " isSelected: " + selectedFolder.isSelected()
                                + " isIgnored: " + selectedFolder.isIgnored()
                                + " isConnected: " + selectedFolder.isConnected()
                                + " hasMedia: " + selectedFolder.isMedia())
                );

                ConcurrencyUtils.stopExecThreadNow();
                return null;
            }
        };
    }
    private void prepareForFolderScan_() {
        if (model_folderScanner != null && model_folderScanner.getScanDrives() != null) {
            model_folderScanner.getScanDrives().stop();
        }
        if (modelMain != null && modelMain.getMonitorExternalDriveConnectivity() != null) {
            modelMain.getMonitorExternalDriveConnectivity().cancel();
        }

        for (SelectedFolder sf : modelMain.getSelectedFolders().getSelectedFolderScanner_obs()) {
            Messages.sprintf("----selectedFolders size" + sf.getFolder());
        }
        SelectedFolderInfoDao.saveSelectedFoldersToConfigDb(modelMain);

        modelMain.getSelectedFolders().getSelectedFolderScanner_obs().forEach(selectedFolder ->
            Messages.sprintf("getSelectedFolders Selected folder to scan: " + selectedFolder.getFolder()
                + " isSelected: " + selectedFolder.isSelected()
                + " isIgnored: " + selectedFolder.isIgnored()
                + " isConnected: " + selectedFolder.isConnected()
                + " hasMedia: " + selectedFolder.isMedia())
        );

        ConcurrencyUtils.stopExecThreadNow();
    }

    @FXML
    private void selectedFolders_cancel_action(ActionEvent event) {
        sprintf("selectedFolders_cancel_action  pressed");

        SelectionPropagation.syncTreeFromModel(modelMain);

        modelMain.getSelectedFolders().restore();

        for (SelectedFolder sf : modelMain.getSelectedFolders().getSelectedFolderScannerOriginal()) {
            Messages.sprintf("##########getSelectedFolderScannerOriginal folder: " + sf.getFolder() + " isSelected: " + sf.isSelected() + " isIgnored: " + sf.isIgnored() + " isConnected: " + sf.isConnected() + " hasMedia: " + sf.isMedia());
        }

        for (SelectedFolder sf : modelMain.getSelectedFolders().getSelectedFolderScanner_obs()) {
            Messages.sprintf("##########getSelectedFolderScanner_obs folder: " + sf.getFolder() + " isSelected: " + sf.isSelected() + " isIgnored: " + sf.isIgnored() + " isConnected: " + sf.isConnected() + " hasMedia: " + sf.isMedia());
        }

        List<SelectedFolder> modifiedFolders = findModifiedFolders(modelMain.getSelectedFolders().getSelectedFolderScannerOriginal(), modelMain.getSelectedFolders().getSelectedFolderScanner_obs());
        for (SelectedFolder sf : modifiedFolders) {
            Messages.sprintf("DIFF found: " + sf.getFolder() + " isSelected: " + sf.isSelected() + " isIgnored: " + sf.isIgnored() + " isConnected: " + sf.isConnected() + " hasMedia: " + sf.isMedia());
        }

//        modelMain.getSelectedFolders().getSelectedFolderScanner_obs().setAll(selectedFolderScannerOriginal);

//        boolean loadSelectedFolders = SelectedFolderInfoDao.loadSelectedFolders(modelMain);
//        if (!loadSelectedFolders) {
//            Messages.warningText(bundle.getString("errorLoadingSelectedFolders"));
//        }
//
        selectedFolder_TableView.setItems(modelMain.getSelectedFolders().getSelectedFolderScanner_obs());
        SelectionPropagation.syncTreeFromModel(modelMain);
        //  modelMain.getTabPaneMain().getSelectionModel().select(0); // Selecting tabMain
//        selectedFolder_TableView.setItems(model_main.getSelectedFolders().getSelectedFolderScanner_obs());
//        SelectionPropagation.syncTreeFromModel(model_main);
        modelMain.getTabPaneMain().getSelectionModel().select(0); // Selecting tabMain
    }

    public static List<SelectedFolder> findModifiedFolders(List<SelectedFolder> obs1, List<SelectedFolder> obs2) {
        if (obs1 == null || obs2 == null) return Collections.emptyList();

        // 1. Map obs2 by its unique ID for O(1) lookups
        Map<String, SelectedFolder> obs2Map = obs2.stream()
                .collect(Collectors.toMap(SelectedFolder::getFolder, Function.identity(), (a, b) -> a));

        // 2. Filter obs1 for items that exist in obs2 but have different boolean values
        return obs1.stream()
                .filter(f1 -> {
                    SelectedFolder f2 = obs2Map.get(f1.getFolder());
                    if (f2 == null) return false; // Exclude if it was deleted/not in obs2

                    // Check for boolean differences here
                    return f1.isSelected() != f2.isSelected() || f1.isMedia() != f2.isMedia();
                })
                .toList(); // Use .collect(Collectors.toList()) if you are on Java 11 or below
    }

    @FXML
    private void selectedFolders_select_folder_action(ActionEvent event) {
        DirectoryChooser dc = new DirectoryChooser();
        dc.setInitialDirectory(new File(System.getProperty("user.home")));
        dc.setTitle(Main.bundle.getString("selectFolderForScanning"));
        File folder = dc.showDialog(selectedFolders_select_folder.getScene().getWindow());
        Messages.sprintf("##########Selected folder: " + folder);

//        modelMain.getSelectedFolders().getSelectedFolderScanner_obs().add(new SelectedFolder(true, true, folder.getAbsolutePath(), true));
        if (Main.conf.getWorkDir().contains(folder.toString())) {
            Messages.warningText(Main.bundle.getString("workDirConflict"));
            return;
        }

        if (folder != null) {
            int foldersAdded = modelMain.getSelectedFolders().getSelectedFolderScanner_obs().size();

            if (!modelMain.getSelectedFolders().getSelectedFolderScanner_obs().isEmpty()) {
                Messages.sprintf("modelMain.getSelectedFolders():::::::::: " + modelMain.getSelectedFolders().getSelectedFolderScanner_obs().size());
                for (SelectedFolder selectedFolder : modelMain.getSelectedFolders().getSelectedFolderScanner_obs()) {
                    Messages.sprintf("Selected folder in the list: " + selectedFolder.getFolder());
                    if (!selectedFolder.getFolder().equals(folder.getAbsolutePath())) {
                        Messages.sprintf("Adding folder: " + folder.getAbsolutePath());
                    }
                }
                modelMain.getSelectedFolders().add(SelectedFolder.create(folder.getAbsolutePath(), true, true, FileUtils.getHasMedia(folder.toString()), false));
            }
            Messages.sprintf("foldersAdded: " + foldersAdded + "  vs size: " + modelMain.getSelectedFolders().getSelectedFolderScanner_obs().size());
            if (foldersAdded != modelMain.getSelectedFolders().getSelectedFolderScanner_obs().size() || modelMain.getSelectedFolders().getSelectedFolderScanner_obs().isEmpty()) {
                modelMain.getSelectedFolders().getSelectedFolderScanner_obs().add(SelectedFolder.create(folder.getAbsolutePath(), true, true, FileUtils.getHasMedia(folder.toString()), false));
//                modelMain.getSelectedFolders().add(new SelectedFolder(true, true, folder.getAbsolutePath(), true));
                SelectedFolderInfoDao.saveSelectedFoldersToConfigDb(modelMain);
            }

        } else {
            Messages.sprintfError("Folder is null");
            Messages.warningText(Main.bundle.getString("folderNotFound"));
        }
    }

    public void setDeleteKeyPressed() {
        selectedFolder_TableView.setOnKeyPressed((KeyEvent event) -> {
            if (event.getCode() == (KeyCode.DELETE)) {
                removeFromTable(selectedFolder_TableView);
            }
        });
    }

    private void removeFromTable(TableView<SelectedFolder> table) {
        //TODO Finish removeFromTable
        Messages.warningText("RemoveFromTable option is NOT READY");

        Iterator<SelectedFolder> selectedFolderScannerObs = modelMain.getSelectedFolders().getSelectedFolderScanner_obs().iterator();
        while (selectedFolderScannerObs.hasNext()) {
            SelectedFolder selectedFolder = selectedFolderScannerObs.next();
            Messages.sprintf("RemoveFromTable selectedFolder: " + selectedFolder.getFolder());
        }
        Connection connection = null;

        ObservableList<SelectedFolder> selectedItems = table.getSelectionModel().getSelectedItems();

        for (SelectedFolder selectedItem : selectedItems) {
            Messages.sprintf("RemoveFromTable selectedItem: " + selectedItem.getFolder());
        }

        Dialog<ButtonType> changesDialog = Dialogs.createDialog_YesNo(Main.sceneManager.getScene_dateFixer().getWindow(), bundle.getString("removeAsWellFromTables"));

        Optional<ButtonType> result = changesDialog.showAndWait();
        if (result.get().getButtonData().equals(ButtonBar.ButtonData.YES)) {
            SelectedFolderInfoDao.removeFromTable(selectedItems);
        } else if (result.get().getButtonData().equals(ButtonBar.ButtonData.NO)) {
            SelectedFolderInfoDao.removeFromTable(selectedItems);
            SelectedFolderInfoDao.clearSelectedFolders(modelMain);
            table.getItems().removeAll(selectedItems);
            table.getSelectionModel().clearSelection();
        } else {
            Messages.sprintf("RemoveFromTable result: " + result.get().getButtonData());
            return;
        }

    }

    public void init(ModelMain aModel_main, ModelFolderScanner aModel_folderScanner) {
        this.modelMain = aModel_main;
        this.model_folderScanner = aModel_folderScanner;

        selectedFolder_TableView.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        //model_folderScanner.setDeleteKeyPressed(selectedFolder_TableView);
        selectedFolder_TableView.setOnKeyPressed((KeyEvent event) -> {
            if (event.getCode() == (KeyCode.DELETE)) {
                removeFromTable(selectedFolder_TableView);
            }
        });

        selectedFolder_TableView.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            if (newSelection != null) {
                Messages.sprintf("Selected item: " + newSelection.getFolder());
                modelMain.getFolderSelectionService().focusFolder(newSelection);
            }
        });


        folder_selected_col.setCellFactory(selectedFoldersCellFactory);
        //folder_selected_col.setCellValueFactory((TableColumn.CellDataFeatures<SelectedFolder, Boolean> cellData) -> new SimpleObjectProperty<>(cellData.getValue().isSelected()));
        folder_selected_col.setCellValueFactory(cellData -> cellData.getValue().selectedProperty().asObject());

        remove_row_col.setCellFactory(removeRowCellFactory);
        remove_row_col.setCellValueFactory((TableColumn.CellDataFeatures<SelectedFolder, Boolean> cellData) -> new SimpleObjectProperty<>(false));


        //folder_col.setCellValueFactory((TableColumn.CellDataFeatures<SelectedFolder, String> cellData) -> new SimpleObjectProperty<>(cellData.getValue().getFolder()));
        folder_col.setCellValueFactory(cellData -> cellData.getValue().folder_property());

        folder_connected_col.setCellFactory(connected);
        //folder_connected_col.setCellValueFactory((TableColumn.CellDataFeatures<SelectedFolder, Boolean> cellData) -> new SimpleObjectProperty<>(cellData.getValue().isConnected()));
        folder_connected_col.setCellValueFactory(cellData -> cellData.getValue().connected_property().asObject());

        hasMedia_col.setCellFactory(hasMediaFiles);
        //hasMedia_col.setCellValueFactory((TableColumn.CellDataFeatures<SelectedFolder, Boolean> cellData) -> new SimpleObjectProperty<>(cellData.getValue().isMedia()));
        hasMedia_col.setCellValueFactory(cellData -> cellData.getValue().mediaProperty().asObject());

        selectedFolder_TableView.setItems(modelMain.getSelectedFolders().getSelectedFolderScanner_obs());
        Messages.sprintf("getFolderScanner obs size: " + this.modelMain.getSelectedFolders().getSelectedFolderScanner_obs().size());

        selectedFolderScannerOriginal.addAll(modelMain.getSelectedFolders().getSelectedFolderScanner_obs());

      /*  scanner = new ScheduledService<Void>() {

            @Override
            protected Task createTask() {
                return new Task<Integer>() {
                    @Override
                    protected Integer call() throws Exception {
                        for (SelectedFolder sf : modelMain.getSelectedFolders().getSelectedFolderScanner_obs()) {
                            sf.setConnected(Files.exists(Paths.get(sf.getFolder())));
                            Messages.sprintf("SelectedFolder: " + sf.getFolder() + " isConnected?: " + sf.isConnected());
                        }
                        return null;
                    }
                };
            }
        };

        scanner.setPeriod(Duration.seconds(10));*/
    }

    public Callback<TableColumn<SelectedFolder, Boolean>, TableCell<SelectedFolder, Boolean>> hasMediaFiles = selectedFolderBooleanTableColumn -> new TableCell_Media();

    public Callback<TableColumn<SelectedFolder, Boolean>, TableCell<SelectedFolder, Boolean>> connected = selectedFolderBooleanTableColumn -> new TableCell_Connected();


//    public Callback<TableColumn<SelectedFolder, Boolean>, TableCell<SelectedFolder, Boolean>> hasMedia_tableCell =
//            new Callback<SelectedFolder, TableCell<SelectedFolder, Boolean>>() {
//                @Override
//                public TableCell<SelectedFolder, Boolean> call(Object o) {
//                    return new TableCell_Media();
//                }
//            };


    public void start() {
//        this.scanner.start();
        Messages.sprintfError("[START DEBUG] start is not working yet");
    }

    public void restart() {
//        this.scanner.restart();
        Messages.sprintfError("[Restart] is not working yet");
    }

    public void stop() {
//        this.scanner.cancel();
        Messages.sprintfError("[Stop DEBUG] is not working yet");
    }

}
