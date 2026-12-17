<script setup>
import { onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getNotificationsApi, markNotifyReadApi, markAllNotifyReadApi } from '@/api/auth'
import { publishItemApi, uploadFileApi } from '@/api/item'
import { CAMPUS_ZONE_GROUPS } from '@/constants/campusZones'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const navs = [
  { name: 'plaza', label: '失物广场' },
  { name: 'map', label: '校园地图' },
  { name: 'match', label: '智能匹配' },
  { name: 'profile', label: '个人中心' },
  { name: 'admin', label: '管理审核台', adminOnly: true }
]

const notifyDialog = ref(null)
const publishDialog = ref(null)
const notifications = ref([])
const unreadCount = ref(0)
const toastText = ref('')
let toastTimer = null

const pubForm = reactive({
  type: 'FOUND',
  title: '',
  category: '电子数码',
  campusZone: '图书馆',
  exactLocation: '',
  description: '',
  verifyQuestion: '',
  verifyAnswer: '',
  isUrgent: 0,
  images: []
})
const uploading = ref(false)
const publishing = ref(false)

function showToast(msg) {
  toastText.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toastText.value = '' }, 2600)
}

function toggleDark() {
  document.documentElement.classList.toggle('dark')
}

async function loadNotifications() {
  if (!userStore.isLoggedIn) {
    notifications.value = []
    unreadCount.value = 0
    return
  }
  try {
    const res = await getNotificationsApi()
    notifications.value = res?.list || []
    unreadCount.value = res?.unreadCount || 0
  } catch { /* ignore */ }
}

function openNotify() {
  if (!userStore.isLoggedIn) {
    router.push('/login')
    return
  }
  loadNotifications()
  notifyDialog.value?.showModal()
}

async function readOne(n) {
  if (n.isRead === 0) {
    await markNotifyReadApi(n.id)
    await loadNotifications()
  }
  notifyDialog.value?.close()
  if (n.bizType === 'MATCH') router.push('/match')
  else if (n.bizType === 'CLAIM' || n.bizType === 'CREDIT') router.push('/profile')
  else router.push('/')
}

async function readAll() {
  await markAllNotifyReadApi()
  await loadNotifications()
  showToast('已全部标记为已读')
}

function openPublish(preset = {}) {
  if (!userStore.isLoggedIn) {
    router.push('/login')
    return
  }
  Object.assign(pubForm, {
    type: preset.type || 'FOUND',
    title: '',
    category: '电子数码',
    campusZone: preset.zone || '图书馆',
    exactLocation: preset.zone ? `${preset.zone} ` : '',
    description: '',
    verifyQuestion: '',
    verifyAnswer: '',
    isUrgent: 0,
    images: []
  })
  publishDialog.value?.showModal()
}

function onOpenPublishEvent(e) {
  openPublish(e.detail || {})
}

async function handleFileSelect(e) {
  const file = e.target.files?.[0]
  if (!file) return
  uploading.value = true
  try {
    const res = await uploadFileApi(file)
    if (res?.url) pubForm.images.push(res.url)
    showToast('图片上传成功')
  } catch (err) {
    showToast(err.message || '图片上传失败')
  } finally {
    uploading.value = false
    e.target.value = ''
  }
}

async function handlePublish() {
  publishing.value = true
  try {
    await publishItemApi({
      ...pubForm,
      images: pubForm.images.length ? JSON.stringify(pubForm.images) : null
    })
    publishDialog.value?.close()
    showToast('发布成功！已触发智能匹配引擎')
    window.dispatchEvent(new CustomEvent('campus:item-published'))
    if (route.name !== 'plaza') router.push('/')
  } catch (err) {
    showToast(err.message || '发布失败')
  } finally {
    publishing.value = false
  }
}

function handleLogout() {
  userStore.logout()
  unreadCount.value = 0
  router.push('/login')
}

watch(() => userStore.isLoggedIn, () => loadNotifications())
onMounted(() => {
  loadNotifications()
  window.addEventListener('campus:open-publish', onOpenPublishEvent)
})
onUnmounted(() => {
  window.removeEventListener('campus:open-publish', onOpenPublishEvent)
})
</script>

<template>
  <div class="min-h-screen flex flex-col">
    <header class="sticky top-0 z-30 border-b border-[var(--border)] bg-[var(--card)]/90 backdrop-blur-md">
      <div class="max-w-6xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-3">
        <router-link to="/" class="flex items-center gap-2.5 shrink-0">
          <div class="w-9 h-9 rounded-xl bg-[var(--primary)] text-[var(--primary-foreground)] flex items-center justify-center font-bold shadow-sm">
            拾
          </div>
          <div>
            <div class="font-bold text-base leading-tight">拾光 · 校园失物招领</div>
            <div class="text-xs text-[var(--muted-foreground)] hidden sm:block">Spring Boot 3 + Vue 3 全栈版</div>
          </div>
        </router-link>

        <nav class="hidden md:flex items-center gap-1 bg-[var(--background)] p-1 rounded-xl border border-[var(--border)]">
          <template v-for="item in navs" :key="item.name">
            <router-link
              v-if="!item.adminOnly || userStore.isAdmin"
              :to="{ name: item.name }"
              class="px-3.5 py-1.5 rounded-lg text-sm font-medium transition-colors"
              :class="route.name === item.name ? 'bg-[var(--card)] text-[var(--foreground)] shadow-sm' : 'text-[var(--muted-foreground)] hover:text-[var(--foreground)]'"
            >
              {{ item.label }}
            </router-link>
          </template>
        </nav>

        <div class="flex items-center gap-2 shrink-0">
          <button type="button" @click="toggleDark" aria-label="切换主题" class="p-2 rounded-xl border border-[var(--border)] bg-[var(--background)] hover:bg-[var(--secondary)] text-xs">
            🌓
          </button>
          <button type="button" @click="openNotify" aria-label="站内通知" class="relative p-2 rounded-xl border border-[var(--border)] bg-[var(--background)] hover:bg-[var(--secondary)] text-xs">
            🔔
            <span v-if="unreadCount > 0" class="absolute -top-1 -right-1 min-w-[18px] h-[18px] px-1 rounded-full bg-[var(--error)] text-white text-[10px] font-bold flex items-center justify-center">
              {{ unreadCount }}
            </span>
          </button>
          <button type="button" @click="openPublish" class="px-3.5 py-2 rounded-xl bg-[var(--primary)] text-[var(--primary-foreground)] text-xs font-semibold hover:opacity-90">
            + 发布信息
          </button>
          <template v-if="userStore.isLoggedIn">
            <span class="text-xs font-medium hidden lg:inline">{{ userStore.user?.username }}</span>
            <button type="button" @click="handleLogout" class="px-2.5 py-1.5 rounded-xl border border-[var(--border)] text-xs hover:bg-[var(--secondary)]">
              退出
            </button>
          </template>
          <router-link v-else to="/login" class="px-3 py-1.5 rounded-xl border border-[var(--border)] text-xs font-medium hover:bg-[var(--secondary)]">
            登录
          </router-link>
        </div>
      </div>

      <!-- Mobile Nav -->
      <div class="md:hidden border-t border-[var(--border)] px-3 py-1.5 flex items-center gap-1 overflow-x-auto">
        <template v-for="item in navs" :key="item.name">
          <router-link
            v-if="!item.adminOnly || userStore.isAdmin"
            :to="{ name: item.name }"
            class="px-3 py-1 rounded-lg text-xs font-medium whitespace-nowrap"
            :class="route.name === item.name ? 'bg-[var(--primary)] text-[var(--primary-foreground)]' : 'text-[var(--muted-foreground)]'"
          >
            {{ item.label }}
          </router-link>
        </template>
      </div>
    </header>

    <main class="flex-1 max-w-6xl w-full mx-auto px-4 sm:px-6 py-6">
      <router-view />
    </main>

    <!-- 全局通知弹窗 -->
    <dialog ref="notifyDialog" closedby="any" class="app-dialog" aria-labelledby="notify-heading">
      <div class="p-5 border-b border-[var(--border)] flex items-center justify-between">
        <h1 id="notify-heading" class="text-base font-bold">消息与智能匹配提醒</h1>
        <div class="flex items-center gap-2">
          <button type="button" @click="readAll" class="text-xs text-[var(--primary)] hover:underline">全部已读</button>
          <form method="dialog"><button type="submit" class="p-1.5 rounded-lg hover:bg-[var(--secondary)]">✕</button></form>
        </div>
      </div>
      <div class="p-4 space-y-2.5 overflow-y-auto">
        <div v-if="!notifications.length" class="py-10 text-center text-xs text-[var(--muted-foreground)]">暂无站内消息</div>
        <button
          v-for="n in notifications"
          :key="n.id"
          type="button"
          @click="readOne(n)"
          class="w-full text-left p-3.5 rounded-xl border border-[var(--border)] bg-[var(--background)] hover:border-[var(--primary)] space-y-1"
        >
          <div class="flex items-center justify-between">
            <span class="font-semibold text-xs flex items-center gap-1.5">
              <span v-if="n.isRead === 0" class="w-2 h-2 rounded-full bg-[var(--error)]"></span>
              {{ n.title }}
            </span>
            <span class="text-[11px] text-[var(--muted-foreground)]">{{ n.bizType }}</span>
          </div>
          <div class="text-xs text-[var(--muted-foreground)]">{{ n.content }}</div>
        </button>
      </div>
    </dialog>

    <!-- 全局发布失物/招领弹窗 -->
    <dialog ref="publishDialog" closedby="any" class="app-dialog" aria-labelledby="publish-heading">
      <div class="p-5 border-b border-[var(--border)] flex items-center justify-between">
        <div>
          <h1 id="publish-heading" class="text-lg font-bold">发布失物 / 招领信息</h1>
          <p class="text-xs text-[var(--muted-foreground)]">发布后将自动触发异步智能匹配与敏感证件复核</p>
        </div>
        <form method="dialog"><button type="submit" class="p-1.5 rounded-lg hover:bg-[var(--secondary)]">✕</button></form>
      </div>

      <form class="p-5 overflow-y-auto space-y-4" @submit.prevent="handlePublish">
        <div class="grid grid-cols-2 gap-2.5">
          <button
            type="button"
            @click="pubForm.type = 'FOUND'"
            class="p-3 rounded-xl border text-center transition-colors"
            :class="pubForm.type === 'FOUND' ? 'border-[var(--success)] bg-[var(--success)]/10' : 'border-[var(--border)]'"
          >
            <div class="font-semibold text-sm">我捡到了东西</div>
            <div class="text-xs text-[var(--muted-foreground)]">发布失物招领</div>
          </button>
          <button
            type="button"
            @click="pubForm.type = 'LOST'"
            class="p-3 rounded-xl border text-center transition-colors"
            :class="pubForm.type === 'LOST' ? 'border-[var(--warning)] bg-[var(--warning)]/10' : 'border-[var(--border)]'"
          >
            <div class="font-semibold text-sm">我丢失了东西</div>
            <div class="text-xs text-[var(--muted-foreground)]">发布寻物启事</div>
          </button>
        </div>

        <div>
          <label class="block text-xs font-semibold mb-1">物品标题 *</label>
          <input v-model="pubForm.title" required minlength="4" placeholder="例如：银色索尼降噪耳机 XM5（图书馆三楼）" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
        </div>

        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label class="block text-xs font-semibold mb-1">物品分类 *</label>
            <select v-model="pubForm.category" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm">
              <option value="电子数码">电子数码</option>
              <option value="校园卡/证件">校园卡/证件</option>
              <option value="雨伞/水杯">雨伞/水杯</option>
              <option value="钥匙/饰品">钥匙/饰品</option>
              <option value="书包/文具">书包/文具</option>
              <option value="其他">其他</option>
            </select>
          </div>
          <div>
            <label class="block text-xs font-semibold mb-1">校园区域（联动地图）*</label>
            <select v-model="pubForm.campusZone" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm">
              <optgroup v-for="g in CAMPUS_ZONE_GROUPS" :key="g.group" :label="g.group">
                <option v-for="z in g.items" :key="z.zone" :value="z.zone">{{ z.label }}</option>
              </optgroup>
            </select>
          </div>
        </div>

        <div>
          <label class="block text-xs font-semibold mb-1">具体位置 *</label>
          <input v-model="pubForm.exactLocation" required placeholder="如：中心图书馆 3F 靠窗 32 号自习桌" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
        </div>

        <div>
          <label class="block text-xs font-semibold mb-1">详细特征描述 *</label>
          <textarea v-model="pubForm.description" required minlength="6" rows="3" placeholder="描述颜色、外观、时间等（建议保留1-2处隐秘细节用于防冒领核验）" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm"></textarea>
        </div>

        <!-- 上传图片 -->
        <div class="space-y-2">
          <label class="block text-xs font-semibold">物品照片（可选，最多 4 张）</label>
          <div class="flex flex-wrap items-center gap-2">
            <img v-for="(url, i) in pubForm.images" :key="i" :src="url" class="w-16 h-16 object-cover rounded-lg border border-[var(--border)]" />
            <label v-if="pubForm.images.length < 4" class="w-16 h-16 rounded-lg border border-dashed border-[var(--border)] flex items-center justify-center text-xs cursor-pointer hover:border-[var(--primary)]">
              <span>{{ uploading ? '...' : '+ 上传' }}</span>
              <input type="file" accept="image/*" class="hidden" @change="handleFileSelect" />
            </label>
          </div>
        </div>

        <!-- 防冒领问题 (招领类型) -->
        <div v-if="pubForm.type === 'FOUND'" class="rounded-xl border border-[var(--border)] bg-[var(--background)] p-3.5 space-y-2.5">
          <div class="text-xs font-semibold text-[var(--primary)]">防冒领特征核验设置（推荐）</div>
          <input v-model="pubForm.verifyQuestion" placeholder="提问：如“保护壳里面贴了什么贴纸？”" class="w-full px-3 py-2 rounded-lg border border-[var(--border)] bg-[var(--card)] text-xs" />
          <input v-model="pubForm.verifyAnswer" placeholder="参考答案（仅你自己在审核时可见，绝不对外暴露）" class="w-full px-3 py-2 rounded-lg border border-[var(--border)] bg-[var(--card)] text-xs" />
        </div>

        <label class="flex items-center gap-2 text-xs cursor-pointer">
          <input type="checkbox" :checked="pubForm.isUrgent === 1" @change="pubForm.isUrgent = $event.target.checked ? 1 : 0" />
          <span>标记为「急寻 / 高价值物品」（自动推送管理员置顶复核）</span>
        </label>

        <div class="flex justify-end gap-2 pt-2 border-t border-[var(--border)]">
          <button type="button" @click="publishDialog?.close()" class="px-4 py-2 rounded-xl border border-[var(--border)] text-xs font-medium">取消</button>
          <button type="submit" :disabled="publishing" class="px-5 py-2 rounded-xl bg-[var(--primary)] text-[var(--primary-foreground)] text-xs font-semibold">
            {{ publishing ? '发布中...' : '立即发布' }}
          </button>
        </div>
      </form>
    </dialog>

    <!-- Toast -->
    <div v-if="toastText" class="fixed bottom-5 right-5 z-50 px-4 py-2.5 rounded-xl bg-[var(--foreground)] text-[var(--background)] text-xs font-medium shadow-lg">
      {{ toastText }}
    </div>
  </div>
</template>
