
package com.girbola.controllers.main;

import com.girbola.Main;
import com.girbola.controllers.folderscanner.FolderScannerController;
import com.girbola.controllers.folderscanner.SelectedFolder;
import com.girbola.controllers.main.tables.tabletype.TableType;
import com.girbola.messages.Messages;
import common.utils.FileUtils;
import common.utils.ui.UI_Tools;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Iterator;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.scene.control.TabPane;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

import static com.girbola.messages.Messages.sprintf;
import static common.utils.FileUtils.getHasMedia;


public class MainController {

    private final static String ERROR = MainController.class.getSimpleName();

    private ModelMain model_main;

    private SimpleStringProperty table_hbox_pref_width = new SimpleStringProperty("TODO");

    private Bounds tables_rootPaneNodeLayoutBounds;

    //@formatter:off
    @FXML FolderScannerController folderScannerController;
	@FXML BottomController bottomController;
	@FXML TableController asitisController;
	@FXML TableController sortedController;
	@FXML TableController sortitController;
	@FXML private AnchorPane main_container;
	@FXML private AnchorPane tables_rootPane;
	@FXML private HBox tables_hbox;
	@FXML private AnchorPane sortit_table_parent;
	@FXML private AnchorPane sorted_table_parent;
	@FXML private AnchorPane asitis_table_parent;
	@FXML private VBox main_vbox;
    @FXML MenuBarController menuBar_topController;
    @FXML TabPane tabPaneMain;
	//@formatter:on

    public void initialize(ModelMain model_main) {
        this.model_main = model_main;

        sprintf("Maincontroller loading....");

        validateRootPane();
        initControllers();
        initStatistics();
        configureTableActions();

        bottomController.init(model_main);
        folderScannerController.init(model_main);
        setModelProperties();
        tables_hbox.widthProperty().addListener(new ChangeListener<Number>() {
            @Override
            public void changed(ObservableValue<? extends Number> observableValue, Number number, Number t1) {
                model_main.tables().setTablesParentWidth((double) t1);
                layoutTableColumns();
            }
        });
        for (javafx.scene.control.TableView<?> tv : java.util.List.of(model_main.tables().getSortIt_table(), model_main.tables().getSorted_table(), model_main.tables().getAsItIs_table())) {
            tv.visibleProperty().addListener((o, a, b) -> Platform.runLater(this::layoutTableColumns));
        }


        //tables_hbox.setMaxWidth(ScreenUtils.screenBouds().getWidth() - 300);
//        tabPaneMain.widthProperty().addListener(new ChangeListener<Number>() {
//            @Override
//            public void changed(ObservableValue<? extends Number> observableValue, Number oldValue, Number newValue) {
//                /*Messages.sprintf("TABPANE WIDTH IS: " + newValue);*/
//            }
//        });

        tabPaneMain.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                if (newValue.getText() != null) {
                    if (newValue.getText().equals("Folders")) {
                        sprintf("Folders - Selected tab: " + newValue.getText());
                        //  model_main.getSelectedFolders().getSelectedFolderScannerOriginal().addAll(model_main.getSelectedFolders().getSelectedFolderScanner_obs());

                        model_main.getSelectedFolders().backup();

                        for (SelectedFolder selectedFolder : model_main.getSelectedFolders().getSelectedFolderScanner_obs()) {

                            boolean isSelected = FileUtils.getIsConnected(Paths.get(selectedFolder.getFolder()));
                            boolean hasMedia = FileUtils.getHasMedia(selectedFolder.getFolder());

                            Messages.sprintf("Iterating SelectedFolder: " + selectedFolder.getFolder() + " isSelected: " + isSelected + " hasMedia: " + hasMedia);
                            Platform.runLater(() -> {
                                selectedFolder.setConnected(isSelected);
                                selectedFolder.setMedia(hasMedia);
                            });
                        }

                        model_main.getSelectedFolders().getSelectedFolderScannerOriginal().forEach(selectedFolder -> {
                            Messages.sprintf("getSelectedFolderScannerOriginal: " + selectedFolder.getFolder() + " isConnected?: " + selectedFolder.isConnected());
                        });
                    } else {
                        Messages.sprintf("Not Folders - Selected tab: " + newValue.getText());
                    }
                }
            }
        });


    }

    private void validateRootPane() {
        if (tables_rootPane == null) {
            Messages.sprintfError(tables_rootPane.getId());
        }
        this.model_main.tables().setTables_rootPane(tables_rootPane);
    }

    private void initControllers() {
        Platform.runLater(() -> {

            // folderScannerController is null because its fx:id in the FXML may not match the field name,
            // or the <fx:include> tag is missing the fx:id attribute. Check FXML file for proper injection.
            // menuBar_topController works because it's properly configured in FXML with matching fx:id.
            if (menuBar_topController == null) {
                Messages.sprintfError("menuBar_topController WAS NULL!!!L!L!!!L");
            }
            if (folderScannerController == null) {
                Messages.sprintfError("folderScannerController WAS NULL!!!L!L!!!L - Check FXML fx:id attribute");
            }
            menuBar_topController.init(model_main);
            folderScannerController.init(model_main);
            sortitController.init(model_main, Main.bundle.getString("sortit"), TableType.SORTIT.getType());
            sortedController.init(model_main, Main.bundle.getString("sorted"), TableType.SORTED.getType());
            if (asitisController == null) {
                Messages.sprintf("asitisController WAS NULL!!!L!L!!!L");
            }
            asitisController.init(model_main, Main.bundle.getString("asitis"), TableType.ASITIS.getType());

            sortitController.setShowHideTableButtonIcons(sortitController.hide_btn, true);
            sortedController.setShowHideTableButtonIcons(sortedController.hide_btn, true);
            asitisController.setShowHideTableButtonIcons(asitisController.hide_btn, true);
//
//            if (folderScannerController != null) {
//                folderScannerController.init(model_main);
//            } else {
//                Messages.sprintf("folderScannerController WAS NULL! Deferring initialization...");
//                Platform.runLater(() -> {
//                    if (folderScannerController != null) {
//                        folderScannerController.init(model_main);
//                    } else {
//                        Messages.sprintfError("folderScannerController still null after Platform.runLater");
//                    }
//                });
//            }

        });
    }

    private void initStatistics() {
        TableStatistic sortitTableStatistic = new TableStatistic(sortitController.getAllFilesCopied_lbl(),
                sortitController.getAllFilesSize_lbl(), sortitController.getAllFilesTotal_lbl());
        TableStatistic sortedTableStatistic = new TableStatistic(sortedController.getAllFilesCopied_lbl(),
                sortedController.getAllFilesSize_lbl(), sortedController.getAllFilesTotal_lbl());
        TableStatistic asitisTableStatistic = new TableStatistic(asitisController.getAllFilesCopied_lbl(),
                asitisController.getAllFilesSize_lbl(), asitisController.getAllFilesTotal_lbl());


        this.model_main.tables().setSortIt_table(sortitController.getTable());
        this.model_main.tables().setSorted_table(sortedController.getTable());
        this.model_main.tables().setAsItIs_table(asitisController.getTable());

        this.model_main.tables().setSortit_TableStatistic(sortitTableStatistic);
        this.model_main.tables().setSorted_TableStatistic(sortedTableStatistic);
        this.model_main.tables().setAsitis_TableStatistic(asitisTableStatistic);
    }

    private void layoutTableColumns() {
        double collapsed = 34;
        AnchorPane[] parents = {sortit_table_parent, sorted_table_parent, asitis_table_parent};
        boolean[] shown = {model_main.tables().getSortIt_table().isVisible(), model_main.tables().getSorted_table().isVisible(), model_main.tables().getAsItIs_table().isVisible()};
        int visibles = 0;
        for (boolean b : shown) {
            if (b) visibles++;
        }
        if (visibles == 0) {
            return;
        }
        double inner = tables_hbox.getWidth() - tables_hbox.getPadding().getLeft() - tables_hbox.getPadding().getRight() - tables_hbox.getSpacing() * 2;
        double each = Math.max(0, Math.floor((inner - collapsed * (3 - visibles)) / visibles));
        for (int i = 0; i < 3; i++) {
            double w = shown[i] ? each : collapsed;
            parents[i].setMinWidth(shown[i] ? 0 : collapsed);
            parents[i].setPrefWidth(w);
            parents[i].setMaxWidth(w);
        }
    }

    private void configureTableActions() {
        this.model_main.tables().setDeleteKeyPressed(this.model_main.tables().getSorted_table());
        this.model_main.tables().setDeleteKeyPressed(this.model_main.tables().getSortIt_table());
        this.model_main.tables().setDeleteKeyPressed(this.model_main.tables().getAsItIs_table());
    }

    private void setModelProperties() {
        model_main.setBottomController(bottomController);
        model_main.setMainContainer(main_container);
        model_main.setMainVBox(main_vbox);
        model_main.setTabPaneMain(tabPaneMain);
        model_main.setFolderScannerController(folderScannerController);
        tables_rootPaneNodeLayoutBounds = UI_Tools.getNodeLayoutBounds(tables_rootPane);
    }


}
