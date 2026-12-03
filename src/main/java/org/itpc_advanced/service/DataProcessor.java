package org.itpc_advanced.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.itpc_advanced.model.TemperatureStats;

/**
 * Математика расчётов: чистые функции без состояния.
 * НЕ импортирует JavaFX — возвращает сырые данные,
 * построение XYChart.Data — на view-слое.
 */
public final class DataProcessor {

	/** Минимум точек, при котором статистика min/max считается осмысленной. */
	private static final int MIN_POINTS_FOR_STATS = 20;

	/** Размер крайних групп (N наименьших / N наибольших). */
	private static final int GROUP_SIZE = 10;

	/** Отклонение от медианы, за которым точка считается выбросом (по умолчанию). */
	public static final double DEFAULT_MAX_DEVIATION = 50;

	/** Шаг сетки границ оси Y. */
	private static final int BOUND_MULTIPLIER = 5;

	/** Резерв по краям оси Y (в градусах). */
	private static final double BOUND_MARGIN = 1;

	private DataProcessor() {
	}

	/**
	 * Удаляет выбросы: значения, отклоняющиеся от медианы > maxDeviation.
	 */
	public static List<Double> removeParasiticValues(List<Double> values, double maxDeviation) {
		if (values == null || values.isEmpty()) {
			return new ArrayList<Double>();
		}

		List<Double> sorted = new ArrayList<Double>(values);
		Collections.sort(sorted);
		double median = sorted.get(sorted.size() / 2);

		List<Double> result = new ArrayList<Double>(values.size());
		for (double value : values) {
			if (Math.abs(median - value) <= maxDeviation) {
				result.add(value);
			}
		}

		return result;
	}

	/**
	 * Целевая температура — усреднённое значение моды (округление до 0.1).
	 */
	public static double findTargetValue(List<Double> values) {
		if (values == null || values.isEmpty()) {
			return 0.0;
		}

		double sum = 0;
		for (double value : values) {
			sum += roundToTenth(value);
		}
		
		return Math.round(roundToTenth(sum / values.size()) / 10) * 10;	
	}

	/**
	 * Среднее с округлением вверх до 0.1.
	 */
	public static double findAverage(List<Double> values) {
		if (values == null || values.isEmpty()) {
			return 0.0;
		}

		double sum = 0.0;
		for (double value : values) {
			sum += value;
		}

		return Math.ceil((sum / values.size()) * 10) / 10;
	}

	/**
	 * Относительное отклонение: average - target (с округлением до 0.1).
	 */
	public static double findRelative(double target, double average) {
		return roundToTenth(average - target);
	}

	/**
	 * N наименьших из отсортированного по возрастанию списка.
	 */
	public static List<Double> findMinValues(List<Double> sortedValues, int count) {
		if (sortedValues == null || sortedValues.isEmpty()) {
			return new ArrayList<Double>();
		}

		int size = Math.min(count, sortedValues.size());
		return new ArrayList<Double>(sortedValues.subList(0, size));
	}

	/**
	 * N наибольших из отсортированного по возрастанию списка
	 * (в порядке убывания, как в исходном отчёте).
	 */
	public static List<Double> findMaxValues(List<Double> sortedValues, int count) {
		if (sortedValues == null || sortedValues.isEmpty()) {
			return new ArrayList<Double>();
		}

		int size = Math.min(count, sortedValues.size());
		List<Double> max = new ArrayList<Double>(sortedValues.subList(sortedValues.size() - size, sortedValues.size()));
		Collections.reverse(max);
		return max;
	}

	/**
	 * Границы оси Y: {minBound, maxBound}.
	 */
	public static double[] findChartBounds(List<Double> sortedValues) {
		if (sortedValues == null || sortedValues.size() < 5) {
			return new double[] {0, 10};
		}

		double lowerBound = sortedValues.get(0);
		double upperBound = sortedValues.get(sortedValues.size() - 1);

		lowerBound = Math.floor(Math.floor(lowerBound) / BOUND_MULTIPLIER) * BOUND_MULTIPLIER;
		upperBound = Math.ceil(Math.ceil(upperBound) / BOUND_MULTIPLIER) * BOUND_MULTIPLIER;

		if (lowerBound == upperBound) {
			lowerBound -= BOUND_MULTIPLIER;
			upperBound += BOUND_MULTIPLIER;
		}

		while (upperBound - BOUND_MARGIN < sortedValues.get(sortedValues.size() - 1)) {
			upperBound += 1;
		}

		while (lowerBound + BOUND_MARGIN > sortedValues.get(0)) {
			lowerBound -= 1;
		}

		return new double[] {lowerBound, upperBound};
	}

	/**
	 * Точки графика: X = время (мин), Y = температура.
	 */
	public static List<double[]> buildChartData(List<Double> points, double timeStep) {
		List<double[]> chartData = new ArrayList<double[]>();
		if (points == null) {
			return chartData;
		}

		double time = 0.0;
		for (double value : points) {
			chartData.add(new double[] {time, value});
			time += timeStep / 60;
		}

		return chartData;
	}

	/**
	 * Точки со смещением.
	 */
	public static List<Double> applyLinearOffset(List<Double> values, double linearOffset) {
		List<Double> result = new ArrayList<Double>(values == null ? 0 : values.size());
		if (values == null) {
			return result;
		}

		for (double value : values) {
			result.add(value + linearOffset);
		}

		return result;
	}

	/**
	 * Полный расчёт статистики по точкам (дефолтное отклонение выбросов).
	 */
	public static TemperatureStats calculate(List<Double> points, double timeStep) {
		double targetValue = DataProcessor.findTargetValue(points);
		return calculate(points, timeStep, targetValue, 0.0, DEFAULT_MAX_DEVIATION);
	}

	/**
	 * Единая точка расчёта: фильтр выбросов -> сортировка -> крайние группы
	 * -> средние -> относительные -> границы оси Y.
	 *
	 * target/offset приходят из записи: смещение применяется к исходным
	 * отфильтрованным точкам (не кумулятивно), поэтому повторный вызов
	 * с тем же offset даёт тот же результат.
	 */
	public static TemperatureStats calculate(List<Double> points, double timeStep,
			double target, double offset, double maxDeviation) {
		List<Double> filtered = removeParasiticValues(points, maxDeviation);
		List<Double> sorted = new ArrayList<Double>(filtered);
		Collections.sort(sorted);

		double[] bounds = findChartBounds(sorted);

		if (filtered.size() < MIN_POINTS_FOR_STATS) {
			return new TemperatureStats(target, offset, filtered,
					new ArrayList<Double>(), new ArrayList<Double>(),
					0.0, 0.0, 0.0, 0.0,
					bounds[0], bounds[1]);
		}

		List<Double> minPoints = applyLinearOffset(findMinValues(sorted, GROUP_SIZE), offset);
		List<Double> maxPoints = applyLinearOffset(findMaxValues(sorted, GROUP_SIZE), offset);
		double averageMin = findAverage(minPoints);
		double averageMax = findAverage(maxPoints);

		return new TemperatureStats(target, offset, filtered, minPoints, maxPoints,
				averageMin, averageMax,
				findRelative(target, averageMin), findRelative(target, averageMax),
				bounds[0], bounds[1]);
	}

	/**
	 * Округление до 0.1 (один раз вместо двойного Math.round в старом коде).
	 */
	private static double roundToTenth(double value) {
		return Math.round(value * 10) / 10.0;	
	}

}
