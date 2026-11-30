package com.girbola.controllers.datefixer;

import com.girbola.fileinfo.FileInfo;
import javafx.scene.layout.HBox;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class SelectorFilesTest {

    @Test
    void collectsMetadataAndImageFrameDatesFromTheSuppliedPane() {
        FileInfo imageFile = new FileInfo();
        FileInfo otherFile = new FileInfo();
        VBox imageFrame = new VBox();
        imageFrame.setId(DateFixConstants.IMAGEFRAME.getType());
        imageFrame.setUserData(imageFile);
        VBox otherBox = new VBox();
        otherBox.setUserData(otherFile);
        VBox emptyBox = new VBox();
        HBox otherNode = new HBox();
        otherNode.setUserData(new FileInfo());
        TilePane pane = new TilePane(imageFrame, otherBox, emptyBox, otherNode);

        ModelDatefix.SelectorFiles files = ModelDatefix.collectSelectorFiles(pane);

        assertEquals(List.of(imageFile, otherFile), files.metadataFiles());
        assertEquals(List.of(imageFile), files.dateFiles());
    }

    @Test
    void collectsEmptyListsFromAnEmptyPane() {
        ModelDatefix.SelectorFiles files = ModelDatefix.collectSelectorFiles(new TilePane());

        assertEquals(List.of(), files.metadataFiles());
        assertEquals(List.of(), files.dateFiles());
    }
}
