package com.girbola.controllers.main.merge;

import com.girbola.Main;
import com.girbola.controllers.main.ModelMain;
import com.girbola.controllers.main.Tables;
import com.girbola.controllers.main.tables.FolderInfoUtils;
import com.girbola.controllers.main.tables.TableUtils;
import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.controllers.main.tables.tabletype.TableType;
import com.girbola.fileinfo.FileInfo;
import com.girbola.messages.Messages;
import com.girbola.misc.Misc;
import com.girbola.persistence.configuration.ConfigurationSavedFoldersDao;
import com.girbola.persistence.folderinfo.FolderInfoDao;
import common.utils.FileUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleGroup;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import lombok.extern.java.Log;

@Log
public class MergeDialogController {

    private final String ERROR = MergeDialogController.class.getSimpleName();
    private final MergeMoveService mergeMoveService = new MergeMoveService();

    private ObservableList<FolderInfo> paths = FXCollections.observableArrayList();

    private ModelMain modelMain;
    private Tables tables;
    private TableView<FolderInfo> table;
    private String tableType;

    private ToggleGroup selectedToggleGroupTableType = new ToggleGroup();

    //@formatter:off
	@FXML private Button apply_and_copy_btn;
	@FXML private Button apply_and_move_btn;
	@FXML private Button apply_btn;
	@FXML private Button cancel_btn;
	@FXML private RadioButton sortitTableSelected;
    @FXML private RadioButton sortedTableSelected;
    @FXML private RadioButton asitisTableSelected;


    @FXML private ComboBox<FolderInfo> selectedDestinationPath_cmb;
	@FXML private ComboBox<String> event_cmb;
	@FXML private ComboBox<String> location_cmb;
	@FXML private ComboBox<String> user_cmb;
    @FXML private Label destinationPath_lbl;
	@FXML private Label event_lbl;
	@FXML private Label location_lbl;
	//@formatter:on

    private void close() {
        Stage stage = (Stage) cancel_btn.getScene().getWindow();
        stage.close();
    }


    private String getSelectedDestinationPath() {
        return selectedDestinationPath_cmb.getEditor().getText().isEmpty() ? "" : selectedDestinationPath_cmb.getEditor().getText();
    }

    private String getEventName() {
        return event_cmb.getEditor().getText().isEmpty() ? "" : event_cmb.getEditor().getText();
    }

    private String getLocationName() {
        return location_cmb.getEditor().getText().isEmpty() ? "" : location_cmb.getEditor().getText();
    }

    private String getUserName() {
        return user_cmb.getEditor().getText().isEmpty() ? "" : user_cmb.getEditor().getText();
    }


    public FolderInfo defineDestinationFolderInfo(String absolutePath, String locationName, String eventName, String userName) {
        if (absolutePath == null || absolutePath.trim().isEmpty()) {
            Messages.warningText("Path can't be empty");
            Main.setProcessCancelled(true);
            return null;
        }

        Path newDestinationPath = definePathByLocationEventUserName(
                absolutePath.trim(), locationName, eventName, userName);
        Messages.sprintf("newDestinationPath will be: " + newDestinationPath);

        try {
            Path destinationDirectory = mergeMoveService.createDestinationDirectory(newDestinationPath);
            if (destinationDirectory == null) {
                handleDestinationDirectoryCreationFailure(newDestinationPath);
                return null;
            }

            FolderInfo folderInfoDestination = FolderInfoDao.loadFolderInfo(destinationDirectory);
            if (folderInfoDestination == null) {
                folderInfoDestination = new FolderInfo(destinationDirectory.toAbsolutePath());
                folderInfoDestination.setTableType(
                        TableUtils.resolveTableTypeByPath(destinationDirectory).getType());

                Messages.sprintf("folderInfo were not found at destination: " + folderInfoDestination
                        + " with database name " + Main.conf.getMdir_db_fileName());
            }
            return folderInfoDestination;
        } catch (IOException e) {
            handleDestinationDirectoryCreationFailure(newDestinationPath);
            return null;
        }
    }

    private void handleDestinationDirectoryCreationFailure(Path destinationPath) {
        Messages.warningText(
                Main.bundle.getString("cannotCreateFolders") + " " + destinationPath);
        Main.setProcessCancelled(true);
    }

    @FXML
    private void apply_and_move_btn_action(ActionEvent event) {
        // Collect the destination path and event metadata before starting the move.
        log.info("[MergeDialogController] apply_and_move_btn_action called");
        String absolutePath = getSelectedDestinationPath();
        String eventName = getEventName();
        String locationName = getLocationName();
        String userName = getUserName();
        if (selectedToggleGroupTableType.getSelectedToggle() == null
                || selectedToggleGroupTableType.getSelectedToggle().getUserData() == null) {
            Messages.warningText("Select a table type");
            return;
        }
        String moveToSelectedTable = selectedToggleGroupTableType.getSelectedToggle().getUserData().toString();
        log.info("absolutePath " + absolutePath + " locationName were= '" + locationName + " eventName were= " + eventName + " tableType: " + moveToSelectedTable + " userName: " + userName + "\nmoveToSelectedTable " + moveToSelectedTable);

        // Stop the operation when the destination path or source selection is missing.
        if (absolutePath.isEmpty()) {
            Messages.warningText("Path can't be empty");
            return;
        }
        List<FolderInfo> selectedSources = new ArrayList<>(table.getSelectionModel().getSelectedItems());
        if (selectedSources.isEmpty()) {
            Messages.warningText("No folders selected");
            return;
        }

        // Build the destination folder model and verify that it can be resolved.
        FolderInfo folderInfoDestination = defineDestinationFolderInfo(absolutePath, locationName, eventName, userName);
        if (folderInfoDestination == null) {
            return;
        }
        TableView<FolderInfo> destinationTable = modelMain.tables().getTableByType(moveToSelectedTable);
        if (destinationTable == null) {
            Messages.sprintfError("Could not find destination table for type: " + moveToSelectedTable);
            return;
        }
        MergeMoveWorkflow workflow = new MergeMoveWorkflow(mergeMoveService,
                destination -> FolderInfoUtils.scanForNewFiles(
                        destination, modelMain.tables(), modelMain.getMonitorExternalDriveConnectivity()));
        MergeMoveWorkflow.Result workflowResult = workflow.execute(new MergeMoveWorkflow.Request(
                selectedSources, table.getItems(), destinationTable.getItems(),
                folderInfoDestination, moveToSelectedTable, eventName, locationName, userName,
                fileInfo -> FileUtils.getFileNameDateWithEventAndLocation(
                        fileInfo, folderInfoDestination.getFolderPath()),
                Main::getProcessCancelled));
        MergeMoveService.MoveResult result = workflowResult.move();

        // Mark the application as changed when files are moved or dates are corrected.
        if (result.correctedDates() > 0 || result.movedFiles() > 0) {
            Main.setChanged(true);
        }
        if (result.correctedDates() > 0) {
            Messages.sprintf("Corrected dates for " + result.correctedDates()
                    + " source files using unique same-size destination matches");
        }

        // Report all move errors and preserve cancellation state for the process.
        for (String error : result.errors()) {
            log.log(Level.SEVERE, "Error moving file: " + error);
            Messages.sprintfError("Error moving file: " + error);
        }
        if (result.stopped()) {
            log.info("Move operation was cancelled by the user.");
            Main.setProcessCancelled(true);
        }

        if (!workflowResult.removedSources().isEmpty()) {
            try {
                ConfigurationSavedFoldersDao.deleteSavedFolders(workflowResult.removedSources());
            } catch (SQLException e) {
                Messages.sprintfError("Could not remove empty saved folders: " + e.getMessage());
            }
        }

        TableUtils.refreshAllTableContent(tables);
        close();
    }

    @FXML
    private void apply_btn_action(ActionEvent event) {
        log.info("[MergeDialogController] apply_btn_action called");
        if (Main.conf.getWorkDir() == null) {
            Messages.warningText("copySelectedTableRows Workdir were null");
            return;
        }
        if (Main.conf.getWorkDir().isEmpty()) {
            Messages.warningText("copySelectedTableRows Workdir were empty");
            return;
        }
        if (selectedToggleGroupTableType.getSelectedToggle() == null
                || selectedToggleGroupTableType.getSelectedToggle().getUserData() == null) {
            Messages.warningText("Select a table type");
            return;
        }
        String selectedType = selectedToggleGroupTableType.getSelectedToggle().getUserData().toString();
        String eventName = "";
        String locationName = "";
        String userName = "";

        if (!event_cmb.getEditor().getText().isEmpty()) {
            eventName = event_cmb.getEditor().getText().trim();
        }
        if (!location_cmb.getEditor().getText().isEmpty()) {
            locationName = location_cmb.getEditor().getText().trim();
        }
        if (!user_cmb.getEditor().getText().isEmpty()) {
            userName = user_cmb.getEditor().getText().trim();
        }
//        sortitTableSelected;
//        sortedTableSelected;
//        asitisTableSelected;

//        table
        Messages.sprintf(
                "locationName were= '" + locationName + " eventName were= " + eventName + " userName: " + userName);

        for (FolderInfo folderInfo : table.getSelectionModel().getSelectedItems()) {
            if (FolderInfoUtils.hasBadFiles(folderInfo)) {
                continue;
            }
            if (Main.getProcessCancelled()) {
                Messages.errorSmth(ERROR, Main.bundle.getString("creatingDestinationDirFailed"), null, Misc.getLineNumber(), true);
                break;
            }
            for (FileInfo fileInfo : folderInfo.getFileInfoList()) {

                if (Main.getProcessCancelled()) {
                    Messages.errorSmth(ERROR, Main.bundle.getString("creatingDestinationDirFailed"), null, Misc.getLineNumber(), true);
                    break;
                }
                fileInfo.setEvent(eventName);
                fileInfo.setLocation(locationName);
                fileInfo.setUser(userName);

                // I:\\2017\\2017-06-23 Merikarvia - Kalassa äijien kanssa
                // I:\\2017\\2017-06-24 Merikarvia - Kalassa äijien kanssa
                Path destinationPath = FileUtils.getFileNameDateWithEventAndLocation(fileInfo, Main.conf.getWorkDir());
                if (!Files.exists(destinationPath)) {
                    Messages.sprintfError(Main.bundle.getString("creatingDestinationDirFailed") + " File destination: " + destinationPath);
                    Main.setProcessCancelled(true);
                    break;
                }
                fileInfo.setCopied(false);
                folderInfo.setChanged(true);
                folderInfo.setTableType(selectedType);
                Main.setChanged(true);
                Messages.sprintf("Destination path would be: " + fileInfo.getDestination_Path() + " tabletype is: " + folderInfo.getTableType());
            }
        }
        TableUtils.refreshAllTableContent(tables);
        close();
    }


    public static Path definePathByLocationEventUserName(String absolutePath, String locationName, String eventName, String userName) {

        String locationStr, eventNameStr, userNameStr = "";

        locationStr = (locationName != null && !locationName.trim().isEmpty()) ? (" - " + locationName.trim()) : "";
        eventNameStr = (eventName != null && !eventName.trim().isEmpty()) ? (" - " + eventName.trim()) : "";
        userNameStr = (userName != null && !userName.trim().isEmpty()) ? (userName.trim()) : "";

        return Paths.get(absolutePath + locationStr + eventNameStr + userNameStr);
    }

    @FXML
    private void cancel_btn_action(ActionEvent event) {
        log.info("[MergeDialogController] cancel_btn_action called");
        close();
    }

    public void init(ModelMain modelMain, Tables tables, TableView<FolderInfo> table, String tableType) {
        log.info("[MergeDialogController] init called");
        this.modelMain = modelMain;
        this.tables = tables;
        this.table = table;
        this.tableType = tableType;

        selectedDestinationPath_cmb.setCellFactory(cell -> new AbsolutePathCellFactory());

        selectedDestinationPath_cmb.setItems(paths);

        paths.addAll(table.getSelectionModel().getSelectedItems());

        paths.sort((o1, o2) -> {
            if (o1.getFolderPath().length() < o2.getFolderPath().length()) {
                return -1;
            } else if (o1.getFolderPath().length() > o2.getFolderPath().length()) {
                return 1;
            } else {
                return 0;
            }
        });

        selectedDestinationPath_cmb.setConverter(new StringConverter<>() {
            @Override
            public String toString(FolderInfo folderInfo) {
                return folderInfo.getFolderPath();
            }

            @Override
            public FolderInfo fromString(String s) {
                return selectedDestinationPath_cmb.getSelectionModel().getSelectedItem();
            }
        });

        selectedDestinationPath_cmb.getSelectionModel().select(0);

        sortitTableSelected.setUserData(TableType.SORTIT.getType());
        sortedTableSelected.setUserData(TableType.SORTED.getType());
        asitisTableSelected.setUserData(TableType.ASITIS.getType());

        sortitTableSelected.setToggleGroup(selectedToggleGroupTableType);
        sortedTableSelected.setToggleGroup(selectedToggleGroupTableType);
        asitisTableSelected.setToggleGroup(selectedToggleGroupTableType);

        if (selectedToggleGroupTableType.getSelectedToggle() == null) {
            sortitTableSelected.setSelected(true);
        }
        selectedToggleGroupTableType.selectedToggleProperty().addListener((ov, old_toggle, new_toggle) -> {
            if (new_toggle != null) {
                Messages.sprintf("Selected table type: " + new_toggle.getUserData());
            }
        });

        selectedDestinationPath_cmb.getEditor().textProperty().addListener((obs, oldText, newText) -> {
            selectedDestinationPath_cmb.getEditor().positionCaret(newText.length()); // Set caret to the end
        });
        event_cmb.getEditor().textProperty().addListener((obs, oldText, newText) -> {
            event_cmb.getEditor().positionCaret(newText.length()); // Set caret to the end
        });
        location_cmb.getEditor().textProperty().addListener((obs, oldText, newText) -> {
            location_cmb.getEditor().positionCaret(newText.length()); // Set caret to the end
        });
        user_cmb.getEditor().textProperty().addListener((obs, oldText, newText) -> {
            user_cmb.getEditor().positionCaret(newText.length()); // Set caret to the end
        });

    }
}
