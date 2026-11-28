<script setup lang="ts">
/**
 * 消息气泡组件
 *
 * 支持 Markdown 渲染、代码块高亮、复制按钮。
 * 流式输出期间 AI 消息为空时显示"思考中"状态指示器。
 *
 * 渲染管线：marked（GFM + breaks 同步解析） → highlight.js 代码高亮 → DOMPurify 净化（防 XSS）。
 */
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { marked, type Tokens } from 'marked'
import DOMPurify, { type Config as PurifyConfig } from 'dompurify'
import hljs from 'highlight.js/lib/core'
// 按需注册常用语言（避免引入全部 ~600KB）
import javascript from 'highlight.js/lib/languages/javascript'
import typescript from 'highlight.js/lib/languages/typescript'
import java from 'highlight.js/lib/languages/java'
import python from 'highlight.js/lib/languages/python'
import xml from 'highlight.js/lib/languages/xml'
import json from 'highlight.js/lib/languages/json'
import bash from 'highlight.js/lib/languages/bash'
import sql from 'highlight.js/lib/languages/sql'
import yaml from 'highlight.js/lib/languages/yaml'
import markdown from 'highlight.js/lib/languages/markdown'
import 'highlight.js/styles/atom-one-dark.css'
import { useChatStore } from '@/stores/chat'
import type { MessageResp } from '@/api/chat'

const props = defineProps<{
  message: MessageResp
}>()

const chatStore = useChatStore()

// 注册 highlight.js 语言
hljs.registerLanguage('javascript', javascript)
hljs.registerLanguage('typescript', typescript)
hljs.registerLanguage('java', java)
hljs.registerLanguage('python', python)
hljs.registerLanguage('xml', xml)
hljs.registerLanguage('html', xml)
hljs.registerLanguage('json', json)
hljs.registerLanguage('bash', bash)
hljs.registerLanguage('shell', bash)
hljs.registerLanguage('sql', sql)
hljs.registerLanguage('yaml', yaml)
hljs.registerLanguage('yml', yaml)
hljs.registerLanguage('markdown', markdown)

/** 是否为用户消息 */
const isUser = computed(() => props.message.role === 'user')

/** 网络搜索引用来源（webSearch 增强时非空），转成 {index, url, host} 列表 */
const sources = computed(() =>
  (props.message.sources ?? []).map((url: string, i: number) => ({
    index: i + 1,
    url,
    host: safeHost(url),
  })),
)

/** 提取 URL 的主机名用于紧凑展示（非法 URL 回退原文） */
function safeHost(url: string): string {
  try {
    return new URL(url).hostname.replace(/^www\./, '')
  } catch {
    return url
  }
}

/** 知识库 RAG 引用来源（启用 RAG 时非空） */
const references = computed(() => props.message.references ?? [])

/** 引用条目展开状态（按索引记录，避免 computed 重建丢失状态） */
const expandedRefs = reactive(new Set<number>())

/** 切换引用条目展开/收起 */
function toggleReference(index: number) {
  if (expandedRefs.has(index)) {
    expandedRefs.delete(index)
  } else {
    expandedRefs.add(index)
  }
}

/** 引用相似度百分比（0~1 → 0~100%） */
function scorePercent(score: number): string {
  if (score == null || Number.isNaN(score)) return '-'
  return `${Math.round(score * 100)}%`
}

/** 是否处于"思考中"状态：流式输出中且本条 AI 消息内容为空 */
const isThinking = computed(
  () =>
    !isUser.value &&
    chatStore.isStreaming &&
    props.message.content === '' &&
    chatStore.messages[chatStore.messages.length - 1] === props.message,
)

/** 是否处于"正在生成"状态：流式输出中且本条 AI 消息已有部分内容 */
const isGenerating = computed(
  () =>
    !isUser.value &&
    chatStore.isStreaming &&
    props.message.content !== '' &&
    chatStore.messages[chatStore.messages.length - 1] === props.message,
)

// marked v18 renderer.code 签名：({ text, lang, escaped, ... }: Tokens.Code) => string
// text 是代码原文，lang 是语言标识（可能为空），escaped 用于 marked 内部转义标记
// originalCode 兜底需要完整 Code token（含 type/raw 字段），因此保留 token 引用
const renderer = new marked.Renderer()
const originalCode = renderer.code.bind(renderer)
renderer.code = (token: Tokens.Code): string => {
  const { text, lang } = token
  const language = (lang || '').trim().toLowerCase()
  try {
    if (language && hljs.getLanguage(language)) {
      const highlighted = hljs.highlight(text, { language, ignoreIllegals: true }).value
      return `<pre><code class="hljs language-${language}">${highlighted}</code></pre>`
    }
  } catch {
    // fallthrough to auto highlight
  }
  try {
    const highlighted = hljs.highlightAuto(text).value
    return `<pre><code class="hljs">${highlighted}</code></pre>`
  } catch {
    // 兜底：调用 marked 原始 renderer.code（接收完整 Code token）
    return originalCode(token)
  }
}
marked.setOptions({
  renderer,
  gfm: true,
  breaks: true,
  async: false,
})

/** 净化配置：允许常见 Markdown 输出标签，禁用危险属性 */
const purifyConfig: PurifyConfig = {
  ALLOWED_TAGS: [
    'p', 'br', 'hr', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
    'blockquote', 'ul', 'ol', 'li', 'pre', 'code', 'em', 'strong', 'del', 's',
    'a', 'img', 'table', 'thead', 'tbody', 'tr', 'th', 'td', 'span', 'div', 'sup', 'sub',
    'input',
  ],
  ALLOWED_ATTR: ['href', 'src', 'alt', 'title', 'class', 'target', 'rel', 'type', 'checked', 'disabled'],
  ALLOW_DATA_ATTR: false,
  FORBID_ATTR: ['style', 'onerror', 'onload', 'onclick', 'onmouseover'],
}

/** 渲染后的安全 HTML */
const renderedContent = computed(() => {
  if (props.message.role === 'user') {
    return escapeHtml(props.message.content)
  }
  try {
    // marked v18 TS 签名返回 string | Promise<string>，async:false 已强制同步运行，
    // 但类型仍是联合类型，DOMPurify.sanitize 接收 Promise 会被 toString 成 [object Promise]。
    // 用 as unknown as string 断言到 string，避免 v-html 绑定 Promise 对象。
    const raw = marked.parse(props.message.content, { async: false }) as unknown as string
    return DOMPurify.sanitize(raw, purifyConfig)
  } catch (e) {
    console.error('[MessageBubble][marked parse failed]', e)
    return escapeHtml(props.message.content)
  }
})

/** 简单 HTML 转义（用户消息） */
function escapeHtml(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/\n/g, '<br>')
}

/** 复制消息内容 */
function copyContent() {
  navigator.clipboard.writeText(props.message.content).then(
    () => ElMessage.success('已复制到剪贴板'),
    () => ElMessage.error('复制失败'),
  )
}

/** 耗时展示：超过 1 秒换成秒，和 Android 端一致 */
function formatLatency(ms: number): string {
  return ms >= 1000 ? `${(ms / 1000).toFixed(1)} s` : `${ms} ms`
}

/** 链接点击拦截：外部链接新窗口打开，避免 SPA 跳转 */
const bubbleRef = ref<HTMLDivElement>()
watch(
  () => renderedContent.value,
  () => {
    nextTick(() => {
      const root = bubbleRef.value
      if (!root) return
      root.querySelectorAll('a[href]').forEach((el) => {
        const a = el as HTMLAnchorElement
        if (/^https?:\/\//.test(a.href)) {
          a.target = '_blank'
          a.rel = 'noopener noreferrer'
        }
      })
    })
  },
  { immediate: true },
)
</script>

<template>
  <div class="message-bubble" :class="{ 'is-user': isUser, 'is-assistant': !isUser }" :data-message-id="message.messageId">
    <!-- AI 侧只留一个小星芒标记，不给回答套气泡（对齐 ChatGPT / Android 端） -->
    <div v-if="!isUser" class="assistant-mark" aria-hidden="true">✦</div>
    <div class="bubble-body">
      <div v-if="isThinking" class="bubble-status">正在思考…</div>
      <div v-else-if="isGenerating" class="bubble-status">正在生成…</div>
      <div ref="bubbleRef" class="bubble-content" v-html="renderedContent" />
      <!-- 网络搜索引用来源（webSearch 增强时展示） -->
      <div v-if="sources.length" class="bubble-sources">
        <span class="sources-title">参考来源</span>
        <a
          v-for="s in sources"
          :key="s.url"
          :href="s.url"
          target="_blank"
          rel="noopener noreferrer"
          class="source-link"
          :title="s.url"
        >
          {{ s.index }} · {{ s.host }}
        </a>
      </div>
      <!-- 知识库 RAG 引用来源标注（启用 RAG 时展示，点击展开分片内容） -->
      <div v-if="references.length" class="bubble-references">
        <span class="sources-title">知识库引用</span>
        <div
          v-for="(ref, i) in references"
          :key="ref.docId + '-' + i"
          class="reference-item"
          @click="toggleReference(i)"
        >
          <div class="reference-head">
            <span class="reference-index">{{ i + 1 }}</span>
            <span class="reference-docid" :title="ref.docId">doc: {{ ref.docId }}</span>
            <span class="reference-score">相似度 {{ scorePercent(ref.score) }}</span>
            <span class="reference-arrow" :class="{ expanded: expandedRefs.has(i) }">▾</span>
          </div>
          <div v-if="expandedRefs.has(i)" class="reference-content">{{ ref.content }}</div>
        </div>
      </div>
      <div class="bubble-footer">
        <button type="button" class="bubble-action" @click="copyContent">复制</button>
        <span v-if="props.message.latencyMs" class="bubble-latency">
          {{ formatLatency(props.message.latencyMs) }}
        </span>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* ============ 版式：用户右侧气泡，AI 直排正文 ============ */
.message-bubble {
  display: flex;
  gap: 12px;
  padding: 10px 0;
}
.message-bubble.is-user {
  justify-content: flex-end;
}

/* AI 星芒：26px 赤陶浅底圆 + 强调色符号，和 Android 端 AssistantMark 对齐 */
.assistant-mark {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  flex-shrink: 0;
  margin-top: 2px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 14px;
  line-height: 1;
}

.bubble-body {
  flex: 1;
  min-width: 0;
  max-width: 880px;
}
.is-user .bubble-body {
  flex: 0 1 auto;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  max-width: min(560px, 82%);
}

.bubble-status {
  font-size: 12px;
  color: var(--text-tertiary);
  margin-bottom: 6px;
}

.bubble-content {
  font-size: 15px;
  line-height: var(--line-height-relaxed);
  color: var(--text-primary);
  word-break: break-word;
}

/* 用户气泡：柔和底 + 右下角收口，不用主色大块填充 */
.is-user .bubble-content {
  padding: 10px 14px;
  background: var(--bg-subtle);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-bubble) var(--radius-bubble) 6px var(--radius-bubble);
  color: var(--text-primary);
  font-size: 14px;
  line-height: var(--line-height-normal);
}

/* ============ Markdown 排版 ============ */
.bubble-content :deep(pre) {
  background: #1b1a17;
  color: #e8e4da;
  padding: var(--space-3) var(--space-4);
  border-radius: var(--radius-lg);
  overflow-x: auto;
  margin: var(--space-3) 0;
}
.bubble-content :deep(pre code) {
  background: transparent;
  color: inherit;
  padding: 0;
}
.bubble-content :deep(code) {
  font-family: var(--font-mono);
  font-size: 13px;
  background: var(--color-accent-soft);
  color: var(--color-accent-strong);
  padding: 2px 6px;
  border-radius: 6px;
}
.bubble-content :deep(p) {
  margin: 0 0 10px;
}
.bubble-content :deep(p:last-child) {
  margin-bottom: 0;
}
.bubble-content :deep(h1),
.bubble-content :deep(h2),
.bubble-content :deep(h3),
.bubble-content :deep(h4) {
  margin: 20px 0 8px;
  font-weight: var(--font-weight-semibold);
  letter-spacing: -0.02em;
}
.bubble-content :deep(h1) { font-size: 24px; }
.bubble-content :deep(h2) { font-size: 20px; }
.bubble-content :deep(h3) { font-size: 17px; }
.bubble-content :deep(h4) { font-size: 15px; }
.bubble-content :deep(ul),
.bubble-content :deep(ol) {
  padding-left: var(--space-5);
  margin: 8px 0 12px;
}
.bubble-content :deep(li) {
  margin-bottom: 4px;
}
.bubble-content :deep(blockquote) {
  border-left: 2px solid var(--color-accent);
  background: var(--color-accent-soft);
  padding: 8px 14px;
  margin: 12px 0;
  border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
  color: var(--text-secondary);
}
.bubble-content :deep(table) {
  border-collapse: collapse;
  margin: 12px 0;
  width: 100%;
}
.bubble-content :deep(th),
.bubble-content :deep(td) {
  border: 1px solid var(--border-default);
  padding: 6px 10px;
  font-size: 13px;
  text-align: left;
}
.bubble-content :deep(th) {
  background: var(--bg-subtle);
  font-weight: var(--font-weight-medium);
}
.bubble-content :deep(a) {
  color: var(--color-accent-strong);
  text-decoration: none;
  border-bottom: 1px solid transparent;
}
.bubble-content :deep(a:hover) {
  border-bottom-color: var(--color-accent);
}

/* ============ 操作行：默认半透明，悬停变清晰 ============ */
.bubble-footer {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 6px;
  opacity: 0.55;
  transition: opacity var(--transition-fast);
}
.message-bubble:hover .bubble-footer {
  opacity: 1;
}

.bubble-action {
  padding: 0;
  border: none;
  background: none;
  font-size: 12px;
  color: var(--text-tertiary);
  cursor: pointer;
  transition: color var(--transition-fast);
}
.bubble-action:hover {
  color: var(--color-accent);
}

.bubble-latency {
  font-size: 11px;
  color: var(--text-quaternary);
}

/* ============ 搜索来源：胶囊 chips ============ */
.bubble-sources {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
}
.sources-title {
  width: 100%;
  font-size: 12px;
  color: var(--text-tertiary);
}
.source-link {
  font-size: 12px;
  color: var(--text-secondary);
  background: var(--bg-card);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-full);
  padding: 4px 10px;
  text-decoration: none;
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: border-color var(--transition-fast), color var(--transition-fast);
}
.source-link:hover {
  color: var(--color-accent-strong);
  border-color: var(--color-accent);
  text-decoration: none;
}

/* ============ 知识库引用：一张柔和卡片 + 分条 ============ */
.bubble-references {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 12px;
  padding: 10px 12px;
  background: var(--bg-subtle);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-lg);
}
.reference-item {
  border-radius: var(--radius-sm);
  padding: 6px 8px;
  cursor: pointer;
  transition: background var(--transition-fast);
}
.reference-item:hover {
  background: rgba(194, 96, 62, 0.06);
}
.reference-head {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
}
.reference-index {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: var(--color-accent-soft);
  color: var(--color-accent-strong);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  flex-shrink: 0;
}
.reference-docid {
  color: var(--text-secondary);
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.reference-score {
  margin-left: auto;
  color: var(--text-tertiary);
}
.reference-arrow {
  color: var(--text-tertiary);
  transition: transform var(--transition-fast);
}
.reference-arrow.expanded {
  transform: rotate(180deg);
}
.reference-content {
  margin-top: 8px;
  padding: 8px 10px;
  background: var(--bg-card);
  border-radius: var(--radius-sm);
  color: var(--text-secondary);
  font-size: 12px;
  line-height: 1.65;
  max-height: 220px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-word;
}

@media (max-width: 768px) {
  .is-user .bubble-body {
    max-width: 86%;
  }
  .bubble-content {
    font-size: 14px;
  }
}
</style>
