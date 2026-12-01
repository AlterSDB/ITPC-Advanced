package org.itpc_advanced.service;

import java.util.List;

import org.itpc_advanced.exception.DeviceCommunicationException;
import org.itpc_advanced.model.TemperatureRecord;

/**
 * Контракт чтения записей с устройства.
 * Реализации: SerialDeviceReader (железо), DemoDeviceReader (тестовые данные).
 * Подменяемость в тестах без реального устройства.
 */
public interface DeviceReader {

	/**
	 * Полный цикл: синхронизация, подтверждение, чтение всех файлов.
	 * ВЫЗЫВАТЬ ТОЛЬКО из фонового потока (см. ScanService).
	 *
	 * @return прочитанные записи (до 8 шт.)
	 * @throws DeviceCommunicationException при ошибке или таймауте связи
	 */
	List<TemperatureRecord> readRecords() throws DeviceCommunicationException;

	/**
	 * Досрочно прерывает текущее чтение (потокобезопасно).
	 */
	void cancel();

}
