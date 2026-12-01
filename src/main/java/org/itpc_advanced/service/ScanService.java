package org.itpc_advanced.service;

import java.util.List;
import java.util.function.Consumer;

import org.itpc_advanced.model.TemperatureRecord;

import javafx.concurrent.Task;

/**
 * Фоновый сканер устройства через javafx.concurrent.Task.
 * Запускается в отдельном потоке, не блокирует FX.
 * Вызывается из InputController через viewModel.scanFromDevice().
 * Колбэки onRecordsReady/onScanError/onProgress/onDone вызываются
 * на FX-потоке (стандартное поведение свойств Task).
 */
public class ScanService {

	private final DeviceReader deviceReader;
	private final Consumer<List<TemperatureRecord>> onRecordsReady;
	private final Consumer<Throwable> onScanError;
	private final Consumer<String> onProgress;

	private Task<List<TemperatureRecord>> scanTask;

	public ScanService(DeviceReader deviceReader,
			Consumer<List<TemperatureRecord>> onRecordsReady,
			Consumer<Throwable> onScanError,
			Consumer<String> onProgress) {
		this.deviceReader = deviceReader;
		this.onRecordsReady = onRecordsReady;
		this.onScanError = onScanError;
		this.onProgress = onProgress;
	}

	/**
	 * Запуск фонового сканирования.
	 *
	 * @param onDone колбэк, когда скан завершён (всегда, даже при ошибке/отмене)
	 */
	public void scan(final Consumer<Void> onDone) {
		System.out.println("[ScanService] scan() requested");

		scanTask = new Task<List<TemperatureRecord>>() {
			@Override
			protected List<TemperatureRecord> call() throws Exception {
				updateMessage("Scanning device...");
				System.out.println("[ScanService] background thread started");
				return deviceReader.readRecords();
			}
		};

		scanTask.messageProperty().addListener((obs, oldMsg, newMsg) -> {
			if (onProgress != null && newMsg != null) {
				onProgress.accept(newMsg);
			}
		});

		scanTask.setOnSucceeded(event -> {
			List<TemperatureRecord> records = scanTask.getValue();
			System.out.println("[ScanService] scan succeeded: "
					+ (records == null ? 0 : records.size()) + " records");
			if (onRecordsReady != null) {
				onRecordsReady.accept(records);
			}
		});

		scanTask.setOnFailed(event -> {
			Throwable error = scanTask.getException();
			System.out.println("[ScanService] scan FAILED: "
					+ (error == null ? "unknown" : error.getMessage()));
			if (onScanError != null) {
				onScanError.accept(error);
			}
		});

		scanTask.setOnCancelled(event -> {
			System.out.println("[ScanService] scan cancelled");
			if (onScanError != null) {
				onScanError.accept(new InterruptedException("Scan cancelled"));
			}
		});

		// У Task нет onDone: завершение (успех/ошибка/отмена) ловим по
		// переходу состояния в READY — все колбэки идут на FX-поток.
		scanTask.stateProperty().addListener((obs, oldState, newState) -> {
			if (newState == javafx.concurrent.Worker.State.READY && oldState != javafx.concurrent.Worker.State.READY) {
				System.out.println("[ScanService] scan done (final callback)");
				if (onDone != null) {
					onDone.accept(null);
				}
			}
		});

		Thread thread = new Thread(scanTask, "device-scan");
		thread.setDaemon(true);
		thread.start();
		System.out.println("[ScanService] scan thread started");
	}

	/**
	 * Досрочно прервать сканирование.
	 */
	public void cancel() {
		System.out.println("[ScanService] cancel() requested");
		deviceReader.cancel();
		if (scanTask != null) {
			scanTask.cancel(true);
		}
	}

	/**
	 * Идёт ли сейчас сканирование.
	 */
	public boolean isRunning() {
		return scanTask != null
				&& (scanTask.getState() == javafx.concurrent.Worker.State.SCHEDULED
						|| scanTask.getState() == javafx.concurrent.Worker.State.RUNNING);
	}

}
