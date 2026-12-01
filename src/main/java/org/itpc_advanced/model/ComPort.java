package org.itpc_advanced.model;

import jssc.SerialPort;
import jssc.SerialPortException;

/**
 * COM-порт устройства: обёртка JSSC с гарантированным закрытием.
 * Создаётся локально в SerialDeviceReader (try-with-resources), статикой не владеет.
 */
public class ComPort extends SerialPort implements AutoCloseable {

	public ComPort(String portName) {
		super(portName);
	}

	/**
	 * Открытие порта с параметрами связи.
	 */
	public void open(int baudRate, int dataBits, int stopBits, int parity) throws SerialPortException {
		this.openPort();
		this.setParams(baudRate, dataBits, stopBits, parity);
	}

	@Override
	public void close() {
		try {
			if(isOpened()) {
				this.removeEventListener();
				closePort();
			}
		} catch (SerialPortException e) {
			e.printStackTrace();
		}
	}

}
