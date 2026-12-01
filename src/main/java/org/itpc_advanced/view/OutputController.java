package org.itpc_advanced.view;

import org.itpc_advanced.service.TextFormatterFactory;
import org.itpc_advanced.viewmodel.MainViewModel;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Side;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.text.Text;

/**
 * Контроллер правой панели (output.fxml). Состав полей/обработчиков
 * задан разметкой и неизменен.
 */
public class OutputController {

	@FXML
	private Text tempText;

	@FXML
	private Text averageMaxText;

	@FXML
	private Text averageMinText;

	@FXML
	private Text relativeMaxText;

	@FXML
	private Text relativeMinText;

	@FXML
	private TextField averageMaxField;

	@FXML
	private TextField averageMinField;

	@FXML
	private TextField relativeMaxField;

	@FXML
	private TextField relativeMinField;

	@FXML
	private Button copyResultBtn;

	@FXML
	private AreaChart<Number, Number> areaChart;

	@FXML
	private NumberAxis xAxis;

	@FXML
	private NumberAxis yAxis;

	@FXML
	private Text linearOffsetText;

	@FXML
	private Text tempSetText;

	@FXML
	private TextField tempSetField;

	@FXML
	private TextField linearOffsetField;

	private MainViewModel viewModel;

	private XYChart.Series<Number, Number> series;

	public OutputController(MainViewModel viewModel) {
		this.viewModel = viewModel;
	}

	@FXML
	void initialize() {
		setupChart();
		bindResultFields();
		installCommitHandlers();
		bindLocalizedLabels();

		// Смена записи (выбор из таблицы / Calculate): заполняем
		// редактируемые поля текущими target/offset. Обратного потока
		// нет: поля пишут в ViewModel только действием commit.
		viewModel.selectedRecordProperty().addListener((obs, oldRecord, newRecord) -> syncEditableFields());
	}

	/**
	 * Кнопка Get Report Table: отчёт в буфер обмена.
	 */
	@FXML
	void onCopyResultsBtnAction(ActionEvent event) {
		viewModel.getReport();
	}

	/**
	 * Серия + оси + биндинг границ Y к свойствам viewModel.
	 */
	private void setupChart() {
		series = new XYChart.Series<Number, Number>();
		series.setData(viewModel.getChartData());
		areaChart.getData().add(series);

		areaChart.setCreateSymbols(false);
		areaChart.setLegendVisible(false);
		areaChart.setAnimated(false);
		areaChart.setLegendSide(Side.LEFT);

		xAxis.setUpperBound(15);
		xAxis.setMinorTickCount(2);

		yAxis.setAutoRanging(false);
		yAxis.setTickUnit(1);
		yAxis.setMinorTickCount(0);
		yAxis.lowerBoundProperty().bind(viewModel.yAxisLowerBoundProperty());
		yAxis.upperBoundProperty().bind(viewModel.yAxisUpperBoundProperty());
	}

	/**
	 * Привязка read-only результатов.
	 */
	private void bindResultFields() {
		averageMaxField.textProperty().bind(viewModel.averageMaxProperty());
		averageMinField.textProperty().bind(viewModel.averageMinProperty());
		relativeMaxField.textProperty().bind(viewModel.relativeMaxProperty());
		relativeMinField.textProperty().bind(viewModel.relativeMinProperty());
	}

	/**
	 * Пересчёт по Enter/фокусу-аут вместо слушателя значения.
	 */
	private void installCommitHandlers() {
		tempSetField.setTextFormatter(TextFormatterFactory.onlySignedNumbers(6));
		linearOffsetField.setTextFormatter(TextFormatterFactory.onlySignedNumbers(6));

		tempSetField.setOnAction(event -> viewModel.applyTarget(tempSetField.getText()));
		tempSetField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
			if (!isFocused) {
				viewModel.applyTarget(tempSetField.getText());
			}
		});

		linearOffsetField.setOnAction(event -> viewModel.applyLinearOffset(linearOffsetField.getText()));
		linearOffsetField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
			if (!isFocused) {
				viewModel.applyLinearOffset(linearOffsetField.getText());
			}
		});
	}

	/**
	 * Заполнение полей Target/Linear offset при смене выбранной записи:
	 * на время установки снимаем commit-слушатели, чтобы программное
	 * setText не запускало пересчёт.
	 */
	private void syncEditableFields() {
		tempSetField.setOnAction(null);
		linearOffsetField.setOnAction(null);

		tempSetField.setText(viewModel.tempSetProperty().get());
		linearOffsetField.setText(viewModel.linearOffsetProperty().get());

		tempSetField.setOnAction(event -> viewModel.applyTarget(tempSetField.getText()));
		linearOffsetField.setOnAction(event -> viewModel.applyLinearOffset(linearOffsetField.getText()));
	}

	/**
	 * Локализация подписей, осей и заголовка графика.
	 */
	private void bindLocalizedLabels() {
		viewModel.binder().bindText(tempSetText.textProperty(), "field.set.target");
		viewModel.binder().bindText(linearOffsetText.textProperty(), "field.linear.offset");
		viewModel.binder().bindText(averageMaxText.textProperty(), "field.average.max");
		viewModel.binder().bindText(averageMinText.textProperty(), "field.average.min");
		viewModel.binder().bindText(relativeMaxText.textProperty(), "field.relative.max");
		viewModel.binder().bindText(relativeMinText.textProperty(), "field.relative.min");
		viewModel.binder().bindText(copyResultBtn.textProperty(), "button.get.report");
		viewModel.binder().bindText(xAxis.labelProperty(), "chart.x.axis");
		viewModel.binder().bindText(yAxis.labelProperty(), "chart.y.axis");
		viewModel.binder().bindText(areaChart.titleProperty(), "chart.label");
	}

}
