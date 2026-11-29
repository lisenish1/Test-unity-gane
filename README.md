# Unity Port Kit — Android

**Версия: 0.3.0.** Нативное Android-приложение для анализа структуры Windows-сборок Unity.

## Что умеет текущая версия
- Выбирать корневую папку Windows Player через системный SAF picker.
- Искать UnityPlayer.dll, папку *_Data, GameAssembly.dll и managed DLL.
- Эвристически определять Mono / IL2CPP.
- Обнаруживать Addressables, AssetBundles, Wwise, FMOD, плагины и маркеры Input System.
- Пытаться определить версию Unity по globalgamemanagers.
- Читать простые графические флаги из boot.config.
- Показывать отчёт и экспортировать его в JSON.
- Открывать локальный сенсорный тачпад для проверки UI.

## Получить APK
Открой GitHub → Actions → **Android APK** → последний успешный запуск → **Artifacts** → **Unity-Port-Kit-debug-apk**. В архиве будет app-debug.apk и SHA256SUMS.txt.

## Тестовые проекты
Все примеры ниже — бесплатные учебные проекты Unity. Для приложения нужно собрать именно Windows x86-64 Player и выбрать его корневую папку, содержащую EXE, UnityPlayer.dll и папку *_Data.

1. **Karting Microgame** — базовый 3D-проект, хороший первый тест. [Unity Asset Store](https://assetstore.unity.com/packages/templates/packs/karting-microgame-3d-sample-project-150956). Исходная версия указана как 2020.3.17; актуальная карточка содержит сведения о версиях и доступности.
2. **Happy Harvest** — 2D top-down проект на URP с освещением, Tilemap, анимацией и эффектами. [Unity Asset Store](https://assetstore.unity.com/packages/templates/packs/happy-harvest-2d-sample-project-259218).
3. **Bunny Blitz** — образец Unity 6.7 Beta для тестирования 2D Physics Core, частиц и сложных физических сцен. [Unity Asset Store](https://assetstore.unity.com/packages/templates/packs/bunny-blitz-2d-physics-core-sample-project-426130). Учти, что это beta-версия.

## Важные ограничения
Это пока **анализатор, а не конвертер**. Нет пересборки IL2CPP, замены Windows DLL, перевода DXBC → SPIR-V, Android Player packaging и настоящего ввода мыши в сторонние приложения. Отчёт основан на файловых признаках и не гарантирует совместимость. Файлы игры не запускаются и не изменяются.
