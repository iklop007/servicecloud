<template>
  <el-container style="height: 100%">
    <el-aside width="210px" class="side">
      <div class="logo">智服云 ServiceCloud</div>
      <el-menu :default-active="$route.path" router background-color="#001529" text-color="#a6adb4"
               active-text-color="#fff">
        <el-menu-item index="/dashboard">工作台</el-menu-item>
        <el-menu-item index="/tickets">工单中心</el-menu-item>
        <el-menu-item index="/workflow">流程中心</el-menu-item>
        <el-menu-item index="/open-platform">开放平台</el-menu-item>
        <el-menu-item index="/assistant">智能助手</el-menu-item>
        <el-menu-item index="/users">用户与角色</el-menu-item>
        <el-menu-item index="/audit">审计日志</el-menu-item>
        <el-menu-item v-if="user.platformAdmin" index="/tenants">租户管理</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="header-title">{{ $route.meta.title || '' }}</div>
        <div class="header-right">
          <el-select v-if="user.platformAdmin" :model-value="user.switchTenantId" placeholder="切换租户视角(平台管理员)"
                     size="small" style="width: 260px; margin-right: 12px" clearable filterable
                     @change="onSwitchTenant" @visible-change="loadTenantOptions">
            <el-option v-for="t in tenantOptions" :key="t.id" :label="`${t.name}(${t.code})`" :value="t.id" />
          </el-select>
          <el-tag v-if="user.tenantName" style="margin-right: 12px">{{ user.tenantName }}</el-tag>
          <el-dropdown @command="onCommand">
            <span class="user-name">{{ user.name }} <el-tag v-if="user.platformAdmin" size="small" type="warning">平台</el-tag></span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main style="padding: 16px">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useUserStore } from '../stores/user'
import { tenantApi } from '../api'
import { connectWS, closeWS } from '../utils/ws'

const user = useUserStore()
const tenantOptions = ref<any[]>([])

const loadTenantOptions = async (visible?: boolean) => {
  if (!visible) return
  const r = await tenantApi.page({ page: 1, size: 50 })
  tenantOptions.value = r.data?.records || []
}

const onSwitchTenant = (id: string) => user.switchTenant(id || '')

const onCommand = (cmd: string) => {
  if (cmd === 'logout') {
    closeWS()
    user.logout()
  }
}

onMounted(() => connectWS())
</script>

<style scoped>
.side { background: #001529; }
.logo { color: #fff; font-size: 16px; font-weight: 600; padding: 18px 16px; }
.side :deep(.el-menu) { border-right: none; }
.header {
  display: flex; align-items: center; justify-content: space-between;
  background: #fff; border-bottom: 1px solid #e4e7ed;
}
.header-title { font-size: 16px; font-weight: 600; }
.header-right { display: flex; align-items: center; }
.user-name { cursor: pointer; color: #303133; }
</style>
