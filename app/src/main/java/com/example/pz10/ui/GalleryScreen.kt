package com.example.pz10.ui

import android.Manifest
import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import com.example.pz10.MediaEntry
import com.example.pz10.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Основной экран галереи.
 *
 * Возможности:
 *  - вкладки «Все», «Фото», «Видео»;
 *  - сетка миниатюр (включая первый кадр видео);
 *  - просмотр фото в увеличенном виде и воспроизведение видео;
 *  - копирование и удаление файлов;
 *  - съёмка фото/видео камерой телефона;
 *  - обновление списка при повторном открытии экрана.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen() {
    val context = LocalContext.current

    var mediaList by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedImage by remember { mutableStateOf<Uri?>(null) }
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var hasPermission by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var showCameraMenu by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Coil с поддержкой видео: вместо пустой миниатюры показываем первый кадр
    val imageLoader = remember {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .build()
    }

    fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )

        Build.VERSION.SDK_INT >= 33 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )

        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun checkPermission(): Boolean {
        return requiredPermissions().any { permission ->
            ContextCompat.checkSelfPermission(
                context,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = checkPermission()
    }

    val intentSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) refreshTrigger++
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            MediaRepository.finalizePending(context, pendingCameraUri)
            refreshTrigger++
            showToast(context, "Фото сохранено")
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (success) {
            MediaRepository.finalizePending(context, pendingCameraUri)
            refreshTrigger++
            showToast(context, "Видео сохранено")
        }
    }

    fun openCamera(video: Boolean) {
        val uri = MediaRepository.createCameraUri(context, video)
        if (uri == null) {
            showToast(context, "Не удалось подготовить камеру")
            return
        }
        pendingCameraUri = uri
        if (video) captureVideoLauncher.launch(uri) else takePictureLauncher.launch(uri)
    }

    // Первый запуск: спрашиваем разрешения
    LaunchedEffect(Unit) {
        hasPermission = checkPermission()
        if (!hasPermission) {
            permissionLauncher.launch(requiredPermissions())
        }
    }

    // Обновление списка при повторном открытии экрана
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshTrigger++
    }

    LaunchedEffect(hasPermission, refreshTrigger) {
        if (hasPermission) {
            mediaList = withContext(Dispatchers.IO) {
                MediaRepository.loadMedia(context)
            }
        }
    }

    val filteredMedia = when (selectedTab) {
        1 -> mediaList.filter { !it.isVideo }
        2 -> mediaList.filter { it.isVideo }
        else -> mediaList
    }

    fun onCopy(entry: MediaEntry) {
        val ok = MediaRepository.copyMedia(context, entry)
        showToast(
            context,
            if (ok) "Копия сохранена в папке PZ10" else "Не удалось скопировать файл"
        )
        if (ok) refreshTrigger++
    }

    fun onDelete(entry: MediaEntry) {
        when (val result = MediaRepository.deleteMedia(context, entry.uri)) {
            MediaRepository.DeleteResult.Success -> {
                showToast(context, "Файл удалён")
                refreshTrigger++
                selectedImage = null
                selectedVideo = null
            }

            MediaRepository.DeleteResult.Failure -> {
                showToast(context, "Не удалось удалить файл")
            }

            is MediaRepository.DeleteResult.NeedsPermission -> {
                intentSenderLauncher.launch(
                    IntentSenderRequest.Builder(result.intent).build()
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Моя галерея") })
        },
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { showCameraMenu = true }) {
                    Text("+", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
                DropdownMenu(
                    expanded = showCameraMenu,
                    onDismissRequest = { showCameraMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Снять фото") },
                        onClick = {
                            showCameraMenu = false
                            openCamera(video = false)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Снять видео") },
                        onClick = {
                            showCameraMenu = false
                            openCamera(video = true)
                        }
                    )
                }
            }
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 8.dp)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                listOf("Все", "Фото", "Видео")
                    .forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title) }
                        )
                    }
            }

            Spacer(Modifier.height(8.dp))

            when {
                !hasPermission -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Нет доступа к фотографиям и видео")
                        Spacer(Modifier.height(12.dp))
                        androidx.compose.material3.Button(
                            onClick = { permissionLauncher.launch(requiredPermissions()) }
                        ) {
                            Text("Предоставить доступ")
                        }
                    }
                }

                filteredMedia.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Медиафайлы не найдены")
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(items = filteredMedia, key = { it.id }) { item ->
                            MediaThumbnail(
                                item = item,
                                imageLoader = imageLoader,
                                onClick = {
                                    if (item.isVideo) selectedVideo = item.uri
                                    else selectedImage = item.uri
                                },
                                onCopy = { onCopy(item) },
                                onDelete = { onDelete(item) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Увеличенный просмотр фотографии
    selectedImage?.let { uri ->
        val entry = mediaList.find { it.uri == uri }
        AlertDialog(
            onDismissRequest = { selectedImage = null },
            confirmButton = {
                TextButton(onClick = { selectedImage = null }) { Text("Закрыть") }
            },
            dismissButton = {
                Row {
                    if (entry != null) {
                        TextButton(onClick = { onCopy(entry) }) { Text("Копировать") }
                        TextButton(onClick = { onDelete(entry) }) { Text("Удалить") }
                    }
                }
            },
            text = {
                AsyncImage(
                    model = uri,
                    imageLoader = imageLoader,
                    contentDescription = "Фото",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp)
                )
            }
        )
    }

    // Воспроизведение видео
    selectedVideo?.let { uri ->
        Dialog(onDismissRequest = { selectedVideo = null }) {
            Surface(shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(uri)
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                start()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    Row {
                        TextButton(onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                setDataAndType(uri, "video/*")
                            }
                            context.startActivity(intent)
                        }) {
                            Text("В плеере")
                        }
                        TextButton(onClick = { selectedVideo = null }) {
                            Text("Закрыть")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaThumbnail(
    item: MediaEntry,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
    ) {
        AsyncImage(
            model = item.uri,
            imageLoader = imageLoader,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onClick)
        )

        if (item.isVideo) {
            Text(
                text = "▶",
                fontSize = 26.sp,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
        ) {
            Text(
                text = "⋮",
                fontSize = 20.sp,
                color = Color.White,
                modifier = Modifier
                    .background(Color(0xAA000000), RoundedCornerShape(4.dp))
                    .clickable { menuExpanded = true }
                    .padding(horizontal = 6.dp)
            )

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Открыть") },
                    onClick = {
                        menuExpanded = false
                        onClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Копировать") },
                    onClick = {
                        menuExpanded = false
                        onCopy()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Удалить") },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

private fun showToast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}
