package org.itpc_advanced.service;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.itpc_advanced.exception.DataParseException;
import org.itpc_advanced.exception.DeviceCommunicationException;
import org.itpc_advanced.model.AppSettings;
import org.itpc_advanced.model.ComPort;
import org.itpc_advanced.model.ComRequest;
import org.itpc_advanced.model.TemperatureRecord;

import jssc.SerialPort;
import jssc.SerialPortException;

/**
 * Чтение через реальный COM-порт (JSSC). Не имеет статического состояния:
 * каждый запуск создаёт новый экземпляр. Работает в фоновом потоке
 * (запускается ScanService через Task), отмена — через cancel().
 *
 * Протокол (конечный автомат, как в прежнем DeviceScanner, но без статики):
 *   DEVICE_SYNC -> TO_CONNECT -> CONNECTION_CONFIRM ->
 *   FILE_1..FILE_8 -> (данные пакета -> DataParser) -> DONE
 */
public class SerialDeviceReader implements DeviceReader {

	/** Максимальное число файлов, которое отдаёт устройство. */
	public static final int TOTAL_FILES = 8;

	/** Задержка накопления байтов в слушателе порта (устройство шлёт файл частями). */
	private static final long RECEPTION_DELAY_MS = 200;

	/** Параметры связи: 8N1 как в прежней прошивке устройства. */
	private static final int DATA_BITS = 8;
	private static final int STOP_BITS = SerialPort.STOPBITS_1;
	private static final int PARITY = SerialPort.PARITY_NONE;

	/** Состояния конечного автомата протокола. */
	private enum State {
		WAITING_FOR_DEVICE,
		RECEIVING_FILES,
		DONE
	}

	private final AppSettings settings;
	private final AtomicBoolean cancelled = new AtomicBoolean(false);

	// Всё состояние — локальное для одного readRecords() (никакой статики).
	private volatile State currentState = State.WAITING_FOR_DEVICE;
	private volatile int filesCounter = 1;
	private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
	private final CountDownLatch confirmLatch = new CountDownLatch(1);
	private final CountDownLatch doneLatch = new CountDownLatch(1);
	private volatile Exception listenerError;

	public SerialDeviceReader(AppSettings settings) {
		this.settings = settings;
	}

	@Override
	public List<TemperatureRecord> readRecords() throws DeviceCommunicationException {
		System.out.println("[SerialDeviceReader] scan started on " + settings.getPortName()
				+ " @" + settings.getBaudRate());
		cancelled.set(false);
		currentState = State.WAITING_FOR_DEVICE;
		filesCounter = 1;
		listenerError = null;
		buffer.reset();

		final List<TemperatureRecord> records = new ArrayList<TemperatureRecord>();

		try (ComPort port = new ComPort(settings.getPortName())) {
			port.open(settings.getBaudRate(), DATA_BITS, STOP_BITS, PARITY);
			System.out.println("[SerialDeviceReader] port opened, waiting for device sync");

			port.addEventListener(serialPortEvent -> onBytesReceived(port, records));

			if (!await(confirmLatch, settings.getConnectionTimeoutMs(), "device confirmation")) {
				throw new DeviceCommunicationException(
						"Timeout waiting for device on " + settings.getPortName()
								+ " (" + settings.getConnectionTimeoutMs() + " ms)");
			}
			System.out.println("[SerialDeviceReader] connected, receiving files...");

			if (!await(doneLatch, settings.getScanTimeoutMs(), "file transfer")) {
				throw new DeviceCommunicationException(
						"Timeout waiting for files (" + settings.getScanTimeoutMs()
								+ " ms), received " + records.size() + " of " + TOTAL_FILES);
			}
		} catch (SerialPortException e) {
			System.out.println("[SerialDeviceReader] serial port error: " + e.getMessage());
			throw new DeviceCommunicationException("Port error on " + settings.getPortName(), e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new DeviceCommunicationException("Scan interrupted", e);
		}

		if (cancelled.get()) {
			System.out.println("[SerialDeviceReader] scan cancelled");
			throw new DeviceCommunicationException("Scan cancelled");
		}
		if (listenerError != null) {
			throw new DeviceCommunicationException("Device read error: " + listenerError.getMessage(), listenerError);
		}

		System.out.println("[SerialDeviceReader] scan finished: " + records.size() + " records");
		return records;
	}

	@Override
	public void cancel() {
		System.out.println("[SerialDeviceReader] cancel() requested");
		cancelled.set(true);
		// будим ожидающие latch'и, чтобы не ждать таймаута
		confirmLatch.countDown();
		doneLatch.countDown();
	}

	/**
	 * Обработка одного принятого пакета в конечном автомате.
	 * Выполняется в потоке слушателя JSSC.
	 */
	private void onBytesReceived(ComPort port, List<TemperatureRecord> records) {
		try {
			if (cancelled.get()) {
				return;
			}
			if (currentState == State.RECEIVING_FILES) {
				Thread.sleep(RECEPTION_DELAY_MS); // накопить файл, приходящий частями
			}

			byte[] received = port.readBytes();
			if (received == null) {
				return;
			}
			buffer.write(received);

			switch (currentState) {
				case WAITING_FOR_DEVICE: {
					if (ComRequest.DEVICE_SYNC.matchesSync(received)) {
						System.out.println("[SerialDeviceReader] DEVICE_SYNC, sending TO_CONNECT");
						port.writeBytes(ComRequest.TO_CONNECT.getBytes());
						break;
					}
					if (ComRequest.CONNECTION_CONFIRM.matchesConfirm(received)) {
						System.out.println("[SerialDeviceReader] CONNECTION_CONFIRM, requesting FILE_1");
						currentState = State.RECEIVING_FILES;
						confirmLatch.countDown();
						port.writeBytes(ComRequest.forFile(1).getBytes());
					}
					break;
				}
				case RECEIVING_FILES: {
					TemperatureRecord record;
					try {
						record = DataParser.parseRecordFromBytes(buffer.toByteArray());
					} catch (DataParseException e) {
						// Битый пакет: фиксируем пустую запись под этим номером
						// и идём дальше, не вешая весь скан.
						System.out.println("[SerialDeviceReader] FILE_" + filesCounter
								+ " parse error: " + e.getMessage());
						record = new TemperatureRecord();
					}
					record.setId(filesCounter);
					records.add(record);
					System.out.println("[SerialDeviceReader] FILE_" + filesCounter + " received: "
							+ record.getPointsCount() + " points");

					// Очистка ДО отправки следующего запроса (как в прежнем DeviceScanner):
					// иначе следующий файл наезжает на несъеденные байты предыдущего
					// и парсится как повтор первого пакета.
					buffer.reset();
					port.purgePort(0);

					filesCounter++;
					if (filesCounter <= TOTAL_FILES) {
						port.writeBytes(ComRequest.forFile(filesCounter).getBytes());
						return;
					}
					currentState = State.DONE;
					doneLatch.countDown();
					break;
				}
				case DONE:
				default: {
					break;
				}
			}

			buffer.reset();
			port.purgePort(0);
		} catch (Exception e) {
			System.out.println("[SerialDeviceReader] listener error: " + e.getMessage());
			listenerError = e;
			confirmLatch.countDown();
			doneLatch.countDown();
		}
	}

	private boolean await(CountDownLatch latch, int timeoutMs, String what) throws InterruptedException {
		System.out.println("[SerialDeviceReader] waiting for " + what + " (" + timeoutMs + " ms)");
		long deadline = System.currentTimeMillis() + timeoutMs;
		while (System.currentTimeMillis() < deadline) {
			if (cancelled.get()) {
				return false;
			}
			if (latch.await(50, TimeUnit.MILLISECONDS)) {
				return true;
			}
		}
		return latch.getCount() == 0;
	}

}
