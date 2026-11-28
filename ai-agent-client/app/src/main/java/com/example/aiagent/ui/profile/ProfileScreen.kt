package com.example.aiagent.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aiagent.core.storage.AuthState
import com.example.aiagent.core.storage.SessionManager
import com.example.aiagent.ui.auth.AuthViewModel
import com.example.aiagent.ui.components.HairlineDivider
import com.example.aiagent.ui.components.Pill
import com.example.aiagent.ui.components.SectionHeader
import com.example.aiagent.ui.components.SoftCard
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/*
 * 「我的」页版式：身份头部（不做大卡）→ 用量卡 → 工具分组卡 → 账户与安全卡。
 * 参考 ChatGPT 设置页的分组列表与 Claude 的克制排版：卡片之间靠留白分组，卡内靠发丝线分条，不用一卡一条。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: AuthViewModel,
    profileViewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.factory()),
    onNavigateToMemory: () -> Unit = {},
    onNavigateToCharacters: () -> Unit = {},
    onNavigateToSkillMarket: () -> Unit = {},
    onNavigateToLiveTranslate: () -> Unit = {},
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val uiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val user = (authState as? AuthState.LoggedIn)?.user
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboardManager =
        LocalContext.current.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    var showLogoutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { profileViewModel.loadStats() }
    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            profileViewModel.clearError()
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("退出登录") },
            text = { Text("确定要退出登录吗？") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout()
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("取消") }
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 24.dp, bottom = 36.dp),
        ) {
            // 身份头部：头像 + 用户名 + 邮箱，不加卡片，靠留白立住
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = user?.username?.firstOrNull()?.uppercase() ?: "?",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.username ?: "未登录",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = user?.email ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(26.dp))

            // 用量：一张卡容纳周期切换 + 三项主指标 + 会话/消息副指标
            SoftCard(padding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "用量",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("today" to "今日", "week" to "本周", "month" to "本月")
                            .forEach { (period, label) ->
                                Pill(
                                    text = label,
                                    selected = uiState.tokenPeriod == period,
                                    onClick = { profileViewModel.setPeriod(period) },
                                )
                            }
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (uiState.loading) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatBox("总 Token", formatNumber(uiState.totalTokens))
                        StatBox("输入", formatNumber(uiState.promptTokens))
                        StatBox("输出", formatNumber(uiState.completionTokens))
                    }
                    Spacer(Modifier.height(16.dp))
                    HairlineDivider()
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Text(
                            text = "会话 ${uiState.sessionCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "消息 ${uiState.totalMessages}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionHeader(title = "工具", modifier = Modifier.padding(bottom = 10.dp))
            SoftCard(padding = PaddingValues(0.dp)) {
                ProfileNavRow(
                    icon = Icons.Filled.Psychology,
                    title = "我的记忆",
                    subtitle = "管理 AI 记住的偏好和信息",
                    onClick = onNavigateToMemory,
                )
                HairlineDivider(Modifier.padding(start = 56.dp))
                ProfileNavRow(
                    icon = Icons.Filled.TheaterComedy,
                    title = "角色卡",
                    subtitle = "创建和管理 AI 角色设定",
                    onClick = onNavigateToCharacters,
                )
                HairlineDivider(Modifier.padding(start = 56.dp))
                ProfileNavRow(
                    icon = Icons.Filled.Extension,
                    title = "技能市场",
                    subtitle = "浏览和管理 AI 技能插件",
                    onClick = onNavigateToSkillMarket,
                )
                HairlineDivider(Modifier.padding(start = 56.dp))
                ProfileNavRow(
                    icon = Icons.Filled.Mic,
                    title = "实时同传",
                    subtitle = "说话即出双语字幕",
                    onClick = onNavigateToLiveTranslate,
                )
            }

            Spacer(Modifier.height(24.dp))
            SectionHeader(title = "账户", modifier = Modifier.padding(bottom = 10.dp))
            SoftCard(padding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                InfoRow(icon = Icons.Filled.Email, label = "邮箱", value = user?.email ?: "-")
                InfoRow(
                    icon = Icons.Filled.Schedule,
                    label = "最后登录",
                    value = user?.lastLoginAt?.let { formatDate(it) } ?: "-",
                )
                InfoRow(
                    icon = Icons.Filled.Person,
                    label = "用户 ID",
                    value = user?.userId?.toString() ?: "-",
                )
                InfoRow(
                    icon = Icons.Filled.Key,
                    label = "访问令牌",
                    value = if (uiState.showApiKey) {
                        val token = SessionManager.accessToken
                        if (token != null && token.length > 20) token.take(20) + "..." else "***"
                    } else {
                        "••••••••••"
                    },
                    trailing = {
                        IconButton(
                            onClick = { profileViewModel.toggleApiKey() },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = if (uiState.showApiKey) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                },
                                contentDescription = "显示或隐藏令牌",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                SessionManager.accessToken?.let { token ->
                                    clipboardManager.setPrimaryClip(ClipData.newPlainText("", token))
                                    scope.launch { snackbarHostState.showSnackbar("已复制到剪贴板") }
                                }
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "复制令牌",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
                HairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLogoutDialog = true }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "退出登录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

/** 工具分组里的一行：图标 + 标题/说明 + 右箭头。 */
@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
    }
}

/** 键值行：左标签 + 右值，可选尾部动作（显示/复制令牌）。 */
@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke()
    }
}

/** 指标块：大数字 + 小标签，居中对齐。 */
@Composable
private fun StatBox(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatNumber(n: Long): String = when {
    n >= 10000 -> "${"%.1f".format(n / 1000.0)}k"
    n >= 1000 -> "${"%.1f".format(n / 1000.0)}k"
    else -> n.toString()
}

private fun formatDate(dateStr: String): String = try {
    val input = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
    val output = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    output.format(input.parse(dateStr)!!)
} catch (_: Exception) {
    dateStr
}
