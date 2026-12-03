package org.itpc_advanced.view;

import org.itpc_advanced.service.TextFormatterFactory;
import org.itpc_advanced.viewmodel.MainViewModel;

import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Side;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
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

	/** Радиус радиального свечения, доля от размеров области заливки. */
	private static final double GLOW_RADIUS = 0.75;

	/** Радиус маркера пика, пиксели. */
	private static final double PEAK_MARKER_RADIUS = 5.0;

	/** Стиль-класс узла заливки области серии (служебный селектор JavaFX). */
	private static final String AREA_FILL_STYLE_CLASS = "chart-series-area-fill";

	/** Стиль-класс цвета серии по умолчанию: мешает программному fill. */
	private static final String SERIES_DEFAULT_COLOR_CLASS = "default-color0";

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

	/**
	 * Узел заливки области серии. Кэшируется: после снятия styleClass
	 * найти его по селектору уже нельзя (см. resolveAreaFill).
	 */
	private Shape areaFill;

	/** Маркер самой высокой точки графика (оверлей над чартом). */
	private Circle peakMarker;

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

		// Пересчёт центра градиента и маркера после первого layout.
		Platform.runLater(() -> applyAreaGlow());

		// Пересчёт при изменении размеров окна: центр в долях bbox остаётся
		// точным, но маркер (в пикселях) нужно сдвинуть.
		areaChart.layoutBoundsProperty().addListener(
				(obs, oldB, newB) -> scheduleGlow());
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

		// Пересчитываем центр градиента и маркер под новую максимальную точку.
		scheduleGlow();
	}

	/**
	 * Оверлей пика: радиальное свечение области + маркер на максимуме.
	 *
	 * Координаты берутся из осей (getDisplayPosition) и переводятся в
	 * локальную систему узла заливки: RadialGradient с proportional=true
	 * считает фокус в долях bounding box УЗЛА, а не области построения.
	 */
	private void applyAreaGlow() {
		XYChart.Data<Number, Number> peak = findPeakPoint();
		if (peak == null) {
			hidePeakMarker();
			return;
		}

		double chartX = xAxis.getDisplayPosition(peak.getXValue().doubleValue());
		double chartY = yAxis.getDisplayPosition(peak.getYValue().doubleValue());

		Shape fill = resolveAreaFill();
		if (fill != null) {
			Bounds bounds = fill.getBoundsInLocal();
			if (bounds.getWidth() > 0 && bounds.getHeight() > 0) {
				Point2D local = fill.sceneToLocal(areaChart.localToScene(chartX, chartY));
				double focusX = (local.getX() - bounds.getMinX()) / bounds.getWidth();
				double focusY = (local.getY() - bounds.getMinY()) / bounds.getHeight();
				fill.setFill(buildGlow(focusX, focusY));
			}
		}

		updatePeakMarker(chartX, chartY);
	}

	/**
	 * Точка с максимальным значением Y (null если данных нет).
	 */
	private XYChart.Data<Number, Number> findPeakPoint() {
		XYChart.Data<Number, Number> peak = null;
		for (XYChart.Data<Number, Number> d : viewModel.getChartData()) {
			if (d == null || d.getXValue() == null || d.getYValue() == null) {
				continue;
			}
			if (peak == null || d.getYValue().doubleValue() > peak.getYValue().doubleValue()) {
				peak = d;
			}
		}
		return peak;
	}

	/**
	 * Оранжевое свечение: центр непрозрачный, к краям — прозрачность.
	 */
	private static RadialGradient buildGlow(double focusX, double focusY) {
		return new RadialGradient(0, 0, focusX, focusY, GLOW_RADIUS, true, CycleMethod.NO_CYCLE,
				new Stop(0.0, Color.rgb(255, 165, 0, 0.65)),
				new Stop(0.45, Color.rgb(255, 140, 0, 0.22)),
				new Stop(1.0, Color.TRANSPARENT));
	}

	/**
	 * Узел заливки серии. Ищется один раз и запоминается: собственный
	 * styleClass снимается, поэтому повторный поиск по селектору не сработает.
	 *
	 * Класс default-color0 снимается со всех серий сразу, иначе modena.css
	 * перетирает программный fill своими CHART_COLOR_n.
	 */
	private Shape resolveAreaFill() {
		Node seriesNode = series.getNode();
		if (areaFill != null && areaFill.getParent() == seriesNode) {
			return areaFill;
		}

		areaFill = null;
		if (!(seriesNode instanceof Group)) {
			return null;
		}

		for (Node child : ((Group) seriesNode).getChildren()) {
			if (!(child instanceof Shape)) {
				continue;
			}
			Shape shape = (Shape) child;
			boolean isArea = shape.getStyleClass().contains(AREA_FILL_STYLE_CLASS)
					|| shape.getFill() instanceof RadialGradient;
			if (isArea) {
				shape.getStyleClass().removeAll(AREA_FILL_STYLE_CLASS);
				shape.getStyleClass().removeAll(SERIES_DEFAULT_COLOR_CLASS);
				areaFill = shape;
				break;
			}
		}
		return areaFill;
	}

	/**
	 * Маркер пика кладётся в родителя чарта (добавляется последним -> рисуется
	 * поверх линии). Координаты передаются из системы AreaChart.
	 */
	private void updatePeakMarker(double chartX, double chartY) {
		Pane host = areaChart.getParent() instanceof Pane ? (Pane) areaChart.getParent() : null;
		if (host == null) {
			return;
		}

		if (peakMarker == null) {
			peakMarker = new Circle(PEAK_MARKER_RADIUS);
			peakMarker.setFill(Color.web("#FFA500"));
			peakMarker.setStroke(Color.web("#FFE0B2"));
			peakMarker.setStrokeWidth(1.5);
			peakMarker.setMouseTransparent(true);
			host.getChildren().add(peakMarker);
		}

		Point2D local = host.sceneToLocal(areaChart.localToScene(chartX, chartY));
		peakMarker.setTranslateX(local.getX());
		peakMarker.setTranslateY(local.getY());
		peakMarker.setVisible(true);
	}

	private void hidePeakMarker() {
		if (peakMarker != null) {
			peakMarker.setVisible(false);
		}
	}

	/**
	 * Пересчёт оверлея на следующей итерации FX-потока (после layout).
	 */
	private void scheduleGlow() {
		Platform.runLater(() -> applyAreaGlow());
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
