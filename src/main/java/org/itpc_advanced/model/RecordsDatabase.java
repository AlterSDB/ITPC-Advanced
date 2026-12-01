package org.itpc_advanced.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Хранилище загруженных записей в памяти (репозиторий).
 * Только состояние: чтение с устройства — DeviceReader, дампы на диск — FileService.
 * Конструктор без аргументов зафиксирован App.java.
 */
public class RecordsDatabase {

	private List<TemperatureRecord> records;

	public RecordsDatabase() {
		records = new ArrayList<TemperatureRecord>();
	}

	public RecordsDatabase(List<TemperatureRecord> records) {
		this.records = new ArrayList<TemperatureRecord>(records);
	}

	public void addRecord(TemperatureRecord record) {
		if (record != null) {
			records.add(record);
		}
	}

	/**
	 * Полная замена содержимого (например, после скана устройства).
	 */
	public void setRecords(List<TemperatureRecord> records) {
		this.records = new ArrayList<TemperatureRecord>(records);
	}

	public List<TemperatureRecord> getRecords() {
		return records;
	}

	/**
	 * Запись по id (1..8), либо null.
	 */
	public TemperatureRecord getRecord(int id) {
		for (TemperatureRecord record : records) {
			if (record.getId() == id) {
				return record;
			}
		}
		return null;
	}

	public void clearRecords() {
		records.clear();
	}

	public int size() {
		return records.size();
	}

}
