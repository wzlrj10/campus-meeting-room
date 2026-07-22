<template>
  <main class="login-page">
    <section class="login-visual">
      <div class="login-copy">
        <span>校园会议室预约</span>
        <h1>会议室预约</h1>
        <p>为班级讨论、项目协作和教学活动提供统一的预约与审批入口。</p>
      </div>
    </section>

    <section class="login-panel">
      <div class="panel-heading">
        <p>登录系统</p>
        <h2>选择体验账号</h2>
      </div>

      <div class="account-grid">
        <button
          v-for="account in quickAccounts"
          :key="account.username"
          :class="{ active: form.username === account.username }"
          type="button"
          @click="selectAccount(account)"
        >
          <strong>{{ account.name }}</strong>
          <span>{{ account.label }}</span>
        </button>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="handleLogin">
        <el-form-item label="账号" prop="username">
          <el-input v-model="form.username" placeholder="请输入账号" @keyup.enter="handleLogin" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            show-password
            @keyup.enter="handleLogin"
          />
        </el-form-item>
        <el-button class="full-button" type="primary" native-type="submit" :loading="loading">
          登录工作台
        </el-button>
      </el-form>

      <p class="login-tip">测试密码统一为 123456。如无法登录，请确认系统服务和数据库已启动。</p>
      <div class="register-entry">
        <span>还没有账号？</span>
        <el-button text type="primary" @click="openRegister">注册新账号</el-button>
      </div>
    </section>

    <el-dialog v-model="registerVisible" class="responsive-dialog register-dialog" title="注册账号" width="520px">
      <el-form ref="registerFormRef" :model="registerForm" :rules="registerRules" label-position="top">
        <el-form-item label="注册身份" prop="roleCode">
          <el-segmented v-model="registerForm.roleCode" :options="roleOptions" />
        </el-form-item>
        <div class="form-row">
          <el-form-item label="账号" prop="username">
            <el-input v-model="registerForm.username" placeholder="请输入登录账号" />
          </el-form-item>
          <el-form-item label="姓名" prop="realName">
            <el-input v-model="registerForm.realName" placeholder="请输入姓名" />
          </el-form-item>
        </div>
        <div class="form-row">
          <el-form-item label="密码" prop="password">
            <el-input v-model="registerForm.password" type="password" show-password placeholder="至少 6 位" />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input v-model="registerForm.confirmPassword" type="password" show-password placeholder="再次输入密码" />
          </el-form-item>
        </div>
        <el-form-item label="班级或部门" prop="department">
          <el-input v-model="registerForm.department" placeholder="例如：软件技术 24-1 班 / 信息工程学院" />
        </el-form-item>
        <div class="form-row">
          <el-form-item label="联系电话" prop="phone">
            <el-input v-model="registerForm.phone" placeholder="可选，11 位手机号" />
          </el-form-item>
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="registerForm.email" placeholder="可选" />
          </el-form-item>
        </div>
      </el-form>

      <template #footer>
        <el-button @click="registerVisible = false">取消</el-button>
        <el-button type="primary" :loading="registering" @click="handleRegister">完成注册</el-button>
      </template>
    </el-dialog>
  </main>
</template>

<script setup>
import { nextTick, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '../services/api'
import { saveSession } from '../services/auth'

const router = useRouter()
const formRef = ref()
const registerFormRef = ref()
const loading = ref(false)
const registering = ref(false)
const registerVisible = ref(false)

const quickAccounts = [
  { username: 'student01', password: '123456', name: '学生', label: '学生账号' },
  { username: 'teacher01', password: '123456', name: '老师', label: '老师账号' },
  { username: 'admin', password: '123456', name: '系统管理员', label: '管理员账号' }
]

const form = reactive({
  username: 'student01',
  password: '123456'
})

const roleOptions = [
  { label: '学生', value: 'STUDENT' },
  { label: '老师', value: 'TEACHER' },
  { label: '系统管理员', value: 'SYS_ADMIN' }
]

const registerForm = reactive({
  roleCode: 'STUDENT',
  username: '',
  realName: '',
  password: '',
  confirmPassword: '',
  department: '',
  phone: '',
  email: ''
})

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const registerRules = {
  roleCode: [{ required: true, message: '请选择注册身份', trigger: 'change' }],
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { min: 4, max: 40, message: '账号长度需为 4 到 40 位', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  password: [{ required: true, min: 6, max: 32, message: '密码长度需为 6 到 32 位', trigger: 'blur' }],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== registerForm.password) {
          callback(new Error('两次输入的密码不一致'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  department: [{ required: true, message: '请输入班级或部门', trigger: 'blur' }],
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }]
}

function selectAccount(account) {
  form.username = account.username
  form.password = account.password
}

function openRegister() {
  Object.assign(registerForm, {
    roleCode: 'STUDENT',
    username: '',
    realName: '',
    password: '',
    confirmPassword: '',
    department: '',
    phone: '',
    email: ''
  })
  registerVisible.value = true
  void nextTick(() => registerFormRef.value?.clearValidate())
}

async function handleRegister() {
  if (registering.value) return

  registering.value = true
  try {
    try {
      await registerFormRef.value.validate()
    } catch {
      return
    }

    await authApi.register({
      roleCode: registerForm.roleCode,
      username: registerForm.username,
      password: registerForm.password,
      realName: registerForm.realName,
      department: registerForm.department,
      phone: registerForm.phone,
      email: registerForm.email
    })
    form.username = registerForm.username
    form.password = registerForm.password
    registerVisible.value = false
    ElMessage.success('注册成功，可以直接登录')
  } catch (error) {
    ElMessage.error(error?.message || '注册失败，请稍后重试')
  } finally {
    registering.value = false
  }
}

async function handleLogin() {
  if (loading.value) return

  loading.value = true
  try {
    try {
      await formRef.value.validate()
    } catch {
      return
    }

    const session = await authApi.login({ ...form })
    saveSession(session)
    ElMessage.success('登录成功')
    router.replace('/overview')
  } catch (error) {
    ElMessage.error(error?.message || '登录失败，请稍后重试')
  } finally {
    loading.value = false
  }
}
</script>
