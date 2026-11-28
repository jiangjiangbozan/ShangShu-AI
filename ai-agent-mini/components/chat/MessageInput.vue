<script setup lang="ts">
/**
 * 消息输入框组件
 *
 * 对标 Web 端 MessageInput.vue。
 * 自适应高度 textarea + 发送/停止按钮。
 */
import { ref, watch } from 'vue'
import { useChatStore } from '@/stores/chat'

const props = defineProps<{
  sessionId: number
}>()

const chatStore = useChatStore()

/** 输入内容 */
const inputText = ref('')
/** textarea 高度 */
const textareaHeight = ref(72)

/** 从 store 恢复草稿 */
inputText.value = chatStore.getDraft(props.sessionId)

/** 监听输入变化，同步草稿 */
watch(inputText, (val) => {
  chatStore.setDraft(props.sessionId, val)
  // 自适应高度：每行约 36rpx，最小 72rpx，最大 240rpx
  const lines = val.split('\n').length
  textareaHeight.value = Math.min(Math.max(72, lines * 48), 240)
})

/** 发送消息 */
function handleSend() {
  const text = inputText.value.trim()
  if (!text) return
  if (chatStore.isStreaming) return

  chatStore.sendMessage(text)
  inputText.value = ''
  textareaHeight.value = 72
}

/** 停止生成 */
function handleStop() {
  chatStore.stopStreaming()
}

/** 输入确认（回车发送） */
function handleConfirm() {
  handleSend()
}
</script>

<template>
  <view class="message-input">
    <!-- 悬浮 composer：圆角容器装 textarea + 底部圆形发送键 -->
    <view class="composer">
      <textarea
        v-model="inputText"
        class="composer__textarea"
        :style="{ height: textareaHeight + 'rpx' }"
        placeholder="输入消息…"
        :maxlength="4000"
        :auto-height="false"
        :show-confirm-bar="false"
        :disable-default-padding="true"
        confirm-type="send"
        :cursor-spacing="24"
        @confirm="handleConfirm"
      />
      <view class="composer__bar">
        <view class="composer-spacer" />
        <view
          v-if="chatStore.isStreaming"
          class="composer__send composer__send--stop"
          @tap="handleStop"
        >
          <text class="composer__send-glyph">■</text>
        </view>
        <view
          v-else
          class="composer__send"
          :class="{ 'is-active': inputText.trim() }"
          @tap="handleSend"
        >
          <text class="composer__send-glyph">↑</text>
        </view>
      </view>
    </view>
  </view>
</template>

<style lang="scss" scoped>
@import '@/styles/tokens.scss';
@import '@/styles/mixins.scss';

.message-input {
  padding: $space-2 $space-3;
  background-color: $bg-page;
  border-top: 2rpx solid $border-default;
  @include safe-area-bottom;
}

/* composer：26px 圆角（52rpx），发丝线描边，无阴影 */
.composer {
  background-color: $bg-card;
  border: 2rpx solid $border-default;
  border-radius: $radius-composer;
  padding: $space-1 $space-2 $space-2;
}

.composer__textarea {
  width: 100%;
  min-height: 72rpx;
  max-height: 240rpx;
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

/* 圆形发送键：有内容时墨黑底白箭头，空内容时柔和灰 */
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

  &:active {
    opacity: 0.85;
  }
}

.composer__send-glyph {
  font-size: $font-size-lg;
  line-height: 1;
  color: $text-tertiary;
}
</style>
