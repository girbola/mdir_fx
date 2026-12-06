package com.girbola.persistence.thumbinfo;

import com.girbola.Main;
import com.girbola.controllers.main.SQLTableEnums;
import com.girbola.messages.Messages;
import com.girbola.misc.Misc;
import com.girbola.persistence.fileinfo.FileInfoSqlConnectionFactory;
import com.girbola.sql.SQL_Utils;
import com.girbola.thumbinfo.ThumbInfo;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// implements SQLInterface
public class ThumbInfoDao {

    final private static String ERROR = ThumbInfoDao.class.getSimpleName();

    final static String createThumbnailTable = "CREATE TABLE IF NOT EXISTS thumbinfo"
            + " (id INTEGER PRIMARY KEY,"
            + " filepath STRING UNIQUE NOT NULL,"
            + " thumb_width  DOUBLE,"
            + " thumb_height DOUBLE,"
            + " thumb_fast_width  DOUBLE,"
            + " thumb_fast_height DOUBLE,"
            + " orientation INTEGER,"
            + " image_0 BLOB NULL,"
            + " image_1  BLOB NULL,"
            + " image_2 BLOB NULL,"
            + " image_3  BLOB NULL,"
            + " image_4  BLOB NULL,"
            + " bigthumbnail BLOB NULL,"
            + " bigthumbnail_size INTEGER,"
            + " bigthumbnail_modified TEXT,"
            + " bigthumbnail_filekey TEXT,"
            + " bigthumbnail_version INTEGER)";
    final static String thumbInfoInsert =
            "INSERT INTO " +
                    SQLTableEnums.THUMBINFO.getType() +
                    " ('id'," +
                    "'filepath', " +
                    "'thumb_width', " +
                    "'thumb_height', " +
                    "'thumb_fast_width', " +
                    "'thumb_fast_height', " +
                    "'orientation', " +
                    "'image_0', " +
                    "'image_1', " +
                    "'image_2', " +
                    "'image_3', " +
                    "'image_4') VALUES(?,?,?,?,?,?,?,?,?,?,?,?) " +
                    "ON CONFLICT DO UPDATE SET " +
                    "id=excluded.id, filepath=excluded.filepath, thumb_width=excluded.thumb_width, " +
                    "thumb_height=excluded.thumb_height, thumb_fast_width=excluded.thumb_fast_width, " +
                    "thumb_fast_height=excluded.thumb_fast_height, orientation=excluded.orientation, " +
                    "image_0=excluded.image_0, image_1=excluded.image_1, image_2=excluded.image_2, " +
                    "image_3=excluded.image_3, image_4=excluded.image_4, " +
                    "bigthumbnail=CASE WHEN filepath=excluded.filepath THEN bigthumbnail ELSE NULL END, " +
                    "bigthumbnail_size=CASE WHEN filepath=excluded.filepath THEN bigthumbnail_size ELSE NULL END, " +
                    "bigthumbnail_modified=CASE WHEN filepath=excluded.filepath THEN bigthumbnail_modified ELSE NULL END, " +
                    "bigthumbnail_filekey=CASE WHEN filepath=excluded.filepath THEN bigthumbnail_filekey ELSE NULL END, " +
                    "bigthumbnail_version=CASE WHEN filepath=excluded.filepath THEN bigthumbnail_version ELSE NULL END";

    private static final int BIG_THUMBNAIL_VERSION = 1;

    private enum CacheColumn {
        IMAGE("bigthumbnail", "ALTER TABLE thumbinfo ADD COLUMN bigthumbnail BLOB"),
        SIZE("bigthumbnail_size", "ALTER TABLE thumbinfo ADD COLUMN bigthumbnail_size INTEGER"),
        MODIFIED("bigthumbnail_modified", "ALTER TABLE thumbinfo ADD COLUMN bigthumbnail_modified TEXT"),
        FILE_KEY("bigthumbnail_filekey", "ALTER TABLE thumbinfo ADD COLUMN bigthumbnail_filekey TEXT"),
        VERSION("bigthumbnail_version", "ALTER TABLE thumbinfo ADD COLUMN bigthumbnail_version INTEGER");

        private final String name;
        private final String alterSql;

        CacheColumn(String name, String alterSql) {
            this.name = name;
            this.alterSql = alterSql;
        }
    }

    public static synchronized void prepareBigThumbnailCache(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(createThumbnailTable);
        }
        for (CacheColumn column : CacheColumn.values()) {
            ensureColumn(connection, column);
        }
    }

    private static void ensureColumn(Connection connection, CacheColumn column) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet columns = statement.executeQuery("PRAGMA table_info(thumbinfo)")) {
            while (columns.next()) {
                if (column.name.equalsIgnoreCase(columns.getString("name"))) {
                    return;
                }
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute(column.alterSql);
        }
    }

    public static byte[] loadBigThumbnail(Connection connection, String path, long size, String modified, String fileKey)
            throws SQLException {
        String sql = "SELECT bigthumbnail FROM " + SQLTableEnums.THUMBINFO.getType()
                + " WHERE filepath = ? AND bigthumbnail_size = ? AND bigthumbnail_modified = ? AND bigthumbnail_filekey IS ?"
                + " AND bigthumbnail_version = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, path);
            statement.setLong(2, size);
            statement.setString(3, modified);
            statement.setString(4, fileKey);
            statement.setInt(5, BIG_THUMBNAIL_VERSION);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getBytes(1) : null;
            }
        }
    }

    public static void saveBigThumbnail(Connection connection, int id, String path, long size,
                                        String modified, String fileKey, byte[] image) throws SQLException {
        String sql = "INSERT INTO " + SQLTableEnums.THUMBINFO.getType()
                + " (id, filepath, bigthumbnail, bigthumbnail_size, bigthumbnail_modified, bigthumbnail_filekey, bigthumbnail_version) VALUES (?, ?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT(filepath) DO UPDATE SET bigthumbnail=excluded.bigthumbnail, "
                + "bigthumbnail_size=excluded.bigthumbnail_size, bigthumbnail_modified=excluded.bigthumbnail_modified, "
                + "bigthumbnail_filekey=excluded.bigthumbnail_filekey, bigthumbnail_version=excluded.bigthumbnail_version";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            statement.setString(2, path);
            statement.setBytes(3, image);
            statement.setLong(4, size);
            statement.setString(5, modified);
            statement.setString(6, fileKey);
            statement.setInt(7, BIG_THUMBNAIL_VERSION);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("RAW preview cache write did not update a row for " + path);
            }
        }
    }

    private static boolean addToThumbInfoDB(Connection connection, PreparedStatement pstmt, ThumbInfo thumbInfo) {
        try {
            pstmt.setInt(1, thumbInfo.getId());
            pstmt.setString(2, thumbInfo.getFileName());
            pstmt.setDouble(3, thumbInfo.getThumb_width());
            pstmt.setDouble(4, thumbInfo.getThumb_height());
            pstmt.setDouble(5, thumbInfo.getThumb_fast_width());
            pstmt.setDouble(6, thumbInfo.getThumb_fast_height());
            pstmt.setDouble(7, thumbInfo.getOrientation());

            final int tsize = thumbInfo.getThumbs().size();
            int pstmtCounter = 8;
            for (int i = 0; i < (tsize); i++) {
                pstmt.setBytes((i + 8), thumbInfo.getThumbs().get(i));
                pstmtCounter++;
            }
            for (int i = pstmtCounter; i < (13); i++) { // TODO FIX THIS 13 number!!!
                pstmt.setBytes((i), null);
            }

            pstmt.addBatch();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            try {
                pstmt.close();
            } catch (SQLException e1) {
                e1.printStackTrace();
            }
            return false;
        }
    }

    // @formatter:off
    public static boolean createThumbInfoTable(Connection connection) {
        boolean dbConnected = SQL_Utils.isDbConnected(connection);
        if (!dbConnected) {
            Messages.sprintf("Not connected to database!");
            return false;
        }
        try {
            Statement stmt = connection.createStatement();
            connection.setAutoCommit(false);

            prepareBigThumbnailCache(connection);
            connection.commit();

            stmt.close();
            return true;
        } catch (Exception ex) {
            Messages.sprintfError("Not working: " + ex.getMessage());
            return false;
        }
    }

    public static boolean insertThumbInfoListToDatabase(Connection connection, List<ThumbInfo> thumbInfoList) {
        boolean thumbInfoCreated = createThumbInfoTable(connection);

        if (!thumbInfoCreated) {
            Messages.sprintf("insertThumbInfoListToDatabase NOT connected");
            return false;
        }

        try {
            connection.setAutoCommit(false);
            PreparedStatement pstmt = null;
            pstmt = connection.prepareStatement(thumbInfoInsert);
            for (ThumbInfo thumbInfo : thumbInfoList) {
                addToThumbInfoDB(connection, pstmt, thumbInfo);
            }
            pstmt.executeBatch();
            pstmt.close();

            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }

    }

    public static List<ThumbInfo> loadThumbInfo_list(Connection connection) {
        if (connection == null) {
            return null;
        }
        List<ThumbInfo> list = new ArrayList<>();
        if (!SQL_Utils.isDbConnected(connection)) {
            return null;
        }
        try {
            String sql = "SELECT * FROM " + SQLTableEnums.THUMBINFO.getType();
            Statement stmt = connection.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            while (rs.next()) {
                Messages.sprintf("stmt starting: " + sql);
                ThumbInfo thumbInfo = thumbInfoCreation(rs);
                list.add(thumbInfo);
            }
        } catch (Exception e) {
            return null;
        }
        return list;
    }

    // @formatter:off
    public static ThumbInfo loadThumbInfo(Connection connection, int thumbInfo_ID) {
        //Messages.sprintf("Loading thumbinfo SQL id= " + thumbInfo_ID);
        if (connection == null) {
            Messages.errorSmth(ERROR, "Connection was unable to establish", null, Misc.getLineNumber(), true);
            return null;
        }
        if (!SQL_Utils.isDbConnected(connection)) {
            Messages.sprintfError("No connection for thumbinfo ID: " + thumbInfo_ID);
            return null;
        }
        ThumbInfo thumbInfo = null;
        try {
            String sql = "SELECT * FROM " + SQLTableEnums.THUMBINFO.getType() + " WHERE id = ?";
//			String sql = "SELECT id, " + "filename, " + "thumb_width, " + "thumb_height, " + "thumb_fast_width, "
//					+ "thumb_fast_height, " + "orientation, " + "image_0, " + "image_1, " + "image_2, " + "image_3, "
//					+ "image_4 FROM " + SQLTableEnums.THUMBINFO.getType() + " WHERE id = ?";
            // @formatter:on
            PreparedStatement pstmt = connection.prepareStatement(sql);
            pstmt.setInt(1, thumbInfo_ID);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                int id = rs.getInt("id");
                String filePath = rs.getString("filepath");
                double thumb_width = rs.getDouble("thumb_width");
                double thumb_height = rs.getDouble("thumb_height");
                double thumb_fast_width = rs.getDouble("thumb_fast_width");
                double thumb_fast_height = rs.getDouble("thumb_fast_height");
                int orientation = rs.getInt("orientation");
                byte[] image_0 = rs.getBytes("image_0");
                byte[] image_1 = rs.getBytes("image_1");
                byte[] image_2 = rs.getBytes("image_2");
                byte[] image_3 = rs.getBytes("image_3");
                byte[] image_4 = rs.getBytes("image_4");
                Messages.sprintf("ID WERE: " + id);
                thumbInfo = new ThumbInfo(id, filePath, thumb_width, thumb_height, thumb_fast_width, thumb_fast_height, orientation, new ArrayList<>(Arrays.asList(image_0, image_1, image_2, image_3, image_4)));
//				thumbInfo = thumbInfoCreation(rs);
                return thumbInfo;
            }
        } catch (Exception e) {
//			if (Main.DEBUG) {
//				e.printStackTrace();
//			}

            return null;
        }
        return thumbInfo;
    }

    // @formatter:on
//    public static boolean insertThumbInfo(Connection connection, int id, ThumbInfo thumbInfo) {
//        createThumbInfoTable(connection);
//        if (!isDbConnected(connection)) {
//            Messages.sprintf("Connection is not connected");
//            return false;
//        }
//
//        try {
//            connection.setAutoCommit(false);
//            PreparedStatement pstmt = connection.prepareStatement(thumbInfoInsert);
//            addToThumbInfoDB(connection, pstmt, thumbInfo);
//            pstmt.executeBatch();
//            connection.commit();
//            pstmt.close();
//            return true;
//        } catch (Exception e) {
//            e.printStackTrace();
//            return false;
//        }
//    }

    private static ThumbInfo thumbInfoCreation(ResultSet rs) throws SQLException {
        String fileName = rs.getString("filename");
        int id = rs.getInt("id");
        double thumb_width = rs.getDouble("thumb_width");
        double thumb_height = rs.getDouble("thumb_height");
        double thumb_fast_width = rs.getDouble("thumb_fast_width");
        double thumb_fast_height = rs.getDouble("thumb_fast_height");
        double orientation = rs.getDouble("orientation");
        byte[] byte0 = rs.getBytes("image_0");
        byte[] byte1 = rs.getBytes("image_1");
        byte[] byte2 = rs.getBytes("image_2");
        byte[] byte3 = rs.getBytes("image_3");
        byte[] byte4 = rs.getBytes("image_4");
        ArrayList<byte[]> byteList = new ArrayList<>(Arrays.asList(byte0, byte1, byte2, byte3, byte4));

        ThumbInfo thumbInfo = new ThumbInfo(id, fileName, thumb_width, thumb_height, thumb_fast_width, thumb_fast_height, orientation, byteList);
        return thumbInfo;
    }

    public static boolean deleteThumbInfoListFromDatabase(String folderPath) {
        String tableName = SQLTableEnums.THUMBINFO.getType();
        String dropSql = "DROP TABLE IF EXISTS thumbinfo";

        try (Connection connection = FileInfoSqlConnectionFactory.connectToDatabase(folderPath, Main.conf.getMdir_db_fileName());
             Statement stmt = connection.createStatement()) {

            // Auto-commit ensures each DDL statement commits immediately and releases locks
            connection.setAutoCommit(true);

            // Set busy timeout so it waits up to 10 seconds for locks to clear
            stmt.execute("PRAGMA busy_timeout = 10000;");

            // Enable Write-Ahead Logging (WAL) mode to allow concurrent reads while dropping/creating
            stmt.execute("PRAGMA journal_mode = WAL;");

            // Force synchronous writes to ensure disk completion before the method returns
            stmt.execute("PRAGMA synchronous = FULL;");

            // 1. Drop table
            stmt.executeUpdate(dropSql);

            // 2. Recreate table
            stmt.executeUpdate(createThumbnailTable);

            // Optional: Vacuum to immediately reclaim space and ensure file handle updates
            stmt.execute("VACUUM;");

            return true;

        } catch (SQLException e) {
            Messages.sprintfError("Failed to drop and recreate table " + tableName + ": " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
}
