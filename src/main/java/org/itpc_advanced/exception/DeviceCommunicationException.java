package org.itpc_advanced.exception;

/**
 * Исключение ошибок обмена данными с устройством (COM-порт).
 */
public class DeviceCommunicationException extends Exception {

	private static final long serialVersionUID = 1L;

	public DeviceCommunicationException() {
		super();
	}

	public DeviceCommunicationException(String message) {
		super(message);
	}

	public DeviceCommunicationException(String message, Throwable cause) {
		super(message, cause);
	}

	public DeviceCommunicationException(Throwable cause) {
		super(cause);
	}

}
