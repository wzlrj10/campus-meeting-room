<template>
  <div class="page-stack">
    <section class="hero-panel workspace-intro">
      <div>
        <span>今日概览</span>
        <h2>先看可用资源，再处理预约状态。</h2>
        <p>这里汇总今天的会议室使用情况、待处理申请和最近操作，方便快速了解当前安排。</p>
      </div>
      <el-button type="primary" :icon="Calendar" @click="$router.push('/rooms')">发起预约</el-button>
    </section>

    <AsyncDataState
      :loading="loading || (!succeeded && !error)"
      :error="error"
      :empty="succeeded && dashboardEmpty"
      empty-description="暂无工作台数据"
      @retry="loadDashboard"
    >
      <section class="metric-grid">
        <MetricTile label="会议室总数" :value="dashboard.roomCount" hint="含维护中资源" :icon="OfficeBuilding" />
        <MetricTile label="可预约房间" :value="dashboard.availableRoomCount" hint="实时状态筛选" :icon="CircleCheck" />
        <MetricTile label="待审批申请" :value="dashboard.pendingBookingCount" hint="管理员处理" :icon="Clock" />
        <MetricTile label="我的预约" :value="dashboard.myBookingCount" hint="查看个人申请记录" :icon="TrendCharts" />
      </section>

      <section class="two-column">
        <div class="surface-block">
          <div class="section-heading">
            <h3>今日安排</h3>
            <el-button text @click="viewAllBookings">查看全部</el-button>
          </div>
          <el-empty v-if="!dashboard.todayBookings.length" description="今天暂无预约安排" />
          <el-timeline v-else>
            <el-timeline-item
              v-for="booking in dashboard.todayBookings"
              :key="booking.id"
              :timestamp="`${formatTime(booking.startTime)} 至 ${formatTime(booking.endTime)}`"
            >
              <strong>{{ booking.topic }}</strong>
              <p>{{ booking.roomName }}，{{ booking.attendeeCount }} 人</p>
            </el-timeline-item>
          </el-timeline>
        </div>

        <div class="surface-block">
          <div class="section-heading">
            <h3>近期操作</h3>
            <el-tag effect="plain">最近动态</el-tag>
          </div>
          <el-empty v-if="!dashboard.recentLogs.length" description="暂无最近动态" />
          <div v-else class="activity-list">
            <div v-for="log in dashboard.recentLogs" :key="log.id" class="activity-item">
              <span>{{ log.moduleName }}</span>
              <strong>{{ log.actionName }}</strong>
              <small>{{ log.operatorName || '未登录用户' }} · {{ log.createTime }}</small>
            </div>
          </div>
        </div>
      </section>
    </AsyncDataState>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { Calendar, CircleCheck, Clock, OfficeBuilding, TrendCharts } from '@element-plus/icons-vue'
import AsyncDataState from '../components/AsyncDataState.vue'
import MetricTile from '../components/MetricTile.vue'
import { useRequestState } from '../composables/useRequestState'
import { dashboardApi } from '../services/api'
import { getCurrentUser } from '../services/auth'
import { getShanghaiDateString } from '../utils/date'
import { getOverviewBookingsRoute } from '../utils/overviewNavigation'
import { formatTime } from '../utils/status'

const router = useRouter()
const currentUser = getCurrentUser()
const dashboard = reactive({
  roomCount: 0,
  availableRoomCount: 0,
  pendingBookingCount: 0,
  approvedBookingCount: 0,
  myBookingCount: 0,
  todayBookings: [],
  recentLogs: []
})
const { loading, error, succeeded, execute } = useRequestState()
const dashboardEmpty = computed(() => (
  dashboard.roomCount === 0
  && dashboard.availableRoomCount === 0
  && dashboard.pendingBookingCount === 0
  && dashboard.approvedBookingCount === 0
  && dashboard.myBookingCount === 0
  && dashboard.todayBookings.length === 0
  && dashboard.recentLogs.length === 0
))

async function loadDashboard() {
  const result = await execute(() => dashboardApi.overview())
  if (!result.ok) return

  Object.assign(dashboard, {
    ...result.data,
    todayBookings: result.data?.todayBookings || [],
    recentLogs: result.data?.recentLogs || []
  })
}

function viewAllBookings() {
  router.push(getOverviewBookingsRoute(currentUser?.roleCode, getShanghaiDateString()))
}

onMounted(loadDashboard)
</script>
