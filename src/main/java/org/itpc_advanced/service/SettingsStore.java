package org.itpc_advanced.service;

import org.itpc_advanced.model.AppSettings;

/**
 * Хранилище настроек (интерфейт, чтобы подменять заглушкой в тестах).
 */
public interface SettingsStore {

	/**
	 * Читает настройки; при отсутствии/повреждении файла — значения по умолчанию.
	 */
	AppSettings loadOrDefaults();

	/**
	 * Сохраняет настройки.
	 */
	void save(AppSettings settings);

}
