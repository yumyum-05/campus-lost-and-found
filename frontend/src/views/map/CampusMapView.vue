<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { getMapStatsApi, listItemsApi } from '@/api/item'
import { CAMPUS_ZONES, CAMPUS_ZONE_GROUPS } from '@/constants/campusZones'
import ItemDetailDialog from '@/components/ItemDetailDialog.vue'

const stats = ref({})
const zoneItems = ref([])
const loading = ref(false)
const selectedZone = ref('all')
const activeGroup = ref('全部')
const activeItemId = ref(null)
const mapImgUrl = `${import.meta.env.BASE_URL}campus-map.jpg`

const visiblePins = computed(() =>
  activeGroup.value === '全部'
    ? CAMPUS_ZONES
    : CAMPUS_ZONES.filter((z) => z.group === activeGroup.value)
)

const selectedPinInfo = computed(() =>
  CAMPUS_ZONES.find((z) => z.zone === selectedZone.value) || null
)

async function loadMapStats() {
  try {
    stats.value = (await getMapStatsApi()) || {}
  } catch {
    stats.value = {}
  }
}

async function selectZone(zone) {
  selectedZone.value = zone
  loading.value = true
  try {
    const params = { page: 1, size: 30 }
    if (zone !== 'all') params.campusZone = zone
    const res = await listItemsApi(params)
    zoneItems.value = res?.records || []
  } catch {
    zoneItems.value = []
  } finally {
    loading.value = false
  }
}

function getZoneCount(zone) {
  return stats.value[zone] || 0
}

function publishAtZone(zone, type) {
  window.dispatchEvent(new CustomEvent('campus:open-publish', { detail: { zone, type } }))
}

function onItemPublished() {
  loadMapStats()
  selectZone(selectedZone.value)
}

onMounted(() => {
  loadMapStats()
  selectZone('all')
  window.addEventListener('campus:item-published', onItemPublished)
})
onUnmounted(() => {
  window.removeEventListener('campus:item-published', onItemPublished)
})
</script>

<template>
  <div class="space-y-4">
    <div class="flex flex-col sm:flex-row sm:items-end justify-between gap-2">
      <div>
        <h1 class="text-xl font-bold tracking-tight">湖南工学院 · 实景校园失物地图</h1>
        <p class="text-sm text-[var(--muted-foreground)] mt-0.5">
          覆盖全校 30 个真实楼宇与场馆：点击地图上任意建筑，直接查看该楼失物或一键在此发布信息
        </p>
      </div>
      <div class="flex items-center gap-2 self-start sm:self-auto">
        <button
          type="button"
          @click="activeGroup = '全部'; selectZone('all')"
          class="text-xs px-3 py-1.5 rounded-lg border border-[var(--border)] bg-[var(--card)] hover:bg-[var(--secondary)]"
        >
          查看全校
        </button>
      </div>
    </div>

    <!-- 按片区快速筛选标点（避免一次看太多点） -->
    <div class="flex items-center gap-1.5 overflow-x-auto pb-1">
      <button
        v-for="g in ['全部', ...CAMPUS_ZONE_GROUPS.map((x) => x.group)]"
        :key="g"
        type="button"
        @click="activeGroup = g"
        class="px-3 py-1.5 rounded-full text-xs border whitespace-nowrap transition-colors"
        :class="activeGroup === g ? 'bg-[var(--foreground)] text-[var(--background)] border-[var(--foreground)] font-semibold' : 'bg-[var(--card)] text-[var(--muted-foreground)] border-[var(--border)] hover:text-[var(--foreground)]'"
      >
        {{ g }}
      </button>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
      <!-- 左侧：湖南工学院实景地图 + 30 个可点击建筑标点 -->
      <div class="lg:col-span-7 rounded-2xl border border-[var(--border)] bg-[var(--card)] p-3 sm:p-4 space-y-3">
        <div class="flex flex-wrap items-center justify-between gap-2 text-xs text-[var(--muted-foreground)]">
          <span>点击任意建筑标点，即可查看或在该楼发布</span>
          <div class="flex items-center gap-3">
            <span class="flex items-center gap-1"><span class="w-2.5 h-2.5 rounded-full bg-[var(--error)] inline-block"></span>高发 (≥2)</span>
            <span class="flex items-center gap-1"><span class="w-2.5 h-2.5 rounded-full bg-[var(--primary)] inline-block"></span>有失物</span>
            <span class="flex items-center gap-1"><span class="w-2.5 h-2.5 rounded-full bg-zinc-700 inline-block"></span>可点击发布</span>
          </div>
        </div>

        <div class="relative w-full rounded-xl overflow-hidden border border-[var(--border)] bg-[var(--background)] select-none">
          <img :src="mapImgUrl" alt="湖南工学院校园平面地图" class="w-full h-auto block" />

          <button
            v-for="pin in visiblePins"
            :key="pin.zone"
            type="button"
            @click="selectZone(pin.zone)"
            :style="{ left: pin.x + '%', top: pin.y + '%' }"
            class="absolute -translate-x-1/2 -translate-y-1/2 group focus:outline-none"
            :class="selectedZone === pin.zone ? 'z-30' : getZoneCount(pin.zone) > 0 ? 'z-20' : 'z-10 hover:z-30'"
            :title="`${pin.label}（未找回 ${getZoneCount(pin.zone)} 件）— 点击查看或发布`"
          >
            <!-- 高发区脉动环 -->
            <span
              v-if="getZoneCount(pin.zone) >= 2"
              class="absolute inset-0 rounded-full bg-[var(--error)] opacity-45 animate-ping"
            ></span>

            <!-- 有失物或已选中时显示紧凑胶囊，其余显示小圆点（悬停展开楼名） -->
            <span
              v-if="selectedZone === pin.zone || getZoneCount(pin.zone) > 0"
              class="relative flex items-center gap-1 px-1.5 py-0.5 rounded-full text-[10px] font-bold shadow-md border border-white transition-transform group-hover:scale-110 whitespace-nowrap"
              :class="[
                selectedZone === pin.zone ? 'scale-110 ring-2 ring-amber-300' : '',
                getZoneCount(pin.zone) >= 2
                  ? 'bg-[var(--error)] text-white'
                  : getZoneCount(pin.zone) > 0
                    ? 'bg-[var(--primary)] text-white'
                    : 'bg-zinc-900 text-white'
              ]"
            >
              <span>{{ pin.label }}</span>
              <span class="min-w-[14px] h-3.5 px-1 rounded-full bg-white/25 text-[9px] flex items-center justify-center">
                {{ getZoneCount(pin.zone) }}
              </span>
            </span>

            <span v-else class="relative flex items-center justify-center">
              <span class="w-3.5 h-3.5 rounded-full bg-zinc-900/80 border-2 border-white shadow group-hover:scale-125 group-hover:bg-[var(--primary)] transition-all"></span>
              <span class="pointer-events-none opacity-0 group-hover:opacity-100 transition-opacity absolute -top-7 left-1/2 -translate-x-1/2 px-2 py-0.5 rounded-md bg-zinc-900 text-white text-[10px] font-semibold whitespace-nowrap shadow">
                {{ pin.label }}
              </span>
            </span>
          </button>
        </div>
      </div>

      <!-- 右侧：选中建筑快捷发布栏 + 实时失物列表 -->
      <div class="lg:col-span-5 rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4 flex flex-col gap-3.5 lg:sticky lg:top-20">
        <!-- 当前选中建筑操作区 -->
        <div class="rounded-xl border border-[var(--border)] bg-[var(--background)] p-3.5 space-y-3">
          <div class="flex items-start justify-between gap-2">
            <div>
              <div class="text-[11px] font-semibold text-[var(--primary)]">
                {{ selectedPinInfo ? selectedPinInfo.group : '全校范围' }}
              </div>
              <h2 class="font-bold text-base mt-0.5">
                {{ selectedPinInfo ? selectedPinInfo.label : '湖南工学院 · 全校失物动态' }}
              </h2>
            </div>
            <span class="text-xs font-semibold px-2.5 py-1 rounded-full bg-[var(--card)] border border-[var(--border)] shrink-0">
              {{ zoneItems.length }} 条记录
            </span>
          </div>

          <!-- 一键在该楼发布寻物 / 招领 -->
          <div class="grid grid-cols-2 gap-2">
            <button
              type="button"
              @click="publishAtZone(selectedZone === 'all' ? '图书馆' : selectedZone, 'FOUND')"
              class="px-3 py-2 rounded-lg bg-[var(--primary)] text-[var(--primary-foreground)] text-xs font-semibold hover:opacity-90 transition-opacity"
            >
              + {{ selectedZone === 'all' ? '发布失物招领' : `在${selectedZone}发布招领` }}
            </button>
            <button
              type="button"
              @click="publishAtZone(selectedZone === 'all' ? '图书馆' : selectedZone, 'LOST')"
              class="px-3 py-2 rounded-lg border border-[var(--warning)] text-[var(--warning)] bg-[var(--warning)]/10 text-xs font-semibold hover:bg-[var(--warning)]/15 transition-colors"
            >
              + {{ selectedZone === 'all' ? '发布寻物启事' : `在${selectedZone}发布寻物` }}
            </button>
          </div>
        </div>

        <!-- 失物列表 -->
        <div v-if="loading" class="py-10 text-center text-xs text-[var(--muted-foreground)]">加载中...</div>
        <div v-else-if="!zoneItems.length" class="py-10 text-center space-y-2">
          <div class="text-xs text-[var(--muted-foreground)]">「{{ selectedZone }}」暂无失物招领记录</div>
          <div class="text-[11px] text-[var(--muted-foreground)]">可以直接点击上方按钮在此位置发布第一条信息</div>
        </div>
        <div v-else class="space-y-2.5 max-h-[480px] overflow-y-auto pr-1">
          <div
            v-for="it in zoneItems"
            :key="it.id"
            @click="activeItemId = it.id"
            class="cursor-pointer p-3 rounded-xl border border-[var(--border)] bg-[var(--background)] hover:border-[var(--primary)] transition-colors space-y-1.5"
          >
            <div class="flex items-center justify-between gap-2">
              <div class="flex items-center gap-1.5">
                <span
                  class="text-xs font-semibold px-2 py-0.5 rounded-md"
                  :class="it.status === 'RESOLVED' ? 'bg-[var(--success)]/15 text-[var(--success)]' : it.type === 'FOUND' ? 'bg-[var(--primary)]/15 text-[var(--primary)]' : 'bg-[var(--warning)]/15 text-[var(--warning)]'"
                >
                  {{ it.status === 'RESOLVED' ? '已找回' : it.type === 'FOUND' ? '失物招领' : '寻物启事' }}
                </span>
                <span class="text-xs text-[var(--muted-foreground)]">{{ it.category }}</span>
              </div>
              <span class="text-xs text-[var(--muted-foreground)]">{{ it.campusZone }}</span>
            </div>
            <div class="font-semibold text-sm">{{ it.title }}</div>
            <div class="text-xs text-[var(--muted-foreground)]">📍 {{ it.exactLocation }}</div>
          </div>
        </div>
      </div>
    </div>

    <ItemDetailDialog :item-id="activeItemId" @close="activeItemId = null" @updated="loadMapStats(); selectZone(selectedZone)" />
  </div>
</template>
