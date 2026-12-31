> Source-preparation notes below are historical; final signed build result follows.

# Сборка кандидата EvaBag 1.0.16

Package: `ru.nanospora.evabag`; versionCode 26; minSdk 31, targetSdk 34. Java 17.
Использовать Gradle wrapper проекта и Android SDK compileSdk 37.1, buildTools 37.0.0.
На новом ПК задать локальный SDK в local.properties или ANDROID_HOME. Ключей подписи нет в исходниках.
Сборка `:evabag:assembleRelease`, затем выравнивание/подпись оригинальным ключом, apksigner verify, сверка manifest/versionCode/cert.
Не генерировать новый ключ, не публиковать и не устанавливать без согласования.
Ресурсы не менялись. На WORK успешно скомпилированы все Java исходники с Android 37.1 android.jar и неизменённым R.java 1.0.15.


Final: offline Gradle 9.6 / AGP 9.3.1, release 43/43, original cert and payload integrity verified. No physical installation / GitHub publication.
