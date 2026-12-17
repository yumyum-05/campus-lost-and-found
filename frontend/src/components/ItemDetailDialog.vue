<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getItemDetailApi, submitClaimApi } from '@/api/item'
import { getCommentsApi, postCommentApi, deleteCommentApi } from '@/api/auth'
import { submitReportApi } from '@/api/matchAdmin'

const props = defineProps({
  itemId: { type: Number, default: null }
})
const emit = defineEmits(['close', 'updated'])

const router = useRouter()
const userStore = useUserStore()

const dialogRef = ref(null)
const detail = ref(null)
const comments = ref([])
const loading = ref(false)
const claimAnswer = ref('')
const claimMsg = ref('')
const commentText = ref('')
const replyTarget = ref(null)
const reportOpen = ref(false)
const reportReason = ref('')
const feedback = ref('')

function parseImages(raw) {
  if (!raw) return []
  try {
    const arr = typeof raw === 'string' ? JSON.parse(raw) : raw
    return Array.isArray(arr) ? arr : []
  } catch {
    return []
  }
}

async function loadAll(id) {
  if (!id) return
  loading.value = true
  claimAnswer.value = ''
  claimMsg.value = ''
  feedback.value = ''
  reportOpen.value = false
  replyTarget.value = null
  try {
    const [d, c] = await Promise.all([getItemDetailApi(id), getCommentsApi(id)])
    detail.value = d
    comments.value = c || []
  } finally {
    loading.value = false
  }
}

watch(
  () => props.itemId,
  (id) => {
    if (id) {
      loadAll(id)
      dialogRef.value?.showModal()
    } else if (dialogRef.value?.open) {
      dialogRef.value.close()
    }
  }
)

function handleClose() {
  if (dialogRef.value) dialogRef.value.returnValue = ''
  emit('close')
}

async function handleClaim() {
  if (!userStore.isLoggedIn) {
    dialogRef.value?.close()
    router.push('/login')
    return
  }
  try {
    await submitClaimApi({ itemId: detail.value.id, answerText: claimAnswer.value })
    claimMsg.value = '✓ 认领核验申请已提交！请前往「个人中心」查看拾主核验进度。'
    claimAnswer.value = ''
    emit('updated')
  } catch (e) {
    claimMsg.value = '⚠ ' + (e.message || '提交失败')
  }
}

async function handleComment() {
  if (!userStore.isLoggedIn) {
    dialogRef.value?.close()
    router.push('/login')
    return
  }
  if (!commentText.value.trim()) return
  try {
    await postCommentApi({
      itemId: detail.value.id,
      parentId: replyTarget.value?.rootId || 0,
      replyToUser: replyTarget.value?.userId || null,
      content: commentText.value.trim()
    })
    commentText.value = ''
    replyTarget.value = null
    comments.value = (await getCommentsApi(detail.value.id)) || []
  } catch (e) {
    feedback.value = e.message || '评论失败'
  }
}

async function handleDeleteComment(cid) {
  await deleteCommentApi(cid)
  comments.value = (await getCommentsApi(detail.value.id)) || []
}

async function handleReport() {
  if (!userStore.isLoggedIn) {
    dialogRef.value?.close()
    router.push('/login')
    return
  }
  if (!reportReason.value.trim()) return
  try {
    await submitReportApi({ itemId: detail.value.id, reason: reportReason.value.trim() })
    reportOpen.value = false
    reportReason.value = ''
    feedback.value = '✓ 已提交举报，管理员将尽快审核处理。'
  } catch (e) {
    feedback.value = '⚠ ' + (e.message || '举报失败')
  }
}
</script>

<template>
  <dialog ref="dialogRef" closedby="any" class="app-dialog" aria-labelledby="item-detail-heading" @close="handleClose">
    <div class="p-5 border-b border-[var(--border)] flex items-start justify-between gap-4 shrink-0">
      <div>
        <div v-if="detail" class="flex flex-wrap items-center gap-1.5 mb-1.5">
          <span
            class="text-xs font-semibold px-2 py-0.5 rounded-md"
            :class="detail.status === 'RESOLVED' ? 'bg-[var(--success)]/15 text-[var(--success)]' : detail.type === 'FOUND' ? 'bg-[var(--primary)]/15 text-[var(--primary)]' : 'bg-[var(--warning)]/15 text-[var(--warning)]'"
          >
            {{ detail.status === 'RESOLVED' ? '已找回' : detail.type === 'FOUND' ? '失物招领' : '寻物启事' }}
          </span>
          <span class="text-xs px-2 py-0.5 rounded-md bg-[var(--secondary)] text-[var(--secondary-foreground)]">{{ detail.category }}</span>
          <span class="text-xs text-[var(--muted-foreground)]">浏览 {{ detail.viewCount || 0 }}</span>
        </div>
        <h1 id="item-detail-heading" class="text-lg font-bold leading-snug">{{ detail?.title || '加载中...' }}</h1>
      </div>
      <form method="dialog">
        <button type="submit" aria-label="关闭详情" class="p-1.5 rounded-lg hover:bg-[var(--secondary)] text-[var(--muted-foreground)]">✕</button>
      </form>
    </div>

    <div v-if="loading" class="p-10 text-center text-sm text-[var(--muted-foreground)]">正在加载物品详情...</div>
    <div v-else-if="detail" class="p-5 overflow-y-auto space-y-5">
      <!-- 图片展示 -->
      <div v-if="parseImages(detail.images).length" class="grid grid-cols-2 gap-2">
        <img
          v-for="(img, idx) in parseImages(detail.images)"
          :key="idx"
          :src="img"
          alt="物品照片"
          class="w-full h-44 object-cover rounded-xl border border-[var(--border)]"
        />
      </div>

      <!-- 位置与发布人 -->
      <div class="grid grid-cols-1 sm:grid-cols-2 gap-2.5 text-xs">
        <div class="p-3 rounded-xl bg-[var(--background)] border border-[var(--border)]">
          <div class="text-[var(--muted-foreground)]">具体位置</div>
          <div class="font-semibold mt-0.5">{{ detail.campusZone }} · {{ detail.exactLocation }}</div>
        </div>
        <div class="p-3 rounded-xl bg-[var(--background)] border border-[var(--border)]">
          <div class="text-[var(--muted-foreground)]">发布人</div>
          <div class="font-semibold mt-0.5">{{ detail.authorName }}（{{ detail.authorCollege }}）· 信用分 {{ detail.authorCredit }}</div>
        </div>
      </div>

      <!-- 详细描述 -->
      <div class="space-y-1">
        <div class="flex items-center justify-between">
          <span class="text-xs font-semibold text-[var(--muted-foreground)]">详细描述</span>
          <button type="button" @click="reportOpen = !reportOpen" class="text-xs text-[var(--muted-foreground)] hover:text-[var(--error)]">
            举报此帖
          </button>
        </div>
        <p class="text-sm leading-relaxed">{{ detail.description }}</p>
      </div>

      <!-- 举报表单 -->
      <div v-if="reportOpen" class="p-3 rounded-xl border border-[var(--error)]/40 bg-[var(--error)]/5 space-y-2">
        <div class="text-xs font-semibold text-[var(--error)]">举报违规或隐私未脱敏信息</div>
        <div class="flex gap-2">
          <input v-model="reportReason" placeholder="请简述举报理由..." class="flex-1 px-3 py-1.5 rounded-lg border border-[var(--border)] bg-[var(--card)] text-xs" />
          <button type="button" @click="handleReport" class="px-3 py-1.5 rounded-lg bg-[var(--error)] text-white text-xs font-semibold">提交举报</button>
        </div>
      </div>

      <div v-if="feedback" class="text-xs font-medium text-[var(--primary)]">{{ feedback }}</div>

      <!-- 防冒领特征核验区 -->
      <div v-if="detail.type === 'FOUND' && detail.status !== 'RESOLVED'" class="rounded-xl border border-[var(--primary)]/35 bg-[var(--primary)]/5 p-4 space-y-3">
        <div class="flex items-center justify-between">
          <div class="font-bold text-sm text-[var(--primary)]">防冒领特征核验</div>
          <span class="text-xs text-[var(--muted-foreground)]">核验通过后解锁拾主联系方式</span>
        </div>
        <div class="text-xs font-medium">拾主提问：{{ detail.verifyQuestion || '请描述物品的一处独特外观特征' }}</div>
        <form class="flex flex-col sm:flex-row gap-2" @submit.prevent="handleClaim">
          <input
            v-model="claimAnswer"
            required
            minlength="1"
            placeholder="输入你的特征核验答案..."
            class="flex-1 px-3 py-2 rounded-lg border border-[var(--border)] bg-[var(--card)] text-xs"
          />
          <button type="submit" class="px-4 py-2 rounded-lg bg-[var(--primary)] text-[var(--primary-foreground)] text-xs font-semibold shrink-0">
            提交认领申请
          </button>
        </form>
        <div v-if="claimMsg" class="text-xs font-medium text-[var(--primary)]">{{ claimMsg }}</div>
      </div>

      <div v-else-if="detail.status === 'RESOLVED'" class="rounded-xl border border-[var(--success)]/35 bg-[var(--success)]/10 p-3.5 text-xs text-[var(--success)] font-medium">
        ✓ 该物品已完成核验并成功物归原主！
      </div>

      <!-- 线索评论区 (支持二级回复与 DFA 敏感词自动过滤) -->
      <div class="space-y-3 pt-2 border-t border-[var(--border)]">
        <div class="text-xs font-semibold">线索留言（{{ comments.length }} · 已启用 DFA 敏感词过滤）</div>
        <div v-if="!comments.length" class="text-xs text-[var(--muted-foreground)]">暂无线索留言，快来留下第一条线索吧～</div>
        <div v-else class="space-y-2.5">
          <div v-for="c in comments" :key="c.id" class="p-3 rounded-xl bg-[var(--background)] border border-[var(--border)] text-xs space-y-2">
            <div class="flex items-center justify-between">
              <span class="font-semibold">{{ c.username }} <span class="font-normal text-[var(--muted-foreground)]">{{ c.college }}</span></span>
              <div class="flex items-center gap-2">
                <button type="button" @click="replyTarget = { rootId: c.id, userId: c.userId, name: c.username }" class="text-[var(--primary)] hover:underline">回复</button>
                <button v-if="userStore.user?.id === c.userId || userStore.isAdmin" type="button" @click="handleDeleteComment(c.id)" class="text-[var(--muted-foreground)] hover:text-[var(--error)]">删除</button>
              </div>
            </div>
            <div>{{ c.content }}</div>
            <div v-if="c.replies?.length" class="pl-3 border-l-2 border-[var(--border)] space-y-1.5 pt-1">
              <div v-for="r in c.replies" :key="r.id" class="flex items-start justify-between gap-2">
                <div>
                  <span class="font-semibold">{{ r.username }}</span>
                  <span v-if="r.replyToName" class="text-[var(--muted-foreground)]"> 回复 {{ r.replyToName }}</span>：
                  <span>{{ r.content }}</span>
                </div>
                <button v-if="userStore.user?.id === r.userId || userStore.isAdmin" type="button" @click="handleDeleteComment(r.id)" class="text-[var(--muted-foreground)] hover:text-[var(--error)] shrink-0">删除</button>
              </div>
            </div>
          </div>
        </div>

        <form class="space-y-1.5" @submit.prevent="handleComment">
          <div v-if="replyTarget" class="flex items-center justify-between text-xs text-[var(--primary)]">
            <span>正在回复 @{{ replyTarget.name }}</span>
            <button type="button" @click="replyTarget = null" class="hover:underline">取消回复</button>
          </div>
          <div class="flex gap-2">
            <input
              v-model="commentText"
              required
              placeholder="提供线索、问询细节或帮顶一下..."
              class="flex-1 px-3 py-2 rounded-lg border border-[var(--border)] bg-[var(--background)] text-xs"
            />
            <button type="submit" class="px-3.5 py-2 rounded-lg bg-[var(--secondary)] text-[var(--secondary-foreground)] text-xs font-semibold">发送</button>
          </div>
        </form>
      </div>
    </div>
  </dialog>
</template>
