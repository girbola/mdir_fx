
package com.girbola.controllers.imageViewer;

import com.girbola.Main;
import com.girbola.controllers.datefixer.DateFixPopulate;
import com.girbola.fileinfo.FileInfo;
import com.girbola.messages.Messages;
import com.girbola.misc.Misc;
import com.girbola.persistence.thumbinfo.RawPreviewCache;
import com.girbola.rotate.Rotate;
import common.utils.FileUtils;
import common.utils.ImageHeic;
import common.utils.RawImagePreview;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.concurrent.Task;
import javafx.embed.swing.SwingFXUtils;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.geometry.Rectangle2D;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.girbola.Main.bundle;
import static com.girbola.Main.conf;
import static com.girbola.messages.Messages.errorSmth;
import static com.girbola.messages.Messages.sprintf;
import static com.girbola.misc.Misc.getLineNumber;

public class ImageViewerController {

	private final static String ERROR = ImageViewerController.class.getSimpleName();

//	private List<Path> list = new ArrayList<>();

	private List<FileInfo> fileInfoList;
	private FileInfo currentFileInfo;
	private SimpleIntegerProperty currentImageIndex;
	private long loadVersion;
	private Image pendingImage;
	private Task<BufferedImage> pendingHeic;
	private ImageHeic heicDecoder;
	private Task<RawPreviewCache.Preview> pendingRaw;
	private RawImagePreview rawDecoder;
	private Path thumbnailDatabase;

	private final int zoomPos_x = 64;
	private double zoomPos_y = 64;

	private Path currentFile;
	private Scene scene;
	private Stage stage;
	private double ratio = 0;

	private double zoomScale = 1;
	private String orientation;

	private double X_OFFSET;
	private double Y_OFFSET;
	private double layout_x;
	private double layout_y;

	private double IMAGE_WIDTH = 0;
	private double IMAGE_HEIGHT = 0;

	private DoubleProperty C_WIDTH = new SimpleDoubleProperty();
	private DoubleProperty C_HEIGHT = new SimpleDoubleProperty();

   @FXML private AnchorPane anchor_main;

   @FXML private HBox bottom_controls;
   @FXML private StackPane stackPane;

   @FXML private HBox top_bar;

   @FXML private AnchorPane image_anchor;
   @FXML private Button view_next;
   @FXML private Button view_prev;

   @FXML private Button close;
   @FXML private Button zoom_in;
   @FXML private Button zoom_out;

   @FXML private ImageView imageView;
   @FXML private Label image_error;

   @FXML private void close_button(ActionEvent event) {
		closeWindow();
	}

	public void closeWindow() {
		cancelLoading();
		imageView.setImage(null);
		stage.close();
	}

	private void dragWindow() {
		scene.setOnMousePressed(new EventHandler<MouseEvent>() {
			@Override
			public void handle(MouseEvent event) {
				X_OFFSET = (stage.getX() - event.getScreenX());
				Y_OFFSET = (stage.getY() - event.getScreenY());
				layout_x = (imageView.getLayoutX());
				layout_y = (imageView.getLayoutY());

			}
		});
		scene.setOnMouseDragged(new EventHandler<MouseEvent>() {
			@Override
			public void handle(MouseEvent event) {
				stage.setX(event.getScreenX() + X_OFFSET);
				if (event.getScreenY() <= 0) {
					stage.setY(0);
				} else {
					stage.setY(event.getScreenY() + Y_OFFSET);
				}
				sprintf("event.getScreenY(); = " + event.getScreenY());
			}
		});

	}

	private void initKeyEvent() {

		scene.setOnKeyPressed(new EventHandler<KeyEvent>() {
			@Override
			public void handle(KeyEvent event) {
				if (event.getCode() == (KeyCode.ESCAPE)) {
					sprintf("Escape pressed");
					closeWindow();
				}
				if (event.getCode() == (KeyCode.MINUS)) {
					sprintf("Minus key pressed");
					zoomOut();
				}
				if (event.getCode() == (KeyCode.PLUS)) {
					sprintf("Plus key pressed");
					zoomIn();
				}
				Messages.sprintf("keyEvent: " + event.getCode());
			}
		});
	}

   @FXML private void view_next_action(ActionEvent event) {
		navigate(1);
	}

	private void loadImage(FileInfo fileInfo) {
		cancelLoading();
		long version = loadVersion;
		imageView.setImage(null);
		image_error.setVisible(false);
		if (fileInfo.isRaw()) {
			loadRaw(fileInfo, Paths.get(fileInfo.getOrgPath()), version);
		} else if (fileInfo.isImage()) {
			Path path = Paths.get(fileInfo.getOrgPath());
			if (FileUtils.supportedHeic(path)) {
				loadHeic(fileInfo, path, version);
			} else {
				Image image = new Image(path.toUri().toString(), 0, 0, true, true, true);
				pendingImage = image;
				image.progressProperty().addListener((observable, oldValue, newValue) -> {
					if (newValue.doubleValue() >= 1.0) {
						finishImageLoad(fileInfo, image, version);
					}
				});
				if (image.getProgress() >= 1.0) {
					finishImageLoad(fileInfo, image, version);
				}
			}
		} else if (fileInfo.isVideo()) {


			Messages.warningText("Video viewing is not ready yet");

			Path path = Paths.get(fileInfo.getOrgPath());

			if (conf.isVlcSupport()) {
				sprintf(" if (conf.isVlcSupport()) {..");
				if (Files.exists(path)) {
//					playVideo(path, frame);
					Messages.warningText("Video viewing is not ready yet");
				} else {
					Messages.errorSmth(ERROR, bundle.getString("imageNotExists") + " " + path, null, getLineNumber(), true);
				}
			} else {
				if (Files.exists(path)) {
					try {
						Desktop.getDesktop().open(path.toFile());
					} catch (IOException ex) {
						Logger.getLogger(DateFixPopulate.class.getName()).log(Level.SEVERE, null, ex);
						errorSmth(ERROR, "", ex, Misc.getLineNumber(), true);
					}
				} else {
					Messages.errorSmth(ERROR, bundle.getString("imageNotExists") + " " + path, null, getLineNumber(), true);
				}
			}

//			SQL_Utils.loadth
		}
//		image.widthProperty().addListener(new ChangeListener<Number>() {
//
//			@Override
//			public void changed(ObservableValue<? extends Number> observable, Number oldValue, Number newValue) {
//				stage.setWidth((double) newValue);
//			}
//		});
//		image.heightProperty().addListener(new ChangeListener<Number>() {
//
//			@Override
//			public void changed(ObservableValue<? extends Number> observable, Number oldValue, Number newValue) {
//				stage.setHeight((double) newValue);
//			}
//		});
	}

   @FXML private void view_prev_action(ActionEvent event) {
		navigate(-1);
	}

	private void navigate(int direction) {
		if (fileInfoList == null || fileInfoList.isEmpty()) {
			return;
		}
		currentImageIndex.set(Math.floorMod(currentImageIndex.get() + direction, fileInfoList.size()));
		loadImage(fileInfoList.get(currentImageIndex.get()));
	}

	private void cancelLoading() {
		loadVersion++;
		if (pendingImage != null) {
			pendingImage.cancel();
			pendingImage = null;
		}
		if (heicDecoder != null) {
			heicDecoder.cancel();
			heicDecoder = null;
		}
		if (pendingHeic != null) {
			pendingHeic.cancel();
			pendingHeic = null;
		}
		if (rawDecoder != null) {
			rawDecoder.cancel();
			rawDecoder = null;
		}
		if (pendingRaw != null) {
			pendingRaw.cancel();
			pendingRaw = null;
		}
	}

	private void loadRaw(FileInfo fileInfo, Path path, long version) {
		RawImagePreview decoder = new RawImagePreview();
		RawPreviewCache cache = new RawPreviewCache(thumbnailDatabase);
		rawDecoder = decoder;
		Task<RawPreviewCache.Preview> task = new Task<>() {
			@Override
			protected RawPreviewCache.Preview call() throws IOException {
				return cache.load(path, fileInfo.getOrgPath(), decoder,
						fileInfo.getThumb_offset(), fileInfo.getThumb_length());
			}
		};
		pendingRaw = task;
		task.setOnSucceeded(event -> {
			if (version == loadVersion) {
				pendingRaw = null;
				rawDecoder = null;
				RawPreviewCache.Preview preview = task.getValue();
				finishImageLoad(fileInfo, SwingFXUtils.toFXImage(preview.image(), null), version);
				if (!preview.cached() && thumbnailDatabase != null) {
					Thread cacheWriter = new Thread(() -> cache.save(path, fileInfo.getOrgPath(),
							fileInfo.getFileInfo_id(), preview), "raw-preview-cache-writer");
					cacheWriter.setDaemon(true);
					cacheWriter.start();
				}
			}
		});
		task.setOnFailed(event -> {
			if (version == loadVersion) {
				pendingRaw = null;
				rawDecoder = null;
				showImageError(path, task.getException());
			}
		});
		Thread thread = new Thread(task, "raw-viewer-decoder");
		thread.setDaemon(true);
		thread.start();
	}

	private void loadHeic(FileInfo fileInfo, Path path, long version) {
		ImageHeic decoder = new ImageHeic();
		heicDecoder = decoder;
		Task<BufferedImage> task = new Task<>() {
			@Override
			protected BufferedImage call() throws IOException {
				return decoder.read(path);
			}
		};
		pendingHeic = task;
		task.setOnSucceeded(event -> {
			if (version == loadVersion) {
				pendingHeic = null;
				heicDecoder = null;
				finishImageLoad(fileInfo, SwingFXUtils.toFXImage(task.getValue(), null), version);
			}
		});
		task.setOnFailed(event -> {
			if (version == loadVersion) {
				pendingHeic = null;
				heicDecoder = null;
				showImageError(path, task.getException());
			}
		});
		Thread thread = new Thread(task, "heic-viewer-decoder");
		thread.setDaemon(true);
		thread.start();
	}

	private void finishImageLoad(FileInfo fileInfo, Image image, long version) {
		if (version != loadVersion) {
			return;
		}
		pendingImage = null;
		if (image.isError() || image.getWidth() <= 0 || image.getHeight() <= 0) {
			showImageError(Paths.get(fileInfo.getOrgPath()), image.getException());
			return;
		}
		double rotation = Rotate.rotate(fileInfo.getOrientation());
		boolean rotated = Math.abs(rotation) == 90;
		double width = rotated ? image.getHeight() : image.getWidth();
		double height = rotated ? image.getWidth() : image.getHeight();
		Rectangle2D bounds = Screen.getScreensForRectangle(stage.getX(), stage.getY(), 1, 1)
				.stream().findFirst().orElse(Screen.getPrimary()).getVisualBounds();
		double scale = Math.min((bounds.getWidth() - 100) / width, (bounds.getHeight() - 100) / height);
		stage.setWidth(width * scale);
		stage.setHeight(height * scale);
		imageView.fitWidthProperty().unbind();
		imageView.fitHeightProperty().unbind();
		imageView.fitWidthProperty().bind(rotated ? scene.heightProperty() : scene.widthProperty());
		imageView.fitHeightProperty().bind(rotated ? scene.widthProperty() : scene.heightProperty());
		imageView.setRotate(rotation);
		imageView.setImage(image);
	}

	private void showImageError(Path path, Throwable exception) {
		Logger.getLogger(ImageViewerController.class.getName()).log(Level.WARNING, "Cannot load image " + path, exception);
		image_error.setText(bundle.getString("cannotReadImage") + "\n" + path);
		image_error.setVisible(true);
	}

   @FXML private void zoom_in_action(ActionEvent event) {
		zoomIn();
	}

   @FXML private void zoom_out_action(ActionEvent event) {
		zoomOut();
	}

	public void init(List<FileInfo> fileInfoList, FileInfo currentFileInfo, Scene scene, Stage stage) {
		init(fileInfoList, currentFileInfo, scene, stage, null);
	}

	public void init(List<FileInfo> fileInfoList, FileInfo currentFileInfo, Scene scene, Stage stage, Path thumbnailDatabase) {
		this.fileInfoList = fileInfoList;
		this.currentFileInfo = currentFileInfo;
		this.scene = scene;
		this.stage = stage;
		this.thumbnailDatabase = thumbnailDatabase;
		if (fileInfoList == null || fileInfoList.size() <= 1) {
			view_next.setVisible(false);
			view_prev.setVisible(false);
		}
		currentImageIndex = new SimpleIntegerProperty(fileInfoList == null || fileInfoList.isEmpty()
				? 0 : getCurrentNumber(fileInfoList, currentFileInfo));
		imageView.setPreserveRatio(true);

		loadImage(currentFileInfo);
		stage.xProperty().addListener(new ChangeListener<Number>() {

			@Override
			public void changed(ObservableValue<? extends Number> observable, Number oldValue, Number newValue) {
				Messages.sprintf("stage Xproperty: " + newValue);
				Main.conf.setImageViewXProperty((double) newValue);
			}
		});
		stage.yProperty().addListener(new ChangeListener<Number>() {

			@Override
			public void changed(ObservableValue<? extends Number> observable, Number oldValue, Number newValue) {
				Messages.sprintf("stage Yproperty: " + newValue);
				Main.conf.setImageViewYProperty((double) newValue);
			}
		});
		for(Screen scr : Screen.getScreens()) {
//			Main.conf.getWindowStartHeight()
//			scr.getBounds().getMaxX();
		}
		stage.setX(Main.conf.getWindowStartPosX());
		stage.setY(Main.conf.getWindowStartPosY());
//		stage.heightProperty().addListener(new ChangeListener<Number>() {
//			@Override
//			public void changed(ObservableValue<? extends Number> observable, Number oldValue, Number newValue) {
//				imageView.setFitHeight((double) newValue - 100.0);
//			}
//		});
//		stage.widthProperty().addListener(new ChangeListener<Number>() {
//			@Override
//			public void changed(ObservableValue<? extends Number> observable, Number oldValue, Number newValue) {
//				imageView.setFitWidth((double) newValue - 100.0);
//			}
//		});
		stage.focusedProperty().addListener(new ChangeListener<Boolean>() {
			@Override
			public void changed(ObservableValue<? extends Boolean> observable, Boolean oldValue, Boolean newValue) {
				if (!newValue) {
					sprintf("focus lost");
					closeWindow();
				}
			}
		});
		scene.setOnMouseEntered(new EventHandler<MouseEvent>() {
			@Override
			public void handle(MouseEvent event) {
				top_bar.setVisible(true);
				bottom_controls.setVisible(true);
			}
		});
		scene.setOnMouseExited(new EventHandler<MouseEvent>() {
			@Override
			public void handle(MouseEvent event) {
				top_bar.setVisible(false);
				bottom_controls.setVisible(false);
			}
		});

		imageView.fitWidthProperty().bind(scene.widthProperty());
		imageView.fitHeightProperty().bind(scene.heightProperty());

		stage.setY(0);
		dragWindow();
		initKeyEvent();
	}

	private int getCurrentNumber(List<FileInfo> fileInfoList, FileInfo fileInfoToSearch) {
		AtomicInteger counter = new AtomicInteger();
		for (FileInfo fileInfo : fileInfoList) {
			if (fileInfo.equals(fileInfoToSearch)) {
				return counter.get();
			}
			counter.incrementAndGet();
		}
		return 0;
	}

	public void clearImage() {
		sprintf("Clearing image");
		cancelLoading();
		imageView.setImage(null);
	}

	public double getImageView_width() {
		return imageView.getBoundsInLocal().getWidth();
	}

	public double getImageView_height() {
		return imageView.getBoundsInLocal().getHeight();
	}

	private void zoomIn() {
		if ((stage.getWidth() + zoomPos_x) >= (Misc.getScreenBounds().getWidth() - 10)) {
			return;
		}
		if ((stage.getHeight() + zoomPos_x) >= (Misc.getScreenBounds().getHeight() - 10)) {
			return;
		}
		stage.setWidth(stage.getWidth() + zoomPos_x);
		stage.setHeight(stage.getHeight() + zoomPos_y);
		sprintf("zoomPos: " + zoomPos_x + " iv width: " + getImageView_width());
	}

	private void zoomOut() {
		if ((stage.getWidth() - zoomPos_x) <= 200) {
			return;
		}
		if ((stage.getHeight() - zoomPos_x) <= 200) {
			return;
		}

		stage.setWidth(stage.getWidth() - zoomPos_x);
		stage.setHeight(stage.getHeight() - zoomPos_y);
		sprintf("btm: " + bottom_controls.getHeight() + " i_a : " + image_anchor.getHeight() + " tp: "
				+ top_bar.getHeight());
		sprintf("zoomPos: " + zoomPos_x + " iv width: " + getImageView_width());
	}

}
