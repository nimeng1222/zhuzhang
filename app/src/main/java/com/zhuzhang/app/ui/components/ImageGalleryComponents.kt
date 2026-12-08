package com.zhuzhang.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.media.AttachmentManager
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import java.io.File

/**
 * Reusable attachment thumbnail strip supporting both persisted AttachmentEntity items
 * and unsaved pending local Uri selections, with built-in Gallery Picker and Camera capture.
 */
@Composable
fun AttachmentPickerStrip(
    attachmentManager: AttachmentManager,
    savedAttachments: List<AttachmentEntity>,
    pendingUris: List<Uri> = emptyList(),
    onAddUris: (List<Uri>) -> Unit,
    onDeleteSaved: ((AttachmentEntity) -> Unit)? = null,
    onRemovePending: ((Uri) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 9)
    ) { uris ->
        if (uris.isNotEmpty()) onAddUris(uris)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            onAddUris(listOf(uri))
        }
        pendingCameraUri = null
    }

    val allModels: List<Any> = remember(savedAttachments, pendingUris) {
        savedAttachments.map { attachmentManager.resolveFile(it.relativePath) } + pendingUris
    }

    Column(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Gallery pick button
            item(key = "btn_gallery") {
                PickerTile(
                    icon = Icons.Rounded.AddPhotoAlternate,
                    label = "相册",
                    onClick = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }

            // Camera capture button
            item(key = "btn_camera") {
                PickerTile(
                    icon = Icons.Rounded.PhotoCamera,
                    label = "拍照",
                    onClick = {
                        val (uri, _) = attachmentManager.createCameraCaptureUri()
                        pendingCameraUri = uri
                        cameraLauncher.launch(uri)
                    }
                )
            }

            // Existing saved attachments
            itemsIndexed(savedAttachments, key = { _, att -> "saved_${att.id}" }) { index, att ->
                val file = attachmentManager.resolveFile(att.relativePath)
                ThumbnailTile(
                    model = file,
                    onClick = { viewerIndex = index },
                    onRemove = onDeleteSaved?.let { cb -> { cb(att) } }
                )
            }

            // Pending URIs not yet persisted
            itemsIndexed(pendingUris, key = { i, uri -> "pend_${i}_$uri" }) { index, uri ->
                ThumbnailTile(
                    model = uri,
                    onClick = { viewerIndex = savedAttachments.size + index },
                    onRemove = onRemovePending?.let { cb -> { cb(uri) } }
                )
            }
        }
    }

    val openIdx = viewerIndex
    if (openIdx != null && allModels.isNotEmpty()) {
        FullScreenImageViewerDialog(
            models = allModels,
            initialIndex = openIdx.coerceIn(0, allModels.lastIndex),
            onDismiss = { viewerIndex = null },
            onDeleteCurrent = { curIdx ->
                if (curIdx < savedAttachments.size) {
                    onDeleteSaved?.invoke(savedAttachments[curIdx])
                } else {
                    val pIdx = curIdx - savedAttachments.size
                    pendingUris.getOrNull(pIdx)?.let { onRemovePending?.invoke(it) }
                }
                viewerIndex = null
            }
        )
    }
}

@Composable
private fun PickerTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    Column(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.chipBg)
            .border(1.dp, p.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = p.terracotta, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = p.textSecondary)
    }
}

@Composable
private fun ThumbnailTile(
    model: Any,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?
) {
    val p = ZhuZhangTheme.palette
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, p.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = model,
            contentDescription = "凭证照片",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "移除",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
fun FullScreenImageViewerDialog(
    models: List<Any>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit,
    onDeleteCurrent: ((Int) -> Unit)? = null
) {
    var currentIndex by remember { mutableIntStateOf(initialIndex.coerceIn(0, (models.size - 1).coerceAtLeast(0))) }
    var scale by remember(currentIndex) { mutableFloatStateOf(1f) }
    var offset by remember(currentIndex) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val currentModel = models.getOrNull(currentIndex)
            if (currentModel != null) {
                AsyncImage(
                    model = currentModel,
                    contentDescription = "凭证大图",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(currentIndex) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                offset = if (newScale > 1f) offset + pan else Offset.Zero
                            }
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White)
                }
                Text(
                    text = "${currentIndex + 1} / ${models.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                if (onDeleteCurrent != null) {
                    IconButton(onClick = { onDeleteCurrent(currentIndex) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = Color(0xFFF06062))
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }

            // Prev / Next arrows when multiple
            if (models.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 28.dp, start = 24.dp, end = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        enabled = currentIndex > 0,
                        onClick = { if (currentIndex > 0) currentIndex-- },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (currentIndex > 0) 0.22f else 0.08f))
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "上一张", tint = Color.White)
                    }
                    IconButton(
                        enabled = currentIndex < models.lastIndex,
                        onClick = { if (currentIndex < models.lastIndex) currentIndex++ },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (currentIndex < models.lastIndex) 0.22f else 0.08f))
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "下一张", tint = Color.White)
                    }
                }
            }
        }
    }
}
