package org.itpc_advanced.view;

import org.itpc_advanced.model.TemperatureRecord;
import org.itpc_advanced.viewmodel.MainViewModel;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.text.Text;

/**
 * Контроллер левой панели (input.fxml). Состав полей/обработчиков
 * задан разметкой и неизменен.
 */
public class InputController {

	@FXML
	private TableView<TemperatureRecord> table;

	@FXML
	private TableColumn<TemperatureRecord, Number> column;

	@FXML
	private TextArea manualInputTextArea;

	@FXML
	private Text typeText;

	@FXML
	private Text timeStampText;

	@FXML
	private Text timeStepText;

	@FXML
	private Text pointsCountText;

	@FXML
	private Text typeValueText;

	@FXML
	private Text timeStampValueText;

	@FXML
	private Text timeStepValueText;

	@FXML
	private Text pointsCountValueText;

	@FXML
	private Button scanBtn;

	@FXML
	private Button loadFromFolderBtn;

	@FXML
	private Button saveBtn;

	@FXML
	private Button calculateBtn;

	private MainViewModel viewModel;

	public InputController(MainViewModel viewModel) {
		this.viewModel = viewModel;
	}

	@FXML
	void initialize() {
		scanBtn.disableProperty().bind(viewModel.scanningProperty());
		loadFromFolderBtn.disableProperty().bind(viewModel.scanningProperty());
		setupTable();
		bindValueElements();
		bindLocalizedLabels();
	}

	/**
	 * Scan: асинхронный запуск скана; кнопка блокируется на время выполнения,
	 * статус — в message-биндинге (см. ScanService/MainViewModel).
	 */
	@FXML
	void onScanBtnAction(ActionEvent event) {
		viewModel.scanFromDevice();
	}

	/**
	 * Calculate: пересчёт из ручного ввода.
	 */
	@FXML
	void onCalculateBtnAction(ActionEvent event) {
		viewModel.calculateFromManualInput();
	}

	/**
	 * Save: сохранение выбранной записи.
	 */
	@FXML
	void onSaveBtnAction(ActionEvent event) {
		viewModel.saveSelectedToFile(saveBtn.getScene().getWindow());
	}

	/**
	 * Загрузить из папки: DirectoryChooser -> дамп сессии в таблицу.
	 */
	@FXML
	void onLoadFromFolderAction(ActionEvent event) {
		viewModel.loadFromDirectory(loadFromFolderBtn.getScene().getWindow());
	}

	private void setupTable() {
		column.setCellValueFactory(new PropertyValueFactory<TemperatureRecord, Number>("id"));
		column.setCellFactory(col -> createFileCell());

		Label placeholder = new Label();
		viewModel.binder().bindText(placeholder.textProperty(), "table.placeholder");
		table.setPlaceholder(placeholder);

		table.getSelectionModel().selectedItemProperty()
				.addListener((obs, oldItem, newItem) -> viewModel.updateSelectedItem(newItem));
		table.setItems(viewModel.getRecords());

		// Смена языка: ячейки кэшируют текст, перерисовываем колонку.
		viewModel.getLocalization().resourceBundleProperty().addListener((obs, oldBundle, newBundle) -> {
			column.setVisible(false);
			column.setVisible(true);
		});
	}

	/**
	 * Ячейка "Файл N" с учётом локализации.
	 */
	private TableCell<TemperatureRecord, Number> createFileCell() {
		return new TableCell<TemperatureRecord, Number>() {
			@Override
			protected void updateItem(Number fileId, boolean empty) {
				super.updateItem(fileId, empty);
				if (empty || fileId == null) {
					setText(null);
				} else {
					setText(viewModel.binder().tr("table.file.prefix") + " " + fileId);
				}
			}
		};
	}

	/**
	 * Значения info-панели и TextArea ручного ввода.
	 */
	private void bindValueElements() {
		typeValueText.textProperty().bind(viewModel.typeProperty());
		timeStampValueText.textProperty().bind(viewModel.timeStampProperty());
		timeStepValueText.textProperty().bind(viewModel.timeStepProperty());
		pointsCountValueText.textProperty().bind(viewModel.pointsCountProperty());
		manualInputTextArea.textProperty().bindBidirectional(viewModel.manualInputProperty());
	}

	/**
	 * Локализация подписей панели.
	 */
	private void bindLocalizedLabels() {
		viewModel.binder().bindText(scanBtn.textProperty(), "button.scan");
		viewModel.binder().bindText(loadFromFolderBtn.textProperty(), "button.load.folder");
		viewModel.binder().bindText(saveBtn.textProperty(), "button.save");
		viewModel.binder().bindText(calculateBtn.textProperty(), "button.calculate");
		viewModel.binder().bindText(timeStampText.textProperty(), "df.timestamp");
		viewModel.binder().bindText(typeText.textProperty(), "df.tc.type");
		viewModel.binder().bindText(timeStepText.textProperty(), "df.timestep");
		viewModel.binder().bindText(pointsCountText.textProperty(), "df.points.count");
	}

}
