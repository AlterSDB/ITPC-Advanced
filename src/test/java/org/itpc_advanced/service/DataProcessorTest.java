package org.itpc_advanced.service;

import static org.junit.Assert.*;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.itpc_advanced.model.TemperatureStats;
import org.junit.Test;
import org.junit.jupiter.api.DisplayName;

public class DataProcessorTest {

	private static final double EPS = 1e-9;

	private static List<Double> of(double... values) {
		List<Double> list = new ArrayList<Double>(values.length);
		for (double value : values) {
			list.add(value);
		}
		return list;
	}

	/** Список из count подряд идущих значений base, base+1, ... */
	private static List<Double> sequence(int count, double base) {
		List<Double> list = new ArrayList<Double>(count);
		for (int i = 0; i < count; i++) {
			list.add(base + i);
		}
		return list;
	}

	

		@Test
		@DisplayName("удаляет значения дальше maxDeviation от медианы")
		public void removesOutliersBeyondMedian() {
			List<Double> result = DataProcessor.removeParasiticValues(of(10, 11, 12, 13, 100), 50);

			assertEquals(of(10, 11, 12, 13), result);
		}

		@Test
		@DisplayName("ничего не удаляет, если все значения в допуске")
		public void keepsValuesWithinTolerance() {
			List<Double> values = of(20, 21, 22, 23);

			assertEquals(values, DataProcessor.removeParasiticValues(values, 50));
		}

		@Test
		@DisplayName("пустой и null-вход дают пустой список")
		public void handlesEmptyAndNull() {
			assertTrue(DataProcessor.removeParasiticValues(new ArrayList<Double>(), 50).isEmpty());
			assertTrue(DataProcessor.removeParasiticValues(null, 50).isEmpty());
		}

		@Test
		@DisplayName("не мутирует входной список")
		public void doesNotMutateInput() {
			List<Double> values = of(10, 11, 100);

			DataProcessor.removeParasiticValues(values, 50);

			assertEquals(of(10, 11, 100), values);
		}


		@Test
		@DisplayName("среднее арифметическое, округлённое до 0.1")
		public void averagesAndRounds() {
			assertEquals(15.0, DataProcessor.findTargetValue(of(10, 20)), EPS);
			// (12.0 + 12.5) / 2 = 12.25 -> округление до 0.1 = 12.3
			assertEquals(12.3, DataProcessor.findTargetValue(of(12.0, 12.5)), EPS);
		}


		@Test
		@DisplayName("округляет среднее ВВЕРХ до 0.1")
		public void roundsAverageUp() {
			assertEquals(15.0, DataProcessor.findAverage(of(10, 20)), EPS);
			assertEquals(12.4, DataProcessor.findAverage(of(12.31, 12.32)), EPS);
		}

		@Test
		@DisplayName("пустой и null-вход дают 0 (без деления на ноль)")
		public void zeroForEmptyInput() {
			assertEquals(0.0, DataProcessor.findAverage(new ArrayList<Double>()), EPS);
			assertEquals(0.0, DataProcessor.findAverage(null), EPS);
			assertEquals(0.0, DataProcessor.findTargetValue(new ArrayList<Double>()), EPS);
			assertEquals(0.0, DataProcessor.findTargetValue(null), EPS);
		}


		@Test
		@DisplayName("relative = average - target")
		public void differenceOfAverageAndTarget() {
			assertEquals(2.3, DataProcessor.findRelative(10.0, 12.34), EPS);
			assertEquals(-2.3, DataProcessor.findRelative(12.34, 10.0), EPS);
			assertEquals(0.0, DataProcessor.findRelative(11.1, 11.1), EPS);
		}



		@Test
		@DisplayName("N наименьших в порядке возрастания")
		public void returnsSmallestAscending() {
			assertEquals(of(1, 2, 3), DataProcessor.findMinValues(of(1, 2, 3, 4, 5), 3));
		}

		@Test
		@DisplayName("N наибольших в порядке убывания")
		public void returnsLargestDescending() {
			assertEquals(of(5, 4, 3), DataProcessor.findMaxValues(of(1, 2, 3, 4, 5), 3));
		}

		@Test
		@DisplayName("count больше размера списка не приводит к исключению")
		public void clampsCountToSize() {
			assertEquals(of(1, 2), DataProcessor.findMinValues(of(1, 2), 10));
			assertEquals(of(2, 1), DataProcessor.findMaxValues(of(1, 2), 10));
		}

		@Test
		@DisplayName("пустой и null-вход дают пустые списки")
		public void emptyForEmptyInput() {
			assertTrue(DataProcessor.findMinValues(new ArrayList<Double>(), 10).isEmpty());
			assertTrue(DataProcessor.findMaxValues(null, 10).isEmpty());
			assertTrue(DataProcessor.buildChartData(new ArrayList<Double>(), 15).isEmpty());
			assertTrue(DataProcessor.buildChartData(null, 15).isEmpty());
		}


		@Test
		@DisplayName("короткий список (<5) даёт границы по умолчанию {0, 10}")
		public void defaultsForShortList() {
			assertArrayEquals(new double[] {0, 10}, DataProcessor.findChartBounds(of(1, 2, 3, 4)), EPS);
			assertArrayEquals(new double[] {0, 10}, DataProcessor.findChartBounds(null), EPS);
		}

		@Test
		@DisplayName("границы кратны 5 и покрывают все точки с запасом 1")
		public void snappedToMultiplierCoveringAllPoints() {
			double[] bounds = DataProcessor.findChartBounds(of(1, 2, 3, 4, 5));

			assertEquals(0.0, bounds[0], EPS);
			assertEquals(6.0, bounds[1], EPS);
			assertTrue(bounds[0] + 1 <= 1.0, "нижняя граница должна оставлять запас");
			assertTrue(bounds[1] - 1 >= 5.0, "верхняя граница должна оставлять запас");
		}

		@Test
		@DisplayName("одинаковые min/max расходятся на шаг сетки")
		public void spreadsIdenticalValues() {
			double[] bounds = DataProcessor.findChartBounds(of(20, 20, 20, 20, 20));

			assertTrue(bounds[1] > bounds[0]);
			assertTrue(bounds[0] <= 20 - 1);
			assertTrue(bounds[1] >= 20 + 1);
		}



		@Test
		@DisplayName("X = кумулятивное время в минутах, Y = температура")
		public void timeOnXAxisInMinutes() {
			List<double[]> data = DataProcessor.buildChartData(of(10, 20, 30), 60);

			assertEquals(3, data.size());
			assertArrayEquals(new double[] {0, 10}, data.get(0), EPS);
			assertArrayEquals(new double[] {1, 20}, data.get(1), EPS);
			assertArrayEquals(new double[] {2, 30}, data.get(2), EPS);
		}

		@Test
		@DisplayName("шаг 15 сек -> 0.25 мин между точками")
		public void respectsTimeStep() {
			List<double[]> data = DataProcessor.buildChartData(of(1, 2, 3), 15);

			assertEquals(0.5, data.get(2)[0], EPS);
		}


		@Test
		@DisplayName("прибавляет смещение к каждой точке, не мутируя вход")
		public void addsOffsetWithoutMutating() {
			List<Double> values = of(1, 2, 3);

			List<Double> result = DataProcessor.applyLinearOffset(values, 0.5);

			assertEquals(of(1.5, 2.5, 3.5), result);
			assertEquals(of(1, 2, 3), values);
		}

		@Test
		@DisplayName("нулевое смещение даёт равный, но отдельный список")
		public void zeroOffsetCopies() {
			List<Double> values = of(1, 2);
			List<Double> result = DataProcessor.applyLinearOffset(values, 0);

			assertEquals(values, result);
		}

		@Test
		@DisplayName("null-вход даёт пустой список")
		public void emptyForNull() {
			assertTrue(DataProcessor.applyLinearOffset(null, 5).isEmpty());
		}


		@Test
		@DisplayName("полный расчёт: крайние группы по 10, средние и относительные согласованы")
		public void computesFullStatistics() {
			TemperatureStats stats = DataProcessor.calculate(sequence(25, 10), 15);

			assertNotNull(stats);
			assertEquals(10, stats.getMinTemperaturePoints().size());
			assertEquals(10, stats.getMaxTemperaturePoints().size());

			// min-группа = 10..19, max-группа = 34..25 (по убыванию)
			assertEquals(10.0, stats.getMinTemperaturePoints().get(0), EPS);
			assertEquals(34.0, stats.getMaxTemperaturePoints().get(0), EPS);

			assertEquals(14.5, stats.getAverageMin(), EPS);
			assertEquals(29.5, stats.getAverageMax(), EPS);

			// relative = average - target
			assertEquals(stats.getAverageMin(), stats.getRelativeMin(), EPS);
			assertEquals(stats.getAverageMax(), stats.getRelativeMax(), EPS);
		}

		@Test
		@DisplayName("короткая запись (<20 точек): нулевые результаты, но границы посчитаны")
		public void returnsZeroedStatsForShortRecord() {
			TemperatureStats stats = DataProcessor.calculate(sequence(10, 20), 15);

			assertTrue(stats.getMinTemperaturePoints().isEmpty());
			assertTrue(stats.getMaxTemperaturePoints().isEmpty());
			assertEquals(0.0, stats.getAverageMin(), EPS);
			assertEquals(0.0, stats.getAverageMax(), EPS);
			assertEquals(0.0, stats.getRelativeMin(), EPS);
			assertEquals(0.0, stats.getRelativeMax(), EPS);
			// границы считаются и для коротких записей: 20..29 -> {19, 30} (запас 1 по краям)
			assertEquals(19.0, stats.getYAxisLowerBound(), EPS);
			assertEquals(30.0, stats.getYAxisUpperBound(), EPS);
		}

		@Test
		@DisplayName("смещение не кумулятивно: повторный расчёт даёт тот же результат")
		public void offsetIsNotCumulative() {
			List<Double> points = sequence(25, 10);

			TemperatureStats once = DataProcessor.calculate(points, 15, 0, 5.0, 50);
			TemperatureStats twice = DataProcessor.calculate(points, 15, 0, 5.0, 50);

			assertEquals(once.getAverageMax(), twice.getAverageMax(), EPS);
			assertEquals(once.getAverageMin(), twice.getAverageMin(), EPS);
			// 14.5 + 5 = 19.5
			assertEquals(19.5, once.getAverageMin(), EPS);
		}

		@Test
		@DisplayName("смещение сдвигает средние, target остаётся исходной точкой отсчёта")
		public void offsetShiftsAveragesOnly() {
			TemperatureStats base = DataProcessor.calculate(sequence(25, 10), 15, 100, 0, 50);
			TemperatureStats shifted = DataProcessor.calculate(sequence(25, 10), 15, 100, 2.0, 50);

			assertEquals(2.0, shifted.getLinearOffset(), EPS);
			assertEquals(100.0, shifted.getTargetTemperature(), EPS);
			assertEquals(16.5, shifted.getAverageMin(), EPS);
			// relative = average - target
			assertEquals(-83.5, shifted.getRelativeMin(), EPS);
			assertEquals(14.5, base.getAverageMin(), EPS);
		}

		@Test
		@DisplayName("выбросы отсекаются до расчёта крайних групп")
		public void filtersOutliersBeforeGroups() {
			List<Double> points = sequence(25, 10);
			points.add(1000.0);
			points.add(1001.0);

			TemperatureStats stats = DataProcessor.calculate(points, 15, 0, 0, 50);

			assertEquals(25, stats.getPoints().size());
			assertEquals(34.0, stats.getMaxTemperaturePoints().get(0), EPS);
		}

		@Test
		@DisplayName("пустой вход не приводит к исключению")
		public void handlesEmptyInput() {
			TemperatureStats stats = DataProcessor.calculate(new ArrayList<Double>(), 15);

			assertTrue(stats.getPoints().isEmpty());
			assertEquals(0.0, stats.getAverageMax(), EPS);
		}

		@Test
		@DisplayName("сохраняет переданные target и offset")
		public void echoesTargetAndOffset() {
			TemperatureStats stats = DataProcessor.calculate(sequence(25, 10), 15, 12.5, 1.5, 50);

			assertEquals(12.5, stats.getTargetTemperature(), EPS);
			assertEquals(1.5, stats.getLinearOffset(), EPS);
		}

		@Test
		@DisplayName("дефолтное отклонение выбросов = 50")
		public void defaultDeviation() {
			assertEquals(50.0, DataProcessor.DEFAULT_MAX_DEVIATION, EPS);
		}

		@Test
		@DisplayName("повторный вызов одной функции идемпотентен")
		public void functionsArePure() {
			List<Double> values = of(30, 10, 20);

			assertEquals(DataProcessor.findTargetValue(values), DataProcessor.findTargetValue(values), EPS);
			assertEquals(DataProcessor.findAverage(values), DataProcessor.findAverage(values), EPS);
			assertEquals(DataProcessor.removeParasiticValues(values, 50),
					DataProcessor.removeParasiticValues(values, 50));
			assertEquals(values, of(30, 10, 20));
		}

		@Test
		@DisplayName("calculate согласован с вызовом по умолчанию (target=offset=0)")
		public void defaultOverloadMatchesFullSignature() {
			List<Double> points = sequence(25, 10);

			TemperatureStats simple = DataProcessor.calculate(points, 15);
			TemperatureStats explicit = DataProcessor.calculate(points, 15, 0.0, 0.0,
					DataProcessor.DEFAULT_MAX_DEVIATION);

			assertEquals(explicit.getAverageMin(), simple.getAverageMin(), EPS);
			assertEquals(explicit.getAverageMax(), simple.getAverageMax(), EPS);
			assertEquals(explicit.getYAxisLowerBound(), simple.getYAxisLowerBound(), EPS);
			assertEquals(explicit.getYAxisUpperBound(), simple.getYAxisUpperBound(), EPS);
			assertTrue(Arrays.equals(
					explicit.getMinTemperaturePoints().toArray(),
					simple.getMinTemperaturePoints().toArray()));
		}

}
