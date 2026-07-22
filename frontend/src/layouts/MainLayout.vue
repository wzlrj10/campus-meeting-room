<template>
  <el-container class="app-shell">
    <el-aside class="sidebar desktop-navigation" width="248px">
      <AppNavigation :manager="hasManagerAccess" @navigate="handleNavigate" />
    </el-aside>

    <el-container>
      <el-header class="topbar">
        <div class="topbar-leading">
          <el-tooltip content="打开导航" placement="bottom">
            <el-button
              class="mobile-nav-trigger"
              :icon="Menu"
              circle
              aria-label="打开导航"
              @click="mobileNavigationOpen = true"
            />
          </el-tooltip>

          <div class="topbar-heading">
            <p class="page-kicker">校园运营工作区</p>
            <h1>{{ pageTitle }}</h1>
          </div>
        </div>

        <div class="user-panel">
          <el-tag :type="roleTagType" effect="light">{{ roleLabel }}</el-tag>
          <div class="user-copy">
            <strong>{{ session?.realName }}</strong>
            <span>{{ session?.department }}</span>
          </div>
          <el-button :icon="SwitchButton" @click="handleLogout">退出登录</el-button>
        </div>
      </el-header>

      <el-main class="content">
        <router-view />
      </el-main>
    </el-container>

    <el-drawer
      v-model="mobileNavigationOpen"
      class="mobile-navigation-drawer"
      direction="ltr"
      size="248px"
      title="主导航"
    >
      <AppNavigation :manager="hasManagerAccess" @navigate="handleNavigate" />
    </el-drawer>
  </el-container>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Menu, SwitchButton } from '@element-plus/icons-vue'
import { ElMessageBox } from 'element-plus'
import AppNavigation from '../components/AppNavigation.vue'
import { canManage, clearSession, getCurrentUser, getRoleLabel } from '../services/auth'

const route = useRoute()
const router = useRouter()
const session = getCurrentUser()
const mobileNavigationOpen = ref(false)
let desktopMediaQuery

const pageTitle = computed(() => route.meta.title || '工作台')
const hasManagerAccess = computed(() => canManage(session?.roleCode))
const roleLabel = computed(() => getRoleLabel(session?.roleCode))
const roleTagType = computed(() => (session?.roleCode === 'STUDENT' ? 'info' : 'primary'))

function handleNavigate(path) {
  mobileNavigationOpen.value = false
  if (route.path !== path) {
    router.push(path)
  }
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确认退出当前账号吗？', '退出登录', {
      confirmButtonText: '退出登录',
      cancelButtonText: '继续使用',
      type: 'warning'
    })
  } catch (action) {
    if (action !== 'cancel' && action !== 'close') {
      console.error('退出确认弹窗失败', action)
    }
    return
  }

  clearSession()
  router.replace('/login')
}

function closeMobileNavigationOnDesktop(event) {
  if (event.matches) {
    mobileNavigationOpen.value = false
  }
}

onMounted(() => {
  desktopMediaQuery = window.matchMedia('(min-width: 821px)')
  desktopMediaQuery.addEventListener('change', closeMobileNavigationOnDesktop)
})

onBeforeUnmount(() => {
  desktopMediaQuery?.removeEventListener('change', closeMobileNavigationOnDesktop)
})
</script>
