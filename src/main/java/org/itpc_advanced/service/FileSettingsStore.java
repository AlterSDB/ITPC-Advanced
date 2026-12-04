package org.itpc_advanced.service;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import org.itpc_advanced.model.AppSettings;

/**
 * Настройки в ini-файле рядом с приложением (формат "key = value",
 * совместим со старым settings.ini: читаются и старые имена ключей
 * port / connectionTimeout). Битый файл или отсутствующие поля ->
 * значения по умолчанию из AppSettings.
 */
public class FileSettingsStore implements SettingsStore {

	private final File file;

	public FileSettingsStore(File file) {
		this.file = file;
	}

	@Override
	public AppSettings loadOrDefaults() {
		AppSettings settings = new AppSettings();

		if (file == null || !file.exists()) {
			return settings;
		}

		Properties properties = new Properties();
		InputStreamReader reader = null;
		try {
			reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8);
			properties.load(reader);
		} catch (IOException e) {
			// Нечитаемый файл — остаёмся на дефолтах.
			return settings;
		} finally {
			closeQuietly(reader);
		}

		// Старый ini допускает пробелы вокруг '='; Properties их не всегда
		// приводит одинаково, поэтому каждое значение чистим и парсим с защитой.
		String port = get(properties, "portName", "port");
		if (port != null) {
			settings.setPortName(port);
		}

		Integer baudRate = getInt(properties, "baudRate");
		if (baudRate != null) {
			settings.setBaudRate(baudRate);
		}

		Boolean demoMode = getBoolean(properties, "demoMode");
		if (demoMode != null) {
			settings.setDemoMode(demoMode);
		}

		Boolean shuffleValues = getBoolean(properties, "shuffleValues");
		if (shuffleValues != null) {
			settings.setShuffleValues(shuffleValues);
		}

		Double maxDeviation = getDouble(properties, "maxDeviation");
		if (maxDeviation != null) {
			settings.setMaxDeviation(maxDeviation);
		}

		Integer connectionTimeout = getInt(properties, "connectionTimeoutMs", "connectionTimeout");
		if (connectionTimeout != null) {
			settings.setConnectionTimeoutMs(connectionTimeout);
		}

		Integer scanTimeout = getInt(properties, "scanTimeoutMs");
		if (scanTimeout != null) {
			settings.setScanTimeoutMs(scanTimeout);
		}

		String language = get(properties, "language");
		if (language != null) {
			settings.setLanguage(language);
		}

		Boolean dumpSessions = getBoolean(properties, "dumpSessions");
		if (dumpSessions != null) {
			settings.setDumpSessions(dumpSessions);
		}

		return settings;
	}

	@Override
	public void save(AppSettings settings) {
		if (file == null || settings == null) {
			return;
		}

		Writer writer = null;
		try {
			writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8);
			writer.write("# ITPC Advanced settings" + System.lineSeparator());
			writer.write("portName = " + settings.getPortName() + System.lineSeparator());
			writer.write("baudRate = " + settings.getBaudRate() + System.lineSeparator());
			writer.write("demoMode = " + settings.isDemoMode() + System.lineSeparator());
			writer.write("shuffleValues = " + settings.isShuffleValues() + System.lineSeparator());
			writer.write("maxDeviation = " + settings.getMaxDeviation() + System.lineSeparator());
			writer.write("connectionTimeoutMs = " + settings.getConnectionTimeoutMs() + System.lineSeparator());
			writer.write("scanTimeoutMs = " + settings.getScanTimeoutMs() + System.lineSeparator());
			writer.write("language = " + settings.getLanguage() + System.lineSeparator());
			writer.write("dumpSessions = " + settings.isDumpSessions() + System.lineSeparator());
		} catch (IOException e) {
			System.err.println("Could not save settings to " + file.getAbsolutePath() + ": " + e.getMessage());
		} finally {
			closeQuietly(writer);
		}
	}

	/**
	 * Значение по первому непустому ключу (поддержка старых имён), trim; null если нет.
	 */
	private static String get(Properties properties, String... keys) {
		for (String key : keys) {
			String value = properties.getProperty(key);
			if (value != null && !value.trim().isEmpty()) {
				return value.trim();
			}
		}
		return null;
	}

	private static Integer getInt(Properties properties, String... keys) {
		String value = get(properties, keys);
		if (value == null) {
			return null;
		}
		try {
			return Integer.valueOf(Integer.parseInt(value));
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Double getDouble(Properties properties, String... keys) {
		String value = get(properties, keys);
		if (value == null) {
			return null;
		}
		try {
			return Double.valueOf(Double.parseDouble(value.replace(",", ".")));
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Boolean getBoolean(Properties properties, String... keys) {
		String value = get(properties, keys);
		if (value == null) {
			return null;
		}
		if ("true".equalsIgnoreCase(value)) {
			return Boolean.TRUE;
		}
		if ("false".equalsIgnoreCase(value)) {
			return Boolean.FALSE;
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
