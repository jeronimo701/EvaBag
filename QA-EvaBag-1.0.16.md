> Source-preparation notes below are historical; final signed build result follows.

# QA EvaBag 1.0.16 — кандидат

Прежний каталог 1.0.15 намеренно добавлял десять link-only карточек. В этой стадии шесть собственных стабильных проектов получили проверенные записи. Пять остальных link-only сохранены (из пяти четыре debug/рабочие карточки, ещё UPScanner вне объёма задачи). EvaRuler — новая шестая проверенная запись.

- Шесть точных публичных APK получены с GitHub Releases (2026-12-28), сверены размер, SHA-256 из release metadata, apksigner, aapt package/version/native ABI. Приватных ключей или токенов не использовали.
- Прежние rules-тесты и 11 version-transition assertions; 8 cleanup, 16 release freshness/ABI, 5 оставшихся link-only.
- 120 новых host assertions: стабильность/архитектура/точное имя и версия APK, отсутствие preview, Android-тег FireLamp, сохранение прежней карточки и фильтр Obtainium.
- Шесть JSON-подписок независимо разобраны Python; не содержит прямых ссылок на APK и не изменяет установленные приложения. Схема официального Obtainium: https://github.com/ImranR98/Obtainium/blob/main/lib/pages/home.dart и https://github.com/ImranR98/Obtainium/blob/main/lib/models/app.dart; фильтры GitHub: https://github.com/ImranR98/Obtainium/blob/main/lib/app_sources/github.dart.
- Реальная компиляция всех 25 Java-файлов (включая неизменный R.java) против Android SDK 37.1, Java17. Нет ошибок, только предупреждения deprecated.
- 11 API UI, 14 model UI, 9 RNNT UI, 8 UI binding + 8 contrast и 15 новых статических UI/policy assertions.
- Режим статических/host тестов не равен физическому тесту. Gradle, DEX, APK, подпись и установка не выполнялись. Реальный Android TV/Obtainium не проверен, публикации нет.

См. QA-материалы рядом в архиве.


Final: offline Gradle 9.6 / AGP 9.3.1, release 43/43, original cert and payload integrity verified. No physical installation / GitHub publication.
