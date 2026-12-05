<template>
  <div class="login-wrap">
    <div class="login-box">
      <div class="login-title">ServiceCloud 智服云</div>
      <div class="login-sub">企业级智能服务中台</div>
      <el-form @keyup.enter="doLogin">
        <el-form-item>
          <el-input v-model="account" placeholder="账号" size="large" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="password" type="password" placeholder="密码" size="large" show-password />
        </el-form-item>
        <el-button type="primary" size="large" style="width: 100%" :loading="loading" @click="doLogin">
          登 录
        </el-button>
      </el-form>
      <el-divider><span style="font-size: 12px; color: #909399">演示账号</span></el-divider>
      <div class="demo-tip">
        <div>平台管理员: admin / Admin@123</div>
        <div>租户管理员: wangwei / Admin@123</div>
        <div>服务主管(审批): zhangming / Admin@123</div>
        <div>客服坐席: lina / Admin@123</div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'

const router = useRouter()
const user = useUserStore()
const account = ref('admin')
const password = ref('Admin@123')
const loading = ref(false)

const doLogin = async () => {
  loading.value = true
  try {
    await user.login(account.value, password.value)
    router.push('/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap {
  height: 100%; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, #1f3a5f 0%, #2d5f8a 100%);
}
.login-box {
  width: 380px; background: #fff; border-radius: 8px; padding: 40px 36px 28px;
  box-shadow: 0 8px 30px rgba(0, 0, 0, .2);
}
.login-title { font-size: 22px; font-weight: 700; text-align: center; }
.login-sub { font-size: 13px; color: #909399; text-align: center; margin: 6px 0 26px; }
.demo-tip { font-size: 12px; color: #909399; line-height: 1.9; }
</style>
