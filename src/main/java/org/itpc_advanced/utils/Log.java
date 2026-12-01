package org.itpc_advanced.utils;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Единая точка логирования. Заменяет e.printStackTrace() из всей кодовой базы:
 * стектрейсы пишутся в файл, в консоль — только в debug-режиме.
 */
public final class Log {

	private static PrintWriter writer;
	private static boolean debug = false;

	private Log() {
	}

	/**
	 * Инициализация лог-файла (вызывается из AppContext).
	 */
	public static void init(File logFile) {
		// TODO: new PrintWriter(new FileWriter(logFile, true))
	}

	/**
	 * Печатать ли сообщения в stdout/stderr.
	 */
	public static void setDebug(boolean debugMode) {
		debug = debugMode;
	}

	public static void info(String message) {
		// TODO
	}

	public static void warn(String message) {
		// TODO
	}

	/**
	 * Ошибка с исключением: полный стектрейс — в файл.
	 */
	public static void error(String message, Throwable cause) {
		// TODO
	}

	public static void error(String message) {
		// TODO
	}

	public static void close() {
		// TODO: flush + close
	}

}
