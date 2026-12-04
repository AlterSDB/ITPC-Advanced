package org.itpc_advanced.service;

import java.util.ArrayList;
import java.util.List;

import org.itpc_advanced.exception.DataParseException;
import org.itpc_advanced.model.TemperatureRecord;
import org.junit.Test;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;

public class DataParserTest {

	/** Код терминации списка значений (STOP_BYTES как little-endian число). */
	private static final int STOP_CODE = DataParser.valueOf((byte) -35, (byte) 125);

	private static void putShort(byte[] data, int pos, int value) {
		data[pos] = (byte) (value & 0xFF);            // низший байт (x)
		data[pos + 1] = (byte) ((value >> 8) & 0xFF); // высший байт (y)
	}

	/**
	 * Полный пакет: заголовок + 6 пар метаданных + значения (каждое little-endian).
	 * length до значений = 2 + 5 + 12 = 19.
	 */
	private static byte[] packet(int timeStepCode, int month, int day, int hours, int minutes,
			int tcCode, int... valueCodes) {
		byte[] data = new byte[19 + valueCodes.length * 2];
		data[0] = (byte) 22;
		data[1] = (byte) -125;
		putShort(data, 7, timeStepCode);
		putShort(data, 9, month);
		putShort(data, 11, day);
		putShort(data, 13, hours);
		putShort(data, 15, minutes);
		putShort(data, 17, tcCode);
		for (int i = 0; i < valueCodes.length; i++) {
			putShort(data, 19 + i * 2, valueCodes[i]);
		}
		return data;
	}

	/** Пакет только со значениями (для parseValues, который читает с offset 7). */
	private static byte[] valuesOnlyPacket(int... valueCodes) {
		byte[] data = new byte[7 + valueCodes.length * 2];
		data[0] = (byte) 22;
		data[1] = (byte) -125;
		for (int i = 0; i < valueCodes.length; i++) {
			putShort(data, 7 + i * 2, valueCodes[i]);
		}
		return data;
	}


		@Test
		@DisplayName("байты в little-endian число")
		public void littleEndianConversion() {
			Assertions.assertEquals(1, DataParser.valueOf((byte) 1, (byte) 0));
			Assertions.assertEquals(10, DataParser.valueOf((byte) 0xA, (byte) 0));
			Assertions.assertEquals(50, DataParser.valueOf((byte) 0x32, (byte) 0));
			// высший байт сдвигается на 8
			Assertions.assertEquals(256, DataParser.valueOf((byte) 0, (byte) 1));
		}

		@Test
		@DisplayName("знаковое значение через старший бит")
		public void handlesHighBit() {
			// (-35 << 8) | 125 = -8960 | 125 = -8835
			Assertions.assertEquals(-8835, DataParser.valueOf((byte) 125, (byte) -35));
		}

		@Test
		@DisplayName("STOP_BYTES согласован с valueOf(-35, 125)")
		public void stopBytesConstant() {
			Assertions.assertEquals(STOP_CODE, DataParser.STOP_BYTES);
		}

		@Test
		@DisplayName("коды 1..7 дают шаги 0.5, 1.0, 2.0, 5.0, 15.0, 30.0, 60.0")
		public void knownCodesReturnExpectedSteps() throws DataParseException {
			Assertions.assertEquals(0.5, DataParser.timeStepOf(1), 1e-9);
			Assertions.assertEquals(1.0, DataParser.timeStepOf(2), 1e-9);
			Assertions.assertEquals(2.0, DataParser.timeStepOf(3), 1e-9);
			Assertions.assertEquals(5.0, DataParser.timeStepOf(4), 1e-9);
			Assertions.assertEquals(15.0, DataParser.timeStepOf(5), 1e-9);
			Assertions.assertEquals(30.0, DataParser.timeStepOf(6), 1e-9);
			Assertions.assertEquals(60.0, DataParser.timeStepOf(7), 1e-9);
		}

		@Test
		@DisplayName("коды вне диапазона 1..7 бросают DataParseException")
		public void unknownTimeStepCodeThrowsException() {
			Assertions.assertThrows(DataParseException.class, () -> DataParser.timeStepOf(0));
			Assertions.assertThrows(DataParseException.class, () -> DataParser.timeStepOf(8));
			Assertions.assertThrows(DataParseException.class, () -> DataParser.timeStepOf(-1));
		}

		@Test
		@DisplayName("коды 1..5 дают ключи локализации типов ТЦ")
		public void knownCodesReturnLocalizationKeys() throws DataParseException {
			Assertions.assertEquals("types.l", DataParser.tcTypeOf(1));
			Assertions.assertEquals("types.k", DataParser.tcTypeOf(2));
			Assertions.assertEquals("types.b", DataParser.tcTypeOf(3));
			Assertions.assertEquals("types.s", DataParser.tcTypeOf(4));
			Assertions.assertEquals("types.unknown", DataParser.tcTypeOf(5));
		}

		@Test
		@DisplayName("коды вне диапазона 1..5 бросают DataParseException")
		public void unknownTcTypeCodeThrowsException() {
			Assertions.assertThrows(DataParseException.class, () -> DataParser.tcTypeOf(0));
			Assertions.assertThrows(DataParseException.class, () -> DataParser.tcTypeOf(6));
			Assertions.assertThrows(DataParseException.class, () -> DataParser.tcTypeOf(-3));
		}

		@Test
		@DisplayName("корректный пакет: метаданные + пустой список значений")
		public void parsesMetadataWithNoValues() throws DataParseException {
			TemperatureRecord record = DataParser.parseRecordFromBytes(
					packet(1, 1, 1, 1, 1, 1, STOP_CODE));

			Assertions.assertEquals(0.5, record.getTimeStep(), 1e-9);
			Assertions.assertEquals("types.l", record.getTcType());
			Assertions.assertEquals(0, record.getPointsCount());
		}

		@Test
		@DisplayName("метаданные времени попадают в timeStamp (год = текущий)")
		public void mapsMetadataToTimestamp() throws DataParseException {
			TemperatureRecord record = DataParser.parseRecordFromBytes(
					packet(5, 3, 25, 14, 30, 2, STOP_CODE));

			Assertions.assertEquals(15.0, record.getTimeStep(), 1e-9);
			Assertions.assertEquals("types.k", record.getTcType());
			Assertions.assertEquals(3, record.getTimeStamp().getMonthValue());
			Assertions.assertEquals(25, record.getTimeStamp().getDayOfMonth());
			Assertions.assertEquals(14, record.getTimeStamp().getHour());
			Assertions.assertEquals(30, record.getTimeStamp().getMinute());
		}

		@Test
		@DisplayName("пустой файл (length <= 9) даёт пустую запись без исключения")
		public void shortFileReturnsEmptyRecord() throws DataParseException {
			byte[] data = {(byte) 22, (byte) -125, 0, 0, 0, 0, 0, 0, 0}; // length 9

			TemperatureRecord record = DataParser.parseRecordFromBytes(data);

			Assertions.assertTrue(record.getPoints().isEmpty());
			Assertions.assertEquals(0.0, record.getTimeStep(), 1e-9);
		}

		@Test
		@DisplayName("пустой файл (байты шага = -1, -1) даёт пустую запись")
		public void emptyFileMarkerReturnsEmptyRecord() throws DataParseException {
			byte[] data = new byte[10];
			data[0] = (byte) 22;
			data[1] = (byte) -125;
			data[8] = -1; // верхний байт timeStep
			data[9] = -1; // нижний байт month

			TemperatureRecord record = DataParser.parseRecordFromBytes(data);

			Assertions.assertTrue(record.getPoints().isEmpty());
			Assertions.assertEquals(0.0, record.getTimeStep(), 1e-9);
		}

		@Test
		@DisplayName("null и массив короче заголовка бросают DataParseException")
		public void nullAndTooShortThrowException() {
			Assertions.assertThrows(DataParseException.class, () -> DataParser.parseRecordFromBytes(null));
			Assertions.assertThrows(DataParseException.class, () -> DataParser.parseRecordFromBytes(new byte[] {22}));
			Assertions.assertThrows(DataParseException.class, () -> DataParser.parseRecordFromBytes(new byte[0]));
		}

		@Test
		@DisplayName("неверный заголовок бросает DataParseException")
		public void badHeaderThrowsException() {
			byte[] data = {0, 0, 1, 2, 3};
			Assertions.assertThrows(DataParseException.class, () -> DataParser.parseRecordFromBytes(data));
		}

		@Test
		@DisplayName("битый код шага (metadata) бросает DataParseException")
		public void badTimeStepCodeThrowsException() {
			// timeStep code = 9 (вне 1..7)
			Assertions.assertThrows(DataParseException.class,
					() -> DataParser.parseRecordFromBytes(packet(9, 1, 1, 1, 1, 1, STOP_CODE)));
		}

		@Test
		@DisplayName("битый код типа ТЦ бросает DataParseException")
		public void badTcCodeThrowsException() {
			Assertions.assertThrows(DataParseException.class,
					() -> DataParser.parseRecordFromBytes(packet(1, 1, 1, 1, 1, 0, STOP_CODE)));
		}

		@Test
		@DisplayName("значения читаются до STOP_BYTES, масштаб /10")
		public void readsValuesBeforeStopBytes() throws DataParseException {
			TemperatureRecord record = DataParser.parseRecordFromBytes(
					packet(1, 1, 1, 1, 1, 1, 1250, 1260, STOP_CODE));

			Assertions.assertEquals(2, record.getPointsCount());
			Assertions.assertEquals(125.0, record.getPoints().get(0), 1e-9);
			Assertions.assertEquals(126.0, record.getPoints().get(1), 1e-9);
		}

		@Test
		@DisplayName("значения после STOP_BYTES игнорируются")
		public void ignoresValuesAfterStopBytes() throws DataParseException {
			TemperatureRecord record = DataParser.parseRecordFromBytes(
					packet(1, 1, 1, 1, 1, 1, 1250, STOP_CODE, 9999));

			Assertions.assertEquals(1, record.getPointsCount());
			Assertions.assertEquals(125.0, record.getPoints().get(0), 1e-9);
		}

		@Test
		@DisplayName("id из парсера = 0 (его назначает читатель устройства)")
		public void parserLeavesZeroId() throws DataParseException {
			TemperatureRecord record = DataParser.parseRecordFromBytes(
					packet(1, 1, 1, 1, 1, 1, STOP_CODE));

			Assertions.assertEquals(0, record.getId());
		}


		@Test
		@DisplayName("null и короткий массив (<= 7) дают пустой список")
		public void nullAndShortReturnEmpty() {
			Assertions.assertTrue(DataParser.parseValues(null).isEmpty());
			Assertions.assertTrue(DataParser.parseValues(new byte[5]).isEmpty());
			Assertions.assertTrue(DataParser.parseValues(new byte[7]).isEmpty());
		}

		@Test
		@DisplayName("читает значения с offset 7 до STOP_BYTES")
		public void readsUntilStopBytes() {
			List<Double> values = DataParser.parseValues(valuesOnlyPacket(1250, STOP_CODE));

			Assertions.assertEquals(1, values.size());
			Assertions.assertEquals(125.0, values.get(0), 1e-9);
		}

		@Test
		@DisplayName("нечётный остаток байта в конце отбрасывается")
		public void ignoresTrailingOddByte() {
			byte[] data = valuesOnlyPacket(1250, 1260);
			byte[] withTrailing = new byte[data.length + 1];
			System.arraycopy(data, 0, withTrailing, 0, data.length);

			List<Double> values = DataParser.parseValues(withTrailing);

			Assertions.assertEquals(2, values.size());
			Assertions.assertEquals(126.0, values.get(1), 1e-9);
		}


		@Test
		@DisplayName("пустой и null-вход бросают DataParseException")
		public void emptyAndNullThrowException() {
			Assertions.assertThrows(DataParseException.class, () -> DataParser.parseRecordFromString(null));
			Assertions.assertThrows(DataParseException.class, () -> DataParser.parseRecordFromString(""));
			Assertions.assertThrows(DataParseException.class, () -> DataParser.parseRecordFromString("   "));
		}

		@Test
		@DisplayName("вход без чисел бросает DataParseException")
		public void noNumbersThrowsException() {
			Assertions.assertThrows(DataParseException.class, () -> DataParser.parseRecordFromString("abc def"));
		}

		@Test
		@DisplayName("масштаб /10: '125' -> 12.5")
		public void scalesByTen() throws DataParseException {
			TemperatureRecord record = DataParser.parseRecordFromString("125");

			Assertions.assertEquals(1, record.getPointsCount());
			Assertions.assertEquals(12.5, record.getPoints().get(0), 1e-9);
		}

		@Test
		@DisplayName("несколько чисел через пробел")
		public void parsesMultipleNumbers() throws DataParseException {
			TemperatureRecord record = DataParser.parseRecordFromString("125 250 375");

			Assertions.assertEquals(3, record.getPointsCount());
			Assertions.assertEquals(12.5, record.getPoints().get(0), 1e-9);
			Assertions.assertEquals(25.0, record.getPoints().get(1), 1e-9);
			Assertions.assertEquals(37.5, record.getPoints().get(2), 1e-9);
		}

		@Test
		@DisplayName("запятая удаляется, числа склеиваются в одно значение")
		public void stripsCommas() throws DataParseException {
			// "125,250" -> "125250" -> 12525.0 (запятая — разделитель тысяч, не значения)
			TemperatureRecord record = DataParser.parseRecordFromString("125,250");

			Assertions.assertEquals(1, record.getPointsCount());
			Assertions.assertEquals(12525.0, record.getPoints().get(0), 1e-9);
		}

		@Test
		@DisplayName("переводы строк работают как разделители значений")
		public void handlesNewlines() throws DataParseException {
			TemperatureRecord record = DataParser.parseRecordFromString("125\n250\r\n375");

			Assertions.	assertEquals(3, record.getPointsCount());
		}

		@Test
		@DisplayName("ручной ввод использует дефолтный шаг 15.0 и id=0")
		public void manualInputDefaults() throws DataParseException {
			TemperatureRecord record = DataParser.parseRecordFromString("100 200");

			Assertions.assertEquals(15.0, record.getTimeStep(), 1e-9);
			Assertions.assertEquals(0, record.getId());
			Assertions.assertEquals("types.unknown", record.getTcType());
		}



		@Test
		@DisplayName("повторный разбор одной строки идемпотентен")
		public void functionsArePure() throws DataParseException {
			String input = "125 250";

			TemperatureRecord r1 = DataParser.parseRecordFromString(input);
			TemperatureRecord r2 = DataParser.parseRecordFromString(input);

			Assertions.assertEquals(r1.getPointsCount(), r2.getPointsCount());
			Assertions.assertEquals(r1.getPoints().get(0), r2.getPoints().get(0), 1e-9);
			Assertions.assertEquals(r1.getPoints().get(1), r2.getPoints().get(1), 1e-9);
			Assertions.assertEquals(r1.getTimeStep(), r2.getTimeStep(), 1e-9);
		}

		@Test
		@DisplayName("разбор не мутирует исходный байтовый массив")
		public void doesNotMutateInputBytes() throws DataParseException {
			byte[] data = packet(1, 1, 1, 1, 1, 1, 1250, STOP_CODE);
			byte[] copy = data.clone();

			DataParser.parseRecordFromBytes(data);

			Assertions.assertEquals(copy.length, data.length);
			for (int i = 0; i < data.length; i++) {
				Assertions.assertEquals(copy[i], data[i]);
			}
		}

	// ==================== parseValuesFromDump ====================

		@Test
		@DisplayName("dump: положительные значения построчно")
		public void dumpPositiveValues() {
			String text = "46.7\r\n44.0\r\n46.7\r\n";
			List<Double> values = DataParser.parseValuesFromDump(text);
			Assertions.assertEquals(3, values.size());
			Assertions.assertEquals(46.7, values.get(0), 1e-9);
			Assertions.assertEquals(44.0, values.get(1), 1e-9);
			Assertions.assertEquals(46.7, values.get(2), 1e-9);
		}

		@Test
		@DisplayName("dump: отрицательные значения сохраняют знак")
		public void dumpNegativeValues() {
			String text = "-123.4\n-0.5\n46.7\n";
			List<Double> values = DataParser.parseValuesFromDump(text);
			Assertions.assertEquals(3, values.size());
			Assertions.assertEquals(-123.4, values.get(0), 1e-9);
			Assertions.assertEquals(-0.5, values.get(1), 1e-9);
			Assertions.assertEquals(46.7, values.get(2), 1e-9);
		}

		@Test
		@DisplayName("dump: целые числа без дробной части")
		public void dumpIntegerValues() {
			String text = "0\n100\n-50\n";
			List<Double> values = DataParser.parseValuesFromDump(text);
			Assertions.assertEquals(3, values.size());
			Assertions.assertEquals(0.0, values.get(0), 1e-9);
			Assertions.assertEquals(100.0, values.get(1), 1e-9);
			Assertions.assertEquals(-50.0, values.get(2), 1e-9);
		}

		@Test
		@DisplayName("dump: пустой текст -> пустой список")
		public void dumpEmptyText() {
			Assertions.assertTrue(DataParser.parseValuesFromDump(null).isEmpty());
			Assertions.assertTrue(DataParser.parseValuesFromDump("").isEmpty());
			Assertions.assertTrue(DataParser.parseValuesFromDump("   \n\n  ").isEmpty());
		}

		@Test
		@DisplayName("dump: пустые строки и мусор пропускаются")
		public void dumpSkipsBlankAndGarbage() {
			String text = "46.7\n\n# comment\nnot_a_number\n-12.5\n";
			List<Double> values = DataParser.parseValuesFromDump(text);
			Assertions.assertEquals(2, values.size());
			Assertions.assertEquals(46.7, values.get(0), 1e-9);
			Assertions.assertEquals(-12.5, values.get(1), 1e-9);
		}

		@Test
		@DisplayName("dump: round-trip через String.valueOf")
		public void dumpRoundTrip() {
			List<Double> original = new ArrayList<Double>();
			original.add(46.7);
			original.add(-123.4);
			original.add(0.0);
			original.add(1000.0);

			StringBuilder sb = new StringBuilder();
			for (double v : original) {
				sb.append(v).append('\n');
			}

			List<Double> parsed = DataParser.parseValuesFromDump(sb.toString());
			Assertions.assertEquals(original.size(), parsed.size());
			for (int i = 0; i < original.size(); i++) {
				Assertions.assertEquals(original.get(i), parsed.get(i), 1e-9);
			}
		}

}
