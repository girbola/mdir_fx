
package com.girbola.configuration;

import com.girbola.controllers.main.ModelMain;
import com.girbola.messages.Messages;


public class Configuration extends ConfigurationDefaults {

    private static final String ERROR = Configuration.class.getSimpleName();

    private ModelMain model_Main;

    private final String programName = "MDir - Image and Video Organizer";

    public String getProgramName() { return programName; }

    public Configuration() { Messages.sprintf("Configuration instantiated..."); }
//
//    public boolean loadConfig_SQL() throws SQLException {
//        Messages.sprintf("Loading SQL config: " + Main.conf.getAppDataPath(), Main.conf.getConfiguration_db_fileName());
//        Connection connection = FileInfoSqlConnectionFactory.connectToDatabase(Main.conf.getAppDataPath(), Main.conf.getConfiguration_db_fileName());
//
//        if (SQL_Utils.isDbConnected(connection)) {
//            connection.setAutoCommit(false);
//            ConfigurationSQLHandler.loadConfiguration(Main.conf);
//            Messages.sprintf("Loading stopped. SQL config: " + Main.conf.getWorkDir());
//            try {
//                connection.close();
//            } catch (Exception e) {
//                e.printStackTrace();
//                return false;
//            }
//            return true;
//        } else {
//            System.err.println("Couldn't connect to database");
//            return false;
//        }
//
//    }

    public void setModel(ModelMain model) {
        this.model_Main = model;
    }

    public ModelMain getModel() {
        return this.model_Main;
    }

    public void applyPersistedSettings(Configuration source) {
        setBetterQualityThumbs(source.isBetterQualityThumbs());
        setConfirmOnExit(source.isConfirmOnExit());
        setId_counter(source.getId_counter().get());
        setShowFullPath(source.isShowFullPath());
        setShowHints(source.isShowHints());
        setShowTooltips(source.isShowTooltips());
        setCurrentTheme(source.getCurrentTheme());
        setThemePath(source.getThemePath());
        setVlcPath(source.getVlcPath());
        setVlcSupport(source.isVlcSupport());
        setSaveDataToHD(source.isSaveDataToHD());
        setWindowStartPosX(source.getWindowStartPosX());
        setWindowStartPosY(source.getWindowStartPosY());
        setWindowStartWidth(source.getWindowStartWidth());
        setWindowStartHeight(source.getWindowStartHeight());
        setImageViewXProperty(source.getImageViewXPosition());
        setImageViewYProperty(source.getImageViewYPosition());
        setWorkDirSerialNumber(source.getWorkDirSerialNumber());
        if (source.getWorkDir() != null && !source.getWorkDir().isBlank()) {
            setWorkDir(source.getWorkDir());
        }
    }

}
