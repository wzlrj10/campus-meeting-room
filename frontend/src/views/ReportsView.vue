<template>
  <div class="page-stack">
    <AsyncDataState
      :loading="reportLoading || (!reportSucceeded && !reportError)"
      :error="reportError"
      :empty="reportSucceeded && reportEmpty"
      empty-description="暂无可展示的统计数据"
      @retry="loadReport"
    >
      <section class="two-column report-workspace">
        <div class="surface-block chart-block">
          <div class="section-heading">
            <h3>会议室使用次数</h3>
            <el-tag effect="plain">使用情况</el-tag>
          </div>
          <div ref="usageChartRef" class="chart-box"></div>
        </div>

        <div class="surface-block chart-block">
          <div class="section-heading">
            <h3>预约状态分布</h3>
            <el-tag effect="plain">审批状态</el-tag>
          </div>
          <div ref="statusChartRef" class="chart-box"></div>
        </div>
      </section>
    </AsyncDataState>

    <section class="surface-block table-workspace">
      <div class="section-heading">
        <div>
          <h3>全部预约记录</h3>
          <p class="section-note">包含待审批、已通过、已驳回、已取消和已完成的申请。</p>
        </div>
        <el-tag effect="plain">预约记录</el-tag>
      </div>

      <div class="user-toolbar">
        <el-input v-model="bookingFilters.keyword" placeholder="搜索会议主题" clearable />
        <el-select v-model="bookingFilters.status" placeholder="状态" clearable>
          <el-option label="待审批" value="PENDING" />
          <el-option label="已通过" value="APPROVED" />
          <el-option label="已驳回" value="REJECTED" />
          <el-option label="已取消" value="CANCELLED" />
          <el-option label="已完成" value="COMPLETED" />
        </el-select>
        <el-date-picker v-model="bookingFilters.bookingDate" type="date" value-format="YYYY-MM-DD" placeholder="预约日期" clearable />
        <el-button type="primary" @click="bookingQuery.search">查询记录</el-button>
      </div>

      <AsyncDataState
        :loading="bookingLoading || (!bookingSucceeded && !bookingError)"
        :error="bookingError"
        :empty="bookingSucceeded && bookings.length === 0"
        empty-description="暂无符合条件的预约记录"
        @retry="bookingQuery.page()"
      >
        <el-table :data="bookings" stripe>
          <el-table-column prop="applicantName" label="申请人" width="110" />
          <el-table-column prop="applicantDepartment" label="部门/班级" min-width="150" />
          <el-table-column prop="topic" label="会议主题" min-width="180" />
          <el-table-column prop="roomName" label="会议室" min-width="140" />
          <el-table-column label="预约时间" min-width="190">
            <template #default="{ row }">{{ row.bookingDate }} {{ formatTime(row.startTime) }} 至 {{ formatTime(row.endTime) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag :type="getStatusType(row.status)">{{ getStatusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="approverName" label="审批人" width="110" />
          <el-table-column prop="approveRemark" label="备注" min-width="150" show-overflow-tooltip />
        </el-table>

        <div class="pagination-row">
          <el-pagination
            v-model:current-page="bookingFilters.current"
            v-model:page-size="bookingFilters.size"
            background
            layout="total, sizes, prev, pager, next"
            :total="bookingTotal"
            @current-change="bookingQuery.page"
            @size-change="bookingQuery.size"
          />
        </div>
      </AsyncDataState>
    </section>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { BarChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { init, use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import AsyncDataState from '../components/AsyncDataState.vue'
import { useRequestState } from '../composables/useRequestState'
import { bookingApi, dashboardApi } from '../services/api'
import { createPagedQuery } from '../utils/pagedQuery'
import { formatTime, getStatusLabel, getStatusType } from '../utils/status'

use([BarChart, PieChart, GridComponent, LegendComponent, TooltipComponent, CanvasRenderer])

const route = useRoute()
const initialBookingDate = typeof route.query.bookingDate === 'string' ? route.query.bookingDate : ''
const usageChartRef = ref()
const statusChartRef = ref()
const reportData = ref({ roomUsage: [], statusDistribution: [] })
const bookings = ref([])
const bookingTotal = ref(0)
const bookingFilters = reactive({
  keyword: '',
  status: '',
  bookingDate: initialBookingDate,
  current: 1,
  size: 10
})
const {
  loading: reportLoading,
  error: reportError,
  succeeded: reportSucceeded,
  execute: executeReport
} = useRequestState()
const {
  loading: bookingLoading,
  error: bookingError,
  succeeded: bookingSucceeded,
  execute: executeBookings
} = useRequestState()
const reportEmpty = computed(() => (
  reportData.value.roomUsage.length === 0
  && reportData.value.statusDistribution.every((item) => Number(item.value) === 0)
))
let usageChart
let statusChart
let mounted = false

function renderCharts(data) {
  disposeCharts()
  usageChart = init(usageChartRef.value)
  statusChart = init(statusChartRef.value)

  usageChart.setOption({
    grid: { left: 32, right: 16, top: 24, bottom: 42 },
    tooltip: {},
    xAxis: {
      type: 'category',
      data: data.roomUsage.map((item) => item.name),
      axisLabel: { interval: 0, rotate: 24 }
    },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      {
        type: 'bar',
        data: data.roomUsage.map((item) => item.value),
        itemStyle: { color: '#0d625d', borderRadius: [6, 6, 0, 0] },
        barWidth: 24
      }
    ]
  })

  statusChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [
      {
        type: 'pie',
        radius: ['46%', '70%'],
        data: data.statusDistribution.map((item) => ({
          name: item.name,
          value: item.value
        })),
        color: ['#0d625d', '#2b6fb8', '#d19a3c', '#b84949', '#617274']
      }
    ]
  })
}

function disposeCharts() {
  usageChart?.dispose()
  statusChart?.dispose()
  usageChart = undefined
  statusChart = undefined
}

function resizeCharts() {
  usageChart?.resize()
  statusChart?.resize()
}

async function loadReport() {
  disposeCharts()
  const result = await executeReport(() => dashboardApi.reports())
  if (!result.ok) return

  reportData.value = {
    roomUsage: result.data?.roomUsage || [],
    statusDistribution: result.data?.statusDistribution || []
  }
  await nextTick()
  if (mounted && !reportEmpty.value && usageChartRef.value && statusChartRef.value) {
    renderCharts(reportData.value)
  }
}

async function loadBookings(snapshot) {
  const result = await executeBookings(() => bookingApi.adminPage(snapshot))
  if (!result.ok) return

  const pageTotal = Number(result.data?.total) || 0
  const maxPage = Math.max(1, Math.ceil(pageTotal / snapshot.size))
  if (snapshot.current > maxPage) {
    bookingFilters.current = maxPage
    await loadBookings({ ...snapshot, current: maxPage })
    return
  }

  bookings.value = result.data?.records || []
  bookingTotal.value = pageTotal
}

const bookingQuery = createPagedQuery(bookingFilters, loadBookings)

onMounted(() => {
  mounted = true
  window.addEventListener('resize', resizeCharts)
  loadReport()
  bookingQuery.page()
})

onBeforeUnmount(() => {
  mounted = false
  window.removeEventListener('resize', resizeCharts)
  disposeCharts()
})
</script>
