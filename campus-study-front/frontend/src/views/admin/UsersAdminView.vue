<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { userAdminApi } from '@/api'
import type { Account, PageResult } from '@/api/types'
import { messageOf } from '@/api/errors'
import { useAuthStore } from '@/stores/auth'
import { useUsersAdminStore } from '@/stores/usersAdmin'
import { BLACKLIST_BELOW, CREDIT_COLOR, creditLevel } from '@/utils/credit'
import { message } from '@/ui/discrete'
import StateBlock from '@/components/common/StateBlock.vue'

const route = useRoute()
const auth = useAuthStore()
const users = useUsersAdminStore()

const keyword = ref(typeof route.query.q === 'string' ? route.query.q : '')
const status = ref<'all' | 'ok' | 'blocked'>('all')
const role = ref<'all' | 'STUDENT' | 'ADMIN'>('all')
const lowFirst = ref(false)
const page = ref(1)
const size = ref(20)

const server = ref<PageResult<Account> | null>(null)
const loading = ref(false)
const error = ref<string | null>(null)
const busyId = ref<number | null>(null)

// 后端只有分页接口：没有筛选条件时走服务端分页，否则载入全部用户后在本地筛选
const local = computed(() => !!keyword.value.trim() || status.value !== 'all' || role.value !== 'all' || lowFirst.value)

async function load() {
  loading.value = true
  error.value = null
  try {
    if (local.value) await users.loadAll()
    else server.value = await userAdminApi.page(page.value, size.value)
  } catch (e) {
    error.value = messageOf(e, '用户列表加载失败')
  } finally {
    loading.value = false
  }
}
onMounted(load)
watch([page, size, local], () => void load())
watch([keyword, status, role, lowFirst, size], () => (page.value = 1))

const filtered = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  let list = (users.all ?? []).filter(
    (u) =>
      (!k || u.username.toLowerCase().includes(k) || String(u.id) === k) &&
      (status.value === 'all' || (status.value === 'blocked') === u.blocked) &&
      (role.value === 'all' || u.role === role.value)
  )
  if (lowFirst.value) list = [...list].sort((a, b) => a.credit - b.credit || b.consecutiveNoShows - a.consecutiveNoShows)
  return list
})
const rows = computed(() => (local.value ? filtered.value.slice((page.value - 1) * size.value, page.value * size.value) : server.value?.items ?? []))
const total = computed(() => (local.value ? filtered.value.length : server.value?.total ?? 0))

async function toggle(u: Account) {
  busyId.value = u.id
  try {
    await users.setBlocked(u.id, !u.blocked)
    // 同步当前服务端分页数据
    if (server.value) server.value = { ...server.value, items: server.value.items.map((x) => (x.id === u.id ? { ...x, blocked: !u.blocked } : x)) }
    message.success(u.blocked ? `已解除 ${u.username} 的拉黑` : `已拉黑 ${u.username}`)
  } catch (e) {
    message.error(messageOf(e))
  } finally {
    busyId.value = null
  }
}
</script>

<template>
  <div class="page">
    <header class="page-head">
      <div>
        <h1>用户管理</h1>
        <p>查看学生信用，对违约严重的账号手动拉黑，或在核实后解除。</p>
      </div>
      <div class="actions"><n-button secondary :loading="loading" @click="local ? users.loadAll(true).then(load) : load()">刷新</n-button></div>
    </header>

    <div class="toolbar panel">
      <n-input v-model:value="keyword" clearable placeholder="搜索用户名或 ID" style="width: 260px" />
      <div class="chips">
        <button class="chip" :class="{ on: status === 'all' }" @click="status = 'all'">全部状态</button>
        <button class="chip" :class="{ on: status === 'ok' }" @click="status = 'ok'">正常</button>
        <button class="chip" :class="{ on: status === 'blocked' }" @click="status = 'blocked'">已拉黑</button>
      </div>
      <div class="chips">
        <button class="chip" :class="{ on: role === 'all' }" @click="role = 'all'">全部角色</button>
        <button class="chip" :class="{ on: role === 'STUDENT' }" @click="role = 'STUDENT'">学生</button>
        <button class="chip" :class="{ on: role === 'ADMIN' }" @click="role = 'ADMIN'">管理员</button>
      </div>
      <button class="chip" :class="{ on: lowFirst }" @click="lowFirst = !lowFirst">信用最低优先</button>
      <span class="sp" />
      <span class="muted num">{{ local ? '本地筛选 · ' : '' }}共 {{ total }} 位</span>
    </div>

    <StateBlock :loading="(loading || users.loadingAll) && !rows.length" :error="error" :min-height="260" @retry="load">
      <section class="panel">
        <table class="tbl">
          <thead><tr><th>ID</th><th>用户名</th><th>角色</th><th>信用分</th><th>连续违约</th><th>状态</th><th /></tr></thead>
          <tbody>
            <tr v-for="u in rows" :key="u.id">
              <td class="num muted">{{ u.id }}</td>
              <td><b>{{ u.username }}</b><span v-if="u.id === auth.account?.id" class="tag gray me">我</span></td>
              <td><span class="tag" :class="u.role === 'ADMIN' ? 'gold' : 'gray'">{{ u.role === 'ADMIN' ? '管理员' : '学生' }}</span></td>
              <td>
                <span class="meter"><i :style="{ width: u.credit + '%', background: CREDIT_COLOR[creditLevel(u.credit, u.blocked)] }" /><em :style="{ left: BLACKLIST_BELOW + '%' }" /></span>
                <b class="num" :style="{ color: CREDIT_COLOR[creditLevel(u.credit, u.blocked)] }">{{ u.credit }}</b>
              </td>
              <td class="num" :class="{ warn: u.consecutiveNoShows }">{{ u.consecutiveNoShows }}</td>
              <td><span v-if="u.blocked" class="tag red"><i />已拉黑</span><span v-else class="tag green"><i />正常</span></td>
              <td class="ops">
                <n-popconfirm
                  :positive-text="u.blocked ? '解除拉黑' : '确认拉黑'"
                  negative-text="取消"
                  :disabled="u.role === 'ADMIN'"
                  @positive-click="toggle(u)"
                >
                  <template #trigger>
                    <n-button size="small" :type="u.blocked ? 'default' : 'error'" :secondary="true" :disabled="u.role === 'ADMIN'" :loading="busyId === u.id">
                      {{ u.blocked ? '解除拉黑' : '拉黑' }}
                    </n-button>
                  </template>
                  {{ u.blocked ? `解除 ${u.username} 的拉黑？注意：不会恢复其信用分。` : `拉黑 ${u.username} 后将无法新建预约，已有预约不受影响。` }}
                </n-popconfirm>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="!rows.length" class="empty m"><b>没有符合条件的用户</b></div>
        <div class="pager"><n-pagination v-model:page="page" v-model:page-size="size" :item-count="total" :page-sizes="[20, 50, 100, 200]" show-size-picker /></div>
      </section>
    </StateBlock>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  gap: 14px;
  align-items: center;
  padding: 12px 16px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}
.chips {
  display: flex;
  gap: 6px;
}
.sp {
  flex: 1;
}
.tbl {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}
.tbl th {
  text-align: left;
  padding: 11px 22px;
  font-size: 12px;
  color: var(--muted);
  background: #1a1e24;
  border-bottom: 1px solid var(--line);
}
.tbl td {
  padding: 11px 22px;
  border-bottom: 1px solid var(--line);
}
.me {
  margin-left: 8px;
}
.meter {
  position: relative;
  display: inline-block;
  width: 90px;
  height: 6px;
  background: #262b33;
  border-radius: 4px;
  margin-right: 10px;
  vertical-align: middle;
}
.meter i {
  position: absolute;
  inset: 0 auto 0 0;
  border-radius: 4px;
}
.meter em {
  position: absolute;
  top: -3px;
  bottom: -3px;
  width: 1px;
  background: #e39aa2;
}
.warn {
  color: var(--repair);
  font-weight: 700;
}
.ops {
  text-align: right;
}
.empty.m {
  margin: 20px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  padding: 14px 22px;
}
</style>
