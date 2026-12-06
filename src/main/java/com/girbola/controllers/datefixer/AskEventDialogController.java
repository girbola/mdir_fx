package com.girbola.controllers.datefixer;

import com.girbola.*;
import com.girbola.controllers.importimages.*;
import com.girbola.controllers.main.*;
import com.girbola.events.*;
import com.girbola.fileinfo.*;
import com.girbola.controllers.operate.*;
import com.girbola.messages.*;
import com.girbola.misc.*;
import common.utils.*;
import java.nio.file.*;
import java.util.*;
import javafx.beans.binding.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.event.*;
import javafx.fxml.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.*;

public class AskEventDialogController {

    private final String ERROR = AskEventDialogController.class.getSimpleName();

    private ModelMain model_main;
    private ModelDatefix model_dateFix;

    //@formatter:off
   @FXML private Button apply_and_copy_btn;
   @FXML private Button apply_btn;
   @FXML private Button cancel_btn;
   @FXML private ComboBox<String> event_cmb;
   @FXML private ComboBox<String> location_cmb;
   @FXML private ComboBox<String> user_cmb;
   @FXML private Label event_lbl;
   @FXML private Label location_lbl;
   @FXML private Label workdir_status_lbl;
   @FXML private TextArea duplicate_paths;
	//@formatter:on

    private List<FileInfo> applyChanges(String workDir) {
        List<FileInfo> list = new ArrayList<>();
        boolean hasEventOrLocation = !event_cmb.getEditor().getText().isEmpty()
                || !location_cmb.getEditor().getText().isEmpty();
        String user = user_cmb.getEditor().getText();
        if (hasEventOrLocation || !user.isEmpty()) {
            for (Node selected_Node : model_dateFix.getSelectionModel().getSelectionList()) {
                FileInfo fileInfo = (FileInfo) selected_Node.getUserData();
                Messages.sprintf("selected_Node.getUserData Fileinfo: " + fileInfo);

                if (hasEventOrLocation && !event_cmb.getEditor().getText().equals(fileInfo.getEvent())) {
                    fileInfo.setEvent(event_cmb.getEditor().getText());
                    model_dateFix.getFolderInfo_full().setChanged(true);
                    Main.setChanged(true);
                }
                if (hasEventOrLocation && !location_cmb.getEditor().getText().equals(fileInfo.getLocation())) {
                    fileInfo.setLocation(location_cmb.getEditor().getText());
                    model_dateFix.getFolderInfo_full().setChanged(true);
                    Main.setChanged(true);
                }
                if (!user.isEmpty() && !user.equals(fileInfo.getUser())) {
                    fileInfo.setUser(user);
                    model_dateFix.getFolderInfo_full().setChanged(true);
                    Main.setChanged(true);
                }

                list.add(fileInfo);
                if (hasEventOrLocation) {
                    String previousDestination = fileInfo.getDestination_Path();
                    Path destPath = FileUtils.getFileNameDateWithEventAndLocation(fileInfo, workDir);
                    if (!destPath.toString().equals(previousDestination)) {
                        fileInfo.setCopied(false);
                        model_dateFix.getFolderInfo_full().setChanged(true);
                        Main.setChanged(true);
                    }
                }
                Messages.sprintf("Destination path would be: " + fileInfo.getDestination_Path());
            }
        }
        return list;
    }

    @FXML
    private void apply_btn_action(ActionEvent event) {
        Messages.sprintf("apply_btn_action started");
        if (apply_and_copy_btn == null) {
            Messages.errorSmth(ERROR, "ok_btn were null!", null, Misc.getLineNumber(), true);
        }
        applyChanges(Main.conf.getWorkDir());
        Stage stage = (Stage) apply_btn.getScene().getWindow();
        stage.close();

    }

    @FXML
    private void apply_and_copy_btn_action(ActionEvent event) throws Exception {
        Messages.sprintf("apply_and_copy_btn_action started");
        if (apply_and_copy_btn == null) {
            Messages.errorSmth(ERROR, "ok_btn were null!", null, Misc.getLineNumber(), true);
        }
        List<FileInfo> listOfApplyedChanges = applyChanges(Main.conf.getWorkDir());
        if (listOfApplyedChanges.isEmpty()) {
            Messages.errorSmth(ERROR, "No files were selected", null, Misc.getLineNumber(), true);
            return;
        }
        Messages.sprintf("starting opening scene");

        Scene scene = apply_and_copy_btn.getScene();
        Stage askStage = (Stage) scene.getWindow();
        // askStage.setAlwaysOnTop(true);
        askStage.centerOnScreen();
        askStage.close();

      OperateFiles operateFiles = new OperateFiles(listOfApplyedChanges, true, model_main,
                SceneNameType.DATEFIXER.getType());
      operateFiles.init();

//        operateFiles.setOnSucceeded((workerStateEvent) -> {
//            Messages.sprintf("operateFiles Succeeded");
//            UpdateFolderInfoContent ufic = new UpdateFolderInfoContent(model_dateFix.getFolderInfo_full());
//        });
//        operateFiles.setOnCancelled((workerStateEvent) -> {
//            Messages.sprintf("operateFiles CANCELLED");
//        });
//        operateFiles.setOnFailed((workerStateEvent) -> {
//            Messages.sprintf("operateFiles FAILED");
//            Main.setProcessCancelled(true);
//        });
//        try {
//            if (!Files.exists(Paths.get(Main.conf.getWorkDir()).toRealPath())) {
//                Messages.warningText(Main.bundle.getString("cannotFindWorkDir"));
//                Messages.sprintfError(Main.bundle.getString("cannotFindWorkDir"));
//            } else {
//                Thread operateFiles_th = new Thread(operateFiles, "operateFiles_th");
//                operateFiles_th.setDaemon(true);
//                operateFiles_th.start();
//            }
//
//        } catch (IOException ex) {
//            ex.printStackTrace();
//            Messages.warningText_title(ex.getMessage(), Main.bundle.getString("cannotFindWorkDir"));
//            Messages.errorSmth(ERROR, ex.getMessage(), ex, Misc.getLineNumber(), false);
//        }

        Messages.sprintf("OperateFiles instance ended");
    }

    @FXML
    private void cancel_btn_action(ActionEvent event) {
        Messages.sprintf("Cancel pressed");
        Stage stage = (Stage) cancel_btn.getScene().getWindow();
        stage.close();

    }

    public void init(ModelMain aModel_main, ModelDatefix model_dateFix) {
        this.model_main = aModel_main;
        this.model_dateFix = model_dateFix;

        apply_and_copy_btn.disableProperty().bind(Bindings.isEmpty(event_cmb.getEditor().textProperty())
                .and(Bindings.isEmpty(location_cmb.getEditor().textProperty())));

        List<WorkDirSuggestions.Selection> selected = new ArrayList<>();
        Set<String> selectedEvents = new LinkedHashSet<>();
        Set<String> selectedLocations = new LinkedHashSet<>();
        Set<String> selectedUsers = new LinkedHashSet<>();
        for (Node n : model_dateFix.getSelectionModel().getSelectionList()) {
            FileInfo fileInfo = (FileInfo) n.getUserData();
            selected.add(WorkDirSuggestions.Selection.from(fileInfo));
            addValue(selectedEvents, fileInfo.getEvent());
            addValue(selectedLocations, fileInfo.getLocation());
            addValue(selectedUsers, fileInfo.getUser());
        }
        ObservableList<String> events = FXCollections.observableArrayList(selectedEvents);
        ObservableList<String> locations = FXCollections.observableArrayList(selectedLocations);
        ObservableList<String> users = FXCollections.observableArrayList(selectedUsers);
        event_cmb.setItems(events);
        location_cmb.setItems(locations);
        user_cmb.setItems(users);

        new AutoCompleteComboBoxListener<>(location_cmb);
        GUI_Events.textField_file_listener(location_cmb.getEditor());

        new AutoCompleteComboBoxListener<>(event_cmb);
        GUI_Events.textField_file_listener(event_cmb.getEditor());

        new AutoCompleteComboBoxListener<>(user_cmb);
        GUI_Events.textField_file_listener(user_cmb.getEditor());

        duplicate_paths.setVisible(false);
        duplicate_paths.managedProperty().bind(duplicate_paths.visibleProperty());
        workdir_status_lbl.setText(Main.bundle.getString("workdirLookupSearching"));
        Path workDir = Paths.get(Main.conf.getWorkDir());
        String databaseName = Main.conf.getWorkDir_db_fileName();
        Task<WorkDirSuggestions.Result> lookup = new Task<>() {
            @Override
            protected WorkDirSuggestions.Result call() throws Exception {
                return WorkDirSuggestions.search(workDir, databaseName, selected);
            }
        };
        lookup.setOnSucceeded(event -> {
            WorkDirSuggestions.Result result = lookup.getValue();
            updateSuggestions(event_cmb, events, result.events(), selectedEvents);
            updateSuggestions(location_cmb, locations, result.locations(), selectedLocations);
            updateSuggestions(user_cmb, users, result.users(), selectedUsers);
            List<String> details = new ArrayList<>();
            if (!result.databaseFound()) {
                workdir_status_lbl.setText(Main.bundle.getString("workdirDatabaseMissing"));
            } else if (result.duplicates().isEmpty()) {
                workdir_status_lbl.setText(Main.bundle.getString("workdirLookupComplete"));
            } else {
                workdir_status_lbl.setText(Main.bundle.getString("workdirIdenticalFiles"));
                details.add(result.duplicates().stream()
                        .map(match -> match.source() + " -> " + match.destination())
                        .collect(java.util.stream.Collectors.joining(System.lineSeparator())));
            }
            if (!result.unreadableSources().isEmpty()) {
                details.add(Main.bundle.getString("workdirUnreadableSources") + System.lineSeparator()
                        + String.join(System.lineSeparator(), result.unreadableSources().stream().map(Path::toString).toList()));
            }
            if (!details.isEmpty()) {
                duplicate_paths.setText(String.join(System.lineSeparator() + System.lineSeparator(), details));
                duplicate_paths.setVisible(true);
            }
        });
        lookup.setOnFailed(event -> {
            Throwable error = lookup.getException();
            Messages.sprintfError("Work directory lookup failed: " + error);
            workdir_status_lbl.setText(Main.bundle.getString("workdirLookupFailed") + " " + error.getMessage());
        });
        Thread lookupThread = new Thread(lookup, "workdir-suggestions");
        lookupThread.setDaemon(true);
        lookupThread.start();
    }

    private static void addValue(Set<String> values, String value) {
        if (value != null && !value.isBlank()) {
            values.add(value);
        }
    }

    private static void updateSuggestions(ComboBox<String> combo, ObservableList<String> items,
                                          List<String> suggestions, Set<String> selectedValues) {
        String text = combo.getEditor().getText();
        Set<String> combined = new LinkedHashSet<>(suggestions);
        combined.addAll(selectedValues);
        items.setAll(combined);
        if (combo.getItems() != items) {
            combo.setItems(items.filtered(value -> value.toLowerCase(Locale.ROOT).startsWith(text.toLowerCase(Locale.ROOT))));
        }
        combo.getEditor().setText(text);
    }
}
