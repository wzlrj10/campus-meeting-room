<template>
  <nav class="app-navigation" aria-label="主导航">
    <div class="brand">
      <div class="brand-mark" aria-hidden="true">
        <el-icon><OfficeBuilding /></el-icon>
      </div>
      <div>
        <strong>会议室预约</strong>
        <span>Campus Operations</span>
      </div>
    </div>

    <el-menu :default-active="route.path" class="side-menu" @select="handleSelect">
      <el-menu-item v-for="item in visibleMenuItems" :key="item.path" :index="item.path">
        <el-icon><component :is="item.icon" /></el-icon>
        <span>{{ item.label }}</span>
      </el-menu-item>
    </el-menu>

    <div class="sidebar-note">
      <span>使用提示</span>
      <strong>先查看可用会议室，再提交预约申请。审批结果会显示在我的预约中。</strong>
    </div>
  </nav>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { Checked, DataBoard, OfficeBuilding, Setting, Tickets, TrendCharts } from '@element-plus/icons-vue'

const props = defineProps({
  manager: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['navigate'])
const route = useRoute()

const menuItems = [
  { path: '/overview', label: '工作台', icon: DataBoard },
  { path: '/rooms', label: '会议室预约', icon: OfficeBuilding },
  { path: '/bookings', label: '我的预约', icon: Tickets },
  { path: '/account', label: '账号设置', icon: Setting },
  { path: '/approvals', label: '预约审批', icon: Checked, managerOnly: true },
  { path: '/reports', label: '统计与记录', icon: TrendCharts, managerOnly: true }
]

const visibleMenuItems = computed(() => menuItems.filter((item) => props.manager || !item.managerOnly))

function handleSelect(path) {
  emit('navigate', path)
}
</script>
