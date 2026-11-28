package com.example.aiagent.ui.chat

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aiagent.data.model.ChatSearchHit
import com.example.aiagent.data.model.MessageResp
import com.example.aiagent.data.model.SessionResp
import com.example.aiagent.data.model.TokenStatsResp
import com.example.aiagent.ui.chat.components.ACTION_GLYPH_INSET
import com.example.aiagent.ui.chat.components.VoiceRecordButton
import com.example.aiagent.ui.components.AssistantMark
import com.example.aiagent.ui.components.HairlineDivider
import com.example.aiagent.ui.components.Pill
import com.example.aiagent.ui.components.RoundIcon
import com.mikepenz.markdown.m3.Markdown
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** 会话列表预加载阈值：距离底部 N 项时触发加载更多。 */
private const val PREFETCH_THRESHOLD = 3

/**
 * AI 侧文字轨道：26dp 星芒 + 12dp 间距 = 38dp。
 * 正文、耗时、译文、操作栏统一对到这条线；操作栏的图标字形还要再减去
 * 触达区内的 7dp 居中留白，才能和文字左边缘像素级对齐。
 */
private val AI_TEXT_RAIL = 38.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    externalText: String? = null,
    onExternalTextConsumed: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingDelete by remember { mutableStateOf<SessionResp?>(null) }

    // 首次进入：加载会话列表 + Token 统计 + 知识库列表 + 模型列表
    LaunchedEffect(Unit) {
        viewModel.loadSessions()
        viewModel.loadTokenStats()
        viewModel.loadKnowledgeBases()
        viewModel.loadModels()
    }

    LaunchedEffect(uiState.error) {
        val msg = uiState.error
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                SessionListPane(
                    sessions = uiState.sessions,
                    currentSessionId = uiState.currentSessionId,
                    sessionDrafts = uiState.sessionDrafts,
                    hasMoreSessions = uiState.hasMoreSessions,
                    loadingMoreSessions = uiState.loadingMoreSessions,
                    onSelect = { id ->
                        viewModel.selectSession(id)
                        scope.launch { drawerState.close() }
                    },
                    onNew = {
                        viewModel.newSession()
                        scope.launch { drawerState.close() }
                    },
                    onDelete = { pendingDelete = it },
                    onLoadMore = { viewModel.loadMoreSessions() },
                )
            }
        },
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                ChatTopBar(
                    title = uiState.sessions
                        .firstOrNull { it.sessionId == uiState.currentSessionId }
                        ?.title?.ifBlank { "新对话" } ?: "新对话",
                    meta = listOfNotNull(
                        uiState.models.firstOrNull { it.id == uiState.currentModelId }?.name,
                        uiState.tokenStats?.let { "今日 ${it.totalTokens} tokens" },
                    ).joinToString(" · ").ifBlank { null },
                    kbActive = uiState.activeKbId != null,
                    onMenu = { scope.launch { drawerState.open() } },
                    onModel = { viewModel.toggleModelSelector() },
                    onKb = { viewModel.toggleKbSelector() },
                    onSearch = { viewModel.openSearch() },
                )
            },
        ) { innerPadding ->
            Column(modifier = Modifier.padding(innerPadding)) {
                // RAG 激活状态横幅
                if (uiState.activeKbId != null) {
                    RagBanner(
                        kbName = uiState.activeKbName,
                        onClose = { viewModel.deactivateKb() },
                    )
                }
                // 消息列表（权重填充剩余空间）
                Box(modifier = Modifier.weight(1f)) {
                    MessageListPane(
                        messages = uiState.messages,
                        streamingContent = uiState.streamingContent,
                        isStreaming = uiState.isStreaming,
                        loading = uiState.loading,
                        hasMoreMessages = uiState.hasMoreMessages,
                        loadingOlderMessages = uiState.loadingOlderMessages,
                        onLoadOlder = { viewModel.loadOlderMessages() },
                        highlightMessageId = viewModel.consumeHighlightMessageId(),
                        onQuote = { content -> viewModel.setQuoteContent(content) },
                        onRegenerate = { viewModel.regenerateLastMessage() },
                        onDelete = { msg -> viewModel.deleteMessage(msg) },
                        translations = uiState.translations,
                        translatingMessageIds = uiState.translatingMessageIds,
                        onTranslate = { messageId -> viewModel.translateMessage(messageId) },
                        onSuggestion = { prompt -> viewModel.sendMessage(prompt) },
                    )
                }
                // 引用预览
                if (uiState.quoteContent != null) {
                    QuotePreview(
                        content = uiState.quoteContent!!,
                        onDismiss = { viewModel.clearQuoteContent() },
                    )
                }
                // 输入区
                MessageInput(
                    sessionId = uiState.currentSessionId,
                    draft = uiState.currentSessionId?.let { uiState.sessionDrafts[it] } ?: "",
                    isStreaming = uiState.isStreaming,
                    webSearchEnabled = uiState.webSearchEnabled,
                    onDraftChange = { viewModel.setDraft(uiState.currentSessionId ?: 0, it) },
                    onSend = { viewModel.sendMessage(it) },
                    onStop = { viewModel.stopStreaming() },
                    onToggleWebSearch = { viewModel.toggleWebSearch() },
                    externalText = externalText,
                    onExternalTextConsumed = onExternalTextConsumed,
                )
            }
        }
    }

    // 知识库选择对话框
    if (uiState.showKbSelector) {
        KnowledgeBaseDialog(
            knowledgeBases = uiState.knowledgeBases,
            activeKbId = uiState.activeKbId,
            onSelect = { id, name -> viewModel.activateKb(id, name) },
            onDeactivate = { viewModel.deactivateKb() },
            onDismiss = { viewModel.toggleKbSelector() },
        )
    }

    // 模型选择对话框
    if (uiState.showModelSelector) {
        com.example.aiagent.ui.chat.components.ModelSelectorDialog(
            models = uiState.models,
            currentModelId = uiState.currentModelId,
            onSelect = { viewModel.selectModel(it) },
            onDismiss = { viewModel.toggleModelSelector() },
        )
    }

    // 全局搜索对话框
    if (uiState.showSearch) {
        GlobalSearchDialog(
            searchQuery = uiState.searchQuery,
            searchHits = uiState.searchHits,
            searchTotal = uiState.searchTotal,
            searchHasMore = uiState.searchHasMore,
            searching = uiState.searching,
            searchHistory = uiState.searchHistory,
            searchRoleFilter = uiState.searchRoleFilter,
            onQueryChange = { viewModel.searchChatHistory(it) },
            onJumpToHit = { viewModel.jumpToHit(it) },
            onHistoryClick = { viewModel.searchChatHistory(it) },
            onHistoryRemove = { viewModel.removeSearchHistory(it) },
            onHistoryClear = { viewModel.clearSearchHistory() },
            onRoleFilterChange = { viewModel.setSearchRoleFilter(it) },
            onDismiss = { viewModel.closeSearch() },
        )
    }

    // 删除确认对话框
    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除会话") },
            text = { Text("确定删除「${target.title.ifBlank { "新对话" }}」吗？此操作不可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSession(target.sessionId)
                    pendingDelete = null
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

/**
 * 顶栏：左侧会话标题 + 一行元信息，右侧三个极简图标（模型 / 知识库 / 搜索）。
 * 不用 Material TopAppBar——它的标题会左对齐到 16dp 且自带高度与滚动行为，视觉上和 ChatGPT 的窄顶栏差一截。
 */
@Composable
private fun ChatTopBar(
    title: String,
    meta: String?,
    kbActive: Boolean,
    onMenu: () -> Unit,
    onModel: () -> Unit,
    onKb: () -> Unit,
    onSearch: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIcon(
                icon = Icons.Filled.Menu,
                contentDescription = "会话列表",
                onClick = onMenu,
                size = 44.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!meta.isNullOrBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            RoundIcon(
                icon = Icons.Filled.SmartToy,
                contentDescription = "切换模型",
                onClick = onModel,
                size = 38.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RoundIcon(
                icon = Icons.Filled.Storage,
                contentDescription = "知识库",
                onClick = onKb,
                size = 38.dp,
                active = kbActive,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RoundIcon(
                icon = Icons.Filled.Search,
                contentDescription = "搜索",
                onClick = onSearch,
                size = 38.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HairlineDivider()
    }
}

/** RAG 激活状态横幅：不用大色块，只留一颗强调色圆点 + 一行小字，保持顶部干净。 */
@Composable
private fun RagBanner(kbName: String, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiary),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "知识库 · $kbName",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        RoundIcon(
            icon = Icons.Filled.Close,
            contentDescription = "关闭知识库",
            onClick = onClose,
            size = 30.dp,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 会话列表侧边栏（无限滚动）。 */
@Composable
private fun SessionListPane(
    sessions: List<SessionResp>,
    currentSessionId: Long?,
    sessionDrafts: Map<Long, String>,
    hasMoreSessions: Boolean,
    loadingMoreSessions: Boolean,
    onSelect: (Long) -> Unit,
    onNew: () -> Unit,
    onDelete: (SessionResp) -> Unit,
    onLoadMore: () -> Unit,
) {
    val listState = rememberLazyListState()

    // 无限滚动：接近底部时触发加载更多
    LaunchedEffect(listState) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= layout.totalItemsCount - PREFETCH_THRESHOLD
        }
            .distinctUntilChanged()
            .filter { it }
            .collect { onLoadMore() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 10.dp),
        ) {
            Text(
                text = "对话",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            RoundIcon(
                icon = Icons.Filled.Add,
                contentDescription = "新建会话",
                onClick = onNew,
                size = 38.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HairlineDivider()
        LazyColumn(
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 10.dp,
                end = 10.dp,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(sessions, key = { it.sessionId }) { session ->
                val draft = sessionDrafts[session.sessionId] ?: ""
                SessionItem(
                    session = session,
                    draft = draft,
                    selected = session.sessionId == currentSessionId,
                    onClick = { onSelect(session.sessionId) },
                    onDelete = { onDelete(session) },
                )
            }
            if (loadingMoreSessions) {
                item(key = "loading_more") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionItem(
    session: SessionResp,
    draft: String,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.title.ifBlank { "新对话" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = if (draft.isNotBlank()) {
                    "草稿 · ${draft.take(24)}"
                } else {
                    session.updateTime.take(16)
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (draft.isNotBlank()) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RoundIcon(
                icon = Icons.Filled.Delete,
                contentDescription = "删除会话",
                onClick = onDelete,
                size = 32.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

/** 消息列表。 */
@Composable
private fun MessageListPane(
    messages: List<MessageResp>,
    streamingContent: String,
    isStreaming: Boolean,
    loading: Boolean,
    hasMoreMessages: Boolean,
    loadingOlderMessages: Boolean,
    onLoadOlder: () -> Unit,
    highlightMessageId: Long? = null,
    onQuote: ((String) -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    onDelete: ((MessageResp) -> Unit)? = null,
    translations: Map<Long, String> = emptyMap(),
    translatingMessageIds: Set<Long> = emptySet(),
    onTranslate: ((Long) -> Unit)? = null,
    onSuggestion: ((String) -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    val totalItems = messages.size + (if (isStreaming) 1 else 0)

    // 触顶加载更早消息时记录的锚点：原顶部消息 ID 与其滚动偏移，
    // 加载完成后把该消息恢复到原位置，避免视口跳动。
    var anchorMessageId by remember { mutableStateOf<Long?>(null) }
    var anchorOffset by remember { mutableStateOf(0) }
    // 加载更早期间禁止自动滚底，否则列表长度变化会强制跳到末尾
    val isRestoringAnchor = anchorMessageId != null

    // 始终引用最新值，避免 LaunchedEffect 闭包捕获过期状态
    val currentMessages by rememberUpdatedState(messages)
    val currentHasMore by rememberUpdatedState(hasMoreMessages)
    val currentLoadingOlder by rememberUpdatedState(loadingOlderMessages)
    val currentOnLoadOlder by rememberUpdatedState(onLoadOlder)

    // 触顶（firstVisibleItemIndex == 0）时加载更早消息
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                if (currentHasMore && !currentLoadingOlder) {
                    val first = currentMessages.firstOrNull()?.messageId
                    if (first != null) {
                        anchorMessageId = first
                        anchorOffset = listState.firstVisibleItemScrollOffset
                        currentOnLoadOlder()
                    }
                }
            }
    }

    // 新消息追加 / 流式时自动滚底（加载更早期间跳过）
    LaunchedEffect(totalItems) {
        if (totalItems > 0 && !isRestoringAnchor) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    // 加载更早完成后，恢复锚点消息到原视口位置
    LaunchedEffect(messages.size, loadingOlderMessages) {
        val anchorId = anchorMessageId ?: return@LaunchedEffect
        val newIndex = messages.indexOfFirst { it.messageId == anchorId }
        if (newIndex >= 0) {
            listState.scrollToItem(newIndex, anchorOffset)
        }
        anchorMessageId = null
    }

    // 搜索跳转：滚动到高亮消息
    LaunchedEffect(highlightMessageId) {
        val msgId = highlightMessageId ?: return@LaunchedEffect
        val index = messages.indexOfFirst { it.messageId == msgId }
        if (index >= 0) {
            listState.animateScrollToItem(index)
        }
    }

    if (loading) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        }
        return
    }

    // 空态：不摆一个空列表，直接给欢迎语 + 建议问句（对齐 ChatGPT/Claude 首屏）
    if (messages.isEmpty() && !isStreaming) {
        ChatEmptyHero(onSuggestion = onSuggestion)
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 10.dp,
                bottom = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            items(messages, key = { it.messageId }) { msg ->
                MessageBubble(
                    msg = msg,
                    onQuote = onQuote,
                    onRegenerate = onRegenerate,
                    onDelete = { onDelete?.invoke(msg) },
                    translated = translations[msg.messageId],
                    translating = translatingMessageIds.contains(msg.messageId),
                    onTranslate = onTranslate,
                )
            }
            if (isStreaming) {
                item(key = "streaming") {
                    StreamingBubble(streamingContent)
                }
            }
        }
        // 顶部"加载更早"状态指示（浮层，不参与列表布局）
        if (loadingOlderMessages) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp))
                        Text(
                            text = "加载更早消息...",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

/** 首屏空态：一个克制的问候 + 两行建议问句胶囊，点一下直接发出。 */
@Composable
private fun ChatEmptyHero(onSuggestion: ((String) -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        AssistantMark(modifier = Modifier.size(34.dp))
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "有什么可以帮你？",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "直接提问，或者从下面挑一个开始。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onSuggestion != null) {
            Spacer(modifier = Modifier.height(30.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(
                        text = "总结核心要点",
                        onClick = { onSuggestion("帮我总结一段文字的核心要点") },
                    )
                    Pill(
                        text = "解释报错原因",
                        onClick = { onSuggestion("解释一下这个报错的原因和修复方式") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(
                        text = "润色成英文",
                        onClick = { onSuggestion("把这段话润色成地道的英文") },
                    )
                    Pill(
                        text = "制定学习计划",
                        onClick = { onSuggestion("帮我制定一周的学习计划") },
                    )
                }
            }
        }
    }
}

/** 提取 URL 主机名用于紧凑展示（非法 URL 回退原文）。 */
private fun hostOf(url: String): String = runCatching {
    java.net.URI(url).host?.removePrefix("www.") ?: url
}.getOrDefault(url)

/** 耗时展示：超过 1 秒换成秒，避免一长串 20557 ms 干扰阅读。 */
private fun formatLatency(ms: Long): String =
    if (ms >= 1000) String.format(java.util.Locale.US, "%.1f s", ms / 1000.0) else "$ms ms"

@Composable
private fun MessageBubble(
    msg: MessageResp,
    onQuote: ((String) -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    translated: String? = null,
    translating: Boolean = false,
    onTranslate: ((Long) -> Unit)? = null,
) {
    val isUser = msg.isUser
    Column(modifier = Modifier.fillMaxWidth()) {
        if (isUser) {
            // 用户消息：右侧柔和底小气泡，只给用户留气泡，AI 不套壳（ChatGPT/Claude 的做法）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.widthIn(max = 300.dp),
                ) {
                    Text(
                        text = msg.content,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        } else {
            // AI 消息：左侧星芒标记 + 直排正文，长段落不会挤在窄气泡里
            Row(modifier = Modifier.fillMaxWidth()) {
                AssistantMark(modifier = Modifier.padding(top = 2.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // AI 回答：使用富渲染组件（思考折叠 + 工具卡片 + Markdown）
                    com.example.aiagent.ui.chat.components.MessageContentRenderer(
                        content = msg.content,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // 网络搜索引用来源（webSearch 增强时非空）
                    if (msg.sources.isNotEmpty()) {
                        SourceChips(sources = msg.sources)
                    }
                    if (msg.latencyMs > 0) {
                        Text(
                            text = formatLatency(msg.latencyMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }

        // 译文卡片（点「译」后显示在原文下方；翻译中显示进度）
        if (!translated.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = if (isUser) 0.dp else AI_TEXT_RAIL),
                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.widthIn(max = 300.dp),
                ) {
                    Text(
                        text = translated,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        } else if (translating) {
            Text(
                text = "翻译中…",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, start = if (isUser) 0.dp else AI_TEXT_RAIL),
            )
        }

        // 消息操作栏：AI 侧对齐 38dp 文字轨道（再减去图标在触达区里的 7dp 内留白）；
        // 用户侧整体右移 7dp，让最右图标的字形贴住气泡右缘
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = 4.dp,
                    start = if (isUser) 0.dp else AI_TEXT_RAIL - ACTION_GLYPH_INSET,
                ),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        ) {
            com.example.aiagent.ui.chat.components.MessageActionBar(
                message = msg,
                modifier = Modifier.offset(x = if (isUser) ACTION_GLYPH_INSET else 0.dp),
                actions = com.example.aiagent.ui.chat.components.MessageActions(
                    onCopy = { /* 复制已在组件内部处理 */ },
                    onQuote = { onQuote?.invoke(msg.content) },
                    onRegenerate = { onRegenerate?.invoke() },
                    onDelete = { onDelete?.invoke() },
                    onTranslate = { onTranslate?.invoke(msg.messageId) },
                ),
            )
        }
    }
}

/** 引用预览条（显示被引用的内容，可点击关闭）。 */
@Composable
private fun QuotePreview(
    content: String,
    onDismiss: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Icon(
            Icons.AutoMirrored.Filled.Reply,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = content.take(60) + if (content.length > 60) "..." else "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        RoundIcon(
            icon = Icons.Filled.Close,
            contentDescription = "取消引用",
            onClick = onDismiss,
            size = 30.dp,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 流式输出：与正式 AI 消息同一版式，只多一个呼吸中的省略号表示还在生成。 */
@Composable
private fun StreamingBubble(content: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        AssistantMark(modifier = Modifier.padding(top = 2.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (content.isBlank()) {
                Text(
                    text = "正在思考…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Markdown(
                    content = content,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * 网络搜索引用来源：横向滑动的来源卡片列表。
 * 每张卡片显示序号 + 域名，超出气泡宽度时可左右滑动。
 */
@Composable
private fun SourceChips(sources: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "参考来源",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            sources.forEachIndexed { index, url ->
                val host = hostOf(url).let { if (it.length > 16) it.take(15) + "…" else it }
                Pill(
                    text = "${index + 1}  $host",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 消息输入区（支持草稿保存 + 流式停止 + 网络搜索开关）。 */
@Composable
private fun MessageInput(
    sessionId: Long?,
    draft: String,
    isStreaming: Boolean,
    webSearchEnabled: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onToggleWebSearch: () -> Unit,
    externalText: String? = null,
    onExternalTextConsumed: () -> Unit = {},
) {
    var text by rememberSaveable(sessionId) { mutableStateOf(draft) }

    // 当草稿从外部加载/变化时同步到本地 text
    LaunchedEffect(sessionId, draft) {
        if (draft != text) text = draft
    }

    LaunchedEffect(externalText) {
        if (!externalText.isNullOrBlank()) {
            text = externalText
            sessionId?.let { onDraftChange(externalText) }
            onExternalTextConsumed()
        }
    }

    val canSend = text.isNotBlank()

    // 悬浮输入条：一个圆角容器同时装输入框与工具行（联网 / 语音 / 发送），对齐 ChatGPT 的 composer
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
        ) {
            Column {
                TextField(
                    value = text,
                    onValueChange = { newValue ->
                        text = newValue
                        sessionId?.let { onDraftChange(newValue) }
                    },
                    placeholder = {
                        Text(
                            text = "输入消息…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    },
                    minLines = 1,
                    maxLines = 5,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        cursorColor = MaterialTheme.colorScheme.tertiary,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pill(
                        text = "联网",
                        selected = webSearchEnabled,
                        onClick = onToggleWebSearch,
                        leadingIcon = Icons.Filled.Public,
                        tint = if (webSearchEnabled) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    // 语音转写：按住说话，松开转文字
                    VoiceRecordButton(
                        onTranscriptionResult = { transcribed -> text = transcribed },
                        onError = { /* 错误在组件内部提示 */ },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    // 发送 / 停止：墨黑实心圆钮，不可发送时降为柔和底
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isStreaming -> MaterialTheme.colorScheme.surfaceVariant
                                    canSend -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                            )
                            .clickable(enabled = isStreaming || canSend) {
                                if (isStreaming) {
                                    onStop()
                                } else {
                                    onSend(text)
                                    text = ""
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isStreaming) Icons.Filled.Stop else Icons.AutoMirrored.Filled.Send,
                            contentDescription = if (isStreaming) "停止生成" else "发送",
                            modifier = Modifier.size(18.dp),
                            tint = if (!isStreaming && canSend) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

/** 知识库选择对话框。 */
@Composable
private fun KnowledgeBaseDialog(
    knowledgeBases: List<com.example.aiagent.data.model.KnowledgeBaseResp>,
    activeKbId: Long?,
    onSelect: (Long, String) -> Unit,
    onDeactivate: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("RAG 知识库") },
        text = {
            Column {
                if (activeKbId != null) {
                    Text(
                        "当前已激活知识库，对话将基于知识库内容回答",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onDeactivate, modifier = Modifier.fillMaxWidth()) {
                        Text("关闭 RAG")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (knowledgeBases.isEmpty()) {
                    Text("暂无可用知识库")
                } else {
                    knowledgeBases.forEach { kb ->
                        Surface(
                            onClick = { onSelect(kb.id, kb.name) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = if (kb.id == activeKbId) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(kb.name, fontWeight = FontWeight.Bold)
                                if (kb.description.isNotBlank()) {
                                    Text(
                                        kb.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    "${kb.documentCount} 文档 / ${kb.chunkCount} 分片",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

/** 全局搜索对话框（含搜索历史：展示/再次搜索/单条删除/清空）。 */
@Composable
private fun GlobalSearchDialog(
    searchQuery: String,
    searchHits: List<ChatSearchHit>,
    searchTotal: Int,
    searchHasMore: Boolean,
    searching: Boolean,
    searchHistory: List<String>,
    searchRoleFilter: String?,
    onQueryChange: (String) -> Unit,
    onJumpToHit: (ChatSearchHit) -> Unit,
    onHistoryClick: (String) -> Unit,
    onHistoryRemove: (String) -> Unit,
    onHistoryClear: () -> Unit,
    onRoleFilterChange: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("全局搜索历史对话") },
        text = {
            Column {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("输入关键词…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                // 角色筛选：全部 / 用户 / AI
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(null to "全部", "user" to "用户", "assistant" to "AI").forEach { (role, label) ->
                        val selected = searchRoleFilter == role
                        Surface(
                            onClick = { onRoleFilterChange(role) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                // 搜索结果统计
                if (searchTotal > 0) {
                    Text(
                        "找到 $searchTotal 条结果",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                when {
                    searching -> {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                    }

                    // 已有关键词：显示搜索结果（或无结果提示）
                    searchQuery.isNotBlank() -> {
                        if (searchHits.isEmpty()) {
                            Text("无结果", style = MaterialTheme.typography.bodySmall)
                        } else {
                            LazyColumn {
                                items(searchHits) { hit ->
                                    SearchHitItem(hit = hit, keyword = searchQuery, onClick = { onJumpToHit(hit) })
                                }
                            }
                        }
                    }

                    // 无关键词且有历史：展示搜索历史
                    searchHistory.isNotEmpty() -> {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    "搜索历史",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onHistoryClear) {
                                    Text("清空", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            LazyColumn {
                                items(searchHistory) { keyword ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = keyword,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onHistoryClick(keyword) }
                                                .padding(vertical = 6.dp),
                                        )
                                        IconButton(
                                            onClick = { onHistoryRemove(keyword) },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "删除该记录",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> Text(
                        "暂无搜索历史",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

@Composable
private fun SearchHitItem(hit: ChatSearchHit, keyword: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(8.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row {
                Text(
                    text = if (hit.role == "user") "用户" else "AI",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (hit.role == "user") MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.secondary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (!hit.title.isNullOrBlank()) {
                    Text(
                        text = hit.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = hit.createTime ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (!hit.highlight.isNullOrBlank()) parseEsHighlight(hit.highlight) else highlightKeyword(hit.content, keyword),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 高亮关键词（背景色 + 加粗，用于搜索结果展示）。 */
private fun highlightKeyword(content: String, keyword: String): AnnotatedString {
    if (keyword.isBlank()) return AnnotatedString(content)
    val highlightStyle = SpanStyle(
        fontWeight = FontWeight.Bold,
        background = Color(0xFFFFF3B0),
    )
    return buildAnnotatedString {
        var remaining = content
        val kw = keyword.trim().lowercase()
        while (remaining.isNotEmpty()) {
            val idx = remaining.lowercase().indexOf(kw)
            if (idx < 0) {
                append(remaining)
                break
            }
            append(remaining.substring(0, idx))
            withStyle(highlightStyle) {
                append(remaining.substring(idx, idx + keyword.trim().length))
            }
            remaining = remaining.substring(idx + keyword.trim().length)
        }
    }
}

/** 解析 ES 返回的 <em> 高亮标签为 AnnotatedString。 */
private fun parseEsHighlight(html: String): AnnotatedString {
    val highlightStyle = SpanStyle(
        fontWeight = FontWeight.Bold,
        background = Color(0xFFFFF3B0),
    )
    val emOpen = "<em>"
    val emClose = "</em>"
    return buildAnnotatedString {
        var remaining = html
        while (remaining.isNotEmpty()) {
            val openIdx = remaining.indexOf(emOpen)
            if (openIdx < 0) {
                append(remaining)
                break
            }
            append(remaining.substring(0, openIdx))
            val afterOpen = remaining.substring(openIdx + emOpen.length)
            val closeIdx = afterOpen.indexOf(emClose)
            if (closeIdx < 0) {
                withStyle(highlightStyle) { append(afterOpen) }
                break
            }
            withStyle(highlightStyle) { append(afterOpen.substring(0, closeIdx)) }
            remaining = afterOpen.substring(closeIdx + emClose.length)
        }
    }
}
