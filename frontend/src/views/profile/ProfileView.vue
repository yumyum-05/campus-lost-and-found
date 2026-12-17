<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useUserStore } from '@/stores/user'
import { updateMeApi } from '@/api/auth'
import { getMyItemsApi, resolveItemApi, deleteItemApi, getMyClaimsApi, getReceivedClaimsApi, reviewClaimApi } from '@/api/item'
import ItemDetailDialog from '@/components/ItemDetailDialog.vue'

const userStore = useUserStore()
const tab = ref('posts')
const myPosts = ref([])
const myClaims = ref([])
const receivedClaims = ref([])
const editingProfile = ref(false)
const msg = ref('')
const activeItemId = ref(null)

const profileForm = reactive({ username: '', college: '', phone: '', wechat: '' })

const badgeLevel = computed(() => {
  const s = userStore.user?.creditScore ?? 100
  if (s >= 106) return '拾金不昧 Lv.4 金牌守护者'
  if (s >= 102) return '拾金不昧 Lv.3 校园之光'
  if (s >= 98) return '拾金不昧 Lv.2 热心同学'
  return '拾金不昧 Lv.1 新晋成员'
})

async function loadAll() {
  await userStore.refreshMe()
  if (userStore.user) {
    Object.assign(profileForm, {
      username: userStore.user.username || '',
      college: userStore.user.college || '',
      phone: userStore.user.phone || '',
      wechat: userStore.user.wechat || ''
    })
  }
  const [posts, mine, rec] = await Promise.all([
    getMyItemsApi().catch(() => []),
    getMyClaimsApi().catch(() => []),
    getReceivedClaimsApi().catch(() => [])
  ])
  myPosts.value = posts || []
  myClaims.value = mine || []
  receivedClaims.value = rec || []
}

async function saveProfile() {
  await updateMeApi(profileForm)
  await userStore.refreshMe()
  editingProfile.value = false
  msg.value = '✓ 个人资料已更新'
}

async function handleResolve(id) {
  await resolveItemApi(id)
  msg.value = '✓ 已标记为「已找回」'
  loadAll()
}

async function handleDelete(id) {
  await deleteItemApi(id)
  msg.value = '✓ 帖子已删除'
  loadAll()
}

async function handleReview(claimId, approve) {
  try {
    await reviewClaimApi(claimId, {
      approve,
      remark: approve ? '核验通过，请通过手机号或微信联系我当面交接！' : '特征核验不匹配，请核实后重新提交'
    })
    msg.value = approve ? '✓ 已核验通过！对方已解锁你的联系方式，你的信用分 +2' : '已驳回该认领申请'
    loadAll()
  } catch (e) {
    msg.value = '⚠ ' + (e.message || '操作失败')
  }
}

onMounted(loadAll)
</script>

<template>
  <div class="space-y-5">
    <!-- 用户资料卡片 -->
    <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5 space-y-4">
      <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div class="flex items-center gap-3.5">
          <div class="w-12 h-12 rounded-full bg-[var(--primary)] text-[var(--primary-foreground)] flex items-center justify-center font-bold text-lg">
            {{ userStore.user?.username?.slice(0, 1) || '学' }}
          </div>
          <div>
            <div class="font-bold text-base flex flex-wrap items-center gap-2">
              {{ userStore.user?.username }} · {{ userStore.user?.college }}
              <span class="text-xs font-medium px-2 py-0.5 rounded-full bg-[var(--success)]/15 text-[var(--success)]">已实名认证</span>
            </div>
            <div class="text-xs text-[var(--muted-foreground)] mt-0.5">
              学号 {{ userStore.user?.studentNo }} · 校园信用分 <strong class="text-[var(--foreground)]">{{ userStore.user?.creditScore ?? 100 }}</strong> · {{ badgeLevel }}
            </div>
          </div>
        </div>
        <button type="button" @click="editingProfile = !editingProfile" class="px-3.5 py-1.5 rounded-xl border border-[var(--border)] text-xs font-medium hover:bg-[var(--secondary)] self-start sm:self-auto">
          {{ editingProfile ? '收起编辑' : '编辑联系方式' }}
        </button>
      </div>

      <form v-if="editingProfile" class="grid grid-cols-1 sm:grid-cols-4 gap-2.5 pt-3 border-t border-[var(--border)]" @submit.prevent="saveProfile">
        <input v-model="profileForm.username" placeholder="姓名" class="px-3 py-2 rounded-lg border border-[var(--border)] bg-[var(--background)] text-xs" />
        <input v-model="profileForm.college" placeholder="学院" class="px-3 py-2 rounded-lg border border-[var(--border)] bg-[var(--background)] text-xs" />
        <input v-model="profileForm.phone" placeholder="手机号（认领通过后展示）" class="px-3 py-2 rounded-lg border border-[var(--border)] bg-[var(--background)] text-xs" />
        <div class="flex gap-2">
          <input v-model="profileForm.wechat" placeholder="微信号" class="flex-1 px-3 py-2 rounded-lg border border-[var(--border)] bg-[var(--background)] text-xs" />
          <button type="submit" class="px-4 py-2 rounded-lg bg-[var(--primary)] text-[var(--primary-foreground)] text-xs font-semibold shrink-0">保存</button>
        </div>
      </form>
    </div>

    <div v-if="msg" class="text-xs font-medium text-[var(--primary)] px-1">{{ msg }}</div>

    <!-- 分页签 -->
    <div class="inline-flex p-1 rounded-xl bg-[var(--card)] border border-[var(--border)] text-xs font-semibold">
      <button type="button" @click="tab = 'posts'" class="px-4 py-1.5 rounded-lg" :class="tab === 'posts' ? 'bg-[var(--primary)] text-[var(--primary-foreground)]' : 'text-[var(--muted-foreground)]'">
        我发布的 ({{ myPosts.length }})
      </button>
      <button type="button" @click="tab = 'received'" class="px-4 py-1.5 rounded-lg" :class="tab === 'received' ? 'bg-[var(--primary)] text-[var(--primary-foreground)]' : 'text-[var(--muted-foreground)]'">
        待我核验 ({{ receivedClaims.filter((c) => c.status === 'PENDING').length }})
      </button>
      <button type="button" @click="tab = 'claims'" class="px-4 py-1.5 rounded-lg" :class="tab === 'claims' ? 'bg-[var(--primary)] text-[var(--primary-foreground)]' : 'text-[var(--muted-foreground)]'">
        我的认领 ({{ myClaims.length }})
      </button>
    </div>

    <!-- Tab 1: 我发布的 -->
    <div v-if="tab === 'posts'" class="space-y-3">
      <div v-if="!myPosts.length" class="rounded-2xl border border-dashed border-[var(--border)] bg-[var(--card)] p-10 text-center text-sm text-[var(--muted-foreground)]">你还没有发布过失物招领信息</div>
      <div v-for="it in myPosts" :key="it.id" class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div class="space-y-1 cursor-pointer" @click="activeItemId = it.id">
          <div class="flex items-center gap-2 text-xs">
            <span class="px-2 py-0.5 rounded-md font-semibold" :class="it.status === 'RESOLVED' ? 'bg-[var(--success)]/15 text-[var(--success)]' : 'bg-[var(--primary)]/15 text-[var(--primary)]'">
              {{ it.status === 'RESOLVED' ? '已找回' : it.status === 'CLAIMING' ? '核验中' : '进行中' }}
            </span>
            <span class="text-[var(--muted-foreground)]">{{ it.campusZone }} · {{ it.category }}</span>
          </div>
          <div class="font-bold text-sm">{{ it.title }}</div>
        </div>
        <div class="flex items-center gap-2 shrink-0">
          <button v-if="it.status !== 'RESOLVED'" type="button" @click="handleResolve(it.id)" class="px-3 py-1.5 rounded-lg bg-[var(--success)]/15 text-[var(--success)] text-xs font-semibold">标记已找回</button>
          <button type="button" @click="handleDelete(it.id)" class="px-3 py-1.5 rounded-lg border border-[var(--border)] text-xs hover:text-[var(--error)]">删除</button>
        </div>
      </div>
    </div>

    <!-- Tab 2: 拾主审核收到的认领申请 -->
    <div v-if="tab === 'received'" class="space-y-3">
      <div v-if="!receivedClaims.length" class="rounded-2xl border border-dashed border-[var(--border)] bg-[var(--card)] p-10 text-center text-sm text-[var(--muted-foreground)]">暂未收到针对你发布物品的认领申请</div>
      <div v-for="c in receivedClaims" :key="c.id" class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4 space-y-3">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <div class="font-bold text-sm">{{ c.itemTitle }}</div>
          <span class="text-xs font-semibold px-2.5 py-0.5 rounded-full" :class="c.status === 'APPROVED' ? 'bg-[var(--success)]/15 text-[var(--success)]' : c.status === 'REJECTED' ? 'bg-[var(--error)]/15 text-[var(--error)]' : 'bg-[var(--warning)]/15 text-[var(--warning)]'">
            {{ c.status === 'APPROVED' ? '已通过' : c.status === 'REJECTED' ? '已驳回' : '待你核验' }}
          </span>
        </div>
        <div class="text-xs text-[var(--muted-foreground)]">
          申请人：<strong>{{ c.claimerName }}</strong>（{{ c.claimerCollege }} · 信用分 {{ c.claimerCredit }}）
        </div>
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-2.5 text-xs">
          <div class="p-3 rounded-xl bg-[var(--background)] border border-[var(--border)]">
            <div class="text-[var(--muted-foreground)]">申请人提交的答案</div>
            <div class="font-semibold mt-0.5">{{ c.answerText }}</div>
          </div>
          <div class="p-3 rounded-xl bg-[var(--background)] border border-[var(--border)]">
            <div class="text-[var(--muted-foreground)]">你预设的参考答案（仅你可见）</div>
            <div class="font-semibold mt-0.5 text-[var(--primary)]">{{ c.verifyAnswer || '（未设置参考答案，请人工核对）' }}</div>
          </div>
        </div>
        <div v-if="c.status === 'PENDING'" class="flex justify-end gap-2">
          <button type="button" @click="handleReview(c.id, false)" class="px-3.5 py-1.5 rounded-lg border border-[var(--border)] text-xs hover:text-[var(--error)]">特征不符，驳回</button>
          <button type="button" @click="handleReview(c.id, true)" class="px-4 py-1.5 rounded-lg bg-[var(--success)] text-white text-xs font-semibold">核验通过（解锁联系方式）</button>
        </div>
      </div>
    </div>

    <!-- Tab 3: 我提交的认领进度 -->
    <div v-if="tab === 'claims'" class="space-y-3">
      <div v-if="!myClaims.length" class="rounded-2xl border border-dashed border-[var(--border)] bg-[var(--card)] p-10 text-center text-sm text-[var(--muted-foreground)]">你还没有提交过认领申请</div>
      <div v-for="c in myClaims" :key="c.id" class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4 space-y-2.5">
        <div class="flex items-center justify-between">
          <div class="font-bold text-sm cursor-pointer hover:underline" @click="activeItemId = c.itemId">{{ c.itemTitle }}</div>
          <span class="text-xs font-semibold px-2.5 py-0.5 rounded-full" :class="c.status === 'APPROVED' ? 'bg-[var(--success)]/15 text-[var(--success)]' : c.status === 'REJECTED' ? 'bg-[var(--error)]/15 text-[var(--error)]' : 'bg-[var(--primary)]/15 text-[var(--primary)]'">
            {{ c.status === 'APPROVED' ? '核验通过' : c.status === 'REJECTED' ? '已驳回' : '待拾主核验' }}
          </span>
        </div>
        <div class="text-xs text-[var(--muted-foreground)]">我提交的答案：「{{ c.answerText }}」</div>
        <div v-if="c.status === 'APPROVED'" class="p-3 rounded-xl bg-[var(--success)]/10 border border-[var(--success)]/30 text-xs space-y-1">
          <div class="font-semibold text-[var(--success)]">✓ 拾主联系方式已解锁，请尽快线下交接：</div>
          <div>拾主：{{ c.finderName }} ｜ 手机：<strong>{{ c.finderPhone || '未填写' }}</strong> ｜ 微信：<strong>{{ c.finderWechat || '未填写' }}</strong></div>
        </div>
        <div v-else-if="c.reviewRemark" class="text-xs text-[var(--muted-foreground)]">核验备注：{{ c.reviewRemark }}</div>
      </div>
    </div>

    <ItemDetailDialog :item-id="activeItemId" @close="activeItemId = null" @updated="loadAll" />
  </div>
</template>
