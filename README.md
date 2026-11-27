# Controls & Hints 0.1.0

Клиентский мод для Minecraft 1.21.1, NeoForge 21.1.x и Java 21. Исходный проект независим от Winter. В релизный профиль мод можно добавить обычным JAR.

## Установка

1. Поместите `controlsandhints-0.1.0.jar` в папку `mods` клиентского профиля.
2. Запустите Minecraft с NeoForge. При первом входе в мир появится окно Controls & Hints.
3. Нажмите «Начать приключение», чтобы сохранить выбор и закрыть окно.

Мод использует локальные назначения клавиш и не требует установки на сервер. Необязательные интеграции активируются по наличию соответствующих модов.

- [Руководство игрока](docs/USER_GUIDE.md)
- [API и правила JSON](docs/API.md)
- [Подсказки и ограничения](docs/HINTS.md)
- [Результаты проверок](docs/TESTS.md)
- [Журнал изменений](CHANGELOG.md)

## Сборка

Требуется JDK 21. Запустите сборку из каталога проекта.

```powershell
.\gradlew.bat build
```

Стандартная сборка разрешает зависимости NeoGradle и NeoForge. Если NeoForge 21.1.266 уже установлен в CurseForge, запустите сборку с путём к каталогу установки.

```powershell
.\gradlew.bat build --offline "-PlauncherInstall=C:/CurseForge/Install"
```

Результат сборки находится в `build/libs/controlsandhints-0.1.0.jar`. Файл [config/controlsandhints.json](config/controlsandhints.json) показывает значения по умолчанию. Игра создаёт свой экземпляр конфигурации при первом сохранении настроек.
