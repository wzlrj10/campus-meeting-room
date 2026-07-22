<template>
  <div class="page-stack">
    <section class="two-column account-layout">
      <div class="surface-block">
        <div class="section-heading">
          <div>
            <h3>个人密码</h3>
            <p class="section-note">定期更换密码，避免使用学号、生日等容易被猜到的内容。</p>
          </div>
        </div>

        <el-form ref="ownFormRef" :model="ownForm" :rules="ownRules" label-position="top" class="compact-form">
          <el-form-item label="原密码" prop="oldPassword">
            <el-input v-model="ownForm.oldPassword" type="password" show-password placeholder="请输入当前密码" />
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input v-model="ownForm.newPassword" type="password" show-password placeholder="至少 6 位" />
          </el-form-item>
          <el-form-item label="确认新密码" prop="confirmPassword">
            <el-input v-model="ownForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
          </el-form-item>
          <el-button type="primary" :loading="changingOwn" @click="changeOwnPassword">保存新密码</el-button>
        </el-form>
      </div>

      <div class="surface-block account-card">
        <div class="account-profile">
          <strong>{{ currentUser?.realName }}</strong>
          <span>{{ roleText }} · {{ currentUser?.department || '未填写部门' }}</span>
        </div>
        <p>登录账号：{{ currentUser?.username }}</p>
        <p>联系方式：{{ currentUser?.phone || '未填写' }}</p>
        <p>邮箱：{{ currentUser?.email || '未填写' }}</p>
      </div>
    </section>

    <section v-if="canManageUsers" class="surface-block table-workspace">
      <div class="section-heading">
        <div>
          <h3>用户密码管理</h3>
          <p class="section-note">{{ manageHint }}</p>
        </div>
      </div>

      <div class="user-toolbar">
        <el-input v-model="filters.keyword" placeholder="搜索姓名、账号或班级" clearable :prefix-icon="Search" />
        <el-select v-model="filters.roleCode" placeholder="用户类型" clearable>
          <el-option v-for="role in manageableRoles" :key="role.value" :label="role.label" :value="role.value" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="userQuery.search">查找用户</el-button>
      </div>

      <AsyncDataState
        :loading="loadingUsers || (!usersSucceeded && !usersError)"
        :error="usersError"
        :empty="usersSucceeded && users.length === 0"
        empty-description="暂无符合条件的用户"
        @retry="userQuery.page()"
      >
        <el-table :data="users" stripe>
          <el-table-column prop="realName" label="姓名" width="120" />
          <el-table-column prop="username" label="账号" width="130" />
          <el-table-column prop="roleName" label="身份" width="120" />
          <el-table-column prop="department" label="院系/班级" min-width="170" />
          <el-table-column prop="phone" label="联系电话" min-width="140" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="210">
            <template #default="{ row }">
              <el-button text type="primary" :disabled="resettingUserId !== null" @click="openPasswordDialog(row)">修改密码</el-button>
              <el-button
                text
                type="warning"
                :loading="resettingUserId === row.id"
                :disabled="resettingUserId !== null"
                @click="resetPassword(row)"
              >
                重置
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
            @current-change="userQuery.page"
            @size-change="userQuery.size"
          />
        </div>
      </AsyncDataState>
    </section>

    <el-dialog v-model="passwordDialogVisible" class="responsive-dialog password-dialog" title="修改用户密码" width="420px">
      <el-form ref="managedFormRef" :model="managedForm" :rules="managedRules" label-position="top">
        <el-form-item label="用户">
          <el-input :value="selectedUser ? `${selectedUser.realName}（${selectedUser.username}）` : ''" disabled />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="managedForm.newPassword" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="updatingManaged" @click="updateManagedPassword">保存密码</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AsyncDataState from '../components/AsyncDataState.vue'
import { useRequestState } from '../composables/useRequestState'
import { userApi } from '../services/api'
import { canManage, getCurrentUser, getRoleLabel } from '../services/auth'
import { createPagedQuery } from '../utils/pagedQuery'

const currentUser = getCurrentUser()
const canManageUsers = computed(() => canManage(currentUser?.roleCode))
const roleText = computed(() => getRoleLabel(currentUser?.roleCode))
const manageHint = computed(() =>
  currentUser?.roleCode === 'SYS_ADMIN' ? '系统管理员可以维护学生和教师的密码。' : '教师可以维护学生的密码。'
)
const manageableRoles = computed(() => {
  if (currentUser?.roleCode === 'SYS_ADMIN') {
    return [
      { label: '学生', value: 'STUDENT' },
      { label: '教师', value: 'TEACHER' }
    ]
  }
  return [{ label: '学生', value: 'STUDENT' }]
})

const ownFormRef = ref()
const changingOwn = ref(false)
const ownForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})
const ownRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [{ required: true, min: 6, max: 32, message: '新密码长度应为 6 到 32 位', trigger: 'blur' }],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== ownForm.newPassword) {
          callback(new Error('两次输入的新密码不一致'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

const users = ref([])
const total = ref(0)
const filters = reactive({
  keyword: '',
  roleCode: '',
  current: 1,
  size: 10
})
const {
  loading: loadingUsers,
  error: usersError,
  succeeded: usersSucceeded,
  execute: executeUsersQuery
} = useRequestState()

const passwordDialogVisible = ref(false)
const selectedUser = ref(null)
const managedFormRef = ref()
const updatingManaged = ref(false)
const resettingUserId = ref(null)
const managedForm = reactive({
  newPassword: ''
})
const managedRules = {
  newPassword: [{ required: true, min: 6, max: 32, message: '新密码长度应为 6 到 32 位', trigger: 'blur' }]
}

async function changeOwnPassword() {
  if (changingOwn.value) return

  changingOwn.value = true
  try {
    try {
      await ownFormRef.value.validate()
    } catch {
      return
    }

    await userApi.changePassword({
      oldPassword: ownForm.oldPassword,
      newPassword: ownForm.newPassword
    })
    ElMessage.success('密码已更新，请记住新密码')
    Object.assign(ownForm, { oldPassword: '', newPassword: '', confirmPassword: '' })
    ownFormRef.value.clearValidate()
  } catch (error) {
    ElMessage.error(error?.message || '修改密码失败，请稍后重试')
  } finally {
    changingOwn.value = false
  }
}

async function loadUsers(snapshot = { ...filters }) {
  if (!canManageUsers.value) return

  const result = await executeUsersQuery(() => userApi.page(snapshot))
  if (!result.ok) return

  const page = result.data || {}
  const pageTotal = Number(page.total) || 0
  const pageSize = Number(snapshot.size) || filters.size
  const maxPage = Math.max(1, Math.ceil(pageTotal / pageSize))
  if (snapshot.current > maxPage) {
    filters.current = maxPage
    await loadUsers({ ...snapshot, current: maxPage })
    return
  }

  users.value = page.records || []
  total.value = pageTotal
}

const userQuery = createPagedQuery(filters, loadUsers)

function openPasswordDialog(row) {
  selectedUser.value = row
  managedForm.newPassword = ''
  passwordDialogVisible.value = true
  void nextTick(() => managedFormRef.value?.clearValidate())
}

async function updateManagedPassword() {
  if (updatingManaged.value) return

  updatingManaged.value = true
  try {
    try {
      await managedFormRef.value.validate()
    } catch {
      return
    }

    await userApi.updatePassword(selectedUser.value.id, { newPassword: managedForm.newPassword })
    ElMessage.success('用户密码已修改')
    passwordDialogVisible.value = false
  } catch (error) {
    ElMessage.error(error?.message || '修改用户密码失败，请稍后重试')
  } finally {
    updatingManaged.value = false
  }
}

async function resetPassword(row) {
  if (resettingUserId.value !== null) return
  resettingUserId.value = row.id
  try {
    await ElMessageBox.confirm(`确认将 ${row.realName} 的密码重置为 123456 吗？`, '重置密码', {
      confirmButtonText: '确认重置',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await userApi.resetPassword(row.id)
    ElMessage.success('密码已重置为 123456')
  } catch (reason) {
    if (isMessageBoxDismissal(reason)) return
    ElMessage.error(reason?.message || '重置密码失败，请稍后重试')
  } finally {
    resettingUserId.value = null
  }
}

function isMessageBoxDismissal(reason) {
  return ['cancel', 'close'].includes(reason?.action || reason)
}

onMounted(() => {
  if (canManageUsers.value) userQuery.page()
})
</script>
