<script setup>
import { reactive, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { registerApi } from '@/api/auth'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const mode = ref('login')
const form = reactive({
  studentNo: '20230001',
  username: '',
  password: '',
  college: '软件工程学院',
  phone: '',
  wechat: ''
})
const errorMsg = ref('')
const loading = ref(false)

async function handleSubmit() {
  errorMsg.value = ''
  loading.value = true
  try {
    if (mode.value === 'login') {
      await userStore.login({ studentNo: form.studentNo, password: form.password })
    } else {
      const res = await registerApi(form)
      userStore.token = res.token
      userStore.user = res.user
      localStorage.setItem('campus_token', res.token)
      localStorage.setItem('campus_user', JSON.stringify(res.user))
    }
    router.push(route.query.redirect || '/')
  } catch (err) {
    errorMsg.value = err.message || '操作失败，请检查后端服务是否启动'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="max-w-md mx-auto mt-8 rounded-2xl border border-[var(--border)] bg-[var(--card)] p-6 space-y-5">
    <div class="flex items-center justify-between">
      <div>
        <h1 class="text-xl font-bold">{{ mode === 'login' ? '校园统一登录' : '新同学注册' }}</h1>
        <p class="text-xs text-[var(--muted-foreground)] mt-1">演示账号：20230001（学生）/ admin001（管理员），密码 123456</p>
      </div>
    </div>

    <div class="grid grid-cols-2 gap-1 p-1 rounded-xl bg-[var(--background)] border border-[var(--border)] text-xs font-semibold">
      <button type="button" @click="mode = 'login'; errorMsg = ''" class="py-1.5 rounded-lg" :class="mode === 'login' ? 'bg-[var(--card)] shadow-sm' : 'text-[var(--muted-foreground)]'">登录</button>
      <button type="button" @click="mode = 'register'; errorMsg = ''" class="py-1.5 rounded-lg" :class="mode === 'register' ? 'bg-[var(--card)] shadow-sm' : 'text-[var(--muted-foreground)]'">学号注册</button>
    </div>

    <form class="space-y-3.5" @submit.prevent="handleSubmit">
      <div>
        <label class="block text-xs font-semibold mb-1">学号 / 工号 *</label>
        <input v-model="form.studentNo" required class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
      </div>

      <template v-if="mode === 'register'">
        <div class="grid grid-cols-2 gap-2.5">
          <div>
            <label class="block text-xs font-semibold mb-1">真实姓名 *</label>
            <input v-model="form.username" required placeholder="如：林知夏" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold mb-1">学院</label>
            <input v-model="form.college" placeholder="如：软件工程学院" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
          </div>
        </div>
        <div class="grid grid-cols-2 gap-2.5">
          <div>
            <label class="block text-xs font-semibold mb-1">手机号</label>
            <input v-model="form.phone" placeholder="核验通过后才展示" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold mb-1">微信号</label>
            <input v-model="form.wechat" placeholder="可选" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
          </div>
        </div>
      </template>

      <div>
        <label class="block text-xs font-semibold mb-1">密码 *</label>
        <input v-model="form.password" type="password" required minlength="6" placeholder="请输入至少 6 位密码" class="w-full px-3.5 py-2 rounded-xl border border-[var(--border)] bg-[var(--background)] text-sm" />
      </div>

      <div v-if="errorMsg" class="text-xs text-[var(--error)]">{{ errorMsg }}</div>
      <button type="submit" :disabled="loading" class="w-full py-2.5 rounded-xl bg-[var(--primary)] text-[var(--primary-foreground)] text-sm font-semibold hover:opacity-90 disabled:opacity-60">
        {{ loading ? '提交中...' : mode === 'login' ? '立即登录' : '注册并进入平台' }}
      </button>
    </form>
  </div>
</template>
