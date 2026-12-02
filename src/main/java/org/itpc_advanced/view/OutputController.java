package org.itpc_advanced.view;

import org.itpc_advanced.service.TextFormatterFactory;
import org.itpc_advanced.viewmodel.MainViewModel;

import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Shape;
import javafx.scene.text.Text;
import javafx.util.Duration;

/**
 * Контроллер правой панели (output.fxml). Состав полей/обработчиков
 * задан разметкой и неизменен.
 */
public class OutputController {

	/** Длительность проявления графика, мс (как в легаси VisualFX.fadeTransition). */
	private static final int FADE_DURATION_MS = 450;

	/** Задержка перед анимацией, мс (как в легаси VisualFX.fadeTransition). */
	private static final int FADE_DELAY_MS = 200;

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

	/** Текущая анимация: для остановки при быстром переключении записей. */
	private FadeTransition chartAnimation;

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
		viewModel.selectedRecordProperty().addListener((obs, oldRecord, newRecord) -> {
			syncEditableFields();
			if (newRecord == null) {
				return;
			}
			// Слушатель зарегистрирован после слушателя MainViewModel,
			// поэтому точки графика к этому моменту уже пересчитаны.
			animateChartUpdate();
		});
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

		// Градиент области применяется после первого layout (node ещё не создан до него).
		Platform.runLater(() -> applyAreaGlow());
	}

	/**
	 * Проявление обновлённого графика (аналог анимации из легаси VisualFX):
	 * серия гаснет и плавно возвращается к полной видимости.
	 * Без анимации перелистывание записей в таблице выглядит как резкий скачок.
	 */
	private void animateChartUpdate() {
		Node chartNode = series.getNode();
		if (chartNode == null) {
			// Серия ещё не отрисована (первое обновление до layout) — анимировать нечего.
			return;
		}

		if (chartAnimation != null) {
			chartAnimation.stop();
		}

		chartNode.setOpacity(0.0);
		chartAnimation = new FadeTransition(Duration.millis(FADE_DURATION_MS), chartNode);
		chartAnimation.setFromValue(0.0);
		chartAnimation.setToValue(1.0);
		chartAnimation.setDelay(Duration.millis(FADE_DELAY_MS));
		// Фиксируем финальное значение: иначе при обрыве анимации график останется полупрозрачным.
		chartAnimation.setOnFinished(event -> chartNode.setOpacity(1.0));
		chartAnimation.play();

		// Пересчитываем центр градиента под новую максимальную точку.
		Platform.runLater(() -> applyAreaGlow());
	}

	/**
	 * Радиальный градиент области под линией: оранжевое свечение
	 * с центром в точке максимального значения, затухающее к краям.
	 *
	 * Стиль из CSS (.chart-series-area-fill) удаляется со styleClass,
	 * чтобы CSS-движок не переопределил программный fill на следующий layout.
	 */
	private void applyAreaGlow() {
		ObservableList<XYChart.Data<Number, Number>> data = viewModel.getChartData();
		if (data.isEmpty()) {
			return;
		}

		double maxY = -Double.MAX_VALUE;
		double atX = 0;
		for (XYChart.Data<Number, Number> d : data) {
			double y = d.getYValue().doubleValue();
			if (y > maxY) {
				maxY = y;
				atX = d.getXValue().doubleValue();
			}
		}

		double rangeX = xAxis.getUpperBound() - xAxis.getLowerBound();
		double rangeY = yAxis.getUpperBound() - yAxis.getLowerBound();
		if (rangeX == 0 || rangeY == 0) {
			return;
		}

		double relX = (atX - xAxis.getLowerBound()) / rangeX;
		double relY = (yAxis.getUpperBound() - maxY) / rangeY;

		RadialGradient glow = new RadialGradient(
				0, 0,
				relX, relY,
				0.6, true,
				CycleMethod.NO_CYCLE,
				new Stop(0, Color.rgb(255, 165, 0, 0.55)),
				new Stop(0.4, Color.rgb(255, 140, 0, 0.2)),
				new Stop(1.0, Color.TRANSPARENT));

		for (Node node : areaChart.lookupAll(".chart-series-area-fill")) {
			if (node instanceof Shape) {
				Shape fill = (Shape) node;
				// Убираем styleClass, чтобы CSS-правило не перетирало наш fill.
				fill.getStyleClass().remove("chart-series-area-fill");
				fill.getStyleClass().remove("default-color0");
				fill.setFill(glow);
			}
		}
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
