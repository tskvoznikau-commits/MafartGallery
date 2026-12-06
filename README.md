# Mafart Gallery (Android, Java)

1. Установите Android Studio (Hedgehog или новее): https://developer.android.com/studio
2. File → Open → выберите папку MafartGallery. Дождитесь Gradle Sync (нужен интернет).
3. Build → Build Bundle(s) / APK(s) → Build APK(s).
4. APK: app/build/outputs/apk/debug/app-debug.apk — скопируйте на телефон и установите.

## Сборка через GitHub Actions
1. Создайте репозиторий на github.com и загрузите в него содержимое папки (вместе с `.github`).
2. Откройте вкладку **Actions** → **Build APK**. Сборка запускается сама после пуша, либо кнопкой **Run workflow**.
3. Когда появится зелёная галочка, откройте запуск и скачайте **MafartGallery-debug-apk** из раздела Artifacts (внутри zip лежит app-debug.apk).
4. Для релиза: `git tag v1.0 && git push origin v1.0` — тот же процесс дополнительно выложит APK во вкладке **Releases**.
