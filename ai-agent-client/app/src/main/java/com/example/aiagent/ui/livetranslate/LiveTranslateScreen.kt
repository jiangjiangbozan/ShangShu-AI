package com.example.aiagent.ui.livetranslate

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aiagent.ui.components.EmptyState
import com.example.aiagent.ui.components.HairlineDivider
import com.example.aiagent.ui.components.Pill
import com.example.aiagent.ui.components.RoundIcon
import com.example.aiagent.ui.livetranslate.LiveTranslateViewModel.UiState

/**
 * 实时同传页：顶部状态栏 + 语言胶囊 + 双语字幕流 + 底部单个圆形采集键。
 *
 * 使用流程：进入页面授权麦克风 → 选择目标语言 → 点击麦克风开始 → 说话即出双语字幕 →
 * 点击停止（上游吐完剩余译文后自动收尾）。
 *
 * @author add-live-translate
 */
@Composable
fun LiveTranslateScreen(onBack: () -> Unit) {
    val viewModel: LiveTranslateViewModel = viewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) viewModel.start()
    }

    val running = state.phase == UiState.Phase.RUNNING ||
        state.phase == UiState.Phase.CONNECTING ||
        state.phase == UiState.Phase.FINISHING

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            TranslateTopBar(
                onBack = onBack,
                subtitle = if (running) {
                    "同传中 · ${formatDuration(state.audioSeconds)}"
                } else {
                    "共 ${state.captions.size} 条字幕"
                },
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(14.dp))

                Text(
                    text = "翻译成",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LANGUAGE_OPTIONS.forEach { (code, label) ->
                        Pill(
                            text = label,
                            selected = state.lang == code,
                            onClick = { viewModel.updateLang(code) },
                        )
                    }
                }

                state.error?.let { error ->
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                        )
                        Text(
                            text = error,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            // 字幕流：原文降级为小字，译文是阅读主体；条目之间只用发丝线分隔
            val listState = rememberLazyListState()
            LaunchedEffect(state.captions.size) {
                if (state.captions.isNotEmpty()) {
                    listState.animateScrollToItem(state.captions.size - 1)
                }
            }
            if (state.captions.isEmpty()) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    EmptyState(
                        title = when (state.phase) {
                            UiState.Phase.IDLE -> "准备就绪"
                            UiState.Phase.CONNECTING -> "正在连接…"
                            UiState.Phase.RUNNING -> "正在聆听"
                            UiState.Phase.FINISHING -> "正在收尾…"
                            UiState.Phase.FINISHED -> "本次同传已结束"
                        },
                        subtitle = when (state.phase) {
                            UiState.Phase.IDLE -> "选好语言，点击下方麦克风开始。"
                            UiState.Phase.CONNECTING -> "马上就好。"
                            UiState.Phase.RUNNING -> "请开始说话，字幕会实时出现在这里。"
                            UiState.Phase.FINISHING -> "等待最后一段译文返回。"
                            UiState.Phase.FINISHED -> "可以再次点击开始新一段。"
                        },
                        icon = Icons.Filled.Mic,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                ) {
                    items(state.captions, key = { it.id }) { caption ->
                        CaptionRow(caption)
                        HairlineDivider(Modifier.padding(vertical = 2.dp))
                    }
                }
            }

            // 底部控制区：只留一个圆形采集键 + 一行状态提示
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            if (running) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                        )
                        .clickable {
                            when {
                                running -> viewModel.stop()
                                !hasMicPermission -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                else -> viewModel.start()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (running) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (running) "停止" else "开始",
                        modifier = Modifier.size(26.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = when {
                        running -> "点击停止，剩余译文会自动收尾"
                        state.phase == UiState.Phase.FINISHED -> "已结束，可再次开始"
                        else -> "点击开始同传"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 顶栏：返回钮 + 标题 + 一行状态，底部发丝线收口。 */
@Composable
private fun TranslateTopBar(onBack: () -> Unit, subtitle: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIcon(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onBack,
                size = 44.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "实时同传",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(44.dp))
        }
        HairlineDivider()
    }
}

/** 一条字幕：原文小字降级、译文大字突出，不加卡片。 */
@Composable
private fun CaptionRow(caption: LiveTranslateViewModel.Caption) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 14.dp),
    ) {
        if (caption.source.isNotBlank()) {
            Text(
                text = caption.source,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (caption.translation.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = caption.translation,
                fontSize = 18.sp,
                lineHeight = 28.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun formatDuration(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%02d:%02d".format(m, s)
}

private val LANGUAGE_OPTIONS = listOf(
    "en" to "英语",
    "zh" to "中文",
    "ja" to "日语",
    "ko" to "韩语",
)
