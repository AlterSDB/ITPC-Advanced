package org.itpc_advanced.service;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.itpc_advanced.exception.DataParseException;
import org.itpc_advanced.model.TemperatureRecord;

/**
 * Разбор сырых данных: байтовых пакетов устройства и текста ручного ввода.
 * Чистые функции без состояния — безопасно из любого потока.
 */
public final class DataParser {

	/** Смещение начала полезной нагрузки в пакете устройства. */
	private static final int PAYLOAD_OFFSET = 7;

	/** Стоп-байты, означающие конец списка значений. */
	public static final int STOP_BYTES = valueOf((byte) -35, (byte) 125);

	/** Ключи локализации типов ТЦ по номеру в пакете (1..5). */
	private static final String[] TC_TYPES = { "types.l", "types.k", "types.b", "types.s", "types.unknown" };

	/** Шаги записи (сек) по номеру в пакете (1..7). */
	private static final double[] TIME_STEPS = { 0.5, 1.0, 2.0, 5.0, 15.0, 30.0, 60.0 };

	private DataParser() {
	}

	/**
	 * Разбирает байтовый пакет устройства в запись.
	 * Идентификатор не проставляется — его назначает читатель устройства
	 * (SerialDeviceReader/DemoDeviceReader) по номеру файла.
	 *
	 * @throws DataParseException если пакет повреждён
	 */
	public static TemperatureRecord parseRecordFromBytes(byte[] rawData) throws DataParseException {
		if (rawData == null || rawData.length < 2
				|| rawData[0] != (byte) 22 || rawData[1] != (byte) -125) {
			throw new DataParseException("Corrupted raw data: bad header.");
		}

		// Пустой файл устройства: оба байта шага равны -1.
		if (rawData.length <= PAYLOAD_OFFSET + 2
				|| (rawData[PAYLOAD_OFFSET + 1] == -1 && rawData[PAYLOAD_OFFSET + 2] == -1)) {
			return new TemperatureRecord();
		}

		ByteBuffer buffer = ByteBuffer.wrap(rawData);
		buffer.position(PAYLOAD_OFFSET);

		double timeStep;
		int month;
		int day;
		int hours;
		int minutes;
		String tcType;
		try {
			timeStep = timeStepOf(valueOf(buffer.get(), buffer.get()));
			month = valueOf(buffer.get(), buffer.get());
			day = valueOf(buffer.get(), buffer.get());
			hours = valueOf(buffer.get(), buffer.get());
			minutes = valueOf(buffer.get(), buffer.get());
			tcType = tcTypeOf(valueOf(buffer.get(), buffer.get()));
		} catch (DataParseException e) {
			throw new DataParseException("Corrupted raw data: bad metadata.", e);
		}

		// В пакете нет года — берём текущий (как в прежней версии).
		LocalDateTime timeStamp = LocalDateTime.of(LocalDateTime.now().getYear(), month, day, hours, minutes);

		List<Double> values = new ArrayList<Double>();
		while (buffer.remaining() >= 2) {
			int value = valueOf(buffer.get(), buffer.get());
			if (value == STOP_BYTES) {
				break;
			}
			values.add(value / 10.0);
		}

		return new TemperatureRecord(0, rawData, tcType, timeStamp, timeStep, values);
	}

	/**
	 * Разбирает текст ручного ввода (числа через пробел/перевод строки).
	 * Значение трактуется ровно как введено: с точкой — дробное ("143.2" -> 143.2),
	 * без точки — целое ("1432" -> 1432.0). Десятичный масштаб /10, применяемый
	 * к сырым байтам устройства (дециградусы), здесь НЕ используется.
	 *
	 * @throws DataParseException если текст не содержит корректных чисел
	 */
	public static TemperatureRecord parseRecordFromString(String rawData) throws DataParseException {
		if (rawData == null || rawData.trim().isEmpty()) {
			throw new DataParseException("Manual input is empty.");
		}

		// Разделитель тысяч (запятая) убирается, десятичная точка СОХРАНЯЕТСЯ.
		// Весь прочий нечисловой мусор заменяется пробелом (разделитель значений).
		String cleanData = rawData.replace(",", "").replaceAll("[^.\\d\\s]", " ");

		List<Double> values = new ArrayList<Double>();
		for (String token : cleanData.trim().split("\\s+")) {
			if (token.isEmpty()) {
				continue;
			}
			try {
				// Значение берётся как введено: "143.2" -> 143.2,
				// "1432" (без точки) -> 1432.0. Масштаб /10 НЕ применяется —
				// он относится только к сырым байтам устройства (дециградусы).
				values.add(Double.valueOf(Double.parseDouble(token)));
			} catch (NumberFormatException e) {
				throw new DataParseException("Invalid number in manual input: '" + token + "'.", e);
			}
		}

		if (values.isEmpty()) {
			throw new DataParseException("Manual input contains no numbers.");
		}

		return new TemperatureRecord(values, TIME_STEPS[4]);
	}

	/**
	 * Только список значений из байтов, без метаданных.
	 */
	public static List<Double> parseValues(byte[] rawData) {
		List<Double> values = new ArrayList<Double>();
		if (rawData == null || rawData.length <= PAYLOAD_OFFSET) {
			return values;
		}

		ByteBuffer buffer = ByteBuffer.wrap(rawData);
		buffer.position(PAYLOAD_OFFSET);
		while (buffer.remaining() >= 2) {
			int value = valueOf(buffer.get(), buffer.get());
			if (value == STOP_BYTES) {
				break;
			}
			values.add(value / 10.0);
		}

		return values;
	}

	/**
	 * Два байта -> little-endian число.
	 */
	public static int valueOf(byte x, byte y) {
		return ((y << 8) | (x & 0xFF));
	}

	/**
	 * Парсинг текста дампа: по одному числу (со знаком и десятичной точкой)
	 * на строку. Пустые строки и строки-мусор пропускаются. В отличие от
	 * parseRecordFromString, символ MINUS ('-') РАЗРЕШЁН — иначе отрицательные
	 * температуры (демо-файлы 4/5/7/8/9) теряли бы знак.
	 *
	 * @param text содержимое fileN.txt (может быть null/пусто)
	 * @return список значений; пустой если text == null или нет чисел
	 */
	public static List<Double> parseValuesFromDump(String text) {
		List<Double> values = new ArrayList<Double>();
		if (text == null || text.trim().isEmpty()) {
			return values;
		}

		for (String line : text.split("\\r?\\n")) {
			String trimmed = line.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			try {
				values.add(Double.valueOf(Double.parseDouble(trimmed)));
			} catch (NumberFormatException ignored) {
				// Пропускаем нечисловую строку (комментарий, мусор).
			}
		}

		return values;
	}

	/**
	 * Ключ локализации типа ТЦ по номеру в пакете (1..5).
	 */
	public static String tcTypeOf(int tcCode) throws DataParseException {
		if (tcCode < 1 || tcCode > TC_TYPES.length) {
			throw new DataParseException("Unknown TC type code: " + tcCode);
		}
		return TC_TYPES[tcCode - 1];
	}

	/**
	 * Шаг записи (сек) по номеру в пакете (1..7).
	 */
	public static double timeStepOf(int stepCode) throws DataParseException {
		if (stepCode < 1 || stepCode > TIME_STEPS.length) {
			throw new DataParseException("Unknown time step code: " + stepCode);
		}
		return TIME_STEPS[stepCode - 1];
	}

}
