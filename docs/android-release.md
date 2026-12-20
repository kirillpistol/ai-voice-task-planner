# GENESIS: первый Android-релиз

## Что проверяем в тестовой сборке

1. Установить APK начисто, включить авиарежим и выбрать «Продолжить без аккаунта».
2. Создать задачу вручную; выбрать другую дату, убедиться, что задача находится на исходной дате.
3. Остановить приложение в настройках Android и открыть снова, не выключая авиарежим. Задача должна остаться.
4. Изменить название и статус, повторно открыть приложение. Затем удалить задачу и проверить, что она не появилась снова.
5. Выйти из локального режима через меню профиля и войти в него снова. Локальные задачи не должны смешиваться с облачными. Облачный режим проверяется отдельно на тестовом аккаунте с доступным API.
6. Голосовой ввод проверяется отдельно на устройстве с установленной службой распознавания. Само сохранение задачи не зависит от распознавания или VPS.

Офлайн-календарь хранит задачи на устройстве. Серверные модули для гостя скрыты; синхронизации, восстановления после очистки данных и покупки модулей пока нет.

## English-first: release checks

- Use English as the fallback for unsupported device languages; keep existing Russian support.
- With a clean install in English, check sign-in, guest onboarding, the calendar, task creation/edit/deletion, settings, and offline/error states. No untranslated Russian text on the English path.
- Recheck the guest calendar in Russian and with large Android font settings. Check for clipped controls, dates that follow the device locale, and tasks that stay intact after a language change.
- The guest calendar and manual task entry stay free and usable offline without sign-in. English copy and screenshots for Google Play are separate deliverables and should match the verified build.

## От сборки к Google Play

- Gradle: `./gradlew :composeApp:testDebugUnitTest :composeApp:assembleDebug :composeApp:bundleRelease`.
- Сначала установить и проверить APK. AAB, собранный без ключа, не загружать в Play Console.
- Сверить ID приложения с карточкой Play Console до подписи. Текущий ID: `dem.dev.genesis`. Не менять ID или ключ существующей карточки без проверки.
- Подписать release AAB существующим ключом загрузки или настроить новый для новой карточки. Не хранить ключ и пароли в Git и не пересылать в чат.
- Проверить условия внутреннего/закрытого тестирования, политику конфиденциальности, раздел Data safety и путь удаления аккаунта и данных для облачного режима.
- Платные цифровые модули подключать после базового релиза, через Google Play Billing там, где он обязателен. Первый модуль выбрать по обратной связи тестировщиков.
