<script setup lang="ts">
/**
 * 空状态占位组件
 */
defineProps<{
  /** 图标（emoji 或文字） */
  icon?: string
  /** 主标题 */
  title?: string
  /** 副标题 */
  subtitle?: string
}>()
</script>

<template>
  <view class="empty-state">
    <view class="empty-state__mark">
      <text class="empty-state__icon">{{ icon || '✦' }}</text>
    </view>
    <text v-if="title" class="empty-state__title">{{ title }}</text>
    <text v-if="subtitle" class="empty-state__subtitle">{{ subtitle }}</text>
    <slot />
  </view>
</template>

<style lang="scss" scoped>
@import '@/styles/tokens.scss';

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: $space-12 $space-6;
}

/* 星芒/图标统一装进赤陶浅底圆，不用大号 emoji */
.empty-state__mark {
  width: 88rpx;
  height: 88rpx;
  border-radius: $radius-full;
  background-color: $color-accent-soft;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: $space-4;
}

.empty-state__icon {
  font-size: 40rpx;
  line-height: 1;
  color: $color-accent;
}

.empty-state__title {
  font-size: $font-size-lg;
  font-weight: $font-weight-semibold;
  letter-spacing: -0.02em;
  color: $text-primary;
  margin-bottom: $space-2;
}

.empty-state__subtitle {
  font-size: $font-size-base;
  color: $text-tertiary;
  text-align: center;
  line-height: $line-height-relaxed;
}
</style>
