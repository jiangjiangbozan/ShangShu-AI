<script setup lang="ts">
/**
 * 消息输入框组件（每会话独立草稿）
 *
 * 支持 Enter 发送、Shift+Enter 换行、发送按钮、停止生成按钮。
 * 输入内容绑定到 chatStore.sessionDrafts[currentSessionId]，切换会话时不会丢失草稿。
 */
import { computed, ref } from 'vue'
import { ElButton, ElInput, ElSwitch, ElTooltip } from 'element-plus'
import { useChatStore } from '@/stores/chat'

const chatStore = useChatStore()
const inputRef = ref<InstanceType<typeof ElInput>>()

/**
 * 双向绑定当前会话的草稿。
 * - get: 从 store 读取当前 sessionId 对应的草稿
 * - set: 写回 store 的 sessionDrafts map
 * 切换会话时 currentSessionId 变化，computed 自动重算，输入框显示对应会话的草稿。
 */
const inputText = computed<string>({
  get() {
    const sid = chatStore.currentSessionId
    return sid == null ? '' : chatStore.getDraft(sid)
  },
  set(v: string) {
    const sid = chatStore.currentSessionId
    if (sid == null) return
    chatStore.setDraft(sid, v)
  },
})

/** 发送消息 */
function handleSend() {
  const text = inputText.value.trim()
  if (!text || chatStore.isStreaming) return
  if (chatStore.currentSessionId == null) return
  // sendMessage 内部会调用 clearDraft(currentSessionId) 清空草稿
  chatStore.sendMessage(text)
}

/** 键盘事件 */
function handleKeydown(event: Event) {
  const keyboardEvent = event as KeyboardEvent
  if (keyboardEvent.key === 'Enter' && !keyboardEvent.shiftKey) {
    event.preventDefault()
    handleSend()
  }
}

/** 停止生成 */
function handleStop() {
  chatStore.stopStreaming()
}

/** 网络搜索增强开关（读写 store，切换时由 store 持久化到 localStorage） */
const webSearchEnabled = computed<boolean>({
  get: () => chatStore.webSearchEnabled,
  set: () => chatStore.toggleWebSearch(),
})

</script>

<template>
  <div class="message-input">
    <!-- 悬浮 composer：一个圆角容器装输入框 + 底部工具行（对齐 ChatGPT / Android 端） -->
    <div class="composer">
      <el-input
        ref="inputRef"
        v-model="inputText"
        type="textarea"
        :rows="1"
        :autosize="{ minRows: 1, maxRows: 5 }"
        placeholder="输入消息…"
        :disabled="chatStore.isStreaming"
        class="composer-input"
        @keydown="handleKeydown"
      />
      <div class="composer-bar">
        <el-tooltip
          content="开启后发送消息会先搜索网络，把最新信息注入回答"
          placement="top-start"
        >
          <div class="composer-chip" :class="{ 'is-active': webSearchEnabled }">
            <el-switch v-model="webSearchEnabled" size="small" />
            <span>联网</span>
          </div>
        </el-tooltip>
        <div class="composer-spacer" />
        <el-button
          v-if="chatStore.isStreaming"
          class="stop-btn"
          circle
          @click="handleStop"
        >
          ■
        </el-button>
        <button
          v-else
          type="button"
          class="send-btn"
          :class="{ 'is-active': inputText.trim() }"
          :disabled="!inputText.trim()"
          aria-label="发送"
          @click="handleSend"
        >
          ↑
        </button>
      </div>
    </div>
    <div class="composer-hint">Enter 发送 · Shift + Enter 换行</div>
  </div>
</template>

<style scoped>
.message-input {
  padding: 12px 24px 16px;
  border-top: 1px solid var(--border-default);
  background: var(--bg-page);
}

/* composer：26px 圆角容器，聚焦时只换描边色，不加投影 */
.composer {
  max-width: 880px;
  margin: 0 auto;
  padding: 8px 10px 10px;
  background: var(--bg-card);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-composer);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
.composer:focus-within {
  border-color: var(--color-accent);
  box-shadow: 0 0 0 3px rgba(194, 96, 62, 0.08);
}

/* 输入框本体去掉 Element 的边框和内阴影，融进容器 */
.composer-input :deep(.el-textarea__inner) {
  border: none;
  box-shadow: none;
  background: transparent;
  padding: 8px 10px;
  resize: none;
  font-size: 15px;
  line-height: 1.6;
  color: var(--text-primary);
}
.composer-input :deep(.el-textarea__inner):focus {
  box-shadow: none;
}

.composer-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 4px 0 6px;
}

.composer-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 28px;
  padding: 0 10px;
  border: 1px solid var(--border-default);
  border-radius: var(--radius-full);
  background: var(--bg-card);
  color: var(--text-secondary);
  font-size: 12px;
  cursor: pointer;
  user-select: none;
  transition: border-color var(--transition-fast), color var(--transition-fast);
}
.composer-chip.is-active {
  border-color: var(--color-accent);
  color: var(--color-accent-strong);
  background: var(--color-accent-soft);
}
.composer-chip :deep(.el-switch) {
  --el-switch-on-color: var(--color-accent);
  --el-switch-off-color: var(--border-strong);
}

.composer-spacer {
  flex: 1;
}

.send-btn {
  width: 36px;
  height: 36px;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: var(--bg-subtle);
  color: var(--text-tertiary);
  font-size: 18px;
  line-height: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background var(--transition-fast), color var(--transition-fast), transform var(--transition-fast);
}
.send-btn.is-active {
  background: var(--color-primary);
  color: var(--text-inverse);
}
.send-btn.is-active:hover {
  transform: translateY(-1px);
}
.send-btn:disabled {
  cursor: default;
  opacity: 0.6;
}

.stop-btn {
  width: 36px;
  height: 36px;
  border: none;
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 14px;
}

.composer-hint {
  max-width: 880px;
  margin: 8px auto 0;
  text-align: center;
  font-size: 11px;
  color: var(--text-quaternary);
}
</style>