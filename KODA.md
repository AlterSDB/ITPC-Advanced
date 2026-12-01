# KODA.md — Стандартные настройки

## 🛠 Стек технологий
- **Язык:** Java 8 (`maven.compiler.source/target = 1.8`)
- **Фреймворк:** JavaFX 11
- **Сборка:** Maven
- **Пакет:** `org.itpc_advanced`
- **Целевая ОС:** Windows XP (32/64-bit)

## 📁 Структура проекта
В репозитории два независимых Maven-проекта:
- `src/` + `pom.xml` — **legacy** (исходная версия, источник истины по протоколу устройства и фикстурам). Не редактировать без явной просьбы.
- `refactored/` + `refactored/pom.xml` — **активная разработка** (рефакторинг, сюда идут все изменения).

```
├── src/                              — LEGACY (не трогать)
├── refactored/                       — АКТИВНЫЙ проект
│   ├── pom.xml                       — отдельный POM (артефакт тот же: ITPC_Advanced)
│   └── src/
│       ├── main/
│       │   ├── java/org/itpc_advanced/
│       │   │   ├── App.java              — точка входа (JavaFX Application)
│       │   │   ├── AppContext.java       — композиционный корень (DI-lite, ленивый синглтон)
│       │   │   ├── exception/            — DataParseException, DeviceCommunicationException
│       │   │   ├── model/                — AppSettings, TemperatureRecord, TemperatureStats,
│       │   │   │                           Ports, ComPort, ComRequest, RecordsDatabase
│       │   │   ├── service/              — DataParser, DataProcessor, DeviceReader (+Serial/Demo),
│       │   │   │                           ScanService, FileSettingsStore, SettingsStore,
│       │   │   │                           LocalizationManager/Binder, ReportBuilder,
│       │   │   │                           FileService, NumericInputPolicy, TextFormatterFactory
│       │   │   ├── view/                 — LayoutController, InputController,
│       │   │   │                           OutputController, SettingsView, ChartMapper
│       │   │   ├── viewmodel/            — MainViewModel
│       │   │   └── utils/                — Log, VisualFX (оба намеренно не реализованы)
│       │   └── resources/
│       │       ├── fxml/                 — layout, input, output, settings
│       │       ├── styles/               — night_grey.css
│       │       ├── local/                — lang_ru.properties, lang_en.properties
│       │       ├── images/               — .png / .ico
│       │       └── version.properties
│       ├── test/java/org/itpc_advanced/service/
│       │   ├── DataProcessorTest.java    — 32 @Test
│       │   └── DataParserTest.java       — 30 @Test
│       └── META-INF/MANIFEST.MF
├── target/                           — артефакты сборки legacy
├── pom.xml                           — Maven-конфигурация legacy
└── LICENSE
```

## 🎯 Конвенции
- Пакет: `org.itpc_advanced`
- Классы — `UpperCamelCase`, методы и поля — `lowerCamelCase`
- **Отступы: ТАБЫ** (проверено по всему дереву — и в `src/`, и в `refactored/`; 4 пробелов нет ни в одном .java). Не «4 пробела», как утверждалось ранее.
- Кодировка исходников: UTF-8
- Совместимость: Java 8, Windows XP
- Архитектура `refactored/`: **никакого статического состояния** в читателях/сервисах; граф объектов собирает только `AppContext.getInstance()`. Тестуемые классы — чистые функции без состояния (`DataParser`, `DataProcessor`).
- `DataProcessor` НЕ импортирует JavaFX (возвращает `List<double[]>`/`double[]`; `XYChart.Data` строит `ChartMapper`).
- Логирование: `System.out.println("[ClassName] ...")` с префиксом класса (`utils/Log` намеренно не реализован).
- Java 8: никаких `var`, `List.of`, `Map.of`, text blocks; явно `new ArrayList<Double>()`.

## 📦 Сборка (Maven)
```bash
# legacy
mvn compile && mvn package

# refactored — все команды из папки refactored/
cd refactored
mvn clean package
```
Результат (оба проекта, POM идентичны по артефактам):
```
target/ITPC_Advanced-2.0.0b.jar       — приложение
target/libs/                          — JavaFX и прочие runtime-зависимости
target/native/win/                    — извлечённые .dll JavaFX (antrun)
target/ITPC Advanced.exe              — нативный EXE (Launch4j)
```

## 🧪 Тесты (только JUnit 5)
```bash
cd refactored
mvn -Punit-tests test
```
- Основная сборка сохраняет `maven.test.skip = true`; профиль `unit-tests` включает тесты,
  подтягивает `junit-jupiter-engine:5.10.2` и фиксирует `maven-surefire-plugin:3.5.4`
  (super-POM Maven 3.8.x даёт surefire 2.12.4, который не видит Jupiter — прогон
  завершился бы как «нет тестов»).  
- Первый прогон требует интернета (движок отсутствует в локальном `~/.m2`).  
- Тесты покрывают расчётный слой (`DataProcessorTest`, 32 @Test) и декодер
  (`DataParserTest`, 30 @Test). Mockito в проекте нет и не добавлять.

## ▶️ Запуск
```bash
mvn exec:java -Dexec.mainClass="org.itpc_advanced.App"
```
Или из IDE на Java 8 + JavaFX 11 (`--module-path target/libs --add-modules javafx.controls,javafx.fxml,javafx.graphics,javafx.media,javafx.base`).

## 🌍 Локализация
- `refactored/src/main/resources/local/lang_ru.properties` — русский
- `refactored/src/main/resources/local/lang_en.properties` — английский
- Формат: **ISO-8859-1, CRLF, `key = value`** (сырые байты кириллицы, не `\uXXXX`).
  Из-за этого `grep` без `-a` считает файлы бинарными и даёт ложные «no matches» —
  корректно: `tr -d '\r' < file | grep -a 'ключ'`.
- Наборы ключей ru/en идентичны (по 38 ключей), включая `types.l|k|b|s|unknown`;
  все ключи из вызовов `bindText`/`tr`/`types.*` объявлены в обоих файлах.
- Доступ: `AppContext.getInstance().getBinder().bindText(property, key)` / `.tr(key)`;
  смена локали пересобирает привязки через `resourceBundleProperty()`.

## 📝 Примечания
- JavaFX 11 подключена с `classifier=win` — на Linux сборка/запуск не работают.
- Настройки: `settings.ini` рядом с приложением, формат `key = value`.
  Читаются старые имена ключей (`port`, `connectionTimeout`); битый файл или
  отсутствующие поля → дефолты из `AppSettings` (COM1, 9600, demoMode=true,
  shuffleValues=true, maxDeviation=50, 5000/10000 мс, language=ru).
- Сборка `.exe` — через **Launch4j** на фазе `package`.
- JRE-минимум для запуска: Java 8.

## ⏳ Известные незавершённые места (refactored)
- `MainViewModel.openSettingsWindow()` (~L249) и `applySettings()` (~L241) — пустые TODO:
  нужен FXMLLoader `settings.fxml` + `controllerFactory -> new SettingsView(this)` + модальный Stage.
  **Кнопка Settings бездействует (не падает).**
- `SettingsView` — методы `onSaveAction/onLanguageAction/onCloseAction` приватные,
  в `settings.fxml` `onAction` не подключены; заполнение `selectPortMenuBtn` — TODO.
- `utils/VisualFX` и `utils/Log` — заглушки, классы никем не используются.
- `TemperatureRecord` (L117) TODO: брать `maxDeviation` из `AppSettings`.

## 🧪 Проверка изменений (важно)
- **Компиляция и запуск на этой машине НЕ выполняются** (JDK/Maven здесь не установлены, ставиться не должны).
- **Тестирование работоспособности приложения проводится на другой системе** (Windows + Java 8).
- От ассистента требуется **только статический анализ кода**: чтение, проверка сигнатур, импортов, соответствия FXML-контроллерам, баланса скобок. `javac`/`mvn`/запуск приложения не выполнять.
- **Модульные тесты — только JUnit 5** (чистые unit-тесты на чистых функциях). Mockito не использовать.
- **Логирование (`utils/Log`) намеренно не реализовывать** — оставлено как есть.
