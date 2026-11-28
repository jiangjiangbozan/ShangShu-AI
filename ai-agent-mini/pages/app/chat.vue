<script setup lang="ts">
/**
 * 公开应用聊天页
 *
 * 由扫码 scene 或分享路径进入，只按 publicCode 获取公开配置并调用 SSE 聊天入口。
 * 会话内容仅保存在当前页面，不写入公共知识库。
 */
import { nextTick, ref } from 'vue'
import {
  onLoad,
  onShareAppMessage,
  onShareTimeline,
  onUnload,
} from '@dcloudio/uni-app'
import NavBar from '@/components/common/NavBar.vue'
import {
  getPublicApp,
  parsePublicCode,
  sendPublicMessageStream,
} from '@/api/publicApp'
import type { PublicApp } from '@/types/publicApp'

/** 页面内消息 */
interface AppMessage {
  content: string
  role: 'user' | 'assistant'
}

/** 历史消息参与上下文的最大条数 */
const MAX_HISTORY = 12
/** 滚动到底部使用的足够大数值 */
const SCROLL_BOTTOM = 999999

const app = ref<PublicApp | null>(null)
const errorMessage = ref('')
const inputText = ref('')
const messages = ref<AppMessage[]>([])
const publicCode = ref('')
const scrollTop = ref(0)
const sending = ref(false)
let streamTask: UniApp.RequestTask | null = null

onLoad((query) => {
  publicCode.value = parsePublicCode(query.scene ?? query.publicCode)
  if (!publicCode.value) {
    errorMessage.value = '二维码或分享链接缺少应用标识'
    return
  }
  loadApp()
})

onUnload(() => {
  streamTask?.abort()
  streamTask = null
})

onShareAppMessage(() => ({
  title: app.value ? `来试试 ${app.value.name}` : 'ShangShu AI 应用',
  path: `/pages/app/chat?scene=${encodeURIComponent(publicCode.value)}`,
}))

onShareTimeline(() => ({
  title: app.value ? `来试试 ${app.value.name}` : 'ShangShu AI 应用',
  query: `publicCode=${encodeURIComponent(publicCode.value)}`,
}))

/** 加载公开应用配置 */
async function loadApp() {
  try {
    app.value = await getPublicApp(publicCode.value)
  } catch (error: unknown) {
    errorMessage.value = error instanceof Error ? error.message : '应用加载失败'
  }
}

/** 构造历史上下文 */
function buildHistory(): Array<{ content: string; role: string }> {
  return messages.value
    .filter((message) => message.content.length > 0)
    .slice(-MAX_HISTORY)
    .map((message) => ({ content: message.content, role: message.role }))
}

/** 滚动到底部 */
function scrollToBottom() {
  nextTick(() => {
    scrollTop.value = SCROLL_BOTTOM
  })
}

/** 发送消息 */
function sendMessage() {
  const text = inputText.value.trim()
  if (!text || sending.value || !publicCode.value) return

  const history = buildHistory()
  inputText.value = ''
  messages.value.push({ role: 'user', content: text })
  const answer: AppMessage = { role: 'assistant', content: '' }
  messages.value.push(answer)
  sending.value = true
  errorMessage.value = ''
  scrollToBottom()

  streamTask = sendPublicMessageStream(publicCode.value, text, history, {
    onMessage: (content) => {
      answer.content += content
      scrollToBottom()
    },
    onDone: () => {
      sending.value = false
      streamTask = null
      scrollToBottom()
    },
    onError: (message) => {
      sending.value = false
      streamTask = null
      if (!answer.content) answer.content = `[错误] ${message}`
      errorMessage.value = message
    },
    onClose: () => {
      sending.value = false
      streamTask = null
    },
  })
}

/** 停止生成 */
function stopMessage() {
  streamTask?.abort()
  streamTask = null
  sending.value = false
}
</script>

<template>
  <view class="public-app">
    <NavBar :title="app?.name || 'AI 应用'" show-back />

    <view v-if="errorMessage && !app" class="public-app__error">{{ errorMessage }}</view>

    <scroll-view scroll-y class="public-app__list" :scroll-top="scrollTop">
      <view v-if="!messages.length" class="public-app__empty">
        <text class="public-app__empty-title">{{ app?.name || 'AI 应用' }}</text>
        <text class="public-app__empty-tip">{{ app?.description || '开始提问吧' }}</text>
      </view>
      <view v-else class="public-app__messages">
        <view
          v-for="(message, index) in messages"
          :key="index"
          class="message-row"
          :class="message.role === 'user' ? 'is-user' : 'is-assistant'"
        >
          <view v-if="message.role !== 'user'" class="assistant-mark"><text>✦</text></view>
          <view class="message" :class="message.role === 'user' ? 'message--user' : 'message--assistant'">
            <text class="message__content">{{ message.content || '生成中…' }}</text>
          </view>
        </view>
      </view>
    </scroll-view>

    <view class="public-app__input">
      <view class="composer">
        <textarea
          v-model="inputText"
          class="public-app__textarea"
          placeholder="输入你的问题…"
          :auto-height="true"
          :maxlength="2000"
        />
        <view class="composer__bar">
          <view class="composer-spacer" />
          <view v-if="sending" class="composer__send composer__send--stop" @tap="stopMessage">
            <text class="composer__send-glyph">■</text>
          </view>
          <view
            v-else
            class="composer__send"
            :class="{ 'is-active': inputText.trim() }"
            @tap="sendMessage"
          >
            <text class="composer__send-glyph">↑</text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<style lang="scss" scoped>
@import '@/styles/tokens.scss';

.public-app {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background-color: $bg-page;
}

.public-app__error {
  margin: $space-3;
  padding: $space-3;
  color: $color-danger;
  background-color: $color-danger-soft;
  border-radius: $radius-xl;
  font-size: $font-size-sm;
}

.public-app__list {
  flex: 1;
  padding: $space-3;
}

.public-app__empty {
  padding-top: $space-10;
  text-align: center;
}

.public-app__empty-title {
  display: block;
  font-size: 48rpx;
  font-weight: $font-weight-semibold;
  letter-spacing: -0.02em;
  color: $text-primary;
}

.public-app__empty-tip {
  display: block;
  margin-top: $space-2;
  font-size: $font-size-sm;
  color: $text-tertiary;
}

.public-app__messages {
  display: flex;
  flex-direction: column;
  gap: $space-3;
}

/* 用户右侧柔和气泡，AI 直排 + 星芒 */
.message-row {
  display: flex;
  gap: $space-2;
  align-items: flex-start;
}

.message-row.is-user {
  justify-content: flex-end;
}

.assistant-mark {
  width: 52rpx;
  height: 52rpx;
  border-radius: $radius-full;
  flex-shrink: 0;
  background-color: $color-accent-soft;
  display: flex;
  align-items: center;
  justify-content: center;

  text {
    font-size: 28rpx;
    line-height: 1;
    color: $color-accent;
  }
}

.message {
  padding: $space-2 $space-3;
  border-radius: $radius-bubble;
  background-color: $bg-card;
}

.message--user {
  max-width: 82%;
  background-color: $bg-subtle;
  border: 2rpx solid $border-default;
  border-bottom-right-radius: 12rpx;
}

.message--assistant {
  flex: 1;
  min-width: 0;
  padding: 0;
  background-color: transparent;
}

.message__content {
  font-size: $font-size-md;
  line-height: $line-height-relaxed;
  color: $text-primary;
  white-space: pre-wrap;
  word-break: break-word;
}

/* 悬浮 composer */
.public-app__input {
  padding: $space-2 $space-3;
  background-color: $bg-page;
  border-top: 2rpx solid $border-default;
}

.composer {
  padding: $space-1 $space-2 $space-2;
  background-color: $bg-card;
  border: 2rpx solid $border-default;
  border-radius: $radius-composer;
}

.public-app__textarea {
  width: 100%;
  min-height: 72rpx;
  padding: $space-1 $space-2;
  font-size: $font-size-base;
  line-height: $line-height-normal;
  color: $text-primary;
  background-color: transparent;
  box-sizing: border-box;
}

.composer__bar {
  display: flex;
  align-items: center;
  padding: 0 4rpx;
}

.composer-spacer {
  flex: 1;
}

.composer__send {
  width: 68rpx;
  height: 68rpx;
  border-radius: $radius-full;
  background-color: $bg-subtle;
  display: flex;
  align-items: center;
  justify-content: center;

  &.is-active {
    background-color: $color-primary;

    .composer__send-glyph {
      color: $text-inverse;
    }
  }

  &--stop {
    background-color: $color-danger-soft;

    .composer__send-glyph {
      color: $color-danger;
      font-size: $font-size-xs;
    }
  }
}

.composer__send-glyph {
  font-size: $font-size-lg;
  line-height: 1;
  color: $text-tertiary;
}
</style>
