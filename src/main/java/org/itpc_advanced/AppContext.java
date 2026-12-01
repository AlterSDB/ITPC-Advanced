package org.itpc_advanced;

import java.io.File;

import org.itpc_advanced.model.AppSettings;
import org.itpc_advanced.service.DemoDeviceReader;
import org.itpc_advanced.service.DeviceReader;
import org.itpc_advanced.service.FileSettingsStore;
import org.itpc_advanced.service.LocalizationBinder;
import org.itpc_advanced.service.LocalizationManager;
import org.itpc_advanced.service.SerialDeviceReader;
import org.itpc_advanced.service.SettingsStore;
import org.itpc_advanced.utils.Log;

/**
 * Композиционный корень (DI-lite, без библиотек).
 * Единственное место, где конкретные реализации встречаются:
 * здесь собираются настройки, логгер, локализация и DeviceReader.
 *
 * Инициализируется лениво: App.java неизменен и не вызывает init(),
 * поэтому первый вызов getInstance() собирает граф объектов сам.
 */
public final class AppContext {

	private static AppContext instance;

	private final AppSettings settings;
	private final SettingsStore settingsStore;
	private final LocalizationManager localization;
	private final LocalizationBinder binder;

	private AppContext() {
		// TODO: Log.init(new File("itpc.log"));
		settingsStore = new FileSettingsStore(new File("settings.ini"));
		settings = settingsStore.loadOrDefaults();
		localization = new LocalizationManager(settings);
		binder = new LocalizationBinder(localization);
	}

	public static synchronized AppContext getInstance() {
		if (instance == null) {
			instance = new AppContext();
		}
		return instance;
	}


	/**
	 * Фабрика читателя устройства: demo-режим или реальное железо.
	 * Новый экземпляр на каждый скан — состояния в читателе нет.
	 */
	public DeviceReader createDeviceReader() {
		return settings.isDemoMode() ? new DemoDeviceReader() : new SerialDeviceReader(settings);
	}

	public AppSettings getSettings() {
		return settings;
	}

	public SettingsStore getSettingsStore() {
		return settingsStore;
	}

	public LocalizationManager getLocalization() {
		return localization;
	}

	public LocalizationBinder getBinder() {
		return binder;
	}

	/**
	 * Сохранение настроек на диск (после окна настроек).
	 */
	public void persistSettings() {
		settingsStore.save(settings);
	}

}
