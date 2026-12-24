package com.girbola.controllers.folderanalyzer;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.MouseEvent;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

public class FolderAnalyzerController {

    @FXML private TextField pathField;
    @FXML private CheckBox recursiveCheckBox;
    @FXML private TextField searchField;
    @FXML private Button analyzeButton;
    @FXML private Button exportButton;

    @FXML private Label totalFilesLabel;
    @FXML private Label totalFoldersLabel;
    @FXML private Label totalSizeLabel;
    @FXML private Label statusLabel;
    @FXML private ProgressIndicator progressIndicator;

    @FXML private TableView<AnalyzedFileInfo> filesTable;
    @FXML private TableColumn<AnalyzedFileInfo, String> nameColumn;
    @FXML private TableColumn<AnalyzedFileInfo, String> typeColumn;
    @FXML private TableColumn<AnalyzedFileInfo, String> extColumn;
    @FXML private TableColumn<AnalyzedFileInfo, String> sizeColumn;
    @FXML private TableColumn<AnalyzedFileInfo, String> modifiedColumn;
    @FXML private TableColumn<AnalyzedFileInfo, String> pathColumn;

    @FXML private PieChart extensionChart;

    private final FolderAnalyzerService service = new FolderAnalyzerService();
    private final ObservableList<AnalyzedFileInfo> masterData = FXCollections.observableArrayList();
    private FilteredList<AnalyzedFileInfo> filteredData;
    private FolderReport lastReport;


    public void init(Path folderPath) {
        //pathField.setText(folderPath.toString());
        Platform.runLater(() -> {

        nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
        typeColumn.setCellValueFactory(new PropertyValueFactory<>("type"));
        extColumn.setCellValueFactory(new PropertyValueFactory<>("extension"));
        sizeColumn.setCellValueFactory(new PropertyValueFactory<>("formattedSize"));
        modifiedColumn.setCellValueFactory(new PropertyValueFactory<>("lastModified"));
        pathColumn.setCellValueFactory(new PropertyValueFactory<>("relativePath"));

        // Numeric sort for the formatted size column
        sizeColumn.setComparator((s1, s2) -> 0);

        filteredData = new FilteredList<>(masterData, p -> true);
        filesTable.setItems(filteredData);

        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilter(newVal));

        // Default to the current working directory

            Path currentDir = Paths.get(folderPath.toString()).toAbsolutePath().normalize();
            pathField.setText(currentDir.toString());
            runAnalysis(currentDir);
        });
//        Path currentDir = Paths.get("").toAbsolutePath().normalize();
//        pathField.setText(currentDir.toString());
//        runAnalysis(currentDir);
    }

    @FXML
    private void onBrowse() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Select Folder to Analyze");
        Path current = Paths.get(pathField.getText().trim());
        if (Files.isDirectory(current)) {
            chooser.setInitialDirectory(current.toFile());
        }
        File selected = chooser.showDialog(pathField.getScene().getWindow());
        if (selected != null) {
            pathField.setText(selected.getAbsolutePath());
            runAnalysis(selected.toPath());
        }
    }

    @FXML
    private void onAnalyze() {
        String text = pathField.getText().trim();
        if (text.isEmpty()) {
            showAlert("Invalid Path", "Please enter or browse to a valid folder path.");
            return;
        }
        Path target = Paths.get(text);
        if (!Files.isDirectory(target)) {
            showAlert("Folder Not Found", "The specified path is not an existing directory:" + text);
            return;
        }
        runAnalysis(target);
    }

    @FXML
    private void onExportCsv() {
        if (lastReport == null || masterData.isEmpty()) {
            showAlert("Nothing to Export", "Analyze a folder first before exporting.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Folder Report as CSV");
        chooser.setInitialFileName("folder-report.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = chooser.showSaveDialog(pathField.getScene().getWindow());
        if (file == null) return;

        try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            writer.write("Name,Type,Extension,SizeBytes,FormattedSize,LastModified,RelativePath");
            writer.newLine();
            for (AnalyzedFileInfo info : filteredData) {
                writer.write(String.join(",",
                        escapeCsv(info.getName()),
                        escapeCsv(info.getType()),
                        escapeCsv(info.getExtension()),
                        String.valueOf(info.getSizeBytes()),
                        escapeCsv(info.getFormattedSize()),
                        escapeCsv(info.getLastModified()),
                        escapeCsv(info.getRelativePath())
                ));
                writer.newLine();
            }
            statusLabel.setText("Exported CSV to: " + file.getAbsolutePath());
        } catch (IOException e) {
            showAlert("Export Failed", "Could not write CSV file: " + e.getMessage());
        }
    }

    private void runAnalysis(Path target) {
        boolean recursive = recursiveCheckBox.isSelected();
        setBusy(true);
        statusLabel.setText("Analyzing: " + target + " ...");

        Task<FolderReport> task = new Task<>() {
            @Override
            protected FolderReport call() throws Exception {
                return service.analyze(target, recursive);
            }
        };

        task.setOnSucceeded(e -> {
            lastReport = task.getValue();
            masterData.setAll(lastReport.items());
            totalFilesLabel.setText(String.valueOf(lastReport.totalFiles()));
            totalFoldersLabel.setText(String.valueOf(lastReport.totalFolders()));
            totalSizeLabel.setText(AnalyzedFileInfo.formatBytes(lastReport.totalSizeBytes()));
            updateChart(lastReport.extensionCounts());
            applyFilter(searchField.getText());
            setBusy(false);
            statusLabel.setText("Done. Analyzed " + lastReport.rootPath());
        });

        task.setOnFailed(e -> {
            setBusy(false);
            Throwable ex = task.getException();
            statusLabel.setText("Analysis failed: " + (ex != null ? ex.getMessage() : "Unknown error"));
            showAlert("Analysis Error", ex != null ? ex.getMessage() : "Unknown error occurred.");
        });

        Thread thread = new Thread(task, "folder-analyzer-worker");
        thread.setDaemon(true);
        thread.start();
    }

    private void applyFilter(String query) {
        String lower = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        filteredData.setPredicate(item -> {
            if (lower.isEmpty()) return true;
            return item.getName().toLowerCase(Locale.ROOT).contains(lower)
                    || item.getExtension().toLowerCase(Locale.ROOT).contains(lower)
                    || item.getRelativePath().toLowerCase(Locale.ROOT).contains(lower);
        });
    }

    private void updateChart(Map<String, Long> extensionCounts) {
        ObservableList<PieChart.Data> chartData = FXCollections.observableArrayList();
        List<Map.Entry<String, Long>> toSort = new ArrayList<>(extensionCounts.entrySet());
        toSort.sort(Map.Entry.comparingByValue(Comparator.reverseOrder()));

        long limit = 8;
        for (Map.Entry<String, Long> entry : toSort) {
            if (limit-- == 0) break;
            String ext = entry.getKey();
            PieChart.Data data = new PieChart.Data(ext + " (" + entry.getValue() + ")", entry.getValue());
            chartData.add(data);
        }

        long shown = toSort.stream()
                .limit(8)
                .mapToLong(Map.Entry::getValue)
                .sum();
        long total = extensionCounts.values().stream().mapToLong(Long::longValue).sum();
        if (total > shown) {
            chartData.add(new PieChart.Data("Other (" + (total - shown) + ")", total - shown));
        }

        // 1. Set the data first so JavaFX creates the slice nodes
        extensionChart.setData(chartData);

        // 2. Now attach click handlers to each slice node
        for (PieChart.Data data : extensionChart.getData()) {
            if (data.getNode() != null) {
                data.getNode().setCursor(Cursor.HAND);
                data.getNode().setOnMouseClicked((MouseEvent event) -> {
                    System.out.println("Slice clicked: " + data.getName() + " (" + data.getPieValue() + ")");

                    // Bonus: Filter the table by clicking a slice (ignores "Other")
                    String label = data.getName();
                    if (!label.startsWith("Other (")) {
                        String extension = label.substring(0, label.lastIndexOf(" ("));
                        searchField.setText(extension);
                    }
                });
            }
        }
    }

    private void setBusy(boolean busy) {
        progressIndicator.setVisible(busy);
        analyzeButton.setDisable(busy);
        exportButton.setDisable(busy);
    }

    private String escapeCsv(String value) {
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
