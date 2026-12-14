# GregTech Elysium

Форк [GregTech CEu: Modern](https://github.com/GregTechCEu/GregTech-Modern) для Minecraft 1.20.1 (Forge). Цель: сделать каждый тир интересным, а не просто дороже прошлого, и опереть механики на реальность.

*An unofficial fork of GregTech CEu: Modern for Minecraft 1.20.1 (Forge) with mechanics based on reality. Work in progress, there are no releases yet.*

> **Форк в разработке.** Готовых сборок нет, баланс и рецепты будут меняться. Делайте копии миров.
>
> Об ошибках этого форка пишите [сюда](https://github.com/EugenPrinz/gregtech_elysium/issues), а не авторам GregTech CEu: Modern.

## Что добавлено

- **Давление пара.** Три сорта пара: низкого давления, высокого и перегретый. Трубы держат не всякий сорт, а в большом котле растёт давление, если пар некуда деть.
- **Радиация.** Радиоактивные предметы облучают всё рядом, защищают расстояние, стены и костюмы. Есть счётчик Гейгера, РИТЭГ, водяной реактор и реактор на быстрых нейтронах.
- **Глубокий мир.** Отдельный тип мира: море на высоте 0, дно на −1280. Пять геологических провинций, новые породы и свои рудные жилы. Обычный мир не меняется.
- **Голограмма структур.** Показывает мультиблок в мире и помогает его достроить, можно выбрать варианты блоков.
- **Отключение рецептов.** В настройках можно убрать все рецепты GregTech или рецепты выбранных модов. По умолчанию выключено.
- **Материалы и текстуры.** Заглушки для элементов, у которых не было предметов, линейки схем до MAX, новые текстуры. У части новых предметов ещё нет рецептов.
- **Русский перевод** дополнен и исправлен.

## Сборка из исходников

Нужна Java 17. Готовый файл появится в `build/libs`.

```
./gradlew build
```

Запустить игру для проверки:

```
./gradlew runClient
```

Запустить игровые тесты:

```
./gradlew runGameTestServer
```

Для работы в IntelliJ IDEA нужен плагин [Lombok](https://plugins.jetbrains.com/plugin/6317-lombok).

## Происхождение и лицензия

Форк сделан на основе GregTech CEu: Modern 8.0.0, коммит [`69c0456f6a`](https://github.com/GregTechCEu/GregTech-Modern/commit/69c0456f6a). Изменения вносятся с декабря 2026 года. Исходный код мода написали [его авторы](https://github.com/GregTechCEu/GregTech-Modern/graphs/contributors), полная история до этого коммита лежит в их репозитории. Этот форк с ними не связан и ими не поддерживается.

Лицензия: [LGPL-3.0](LICENSE), как и у исходного мода.

### Текстуры и другие работы, вошедшие в исходный мод

- Most textures are originally from [Gregtech: Refreshed](https://modrinth.com/resourcepack/gregtech-refreshed) by @ULSTICK. With some consistency edits and additions by @Ghostipedia.
- Some textures are originally from the **[ZedTech GTCEu Resourcepack](https://github.com/brachy84/zedtech-ceu)**, with some changes made by the community.
- New material item textures by @TTFTCUTS and @Rosethorns.
- Wooden Forms, World Accelerators, and the Extreme Combustion Engine are from the **[GregTech: New Horizons Modpack](https://www.curseforge.com/minecraft/modpacks/gt-new-horizons)**.
- Primitive Water Pump is from the **[IMPACT: GREGTECH EDITION Modpack](https://gt-impact.github.io/#/)**.
- Ender Fluid Link Cover, Auto-Maintenance Hatch, Optical Fiber, and Data Bank Textures are from **[TecTech](https://github.com/Technus/TecTech)**.
- Steam Grinder is from **[GregTech++](https://www.curseforge.com/minecraft/mc-mods/gregtech-gt-gtplusplus)**.
- Certificate of Not Being a Noob Anymore is from **[Crops++](https://www.curseforge.com/minecraft/mc-mods/berries)**.
