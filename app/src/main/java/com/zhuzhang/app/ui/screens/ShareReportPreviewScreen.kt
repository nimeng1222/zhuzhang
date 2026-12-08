package com.zhuzhang.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhuzhang.app.data.export.ShareReportRenderer
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ShareReportPreviewScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val p = ZhuZhangTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    BackHandler {
        onBack()
    }

    // Fallback SAF PNG save launcher if direct MediaStore fails on older devices
    val safSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri: Uri? ->
        val bmp = renderedBitmap
        if (uri != null && bmp != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        true
                    }.getOrDefault(false)
                }
                onFeedback(if (ok) "已保存装修进度长图" else "保存图片失败")
            }
        }
    }

    LaunchedEffect(uiState.overview, uiState.projectSummaries.size, uiState.payments.size, uiState.pendingDeposits.size, uiState.plannedWishlistItems.size) {
        val bmp = withContext(Dispatchers.Default) {
            ShareReportRenderer.renderReportBitmap(uiState)
        }
        renderedBitmap = bmp
    }

    DisposableEffect(Unit) {
        onDispose {
            renderedBitmap = null
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = p.canvas) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.navBg)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = p.textPrimary)
                }
                Column {
                    Text("装修进度长图", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    Text("离线高清生成，直接转发微信发给伴侣或家人", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
            }
            HorizontalDivider(color = p.border)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val bmp = renderedBitmap
                if (bmp == null) {
                    Box(modifier = Modifier.padding(top = 80.dp)) {
                        CircularProgressIndicator(color = p.terracotta)
                    }
                } else {
                    val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "装修进度长图预览",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }

            HorizontalDivider(color = p.border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.navBg)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    enabled = renderedBitmap != null && !isBusy,
                    onClick = {
                        val bmp = renderedBitmap ?: return@OutlinedButton
                        isBusy = true
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                ShareReportRenderer.saveToGallery(context, bmp)
                            }
                            isBusy = false
                            if (saved) {
                                onFeedback("已保存到手机相册（Pictures/ZhuZhang）")
                            } else {
                                safSaveLauncher.launch("筑账装修进度_${DateFormatters.formatFileTimestamp()}.png")
                            }
                        }
                    },
                    border = BorderStroke(1.dp, p.terracotta),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.45f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("存到相册", color = p.terracotta, fontWeight = FontWeight.Bold)
                }

                Button(
                    enabled = renderedBitmap != null && !isBusy,
                    onClick = {
                        val bmp = renderedBitmap ?: return@Button
                        isBusy = true
                        scope.launch {
                            val uriResult = withContext(Dispatchers.IO) {
                                runCatching { ShareReportRenderer.writeShareablePngUri(context, bmp) }
                            }
                            isBusy = false
                            uriResult.onSuccess { uri ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "分享装修进度长图"))
                                }.onFailure {
                                    onFeedback("无法拉起系统分享：${it.message}")
                                }
                            }.onFailure {
                                onFeedback("生成分享图片失败：${it.message}")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.terracotta, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.55f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("分享给家人", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}
