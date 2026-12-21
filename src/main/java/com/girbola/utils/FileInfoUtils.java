package com.girbola.utils;

import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifDirectoryBase;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.exif.ExifThumbnailDirectory;
import com.girbola.Main;
import com.girbola.controllers.datefixer.utils.MetadataField;
import com.girbola.controllers.main.tables.model.FolderInfo;
import com.girbola.drive.DriveInfo;
import com.girbola.fileinfo.FileInfo;
import com.girbola.filelisting.GetAllMediaFiles;
import com.girbola.filelisting.ValidatePathUtils;
import com.girbola.messages.Messages;
import com.girbola.misc.Misc;
import common.media.DateTaken;
import common.media.VideoDateFinder;
import common.utils.FileNameParseUtils;
import common.utils.FileUtils;
import common.utils.ImageUtils;
import common.utils.OSHI_Utils;
import common.utils.date.DateUtils;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static com.girbola.messages.Messages.sprintf;
import static common.media.DateTaken.getMetaDataCreationDate;
import static common.media.DateTaken.readMetaData;
import static common.utils.FileUtils.createDirectoryStream;
import static common.utils.FileUtils.filter_directories;
import static common.utils.FileUtils.getExtension;
import static common.utils.FileUtils.supportedVideo;


public class FileInfoUtils {

    private final static String ERROR = FileInfoUtils.class.getSimpleName();

   /* public static FileInfo createFileInfo(Path path) throws IOException {

        String sourceDriveSerialNumber = OSHI_Utils.getDriveSerialNumber((path.getRoot()).toString());
        if(sourceDriveSerialNumber == null) {
            sourceDriveSerialNumber = OSHI_Utils.getDriveSerialNumber((path.getRoot()).toString());
        }

        Messages.sprintf("--------------createFileInfo: " + path);
        if (!Files.isRegularFile(path)) {
            Messages.sprintf("File were not a regular file: " + path);
            return null;
        }
        int fileInfoId = -1;

        if (Main.conf.getId_counter() != null) {
            fileInfoId = Main.conf.getId_counter().incrementAndGet();
        } else { // for the test cases and running program first time
            fileInfoId = 1;
        }

        try {
            FileInfo fileInfo = new FileInfo(path.toString(), fileInfoId);

            if (FileUtils.supportedImage(path)) {
                setImage(fileInfo);

//                boolean tryParseDateTime2 = FileNameParseUtils.tryParseDateTime(fileInfo);
//
//                boolean tryParseDateTime = tryParseDateTime(fileInfo);
//                String imageDifferenceHash = ImageUtils.calculateImagePHash(fileName);
//                String imageDifferenceHash = "";
//                long start = System.currentTimeMillis();
                Metadata metaData = DateTaken.getMetaData(fileName);
//                if (metaData == null) {
//                    Messages.sprintf("metaData were null!");
//                    fileInfo.setBad(true);
//                    boolean found = tryFileNameDate(fileInfo);
//                    Messages.sprintf("found???: " + found);
//                    if (found) {
//                        FileInfoUtils.setSuggested(fileInfo);
//                    } else {
//                        FileInfoUtils.setBad(fileInfo);
//                    }
//
//
//                    return null;
//                }
                for (Directory directory : metaData.getDirectories()) {
                    if (directory.getName().equals("File")) {
                        Messages.sprintf("directory: " + directory.getName());
                        try {
                            String fileNameeee = directory.getString(FileSystemDirectory.TAG_FILE_NAME);
                            String fSize = directory.getString(FileSystemDirectory.TAG_FILE_SIZE);
                            String modified = directory.getString(FileSystemDirectory.TAG_FILE_MODIFIED_DATE);
                            Messages.sprintf("00000Filename" + fileName + "fileNameeee:::: " + fileNameeee + " (Long.parseLong(fSize) == Files.size(fileName):::: " + (Long.parseLong(fSize) == Files.size(fileName)) + " modified:::: " + modified);
                        } catch (Exception e) {

                fileInfo.setSize(Files.size(path));
            } else if (FileUtils.supportedVideo(path)) {
                setVideo(fileInfo);
                fileInfo.setSize(Files.size(path));
                boolean metaDataFound = getVideoDateTaken(path, fileInfo);
                if (!metaDataFound) {
                    fileInfo.setBad(true);
                }
            } else if (FileUtils.supportedRaw(path)) {
                setRaw(fileInfo);
                tryToGetCreationDateTime(path, fileInfo);
                String imageDifferenceHash = ImageUtils.calculateRAWImagePHash(path.toAbsolutePath());
                fileInfo.setImageDifferenceHash(imageDifferenceHash);
                fileInfo.setSize(Files.size(path));
            } else {
                Messages.sprintf("Cannot create FileInfo: " + path);
                Messages.sprintfError("Something went wrong and this file can't be created: " + path);
                return null;
            }

            fileInfo.setFileHistories(Arrays.asList(LocalDateTime.now() + " FileInfo created. PATH=" + fileInfo.getOrgPath()));

            return fileInfo;
        } catch (IOException e) {
            Messages.sprintfError("IOException while processing file: " + path + " - " + e.getMessage());
            throw e;
        }
    }

    public static long tryToGetCreationDateTime(Path fileName, FileInfo fileInfo) {
        try {
            boolean metaDataFound = handleMetadataInformation(fileName, fileInfo);
            if (!metaDataFound) {
                return FileNameParseUtils.tryParseDateTimeAsLong(fileInfo);
            }
            return metaDataFound ? fileInfo.getDate() : 0L;
        } catch (Exception e) {
            setBad(fileInfo);
            fileInfo.setDate(0);
            return 0L;
        }
    }

    public static boolean getVideoDateTaken(Path path, FileInfo fileInfo) throws IOException {
        if (!Files.exists(path)) {
            sprintf("File does not exists: " + path + " returning....");
            return false;
        }
        long date = 0;
        if (FileUtils.supportedVideo(path)) {
            setVideo(fileInfo);
            Metadata metaData = readMetaData(path);
            if (metaData != null) {

                date = getMetaDataCreationDate(metaData, path);
                if (date >= 1) {
                    FileInfoUtils.setGood(fileInfo);
                    fileInfo.setDate(date);
                    getImageThumb_Offset_Length(metaData, fileInfo);
                    return true;
                } else {
                    boolean fileNameDateFound = tryFileNameDate(fileInfo);
                    if (!fileNameDateFound) {
                        FileInfoUtils.setBad(fileInfo);
                    }

                }
                // getImageThumb_Offset_Length(metaData, fileInfo);
            }

            boolean externalImageMetaDataFound = getDateThumbFileForVideo(path, fileInfo);
            if (externalImageMetaDataFound) {
                return true;
            } else {
                date = FileNameParseUtils.hasFileNameDate(path);
                if (date >= 1) {
                    fileInfo.setDate(date);
                    setGood(fileInfo);
                    fileInfo.setSuggested(true);
                    return true;
                } else {
                    return false;
                }
            }
        }
        return false;
    }
*/

    public static boolean getImageThumb_Offset_Length(Metadata metaData, FileInfo fileInfo) {
        if (metaData == null) {
            Messages.sprintfError("Cannot get image thumb offset and length, metadata is null");
            return false;
        }
        ExifThumbnailDirectory directory = metaData.getFirstDirectoryOfType(ExifThumbnailDirectory.class);
        if (directory != null) {
            try {
                int offset = -1;
                int length = -1;
                if (directory.getInteger(ExifThumbnailDirectory.TAG_THUMBNAIL_OFFSET) == null) {
                    return false;
                } else {
                    offset = directory.getInteger(ExifThumbnailDirectory.TAG_THUMBNAIL_OFFSET);
                }
                if (directory.getInteger(ExifThumbnailDirectory.TAG_THUMBNAIL_LENGTH) == null) {
                    return false;
                } else {
                    length = directory.getInteger(ExifThumbnailDirectory.TAG_THUMBNAIL_LENGTH);
                }
                if (offset < 0 || length < 0) {
                    Messages.sprintfError("offset were: " + offset + " length: " + length);
                    return false;
                } else {
                    fileInfo.setThumb_offset(offset);
                    fileInfo.setThumb_length(length);
                    return true;
                }

            } catch (Exception e) {
                fileInfo.setThumb_offset(-1);
                fileInfo.setThumb_length(-1);
                return false;
            }
        }
        return false;
    }

    private static boolean tryFileNameDate(FileInfo fileInfo) {
        Path file = Paths.get(fileInfo.getOrgPath());
        return tryFileNameDate(file, fileInfo);
    }

    private static boolean tryFileNameDate(Path path, FileInfo fileInfo) {
        long fileNameDate = FileNameParseUtils.hasFileNameDate(path);
        if (fileNameDate != 0) {
            FileInfoUtils.setSuggested(fileInfo);
            fileInfo.setDate(fileNameDate);
            return true;
        } else {
            FileInfoUtils.setBad(fileInfo);
            fileInfo.setDate(0);
            fileNameDate = 0;
            return false;
        }
    }

    public static List<FileInfo> createFileInfo_list(FolderInfo folderInfo) {
        long start = System.currentTimeMillis();
        List<FileInfo> fileInfo_list = new ArrayList<>();
        DirectoryStream<Path> list = createDirectoryStream(Paths.get(folderInfo.getFolderPath()), filter_directories);

        if (list == null) {
            Messages.sprintfError("Could not create directory stream for: " + folderInfo.getFolderPath());
            return Collections.emptyList();
        }

        Iterator<Path> listIterator = list.iterator();

        sprintf("newDirStream created took: " + (System.currentTimeMillis() - start));
        while (listIterator.hasNext()) {
            Path path = listIterator.next();
            if (Main.getProcessCancelled()) {
                // cancel();
                break;
            }

            try {
                if (ValidatePathUtils.validFile(path)) {
                    // Messages.sprintf("validFile: " + path.toString());

                    FileInfo fileInfo = createFileInfo(path);
                    if (fileInfo != null) {
                        fileInfo_list.add(fileInfo);
                    } else {
                        Messages.sprintfError("fileInfo were null!");
                    }
                }
            } catch (IOException ex) {
                Messages.sprintf("createFileInfo_list had some issue(s): " + ex.getMessage());
                Messages.errorSmth(ERROR, "createFileInfo_list had some issue(s)", ex, Misc.getLineNumber(), true);
                Main.setProcessCancelled(true);
                return null;
            }
        }
        sprintf("=======entire createFileInfo_list took: " + (System.currentTimeMillis() - start));
        return fileInfo_list;
    }

    public static void setBad(FileInfo fileInfo) {
        fileInfo.setBad(true);
        fileInfo.setGood(false);
        fileInfo.setModified(false);
        fileInfo.setSuggested(false);
        fileInfo.setConfirmed(false);
    }

    public static boolean isBad(FileInfo fileInfo) {
        return fileInfo.isBad() &&
                !fileInfo.isGood() &&
                !fileInfo.isModified() &&
                !fileInfo.isSuggested();
    }

    public static void setGood(FileInfo fileInfo) {
        fileInfo.setBad(false);
        fileInfo.setGood(true);
        fileInfo.setModified(false);
        fileInfo.setConfirmed(false);
        fileInfo.setSuggested(false);
    }

    public static boolean isGood(FileInfo fileInfo) {
        return fileInfo.isGood() &&
                !fileInfo.isBad() &&
                !fileInfo.isModified() &&
                !fileInfo.isSuggested() &&
                !fileInfo.isConfirmed();
    }

    public static void setModified(FileInfo fileInfo) {
        fileInfo.setBad(true);
        fileInfo.setGood(false);
        fileInfo.setModified(true);
        fileInfo.setSuggested(false);
        fileInfo.setConfirmed(false);
    }

    public static boolean isModified(FileInfo fileInfo) {
        return fileInfo.isModified() &&
                !fileInfo.isSuggested() &&
                !fileInfo.isConfirmed();
    }

    public static void setSuggested(FileInfo fileInfo) {
        fileInfo.setBad(true);
        fileInfo.setGood(false);
        fileInfo.setModified(false);
        fileInfo.setSuggested(true);
        fileInfo.setConfirmed(false);
    }

    public static boolean isSuggested(FileInfo fileInfo) {
        return !fileInfo.isModified() &&
                fileInfo.isSuggested() &&
                !fileInfo.isConfirmed();
    }

    public static void setConfirmed(FileInfo fileInfo) {
        fileInfo.setBad(false);
        fileInfo.setGood(true);
        fileInfo.setModified(false);
        fileInfo.setSuggested(false);
        fileInfo.setConfirmed(true);
    }

    public static boolean isConfirmed(FileInfo fileInfo) {
        return !fileInfo.isModified() &&
                !fileInfo.isSuggested() &&
                fileInfo.isConfirmed();
    }

    public static void setVideo(FileInfo fileInfo) {
        fileInfo.setImage(false);
        fileInfo.setRaw(false);
        fileInfo.setVideo(true);
    }

    public static void setImage(FileInfo fileInfo) {
        fileInfo.setImage(true);
        fileInfo.setRaw(false);
        fileInfo.setVideo(false);
    }

    public static void setRaw(FileInfo fileInfo) {
        fileInfo.setImage(false);
        fileInfo.setRaw(true);
        fileInfo.setVideo(false);
    }

    public static void sortByDate_Ascending(List<FileInfo> list) {
        Collections.sort(list, new Comparator<FileInfo>() {
            @Override
            public int compare(FileInfo fileInfo, FileInfo fileInfo2) {
                if (fileInfo.getDate() < fileInfo2.getDate()) {
                    return -1;
                } else if (fileInfo.getDate() > fileInfo2.getDate()) {
                    return 1;
                } else {
                    return 0;
                }
            }
        });

        // TODO Auto-generated method stub
    }

    public static boolean handleMetadataInformation(FileInfo fileInfo) throws IOException {
        return handleMetadataInformation(Paths.get(fileInfo.getOrgPath()), fileInfo);
    }

    public static boolean handleMetadataInformation(Path path, FileInfo fileInfo) throws IOException {

        long creationDate = 0;
        int orientation = 0;
        String gpsCoordinates = null;

        int width = 0;
        int height = 0;
        String cameraModel = MetadataField.UNKNOWN.getType();
        Metadata metaData = null;
        fileInfo.setCamera_model(cameraModel);
        try {
            metaData = readMetaData(path);
        } catch (Exception e) {
            return false;
        }
        if (metaData != null) {

            // Creation date
            creationDate = getMetaDataCreationDate(metaData, path);
            if (creationDate != 0) {
                FileInfoUtils.setGood(fileInfo);
                fileInfo.setDate(creationDate);
            } else {
                boolean fileNameHadDate = FileInfoUtils.tryFileNameDate(fileInfo);
                if (fileNameHadDate) {
                    FileInfoUtils.setSuggested(fileInfo);
                    fileInfo.setSuggested(true);
                } else {
                    FileInfoUtils.setBad(fileInfo);
                    fileInfo.setDate(0);
                }
            }

            // Orientation
            orientation = DateTaken.getMetaDataOrientation(metaData);
            if (orientation != 0) {
                fileInfo.setOrientation(orientation);
            } else {
                fileInfo.setOrientation(0);
            }

            // Camera model
            cameraModel = DateTaken.getCameraModel(metaData);
            if (cameraModel != null && !cameraModel.isEmpty()) {
                fileInfo.setCamera_model(cameraModel);
            }

            // GPS coordinates
            gpsCoordinates = DateTaken.getCoordinates(metaData);
            if (gpsCoordinates != null) {
                if (!gpsCoordinates.isEmpty()) {
                    fileInfo.setGpsCoordinates(gpsCoordinates);
                    fileInfo.setCustomGpsCoordinates(false);
                }
            }

            // Thumbnail offset for faster image extractor
            boolean imageThumbOffsetLength = getImageThumb_Offset_Length(metaData, fileInfo);
            if (!imageThumbOffsetLength) {
                Messages.sprintfError("Cannot get image thumb offset and length.");
            }
            // Get width and height
            boolean imageThumbDimensions = getImageThumbDimensions(metaData, fileInfo);
            if (!imageThumbDimensions) {
                Messages.sprintfError("Cannot get image thumb dimensions.");
            }

            return creationDate != 0;
        }
        return false;
    }

    private static boolean getImageThumbDimensions(Metadata metaData, FileInfo fileInfo) throws IOException {

        if (metaData == null) {
            return false;
        }
        ExifSubIFDDirectory subIfd = metaData.getFirstDirectoryOfType(ExifSubIFDDirectory.class);

        if (subIfd != null) {
            Integer width = subIfd.getInteger(ExifDirectoryBase.TAG_EXIF_IMAGE_WIDTH);
            Integer height = subIfd.getInteger(ExifDirectoryBase.TAG_EXIF_IMAGE_HEIGHT);
            if (width != null && width != 0 && height != null && height != 0) {
                fileInfo.setWidth(width);
                fileInfo.setHeight(height);
//                Messages.sprintf("123width: " + width + ", height: " + height);
                return true;
            }
//            else {
//                BufferedImage bufferedImage = ImageIO.read(new File(fileInfo.getOrgPath()));
//                if (bufferedImage != null) {
//
//                    double imageWidth = bufferedImage.getWidth();
//                    double imageHeight = bufferedImage.getHeight();
//
//                    fileInfo.setWidth((int) imageWidth);
//                    fileInfo.setHeight((int) imageHeight);
//                }
//            }
        } else {
            Messages.sprintf("ExifSubIFDDirectory not found.");
        }
//
//        if (directory != null) {
//            try {
//                int width = directory.getInt(ExifDirectoryBase.TAG_IMAGE_WIDTH);
//                int height = directory.getInt(ExifDirectoryBase.TAG_IMAGE_HEIGHT);
//                if (width != 0 && height != 0) {
//                    fileInfo.setWidth(width);
//                    fileInfo.setHeight(height);
//                    return true;
//                }
//            } catch (Exception e) {
//                fileInfo.setWidth(0);
//                fileInfo.setHeight(0);
//            }
//        }
        return false;
    }

    // TODO T*ÄÄÄÄ EI TOIMI OIKEIN!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
    public static Path renameFile(FileInfo fileInfoSrc, FolderInfo folderInfoDest) {
        final String prefix = "_";

        if (folderInfoDest.getFileInfoList().isEmpty()) {
            Messages.sprintf("FolderInfo filelist is empty.");
            return null;
        }

        Path fileSourcePath = Paths.get(fileInfoSrc.getOrgPath());
        if (Files.isDirectory(fileSourcePath)) {
            Messages.sprintfError("File source path is a directory: " + fileSourcePath);
            return null;
        }

        if (!Files.exists(fileSourcePath)) {
            Messages.sprintfError("File source path does not exist: " + fileSourcePath);
            return null;
        }
        if (!Files.isRegularFile(fileSourcePath)) {
            Messages.sprintfError("File source path is not a regular file: " + fileSourcePath);
            return null;
        }

        String fileSourceFileName = Paths.get(fileInfoSrc.getOrgPath()).getFileName().toString();
        fileSourcePath = fileSourcePath.getParent();

        for (FileInfo fileInfoDest : folderInfoDest.getFileInfoList()) {
            Messages.sprintf("FileInfo SRC: " + fileInfoSrc.getOrgPath() + "Renaming fileInfoDest: " + fileInfoDest.getOrgPath());
            Messages.sprintf("fileInfoSRC size: " + fileInfoSrc.getSize() + " fileInfoDEST SRC size: " + fileInfoDest.getSize());
            Messages.sprintf("fileInfoSRC hash: " + fileInfoSrc.hashCode() + " fileInfoDEST hash: " + fileInfoDest.hashCode());


            Path fileDestPath = Paths.get(fileInfoDest.getOrgPath()).getParent();
//            if (fileSourcePath.equals(fileDestPath)) {
//
//            }

            String fileDestFileName = Paths.get(fileInfoDest.getOrgPath()).getFileName().toString();

            if (fileSourceFileName.equals(fileDestFileName)) {
                if (fileInfoSrc.getSize() != fileInfoDest.getSize()) {
                    if (!fileInfoSrc.getImageDifferenceHash().isEmpty() || !fileInfoDest.getImageDifferenceHash().isEmpty()) {
                        if (fileInfoSrc.getImageDifferenceHash().equals(fileInfoDest.getImageDifferenceHash())) {
                            Messages.sprintf("Renaming image difference hashes is not equal.");
                            return null;
                        }
                    }
                    Path destFile = null;
                    String fileNameWithoutExtension = getFilenameWithoutExtension(fileSourceFileName);
                    String fileExtension = getFileExtension(fileSourceFileName);
                    for (int runningNumber = 2; runningNumber < folderInfoDest.getFileInfoList().size() + 3; runningNumber++) {
                        destFile = Paths.get(fileDestPath.toString(), fileNameWithoutExtension + prefix + runningNumber + "." + fileExtension);
                        if (!Files.exists(destFile)) {
                            return destFile;
                        }
                    }
                }
            }
        }
        String fileName = Paths.get(fileInfoSrc.getOrgPath()).getFileName().toString();
        return Paths.get(folderInfoDest.getFolderPath(), fileName);
    }

    private static String getFilenameWithoutExtension(Path path) {
        return getFilenameWithoutExtension(path.getFileName().toString());
    }

    private static String getFilenameWithoutExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        return (dotIndex == -1) ? filename : filename.substring(0, dotIndex);
    }

    private static String getFileExtension(Path path) {
        return getExtension(path.getFileName().toString());
    }

    private static String getFileExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        return (dotIndex == -1) ? "" : filename.substring(dotIndex + 1);
    }

    /**
     * @param path
     * @param fileInfo
     * @return
     */
    public static Path renameFileToDate(Path path, FileInfo fileInfo) {
        // C:\Temp\image.jpg C:\Temp + 2019-09-03 12.31.22.jpg

        Path source = Paths.get(path.getParent().toString() + File.separator + DateUtils.longToLocalDateTime(fileInfo.getDate()).format(Main.simpleDates.getDtf_ymd_hms_minusDots_default()) + "." + FileUtils.getExtension(path));
        Messages.sprintf("source would be after: " + path + " to: " + source);
        return source;
    }

    // @formatter:off
	/**
	 * Returns 0 if good Returns 1 if conflict with workdir Returns 2 if copying is
	 * not possible because fileinfo workDir is null OR drive is not connected
	 * Returns 3
	 * 
	 * @param fileInfo
	 * @return
	 */
	// @formatter:on
    public static int checkWorkDir(FileInfo fileInfo) {
        if (Main.conf.getDrive_connected()) {
            if (!fileInfo.getWorkDir().equals("null")) {
                if (fileInfo.getWorkDir().contains(Main.conf.getWorkDir().toString())
                        && Main.conf.getWorkDirSerialNumber() != null
                        && Main.conf.getWorkDirSerialNumber().equals(fileInfo.getWorkDirDriveSerialNumber())) {
                    if (Files.exists(Paths.get(fileInfo.getWorkDir()))) {
                        return 0;
                    } else {
                        return 2;
                    }
                } else {
                    return 1;
                }
            } else {
                return 2;
            }
        } else {
            return 2;
        }
    }

    public static void ignoreFileInfoFromList(FileInfo fileInfo, FolderInfo folderInfo) {
        fileInfo.setIgnored(true);
    }

    public static boolean findDuplicates(FileInfo fileInfo, FolderInfo folderInfoList) {
        for (FileInfo fileInfo_dest : folderInfoList.getFileInfoList()) {
            if (Paths.get(fileInfo.getOrgPath()).getParent().toString().equals(Paths.get(fileInfo_dest.getOrgPath()).getParent().toString())) {
                if (fileInfo.getSize() == fileInfo_dest.getSize()) {
                    Messages.sprintf("fileInfo src: " + fileInfo.getOrgPath() + " size = " + fileInfo.getSize() + " fileInfoDEST: " + fileInfo_dest.getOrgPath() + " size = " + fileInfo_dest.getSize());
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Find possible duplicates from FolderInfo's List<FileInfo>
     *
     * @param file
     * @param folderInfo
     * @return
     */
    public static FileInfo findFileInFolderInfo(Path file, FolderInfo folderInfo) {
        for (FileInfo fileInfo : folderInfo.getFileInfoList()) {
            if (file.toString().equals(fileInfo.getOrgPath())) {
                if (file.toFile().length() == fileInfo.getSize()) {
                    return fileInfo;
                }
            }
        }
        return null;
    }

    /**
     * Define if dest folder has duplicate files
     *
     * @param fileInfo
     * @param dest
     * @return
     */
    public static boolean defineDuplicateFile(FileInfo fileInfo, Path dest) {
        Messages.sprintf("DEST: " + dest + " dest is dir? " + dest.toFile().isDirectory());
        if (dest.toFile().isFile()) {
            Path tmp = dest.getParent();
            dest = tmp;
        }
        if (Files.exists(dest.getParent())) {
            File[] fileList = dest.toFile().listFiles();
            File fileToFind = new File(fileInfo.getOrgPath());
            for (File file : fileList) {
                Messages.sprintf("File is: " + file);
                if (file.length() == fileToFind.length()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Moves file according to the FileInfo workdir path.
     *
     * @param fileInfo the file information containing source and workdir details
     * @return {@code true} if the file was moved successfully, {@code false} otherwise
     */
    public static boolean moveFileToWorkDir(FileInfo fileInfo) {
        Path originalPath = Paths.get(fileInfo.getOrgPath());

        // Check initial conditions
        if (Main.getProcessCancelled() || !Files.exists(originalPath) || !Files.exists(Paths.get(fileInfo.getWorkDir()))) {
            Main.setProcessCancelled(true);
            return false;
        }
        if (fileInfo.getDestination_Path().isBlank()) {
            Messages.warningText("Destination path is not defined");
            return false;
        }

        Path destinationPath = FileUtils.getFileNameDate(fileInfo, fileInfo.getWorkDir());
        createDirectoriesIfNotExists(destinationPath);

        try {
            if (!Files.exists(destinationPath) || Files.size(destinationPath) == Files.size(originalPath)) {
                Messages.sprintf("DST: " + destinationPath + " source: " + originalPath + " size: " + Files.size(originalPath));
                return moveFile(originalPath, destinationPath);
            } else {
                Path tempDestinationPath = FileUtils.renameFile(originalPath, destinationPath);
                if (tempDestinationPath != null && !Files.exists(tempDestinationPath)) {
                    return moveFile(originalPath, tempDestinationPath);
                }
            }
        } catch (IOException e) {
            Messages.sprintfError("IOException thrown: " + e.getMessage());
            Main.setProcessCancelled(true);
            return false;
        }

        return false;
    }

    private static void createDirectoriesIfNotExists(Path path) {
        if (!Files.exists(path.getParent())) {
            try {
                Files.createDirectories(path.getParent());
            } catch (IOException e) {
                Messages.sprintfError("Can't create directories: " + path.getParent());
                Messages.errorSmth(ERROR, "Can't create directories", e, Misc.getLineNumber(), true);
            }
        }
    }

    private static boolean moveFile(Path source, Path destination) {
        try {
            Path target = Files.move(source, destination);
            Messages.sprintf("Source: " + source + " TARGET: " + target);
            return true;
        } catch (IOException e) {
            Messages.sprintfError("IOException thrown: " + e.getMessage());
            return false;
        }
    }

    public static String getFolderName(FileInfo fileInfoToFind) {
        Path path = Paths.get(fileInfoToFind.getOrgPath());
        if (!Files.isDirectory(path)) {
            return path.getParent().getFileName().toString();
        }
        return null;
    }

    public static boolean compareImagesMetadata(FileInfo fileInfo, FolderInfo folderInfo) {
        Iterator<FileInfo> iterator = folderInfo.getFileInfoList().iterator();
        while (iterator.hasNext()) {
            FileInfo fileInfoDest = iterator.next();
            if (fileInfo.getOrgPath().equals(fileInfoDest.getOrgPath())) {
                return true;
            }
            if (Objects.equals(fileInfo.getImageDifferenceHash(), fileInfoDest.getImageDifferenceHash())) {
                return true;
            }
        }
        return false;
    }


    public static boolean compareImagesMetadata(FileInfo fileInfo, FileInfo duplicateFileInfo) {
        if (!fileInfo.getImageDifferenceHash().isEmpty()) {
            if (!duplicateFileInfo.getImageDifferenceHash().isEmpty()) {
                if (fileInfo.getImageDifferenceHash().equals(duplicateFileInfo.getImageDifferenceHash())) {
                    return true;
                }
            }
        }
        return fileInfo.getSize() == duplicateFileInfo.getSize();
    }

    public static void cleanList(List<FileInfo> fileInfoList) {
        Iterator<FileInfo> iterator = fileInfoList.iterator();
        while (iterator.hasNext()) {
            FileInfo fileInfo = iterator.next();
            Path path = Paths.get(fileInfo.getOrgPath());
            if (!Files.exists(path)) {
                iterator.remove();
            }
        }
    }

    public static List<Path> checkFolderForChangedFilesAndFolder(FolderInfo folderInfo) {
        ArrayList<Path> newFilesToAdd = new ArrayList<>();
        ArrayList<Long> compareFolderInfoContentBySizes = new ArrayList<>();
        ArrayList<Long> compareMediaFilesContentBySizes = new ArrayList<>();

        Path folderInfoFolderPath = Paths.get(folderInfo.getFolderPath());
        ArrayList<Path> mediaFilesInCurrentFolder = GetAllMediaFiles.getAllMediaFiles(folderInfoFolderPath);


        for (FileInfo fileInfo : folderInfo.getFileInfoList()) {
            compareFolderInfoContentBySizes.add(fileInfo.getSize());
        }
        for (Path mediaFile : mediaFilesInCurrentFolder) {
            compareMediaFilesContentBySizes.add(mediaFile.toFile().length());
        }
        if (compareFolderInfoContentBySizes.size() != compareMediaFilesContentBySizes.size()) {
            Messages.warningText("FolderInfo and mediaFiles size are not equal! FolderInfo: " + compareFolderInfoContentBySizes.size() + " mediaFiles: " + compareMediaFilesContentBySizes.size());
            for (Path mediaFile : mediaFilesInCurrentFolder) {
                boolean found = false;
                for (FileInfo fileInfo : folderInfo.getFileInfoList()) {
                    if (fileInfo.getOrgPath().equals(mediaFile.toString())) {
                        Messages.sprintf("checkFolderForChangedFilesAndFolder fileInfo: " + fileInfo);
                        Messages.sprintf("checkFolderForChangedFilesAndFolder mediaFile: " + mediaFile);
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    newFilesToAdd.add(mediaFile);
                }
            }
        }
        Messages.sprintf("checkFolderForChangedFilesAndFolder newFilesToAdd: " + newFilesToAdd.size());
        return newFilesToAdd;
    }

//    private static boolean handleEmptySerialNumber(FolderInfo folderInfo) {
//        boolean isDriveFound = false;
//        try {
//            List<DriveInfo> driveInfos = DriveInfoDao.loadDriveInfos();
//            if (driveInfos == null || driveInfos.isEmpty()) {
//                return false;
//            }
//
//            Path folderToFindPath = Paths.get(folderInfo.getFolderPath());
//            for (DriveInfo driveInfo : driveInfos) {
//                if (hasPath(driveInfo, folderToFindPath)) {
//                    isDriveFound = true;
//                    break;
//                }
//            }
//        } catch (Exception e) {
//            Messages.sprintfError("Error in handleEmptySerialNumber: " + e.getMessage());
//            return false;
//        } finally {
//            DriveInfoDao.closeConnection();
//        }
//
//        return isDriveFound;
//    }

    private static boolean hasPath(DriveInfo driveInfo, Path pathToFind) {
        if (driveInfo == null || driveInfo.getDrive() == null || pathToFind == null) {
            return false;
        }

        try {
            Path rootPath = driveInfo.getDrive().getRoot();
            Path searchRoot = pathToFind.getRoot();

            if (rootPath == null || searchRoot == null) {
                return false;
            }

            Path relativePath = searchRoot.relativize(pathToFind);
            Path fullPath = rootPath.resolve(relativePath);

            return Files.exists(fullPath);
        } catch (Exception e) {
            // Consider proper logging here
            return false;
        }
    }

    public static FileInfo createWorkDirFileInfo(FileInfo fileInfo, Path dest) throws CloneNotSupportedException {
        FileInfo workDirFileInfo = (FileInfo) fileInfo.clone();
//
//        workDirFileInfo.thu
//
//        workDirFileInfo.setFileInfo_id(generateNewWorkDirId());
        workDirFileInfo.setCopied(true);

        workDirFileInfo.setWorkDir(dest.toAbsolutePath().toString());
        workDirFileInfo.setWorkDirDriveSerialNumber(fileInfo.getWorkDirDriveSerialNumber());
        workDirFileInfo.setDestination_Path(dest.toAbsolutePath().toString());
        workDirFileInfo.setTableDuplicated(true);


        return workDirFileInfo;
    }

    public static FileInfo createFileInfo(Path path) throws IOException {
//        String sourceDriveSerialNumber = resolveSourceDriveSerialNumber(path);
        //Messages.sprintf("--------------createFileInfo: " + path);
        long startTime = System.currentTimeMillis();

        if (!Files.isRegularFile(path)) {
            Messages.sprintf("File were not a regular file: " + path);
            return null;
        }

        int fileInfoId = nextFileInfoId();

        try {
            FileInfo fileInfo = new FileInfo(path.toString(), fileInfoId);

//            fileInfo.setOrgPathDriveSerialNumber(sourceDriveSerialNumber);
            long startTimeSha = System.currentTimeMillis();
            if (fileInfo.getSha256Checksum().isEmpty()) {
                fileInfo.setSha256Checksum(calculateFileSHA256(path));
                long endTimeSha = System.currentTimeMillis();
//                Messages.sprintf("******SHA256: TOOK:::::: " + (endTimeSha - startTimeSha) + "ms");
            }

            boolean processed = fileInfoGetCreationDates(path, fileInfo);

            if (!processed) {
//                Messages.sprintf("Cannot create FileInfo: " + path);
                Messages.sprintfError("Something went wrong and this file can't be created: " + path);
                return null;
            }

            fileInfo.setFileHistories(
                    new ArrayList<>(List.of(LocalDateTime.now() + " FileInfo created. PATH=" + fileInfo.getOrgPath())));
            long endTime = System.currentTimeMillis();
            //Messages.sprintf("########FileInfo created in " + (endTime - startTime) + " ms ################");
            return fileInfo;
        } catch (IOException e) {
            long endTime = System.currentTimeMillis();
//            Messages.sprintf("IOException ########FileInfo created in " + (endTime - startTime) + " ms ################");
            Messages.sprintfError("IOException while processing file: " + path + " - " + e.getMessage());
            throw e;
        }
    }

    public static String calculateFileSHA256(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return null;
        }

        try (InputStream in = Files.newInputStream(path)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            // Increased buffer size for better I/O performance
            // Larger buffer reduces system calls, especially for large files
            byte[] buffer = new byte[128 * 1024]; // 128KB instead of 8KB

            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }

            return java.util.HexFormat.of().formatHex(digest.digest());
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read file for SHA-256: " + path, e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static String resolveSourceDriveSerialNumber(Path path) {
        String driveSerialNumber = OSHI_Utils.getDriveSerialNumber(path.getRoot().toString());
        if (driveSerialNumber == null) {
            driveSerialNumber = OSHI_Utils.getDriveSerialNumber(path.getRoot().toString());
        }
        return driveSerialNumber;
    }

    private static int nextFileInfoId() {
        if (Main.conf.getId_counter() != null) {
            return Main.conf.getId_counter().incrementAndGet();
        }
        return 1;
    }

    private static boolean fileInfoGetCreationDates(Path path, FileInfo fileInfo) throws IOException {
        long size = Files.size(path);

        if (FileUtils.supportedImage(path) || FileUtils.supportedHeic(path)) {
            populateImageFileInfo(path, fileInfo, size);
            return true;
        }

        if (FileUtils.supportedVideo(path)) {
            populateVideoFileInfo(path, fileInfo, size);
            return true;
        }

        if (FileUtils.supportedRaw(path)) {
            populateRawFileInfo(path, fileInfo, size);
            return true;
        }

        return false;
    }

    private static void populateImageFileInfo(Path path, FileInfo fileInfo, long size) {
        setImage(fileInfo);
        tryToGetCreationDateTime(path, fileInfo);
        fileInfo.setSize(size);
    }

    private static void populateVideoFileInfo(Path path, FileInfo fileInfo, long size) throws IOException {
        setVideo(fileInfo);
        fileInfo.setSize(size);

        boolean metadataFound = getVideoDateTaken(path, fileInfo);
        if (!metadataFound) {
            fileInfo.setBad(true);
        }
    }

    private static void populateRawFileInfo(Path path, FileInfo fileInfo, long size) {
        setRaw(fileInfo);
        tryToGetCreationDateTime(path, fileInfo);
        fileInfo.setImageDifferenceHash(ImageUtils.calculateRAWImagePHash(path.toAbsolutePath()));
        fileInfo.setSize(size);
    }

    public static long tryToGetCreationDateTime(Path path, FileInfo fileInfo) {
        try {
            boolean metadataFound = handleMetadataInformation(path, fileInfo);
            if (!metadataFound) {
                return FileNameParseUtils.tryParseDateTimeAsLong(fileInfo);
            }
            return fileInfo.getDate();
        } catch (Exception e) {
            setBad(fileInfo);
            fileInfo.setDate(0);
            return 0L;
        }
    }

    public static boolean getVideoDateTaken(Path path, FileInfo fileInfo) throws IOException {
        if (!Files.exists(path)) {
            sprintf("File does not exists: " + path + " returning....");
            return false;
        }

        if (!FileUtils.supportedVideo(path)) {
            return false;
        }

        setVideo(fileInfo);

        Metadata metadata = readMetaData(path);
        if (metadata != null && applyVideoMetadata(path, fileInfo, metadata)) {
            return true;
        }

        if (getDateThumbFileForVideo(path, fileInfo)) {
            return true;
        }

        return applyVideoFileNameDate(path, fileInfo);
    }

    private static boolean applyVideoMetadata(Path path, FileInfo fileInfo, Metadata metadata) {
        long date = getMetaDataCreationDate(metadata, path);
        if (date >= 1) {
            FileInfoUtils.setGood(fileInfo);
            fileInfo.setDate(date);
            getImageThumb_Offset_Length(metadata, fileInfo);
            return true;
        }

        boolean fileNameDateFound = tryFileNameDate(fileInfo);
        if (!fileNameDateFound) {
            FileInfoUtils.setBad(fileInfo);
        } else {
            FileInfoUtils.setSuggested(fileInfo);
        }
        return false;
    }

    private static boolean applyVideoFileNameDate(Path path, FileInfo fileInfo) {
        long date = FileNameParseUtils.hasFileNameDate(path);
        if (date >= 1) {
            fileInfo.setDate(date);
            setSuggested(fileInfo);
            return true;
        }
        return false;
    }

    /**
     * This method checks if the given video file has a corresponding thumbnail file with metadata,
     * and populates the FileInfo object with the metadata if found.
     *
     * @param path The path of the video file.
     * @param
     * @return
     */
    public static boolean getDateThumbFileForVideo(Path path, FileInfo fileInfo) throws IOException {
        if (!supportedVideo(path)) {
            return false;
        }

        Path thumbnailPath = VideoDateFinder.hasTHMFile(path);
        if (thumbnailPath == null || !Files.exists(thumbnailPath)) {
            return false;
        }

        return handleMetadataInformation(thumbnailPath, fileInfo);
    }

    public static boolean hasCurrentFile(List<FileInfo> fileListInfos, Path currentFile) {
        Iterator<FileInfo> fileInfosIterator = fileListInfos.iterator();
        while (fileInfosIterator.hasNext()) {
            FileInfo fileInfo = fileInfosIterator.next();
            if (currentFile.toString().equals(fileInfo.getOrgPath())) {
                sprintf("##########hasCurrentFile folderFile: " + currentFile);
                return true;
            }
        }
        return false;
    }

    public static boolean fileInfoHasCurrentFile(List<FileInfo> fileListInfos, Path currentFile) {
        Iterator<FileInfo> fileInfosIterator = fileListInfos.iterator();
        while (fileInfosIterator.hasNext()) {
            FileInfo fileInfo = fileInfosIterator.next();
            if (currentFile.toString().equals(fileInfo.getOrgPath())) {
                return true;
            }
        }
        sprintf("##########fileInfoHas NOT currentFile: " + currentFile);
        return false;
    }

    public static FileInfo hasFileInfo(Path currentFile, List<FileInfo> fileInfoList) throws IOException {
        for (FileInfo fileInfo : fileInfoList) {
            Path fileInfoPath = Paths.get(fileInfo.getOrgPath());
            boolean isSameFile = Files.isSameFile(currentFile, fileInfoPath);
            if (isSameFile) {
                return fileInfo;
            }
        }
        return null;
    }

    public static Optional<FileInfo> findFileInfo(Path currentFile, List<FileInfo> fileInfoList) {
        if (fileInfoList == null || fileInfoList.isEmpty()) {
            return Optional.empty();
        }

        return fileInfoList.stream()
                .filter(fileInfo -> fileInfo != null) // Filter out null FileInfo objects
                .filter(fileInfo -> {
                    try {
                        String orgPath = fileInfo.getOrgPath();
                        // Validate that orgPath is not null or empty
                        if (orgPath == null || orgPath.isBlank()) {
                            return false;
                        }
                        Path fileInfoPath = Paths.get(orgPath);
                        return Files.isSameFile(currentFile, fileInfoPath);
                    } catch (NoSuchFileException e) {
                        // File doesn't exist, skip this entry
                        Messages.sprintfError("File not found in findFileInfo: " + fileInfo.getOrgPath());
                        return false;
                    } catch (IOException e) {
                        // Other IO errors, skip this entry
                        Messages.sprintfError("IOException in findFileInfo: " + e.getMessage());
                        return false;
                    }
                })
                .findFirst(); // Returns an empty Optional if nothing matches
    }

}
