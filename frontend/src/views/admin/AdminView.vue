<script setup>
import { onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import {
  getStatsOverviewApi,
  getStatsTrendApi,
  getAuditQueueApi,
  handleAuditApi,
  getAdminUsersApi,
  toggleUserStatusApi,
  updateAdminUserApi
} from '@/api/matchAdmin'

const overview = ref({ totalCount: 0, resolvedCount: 0, recoveryRate: 0, pendingAudits: 0, topZone: '-', zoneDistribution: {} })
const audits = ref([])
const users = ref([])
const auditFilter = ref('PENDING')
const msg = ref('')
const zoneChartRef = ref(null)
const trendChartRef = ref(null)
const editUserDialog = ref(null)
const savingUser = ref(false)
const editUserError = ref('')
const editUserForm = reactive({
  id: null,
  studentNo: '',
  username: '',
  college: '',
  phone: '',
  password: ''
})

function openEditUser(u) {
  editUserError.value = ''
  Object.assign(editUserForm, {
    id: u.id,
    studentNo: u.studentNo || '',
    username: u.username || '',
    college: u.college || '',
    phone: u.phone || '',
    password: ''
  })
  editUserDialog.value?.showModal()
}

async function saveEditUser() {
  editUserError.value = ''
  savingUser.value = true
  try {
    await updateAdminUserApi(editUserForm.id, {
      studentNo: editUserForm.studentNo,
      username: editUserForm.username,
      college: editUserForm.college,
      phone: editUserForm.phone,
      password: editUserForm.password || undefined
    })
    editUserDialog.value?.close()
    msg.value = `✓ 已更新账号 ${editUserForm.studentNo}${editUserForm.password ? '（含密码重置）' : ''}`
    loadAll()
  } catch (e) {
    editUserError.value = e.message || '保存失败'
  } finally {
    savingUser.value = false
  }
}

async function loadAll() {
  const [ov, trend, au, us] = await Promise.all([
    getStatsOverviewApi().catch(() => null),
    getStatsTrendApi().catch(() => null),
    getAuditQueueApi(auditFilter.value).catch(() => []),
    getAdminUsersApi().catch(() => [])
  ])
  if (ov) overview.value = ov
  audits.value = au || []
  users.value = us || []

  if (zoneChartRef.value && ov?.zoneDistribution) {
    const entries = Object.entries(ov.zoneDistribution)
    const chart = echarts.getInstanceByDom(zoneChartRef.value) || echarts.init(zoneChartRef.value)
    chart.setOption({
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'category', data: entries.map(([k]) => k) },
      yAxis: { type: 'value', minInterval: 1 },
      series: [{ type: 'bar', data: entries.map(([, v]) => v), barWidth: 32, itemStyle: { borderRadius: [6, 6, 0, 0], color: '#4f46e5' } }]
    })
  }

  if (trendChartRef.value && trend) {
    const chart = echarts.getInstanceByDom(trendChartRef.value) || echarts.init(trendChartRef.value)
    chart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['失物招领', '寻物启事', '已找回'], bottom: 0 },
      xAxis: { type: 'category', data: trend.dates || [] },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        { name: '失物招领', type: 'line', smooth: true, data: trend.foundCounts || [], itemStyle: { color: '#4f46e5' } },
        { name: '寻物启事', type: 'line', smooth: true, data: trend.lostCounts || [], itemStyle: { color: '#d97706' } },
        { name: '已找回', type: 'line', smooth: true, data: trend.resolvedCounts || [], itemStyle: { color: '#059669' } }
      ]
    })
  }
}

async function handleAudit(id, approve) {
  await handleAuditApi(id, { approve, remark: approve ? '复核通过' : '请补充隐私脱敏后重新发布' })
  msg.value = approve ? '✓ 已审核通过上架' : '已驳回并通知发帖人'
  loadAll()
}

async function handleToggleUser(u) {
  const next = u.status === 1 ? 0 : 1
  await toggleUserStatusApi(u.id, next)
  msg.value = next === 0 ? `已封禁账号 ${u.studentNo}` : `已解封账号 ${u.studentNo}`
  loadAll()
}

async function exportExcel() {
  const token = localStorage.getItem('campus_token')
  const apiBase = import.meta.env.VITE_API_BASE_URL || '/api'
  const res = await fetch(`${apiBase}/stats/export`, {
    headers: { Authorization: `Bearer ${token}` }
  })
  if (!res.ok) {
    msg.value = '⚠ 导出失败，请确认当前为管理员账号'
    return
  }
  const blob = await res.blob()
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = '校园失物招领汇总报表.xlsx'
  a.click()
  URL.revokeObjectURL(url)
  msg.value = '✓ 已导出 Excel 汇总报表'
}

onMounted(loadAll)
</script>

<template>
  <div class="space-y-6">
    <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
      <div>
        <h1 class="text-xl font-bold">管理员审核台 &amp; 校园数据看板</h1>
        <p class="text-xs text-[var(--muted-foreground)] mt-0.5">敏感证件/高价值物品审核、用户风控管理与 EasyExcel 一键导出</p>
      </div>
      <button type="button" @click="exportExcel" class="px-4 py-2 rounded-xl bg-[var(--success)] text-white text-xs font-semibold hover:opacity-90 self-start sm:self-auto">
        ⬇ 导出 Excel 汇总报表 (.xlsx)
      </button>
    </div>

    <div v-if="msg" class="text-xs font-medium text-[var(--primary)]">{{ msg }}</div>

    <!-- KPI Cards -->
    <div class="grid grid-cols-2 lg:grid-cols-4 gap-4">
      <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4">
        <div class="text-xs text-[var(--muted-foreground)]">待审核队列</div>
        <div class="text-2xl font-bold mt-1 text-[var(--warning)] tabular-nums">{{ overview.pendingAudits }}</div>
      </div>
      <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4">
        <div class="text-xs text-[var(--muted-foreground)]">平台累计帖子</div>
        <div class="text-2xl font-bold mt-1 tabular-nums">{{ overview.totalCount }}</div>
      </div>
      <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4">
        <div class="text-xs text-[var(--muted-foreground)]">累计找回率</div>
        <div class="text-2xl font-bold mt-1 text-[var(--success)] tabular-nums">{{ overview.recoveryRate }}%</div>
      </div>
      <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-4">
        <div class="text-xs text-[var(--muted-foreground)]">高频丢失区 TOP1</div>
        <div class="text-lg font-bold mt-1.5">{{ overview.topZone }}</div>
      </div>
    </div>

    <!-- ECharts 双图 -->
    <div class="grid grid-cols-1 lg:grid-cols-2 gap-5">
      <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5">
        <h2 class="font-bold text-sm mb-3">各校园区域失物分布</h2>
        <div ref="zoneChartRef" class="w-full h-64"></div>
      </div>
      <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5">
        <h2 class="font-bold text-sm mb-3">近 7 天发布与找回趋势</h2>
        <div ref="trendChartRef" class="w-full h-64"></div>
      </div>
    </div>

    <!-- 审核队列 -->
    <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5 space-y-3">
      <div class="flex items-center justify-between">
        <h2 class="font-bold text-base">敏感证件 / 高价值 / 举报审核队列</h2>
        <div class="inline-flex p-0.5 rounded-lg bg-[var(--background)] border border-[var(--border)] text-xs">
          <button type="button" @click="auditFilter = 'PENDING'; loadAll()" class="px-2.5 py-1 rounded-md" :class="auditFilter === 'PENDING' ? 'bg-[var(--card)] font-semibold' : 'text-[var(--muted-foreground)]'">待审核</button>
          <button type="button" @click="auditFilter = 'ALL'; loadAll()" class="px-2.5 py-1 rounded-md" :class="auditFilter === 'ALL' ? 'bg-[var(--card)] font-semibold' : 'text-[var(--muted-foreground)]'">全部记录</button>
        </div>
      </div>

      <div v-if="!audits.length" class="py-8 text-center text-xs text-[var(--muted-foreground)]">✓ 当前队列已全部处理完毕</div>
      <div v-else class="space-y-2.5">
        <div v-for="a in audits" :key="a.id" class="p-3.5 rounded-xl border border-[var(--border)] bg-[var(--background)] flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div class="space-y-1">
            <div class="font-semibold text-sm flex items-center gap-2">
              <span>{{ a.itemTitle }}</span>
              <span class="text-[11px] px-2 py-0.5 rounded-full bg-[var(--secondary)]">{{ a.triggerType }}</span>
            </div>
            <div class="text-xs text-[var(--muted-foreground)]">{{ a.authorName }} · {{ a.campusZone }} · {{ a.reason }}</div>
          </div>
          <div v-if="a.status === 'PENDING'" class="flex items-center gap-2 shrink-0">
            <button type="button" @click="handleAudit(a.id, false)" class="px-3 py-1.5 rounded-lg border border-[var(--border)] text-xs hover:text-[var(--error)]">驳回下架</button>
            <button type="button" @click="handleAudit(a.id, true)" class="px-3.5 py-1.5 rounded-lg bg-[var(--success)] text-white text-xs font-semibold">通过上架</button>
          </div>
          <span v-else class="text-xs font-semibold text-[var(--muted-foreground)] shrink-0">{{ a.status }}</span>
        </div>
      </div>
    </div>

    <!-- 用户风控表 -->
    <div class="rounded-2xl border border-[var(--border)] bg-[var(--card)] p-5 space-y-3 overflow-x-auto">
      <h2 class="font-bold text-base">校园用户管理</h2>
      <table class="w-full text-left text-xs">
        <thead class="border-b border-[var(--border)] text-[var(--muted-foreground)]">
          <tr>
            <th class="py-2 pr-3">学号</th>
            <th class="py-2 pr-3">姓名</th>
            <th class="py-2 pr-3">学院</th>
            <th class="py-2 pr-3">信用分</th>
            <th class="py-2 pr-3">状态</th>
            <th class="py-2 text-right">操作</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-[var(--border)]">
          <tr v-for="u in users" :key="u.id">
            <td class="py-2.5 pr-3 font-mono">{{ u.studentNo }}</td>
            <td class="py-2.5 pr-3 font-semibold">{{ u.username }}</td>
            <td class="py-2.5 pr-3">{{ u.college }}</td>
            <td class="py-2.5 pr-3">{{ u.creditScore }}</td>
            <td class="py-2.5 pr-3">
              <span class="px-2 py-0.5 rounded-full" :class="u.status === 1 ? 'bg-[var(--success)]/15 text-[var(--success)]' : 'bg-[var(--error)]/15 text-[var(--error)]'">
                {{ u.status === 1 ? '正常' : '已封禁' }}
              </span>
            </td>
            <td class="py-2.5 text-right space-x-1.5 whitespace-nowrap">
              <button type="button" @click="openEditUser(u)" class="px-2.5 py-1 rounded-lg border border-[var(--primary)]/40 text-[var(--primary)] hover:bg-[var(--primary)]/10 font-medium">
                修改账号/密码
              </button>
              <button v-if="u.role !== 'ADMIN'" type="button" @click="handleToggleUser(u)" class="px-2.5 py-1 rounded-lg border border-[var(--border)] hover:bg-[var(--secondary)]">
                {{ u.status === 1 ? '封禁' : '解封' }}
              </button>
              <span v-else class="text-[var(--muted-foreground)] px-1">管理员</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 管理员修改用户账号与密码弹窗 -->
    <dialog ref="editUserDialog" closedby="any" class="app-dialog" aria-labelledby="edit-user-heading">
      <div class="p-5 border-b border-[var(--border)] flex items-center justify-between">
        <div>
          <h1 id="edit-user-heading" class="text-base font-bold">修改用户账号与密码</h1>
          <p class="text-xs text-[var(--muted-foreground)] mt-0.5">支持修改登录学号/工号、基本资料或直接重置密码（BCrypt 加密存储）</p>
        </div>
        <form method="dialog"><button type="submit" class="p-1.5 rounded-lg hover:bg-[var(--secondary)]">✕</button></form>
      </div>
      <form class="p-5 space-y-4" @submit.prevent="saveEditUser">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label class="block text-xs font-semibold mb-1">登录账号（学号 / 工号）*</label>
            <input v-model="editUserForm.studentNo" required class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm font-mono" />
          </div>
          <div>
            <label class="block text-xs font-semibold mb-1">姓名 *</label>
            <input v-model="editUserForm.username" required class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
          </div>
        </div>
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label class="block text-xs font-semibold mb-1">学院 / 部门</label>
            <input v-model="editUserForm.college" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold mb-1">手机号</label>
            <input v-model="editUserForm.phone" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
          </div>
        </div>
        <div>
          <label class="block text-xs font-semibold mb-1">重置密码（留空则不修改原密码）</label>
          <input v-model="editUserForm.password" type="password" minlength="6" placeholder="输入 6 位以上新密码，留空保持不变" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
        </div>
        <div v-if="editUserError" class="text-xs text-[var(--error)]">{{ editUserError }}</div>
        <div class="flex justify-end gap-2 pt-2 border-t border-[var(--border)]">
          <button type="button" @click="editUserDialog?.close()" class="px-4 py-2 rounded-xl border border-[var(--border)] text-xs font-medium">取消</button>
          <button type="submit" :disabled="savingUser" class="px-5 py-2 rounded-xl bg-[var(--primary)] text-[var(--primary-foreground)] text-xs font-semibold">
            {{ savingUser ? '保存中...' : '保存修改' }}
          </button>
        </div>
      </form>
    </dialog>
  </div>
</template>
