package com.girbola.controllers.operate;

import com.girbola.MDir_Stylesheets_Constants;
import com.girbola.Main;
import com.girbola.controllers.main.ModelMain;
import com.girbola.controllers.main.ModelOperate;
import com.girbola.controllers.main.sql.WorkDirSQL;
import com.girbola.fileinfo.FileInfo;
import com.girbola.messages.Messages;
import common.utils.StylesheetUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.concurrent.WorkerStateEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.WindowEvent;

public class OperateFiles {

    private final String ERROR = OperateFiles.class.getSimpleName();

    //    private WorkDirSQL workDirSQL;
    private boolean close;
    private ModelOperate modelOperate = new ModelOperate();
    private List<FileInfo> list;
    private ModelMain modelMain;
    private String sceneNameType;
    private Scene previousScene;
    private EventHandler<WindowEvent> previousCloseHandler;

    WorkDirSQL workDirSQL;

    public OperateFiles(List<FileInfo> list, boolean close, ModelMain modelMain, String sceneNameType) {
        Messages.sprintf("OperateFiles starting...");
        this.list = list;
        this.close = close;
        this.modelMain = modelMain;
        this.sceneNameType = sceneNameType;
        workDirSQL = new WorkDirSQL(Paths.get(Main.conf.getWorkDir()));
        try {
            init();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void init() {
        Main.setProcessCancelled(false);

        try {
            Path workDir = Paths.get(Main.conf.getWorkDir());

            if (!Files.exists(workDir.toRealPath())) {
                Messages.warningText(Main.bundle.getString("cannotFindWorkDir"));
                return;
            }

            Parent parent = null;
            FXMLLoader loader = new FXMLLoader(Main.class.getResource("fxml/operate/OperateDialog.fxml"), Main.bundle);
            parent = loader.load();

            OperateDialogController operateDialogController = (OperateDialogController) loader.getController();
            operateDialogController.init(modelOperate, list);

            previousScene = Main.sceneManager.getWindow().getScene();
            previousCloseHandler = Main.sceneManager.getWindow().getOnCloseRequest();
            Scene operateScene = new Scene(parent);
            StylesheetUtils.applyStylesheets(operateScene, Main.conf.getThemePath(),
                    MDir_Stylesheets_Constants.PALETTE,
                    MDir_Stylesheets_Constants.MAINSTYLE);
            Platform.runLater(() -> {
                Main.sceneManager.getWindow().setScene(operateScene);
            });

            Main.sceneManager.getWindow().setOnCloseRequest(event -> {
                Messages.sprintf("Window close request received");
                event.consume();
                if (!modelOperate.getCancel_btn().isDisabled()) {
                    modelOperate.getCancel_btn().fire();
                }
            });

            initButtons(operateDialogController);
        } catch (IOException ex) {
            Messages.warningText_title(ex.getMessage(), Main.bundle.getString("cannotFindWorkDir"));
        }

    }

    private void initButtons(OperateDialogController dialogController) {
        Messages.sprintf("stage is showing");
        Runnable closeAction = () -> {
            workDirSQL.closeConnection();
            Main.sceneManager.getWindow().setOnCloseRequest(previousCloseHandler);
            Main.sceneManager.getWindow().setScene(previousScene);
        };
        dialogController.readyToCopy(!list.isEmpty(), closeAction);
        if (list.isEmpty()) {
            Messages.warningText("List were empty!");
            return;
        }
        modelOperate.getCopyProcess_values().setTotalFiles(String.valueOf(list.size()));

        modelOperate.getStart_btn().setOnAction(event -> {
            if (modelMain == null || modelMain.getMonitorExternalDriveConnectivity() == null) {
                Messages.sprintfError("Cannot start copying: drive monitor is unavailable");
                return;
            }
            dialogController.copying(() -> {
                Main.setProcessCancelled(true);
                Messages.sprintf("Current file cancelled is: " + modelOperate.getCopyProcess_values().getCopyTo());
            });
            modelMain.getMonitorExternalDriveConnectivity().cancel();
            workDirSQL.loadWorkDir();

            Task<Integer> copy = new Copy(list, modelOperate, modelMain, sceneNameType, close, workDirSQL);
            copy.setOnSucceeded((WorkerStateEvent eventWorker) -> {
                dialogController.copyFinished(closeAction);
                Messages.sprintf("copy succeeded");
            });
            copy.setOnFailed((WorkerStateEvent eventWorker) -> {
                dialogController.copyFinished(closeAction);
                Messages.sprintf("copy failed");
            });
            copy.setOnCancelled((WorkerStateEvent eventWorker) -> {
                dialogController.copyFinished(closeAction);
                Messages.sprintf("copy cancelled");
            });

            Thread copyThread = new Thread(copy, "Copy Thread");
            copyThread.start();
        });
    }
}
