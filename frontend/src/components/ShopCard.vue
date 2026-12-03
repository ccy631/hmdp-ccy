<template>
  <div class="shop-card surface-card" @click="$emit('click', shop)">
    <div class="shop-cover-wrap">
      <img
        v-if="coverUrl && !imgFailed"
        :src="coverUrl"
        :alt="shop.name"
        class="shop-cover"
        @error="imgFailed = true"
      />
      <div v-else class="shop-cover-fallback">
        <el-icon><Shop /></el-icon>
      </div>
    </div>

    <div class="shop-meta">
      <div class="shop-name">{{ shop.name }}</div>

      <div class="shop-score-row">
        <span class="score-badge">
          <el-icon><StarFilled /></el-icon>
          {{ formatScore(shop.score) }}
        </span>
        <span class="meta-dot">·</span>
        <span v-if="shop.avgPrice" class="price-text">¥{{ shop.avgPrice }}/人</span>
        <span v-else class="price-text">人气推荐</span>
        <span class="sold-text">已售 {{ shop.sold ?? 0 }}</span>
      </div>

      <div class="shop-loc-row">
        <span v-if="shop.area" class="area-tag">{{ shop.area }}</span>
        <span class="address-text">{{ shop.address || '暂无地址信息' }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { formatScore, splitImages } from '@/utils/format'

const props = defineProps({
  shop: {
    type: Object,
    required: true
  }
})

defineEmits(['click'])

const imgFailed = ref(false)
const coverUrl = computed(() => splitImages(props.shop?.images)[0] || '')
</script>

<style scoped>
.shop-card {
  display: flex;
  gap: 12px;
  padding: 12px;
  cursor: pointer;
  transition: transform 0.16s ease, box-shadow 0.16s ease;
}

.shop-card:active {
  transform: scale(0.99);
}

.shop-cover-wrap {
  width: 86px;
  height: 86px;
  border-radius: 12px;
  overflow: hidden;
  flex-shrink: 0;
  background: #f3f4f8;
}

.shop-cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.shop-cover-fallback {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  color: var(--text-muted);
  background: linear-gradient(135deg, #f3f4f8 0%, #e7eaf2 100%);
}

.shop-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 2px 0;
}

.shop-name {
  font-size: 15px;
  font-weight: 600;
  color: var(--text-main);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.shop-score-row {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
}

.score-badge {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  color: var(--brand);
  font-weight: 700;
}

.meta-dot {
  color: var(--text-muted);
}

.price-text {
  color: var(--text-sub);
  font-weight: 500;
}

.sold-text {
  margin-left: auto;
  color: var(--text-muted);
  font-size: 11px;
}

.shop-loc-row {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--text-sub);
}

.area-tag {
  flex-shrink: 0;
  background: #f3f5fa;
  color: var(--text-sub);
  padding: 1px 6px;
  border-radius: 6px;
  font-size: 11px;
}

.address-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--text-muted);
}
</style>
