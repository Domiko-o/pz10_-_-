package com.example.pz10

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Работа с.MediaStore: чтение, копирование, удаление и создание файлов камеры.
 */
object MediaRepository {

    private const val SUBFOLDER = "PZ10"

    /**
     * Возвращает список фотографий и видео устройства, отсортированный по дате добавления.
     * Обработка SecurityException позволяет не падать, если доступ выдан только
     * к одной из коллекций (например, к фото, но не к видео).
     */
    suspend fun loadMedia(context: Context): List<MediaEntry> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val result = mutableListOf<MediaEntry>()

        val collections = listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true
        )

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_ADDED
        )
        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        collections.forEach { (collection, isVideo) ->
            try {
                resolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)
                        val name = cursor.getString(nameColumn) ?: "media_$id"
                        val dateAdded = cursor.getLong(dateColumn)

                        result.add(
                            MediaEntry(
                                // Ключ должен быть уникальным для обеих коллекций
                                id = if (isVideo) -id else id,
                                uri = ContentUris.withAppendedId(collection, id),
                                name = name,
                                isVideo = isVideo,
                                dateAdded = dateAdded
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
                // Доступ к этой коллекции не предоставлен — просто пропускаем её.
            }
        }

        result.sortedByDescending { it.dateAdded }
    }

    /**
     * Готовит Uri в MediaStore для съёмки фото или видео через системную камеру.
     */
    fun createCameraUri(context: Context, video: Boolean): Uri? {
        val time = System.currentTimeMillis()
        val values = ContentValues().apply {
            if (video) {
                put(MediaStore.Video.Media.DISPLAY_NAME, "PZ10_video_$time.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/$SUBFOLDER"
                )
            } else {
                put(MediaStore.Images.Media.DISPLAY_NAME, "PZ10_photo_$time.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/$SUBFOLDER"
                )
            }
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val collection = if (video) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        return try {
            context.contentResolver.insert(collection, values)
        } catch (_: SecurityException) {
            null
        }
    }

    /**
     * Снимает флаг IS_PENDING после успешной съёмки, чтобы файл стал виден галерее.
     */
    fun finalizePending(context: Context, uri: Uri?): Boolean {
        if (uri == null) return false
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            context.contentResolver.update(uri, values, null, null) == 1
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Копирует медиафайл в отдельную папку PZ10 через MediaStore.
     */
    fun copyMedia(context: Context, entry: MediaEntry): Boolean {
        val resolver = context.contentResolver
        val time = System.currentTimeMillis()
        val newName = "copy_${time}_${entry.name}"

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
            put(
                MediaStore.MediaColumns.MIME_TYPE,
                if (entry.isVideo) "video/mp4" else "image/jpeg"
            )
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                if (entry.isVideo) "${Environment.DIRECTORY_MOVIES}/$SUBFOLDER"
                else "${Environment.DIRECTORY_PICTURES}/$SUBFOLDER"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val collection = if (entry.isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val newUri = try {
            resolver.insert(collection, values) ?: return false
        } catch (_: SecurityException) {
            return false
        }

        return try {
            resolver.openInputStream(entry.uri)?.use { input ->
                resolver.openOutputStream(newUri)?.use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw IOException("Не удалось открыть исходный файл")

            if (finalizePending(context, newUri)) {
                true
            } else {
                resolver.delete(newUri, null, null)
                false
            }
        } catch (_: Exception) {
            resolver.delete(newUri, null, null)
            false
        }
    }

    /**
     * Удаляет файл. Если системе нужно подтверждение пользователя —
     * возвращает PendingIntent, который нужно запустить из Activity.
     */
    fun deleteMedia(context: Context, uri: Uri): DeleteResult {
        val resolver = context.contentResolver
        return try {
            val rows = resolver.delete(uri, null, null)
            if (rows > 0) DeleteResult.Success else DeleteResult.Failure
        } catch (e: RecoverableSecurityException) {
            DeleteResult.NeedsPermission(e.userAction.actionIntent)
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    DeleteResult.NeedsPermission(
                        MediaStore.createDeleteRequest(resolver, listOf(uri))
                    )
                } catch (_: Exception) {
                    DeleteResult.Failure
                }
            } else {
                DeleteResult.Failure
            }
        } catch (_: Exception) {
            DeleteResult.Failure
        }
    }

    sealed interface DeleteResult {
        data object Success : DeleteResult
        data object Failure : DeleteResult
        data class NeedsPermission(val intent: PendingIntent) : DeleteResult
    }
}
