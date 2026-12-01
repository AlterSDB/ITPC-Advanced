package org.itpc_advanced.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.itpc_advanced.service.DataProcessor;

/**
 * Доменная запись устройства: метаданные + точки температур + статистика.
 * Не зависит от JavaFX: данные для графика строит ChartMapper (view-слой).
 */
public class TemperatureRecord {

	private int id;
	private byte[] rawFileBytes;
	private String tcType;
	private LocalDateTime timeStamp;
	private double timeStep;
	private List<Double> points;
	private TemperatureStats stats;

	public TemperatureRecord() {
		this.id = 0;
		this.rawFileBytes = new byte[] {};
		this.tcType = "types.unknown";
		this.timeStamp = LocalDateTime.now();
		this.timeStep = 0.0;
		this.points = new ArrayList<Double>();
		this.stats = new TemperatureStats();
	}

	/**
	 * Запись, распарсенная из пакета устройства.
	 */
	public TemperatureRecord(int id, byte[] rawFileBytes, String tcType,
			LocalDateTime timeStamp, double timeStep, List<Double> points) {
		this.id = id;
		this.rawFileBytes = rawFileBytes;
		this.tcType = tcType;
		this.timeStamp = timeStamp;
		this.timeStep = timeStep;
		this.points = points;
		recalculateStats();
	}

	/**
	 * Запись из ручного ввода (без байт устройства).
	 */
	public TemperatureRecord(List<Double> points, double timeStep) {
		this.id = 0;
		this.rawFileBytes = new byte[] {};
		this.tcType = "types.unknown";
		this.timeStamp = LocalDateTime.now();
		this.timeStep = timeStep;
		this.points = points;
		recalculateStats();
	}

	public int getId() {
		return id;
	}

	/**
	 * Назначается читателем устройства по номеру файла (1..8).
	 */
	public void setId(int id) {
		this.id = id;
	}

	public byte[] getRawFileBytes() {
		return rawFileBytes;
	}

	public String getTcType() {
		return tcType;
	}

	public LocalDateTime getTimeStamp() {
		return timeStamp;
	}

	public double getTimeStep() {
		return timeStep;
	}

	public List<Double> getPoints() {
		return points;
	}

	public int getPointsCount() {
		return points == null ? 0 : points.size();
	}

	public TemperatureStats getStats() {
		return stats;
	}

	/**
	 * Применяет линейное смещение и пересчитывает статистику.
	 */
	public void setLinearOffset(double offset) {
		stats = DataProcessor.calculate(points, timeStep,
				stats.getTargetTemperature(), offset, DataProcessor.DEFAULT_MAX_DEVIATION);
	}

	/**
	 * Устанавливает целевую температуру и пересчитывает относительные значения.
	 */
	public void setTargetTemperature(double target) {
		stats = DataProcessor.calculate(points, timeStep,
				target, stats.getLinearOffset(), DataProcessor.DEFAULT_MAX_DEVIATION);
	}

	/**
	 * Пересобирает статистику через DataProcessor.calculate(points, timeStep).
	 * TODO: maxDeviation брать из AppSettings, когда настройки придут в запись.
	 */
	public void recalculateStats() {
		stats = DataProcessor.calculate(points, timeStep);
	}

}
