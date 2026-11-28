package com.example.aiagent.ui.chat.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * 消息操作回调
 */
data class MessageActions(
    val onCopy: () -> Unit = {},
    val onQuote: () -> Unit = {},
    val onRegenerate: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onTranslate: () -> Unit = {},
)

/** 操作图标的触达区边长；图标 18dp 居中，所以字形左内边距为 (32-18)/2 = 7dp。 */
private val ACTION_TOUCH_SIZE = 32.dp
private val ACTION_GLYPH_SIZE = 18.dp
val ACTION_GLYPH_INSET = (ACTION_TOUCH_SIZE - ACTION_GLYPH_SIZE) / 2

/**
 * 消息操作按钮组
 * 借鉴 Operit 的消息操作设计：复制、引用、重新生成、删除
 *
 * 不用 IconButton：M3 的 IconButton 会强制 48dp 最小触达区，32dp 的视觉按钮会被撑成
 * 48dp 的布局槽，图标字形整体内缩 16dp，导致操作栏和正文左边缘对不齐。这里用
 * Box + clickable 自己控制尺寸，字形只内缩 7dp。
 */
@Composable
fun MessageActionBar(
    message: com.example.aiagent.data.model.MessageResp,
    actions: MessageActions,
    modifier: Modifier = Modifier,
    isStreaming: Boolean = false,
) {
    val context = LocalContext.current

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionIcon(
            icon = Icons.Filled.ContentCopy,
            contentDescription = "复制",
            onClick = {
                copyToClipboard(context, message.content)
                actions.onCopy()
            },
        )

        ActionIcon(
            icon = Icons.Filled.Translate,
            contentDescription = "翻译",
            onClick = actions.onTranslate,
        )

        if (!isStreaming) {
            ActionIcon(
                icon = Icons.AutoMirrored.Filled.Reply,
                contentDescription = "引用",
                onClick = actions.onQuote,
            )
        }

        // 语音播报按钮（仅对 AI 消息可用）
        if (message.role == "assistant" && !isStreaming) {
            VoicePlayButton(
                text = message.content,
                modifier = Modifier.size(ACTION_TOUCH_SIZE),
            )
        }

        if (message.role == "assistant" && !isStreaming) {
            ActionIcon(
                icon = Icons.Filled.Refresh,
                contentDescription = "重新生成",
                onClick = actions.onRegenerate,
            )
        }

        if (!isStreaming) {
            ActionIcon(
                icon = Icons.Filled.Delete,
                contentDescription = "删除",
                onClick = actions.onDelete,
                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
            )
        }
    }
}

/** 28dp 触达区 + 16dp 图标的紧凑操作钮，不参与 M3 的 48dp 最小触达区规则。 */
@Composable
private fun ActionIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(
        modifier = Modifier
            .size(ACTION_TOUCH_SIZE)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(ACTION_GLYPH_SIZE),
            tint = tint,
        )
    }
}

/**
 * 复制文本到剪贴板
 */
private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("消息内容", text)
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
}
