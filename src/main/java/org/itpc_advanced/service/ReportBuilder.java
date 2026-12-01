package org.itpc_advanced.service;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.itpc_advanced.AppContext;
import org.itpc_advanced.model.TemperatureRecord;
import org.itpc_advanced.model.TemperatureStats;

import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

/**
 * Отчёты: буфер обмена (текст + HTML), конвертация байтов в текст.
 * Десятичная точка заменяется на запятую — как в прежнем отчёте
 * (вставка в русские табличные редакторы).
 */
public final class ReportBuilder {

	private static final String TR_STYLE = "<tr style=\"height:22pt\">";
	private static final String TD_STYLE = "<td style=\"border-left:solid #000000 1pt;"
			+ "border-right:solid #000000 1pt; "
			+ "border-bottom:solid #000000 1pt;"
			+ "border-top:solid #000000 1pt;"
			+ "vertical-align:top;"
			+ "padding:5pt 5pt 5pt 5pt;"
			+ "overflow:hidden;"
			+ "overflow-wrap:break-word;\">";
	private static final String DIV_STYLE = "<div dir=\"ltr\" style=\"margin-left:0pt;\" align=\"center\">";

	private ReportBuilder() {
	}

	/**
	 * Полный отчёт в буфер обмена (plain text + HTML).
	 */
	public static void copyReportToClipboard(TemperatureRecord record) {
		if (record == null || record.getStats() == null) {
			return;
		}

		ClipboardContent content = new ClipboardContent();
		content.putString(buildPlainTextReport(record));
		content.putHtml(buildHtmlReport(record));
		Clipboard.getSystemClipboard().setContent(content);
	}

	/**
	 * Простой текст: значения построчно + summary.
	 */
	public static String buildPlainTextReport(TemperatureRecord record) {
		StringBuilder text = new StringBuilder();

		for (double value : getShuffledMax(record)) {
			text.append(value).append(System.lineSeparator());
		}
		for (double value : getShuffledMin(record)) {
			text.append(value).append(System.lineSeparator());
		}

		TemperatureStats stats = record.getStats();
		text.append(stats.getAverageMax()).append(System.lineSeparator());
		text.append(stats.getAverageMin()).append(System.lineSeparator());
		text.append(stats.getRelativeMax()).append(System.lineSeparator());
		text.append(stats.getRelativeMin()).append(System.lineSeparator());

		return toDecimalComma(text.toString());
	}

	/**
	 * HTML-таблица для вставки в офисные редакторы.
	 */
	public static String buildHtmlReport(TemperatureRecord record) {
		StringBuilder html = new StringBuilder();
		html.append("<table><tbody>");

		for (double value : getShuffledMax(record)) {
			html.append(TR_STYLE).append(TD_STYLE).append(DIV_STYLE).append(value).append("</div></td></tr>");
		}
		for (double value : getShuffledMin(record)) {
			html.append(TR_STYLE).append(TD_STYLE).append(DIV_STYLE).append(value).append("</div></td></tr>");
		}

		TemperatureStats stats = record.getStats();
		html.append(htmlRow(stats.getAverageMax()));
		html.append(htmlRow(stats.getAverageMin()));
		html.append(htmlRow(stats.getRelativeMax()));
		html.append(htmlRow(stats.getRelativeMin()));

		html.append("</tbody></table>");
		return toDecimalComma(html.toString());
	}

	/**
	 * Список точек -> текст для ручного ввода (построчно).
	 */
	public static String getTextFromValues(List<Double> values) {
		if (values == null || values.isEmpty()) {
			return "";
		}

		StringBuilder text = new StringBuilder();
		for (double value : values) {
			text.append(value).append(System.lineSeparator());
		}

		return text.toString();
	}

	/**
	 * Сырой пакет устройства -> построчный текст значений (для дампа).
	 */
	public static String bytesToValuesString(byte[] bytes) {
		StringBuilder text = new StringBuilder();
		if (bytes == null || bytes.length <= 7) {
			return text.toString();
		}

		ByteBuffer buffer = ByteBuffer.wrap(bytes);
		buffer.position(7);
		while (buffer.remaining() >= 2) {
			int value = DataParser.valueOf(buffer.get(), buffer.get());
			if (value == DataParser.STOP_BYTES) {
				break;
			}
			text.append(value).append(System.lineSeparator());
		}

		return text.toString();
	}

	/**
	 * Крайние группы для отчёта: копия + перемешивание, если включено в настройках.
	 */
	private static List<Double> getShuffledMax(TemperatureRecord record) {
		List<Double> values = new ArrayList<Double>(record.getStats().getMaxTemperaturePoints());
		if (AppContext.getInstance().getSettings().isShuffleValues()) {
			Collections.shuffle(values);
		}
		return values;
	}

	private static List<Double> getShuffledMin(TemperatureRecord record) {
		List<Double> values = new ArrayList<Double>(record.getStats().getMinTemperaturePoints());
		if (AppContext.getInstance().getSettings().isShuffleValues()) {
			Collections.shuffle(values);
		}
		return values;
	}

	private static String htmlRow(double value) {
		return TR_STYLE + TD_STYLE + DIV_STYLE + value + "</div></td></tr>";
	}

	private static String toDecimalComma(String value) {
		return value.replace(".", ",");
	}

}
