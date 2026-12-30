# Такт · Takt 2.10

- Редактор расписания уроков, репетиторов и дополнительных занятий.
- Несколько профилей с импортом и экспортом расписания в JSON.
- Четыре виджета: «Сегодня», «Следующий урок», «День недели» и «Вся неделя».
- Светлая и тёмная системные темы, динамические цвета Material You на Android 12 и новее.

**Требования:** Android 8.0 и новее. Идентификатор приложения: `app.takt`. Код версии: `15`.

Из предыдущей версии расписание переносится экспортом и импортом JSON, поскольку Android устанавливает Такт как отдельное приложение.

## Подготовка APK для публикации

1. Выполните `:app:assembleRelease` и `:app:lintRelease` через Gradle Wrapper.
2. Используйте Android SDK Build-Tools и ключ распространения. `apksigner` запросит пароль интерактивно.

   ```sh
   zipalign -f 4 app/build/outputs/apk/release/app-release-unsigned.apk app/build/outputs/apk/release/app-release-aligned.apk
   apksigner sign --ks "/path/to/release.jks" --ks-key-alias "release-alias" --out app/build/outputs/apk/release/Takt-2.10.apk app/build/outputs/apk/release/app-release-aligned.apk
   apksigner verify --verbose --print-certs app/build/outputs/apk/release/Takt-2.10.apk
   ```

3. Проверьте запуск подписанного APK на чистой установке и импорт расписания из предыдущей версии. Для дальнейших обновлений Такта используйте тот же ключ распространения.
4. Создайте GitHub Release с тегом `v2.10`, если он свободен, и прикрепите `Takt-2.10.apk`. Неподписанный APK из Gradle для установки не подходит.
