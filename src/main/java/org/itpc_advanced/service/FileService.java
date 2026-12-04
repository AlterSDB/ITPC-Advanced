package org.itpc_advanced.service;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.itpc_advanced.model.TemperatureRecord;

import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * Файловые операции: чтение/запись текста, дампы сессий, FileChooser.
 * Единственный слой, работающий с диском.
 */
public final class FileService {

	/** Каталог дампов относительно приложения. */
	private static final String RECORDS_DIR = "records";

	/** Префикс каталога одной сессии. */
	private static final String SESSION_PREFIX = "rec_";

	/** Имя файла-манифеста внутри каталога сессии. */
	private static final String MANIFEST_NAME = "manifest.txt";

	/** ISO-формат для сериализации timeStamp в манифест. */
	private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

	/** Шаблон имени каталога сессии: rec_DD-MM-YYYY_HH-MM-SS. */
	private static final DateTimeFormatter DUMP_DIR_FORMAT =
			DateTimeFormatter.ofPattern("dd-MM-yyyy_HH-mm-ss");

	private FileService() {
	}

	// ==================== ЧТЕНИЕ/ЗАПИСЬ ТЕКСТА ====================

	/**
	 * Построчное чтение текстового файла (UTF-8).
	 */
	public static List<String> readLines(File file) {
		List<String> lines = new ArrayList<String>();
		if (file == null || !file.exists()) {
			return lines;
		}

		java.io.BufferedReader reader = null;
		try {
			reader = new java.io.BufferedReader(
					new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8));
			String line;
			while ((line = reader.readLine()) != null) {
				lines.add(line);
			}
		} catch (IOException e) {
			System.err.println("Could not read " + file.getAbsolutePath() + ": " + e.getMessage());
		} finally {
			closeQuietly(reader);
		}

		return lines;
	}

	/**
	 * Запись текста в файл (UTF-8).
	 */
	public static void saveText(File file, String content) {
		if (file == null || content == null) {
			return;
		}

		Writer writer = null;
		try {
			writer = new BufferedWriter(
					new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8));
			writer.write(content);
		} catch (IOException e) {
			System.err.println("Could not write " + file.getAbsolutePath() + ": " + e.getMessage());
		} finally {
			closeQuietly(writer);
		}
	}

	/**
	 * Сохранение выбранной записи (отчёт) в выбранный файл.
	 */
	public static void saveReport(TemperatureRecord record, File target) {
		if (record == null || target == null) {
			return;
		}

		saveText(target, ReportBuilder.buildPlainTextReport(record));
	}

	// ==================== ДАМП СЕССИИ ====================

	/**
	 * Каталог для дампа по текущей дате: records/rec_DD-MM-YYYY_HH-MM-SS.
	 * При коллизии (два скана в одну секунду) добавляется суффикс _2, _3...
	 */
	public static File defaultDumpDirectory() {
		String name = SESSION_PREFIX + LocalDateTime.now().format(DUMP_DIR_FORMAT);
		File base = new File(RECORDS_DIR, name);
		if (!base.exists()) {
			return base;
		}

		for (int suffix = 2; suffix < 1000; suffix++) {
			File candidate = new File(RECORDS_DIR, name + "_" + suffix);
			if (!candidate.exists()) {
				return candidate;
			}
		}

		return base;
	}

	/**
	 * Сохраняет сессию: для каждой записи — fileN.txt (значения построчно,
	 * неотфильтрованные) и manifest.txt (метаданные).
	 *
	 * @param directory каталог сессии (будет создан, если не существует)
	 * @param records   записи скана (id = номер файла)
	 */
	public static void saveDump(File directory, List<TemperatureRecord> records) {
		if (directory == null || records == null || records.isEmpty()) {
			return;
		}

		if (!directory.exists() && !directory.mkdirs()) {
			System.err.println("[FileService] Could not create dump dir: " + directory.getAbsolutePath());
			return;
		}

		StringBuilder manifest = new StringBuilder();
		manifest.append("# Session dump").append(System.lineSeparator());
		manifest.append("file.count = ").append(records.size()).append(System.lineSeparator());

		for (int i = 0; i < records.size(); i++) {
			TemperatureRecord record = records.get(i);
			if (record == null) {
				continue;
			}

			int fileNumber = record.getId() > 0 ? record.getId() : i + 1;

			// Файл значений: по одному числу на строку (сырые, неотфильтрованные).
			File valuesFile = new File(directory, "file" + fileNumber + ".txt");
			saveText(valuesFile, buildDumpContent(record.getPoints()));

			// Манифест: метаданные для точного восстановления.
			String prefix = "file" + fileNumber + ".";
			manifest.append(prefix).append("timeStep = ").append(record.getTimeStep()).append(System.lineSeparator());
			manifest.append(prefix).append("tcType = ").append(record.getTcType()).append(System.lineSeparator());
			manifest.append(prefix).append("timeStamp = ")
					.append(record.getTimeStamp() == null ? "" : record.getTimeStamp().format(TS_FORMAT))
					.append(System.lineSeparator());
			manifest.append(prefix).append("points = ").append(record.getPointsCount()).append(System.lineSeparator());
		}

		saveText(new File(directory, MANIFEST_NAME), manifest.toString());
		System.out.println("[FileService] dump saved: " + directory.getAbsolutePath()
				+ " (" + records.size() + " files)");
	}

	/**
	 * Загружает сессию из каталога дампа. Возвращает список записей (id=1..8).
	 * Файл без содержимого или отсутствующий -> пустая запись (TemperatureRecord
	 * без точек). Манифест определяет метаданные; без манифеста — дефолты.
	 *
	 * @param directory каталог сессии (rec_...)
	 * @return записи, готовые для таблицы; пустой список если directory == null
	 */
	public static List<TemperatureRecord> loadDump(File directory) {
		List<TemperatureRecord> records = new ArrayList<TemperatureRecord>();
		if (directory == null || !directory.isDirectory()) {
			return records;
		}

		// Читаем манифест (если есть).
		Properties manifest = loadManifest(new File(directory, MANIFEST_NAME));

		// Определяем количество файлов: из манифеста или от 1 до 8.
		int count = 8;
		String countStr = manifest.getProperty("file.count");
		if (countStr != null) {
			try {
				count = Integer.parseInt(countStr.trim());
			} catch (NumberFormatException ignored) {
				// остаёмся на 8
			}
		}

		for (int n = 1; n <= count; n++) {
			String prefix = "file" + n + ".";

			// Метаданные из манифеста (или дефолты).
			double timeStep = parseDouble(manifest.getProperty(prefix + "timeStep"), 5.0);
			String tcType = manifest.getProperty(prefix + "tcType", "types.unknown");
			LocalDateTime timeStamp = parseTimeStamp(manifest.getProperty(prefix + "timeStamp"));

			// Значения из текстового файла.
			File valuesFile = new File(directory, "file" + n + ".txt");
			List<Double> points = parseDumpFile(valuesFile);

			TemperatureRecord record = new TemperatureRecord(n, new byte[] {}, tcType, timeStamp, timeStep, points);
			records.add(record);
		}

		System.out.println("[FileService] dump loaded: " + directory.getAbsolutePath()
				+ " (" + records.size() + " files)");
		return records;
	}

	/**
	 * DirectoryChooser: выбор папки с дампом. Начальная директория —
	 * records/ рядом с приложением; если нет — user.home.
	 *
	 * @param owner окно-владелец диалога (null для standalone)
	 * @return выбранный каталог или null (отмена)
	 */
	public static File chooseRecordsDirectory(Window owner) {
		DirectoryChooser chooser = new DirectoryChooser();
		chooser.setTitle("Open records folder");

		File recordsDir = new File(RECORDS_DIR);
		if (recordsDir.isDirectory()) {
			chooser.setInitialDirectory(recordsDir);
		} else {
			String home = System.getProperty("user.home");
			if (home != null) {
				chooser.setInitialDirectory(new File(home));
			}
		}

		return chooser.showDialog(owner);
	}

	// ==================== FILE CHOOSER (отчёт) ====================

	/**
	 * FileChooser на сохранение .txt.
	 */
	public static FileChooser createSaveChooser(String defaultFileName) {
		FileChooser chooser = new FileChooser();
		chooser.setTitle("Save");
		chooser.setInitialFileName(defaultFileName);
		chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text files (*.txt)", "*.txt"));
		return chooser;
	}

	/**
	 * Показывает диалог сохранения и возвращает выбранный файл либо null (отмена).
	 *
	 * @param owner окно-владелец диалога (null для standalone)
	 */
	public static File chooseSaveFile(String defaultFileName, Window owner) {
		return createSaveChooser(defaultFileName).showSaveDialog(owner);
	}

	// ==================== ХЕЛПЕРЫ ====================

	/**
	 * Список значений -> текст дампа: по одному числу на строку,
	 * формат String.valueOf(double) (точка, без экспоненты до 1e7).
	 */
	private static String buildDumpContent(List<Double> points) {
		if (points == null || points.isEmpty()) {
			return "";
		}

		StringBuilder sb = new StringBuilder(points.size() * 8);
		for (double value : points) {
			sb.append(value).append(System.lineSeparator());
		}
		return sb.toString();
	}

	/**
	 * Читает файл дампа и парсит через DataParser.parseValuesFromDump.
	 */
	private static List<Double> parseDumpFile(File file) {
		List<String> lines = readLines(file);
		if (lines.isEmpty()) {
			return new ArrayList<Double>();
		}
		StringBuilder sb = new StringBuilder(lines.size() * 8);
		for (String line : lines) {
			sb.append(line).append('\n');
		}
		return DataParser.parseValuesFromDump(sb.toString());
	}

	/**
	 * Читает manifest.txt как Properties.
	 */
	private static Properties loadManifest(File manifestFile) {
		Properties props = new Properties();
		if (manifestFile == null || !manifestFile.exists()) {
			return props;
		}

		InputStreamReader reader = null;
		try {
			reader = new InputStreamReader(new FileInputStream(manifestFile), StandardCharsets.UTF_8);
			props.load(reader);
		} catch (IOException e) {
			System.err.println("[FileService] manifest unreadable: " + e.getMessage());
		} finally {
			closeQuietly(reader);
		}
		return props;
	}

	private static double parseDouble(String raw, double fallback) {
		if (raw == null || raw.trim().isEmpty()) {
			return fallback;
		}
		try {
			return Double.parseDouble(raw.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static LocalDateTime parseTimeStamp(String raw) {
		if (raw == null || raw.trim().isEmpty()) {
			return LocalDateTime.now();
		}
		try {
			return LocalDateTime.parse(raw.trim(), TS_FORMAT);
		} catch (DateTimeParseException e) {
			return LocalDateTime.now();
		}
	}

	private static void closeQuietly(java.io.Closeable closeable) {
		if (closeable != null) {
			try {
				closeable.close();
			} catch (IOException ignored) {
				// не на чем
			}
		}
	}

}
