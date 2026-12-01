package org.itpc_advanced.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import jssc.SerialPortList;

/**
 * Перечисление доступных COM-портов (обёртка над JSSC — единственное
 * место, где слой model касается нативной библиотеки).
 */
public final class Ports {

	private Ports() {
	}

	/**
	 * Имена портов, доступных системе (COM1, COM2, ...).
	 */
	public static List<String> availablePorts() {
		return new ArrayList<>(Arrays.asList(SerialPortList.getPortNames()));
	}

	/**
	 * Порт по умолчанию (первый доступный либо COM1).
	 */
	public static String defaultPort() {
		if ( SerialPortList.getPortNames().length > 0 ) {
			return SerialPortList.getPortNames()[0];
		}
		else {
			return "COM1";
		}
	}

}
