import { createRouter, createWebHistory } from 'vue-router'
import { getSession } from '../services/auth'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue')
  },
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    redirect: '/overview',
    children: [
      {
        path: 'overview',
        name: 'overview',
        component: () => import('../views/OverviewView.vue'),
        meta: { title: '工作台' }
      },
      {
        path: 'rooms',
        name: 'rooms',
        component: () => import('../views/RoomsView.vue'),
        meta: { title: '会议室预约' }
      },
      {
        path: 'bookings',
        name: 'bookings',
        component: () => import('../views/BookingsView.vue'),
        meta: { title: '我的预约' }
      },
      {
        path: 'account',
        name: 'account',
        component: () => import('../views/AccountView.vue'),
        meta: { title: '账号设置' }
      },
      {
        path: 'approvals',
        name: 'approvals',
        component: () => import('../views/ApprovalsView.vue'),
        meta: { title: '预约审批', roles: ['TEACHER', 'SYS_ADMIN'] }
      },
      {
        path: 'reports',
        name: 'reports',
        component: () => import('../views/ReportsView.vue'),
        meta: { title: '统计与预约记录', roles: ['TEACHER', 'SYS_ADMIN'] }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const session = getSession()

  if (to.name !== 'login' && !session) {
    return { name: 'login' }
  }

  if (to.name === 'login' && session) {
    return { name: 'overview' }
  }

  const roles = to.meta?.roles
  if (roles && !roles.includes(session?.user?.roleCode)) {
    return { name: 'overview' }
  }

  return true
})

export default router
