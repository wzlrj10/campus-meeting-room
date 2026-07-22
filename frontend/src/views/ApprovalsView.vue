<template>
  <div class="page-stack">
    <section class="toolbar-panel">
      <el-input v-model="filters.keyword" placeholder="搜索会议主题" clearable :prefix-icon="Search" />
      <el-select v-model="filters.status" placeholder="审批状态" clearable>
        <el-option label="待审批" value="PENDING" />
        <el-option label="已通过" value="APPROVED" />
        <el-option label="已驳回" value="REJECTED" />
        <el-option label="已取消" value="CANCELLED" />
        <el-option label="已完成" value="COMPLETED" />
      </el-select>
      <el-button type="primary" :icon="Search" @click="bookingQuery.search">查询申请</el-button>
    </section>

    <section class="surface-block table-workspace">
      <div class="section-heading">
        <h3>预约审批队列</h3>
        <el-button
          v-if="pendingError"
          text
          type="danger"
          :loading="pendingLoading"
          @click="loadPendingCount"
        >
          待处理数量加载失败，重试
        </el-button>
        <el-tag v-else type="warning" effect="plain">
          {{ pendingLoading || (!pendingSucceeded && !pendingError) ? '正在统计待处理申请' : `${pendingCount} 条待处理` }}
        </el-tag>
      </div>

      <AsyncDataState
        :loading="listLoading || (!listSucceeded && !listError)"
        :error="listError"
        :empty="listSucceeded && bookings.length === 0"
        empty-description="暂无符合条件的预约申请"
        @retry="retryBookings"
      >
        <el-table :data="bookings" stripe>
          <el-table-column prop="applicantName" label="申请人" width="110" />
          <el-table-column prop="applicantDepartment" label="部门/班级" min-width="150" />
          <el-table-column prop="topic" label="会议主题" min-width="180" />
          <el-table-column prop="roomName" label="会议室" min-width="140" />
          <el-table-column label="预约时间" min-width="190">
            <template #default="{ row }">
              {{ row.bookingDate }} {{ formatTime(row.startTime) }} 至 {{ formatTime(row.endTime) }}
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag :type="getStatusType(row.status)">{{ getStatusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="110" fixed="right">
            <template #default="{ row }">
              <el-button text type="primary" @click="openDetail(row)">查看详情</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pagination-row">
          <el-pagination
            v-model:current-page="filters.current"
            v-model:page-size="filters.size"
            background
            layout="total, sizes, prev, pager, next"
            :page-sizes="[10, 20, 50]"
            :total="total"
            @current-change="bookingQuery.page"
            @size-change="bookingQuery.size"
          />
        </div>
      </AsyncDataState>
    </section>

    <el-drawer
      v-model="drawerVisible"
      class="responsive-drawer approval-drawer"
      title="预约审批详情"
      size="560px"
      destroy-on-close
      @closed="clearDetail"
    >
      <template v-if="bookingDetail">
        <el-alert
          v-if="detailError"
          title="最新详情加载失败"
          :description="detailError.message"
          type="error"
          show-icon
          :closable="false"
        >
          <template #default>
            <el-button text type="primary" @click="refreshDetail(bookingDetail.id)">重新加载详情</el-button>
          </template>
        </el-alert>

        <el-descriptions v-loading="detailLoading" :column="1" border>
          <el-descriptions-item label="预约 ID">{{ displayValue(bookingDetail.id) }}</el-descriptions-item>
          <el-descriptions-item label="预约编号">{{ displayValue(bookingDetail.bookingNo) }}</el-descriptions-item>
          <el-descriptions-item label="会议主题">{{ displayValue(bookingDetail.topic) }}</el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <el-tag :type="getStatusType(bookingDetail.status)">
              {{ getStatusLabel(bookingDetail.status) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="会议室 ID">{{ displayValue(bookingDetail.roomId) }}</el-descriptions-item>
          <el-descriptions-item label="会议室">{{ displayValue(bookingDetail.roomName) }}</el-descriptions-item>
          <el-descriptions-item label="楼栋">{{ displayValue(bookingDetail.building) }}</el-descriptions-item>
          <el-descriptions-item label="申请人 ID">{{ displayValue(bookingDetail.applicantId) }}</el-descriptions-item>
          <el-descriptions-item label="申请人">{{ displayValue(bookingDetail.applicantName) }}</el-descriptions-item>
          <el-descriptions-item label="部门/班级">
            {{ displayValue(bookingDetail.applicantDepartment) }}
          </el-descriptions-item>
          <el-descriptions-item label="预约日期">{{ displayValue(bookingDetail.bookingDate) }}</el-descriptions-item>
          <el-descriptions-item label="开始时间">{{ displayValue(formatTime(bookingDetail.startTime)) }}</el-descriptions-item>
          <el-descriptions-item label="结束时间">{{ displayValue(formatTime(bookingDetail.endTime)) }}</el-descriptions-item>
          <el-descriptions-item label="参会人数">{{ displayValue(bookingDetail.attendeeCount) }}</el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ displayValue(bookingDetail.contactPhone) }}</el-descriptions-item>
          <el-descriptions-item label="使用目的">{{ displayValue(bookingDetail.purpose) }}</el-descriptions-item>
          <el-descriptions-item label="附件">
            <el-link
              v-if="bookingDetail.attachmentUrl"
              :href="bookingDetail.attachmentUrl"
              target="_blank"
              type="primary"
            >
              查看附件
            </el-link>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="审批人 ID">{{ displayValue(bookingDetail.approverId) }}</el-descriptions-item>
          <el-descriptions-item label="审批人">{{ displayValue(bookingDetail.approverName) }}</el-descriptions-item>
          <el-descriptions-item label="审批时间">{{ formatDateTime(bookingDetail.approveTime) }}</el-descriptions-item>
          <el-descriptions-item label="审批备注">{{ displayValue(bookingDetail.approveRemark) }}</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ formatDateTime(bookingDetail.createTime) }}</el-descriptions-item>
        </el-descriptions>
      </template>

      <template #footer>
        <el-button :disabled="actionLoading || decisionPromptOpen" @click="drawerVisible = false">关闭</el-button>
        <template v-if="bookingDetail?.status === 'PENDING'">
          <el-button
            type="danger"
            plain
            :disabled="decisionPromptOpen || detailLoading || Boolean(detailError)"
            :loading="actionLoading"
            @click="reject"
          >
            驳回
          </el-button>
          <el-button
            type="primary"
            :disabled="decisionPromptOpen || detailLoading || Boolean(detailError)"
            :loading="actionLoading"
            @click="approve"
          >
            通过
          </el-button>
        </template>
      </template>
    </el-drawer>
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
const pendingCount = ref(0)
const drawerVisible = ref(false)
const bookingDetail = ref(null)
const detailLoading = ref(false)
const detailError = ref(null)
const actionLoading = ref(false)
const decisionPromptOpen = ref(false)
const {
  loading: listLoading,
  error: listError,
  succeeded: listSucceeded,
  execute: executeListRequest
} = useRequestState()
const {
  loading: pendingLoading,
  error: pendingError,
  succeeded: pendingSucceeded,
  execute: executePendingRequest
} = useRequestState()
const filters = reactive({
  keyword: '',
  status: 'PENDING',
  current: 1,
  size: 10
})

let listGeneration = 0
let pendingGeneration = 0
let detailGeneration = 0
let lastListParams = { ...filters }

function normalizeListParams(params) {
  return {
    ...params,
    keyword: params.keyword?.trim() || ''
  }
}

async function loadBookings(params = { ...filters }) {
  const snapshot = normalizeListParams({ ...params })
  const generation = ++listGeneration
  lastListParams = snapshot
  const result = await executeListRequest(() => bookingApi.adminPage(snapshot))
  if (!result.ok || generation !== listGeneration) return

  const page = result.data || {}
  const pageTotal = Number(page.total) || 0
  const maxPage = Math.max(1, Math.ceil(pageTotal / snapshot.size))
  if (snapshot.current > maxPage) {
    filters.current = maxPage
    await loadBookings({ ...snapshot, current: maxPage })
    return
  }

  bookings.value = page.records || []
  total.value = pageTotal
}

async function loadPendingCount() {
  const generation = ++pendingGeneration
  const result = await executePendingRequest(() => bookingApi.adminPage({
    status: 'PENDING',
    current: 1,
    size: 1
  }))
  if (result.ok && generation === pendingGeneration) {
    pendingCount.value = Number(result.data?.total) || 0
  }
}

const bookingQuery = createPagedQuery(filters, loadBookings)

function retryBookings() {
  return loadBookings({ ...lastListParams })
}

function openDetail(row) {
  detailGeneration += 1
  bookingDetail.value = { ...row }
  detailLoading.value = false
  detailError.value = null
  drawerVisible.value = true
  void refreshDetail(row.id)
}

function clearDetail() {
  detailGeneration += 1
  bookingDetail.value = null
  detailLoading.value = false
  detailError.value = null
}

async function refreshDetail(id) {
  const generation = ++detailGeneration
  detailLoading.value = true
  detailError.value = null
  try {
    const detail = await bookingApi.adminDetail(id)
    if (generation !== detailGeneration || bookingDetail.value?.id !== id) return false
    bookingDetail.value = detail
    return true
  } catch (error) {
    if (generation !== detailGeneration || bookingDetail.value?.id !== id) return false
    detailError.value = error
    return false
  } finally {
    if (generation === detailGeneration) {
      detailLoading.value = false
    }
  }
}

function isMessageBoxDismiss(error) {
  const action = typeof error === 'string' ? error : error?.action
  return action === 'cancel' || action === 'close'
}

function isStaleTransition(error) {
  return Number(error?.code) === 409 || Number(error?.status) === 409
}

async function refreshAfterDecision() {
  await Promise.all([bookingQuery.page(), loadPendingCount()])
}

async function handleDecisionError(error, id) {
  if (!isStaleTransition(error)) {
    ElMessage.error(error?.message || '审批操作失败，请稍后重试')
    return
  }

  const [detailResult] = await Promise.all([
    refreshDetail(id),
    bookingQuery.page(),
    loadPendingCount()
  ])
  ElMessage.warning(
    detailResult
      ? '该预约已被其他人处理，已刷新为最新状态'
      : '该预约已被其他人处理；详情刷新失败，请重试或以列表为准'
  )
}

async function submitDecision(status, remark) {
  const detail = bookingDetail.value
  if (!detail || actionLoading.value) return

  actionLoading.value = true
  try {
    bookingDetail.value = await bookingApi.updateStatus(detail.id, { status, remark })
    await refreshAfterDecision()
    ElMessage.success(status === 'APPROVED' ? '已通过预约申请' : '已驳回预约申请')
  } catch (error) {
    await handleDecisionError(error, detail.id)
  } finally {
    actionLoading.value = false
  }
}

async function approve() {
  if (!bookingDetail.value || actionLoading.value || decisionPromptOpen.value) return
  decisionPromptOpen.value = true
  let confirmed = false
  try {
    await ElMessageBox.confirm(
      `确认通过“${bookingDetail.value.topic}”的预约申请吗？`,
      '通过预约',
      {
        confirmButtonText: '确认通过',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
    confirmed = true
  } catch (error) {
    if (!isMessageBoxDismiss(error)) {
      ElMessage.error(error?.message || '无法打开审批确认')
    }
  } finally {
    decisionPromptOpen.value = false
  }

  if (!confirmed) return
  await submitDecision('APPROVED', '审批通过')
}

async function reject() {
  if (!bookingDetail.value || actionLoading.value || decisionPromptOpen.value) return
  decisionPromptOpen.value = true
  let result
  try {
    result = await ElMessageBox.prompt('请输入驳回原因', '驳回预约', {
      confirmButtonText: '确认驳回',
      cancelButtonText: '取消',
      inputPlaceholder: '例如：该时段楼宇闭馆',
      inputValidator(value) {
        return Boolean(value?.trim()) || '驳回原因不能为空'
      }
    })
  } catch (error) {
    if (!isMessageBoxDismiss(error)) {
      ElMessage.error(error?.message || '无法填写驳回原因')
    }
    return
  } finally {
    decisionPromptOpen.value = false
  }

  await submitDecision('REJECTED', result.value.trim())
}

function displayValue(value) {
  return value === null || value === undefined || value === '' ? '-' : value
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ') : '-'
}

onMounted(() => {
  bookingQuery.page()
  loadPendingCount()
})
</script>
