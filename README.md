<div align="center">
  <p><b>Русский</b> · <a href="README.en.md">English</a></p>
  <img src=".github/assets/banner.svg" alt="ТАКТ. Расписание уроков и занятий для Android" width="100%">
  <p><a href="https://github.com/lepex1/takt/releases"><img src=".github/assets/btn-site.svg" alt="Релизы" height="40"></a></p>
  <p><a href="https://t.me/TAKTgit"><img src=".github/assets/btn-telegram.svg" alt="Группа «ТАКТ» в Telegram" height="40"></a></p>
  <p>
    <a href="#inside"><img src=".github/assets/chip-inside.svg" alt="Что внутри" height="32"></a>
    <a href="#screenshot"><img src=".github/assets/chip-screenshot.svg" alt="Скриншот" height="32"></a>
    <a href="#run"><img src=".github/assets/chip-run.svg" alt="Запуск локально" height="32"></a>
    <a href="#thanks"><img src=".github/assets/chip-thanks.svg" alt="Благодарности" height="32"></a>
    <a href="#license"><img src=".github/assets/chip-license.svg" alt="Лицензия" height="32"></a>
  </p>
</div>

<h3><a name="about"></a><img src=".github/assets/h-about.svg" alt="О проекте" width="100%"></h3>

ТАКТ показывает, какое занятие идёт сейчас, сколько осталось до конца и что стоит в расписании дальше. Приложение хранит расписание на устройстве и использует системную светлую или тёмную тему Android.

| Параметр | Значение |
|---|---|
| Платформа | Android 8.0 и новее |
| Релиз | [ТАКТ 2.12](https://github.com/lepex1/takt/releases/tag/v2.12) · [Скачать подписанный APK](https://github.com/lepex1/takt/releases/download/v2.12/Takt-2.12.apk) |
| Идентификатор приложения | `app.takt` |
| Стек | Kotlin, Jetpack Compose, Material 3 |

Откройте скачанный `Takt-2.12.apk` на Android. Если приложение установлено из GitHub Releases, установите обновление поверх него. Если у вас стоит отладочная сборка, сначала экспортируйте расписание в JSON, затем удалите отладочную сборку. После установки импортируйте расписание.

<h3><a name="inside"></a><img src=".github/assets/h-inside.svg" alt="Что внутри" width="100%"></h3>

<p align="center"><img src=".github/assets/features.svg" alt="Расписание уроков, несколько профилей и четыре виджета" width="100%"></p>

- Редактор хранит время, кабинет, короткое название для виджета и тип занятия. Встроенный пример можно заменить своим расписанием.
- Профили можно импортировать и экспортировать в JSON. Для переноса экспортируйте расписание из прежней версии, импортируйте его в приложение «ТАКТ» и добавьте виджеты заново.
- На рабочем столе доступны «Сегодня», «Следующий урок», «День недели» и «Вся неделя». Виджет дня можно закрепить или оставить в автоматическом режиме.

<h3><a name="screenshot"></a><img src=".github/assets/h-screenshot.svg" alt="Скриншот" width="100%"></h3>

<p align="center">
  <a href="assets/screenshots/schedule.png"><img src="assets/screenshots/schedule.png" alt="Расписание на среду: урок, репетитор и время до следующего занятия" width="48%"></a>
  <a href="assets/screenshots/lesson-editor.png"><img src="assets/screenshots/lesson-editor.png" alt="Форма нового занятия с полями предмета, времени и кабинета" width="48%"></a>
  <br>
  <img src=".github/assets/shot-schedule.svg" alt="Расписание" width="48%">
  <img src=".github/assets/shot-lesson-editor.svg" alt="Редактор занятия" width="48%">
</p>

<p align="center">
  <a href="assets/screenshots/profiles.png"><img src="assets/screenshots/profiles.png" alt="Меню профилей с командами создания, переименования и дублирования" width="48%" align="top"></a>
  <a href="assets/screenshots/widgets.png"><img src="assets/screenshots/widgets.png" alt="Предпросмотр виджета и список четырёх вариантов" width="48%" align="top"></a>
  <br>
  <img src=".github/assets/shot-profiles.svg" alt="Профили" width="48%">
  <img src=".github/assets/shot-home.svg" alt="Доступные виджеты" width="48%">
</p>

<h3><a name="run"></a><img src=".github/assets/h-run.svg" alt="Запуск локально" width="100%"></h3>

Установите JDK 17, Android SDK Platform 35 и Android SDK Build-Tools. Задайте `ANDROID_HOME` или откройте проект в Android Studio, чтобы она настроила `local.properties`.

| Действие | Linux/macOS | Windows |
|---|---|---|
| Отладочная сборка | `./gradlew :app:assembleDebug` | `.\gradlew.bat :app:assembleDebug` |
| Релизная сборка и статический анализ | `./gradlew :app:assembleRelease :app:lintRelease` | `.\gradlew.bat :app:assembleRelease :app:lintRelease` |

Для локальной установки используйте `app/build/outputs/apk/debug/app-debug.apk`. Gradle собирает релизный APK без подписи. Инструкция по подписи своей сборки есть в [заметках о релизе](RELEASE_NOTES.md).

<h3><a name="thanks"></a><img src=".github/assets/h-thanks.svg" alt="Благодарности" width="100%"></h3>

- [Jetpack Compose и Material 3](https://developer.android.com/develop/ui/compose) за компоненты интерфейса и динамические цвета.
- [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) за чтение и запись JSON.

<h3><a name="license"></a><img src=".github/assets/h-license.svg" alt="Лицензия" width="100%"></h3>

Код распространяется по [лицензии MIT](LICENSE).

---

<p align="center">Сделал <a href="https://github.com/lepex1">lepex1</a></p>
