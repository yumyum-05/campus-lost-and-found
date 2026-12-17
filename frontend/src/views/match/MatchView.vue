<script setup>
import { onMounted, ref } from 'vue'
import { getMatchesApi, scanMatchesApi, dismissMatchApi } from '@/api/matchAdmin'
import ItemDetailDialog from '@/components/ItemDetailDialog.vue'

const matches = ref([])
const scope = ref('all')
const loading = ref(false)
const scanning = ref(false)
const tip = ref('')
const activeItemId = ref(null)

async function loadMatches() {
  loading.value = true
  try {
    matches.value = (await getMatchesApi(scope.value)) || []
  } catch {
    matches.value = []
  } finally {
    loading.value = false
  }
}

async function handleScan() {
  scanning.value = true
  tip.value = ''
  try {
    const res = await scanMatchesApi()
    tip.value = `✓ 全校撮合扫描完成，新发现 ${res?.newMatches || 0} 组高匹配线索`
    await loadMatches()
  } catch (e) {
    tip.value = '⚠ ' + (e.message || '扫描失败')
  } finally {
    scanning.value = false
  }
}

async function handleDismiss(id) {
  await dismissMatchApi(id)
  matches.value = matches.value.filter((m) => m.id !== id)
}

onMounted(loadMatches)
</script>

<template>
  <div class="space-y-5">
    <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
      <div class="space-y-1">
        <div class="text-xs font-semibold text-[var(--primary)]">Spring Boot @Async 异步事件撮合引擎</div>
        <h1 class="text-xl font-bold tracking-tight">智能寻物-招领匹配中心</h1>
        <p class="text-sm text-[var(--muted-foreground)]">
          综合「物品分类 + 建筑邻近矩阵 + 时间衰减 + 标题关键词 Jaccard 相似度」自动撮合并推送通知。
        </p>
      </div>
      <div class="flex items-center gap-2 shrink-0">
        <div class="inline-flex p-1 rounded-xl bg-[var(--background)] border border-[var(--border)] text-xs">
          <button type="button" @click="scope = 'all'; loadMatches()" class="px-3 py-1 rounded-lg font-medium" :class="scope === 'all' ? 'bg-[var(--card)] shadow-sm' : 'text-[var(--muted-foreground)]'">全校撮合</button>
          <button type="button" @click="scope = 'mine'; loadMatches()" class="px-3 py-1 rounded-lg font-medium" :class="scope === 'mine' ? 'bg-[var(--card)] shadow-sm' : 'text-[var(--muted-foreground)]'">与我相关</button>
        </div>
        <button type="button" :disabled="scanning" @click="handleScan" class="px-4 py-2 rounded-xl bg-[var(--primary)] text-[var(--primary-foreground)] text-xs font-semibold hover:opacity-90 disabled:opacity-60">
          {{ scanning ? '扫描中...' : '重新扫描匹配' }}
        </button>
      </div>
    </div>

    <div v-if="tip" class="text-xs font-medium text-[var(--primary)] px-1">{{ tip }}</div>

    <div v-if="loading" class="py-10 text-center text-sm text-[var(--muted-foreground)]">加载中...</div>
    <div v-else-if="!matches.length" class="rounded-2xl border border-dashed border-[var(--border)] bg-[var(--card)] p-10 text-center text-sm text-[var(--muted-foreground)]">
      当前暂无待处理的匹配线索，点击右上角「重新扫描匹配」试试！
    </div>

    <div v-else class="space-y-4">
      <div v-for="m in matches" :key="m.id" class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5 space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <div class="flex items-center gap-2.5">
            <span class="px-2.5 py-1 rounded-lg bg-[var(--primary)] text-[var(--primary-foreground)] text-xs font-bold tabular-nums">
              综合匹配度 {{ m.score }}%
            </span>
            <span class="text-xs text-[var(--muted-foreground)]">系统自动撮合推荐</span>
          </div>
          <div class="flex items-center gap-2">
            <button type="button" @click="handleDismiss(m.id)" class="px-3 py-1.5 rounded-lg border border-[var(--border)] text-xs hover:bg-[var(--secondary)]">忽略此匹配</button>
            <button type="button" @click="activeItemId = m.foundItem?.id" class="px-3.5 py-1.5 rounded-lg bg-[var(--primary)] text-[var(--primary-foreground)] text-xs font-semibold hover:opacity-90">去核验认领 →</button>
          </div>
        </div>

        <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
          <div @click="activeItemId = m.lostItem?.id" class="cursor-pointer p-3.5 rounded-xl border border-[var(--border)] bg-[var(--background)] hover:border-[var(--warning)] space-y-1">
            <div class="flex items-center justify-between text-xs">
              <span class="font-semibold text-[var(--warning)]">寻物启事</span>
              <span class="text-[var(--muted-foreground)]">{{ m.lostItem?.campusZone }}</span>
            </div>
            <div class="font-bold text-sm">{{ m.lostItem?.title }}</div>
            <div class="text-xs text-[var(--muted-foreground)]">{{ m.lostItem?.exactLocation }}</div>
          </div>

          <div @click="activeItemId = m.foundItem?.id" class="cursor-pointer p-3.5 rounded-xl border border-[var(--border)] bg-[var(--background)] hover:border-[var(--primary)] space-y-1">
            <div class="flex items-center justify-between text-xs">
              <span class="font-semibold text-[var(--primary)]">失物招领</span>
              <span class="text-[var(--muted-foreground)]">{{ m.foundItem?.campusZone }}</span>
            </div>
            <div class="font-bold text-sm">{{ m.foundItem?.title }}</div>
            <div class="text-xs text-[var(--muted-foreground)]">{{ m.foundItem?.exactLocation }}</div>
          </div>
        </div>

        <div class="flex flex-wrap gap-1.5">
          <span v-for="(r, i) in m.reasons" :key="i" class="text-xs px-2.5 py-1 rounded-full bg-[var(--secondary)] text-[var(--secondary-foreground)]">
            ✓ {{ r }}
          </span>
        </div>
      </div>
    </div>

    <ItemDetailDialog :item-id="activeItemId" @close="activeItemId = null" @updated="loadMatches" />
  </div>
</template>
