<template>
  <div class="page-stack">
    <section class="toolbar-panel">
      <el-input v-model="filters.keyword" placeholder="搜索会议主题" clearable :prefix-icon="Search" />
      <el-select v-model="filters.status" placeholder="状态" clearable>
        <el-option label="待审批" value="PENDING" />
        <el-option label="已通过" value="APPROVED" />
        <el-option label="已驳回" value="REJECTED" />
        <el-option label="已取消" value="CANCELLED" />
        <el-option label="已完成" value="COMPLETED" />
      </el-select>
      <el-button type="primary" :icon="Search" @click="bookingQuery.search">查询预约</el-button>
    </section>

    <section class="surface-block table-workspace">
      <div class="section-heading">
        <h3>我的预约记录</h3>
        <el-button type="primary" @click="$router.push('/rooms')">新增预约</el-button>
      </div>

      <AsyncDataState
        :loading="loading || (!succeeded && !error)"
        :error="error"
        :empty="succeeded && bookings.length === 0"
        empty-description="暂无符合条件的预约记录"
        @retry="bookingQuery.page()"
      >
        <el-table :data="bookings" stripe>
          <el-table-column prop="topic" label="会议主题" min-width="180" />
          <el-table-column prop="roomName" label="会议室" min-width="150" />
          <el-table-column label="时间" min-width="190">
            <template #default="{ row }">{{ row.bookingDate }} {{ formatTime(row.startTime) }} 至 {{ formatTime(row.endTime) }}</template>
          </el-table-column>
          <el-table-column prop="attendeeCount" label="人数" width="80" />
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag :type="getStatusType(row.status)">{{ getStatusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="approveRemark" label="审批备注" min-width="160" show-overflow-tooltip />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button
              text
              type="danger"
              :loading="cancellingId === row.id"
              :disabled="cancellingId !== null || !['PENDING', 'APPROVED'].includes(row.status)"
                @click="cancelBooking(row)"
              >
                取消
              </el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pagination-row">
          <el-pagination
            v-model:current-page="filters.current"
            v-model:page-size="filters.size"
            background
            layout="total, sizes, prev, pager, next"
            :total="total"
            @current-change="bookingQuery.page"
            @size-change="bookingQuery.size"
          />
        </div>
      </AsyncDataState>
    </section>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AsyncDataState from '../components/AsyncDataState.vue'
import { useRequestState } from '../composables/useRequestState'
import { bookingApi } from '../services/api'
import { createPagedQuery } from '../utils/pagedQuery'
import { formatTime, getStatusLabel, getStatusType } from '../utils/status'

const bookings = ref([])
const total = ref(0)
const cancellingId = ref(null)
const filters = reactive({
  keyword: '',
  status: '',
  current: 1,
  size: 10
})
const { loading, error, succeeded, execute } = useRequestState()

async function loadBookings(snapshot = { ...filters }) {
  const result = await execute(() => bookingApi.mine(snapshot))
  if (!result.ok) return

  const page = result.data || {}
  const pageTotal = Number(page.total) || 0
  const pageSize = Number(snapshot.size) || filters.size
  const maxPage = Math.max(1, Math.ceil(pageTotal / pageSize))
  if (snapshot.current > maxPage) {
    filters.current = maxPage
    await loadBookings({ ...snapshot, current: maxPage })
    return
  }

  bookings.value = page.records || []
  total.value = pageTotal
}

const bookingQuery = createPagedQuery(filters, loadBookings)

async function cancelBooking(row) {
  if (cancellingId.value !== null) return
  cancellingId.value = row.id
  try {
    await ElMessageBox.confirm('确认取消该预约吗？', '取消预约', {
      confirmButtonText: '确认取消',
      cancelButtonText: '保留预约',
      type: 'warning'
    })
    await bookingApi.cancel(row.id)
    ElMessage.success('预约已取消')
    await bookingQuery.page()
  } catch (reason) {
    if (isMessageBoxDismissal(reason)) return
    ElMessage.error(reason?.message || '取消预约失败，请稍后重试')
  } finally {
    cancellingId.value = null
  }
}

function isMessageBoxDismissal(reason) {
  return ['cancel', 'close'].includes(reason?.action || reason)
}

onMounted(() => bookingQuery.page())
</script>
