package com.girbola.controllers.operate;

import com.girbola.Main;
import com.girbola.controllers.main.ModelMain;
import com.girbola.controllers.main.ModelOperate;
import com.girbola.controllers.main.tables.TableUtils;
import com.girbola.fileinfo.CopyLifecycleState;
import com.girbola.fileinfo.FileInfo;
import com.girbola.messages.Messages;
import com.girbola.misc.Misc;
import com.girbola.controllers.main.sql.WorkDirSQL;
import com.girbola.sql.SQL_Utils;
import common.utils.FileUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;

import static com.girbola.messages.Messages.sprintf;

public class Copy extends Task<Integer> {

    private final String ERROR = Copy.class.getSimpleName();

    boolean close;
    private AtomicInteger counter;
    private CopyHelper copyHelper;
    private List<FileInfo> list = new ArrayList<>();
    private ModelMain modelMain;
    private ModelOperate modelOperate;
    private Path dest = null;
    private Path source = null;
    private SimpleStringProperty rememberAnswer = new SimpleStringProperty(CopyAnswerType.ASK);
    private String STATE = "";
    private String sceneNameType;
    private WorkDirSQL workDirSQL;
    private int byteRead;
    private long currentSize;

    public Copy(List<FileInfo> list, ModelOperate modelOperate, ModelMain modelMain, String sceneNameType, boolean close, WorkDirSQL workDirSQL) {
        this.list = list;
        this.modelOperate = modelOperate;
        this.modelMain = modelMain;
        this.sceneNameType = sceneNameType;
        this.close = close;
        this.workDirSQL = workDirSQL;
        copyHelper = new CopyHelper(modelMain, modelOperate, this);
    }

//    @Override
//    protected Integer call() throws Exception {
//        if (!initializeWorkDirectory()) {
//            return null;
//        }
//
//        removeDuplicates();
//        processRemainingFiles();
//        modelOperate.getCopyProcess_values().update();
//        return null;
//    }

    @Override
    protected Integer call() throws Exception {

        Path workDir = Paths.get(Main.conf.getWorkDir()).toRealPath();
        if (workDir == null || !Files.isDirectory(workDir)) {
            Messages.errorSmth(ERROR, "Workdir does not exist or is not a directory: " + workDir, null, Misc.getLineNumber(), false);
            return null;
        }
        //copyHelper.handleWorkDirCheck(workDir);


        if (copyHelper.checkProcessCancellation()) {
            cancel();
            return null;
        }

        copyHelper.handleListCheck(list);

        List<FileInfo> duplicatedFiles = new ArrayList<>();

        // Duplicates removal
        Iterator<FileInfo> fileInfoIterator = list.iterator();
        //Removing duplicates before copying
        while (fileInfoIterator.hasNext()) {
            if (Main.getProcessCancelled()) {
                cancel();
                return null;
            }
            FileInfo fileInfo = fileInfoIterator.next();
            Messages.sprintf(fileInfo.getOrgPath() + " getWorkDir file: " + fileInfo.getWorkDir());
            List<FileInfo> duplicateByExactDate = workDirSQL.findDuplicateByExactDate(fileInfo);
            if (!duplicateByExactDate.isEmpty()) {
                duplicatedFiles.add(fileInfo);
                copyHelper.updateIncreaseDuplicatesProcessValues();
                fileInfoIterator.remove();
            }
        }

        // CopyProcess
        for (FileInfo fileInfo : list) {
            if (Main.getProcessCancelled()) {
                cancel();
                return null;
            }
            Messages.sprintf("Copying file: " + fileInfo.getOrgPath() + " dest: " + fileInfo.getWorkDir() + fileInfo.getDestination_Path());
            if (fileInfo.getWorkDir() == null || fileInfo.getWorkDir().isEmpty()
                    || !Files.isDirectory(Paths.get(fileInfo.getWorkDir()))) {
                Messages.warningText(Main.bundle.getString("workDirDoesNotExist"));
                cancel();
                break;
            }

            source = Paths.get(fileInfo.getOrgPath());
            dest = Paths.get(fileInfo.getWorkDir() + fileInfo.getDestination_Path());

            fileInfo.setDestination_Path(FileUtils.parseWorkDir(dest.toString(), fileInfo.getWorkDir()));
            fileInfo.setCopied(false);
            fileInfo.setCopyLifecycleState(CopyLifecycleState.NEW);

            CopyState duplicates = workDirSQL.findDuplicates(fileInfo);

            if (duplicates == CopyState.DUPLICATE) {
                copyHelper.updateIncreaseDuplicatesProcessValues();
                continue;
            }

            STATE = CopyState.COPY.getType();
            if (Files.isRegularFile(source)) {
                Path resolvedDest = CopyHelper.resolveDestinationPath(source, dest);
                if (resolvedDest == null) {
                    copyHelper.updateIncreaseDuplicatesProcessValues();
                    continue;
                }
                if (!resolvedDest.equals(dest)) {
                    dest = resolvedDest;
                    STATE = CopyState.RENAME.getType();
                }
                fileInfo.setDestination_Path(FileUtils.parseWorkDir(dest.toString(), fileInfo.getWorkDir()));
            }

            if (!workDirSQL.insertFileInfo(fileInfo)) {
                cancel();
                return null;
            }

            if (Main.getProcessCancelled()) {
                cancel();
                return null;
            }

            if (Files.exists(source)) {
                boolean cancellation = copyHelper.checkCancellation(fileInfo, dest);
                if (cancellation) {
                    Main.setProcessCancelled(true);
                    break;
                }
//			TODO	duplicates ei toimi oikein. Korjaa!!!!

                Messages.sprintf("source is: " + source + " dest: " + dest);
                copyHelper.updateSourceAndDestProcessValues(source, dest);

//                    List<FileInfo> findPossibleExistsFoldersInWorkdir = modelMain.getWorkDir_Handler().findPossibleExistsFoldersInWorkdir(fileInfo);

                fileInfo.setDestination_Path(FileUtils.parseWorkDir(dest.toString(), fileInfo.getWorkDir()));

                fileInfo.setCopyLifecycleState(CopyLifecycleState.PROCESS);

                if (!workDirSQL.insertFileInfo(fileInfo)) {
                    cancel();
                    return null;
                }

                SimpleIntegerProperty answer = new SimpleIntegerProperty(-1);

                CopyState copyState = CopyState.valueOf(STATE);
                switch (copyState) {
                    case COPY:
                        Messages.sprintf("Copying file: " + source + " to: " + dest);
                        if (Files.exists(source)) {
                            if (copyHelper.copyFile(fileInfo, source, dest, STATE, answer, modelOperate)) {
                                copyHelper.updateSourceAndDestProcessValues(source, dest);
                                copyHelper.updateIncreaseCopyingProcessValues();
                            }
                        } else {
                            Messages.sprintfError("Source file did not exists!: " + source);
                            fileInfo.setCopied(false);
                            fileInfo.setCopyLifecycleState(CopyLifecycleState.NEW);
                        }

                        break;
                    case RENAME:
                        Messages.sprintf("Renaming file: " + source + " to: " + dest);
                        if (copyHelper.copyFile(fileInfo, source, dest, STATE, answer, modelOperate)) {
                            copyHelper.updateIncreaseRenamedProcessValues();
                        }
                        break;
                    case BROKENFILE:
                        Messages.sprintfError("Broken file were found. Filename: " + fileInfo.getOrgPath());
                        break;
                    default:
                        Messages.sprintfError("Unknown copy state. " + copyState + " Filename: " + fileInfo.getOrgPath());
                        break;
                }

                if (!workDirSQL.insertFileInfo(fileInfo)) {
                    cancel();
                    return null;
                }

                Messages.sprintf("Dest: " + dest + " STATE: " + STATE);

                copyHelper.updateFilesLeftCounter();
                source = null;
                dest = null;
                STATE = "";
            }
            if (Main.getProcessCancelled()) {
                cancel();
                return null;
            }
        }
        if (Main.getProcessCancelled()) {
            cancel();
            return null;
        }
        modelOperate.getCopyProcess_values().update();
        return null;
    }

    @Override
    protected void failed() {
        modelOperate.stopTimeLine();

        TableUtils.refreshAllTableContent(modelMain.tables());
//			modelOperate.doneButton(sceneNameType, close);
        Messages.errorSmth(ERROR, "Something went wrong", null, Misc.getLineNumber(), false);
    }

    @Override
    protected void cancelled() {
        Messages.sprintf("OperateFiles COPY were cancelled");
        modelOperate.stopTimeLine();
        TableUtils.refreshAllTableContent(modelMain.tables());
    }

    @Override
    protected void running() {
        if (!isRunning()) {
            Messages.sprintf("OperateFiles running were stopped");
        } else {
//                Platform.runLater(() -> {
//                    modelOperate.getStart_btn().setDisable(true);
//                    modelOperate.getCancel_btn().setDisable(false);
//                });
        }
    }

    @Override
    protected void succeeded() {
        Messages.sprintf("OperateFiles COPY were succeeded");
        modelOperate.stopTimeLine();
        modelOperate.stopTimeLine();
        Messages.sprintf("Closing workdir connection");
        SQL_Utils.commitChanges(workDirSQL.getConnection());
        workDirSQL.closeConnection();
        Task<Void> saveWorkDirToDatabase = new Task<Void>() {
            @Override
            protected Void call() throws Exception {

                TableUtils.updateAllFolderInfos(modelMain.tables());
                TableUtils.refreshAllTableContent(modelMain.tables());
                return null;
            }
        };
        // @formatter:on
        saveWorkDirToDatabase.setOnSucceeded((eventti) -> {
            Messages.sprintf("saveWorkDirListToDatabase finished success!");
            workDirSQL.closeConnection();
//				writeToDatabase();
        });
        saveWorkDirToDatabase.setOnCancelled((eventti) -> {
            Messages.sprintfError("saveWorkDirListToDatabase finished success!");
            workDirSQL.closeConnection();
//				writeToDatabase();

        });
        saveWorkDirToDatabase.setOnFailed((eventti) -> {
            Messages.sprintf("saveWorkDirToDatabase Task failed!");
            workDirSQL.closeConnection();
//				writeToDatabase();

        });

        Thread savingWorkDirContent = new Thread(saveWorkDirToDatabase, "Saving workDir content");
        savingWorkDirContent.setDaemon(true);
        savingWorkDirContent.start();

        sprintf("OperateFiles succeeded");
    }

    private void cleanup() {
        modelOperate.stopTimeLine();
        modelOperate.doneButton(sceneNameType, close);
        TableUtils.refreshAllTableContent(modelMain.tables());

        try {
            workDirSQL.closeConnection();
        } catch (Exception e) {
            Messages.sprintfError("Error closing DB: " + e.getMessage());
        }
    }

}
