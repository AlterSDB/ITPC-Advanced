package org.itpc_advanced.service;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.StringProperty;

/**
 * Привязка свойств текста к локализованным строкам.
 * Не статический: экземпляр содержит LocalizationManager из AppContext.
 * При смене локали связанные свойства пересчитываются автоматически
 * (через resourceBundleProperty как invalidation-стоп).
 */
public class LocalizationBinder {

	private final LocalizationManager localization;

	public LocalizationBinder(LocalizationManager localization) {
		this.localization = localization;
	}

	/**
	 * Привязывает text к строке по key (Bindings.createStringBinding).
	 */
	public void bindText(StringProperty text, String key) {
		if (text == null) {
			return;
		}

		StringBinding binding = Bindings.createStringBinding(
				() -> localization.getString(key),
				localization.resourceBundleProperty());
		text.bind(binding);
	}
	
	public void bindText(ObjectProperty<String> text, String key) {
		if (text == null) {
			return;
		}

		StringBinding binding = Bindings.createStringBinding(
				() -> localization.getString(key),
				localization.resourceBundleProperty());
		text.bind(binding);
		
	}

	/**
	 * Разрывает привязку.
	 */
	public void unbindText(StringProperty text) {
		if (text != null) {
			text.unbind();
		}
	}

	/**
	 * Разовое получение локализованной строки.
	 */
	public String tr(String key) {
		return localization.getString(key);
	}

}
