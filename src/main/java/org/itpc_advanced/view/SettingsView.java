package org.itpc_advanced.view;

import java.util.ArrayList;
import java.util.List;

import org.itpc_advanced.model.AppSettings;
import org.itpc_advanced.model.Ports;
import org.itpc_advanced.service.NumericInputPolicy;
import org.itpc_advanced.service.TextFormatterFactory;
import org.itpc_advanced.viewmodel.MainViewModel;

import javafx.beans.property.StringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Контроллер окна настроек (settings.fxml). Имя класса зафиксировано
 * в fx:controller разметки. В разметке нет onAction — обработчики
 * навешиваются в initialize() через setOnAction, разметка не меняется.
 */
public class SettingsView {

	/** Предельная длина числовых полей (совпадает с NumericInputPolicy). */
	private static final int MAX_FIELD_LENGTH = 6;

	@FXML
	private Text portText;

	@FXML
	private Text shuffleValuesText;

	@FXML
	private Text maxDeviationText;

	@FXML
	private Text connTimeoutText;

	@FXML
	private Text demoModeText;

	@FXML
	private Text languageText;

	@FXML
	private MenuButton selectPortMenuBtn;

	@FXML
	private CheckBox shuffleValuesCheckBox;

	@FXML
	private TextField maxDeviationTextField;

	@FXML
	private TextField connTimeoutTextField;

	@FXML
	private CheckBox demoModeCheckBox;

	@FXML
	private Button languageBtn;

	@FXML
	private Button closeBtn;

	private MainViewModel viewModel;

	/**
	 * Список привязанных свойств: для корректного разрыва при закрытии окна.
	 */
	private final List<StringProperty> boundTexts = new ArrayList<StringProperty>();

	public SettingsView(MainViewModel viewModel) {
		this.viewModel = viewModel;
	}

	@FXML
	void initialize() {
		AppSettings settings = viewModel.settings();

		maxDeviationTextField.setTextFormatter(TextFormatterFactory.onlySignedNumbers(MAX_FIELD_LENGTH));
		connTimeoutTextField.setTextFormatter(TextFormatterFactory.onlyDigits(MAX_FIELD_LENGTH));

		setupPorts(settings.getPortName());
		shuffleValuesCheckBox.setSelected(settings.isShuffleValues());
		demoModeCheckBox.setSelected(settings.isDemoMode());
		maxDeviationTextField.setText(String.valueOf(settings.getMaxDeviation()));
		connTimeoutTextField.setText(String.valueOf(settings.getConnectionTimeoutMs()));

		bindLocalizedTexts();

		closeBtn.setOnAction(event -> onSaveAction());
		languageBtn.setOnAction(event -> onLanguageAction());
	}

	/**
	 * Список COM-портов: сохранённый порт ставится первым, даже если
	 * система его сейчас не видит (устройство выключено).
	 */
	private void setupPorts(String currentPort) {
		List<String> ports = Ports.availablePorts();
		System.out.println("[SettingsView] available ports: " + ports);

		boolean hasCurrent = currentPort != null && !currentPort.trim().isEmpty();
		if (hasCurrent && !ports.contains(currentPort)) {
			ports.add(0, currentPort);
		}

		for (String port : ports) {
			MenuItem item = new MenuItem(port);
			item.setOnAction(event -> selectPortMenuBtn.setText(port));
			selectPortMenuBtn.getItems().add(item);
		}

		selectPortMenuBtn.setText(hasCurrent ? currentPort : Ports.defaultPort());
	}

	/**
	 * Локализация подписей: при смене языка привязки пересчитываются сами.
	 */
	private void bindLocalizedTexts() {
		bindText(portText.textProperty(), "settings.port");
		bindText(shuffleValuesText.textProperty(), "settings.shuffle.values");
		bindText(maxDeviationText.textProperty(), "settings.max.deviation");
		bindText(connTimeoutText.textProperty(), "settings.connection.timeout");
		bindText(demoModeText.textProperty(), "settings.demo.mode");
		bindText(languageText.textProperty(), "settings.language");
		bindText(closeBtn.textProperty(), "settings.button.save");
		bindText(languageBtn.textProperty(), "settings.button.set.lang");
	}

	private void bindText(StringProperty text, String key) {
		boundTexts.add(text);
		viewModel.binder().bindText(text, key);
	}

	/**
	 * Разрывает текстовые привязки окна: их жизнь равна жизни окна,
	 * иначе закрытое окно остаётся слушателем глобального бандла.
	 * Вызывается из MainViewModel при скрытии окна настроек.
	 */
	public void releaseBindings() {
		for (StringProperty text : boundTexts) {
			viewModel.binder().unbindText(text);
		}
		boundTexts.clear();
	}

	/**
	 * Применить и сохранить настройки (viewModel.applySettings()).
	 */
	private void onSaveAction() {
		if (!validateInputs()) {
			System.out.println("[SettingsView] settings are not saved: maxDeviation='"
					+ maxDeviationTextField.getText() + "', connectionTimeoutMs='"
					+ connTimeoutTextField.getText() + "'");
			return;
		}

		viewModel.applySettings(collectSettings());
		onCloseAction();
	}

	/**
	 * Смена языка (viewModel.getLocalization().toggleLanguage()).
	 */
	private void onLanguageAction() {
		viewModel.getLocalization().toggleLanguage();
	}

	/**
	 * Закрыть окно настроек.
	 */
	private void onCloseAction() {
		Window window = closeBtn.getScene() == null ? null : closeBtn.getScene().getWindow();
		if (window instanceof Stage) {
			((Stage) window).close();
		}
	}

	/**
	 * Настройки с формы. Полей baudRate/scanTimeout в окне нет —
	 * они берутся из текущих, чтобы не сбросить их на дефолты.
	 */
	private AppSettings collectSettings() {
		AppSettings current = viewModel.settings();
		AppSettings updated = new AppSettings();

		updated.setPortName(selectPortMenuBtn.getText());
		updated.setBaudRate(current.getBaudRate());
		updated.setScanTimeoutMs(current.getScanTimeoutMs());
		updated.setLanguage(current.getLanguage());
		updated.setDemoMode(demoModeCheckBox.isSelected());
		updated.setShuffleValues(shuffleValuesCheckBox.isSelected());
		updated.setMaxDeviation(NumericInputPolicy.parseOrDefault(maxDeviationTextField.getText(), current.getMaxDeviation()));
		updated.setConnectionTimeoutMs((int) NumericInputPolicy.parseOrDefault(connTimeoutTextField.getText(),
				current.getConnectionTimeoutMs()));

		return updated;
	}

	/**
	 * Валидация числовых полей через NumericInputPolicy.
	 * Пустое поле допустимо: остаётся текущее значение (см. parseOrDefault).
	 */
	private boolean validateInputs() {
		String maxDeviation = maxDeviationTextField.getText();
		String connectionTimeout = connTimeoutTextField.getText();

		boolean deviationOk = isBlank(maxDeviation) || NumericInputPolicy.isDecimal(maxDeviation);
		boolean timeoutOk = isBlank(connectionTimeout) || NumericInputPolicy.isSignedInteger(connectionTimeout);
		return deviationOk && timeoutOk;
	}

	private static boolean isBlank(String value) {
		return value == null || value.trim().isEmpty();
	}

}
