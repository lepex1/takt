<div align="center">
  <p><a href="README.md">Русский</a> · <b>English</b></p>
  <img src=".github/assets/banner.en.svg" alt="ТАКТ. Lesson and activity schedules for Android" width="100%">
  <p><a href="https://github.com/lepex1/takt/releases"><img src=".github/assets/btn-site.en.svg" alt="Releases" height="40"></a></p>
  <p><a href="https://t.me/TAKTgit"><img src=".github/assets/btn-telegram.svg" alt="ТАКТ Telegram group" height="40"></a></p>
  <p>
    <a href="#inside"><img src=".github/assets/chip-inside.en.svg" alt="What is inside" height="32"></a>
    <a href="#screenshot"><img src=".github/assets/chip-screenshot.en.svg" alt="Screenshot" height="32"></a>
    <a href="#run"><img src=".github/assets/chip-run.en.svg" alt="Run locally" height="32"></a>
    <a href="#thanks"><img src=".github/assets/chip-thanks.en.svg" alt="Thanks" height="32"></a>
    <a href="#license"><img src=".github/assets/chip-license.en.svg" alt="License" height="32"></a>
  </p>
</div>

<h3><a name="about"></a><img src=".github/assets/h-about.en.svg" alt="About" width="100%"></h3>

ТАКТ shows what's on now, how much time is left, and what comes next. It stores your schedule on your device and follows Android's light or dark theme.

| Setting | Value |
|---|---|
| Platform | Android 8.0 and later |
| Release | [ТАКТ 2.12](https://github.com/lepex1/takt/releases/tag/v2.12) · [Download the signed APK](https://github.com/lepex1/takt/releases/download/v2.12/Takt-2.12.apk) |
| App ID | `app.takt` |
| Stack | Kotlin, Jetpack Compose, Material 3 |

Open the downloaded `Takt-2.12.apk` on Android. If you installed the app from GitHub Releases, install the update over it. If you have a debug build, export your schedule as JSON before uninstalling it. Import your schedule after installing the release.

<h3><a name="inside"></a><img src=".github/assets/h-inside.en.svg" alt="What is inside" width="100%"></h3>

<p align="center"><img src=".github/assets/features.en.svg" alt="Lesson schedules, multiple profiles, and four home screen widgets" width="100%"></p>

- The editor records times, room numbers, short widget labels, and activity types. You can replace the built-in example with your own schedule.
- Profiles can be imported and exported as JSON. To move from the previous app, export your schedule, import it into ТАКТ, and add your widgets again.
- The home screen widgets are Today, Next lesson, Day of the week, and Week. The day widget can follow the current day or stay pinned to a specific one.

<h3><a name="screenshot"></a><img src=".github/assets/h-screenshot.en.svg" alt="Screenshot" width="100%"></h3>

Screenshots show the Russian interface with sample data.

<p align="center">
  <a href="assets/screenshots/schedule.png"><img src="assets/screenshots/schedule.png" alt="Wednesday's schedule with a lesson, a tutoring session, and a countdown" width="48%"></a>
  <a href="assets/screenshots/lesson-editor.png"><img src="assets/screenshots/lesson-editor.png" alt="New lesson form with subject, time, and room fields" width="48%"></a>
  <br>
  <img src=".github/assets/shot-schedule.en.svg" alt="Schedule" width="48%">
  <img src=".github/assets/shot-lesson-editor.en.svg" alt="Lesson editor" width="48%">
</p>

<p align="center">
  <a href="assets/screenshots/profiles.png"><img src="assets/screenshots/profiles.png" alt="Profile menu with options to create, rename, and duplicate profiles" width="48%" align="top"></a>
  <a href="assets/screenshots/widgets.png"><img src="assets/screenshots/widgets.png" alt="A widget preview and a list of the four available widgets" width="48%" align="top"></a>
  <br>
  <img src=".github/assets/shot-profiles.en.svg" alt="Profiles" width="48%">
  <img src=".github/assets/shot-home.en.svg" alt="Widgets (Russian UI)" width="48%">
</p>

<h3><a name="run"></a><img src=".github/assets/h-run.en.svg" alt="Run locally" width="100%"></h3>

Install JDK 17, Android SDK Platform 35, and Android SDK Build-Tools. Set `ANDROID_HOME` or open the project in Android Studio to configure `local.properties`.

| Task | Linux/macOS | Windows |
|---|---|---|
| Debug build | `./gradlew :app:assembleDebug` | `.\gradlew.bat :app:assembleDebug` |
| Release build and lint | `./gradlew :app:assembleRelease :app:lintRelease` | `.\gradlew.bat :app:assembleRelease :app:lintRelease` |

To install a local build, use `app/build/outputs/apk/debug/app-debug.apk`. Gradle builds an unsigned release APK. See the [release notes](RELEASE_NOTES.md) for instructions on signing your own build.

<h3><a name="thanks"></a><img src=".github/assets/h-thanks.en.svg" alt="Thanks" width="100%"></h3>

- [Jetpack Compose and Material 3](https://developer.android.com/develop/ui/compose) for the UI components and dynamic colors.
- [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) for reading and writing JSON.

<h3><a name="license"></a><img src=".github/assets/h-license.en.svg" alt="License" width="100%"></h3>

The source code is available under the [MIT License](LICENSE).

---

<p align="center">Built by <a href="https://github.com/lepex1">lepex1</a></p>
