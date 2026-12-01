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
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.itpc_advanced.model.TemperatureRecord;

import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * Файловые операции: чтение/запись текста, дампы записей с устройства,
 * FileChooser. Единственный слой, работающий с диском.
 */
public final class FileService {

	private static final DateTimeFormatter DUMP_DIR_FORMAT = DateTimeFormatter.ofPattern("ddMMyy_HHmmss");

	private FileService() {
	}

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

	/**
	 * Дамп сырых байтов всех записей: каталог records_<дата>/ с file_1..file_8.
	 */
	public static void saveDump(Path directory, List<TemperatureRecord> records) {
		if (directory == null || records == null) {
			return;
		}

		File dir = directory.toFile();
		if (!dir.exists() && !dir.mkdirs()) {
			System.err.println("Could not create dump directory: " + dir.getAbsolutePath());
			return;
		}

		for (TemperatureRecord record : records) {
			byte[] raw = record.getRawFileBytes();
			if (raw == null || raw.length == 0) {
				continue;
			}

			File file = new File(dir, "file_" + record.getId() + ".txt");
			saveText(file, ReportBuilder.bytesToValuesString(raw));
		}
	}

	/**
	 * Каталог для дампа по текущей дате: records_ddMMyy_HHmmss.
	 */
	public static Path defaultDumpDirectory() {
		String name = "records_" + LocalDateTime.now().format(DUMP_DIR_FORMAT);
		return new File(name).toPath().toAbsolutePath();
	}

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
	 */
	public static File chooseSaveFile(String defaultFileName) {
		return createSaveChooser(defaultFileName).showSaveDialog(focusedWindow());
	}

	private static Window focusedWindow() {
		for (Window window : Window.getWindows()) {
			if (window.isFocused()) {
				return window;
			}
		}
		return null;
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
