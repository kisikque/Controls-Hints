# API Controls & Hints

Регистрация выполняется на клиенте после загрузки реестров. При использовании API из отдельного мода объявите Controls & Hints клиентской зависимостью или проверяйте его наличие до загрузки классов адаптера.

```java
import dev.controlsandhints.api.ControlsAndHints;
import dev.controlsandhints.api.Hint;

var id = ResourceLocation.fromNamespaceAndPath("example", "inspect");
ControlsAndHints.register(new Hint(
    id, id,
    Component.translatable("example.hint.inspect"),
    Component.translatable("example.hint.inspect.description"),
    Hint.Kind.MODDED, Hint.Group.INTERACTION, Hint.Priority.MEDIUM, 0,
    List.of(Hint.Input.key("key.example.inspect")),
    mc -> mc.player.getMainHandItem().is(Items.COMPASS),
    new ItemStack(Items.COMPASS)
));
```

`id` идентифицирует определение, `action` объединяет варианты одного действия. При совпадении `action` предпочтение отдаётся большему `specificity`, затем большему приоритету. Если действия разные, их `action` должны различаться, даже при общей клавише. Одноимённые определения пишутся в лог и пропускаются.

Передайте текущий ID `KeyMapping` из настроек Minecraft в `Hint.Input.key`. NeoForge-модификаторы берутся из самого назначения. Для жеста без `KeyMapping`, например колеса мыши, используйте `Hint.Input.gesture`. Список входов задаёт порядок отображения. Конструктор с `Hint.InputMode.ALTERNATIVES` показывает альтернативные входы через косую черту. Передавайте `ItemStack.EMPTY`, если иконка отсутствует. Для временного отключения HUD предоставьте `ControlsAndHints.suppressWhen(mc -> ...)`.

Предикаты выполняются на клиентском потоке примерно каждые 100 мс во время игры. Они должны читать уже доступное состояние и быстро завершаться. Ошибка отдельного предиката пишется в лог с ID и скрывает его строку. Адаптерам дополнительных слотов следует использовать средства соответствующего мода.

## Правила JSON

В `config/controlsandhints/rules` можно положить файл `.json` с одним объектом или массивом таких объектов. Правила читаются при старте.

```json
{
  "id": "example:inspect_compass",
  "action": "example:inspect",
  "binding": "key.example.inspect",
  "translation": "example.hint.inspect",
  "title": "Inspect compass",
  "description": "Inspect the compass while holding it.",
  "kind": "MODDED",
  "group": "INTERACTION",
  "priority": "MEDIUM",
  "specificity": 5,
  "icon": "minecraft:compass",
  "when": { "item": "minecraft:compass", "slot": "mainhand" }
}
```

Обязательные поля `id`, `binding` и `when`. Допустимые условия `item`, `slot` и `block`. `block` проверяет тип блока под прицелом. При совместном задании `item` и `block` должны выполниться оба условия. Без `slot` предмет ищется в обеих руках. Допустимые значения `slot` включают `hand`, `mainhand`, `offhand`, `feet`, `legs`, `chest`, `head` и `body`. При отсутствии указанного назначения правило пропускается и записывается в лог.

`kind` принимает BASIC, CONTEXTUAL, MODDED или SYSTEM. `group` принимает MAIN, INTERACTION, COMBAT, MAGIC, INVENTORY, TRAVEL, DEVELOPMENT, QUESTS или OTHER. `priority` принимает BASIC, LOW, MEDIUM или HIGH. Пример предполагает, что установлен мод, регистрирующий `key.example.inspect`.
