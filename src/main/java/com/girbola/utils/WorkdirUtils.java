package com.girbola.utils;

import com.girbola.*;
import com.girbola.controllers.main.sql.ConfigurationSQLHandler;
import com.girbola.messages.*;
import common.utils.*;
import java.io.*;
import java.nio.file.*;
import javafx.stage.*;

public class WorkdirUtils {

    private boolean isAvailable = false;

    public static boolean isAvailable() {
        Main.conf.getWorkDir();
        return isAvailable();
    }

    public void setAvailable(boolean isAvailable) {
        this.isAvailable = isAvailable;
    }

    public static void browseWorkdir() {
        DirectoryChooser dc = new DirectoryChooser();
        File file = dc.showDialog(Main.getMain_stage());
        if (file != null) {
            if (Files.exists(file.toPath())) {
                String driveSerialNumber = OSHI_Utils.getDriveSerialNumber(file.getAbsolutePath());
                if (driveSerialNumber == null) {
                    Messages.warningText("Can't find current path. Check you folder access");
                    return;
                }

                Messages.sprintf("folder path is now: " + file.toString());
                Main.conf.setWorkDir(file.toString());

                Main.conf.setWorkDirSerialNumber(driveSerialNumber);
                ConfigurationSQLHandler.updateConfiguration();

            } else {
                Messages.warningText("Can't find current path. Check you folder access");
            }

            /*
             * TODO DriveInfo drive = new DriveInfo(aDrivePath, aDriveTotalSize, aConnected,
             * aSelected, aIndentifier); workDir_input.setText(file.toString());
             * conf.setWorkDir(file.toString()); testWritingToWorkdir. if it is possible
             * then continue etc. Myös lisää DriveInfo tässä kohtaan ja tallenna FileSystem
             * info jotta voi sitten testata myöhemmin kokoa. Esim jos laittaa uuden aseman
             * niin se täsmää ja jos ei täsmää niin ilmoitus käyttäjälle? Testaa CD aseman
             * HASHcode ja samoin tikun hashcode. Ehkä niitä voi hyödyntää etsimisessä?
             */

        }
    }


    public static boolean verifyWorkDirectory() {
        if (Main.conf.getWorkDir() == null || Main.conf.getWorkDir().isEmpty()) {
            Messages.warningText(Main.bundle.getString("workDirHasNotBeenSet") + " " + Main.bundle.getString("setWorkdirToContinue"));
            return false;
        }
        return true;
    }

}
