package org.itpc_advanced.model;

/**
 * POJO-конфигурация приложения. Никакой статики: единственный экземпляр
 * создаёт AppContext и раздаёт по зависимостям.
 */
public class AppSettings {

	private String portName;
	private int baudRate;
	private boolean demoMode;
	private boolean shuffleValues;
	private double maxDeviation;
	private int connectionTimeoutMs;
	private int scanTimeoutMs;
	private String language;

	/** Писать дамп каждой сканированной сессии в records/rec_<дата>_<время>. */
	private boolean dumpSessions;

	public AppSettings() {
		// Значения по умолчанию
		this.portName = "COM1";
		this.baudRate = 9600;
		this.demoMode = true;
		this.shuffleValues = true;
		this.maxDeviation = 50;
		this.connectionTimeoutMs = 5000;
		this.scanTimeoutMs = 10000;
		this.language = "ru";
		this.dumpSessions = true;
	}

	public String getPortName() {
		return portName;
	}

	public void setPortName(String portName) {
		this.portName = portName;
	}

	public int getBaudRate() {
		return baudRate;
	}

	public void setBaudRate(int baudRate) {
		this.baudRate = baudRate;
	}

	public boolean isDemoMode() {
		return demoMode;
	}

	public void setDemoMode(boolean demoMode) {
		this.demoMode = demoMode;
	}

	public boolean isShuffleValues() {
		return shuffleValues;
	}

	public void setShuffleValues(boolean shuffleValues) {
		this.shuffleValues = shuffleValues;
	}

	public double getMaxDeviation() {
		return maxDeviation;
	}

	public void setMaxDeviation(double maxDeviation) {
		this.maxDeviation = maxDeviation;
	}

	public int getConnectionTimeoutMs() {
		return connectionTimeoutMs;
	}

	public void setConnectionTimeoutMs(int connectionTimeoutMs) {
		this.connectionTimeoutMs = connectionTimeoutMs;
	}

	public int getScanTimeoutMs() {
		return scanTimeoutMs;
	}

	public void setScanTimeoutMs(int scanTimeoutMs) {
		this.scanTimeoutMs = scanTimeoutMs;
	}

	public String getLanguage() {
		return language;
	}

	public void setLanguage(String language) {
		this.language = language;
	}

	public boolean isDumpSessions() {
		return dumpSessions;
	}

	public void setDumpSessions(boolean dumpSessions) {
		this.dumpSessions = dumpSessions;
	}

}
