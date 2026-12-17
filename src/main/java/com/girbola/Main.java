/*
 * Copyright (C) 2026 Marko Lokka
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.girbola;

import com.girbola.app.ApplicationContext;
import com.girbola.concurrency.ConcurrencyUtils;
import com.girbola.configuration.Configuration;
import com.girbola.configuration.ConfigurationSqlConnection;
import com.girbola.configuration.VLCJDiscovery;
import com.girbola.controllers.folderscanner.SelectedFolder;
import com.girbola.controllers.loading.LoadingProcessTask;
import com.girbola.controllers.main.MainController;
import com.girbola.controllers.main.ModelMain;
import com.girbola.controllers.main.SQLTableEnums;
import com.girbola.controllers.main.loadfileinfostableviews.LoadFileInfosBackToTableViews;
import com.girbola.controllers.main.sql.ConfigurationSQLHandler;
import com.girbola.controllers.main.tables.TableUtils;
import com.girbola.messages.Messages;
import com.girbola.messages.html.HTMLClass;
import com.girbola.misc.Misc;
import com.girbola.persistence.fileinfo.FileInfoSqlConnectionFactory;
import com.girbola.persistence.selectedfolderinfo.SelectedFolderInfoDao;
import com.girbola.sql.SQL_Utils;
import common.utils.StylesheetUtils;
import common.utils.date.SimpleDates;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.List;
import java.util.ListResourceBundle;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Service;
import javafx.concurrent.Task;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static com.girbola.controllers.misc.Misc_GUI.autoResizeColumns;

public class Main extends Application {

    private static final String ERROR = Main.class.getSimpleName();

    private static final Logger logger = LoggerFactory.getLogger(Main.class);

    private static RandomAccessFile lockFile;
    private static FileLock fileLock;

    private final ApplicationContext applicationContext = new MainApplicationContext();
    private final ModelMain model_main = new ModelMain(applicationContext);
    private Scene primaryScene;
    private StageControl stageControl;
    private Service<Boolean> load_FileInfosBackToTableViews = null;
    private Task<Void> mainTask;
    private StartupSplash startupSplash;
    private static AtomicBoolean changed = new AtomicBoolean(false);
    private static AtomicBoolean processCancelled = new AtomicBoolean(false);
    private static Stage main_stage;
    public static Configuration conf = new Configuration();
    public static LoadingProcessTask lpt;
    public static Locale locale;
    public static ResourceBundle bundle;
    public static SceneSwitcher sceneManager = new SceneSwitcher();
    public static SimpleDates simpleDates = new SimpleDates();

    public static final boolean DEBUG = true;
    public static final boolean DEBUG_CONF = false;
    public static final String country = "EN";
    public static final String lang = "en";

    public static final String APP_NAME = "MDir - Image and Video Organizer";
    public static final String APP_VERSION = "1.0.0";
    public static final String APP_AUTHOR = "Marko Lokka";
    public static final String APP_EMAIL = "girbola9@gmail.com";
    public static final String APP_WEBSITE = "https://github.com/girbola/mdir_fx";
    public static final String APP_COPYRIGHT = "Copyright (c) 2026 All right reserved.";
    public static final String APP_LICENSE = "GNU GPL v3 or later";

    private static final String BUNDLE_PATH = "bundle/lang";

    private record StartupData(Configuration configuration, List<SelectedFolder> selectedFolders) {}

    @Override
    public void init() throws Exception {
        super.init();

        if (lang == null || country == null) {
            throw new IllegalStateException("Language or country code not initialized");
        }

        try {
            locale = Locale.of(lang, country);
            if (locale == null) {
                Messages.sprintfError("Locale was null");
                Platform.exit();
                return;
            }
            if (country.equals("EN") && lang.equals("en") || country.equals("FI") && lang.equals("fi") || country.equals("SV") && lang.equals("sv")) {
                Messages.sprintf("Locale is: " + locale.getLanguage() + ", " + locale.getCountry());
            } else {
                Messages.sprintfError("Locale is: " + locale.getLanguage() + ", " + locale.getCountry());
                Platform.exit();
            }
            boolean loadSpecificBundle = loadSpecificBundle();
            if (!loadSpecificBundle) {
                boolean loadDefaultBundle = loadDefaultBundle();
                if (!loadDefaultBundle) {
                    Messages.sprintfError("Unable to load default bundle");
                    Platform.exit();
                } else {
                    Messages.sprintf("=====Successfully loaded default resource bundle: " + bundle.getString("startBatchCopy"));
                }
            }
        } catch (MissingResourceException e) {
            boolean loadedDefault = loadDefaultBundle();
            if (bundle == null || !loadedDefault) {
                Messages.sprintfError("Unable to load default bundle");
            }

        }
    }
    /*private boolean loadSpecificBundle() throws MissingResourceException {
        // Add these imports at the top of your file
        // import org.apache.log4j.Logger;


        logger.debug("Attempting to load bundle:");
        logger.debug("- BUNDLE_PATH: " + BUNDLE_PATH);
        logger.debug("- Locale country: " + locale.getCountry());
        logger.debug("- Locale language: " + locale.getLanguage());
        logger.debug("- ClassLoader: " + Main.class.getClassLoader());

        try {
            URL resourceURL = Main.class.getClassLoader().getResource(BUNDLE_PATH.replace(".", "/") + ".properties");
            logger.debug("- Looking for resource at: " + (resourceURL != null ? resourceURL : "not found"));

            bundle = ResourceBundle.getBundle(BUNDLE_PATH, locale, Main.class.getClassLoader());

            logger.debug("- Bundle loaded: " + bundle.getClass().getName());
            logger.debug("- Bundle locale: " + bundle.getLocale());
            logger.debug("- Available keys: " + String.join(", ", bundle.keySet()));

            if (bundle != null) {
                Messages.sprintf("=====Successfully loaded specific resource bundle: " + bundle.getString("startBatchCopy"));
                return true;
            }
        } catch (MissingResourceException e) {
            logger.error("Failed to load bundle: " + e.getMessage());
            logger.error("- Cause: " + e.getCause());
            logger.error("- Key: " + e.getKey());
            logger.error("- Expected path: " + e.getClassName());
            throw e;
        }

        logger.warn("Locale NOT initialized: country=" + locale.getCountry() + ", language=" + locale.getLanguage());
        return false;
    }*/

    private boolean loadSpecificBundle() throws MissingResourceException {
        bundle = ResourceBundle.getBundle(BUNDLE_PATH, locale, Main.class.getClassLoader());
        if (bundle != null) {
            Messages.sprintf("=====Successfully loaded specific resource bundle: " + bundle.getString("startBatchCopy"));
            return true;
        }
        Messages.sprintf("Locale NOT initialized: country=" + locale.getCountry() + ", language=" + locale.getLanguage());
        return false;
    }

    private boolean loadDefaultBundle() {
        try {
            bundle = ResourceBundle.getBundle(BUNDLE_PATH);

            Messages.sprintf("=====Successfully loaded default resource bundle. startBatchCopy = " + bundle.getString("startBatchCopy"));
            return true;
        } catch (MissingResourceException defaultEx) {
            boolean fallingBack = loadFallbackBundle();
            if (bundle.getString("startBatchCopy").equals("Start Batch Copy") && bundle != null && fallingBack) {
                Messages.sprintf("Fallback bundle were loaded successfully: " + bundle.toString());
                return true;
            } else {
                Messages.sprintfError("Cannot load bundle!");
                return false;
            }
        }
    }

    private boolean loadFallbackBundle() {
        bundle = new MinimalFallbackBundle();
        if (bundle != null) {
            return true;
        }
        return false;
    }

    private static class MinimalFallbackBundle extends ListResourceBundle {
        @Override
        protected Object[][] getContents() {
            return new Object[][]{{"startBatchCopy", "Start Batch Copy"}, {"error.general", "An error occurred"}, {"button.ok", "OK"},
                    // Add other essential messages
            };
        }
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        if (!acquireSingleInstanceLock()) {
            Messages.sprintfError("Another instance of " + APP_NAME + " is already running!");
            Platform.exit();
            return;
        }

        if (!Misc.checkOS()) {
            Messages.sprintfError("Your OS: " + Misc.getCurrentOs() + " is not supported yet" + "\n\n" + "Please visit our homepage: " + HTMLClass.programHomePage);
            Platform.exit();
            return;
        }

        startupSplash = new StartupSplash();
        startupSplash.show();
        primaryStage.setOpacity(0.0);
        stageControl = new StageControl(model_main, primaryStage);

        mainTask = new Task<>() {
            @Override
            protected Void call() {
                updateMessage(bundle.getString("startupPreparing"));
                setMain_stage(primaryStage);
                setChanged(false);
                conf.setModel(model_main);
                conf.createProgramPaths();
//                ConfigurationSQLHandler.loadConfiguration(Main.conf);

                Messages.sprintf("\n╔════════════════════════════════════════╗");
                Messages.sprintf("║  SYSTEM INFORMATION                    ║");
                Messages.sprintf("╚════════════════════════════════════════╝");

                Messages.sprintf("  File Encoding:     " + System.getProperty("file.encoding"));
                Messages.sprintf("  Default Charset:   " + String.valueOf(java.nio.charset.Charset.defaultCharset()));
                Messages.sprintf("  Configuration:     " + conf.toString());
                Messages.sprintf("  Java Version:      " + System.getProperty("java.version"));
                Messages.sprintf("  JavaFX Version:    " + System.getProperty("javafx.version"));
                System.setProperty("javafx.verbose", "false");

//                GraphicsEnvironment ge = GraphicsEnvironment
//                        .getLocalGraphicsEnvironment();

                Messages.sprintf("Created program path and loaded config. The workDir should something else than NULL? " + conf.getWorkDir());

                FXMLLoader main_loader = null;

                Parent parent = null;
                try {
                    main_loader = new FXMLLoader(getClass().getResource("fxml/main/Main.fxml"), bundle);

                    parent = main_loader.load();
                } catch (Exception ex) {
                    throw new IllegalStateException("Failed to load main window", ex);
                }
                primaryStage.getIcons().add(new Image(Objects.requireNonNull(Main.class.getResourceAsStream("/img/mdir_m2_icon.png"))));

                try {
                    if (Taskbar.isTaskbarSupported()
                            && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                        Taskbar.getTaskbar().setIconImage(
                                Toolkit.getDefaultToolkit().getImage(
                                        Main.class.getResource("/img/mdir_m2_icon.png")
                                )
                        );
                    }
                } catch (UnsupportedOperationException e) {
                    Messages.sprintfError("AWT Taskbar is not supported on this platform: " + e.getMessage());
                } catch (Exception e) {
                    Messages.sprintfError("Error setting AWT Taskbar icon: " + e.getMessage());
                }

                /*
                             primaryStage.getIcons().add(new Image(Objects.requireNonNull(
                        Main.class.getResourceAsStream("/img/mdir_m2_icon.png")
                )));

                // 2. macOS Dock-kuvake (Suojattu tarkistuksilla)
                try {
                    if (Taskbar.isTaskbarSupported()) {
                        Taskbar taskbar = Taskbar.getTaskbar();
                        if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                            java.awt.Image macIcon = Toolkit.getDefaultToolkit().getImage(
                                    Main.class.getResource("/img/mdir_m2_icon.png")
                            );
                            taskbar.setIconImage(macIcon);
                        }
                    }
                } catch (Exception e) {
                    // Hiljennetään virhe, jos alusta ei tue AWT Taskbaria
                    Messages.sprintf("AWT Taskbar ei ole tuettu tällä alustalla: " + e.getMessage());
                }

                 */

                primaryScene = new Scene(parent);

                parent.applyCss();
                parent.layout();

                primaryScene.setFill(javafx.scene.paint.Color.rgb(45, 45, 45));

                StylesheetUtils.applyStylesheets(
                        primaryScene,
                        conf.getThemePath(),
                        MDir_Stylesheets_Constants.PALETTE,
                        MDir_Stylesheets_Constants.MAINSTYLE);

                primaryScene.widthProperty().addListener((observableValue, number, t1) -> Messages.sprintf("wdth: " + t1));

                MainController mainController = (MainController) main_loader.getController();
                mainController.initialize(model_main);
                // ScenicView.show(parent);
                return null;
            }
        };

        mainTask.setOnSucceeded(event -> {
            try {
                sceneManager.setWindow(primaryStage);
                sceneManager.setScene_main(primaryScene);
                primaryStage.setScene(primaryScene);
                primaryStage.show();
                model_main.getBottomController().initBottomWorkdirMonitors();
                model_main.getFolderScannerController().initFolderScanner();
                startupSplash.toFront();
                startConfigurationLoad(primaryStage);
            } catch (RuntimeException ex) {
                logger.error("Main window initialization failed", ex);
                Messages.sprintfError("Main window initialization failed: " + ex);
                startupSplash.close();
                Platform.exit();
            }
        });
        mainTask.setOnFailed(event -> {
            Messages.sprintfError("Main Task failed!!!");
            logger.error("Main task failed", mainTask.getException());
            startupSplash.close();
            Messages.sprintf("Something went wrong while loading main window");
            System.exit(1);
        });

        mainTask.setOnCancelled(event -> {
            Messages.sprintf("Main Task cancelled");
            startupSplash.close();
            Platform.exit();
        });

        startupSplash.bind(mainTask, bundle.getString("startupPreparing"));
        Thread mainTaskTh = new Thread(mainTask, "mainTaskTh");
        mainTaskTh.setDaemon(false);
        Messages.sprintf("main succeeded");
        mainTaskTh.start();
    }

    private void startConfigurationLoad(Stage primaryStage) {
        Task<StartupData> task = new Task<>() {
            @Override
            protected StartupData call() throws Exception {
                updateMessage(bundle.getString("startupConfiguration"));
                Configuration loaded = new Configuration();
                if (!ConfigurationSQLHandler.loadConfiguration(loaded)) {
                    throw new IllegalStateException("Could not load configuration");
                }
                List<SelectedFolder> selectedFolders;
                try (Connection connection = ConfigurationSqlConnection.connectToDatabase(
                        conf.getAppDataPath(), conf.getConfiguration_db_fileName())) {
                    if (!SQL_Utils.isDbConnected(connection)) {
                        throw new IllegalStateException("Could not connect to configuration database");
                    }
                    boolean hasSelectedFolders;
                    try (ResultSet tables = connection.getMetaData().getTables(
                            null, null, SQLTableEnums.SELECTEDFOLDERS.getType(), new String[]{"TABLE"})) {
                        hasSelectedFolders = tables.next();
                    }
                    if (hasSelectedFolders) {
                        selectedFolders = SelectedFolderInfoDao.readSelectedFolders(connection);
                    } else {
                        Messages.sprintf("No selected folders table found");
                        selectedFolders = List.of();
                    }
                }
                updateMessage(bundle.getString("startupVlc"));
                VLCJDiscovery.initVlc(loaded);
                return new StartupData(loaded, selectedFolders);
            }
        };
        task.setOnSucceeded(event -> {
            try {
                StartupData data = task.getValue();
                conf.applyPersistedSettings(data.configuration());
                SelectedFolderInfoDao.addSelectedFolders(model_main, data.selectedFolders());
                startSavedDataLoad(primaryStage);
            } catch (RuntimeException ex) {
                logger.error("Applying startup configuration failed", ex);
                Messages.sprintfError("Applying startup configuration failed: " + ex);
                primaryStage.setOnCloseRequest(e -> model_main.exitProgram_NOSAVE());
                finishStartup(primaryStage);
            }
        });
        task.setOnFailed(event -> {
            logger.error("Configuration loading failed", task.getException());
            Messages.sprintfError("Configuration loading failed: " + task.getException());
            primaryStage.setOnCloseRequest(e -> model_main.exitProgram_NOSAVE());
            finishStartup(primaryStage);
        });
        task.setOnCancelled(event -> {
            Messages.sprintfError("Configuration loading was cancelled");
            primaryStage.setOnCloseRequest(e -> model_main.exitProgram_NOSAVE());
            finishStartup(primaryStage);
        });
        startupSplash.bind(task, bundle.getString("startupConfiguration"));

        Thread thread = new Thread(task, "configuration-loader");
        thread.setDaemon(true);
        thread.start();
    }

    private void startSavedDataLoad(Stage primaryStage) {
        Messages.sprintf("Loading workdir content: " + conf.getAppDataPath()
                + " filename: " + conf.getConfiguration_db_fileName());
        load_FileInfosBackToTableViews = new LoadFileInfosBackToTableViews(model_main, (LoadingProcessTask) null);
        load_FileInfosBackToTableViews.setOnSucceeded(event -> {
            if (!Boolean.TRUE.equals(load_FileInfosBackToTableViews.getValue())) {
                Messages.warningText("Can't load previous session!");
                primaryStage.setOnCloseRequest(e -> model_main.exitProgram_NOSAVE());
                finishStartup(primaryStage);
                return;
            }
            Messages.sprintf("LoadFileInfosBackToTableViews succeeded");
            try {
                model_main.tables().registerTableViewObsListener();
                primaryStage.setOnCloseRequest(model_main.exitProgram);
                TableUtils.refreshAllTableContent(model_main.tables());
                Messages.sprintf("LoadFileInfosBackToTableViews succeeded: " + Paths.get(conf.getWorkDir()));
                model_main.getMonitorExternalDriveConnectivity().restart();
                autoResizeColumns(model_main.tables().getSorted_table(), 10d);
                autoResizeColumns(model_main.tables().getSortIt_table(), 10d);
                autoResizeColumns(model_main.tables().getAsItIs_table(), 10d);
            } finally {
                finishStartup(primaryStage);
            }
        });
        load_FileInfosBackToTableViews.setOnCancelled(event -> {
            Messages.sprintfError("LoadFileInfosBackToTableViews cancelled");
            primaryStage.setOnCloseRequest(e -> model_main.exitProgram_NOSAVE());
            finishStartup(primaryStage);
        });
        load_FileInfosBackToTableViews.setOnFailed(event -> {
            logger.error("LoadFileInfosBackToTableViews failed", load_FileInfosBackToTableViews.getException());
            Messages.sprintfError("LoadFileInfosBackToTableViews failed: " + load_FileInfosBackToTableViews.getException());
            primaryStage.setOnCloseRequest(e -> model_main.exitProgram_NOSAVE());
            finishStartup(primaryStage);
        });
        startupSplash.bind(load_FileInfosBackToTableViews, bundle.getString("startupRestoring"));
        load_FileInfosBackToTableViews.start();
    }

    private void finishStartup(Stage primaryStage) {
        primaryStage.setOpacity(1.0);
        startupSplash.close();
        primaryStage.toFront();
    }

    public static boolean getProcessCancelled() {
        return processCancelled.get();
    }

    public static void setProcessCancelled(boolean aProcessCancelled) {
        processCancelled.set(aProcessCancelled);
        Messages.sprintf("Process has been set to cancel= " + aProcessCancelled);
        if (aProcessCancelled) {
            ConcurrencyUtils.stopExecThreadNow();
        }
    }

    /**
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }

    public static boolean getChanged() {
        return changed.get();
    }

    public static void setChanged(boolean value) {
        if (value == true && changed.get() == true) {
            return;
        }
        changed.set(value);
        if (changed.get() == true) {
            Platform.runLater(() -> {
                getMain_stage().setTitle("");
                getMain_stage().setTitle("* " + conf.getProgramName());
            });
        } else {
            Platform.runLater(() -> {
                getMain_stage().setTitle("");
                getMain_stage().setTitle(conf.getProgramName());
            });
        }
    }

    public static Stage getMain_stage() {
        return main_stage;
    }

    public static void setMain_stage(Stage main_stage) {
        Main.main_stage = main_stage;
    }

    @Override
    public void stop() throws Exception {
        super.stop();
        Main.setProcessCancelled(true);
        Messages.sprintf("Stopping app");
        model_main.getMonitorExternalDriveConnectivity().cancel();

        ConfigurationSQLHandler.closeConnection();
//        model_main.getSqlConfigurationHandler().closeConfigurationConnection();

        Messages.sprintf("Configuration connection closed");

        ConcurrencyUtils.stopAllExecThreadNow();
        FileInfoSqlConnectionFactory.closeAllConnections();
        releaseSingleInstanceLock();
        Messages.sprintf("Program has ended. Exiting...");
        Platform.exit();
    }

    private boolean acquireSingleInstanceLock() {
        try {
            String tempDir = System.getProperty("java.io.tmpdir");
            File lockFileObj = new File(tempDir, "mdir_application.lock");
            lockFile = new RandomAccessFile(lockFileObj, "rw");
            fileLock = lockFile.getChannel().tryLock();

            if (fileLock == null) {
                lockFile.close();
                return false;
            }

            Messages.sprintf("Single instance lock acquired successfully");
            return true;
        } catch (IOException e) {
            Messages.sprintfError("Failed to acquire single instance lock: " + e.getMessage());
            return false;
        }
    }

    private void releaseSingleInstanceLock() {
        try {
            if (fileLock != null && fileLock.isValid()) {
                fileLock.release();
                Messages.sprintf("Single instance lock released");
            }
            if (lockFile != null) {
                lockFile.close();
            }
        } catch (IOException e) {
            Messages.sprintfError("Error releasing single instance lock: " + e.getMessage());
        }
    }

    public static void centerWindowDialog(Stage stage) {
        Messages.sprintf("centerWindowDialog...");
        if (Main.conf.getWindowStartPosX() > 0) {
            stage.setOnShowing(ev -> {
                Platform.runLater(() -> {
                    stage.setX(Main.conf.getWindowStartPosX() + (Main.conf.getWindowStartWidth() / 2) - (stage.getWidth() / 2));
                    stage.setY((Main.conf.getWindowStartPosY() + (Main.conf.getWindowStartHeight() / 2) - stage.getHeight() / 2));
                });
            });
        }
    }

    private static final class MainApplicationContext implements ApplicationContext {

        @Override
        public Configuration getConfiguration() {
            return Main.conf;
        }

        @Override
        public ResourceBundle getBundle() {
            return Main.bundle;
        }

        @Override
        public SceneSwitcher getSceneManager() {
            return Main.sceneManager;
        }

        @Override
        public boolean isChanged() {
            return Main.getChanged();
        }

        @Override
        public void setChanged(boolean changed) {
            Main.setChanged(changed);
        }

        @Override
        public boolean isProcessCancelled() {
            return Main.getProcessCancelled();
        }

        @Override
        public void setProcessCancelled(boolean processCancelled) {
            Main.setProcessCancelled(processCancelled);
        }
    }
}
