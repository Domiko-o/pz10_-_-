# ПЗ.10 — Формирование фото и видео галереи в Android приложении

**Выполнила:** Гриценко Диана

Проект на **Jetpack Compose** (Kotlin), реализующий галерею медиафайлов устройства.

## Что реализовано

1. Создан проект Android Studio с Jetpack Compose.
2. Изменён логотип приложения: собственная адаптивная иконка
   (`res/drawable/ic_launcher_foreground.xml`, `ic_launcher_background.xml`,
   `res/mipmap-anydpi-v26/ic_launcher.xml`) и `android:icon` в `AndroidManifest.xml`.
3. Запрос разрешений с учётом версий Android:
   - `READ_EXTERNAL_STORAGE` (до Android 13),
   - `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` (Android 13+),
   - `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+ — выборочный доступ).
4. Чтение списка медиа через `MediaStore` с обработкой `SecurityException`
   (приложение не падает, если доступ выдан только к фото или только к видео).
5. Сетка миниатюр `LazyVerticalGrid` (3 колонки). миниатюры видео берутся
   через `VideoFrameDecoder` библиотеки Coil.
6. Вкладки **«Все» / «Фото» / «Видео»**.
7. Нажатие на миниатюру:
   - фото — увеличенный просмотр в диалоге;
   - видео — встроенный плеер `VideoView` + кнопка «В плеере» (через `Intent`).
8. Копирование файла в папку `Pictures/PZ10` или `Movies/PZ10`.
9. Удаление файла (через `MediaStore` с запросом подтверждения у пользователя,
   если это требуется системой).
10. Съёмка фото и видео камерой телефона через системные `Intent`
    (`TakePicture`, `CaptureVideo`), файл сохраняется в `MediaStore`.
11. Обновление списка медиа при повторном открытии экрана (`Lifecycle.Event.ON_RESUME`).

## Структура

```
pz10_Гриценко_Диана/
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/pz10/
│       │   ├── MainActivity.kt
│       │   ├── MediaEntry.kt
│       │   ├── MediaRepository.kt      # MediaStore: чтение/копирование/удаление/камера
│       │   └── ui/
│       │       ├── GalleryScreen.kt    # весь UI и логика экрана
│       │       └── theme/Theme.kt
│       └── res/                        # иконка, строки, тема
├── gradle/wrapper/
├── Отчёт.md                            # отчёт по работе
├── Отчет.docx                          # отчёт для сдачи в Word
└── README.md
```

## Как запустить

1. Откройте папку `pz10_Гриценко_Диана` в Android Studio (Hedgehog или новее).
2. При первом открытии разрешите использовать Gradle Wrapper.
3. Подключите устройство или запустите эмулятор (Android 10 / API 29+).
4. Нажмите **Run**. При первом запуске приложение запросит доступ к фото и видео.
5. Для проверки работы добавьте на устройство несколько фото и видео, затем
   переоткройте приложение — список обновится автоматически.

> Название проекта: `pz10_Гриценко_Диана` (без кода группы, как указано в задании).
> Пакет оставлен `com.example.pz10`, чтобы не ломать сборку.

### Если сборка падает с «Unsupported class file major version 69»

Это значит, что Gradle запущен на слишком новой Java (например, JBR 25).
Укажите JDK 21: **File → Settings → Build, Execution, Deployment → Gradle → Gradle JDK = 21**.

На текущем компьютере это уже настроено глобально — в файле
`C:\Users\di_gr\.gradle\gradle.properties` прописан путь к JDK 21.

## Ссылка на репозиторий

Рекомендуемое имя репозитория: **`pz10-Gritsenko-Diana`**
(в GitHub нельзя использовать кириллицу, поэтому фамилия и имя даны латиницей).

После загрузки вставить: `https://github.com/<ваш-логин>/pz10-Gritsenko-Diana`
