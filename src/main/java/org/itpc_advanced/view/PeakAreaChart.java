package org.itpc_advanced.view;

import javafx.beans.NamedArg;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.ObservableList;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.Axis;
import javafx.scene.chart.XYChart;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Shape;

/**
 * AreaChart с оверлеем пика: радиальное свечение заливки и маркер на самой
 * высокой точке линии.
 *
 * Почему подкласс, а не оверлей из контроллера: JavaFX вызывает
 * layoutPlotChildren() из layoutChartChildren() сразу после layout() обеих осей
 * и после того, как super построил пути серии. Только здесь
 * Axis.getDisplayPosition() гарантированно отдаёт ровно те координаты, из
 * которых собрана линия. Пересчёт «по таймеру/слушателю layout» такой гарантии
 * не даёт: оси ещё пересобираются, и маркер улетает в случайные места.
 *
 * Система координат getDisplayPosition() - это plotContent, она же
 * getPlotChildren(). Маркер кладётся туда же, поэтому:
 * - translateX/Y приравниваются координате пика без всяких преобразований;
 * - клип plotAreaClip сам отсекает маркер при выходе за область построения.
 */
public class PeakAreaChart extends AreaChart<Number, Number> {

	/** Радиус радиального свечения, доля от размеров bounding box заливки. */
	private static final double GLOW_RADIUS = 0.75;

	/** Радиус маркера пика, пиксели. */
	private static final double PEAK_MARKER_RADIUS = 5.0;

	/**
	 * Индекс пути заливки в группе серии: AreaChart.seriesAdded строит
	 * {@code new Group(fillPath, seriesLine)}, поиск по styleClass ненадёжен -
	 * AreaChart.seriesChanged пересобирает селекторы через setAll при каждом
	 * изменении данных и возвращает снятый класс обратно.
	 */
	private static final int FILL_PATH_INDEX = 0;

	/** Служебный селектор JavaFX, перетирающий программный fill. */
	private static final String AREA_FILL_STYLE_CLASS = "chart-series-area-fill";

	/** Цвет серии из modena.css (-fx-fill: CHART_COLOR_n). */
	private static final String SERIES_DEFAULT_COLOR_CLASS = "default-color0";

	/** Маркер самой высокой точки; всегда в дереве, видимость по наличию данных. */
	private final Circle peakMarker = new Circle(PEAK_MARKER_RADIUS);

	private final ReadOnlyObjectWrapper<Node> peakMarkerProperty =
			new ReadOnlyObjectWrapper<Node>(this, "peakMarker", peakMarker);

	public PeakAreaChart(@NamedArg("xAxis") Axis<Number> xAxis, @NamedArg("yAxis") Axis<Number> yAxis) {
		super(xAxis, yAxis);
		initPeakMarker();
	}

	public PeakAreaChart(@NamedArg("xAxis") Axis<Number> xAxis, @NamedArg("yAxis") Axis<Number> yAxis,
			@NamedArg("data") ObservableList<XYChart.Data<Number, Number>> data) {
		super(xAxis, yAxis, data);
		initPeakMarker();
	}

	private void initPeakMarker() {
		peakMarker.setFill(Color.web("#FFA500"));
		peakMarker.setStroke(Color.web("#FFE0B2"));
		peakMarker.setStrokeWidth(1.5);
		peakMarker.setMouseTransparent(true);
		peakMarker.setVisible(false);
	}

	/**
	 * Маркер пика (для согласованной с серией fade-анимации из контроллера).
	 */
	public final ReadOnlyObjectProperty<Node> peakMarkerProperty() {
		return peakMarkerProperty.getReadOnlyProperty();
	}

	@Override
	protected void layoutPlotChildren() {
		super.layoutPlotChildren();
		layoutPeakOverlay();
	}

	/**
	 * Раскладка оверлея по актуальным позициям осей.
	 */
	private void layoutPeakOverlay() {
		XYChart.Data<Number, Number> peak = findPeakPoint();
		if (peak == null) {
			peakMarker.setVisible(false);
			return;
		}

		double x = getXAxis().getDisplayPosition(peak.getXValue());
		double y = getYAxis().getDisplayPosition(peak.getYValue());
		if (Double.isNaN(x) || Double.isNaN(y)) {
			peakMarker.setVisible(false);
			return;
		}

		applyGlow(x, y);

		if (!getPlotChildren().contains(peakMarker)) {
			getPlotChildren().add(peakMarker);
		}

		peakMarker.setTranslateX(x);
		peakMarker.setTranslateY(y);
		peakMarker.setVisible(true);
	}

	/**
	 * Центр градиента - в той же точке пика. RadialGradient с proportional=true
	 * считает фокус в долях bounding box узла, поэтому точку пика нужно
	 * перевести из системы plotContent в локальную систему пути заливки.
	 */
	private void applyGlow(double x, double y) {
		Shape fill = resolveFillPath();
		if (fill == null) {
			return;
		}

		Bounds bounds = fill.getBoundsInLocal();
		if (bounds.getWidth() <= 0 || bounds.getHeight() <= 0) {
			return;
		}

		Node seriesNode = fill.getParent();
		if (seriesNode == null) {
			return;
		}

		Point2D inSeries = seriesNode.parentToLocal(x, y);
		Point2D inFill = fill.parentToLocal(inSeries);
		if (inFill == null) {
			return;
		}

		double focusX = (inFill.getX() - bounds.getMinX()) / bounds.getWidth();
		double focusY = (inFill.getY() - bounds.getMinY()) / bounds.getHeight();
		fill.setFill(new RadialGradient(0, 0, focusX, focusY, GLOW_RADIUS, true, CycleMethod.NO_CYCLE,
				new Stop(0.0, Color.rgb(255, 165, 0, 0.65)),
				new Stop(0.45, Color.rgb(255, 140, 0, 0.22)),
				new Stop(1.0, Color.TRANSPARENT)));
	}

	/**
	 * Путь заливки первой серии - структурно, без lookup по styleClass.
	 *
	 * Служебные селекторы снимаются здесь, а не один раз при поиске:
	 * AreaChart.seriesChanged пересобирает их через setAll на каждом
	 * изменении данных. Пока селекторы на месте, modena.css перетирает
	 * программный fill своим -fx-fill; без них CSS узел не трогает и
	 * RadialGradient переживает любую перерисовку.
	 */
	private Shape resolveFillPath() {
		if (getData().isEmpty()) {
			return null;
		}

		Node seriesNode = getData().get(0).getNode();
		if (!(seriesNode instanceof Group)) {
			return null;
		}

		ObservableList<Node> children = ((Group) seriesNode).getChildren();
		if (children.size() <= FILL_PATH_INDEX) {
			return null;
		}

		Node candidate = children.get(FILL_PATH_INDEX);
		if (!(candidate instanceof Shape)) {
			return null;
		}

		candidate.getStyleClass().removeAll(AREA_FILL_STYLE_CLASS, SERIES_DEFAULT_COLOR_CLASS);
		return (Shape) candidate;
	}

	/**
	 * Точка с максимальным Y по всем сериям (null если данных нет).
	 */
	private XYChart.Data<Number, Number> findPeakPoint() {
		XYChart.Data<Number, Number> peak = null;
		for (XYChart.Series<Number, Number> s : getData()) {
			if (s == null || s.getData() == null) {
				continue;
			}

			for (XYChart.Data<Number, Number> d : s.getData()) {
				if (d == null || d.getXValue() == null || d.getYValue() == null) {
					continue;
				}

				if (peak == null || d.getYValue().doubleValue() > peak.getYValue().doubleValue()) {
					peak = d;
				}
			}
		}

		return peak;
	}

}
