package org.itpc_advanced.service;

import java.util.function.UnaryOperator;

import javafx.scene.control.TextFormatter;
import javafx.util.converter.DefaultStringConverter;

/**
 * Фабрика TextFormatter'ов для полей ввода.
 */
public final class TextFormatterFactory {

	private TextFormatterFactory() {
	}

	/**
	 * Разрешает только цифры, максимум maxDigits символов.
	 */
	public static TextFormatter<String> onlyDigits(int maxDigits) {
		return byPattern("\\d*", maxDigits);
	}

	/**
	 * Разрешает знаковые числа с десятичной точкой.
	 */
	public static TextFormatter<String> onlySignedNumbers(int maxDigits) {
		return byPattern("-?\\d*(\\.\\d*)?", maxDigits);
	}

	/**
	 * Универсальный форматтер по регулярному выражению.
	 */
	public static TextFormatter<String> byPattern(String regex, int maxLength) {
		UnaryOperator<TextFormatter.Change> filter = change -> {
			String controlText = change.getControlText();
			String text = change.getText();

			// Пустая вставка (удаление/перемещение каретки) проходит всегда.
			if (text == null || text.isEmpty()) {
				return change;
			}

			// Собираем строку "как после вставки" и проверяем целиком,
			// чтобы фильтр не зависел от позиции каретки.
			StringBuilder candidate = new StringBuilder(controlText);
			candidate.replace(change.getRangeStart(), change.getRangeEnd(), text);
			String result = candidate.toString();

			if (result.length() > maxLength || !result.matches(regex)) {
				return null; // отклонить изменение
			}

			return change;
		};

		// DefaultStringConverter сохраняет поведение "пусто = пустая строка",
		// чтобы биндинги к StringProperty не падали на null.
		return new TextFormatter<String>(new DefaultStringConverter(), "", filter);
	}

}
