<script setup>
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { listItemsApi } from '@/api/item'
import { getStatsOverviewApi } from '@/api/matchAdmin'
import ItemDetailDialog from '@/components/ItemDetailDialog.vue'

const items = ref([])
const total = ref(0)
const loading = ref(false)
const activeItemId = ref(null)
const overview = ref({ totalCount: 0, resolvedCount: 0, recoveryRate: 0, openCount: 0 })

const query = reactive({ type: '', category: '', status: '', keyword: '', page: 1, size: 12 })
const categories = ['', '电子数码', '校园卡/证件', '雨伞/水杯', '钥匙/饰品', '书包/文具', '其他']

function firstImage(raw) {
  if (!raw) return null
  try {
    const arr = typeof raw === 'string' ? JSON.parse(raw) : raw
    return Array.isArray(arr) && arr.length ? arr[0] : null
  } catch {
    return null
  }
}

async function loadData() {
  loading.value = true
  try {
    const [res, ov] = await Promise.all([listItemsApi(query), getStatsOverviewApi().catch(() => null)])
    items.value = res?.records || []
    total.value = res?.total || 0
    if (ov) overview.value = ov
  } catch {
    items.value = []
  } finally {
    loading.value = false
  }
}

function setTypeTab(tab) {
  if (tab === 'ALL') { query.type = ''; query.status = '' }
  else if (tab === 'FOUND') { query.type = 'FOUND'; query.status = '' }
  else if (tab === 'LOST') { query.type = 'LOST'; query.status = '' }
  else if (tab === 'RESOLVED') { query.type = ''; query.status = 'RESOLVED' }
  query.page = 1
  loadData()
}

function onGlobalPublished() {
  loadData()
}

onMounted(() => {
  loadData()
  window.addEventListener('campus:item-published', onGlobalPublished)
})
onUnmounted(() => {
  window.removeEventListener('campus:item-published', onGlobalPublished)
})
</script>

<template>
  <div class="space-y-6">
    <!-- Hero Bento -->
    <div class="grid grid-cols-1 lg:grid-cols-12 gap-4">
      <div class="lg:col-span-8 rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5 sm:p-6 flex flex-col justify-between gap-4">
        <div class="space-y-2">
          <div class="inline-flex items-center gap-2 text-xs font-medium px-2.5 py-1 rounded-full bg-[var(--secondary)]">
            <span class="w-2 h-2 rounded-full bg-[var(--success)]"></span>
            <span>校园实时运转 · 已累计帮助找回 {{ overview.resolvedCount }} 件物品</span>
          </div>
          <h1 class="text-2xl sm:text-3xl font-bold tracking-tight">让每一份遗落，都有回家的光。</h1>
          <p class="text-sm text-[var(--muted-foreground)]">支持地图按楼找物、防冒领特征核验、异步智能撮合匹配与 DFA 线索评论。</p>
        </div>

        <div class="flex flex-col sm:flex-row gap-2.5">
          <input
            v-model="query.keyword"
            @keyup.enter="query.page = 1; loadData()"
            type="search"
            placeholder="搜索物品名称、教学楼、特征，例如：AirPods、校园卡、图书馆..."
            class="flex-1 px-4 py-2.5 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm"
          />
          <button type="button" @click="query.page = 1; loadData()" class="px-5 py-2.5 rounded-xl bg-[var(--primary)] text-[var(--primary-foreground)] text-sm font-semibold">
            搜索
          </button>
          <router-link to="/map" class="px-4 py-2.5 rounded-xl border border-[var(--border)] bg-[var(--background)] hover:bg-[var(--secondary)] text-sm font-medium text-center">
            地图找物
          </router-link>
        </div>
      </div>

      <div class="lg:col-span-4 grid grid-cols-2 gap-3">
        <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4 flex flex-col justify-between">
          <span class="text-xs text-[var(--muted-foreground)]">累计找回率</span>
          <div class="text-2xl font-bold tabular-nums text-[var(--success)]">{{ overview.recoveryRate }}%</div>
        </div>
        <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4 flex flex-col justify-between">
          <span class="text-xs text-[var(--muted-foreground)]">进行中线索</span>
          <div class="text-2xl font-bold tabular-nums">{{ overview.openCount }}</div>
        </div>
        <router-link to="/match" class="col-span-2 rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4 hover:border-[var(--primary)] transition-colors flex items-center justify-between gap-3">
          <div>
            <div class="text-xs font-semibold text-[var(--primary)]">✦ 智能寻物-招领撮合引擎</div>
            <div class="text-xs text-[var(--muted-foreground)] mt-1">自动按分类、建筑邻近度与关键词计算相似度</div>
          </div>
          <span class="text-xs font-medium px-2.5 py-1 rounded-lg bg-[var(--secondary)] shrink-0">去查看 →</span>
        </router-link>
      </div>
    </div>

    <!-- 筛选条 -->
    <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
      <div class="inline-flex items-center gap-1 p-1 rounded-xl bg-[var(--card)] border border-[var(--border)] self-start">
        <button type="button" @click="setTypeTab('ALL')" class="px-3 py-1.5 rounded-lg text-xs font-semibold" :class="!query.type && !query.status ? 'bg-[var(--primary)] text-[var(--primary-foreground)]' : 'text-[var(--muted-foreground)]'">全部</button>
        <button type="button" @click="setTypeTab('FOUND')" class="px-3 py-1.5 rounded-lg text-xs font-semibold" :class="query.type === 'FOUND' ? 'bg-[var(--primary)] text-[var(--primary-foreground)]' : 'text-[var(--muted-foreground)]'">失物招领</button>
        <button type="button" @click="setTypeTab('LOST')" class="px-3 py-1.5 rounded-lg text-xs font-semibold" :class="query.type === 'LOST' ? 'bg-[var(--primary)] text-[var(--primary-foreground)]' : 'text-[var(--muted-foreground)]'">寻物启事</button>
        <button type="button" @click="setTypeTab('RESOLVED')" class="px-3 py-1.5 rounded-lg text-xs font-semibold" :class="query.status === 'RESOLVED' ? 'bg-[var(--primary)] text-[var(--primary-foreground)]' : 'text-[var(--muted-foreground)]'">已找回</button>
      </div>

      <div class="flex items-center gap-1.5 overflow-x-auto">
        <button
          v-for="cat in categories"
          :key="cat || 'all'"
          type="button"
          @click="query.category = cat; query.page = 1; loadData()"
          class="px-3 py-1.5 rounded-full text-xs border whitespace-nowrap transition-colors"
          :class="query.category === cat ? 'bg-[var(--foreground)] text-[var(--background)] border-[var(--foreground)]' : 'bg-[var(--card)] text-[var(--muted-foreground)] border-[var(--border)]'"
        >
          {{ cat || '全部分类' }}
        </button>
      </div>
    </div>

    <!-- 物品卡片流 -->
    <div v-if="loading" class="py-12 text-center text-sm text-[var(--muted-foreground)]">加载中...</div>
    <div v-else-if="!items.length" class="rounded-2xl border border-dashed border-[var(--border)] bg-[var(--card)] p-12 text-center text-sm text-[var(--muted-foreground)]">
      没有找到符合条件的记录，试试更换筛选条件或点击右上角「+ 发布信息」
    </div>
    <div v-else class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
      <article
        v-for="it in items"
        :key="it.id"
        @click="activeItemId = it.id"
        class="cursor-pointer rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4 flex flex-col justify-between gap-3 hover:border-[var(--primary)] hover:-translate-y-0.5 transition-all"
      >
        <div class="space-y-3">
          <div class="relative h-36 rounded-xl border border-[var(--border)] bg-[var(--background)] overflow-hidden flex items-center justify-center">
            <img v-if="firstImage(it.images)" :src="firstImage(it.images)" alt="物品图片" class="w-full h-full object-cover" />
            <div v-else class="text-xs text-[var(--muted-foreground)] font-medium px-3 py-1.5 rounded-lg bg-[var(--card)] border border-[var(--border)]">
              {{ it.category }} · {{ it.campusZone }}
            </div>
            <div class="absolute top-2.5 left-2.5 flex items-center gap-1.5">
              <span
                class="text-xs font-semibold px-2 py-0.5 rounded-md backdrop-blur-sm"
                :class="it.status === 'RESOLVED' ? 'bg-[var(--success)] text-white' : it.type === 'FOUND' ? 'bg-[var(--primary)] text-white' : 'bg-[var(--warning)] text-white'"
              >
                {{ it.status === 'RESOLVED' ? '已找回' : it.type === 'FOUND' ? '失物招领' : '寻物启事' }}
              </span>
              <span v-if="it.isUrgent === 1" class="text-xs font-semibold px-2 py-0.5 rounded-md bg-[var(--error)] text-white">急寻</span>
            </div>
          </div>

          <div class="space-y-1">
            <h3 class="font-bold text-sm line-clamp-1">{{ it.title }}</h3>
            <p class="text-xs text-[var(--muted-foreground)] line-clamp-2 leading-relaxed">{{ it.description }}</p>
          </div>
        </div>

        <div class="pt-3 border-t border-[var(--border)] flex items-center justify-between text-xs text-[var(--muted-foreground)]">
          <span class="truncate max-w-[65%]">📍 {{ it.campusZone }} · {{ it.authorName }}</span>
          <span>浏览 {{ it.viewCount || 0 }}</span>
        </div>
      </article>
    </div>

    <ItemDetailDialog :item-id="activeItemId" @close="activeItemId = null" @updated="loadData" />
  </div>
</template>
