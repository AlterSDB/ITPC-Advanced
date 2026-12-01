package org.itpc_advanced.exception;

/**
 * Ошибка формата данных: битый пакет устройства или некорректный ручной ввод.
 */
public class DataParseException extends Exception {

	private static final long serialVersionUID = 1L;

	public DataParseException() {
		super();
	}

	public DataParseException(String message) {
		super(message);
	}

	public DataParseException(String message, Throwable cause) {
		super(message, cause);
	}

}
