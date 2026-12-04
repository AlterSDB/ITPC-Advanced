package org.itpc_advanced.viewmodel;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.itpc_advanced.AppContext;
import org.itpc_advanced.exception.DataParseException;
import org.itpc_advanced.model.AppSettings;
import org.itpc_advanced.model.RecordsDatabase;
import org.itpc_advanced.model.TemperatureRecord;
import org.itpc_advanced.model.TemperatureStats;
import org.itpc_advanced.service.DataParser;
import org.itpc_advanced.service.DataProcessor;
import org.itpc_advanced.service.FileService;
import org.itpc_advanced.service.LocalizationBinder;
import org.itpc_advanced.service.LocalizationManager;
import org.itpc_advanced.service.NumericInputPolicy;
import org.itpc_advanced.service.ReportBuilder;
import org.itpc_advanced.service.ScanService;
import org.itpc_advanced.view.SettingsView;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.XYChart;
import javafx.scene.image.Image;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * ViewModel главного окна. Командная модель: UI-полия вызывает методы,
 * пересчёт запускается действием (кнопка/Enter), а не каскадом слушателей.
 *
 * Зависимости (AppContext) получает лениво из композиционного корня:
 * конструктор RecordsDatabase зафиксирован неизменным App.java.
 * Для тестов есть второй конструктор с явным AppContext-поставщиком.
 */
public class MainViewModel {

	private static final String ZERO = "0.0";

	private final RecordsDatabase recordsDatabase;
	private final AppContext context;

	private ScanService scanService;

	/** Окно настроек: повторное нажатие Settings закрывает уже открытое окно. */
	private Stage settingsStage;

	private final ObservableList<TemperatureRecord> records = FXCollections.observableArrayList();
	private final ObservableList<XYChart.Data<Number, Number>> chartData = FXCollections.observableArrayList();

	private final ObjectProperty<TemperatureRecord> selectedRecord = new SimpleObjectProperty<TemperatureRecord>();

	private final StringProperty typeProperty = new SimpleStringProperty("");
	private final StringProperty timeStampProperty = new SimpleStringProperty("");
	private final StringProperty timeStepProperty = new SimpleStringProperty("");
	private final StringProperty pointsCountProperty = new SimpleStringProperty("");

	private final StringProperty averageMaxProperty = new SimpleStringProperty(ZERO);
	private final StringProperty averageMinProperty = new SimpleStringProperty(ZERO);
	private final StringProperty relativeMaxProperty = new SimpleStringProperty(ZERO);
	private final StringProperty relativeMinProperty = new SimpleStringProperty(ZERO);

	private final StringProperty linearOffsetProperty = new SimpleStringProperty(ZERO);
	private final StringProperty targetTemperatureProperty = new SimpleStringProperty(ZERO);

	private final DoubleProperty yAxisLowerBoundProperty = new SimpleDoubleProperty(0.0);
	private final DoubleProperty yAxisUpperBoundProperty = new SimpleDoubleProperty(10.0);

	private final StringProperty manualInputProperty = new SimpleStringProperty("");

	/** Статус-строка для блокировки/разблокировки кнопки Scan. */
	private final ReadOnlyObjectWrapper<String> scanStatusProperty = new ReadOnlyObjectWrapper<String>("");

	/** Идёт ли сейчас скан (для disableProperty кнопки Scan). */
	private final ReadOnlyBooleanWrapper scanningProperty = new ReadOnlyBooleanWrapper(false);

	private final DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

	public MainViewModel(RecordsDatabase recordsDatabase) {
		// Единственная точка, где production-код встречает композиционный корень:
		// сигнатура конструктора зафиксирована неизменным App.java.
		this(recordsDatabase, AppContext.getInstance());
	}

	/**
	 * Тестовый конструктор: зависимости передаются явно.
	 */
	public MainViewModel(RecordsDatabase recordsDatabase, AppContext context) {
		this.recordsDatabase = recordsDatabase;
		this.context = context;

		// Единственный «ридер» состояния: выбор записи -> полный пересчёт UI.
		// Точки выбранной записи показываются в поле ручного ввода
		// (round-trip стабилен: парсер отбрасывает десятичные разделители).
		selectedRecord.addListener((obs, oldRecord, newRecord) -> {
			if (newRecord != null) {
				manualInputProperty.set(ReportBuilder.getTextFromValues(newRecord.getPoints()));
			}
			updateInterface();
		});

		// Смена языка: тип ТЦ и статус хранятся локализованными — обновляем.
		context.getLocalization().resourceBundleProperty().addListener((obs, oldBundle, newBundle) -> updateInterface());
	}

	// ==================== КОМАНДЫ ====================

	/**
	 * Scan: фоновое чтение устройства. Кнопка блокируется на время скана,
	 * результат публикуется на FX-потоке через колбэки ScanService.
	 */
	public void scanFromDevice() {
		if (isScanning()) {
			System.out.println("[MainViewModel] scanFromDevice ignored: already scanning");
			return;
		}

		System.out.println("[MainViewModel] scanFromDevice: demoMode="
				+ context.getSettings().isDemoMode() + ", port=" + context.getSettings().getPortName());
		scanningProperty.set(true);
		scanStatusProperty.set("Scanning...");

		scanService = new ScanService(
				context.createDeviceReader(),
				readyRecords -> onScanSucceeded(readyRecords),
				error -> scanStatusProperty.set(error == null ? "Scan failed" : String.valueOf(error.getMessage())),
				message -> scanStatusProperty.set(message));
		// onDone выполняется всегда (успех/ошибка/отмена): снимаем блокировку.
		scanService.scan(event -> scanningProperty.set(false));
	}

	/**
	 * Результат скана (FX-поток): обновляем репозиторий и таблицу,
	 * автовбираем первую запись, чтобы сразу показать поля и график.
	 * Если dumpSessions == true, сохраняем сессию на диск.
	 */
	private void onScanSucceeded(List<TemperatureRecord> scanned) {
		List<TemperatureRecord> safe = scanned == null ? new ArrayList<TemperatureRecord>() : scanned;
		System.out.println("[MainViewModel] scan succeeded: " + safe.size() + " records");

		recordsDatabase.setRecords(safe);
		records.clear();
		records.addAll(recordsDatabase.getRecords());
		scanStatusProperty.set("Scan done: " + safe.size() + " files");

		if (!records.isEmpty()) {
			updateSelectedItem(records.get(0));
		}

		// Дамп сессии на диск (синхронно, 8 файлов ~100 строк — единицы мс).
		if (context.getSettings().isDumpSessions() && !safe.isEmpty()) {
			java.io.File dumpDir = FileService.defaultDumpDirectory();
			FileService.saveDump(dumpDir, safe);
			scanStatusProperty.set("Scan done: " + safe.size() + " files, saved to " + dumpDir.getName());
		}
	}

	/**
	 * Отмена идущего скана.
	 */
	public void cancelScan() {
		if (scanService != null) {
			scanService.cancel();
		}
	}

	/**
	 * Calculate: разбор ручного ввода и пересчёт по нему.
	 * Парсинг и валидация — в DataParser.parseRecordFromString (бросает
	 * DataParseException), ошибка показывается в UI, а не проглатывается.
	 */
	public void calculateFromManualInput() {
		try {
			TemperatureRecord record = DataParser.parseRecordFromString(manualInputProperty.get());
			// Слушатель selectedRecord вызовет updateInterface сам.
			selectedRecord.set(record);
			scanStatusProperty.set("");
		} catch (DataParseException e) {
			scanStatusProperty.set(e.getMessage());
		}
	}

	/**
	 * Выбор строки таблицы.
	 */
	public void updateSelectedItem(TemperatureRecord temperatureRecord) {
		selectedRecord.set(temperatureRecord);
	}

	/**
	 * Команда поля Target (Enter / потеря фокуса): валидация -> запись -> пересчёт.
	 */
	public void applyTarget(String rawValue) {
		TemperatureRecord record = selectedRecord.get();
		if (record == null) {
			return;
		}

		double current = record.getStats().getTargetTemperature();
		record.setTargetTemperature(NumericInputPolicy.parseOrDefault(rawValue, current));
		updateInterface();
	}

	/**
	 * Команда поля Linear offset (Enter / потеря фокуса).
	 */
	public void applyLinearOffset(String rawValue) {
		TemperatureRecord record = selectedRecord.get();
		if (record == null) {
			return;
		}

		double current = record.getStats().getLinearOffset();
		record.setLinearOffset(NumericInputPolicy.parseOrDefault(rawValue, current));
		updateInterface();
	}

	/**
	 * Save: FileChooser + FileService.saveReport выбранной записи.
	 *
	 * @param owner окно-владелец диалога выбора файла
	 */
	public void saveSelectedToFile(Window owner) {
		TemperatureRecord record = selectedRecord.get();
		if (record == null) {
			return;
		}

		java.io.File target = FileService.chooseSaveFile("report_" + record.getId() + ".txt", owner);
		if (target != null) {
			FileService.saveReport(record, target);
		}
	}

	/**
	 * Загрузка сессии из папки records/rec_...: DirectoryChooser ->
	 * FileService.loadDump -> полная замена таблицы. Кнопки блокируются
	 * на время загрузки.
	 *
	 * @param owner окно-владелец диалога выбора папки
	 */
	public void loadFromDirectory(Window owner) {
		if (isScanning()) {
			System.out.println("[MainViewModel] loadFromDirectory ignored: busy");
			return;
		}

		scanningProperty.set(true);
		try {
			java.io.File dir = FileService.chooseRecordsDirectory(owner);
			if (dir == null) {
				// Отмена диалога.
				return;
			}

			List<TemperatureRecord> loaded = FileService.loadDump(dir);
			if (loaded.isEmpty()) {
				scanStatusProperty.set("No records in: " + dir.getName());
				return;
			}

			recordsDatabase.setRecords(loaded);
			records.clear();
			records.addAll(recordsDatabase.getRecords());
			scanStatusProperty.set("Loaded: " + loaded.size() + " files from " + dir.getName());

			if (!records.isEmpty()) {
				updateSelectedItem(records.get(0));
			}
		} finally {
			scanningProperty.set(false);
		}
	}

	/**
	 * Get Report Table: отчёт выбранной записи в буфер обмена.
	 */
	public void getReport() {
		ReportBuilder.copyReportToClipboard(selectedRecord.get());
	}

	/**
	 * Settings: применение настроек, сохранение на диск.
	 */
	public void applySettings(AppSettings newSettings) {
		if (newSettings == null) {
			return;
		}

		AppSettings current = context.getSettings();
		current.setPortName(newSettings.getPortName());
		current.setBaudRate(newSettings.getBaudRate());
		current.setDemoMode(newSettings.isDemoMode());
		current.setShuffleValues(newSettings.isShuffleValues());
		current.setMaxDeviation(newSettings.getMaxDeviation());
		current.setConnectionTimeoutMs(newSettings.getConnectionTimeoutMs());
		current.setScanTimeoutMs(newSettings.getScanTimeoutMs());
		current.setLanguage(newSettings.getLanguage());
		current.setDumpSessions(newSettings.isDumpSessions());

		context.persistSettings();

		System.out.println("[MainViewModel] settings applied: port=" + current.getPortName()
				+ ", demoMode=" + current.isDemoMode() + ", shuffle=" + current.isShuffleValues()
				+ ", maxDeviation=" + current.getMaxDeviation() + ", connectionTimeoutMs="
				+ current.getConnectionTimeoutMs() + ", language=" + current.getLanguage());
	}

	/**
	 * Открытие окна настроек (FXMLLoader + controllerFactory для SettingsView).
	 */
	public void openSettingsWindow(Window owner) {
		if (settingsStage != null && settingsStage.isShowing()) {
			settingsStage.close();
			return;
		}

		try {
			FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/settings.fxml"));
			loader.setControllerFactory(clazz -> SettingsView.class.equals(clazz) ? new SettingsView(this) : null);
			Parent root = loader.load();
			SettingsView controller = loader.getController();

			Stage stage = new Stage();
			stage.setScene(new Scene(root));
			stage.setResizable(false);
			stage.getIcons().add(new Image("/images/logo.png"));
			context.getBinder().bindText(stage.titleProperty(), "settings.label");
			// Закрытое окно не должно оставлять привязки на глобальном бандле.
			stage.setOnHidden(event -> {
				context.getBinder().unbindText(stage.titleProperty());
				controller.releaseBindings();
			});
			if (owner != null) {
				stage.initOwner(owner);
				stage.initModality(Modality.WINDOW_MODAL);
			}
			stage.setAlwaysOnTop(true);
			settingsStage = stage;
			stage.show();
		} catch (IOException e) {
			System.out.println("[MainViewModel] openSettingsWindow failed: " + e.getMessage());
			e.printStackTrace();
		}
	}

	// ==================== ВНУТРЕННЕЕ ====================

	/**
	 * Переносит данные выбранной записи во UI-свойства.
	 * Единственный «ридер» состояния — слушателей-пересчётчиков на полях нет.
	 */
	private void updateInterface() {
		TemperatureRecord record = selectedRecord.get();
		if (record == null) {
			return;
		}

		typeProperty.set(context.getLocalization().getString(record.getTcType()));
		timeStampProperty.set(record.getTimeStamp() == null ? "" : record.getTimeStamp().format(dateTimeFormatter));
		timeStepProperty.set(String.valueOf(record.getTimeStep()));
		pointsCountProperty.set(String.valueOf(record.getPointsCount()));

		TemperatureStats stats = record.getStats();
		if (stats == null) {
			return;
		}

		averageMaxProperty.set(String.valueOf(stats.getAverageMax()));
		averageMinProperty.set(String.valueOf(stats.getAverageMin()));
		relativeMaxProperty.set(String.valueOf(stats.getRelativeMax()));
		relativeMinProperty.set(String.valueOf(stats.getRelativeMin()));

		linearOffsetProperty.set(String.valueOf(stats.getLinearOffset()));
		targetTemperatureProperty.set(String.valueOf(stats.getTargetTemperature()));
	

		// График строится по тем же отфильтрованным точкам, из которых
		// считаются границы оси Y (TemperatureStats.getPoints). Сырые
		// record.getPoints() содержат выбросы, уходящие за yAxis bounds:
		// пик такой точки попадает в область вне графика.
		chartData.clear();
		for (double[] pair : DataProcessor.buildChartData(stats.getPoints(), record.getTimeStep())) {
			chartData.add(new XYChart.Data<Number, Number>(pair[0], pair[1]));
		}

		yAxisLowerBoundProperty.set(stats.getYAxisLowerBound());
		yAxisUpperBoundProperty.set(stats.getYAxisUpperBound());
	}

	/**
	 * Проверка ввода (тонкая обёртка над NumericInputPolicy для совместимости).
	 */
	public boolean validateInput(String input) {
		return NumericInputPolicy.isSignedInteger(input);
	}

	// ==================== ДОСТУП К СЕРВИСАМ (для контроллеров) ====================

	public LocalizationBinder binder() {
		return context.getBinder();
	}

	public LocalizationManager getLocalization() {
		return context.getLocalization();
	}

	public AppSettings settings() {
		return context.getSettings();
	}

	// ==================== СВОЙСТВА ====================

	public StringProperty typeProperty() {
		return typeProperty;
	}

	public StringProperty timeStampProperty() {
		return timeStampProperty;
	}

	public StringProperty timeStepProperty() {
		return timeStepProperty;
	}

	public StringProperty pointsCountProperty() {
		return pointsCountProperty;
	}

	public StringProperty averageMaxProperty() {
		return averageMaxProperty;
	}

	public StringProperty averageMinProperty() {
		return averageMinProperty;
	}

	public StringProperty relativeMaxProperty() {
		return relativeMaxProperty;
	}

	public StringProperty relativeMinProperty() {
		return relativeMinProperty;
	}

	public StringProperty linearOffsetProperty() {
		return linearOffsetProperty;
	}

	/** Целевая температура (имя зафиксировано OutputController/биндингами). */
	public StringProperty tempSetProperty() {
		return targetTemperatureProperty;
	}

	public StringProperty manualInputProperty() {
		return manualInputProperty;
	}

	public ReadOnlyObjectProperty<String> scanStatusProperty() {
		return scanStatusProperty.getReadOnlyProperty();
	}

	public DoubleProperty yAxisLowerBoundProperty() {
		return yAxisLowerBoundProperty;
	}

	public DoubleProperty yAxisUpperBoundProperty() {
		return yAxisUpperBoundProperty;
	}

	public ObservableList<XYChart.Data<Number, Number>> getChartData() {
		return chartData;
	}

	public ObservableList<TemperatureRecord> getRecords() {
		return records;
	}

	public ObjectProperty<TemperatureRecord> selectedRecordProperty() {
		return selectedRecord;
	}

	/**
	 * Свойство «идёт скан» — для scanBtn.disableProperty().
	 */
	public ReadOnlyBooleanProperty scanningProperty() {
		return scanningProperty.getReadOnlyProperty();
	}

	/**
	 * Активен ли сейчас скан (для блокировки кнопки Scan).
	 */
	public boolean isScanning() {
		return scanningProperty.get();
	}

}
