package org.itpc_advanced.service;

/**
 * Политика проверки числового пользовательского ввода
 * (смещение, целевая температура, поля настроек).
 * Вынесена из ViewModel, чтобы валидацию можно было тестировать отдельно.
 */
public final class NumericInputPolicy {

	/** Максимум символов в числовом поле. */
	private static final int MAX_LENGTH = 6;

	/** Целое со знаком: -12, 0, 350. */
	private static final String SIGNED_INTEGER_PATTERN = "-?\\d+";

	/** Число с десятичной точкой: -1.5, 0.0, 120. */
	private static final String DECIMAL_PATTERN = "-?\\d+(\\.\\d+)?";

	private NumericInputPolicy() {
	}

	/**
	 * Допустимо ли значение как целое со знаком.
	 */
	public static boolean isSignedInteger(String input) {
		return isWithinLength(input) && input.trim().matches(SIGNED_INTEGER_PATTERN);
	}

	/**
	 * Допустимо ли значение как число с десятичной точкой.
	 */
	public static boolean isDecimal(String input) {
		return isWithinLength(input) && input.trim().matches(DECIMAL_PATTERN);
	}

	/**
	 * Разрешён ли символ при посимвольном вводе (для TextFormatter).
	 *
	 * @param controlText  текст ДО вставки
	 * @param insertedText вставляемый фрагмент
	 */
	public static boolean isControlCharAllowed(String controlText, String insertedText) {
		if (insertedText == null || insertedText.isEmpty()) {
			return true; // удаление/выделение
		}

		String candidate = (controlText == null ? "" : controlText) + insertedText;
		return candidate.length() <= MAX_LENGTH && candidate.matches("-?\\d*(\\.\\d*)?");
	}

	/**
	 * Парсинг с фолбэком: некорректный ввод -> defaultValue.
	 */
	public static double parseOrDefault(String input, double defaultValue) {
		if (!isDecimal(input)) {
			return defaultValue;
		}

		try {
			return Double.parseDouble(input.trim());
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}

	private static boolean isWithinLength(String input) {
		if (input == null) {
			return false;
		}

		String trimmed = input.trim();
		return !trimmed.isEmpty() && trimmed.length() <= MAX_LENGTH;
	}

}
