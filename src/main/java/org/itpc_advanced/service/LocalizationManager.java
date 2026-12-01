package org.itpc_advanced.service;

import java.util.Locale;
import java.util.ResourceBundle;

import org.itpc_advanced.model.AppSettings;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.SimpleObjectProperty;

/**
 * Локализация строк UI. Экземпляр владеет AppSettings и передаётся
 * в ViewModel/контроллеры — никакой статики и синглтонов.
 * Старый аналог: LocalManager/LocalizationManager (синглтоны), здесь — DI.
 */
public class LocalizationManager {

	/** Базовое имя бандла ресурсов (local/lang_ru, local/lang_en). */
	private static final String BUNDLE_BASE = "local/lang";

	private final AppSettings settings;

	private final ObjectProperty<ResourceBundle> resources = new SimpleObjectProperty<ResourceBundle>();
	private final ObjectProperty<Locale> currentLocale = new SimpleObjectProperty<Locale>();

	public LocalizationManager(AppSettings settings) {
		this.settings = settings;
		setLocale(toLocale(settings.getLanguage()));
	}

	/**
	 * Меняет локаль, перезагружает бандл и сохраняет выбор в настройки.
	 */
	public void setLocale(Locale locale) {
		ResourceBundle bundle = ResourceBundle.getBundle(BUNDLE_BASE, locale);
		resources.set(bundle);
		currentLocale.set(locale);
		settings.setLanguage(locale.getLanguage());
	}

	/**
	 * Строка по ключу; при отсутствии ключа — "!key!" (заметно в UI).
	 */
	public String getString(String key) {
		ResourceBundle bundle = resources.get();
		if (bundle != null) {
			try {
				return bundle.getString(key);
			} catch (Exception e) {
				return "!" + key + "!";
			}
		}

		return key;
	}

	public ReadOnlyObjectProperty<ResourceBundle> resourceBundleProperty() {
		return resources;
	}

	public Locale getCurrentLocale() {
		return currentLocale.get();
	}

	public boolean isEnglish() {
		return Locale.ENGLISH.getLanguage().equals(currentLocale.get().getLanguage());
	}

	/**
	 * Переключает язык на противоположный (ru <-> en).
	 */
	public void toggleLanguage() {
		setLocale(isEnglish() ? Locale.forLanguageTag("ru") : Locale.ENGLISH);
	}

	/**
	 * "ru"/"en" -> Locale; всё, что не ru, считаем английским (как раньше).
	 */
	private static Locale toLocale(String language) {
		if (language != null && Locale.forLanguageTag("ru").getLanguage().equalsIgnoreCase(language.trim())) {
			return Locale.forLanguageTag("ru");
		}
		return Locale.ENGLISH;
	}

}
