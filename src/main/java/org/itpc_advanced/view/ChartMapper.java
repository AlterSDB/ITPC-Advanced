package org.itpc_advanced.view;

import java.util.ArrayList;
import java.util.List;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.chart.XYChart;

/**
 * Мост между чистой моделью и JavaFX-графиком:
 * из сырых точек строит XYChart.Data. Только здесь слой view знает
 * про типы чартов, модель — нет.
 */
public final class ChartMapper {

	private ChartMapper() {
	}

	/**
	 * Список пар {x, y} (см. DataProcessor.buildChartData) -> точки графика.
	 */
	public static List<XYChart.Data<Number, Number>> toChartPoints(List<double[]> rawPoints) {
		List<XYChart.Data<Number, Number>> points = new ArrayList<XYChart.Data<Number, Number>>();
		if (rawPoints == null) {
			return points;
		}

		for (double[] pair : rawPoints) {
			points.add(new XYChart.Data<Number, Number>(pair[0], pair[1]));
		}

		return points;
	}

	/**
	 * Точки + шаг -> готовая серия AreaChart.
	 */
	public static XYChart.Series<Number, Number> toSeries(List<double[]> rawPoints) {
		XYChart.Series<Number, Number> series = new XYChart.Series<Number, Number>();
		series.setData(FXCollections.observableArrayList(toChartPoints(rawPoints)));
		return series;
	}

	/**
	 * Точки + шаг -> ObservableList для привязки к существующей серии
	 * (серия создаётся один раз, данные обновляются clear+addAll).
	 */
	public static ObservableList<XYChart.Data<Number, Number>> toObservablePoints(List<double[]> rawPoints) {
		return FXCollections.observableArrayList(toChartPoints(rawPoints));
	}

}
