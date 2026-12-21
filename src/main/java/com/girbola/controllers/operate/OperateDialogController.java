package com.girbola.controllers.operate;

import com.girbola.Main;
import com.girbola.controllers.main.ModelOperate;
import com.girbola.fileinfo.FileInfo;
import com.girbola.messages.Messages;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.OverrunStyle;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.converter.NumberStringConverter;

import java.util.ResourceBundle;


public class OperateDialogController {

	private final String ERROR = OperateDialogController.class.getSimpleName();

   @FXML ResourceBundle bundle;
   @FXML private Label cp_copyTo_Input;
   @FXML private Label cp_copyFrom_Input;
   @FXML private Label cp_copied_Input;
   @FXML private Label cp_renamedFiles_Input;
   @FXML private Label cp_totalFiles_Input;
   @FXML private Label cp_filesLeft_Input;
   @FXML private Label cp_transferRate_Input;
   @FXML private Label cp_timeElapsed_Input;
   @FXML private Label cp_timeLeft_Input;
   @FXML private Label cp_duplicatedFiles_Input;
   @FXML private ProgressBar totalProgressBar;
   @FXML private Button start_btn;
   @FXML private Button dry_run_btn;
   @FXML private Button cancel_btn;
   @FXML private Label current_workdir;

   @FXML private Button listOfWorkDir;
   @FXML private ProgressBar copyProgressBar;

	private ModelOperate modelOperate;

	public void init(ModelOperate modelOperate, List<FileInfo> files) {
		this.modelOperate = modelOperate;

		Main.setProcessCancelled(false);

		cp_copyFrom_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().copyFrom_property());
		cp_copyTo_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().copyTo_property());
		cp_filesLeft_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().filesLeft_property(), new NumberStringConverter());
		cp_copied_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().copied_property(), new NumberStringConverter());
		cp_renamedFiles_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().renamed_property(), new NumberStringConverter());

		cp_timeLeft_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().timeLeft_property());

		cp_timeElapsed_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().timeElapsed_property());

		cp_totalFiles_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().totalFiles_property());
		cp_transferRate_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().transferRate_property());
		cp_duplicatedFiles_Input.textProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().duplicated_property(), new NumberStringConverter());
		copyProgressBar.progressProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().copyProgress_property());
		totalProgressBar.progressProperty().bindBidirectional(this.modelOperate.getCopyProcess_values().totalProgress_property());
		this.modelOperate.setStartButton(start_btn);
		this.modelOperate.setCancelButton(cancel_btn);
		this.modelOperate.setTotalFilesProgress(totalProgressBar);
		this.modelOperate.setCopy_progressBar(copyProgressBar);
		current_workdir.setText(Main.conf.getWorkDir());
		dry_run_btn.setOnAction(event -> runDryRun(files));
	}

	void readyToCopy(boolean hasFiles, Runnable closeAction) {
		start_btn.setDisable(!hasFiles);
		dry_run_btn.setDisable(!hasFiles);
		showCloseButton(closeAction);
	}

	void copying(Runnable cancelAction) {
		start_btn.setDisable(true);
		dry_run_btn.setDisable(true);
		cancel_btn.setText(Main.bundle.getString("cancel"));
		cancel_btn.setDisable(false);
		cancel_btn.setOnAction(event -> {
			cancel_btn.setDisable(true);
			cancelAction.run();
		});
	}

	void copyFinished(Runnable closeAction) {
		start_btn.setDisable(true);
		dry_run_btn.setDisable(true);
		showCloseButton(closeAction);
	}

	private void showCloseButton(Runnable closeAction) {
		cancel_btn.setText(Main.bundle.getString("close"));
		cancel_btn.setDisable(false);
		cancel_btn.setOnAction(event -> closeAction.run());
	}

	private void runDryRun(List<FileInfo> files) {
		dry_run_btn.setDisable(true);
		start_btn.setDisable(true);
		cancel_btn.setDisable(true);

		Task<List<CopyDryRun.PreviewEntry>> previewTask = new Task<>() {
			@Override
			protected List<CopyDryRun.PreviewEntry> call() throws Exception {
				return CopyDryRun.inspect(files);
			}
		};
		previewTask.setOnSucceeded(event -> {
			showPreview(previewTask.getValue());
			setPreviewButtonsEnabled(true);
		});
		previewTask.setOnFailed(event -> {
			Alert alert = Messages.createAlert(Alert.AlertType.ERROR);
			alert.setTitle("Dry run failed");
			alert.setHeaderText("Could not inspect the copy operation.");
			alert.setContentText(previewTask.getException().getMessage());
			alert.showAndWait();
			setPreviewButtonsEnabled(true);
		});

		Thread thread = new Thread(previewTask, "Copy dry-run");
		thread.setDaemon(true);
		thread.start();
	}

	private void showPreview(List<CopyDryRun.PreviewEntry> entries) {
		Alert alert = Messages.createAlert(Alert.AlertType.INFORMATION);
		alert.setTitle("Copy dry run");
		alert.setHeaderText("Copy operation preview");
		alert.getDialogPane().setContent(createPreviewContent(entries));
		alert.getDialogPane().setPrefSize(1050, 550);
		alert.setResizable(true);
		alert.showAndWait();
	}

	static VBox createPreviewContent(List<CopyDryRun.PreviewEntry> entries) {
		long copies = entries.stream().filter(entry -> entry.status() == CopyDryRun.Status.COPY).count();
		long renames = entries.stream().filter(entry -> entry.status() == CopyDryRun.Status.RENAME).count();
		long duplicates = entries.stream().filter(entry -> entry.status() == CopyDryRun.Status.DUPLICATE).count();
		long invalid = entries.stream().filter(entry -> entry.status() == CopyDryRun.Status.INVALID).count();
		String summary = "Files: " + entries.size() + " | Copies: " + copies + " | Renames: " + renames
				+ " | Duplicates: " + duplicates + " | Issues: " + invalid
				+ "\nThis preview does not modify files or the workdir database.";

		Label summaryLabel = new Label(summary);
		summaryLabel.setWrapText(true);
		ComboBox<String> statusFilter = new ComboBox<>();
		statusFilter.getItems().add("All");
		Arrays.stream(CopyDryRun.Status.values()).map(Enum::name).forEach(statusFilter.getItems()::add);
		statusFilter.setValue("All");
		Label filterLabel = new Label("Status:");
		filterLabel.setLabelFor(statusFilter);
		HBox filterRow = new HBox(8, filterLabel, statusFilter);
		filterRow.setAlignment(Pos.CENTER_LEFT);

		FilteredList<CopyDryRun.PreviewEntry> filtered = new FilteredList<>(FXCollections.observableArrayList(entries));
		statusFilter.valueProperty().addListener((observable, oldValue, value) ->
				filtered.setPredicate(entry -> "All".equals(value) || entry.status().name().equals(value)));
		SortedList<CopyDryRun.PreviewEntry> sorted = new SortedList<>(filtered);
		TableView<CopyDryRun.PreviewEntry> table = new TableView<>(sorted);
		sorted.comparatorProperty().bind(table.comparatorProperty());
		table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
		table.setPlaceholder(new Label("No files to display."));
		table.getColumns().add(previewColumn("Status", entry -> entry.status().name(), 100, false));
		table.getColumns().add(previewColumn("Source", CopyDryRun.PreviewEntry::source, 320, true));
		table.getColumns().add(previewColumn("Destination", CopyDryRun.PreviewEntry::destination, 320, true));
		table.getColumns().add(previewColumn("Details", CopyDryRun.PreviewEntry::detail, 260, false));
		VBox.setVgrow(table, Priority.ALWAYS);

		VBox content = new VBox(10, summaryLabel, filterRow, table);
		content.setPadding(new Insets(8));
		content.setPrefSize(1020, 460);
		return content;
	}

	private static TableColumn<CopyDryRun.PreviewEntry, String> previewColumn(
			String title, Function<CopyDryRun.PreviewEntry, String> value, double width, boolean path) {
		TableColumn<CopyDryRun.PreviewEntry, String> column = new TableColumn<>(title);
		column.setPrefWidth(width);
		column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
		column.setCellFactory(ignored -> new TableCell<>() {
			@Override
			protected void updateItem(String item, boolean empty) {
				super.updateItem(item, empty);
				setText(empty ? null : item);
				setTooltip(empty || item == null || item.isBlank() ? null : new Tooltip(item));
				setTextOverrun(path ? OverrunStyle.CENTER_ELLIPSIS : OverrunStyle.ELLIPSIS);
			}
		});
		return column;
	}

	private void setPreviewButtonsEnabled(boolean enabled) {
		dry_run_btn.setDisable(!enabled);
		start_btn.setDisable(!enabled);
		cancel_btn.setDisable(!enabled);
	}
}
