package org.itpc_advanced.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Расчётная статистика записи. Чистая модель: НЕ импортирует JavaFX
 * и НЕ импортирует service-слой — только данные и геттеры.
 *
 * Экземпляр неизменяемый: пересчёт создаёт новый объект через
 * DataProcessor.calculate(...) (см. TemperatureRecord.recalculateStats).
 * Так невозможно получить рассинхронизацию min/max/average/relative
 * после смены target или offset.
 *
 * Данные для графика (XYChart.Data) собирает view/ChartMapper из points + timeStep.
 */
public class TemperatureStats {

	private final double targetTemperature;
	private final double linearOffset;

	private final List<Double> filteredPoints;
	private final List<Double> minTemperaturePoints;
	private final List<Double> maxTemperaturePoints;

	private final double averageMin;
	private final double averageMax;
	private final double relativeMin;
	private final double relativeMax;

	private final double yAxisLowerBound;
	private final double yAxisUpperBound;

	/**
	 * Пустая статистика: запись без точек (нулевые результаты, дефолтные границы).
	 */
	public TemperatureStats() {
		this(0.0, 0.0, new ArrayList<Double>(), new ArrayList<Double>(), new ArrayList<Double>(),
				0.0, 0.0, 0.0, 0.0, 0.0, 10.0);
	}

	public TemperatureStats(double targetTemperature, double linearOffset,
			List<Double> filteredPoints,
			List<Double> minTemperaturePoints, List<Double> maxTemperaturePoints,
			double averageMin, double averageMax,
			double relativeMin, double relativeMax,
			double yAxisLowerBound, double yAxisUpperBound) {
		this.targetTemperature = targetTemperature;
		this.linearOffset = linearOffset;
		this.filteredPoints = filteredPoints;
		this.minTemperaturePoints = minTemperaturePoints;
		this.maxTemperaturePoints = maxTemperaturePoints;
		this.averageMin = averageMin;
		this.averageMax = averageMax;
		this.relativeMin = relativeMin;
		this.relativeMax = relativeMax;
		this.yAxisLowerBound = yAxisLowerBound;
		this.yAxisUpperBound = yAxisUpperBound;
	}

	public Double getTargetTemperature() {
		return targetTemperature;
	}

	public Double getLinearOffset() {
		return linearOffset;
	}

	/**
	 * Точки после фильтрации выбросов (X для графика = индекс * timeStep записи).
	 */
	public List<Double> getPoints() {
		return filteredPoints;
	}

	public List<Double> getMinTemperaturePoints() {
		return minTemperaturePoints;
	}

	public List<Double> getMaxTemperaturePoints() {
		return maxTemperaturePoints;
	}

	public Double getAverageMin() {
		return averageMin;
	}

	public Double getAverageMax() {
		return averageMax;
	}

	public Double getRelativeMin() {
		return relativeMin;
	}

	public Double getRelativeMax() {
		return relativeMax;
	}

	public double getYAxisLowerBound() {
		return yAxisLowerBound;
	}

	public double getYAxisUpperBound() {
		return yAxisUpperBound;
	}

	@Override
	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append("Target: ").append(targetTemperature).append("\n");
		sb.append("Linear Offset: ").append(linearOffset).append("\n");
		sb.append("Avg Max: ").append(averageMax).append("\n");
		sb.append("Avg Min: ").append(averageMin).append("\n");
		sb.append("Rel Max: ").append(relativeMax).append("\n");
		sb.append("Rel Min: ").append(relativeMin).append("\n");
		sb.append("Lower Bound: ").append(yAxisLowerBound).append("\n");
		sb.append("Upper Bound: ").append(yAxisUpperBound).append("\n");

		return sb.toString();
	}

}
