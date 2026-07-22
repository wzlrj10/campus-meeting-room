<template>
  <div class="page-stack">
    <section class="toolbar-panel">
      <el-input v-model="filters.keyword" placeholder="搜索会议室或楼宇" clearable :prefix-icon="Search" />
      <el-select v-model="filters.building" placeholder="楼宇" clearable>
        <el-option v-for="building in buildings" :key="building" :label="building" :value="building" />
      </el-select>
      <el-select v-model="filters.status" placeholder="状态" clearable>
        <el-option label="可预约" value="AVAILABLE" />
        <el-option label="维护中" value="MAINTENANCE" />
        <el-option label="停用" value="DISABLED" />
      </el-select>
      <el-input-number v-model="filters.minCapacity" :min="0" :step="5" controls-position="right" placeholder="最少人数" />
      <el-date-picker
        v-model="availabilityDate"
        type="date"
        value-format="YYYY-MM-DD"
        placeholder="查看空闲日期"
        :clearable="false"
        :disabled-date="disablePastDate"
      />
      <el-button type="primary" :icon="Search" @click="roomQuery.search">查找会议室</el-button>
    </section>

    <el-alert v-if="buildingRequest.error.value" type="warning" :closable="false" show-icon>
      <template #title>
        楼宇筛选加载失败
        <el-button text type="primary" @click="loadBuildings">重新加载</el-button>
      </template>
    </el-alert>

    <AsyncDataState
      :loading="roomRequest.loading.value || (!roomRequest.succeeded.value && !roomRequest.error.value)"
      :error="roomRequest.error.value"
      :empty="roomRequest.succeeded.value && rooms.length === 0"
      empty-description="没有找到符合条件的会议室"
      @retry="retryRooms"
    >
      <section class="room-grid">
        <article v-for="room in rooms" :key="room.id" class="room-card">
        <div class="room-card-top">
          <div>
            <h3>{{ room.roomName }}</h3>
            <p>{{ room.building }} {{ room.floorNo }} 层 · {{ room.capacity }} 人</p>
          </div>
          <el-tag :type="getStatusType(room.status)">{{ getStatusLabel(room.status) }}</el-tag>
        </div>

        <p class="room-desc">{{ room.description || room.location || '暂无说明' }}</p>

        <div class="equipment-list">
          <el-tag v-for="item in room.equipmentNames" :key="item" effect="plain">{{ item }}</el-tag>
          <el-tag v-if="!room.equipmentNames?.length" effect="plain">暂无设备</el-tag>
        </div>

        <div class="availability-block">
          <div class="availability-head">
            <span>{{ availabilityState(room.id)?.date || availabilityDate }} 空闲时段</span>
            <small v-if="availabilityData(room.id)?.occupiedSlots?.length">
              已占用 {{ availabilityData(room.id).occupiedSlots.length }} 段
            </small>
          </div>
          <div class="slot-list">
            <el-tag
              v-for="slot in visibleFreeSlots(room.id)"
              :key="`${slot.startTime}-${slot.endTime}`"
              effect="plain"
              type="success"
            >
              {{ formatSlot(slot) }}
            </el-tag>
            <el-tag v-if="availabilityState(room.id)?.loading" effect="plain">正在查询</el-tag>
            <template v-else-if="availabilityState(room.id)?.error">
              <span class="availability-error">空闲时段加载失败</span>
              <el-button text type="primary" @click="retryAvailability(room)">重试</el-button>
            </template>
            <el-tag v-else-if="!availabilityData(room.id)?.freeSlots?.length" effect="plain" type="info">暂无空闲</el-tag>
            <el-tag v-if="extraSlotCount(room.id) > 0" effect="plain">另有 {{ extraSlotCount(room.id) }} 段</el-tag>
          </div>
        </div>

        <div class="room-actions">
          <span>负责人：{{ room.managerName || '未指定' }}</span>
          <el-button type="primary" :disabled="room.status !== 'AVAILABLE'" @click="openBooking(room)">
            预约此会议室
          </el-button>
        </div>
        </article>
      </section>
    </AsyncDataState>

    <div v-if="roomRequest.succeeded.value && total > 0" class="pagination-row">
      <el-pagination
        v-model:current-page="filters.current"
        v-model:page-size="filters.size"
        background
        layout="total, sizes, prev, pager, next"
        :page-sizes="[6, 9, 12]"
        :total="total"
        @current-change="roomQuery.page"
        @size-change="roomQuery.size"
      />
    </div>

    <el-drawer v-model="drawerVisible" class="responsive-drawer booking-drawer" title="提交会议室预约" size="460px">
      <el-form ref="bookingFormRef" :model="bookingForm" :rules="rules" label-position="top">
        <el-form-item label="会议室">
          <el-input :value="selectedRoom?.roomName" disabled />
        </el-form-item>
        <el-form-item label="会议主题" prop="topic">
          <el-input v-model="bookingForm.topic" placeholder="例如：项目小组讨论" />
        </el-form-item>
        <el-form-item label="预约日期" prop="bookingDate">
          <el-date-picker
            v-model="bookingForm.bookingDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择日期"
            :disabled-date="disablePastDate"
          />
        </el-form-item>
        <div v-if="bookingForm.bookingDate" class="availability-block drawer-availability">
          <div class="availability-head">
            <span>{{ bookingForm.bookingDate }} 可用时段</span>
          </div>
          <div class="slot-list">
            <el-tag v-if="drawerAvailabilityState?.loading" effect="plain">正在查询</el-tag>
            <template v-else-if="drawerAvailabilityState?.error">
              <span class="availability-error">可用时段加载失败</span>
              <el-button text type="primary" @click="retryDrawerAvailability">重试</el-button>
            </template>
            <template v-else>
              <el-tag
                v-for="slot in drawerAvailabilityState?.data?.freeSlots || []"
                :key="`${slot.startTime}-${slot.endTime}`"
                effect="plain"
                type="success"
              >
                {{ formatSlot(slot) }}
              </el-tag>
              <el-tag v-if="drawerAvailabilityState?.data && !drawerAvailabilityState.data.freeSlots?.length" effect="plain" type="info">
                暂无空闲
              </el-tag>
            </template>
          </div>
        </div>
        <div class="form-row">
          <el-form-item label="开始时间" prop="startTime">
            <el-time-select v-model="bookingForm.startTime" start="08:00" end="20:00" step="00:30" placeholder="开始" />
          </el-form-item>
          <el-form-item label="结束时间" prop="endTime">
            <el-time-select v-model="bookingForm.endTime" start="08:30" end="21:00" step="00:30" placeholder="结束" />
          </el-form-item>
        </div>
        <el-form-item label="参会人数" prop="attendeeCount">
          <el-input-number v-model="bookingForm.attendeeCount" :min="1" :max="selectedRoom?.capacity || 1" />
        </el-form-item>
        <el-form-item label="联系电话" prop="contactPhone">
          <el-input v-model="bookingForm.contactPhone" placeholder="请输入联系电话" />
        </el-form-item>
        <el-form-item label="用途说明" prop="purpose">
          <el-input v-model="bookingForm.purpose" type="textarea" :rows="4" placeholder="说明会议用途，便于管理员审批" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitBooking">提交预约</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import AsyncDataState from '../components/AsyncDataState.vue'
import { useRequestState } from '../composables/useRequestState'
import { bookingApi, roomApi } from '../services/api'
import { getCurrentUser } from '../services/auth'
import { createAvailabilityLoader } from '../utils/availability'
import { getShanghaiDateString, isBeforeShanghaiToday } from '../utils/date'
import { createPagedQuery } from '../utils/pagedQuery'
import { getStatusLabel, getStatusType } from '../utils/status'

const rooms = ref([])
const total = ref(0)
const buildings = ref([])
const drawerVisible = ref(false)
const selectedRoom = ref(null)
const submitting = ref(false)
const bookingFormRef = ref()
const availabilityDate = ref(todayString())
const roomRequest = useRequestState()
const buildingRequest = useRequestState()
const cardAvailability = createAvailabilityLoader((roomId, date) => roomApi.availability(roomId, date))
const drawerAvailability = createAvailabilityLoader((roomId, date) => roomApi.availability(roomId, date))

const filters = reactive({
  keyword: '',
  building: '',
  status: '',
  minCapacity: 0,
  current: 1,
  size: 6
})

const bookingForm = reactive({
  topic: '',
  bookingDate: '',
  startTime: '',
  endTime: '',
  attendeeCount: 1,
  contactPhone: '',
  purpose: ''
})

const validateEndTime = (_rule, value, callback) => {
  if (!value) {
    callback(new Error('请选择结束时间'))
    return
  }
  if (bookingForm.startTime && value <= bookingForm.startTime) {
    callback(new Error('结束时间必须晚于开始时间'))
    return
  }
  callback()
}

const rules = {
  topic: [{ required: true, message: '请输入会议主题', trigger: 'blur' }],
  bookingDate: [{ required: true, message: '请选择预约日期', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [{ validator: validateEndTime, trigger: 'change' }],
  attendeeCount: [{ required: true, message: '请输入参会人数', trigger: 'change' }],
  contactPhone: [{ required: true, message: '请输入联系电话', trigger: 'blur' }],
  purpose: [{ required: true, message: '请输入用途说明', trigger: 'blur' }]
}

async function loadRooms(params = { ...filters }) {
  const response = await roomRequest.execute(() => roomApi.page({ ...params }))
  if (response.ok) {
    const result = response.data
    const pageTotal = Number(result.total) || 0
    const maxPage = Math.max(1, Math.ceil(pageTotal / params.size))
    if (params.current > maxPage) {
      filters.current = maxPage
      await loadRooms({ ...params, current: maxPage })
      return
    }
    rooms.value = result.records || []
    total.value = pageTotal
    void loadAvailability()
  }
}

const roomQuery = createPagedQuery(filters, loadRooms)

function retryRooms() {
  return loadRooms({ ...filters })
}

function loadAvailability() {
  return cardAvailability.load(rooms.value, availabilityDate.value)
}

function retryAvailability(room) {
  return cardAvailability.retry(room, availabilityDate.value)
}

async function loadBuildings() {
  const response = await buildingRequest.execute(() => roomApi.buildings())
  if (response.ok) {
    buildings.value = response.data || []
  }
}

function openBooking(room) {
  const user = getCurrentUser()
  selectedRoom.value = room
  Object.assign(bookingForm, {
    topic: '',
    bookingDate: availabilityDate.value,
    startTime: '',
    endTime: '',
    attendeeCount: Math.min(6, room.capacity),
    contactPhone: user?.phone || '',
    purpose: ''
  })
  drawerVisible.value = true
  void nextTick(() => bookingFormRef.value?.clearValidate())
}

async function submitBooking() {
  if (submitting.value) return
  submitting.value = true
  try {
    const valid = await bookingFormRef.value.validate().catch(() => false)
    if (!valid) return
    await bookingApi.create({ ...bookingForm, roomId: selectedRoom.value.id })
    ElMessage.success('预约申请已提交，等待管理员审批')
    drawerVisible.value = false
    void loadAvailability()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

function disablePastDate(date) {
  return isBeforeShanghaiToday(date)
}

function todayString() {
  return getShanghaiDateString()
}

function formatSlot(slot) {
  return `${String(slot.startTime).slice(0, 5)}-${String(slot.endTime).slice(0, 5)}`
}

function visibleFreeSlots(roomId) {
  return availabilityData(roomId)?.freeSlots?.slice(0, 3) || []
}

function extraSlotCount(roomId) {
  const count = availabilityData(roomId)?.freeSlots?.length || 0
  return Math.max(count - 3, 0)
}

function availabilityState(roomId) {
  return cardAvailability.states[roomId]
}

function availabilityData(roomId) {
  return availabilityState(roomId)?.data
}

const drawerAvailabilityState = computed(() => {
  if (!selectedRoom.value) return null
  return drawerAvailability.states[selectedRoom.value.id]
})

function retryDrawerAvailability() {
  if (!selectedRoom.value || !bookingForm.bookingDate) return Promise.resolve()
  return drawerAvailability.retry(selectedRoom.value, bookingForm.bookingDate)
}

watch(availabilityDate, () => {
  void loadAvailability()
})
watch(
  () => [drawerVisible.value, selectedRoom.value?.id, bookingForm.bookingDate],
  ([visible, _roomId, date]) => {
    if (visible && selectedRoom.value && date) {
      void drawerAvailability.load([selectedRoom.value], date)
    }
  }
)
onMounted(() => {
  void loadBuildings()
  void loadRooms()
})
</script>
