package common.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import oshi.hardware.HWDiskStore;
import oshi.hardware.HWPartition;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;

import static common.utils.StableDriveIdentifier.buildMountToStableId;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class OSHI_UtilsTest {

    /**
     * Test class for OSHI_Utils
     * Method under test is getDriveSerialNumber. This method retrieves the serial number of the drive based on a provided path
     */

    @Test
    public void shouldReturnNullWhenPathIsNotAMountPoint(@TempDir Path tempDir) {
        String path = tempDir.resolve("missing").toString();
        assertNull(OSHI_Utils.getDriveSerialNumber(path));
        assertNull(OSHI_Utils.getDriveSerialNumber(path, Collections.emptyList()));
    }

    @Test
    public void existingPathStillUsesFallbackWhenNoDiskMatches(@TempDir Path tempDir) {
        String serial = OSHI_Utils.getDriveSerialNumber(tempDir.toString(), Collections.emptyList());
        assertNotNull(serial);
        assertTrue(serial.startsWith("fallback:"));
    }

    @Test
    public void existingPathUsesMatchingDiskIdentity(@TempDir Path tempDir) {
        HWDiskStore disk = mock(HWDiskStore.class);
        HWPartition partition = mock(HWPartition.class);
        when(disk.getPartitions()).thenReturn(Collections.singletonList(partition));
        when(partition.getMountPoint()).thenReturn(tempDir.toAbsolutePath().getRoot().toString());
        when(partition.getUuid()).thenReturn("partition-id");

        assertEquals("partition-id", OSHI_Utils.getDriveSerialNumber(tempDir.toString(), Collections.singletonList(disk)));
    }

    @Test
    public void getSerialNumber() {
        String serial = OSHI_Utils.getDriveSerialNumber(".");
        System.out.println("serial: " + serial);
    }

    @Test
    public void getDrive() {
        HWDiskStore disk = OSHI_Utils.getDrive("./");
        System.out.println("disk name: " + disk.getName());
        System.out.println("disk.getPartitions(): " + disk.getPartitions().size());
        System.out.println("disk.getTimeStamp(): " + disk.getTimeStamp());
        assertNotNull(disk);
    }

    @Test
    public void getDrive_Unix() {
        Map<String, StableDriveIdentifier.DriveId> m = buildMountToStableId();
        for (Map.Entry<String, StableDriveIdentifier.DriveId> entry : m.entrySet()) {
            String mount = entry.getKey();
            StableDriveIdentifier.DriveId id = entry.getValue();
            System.out.println(mount + " -> " + id);
        }

    }

}