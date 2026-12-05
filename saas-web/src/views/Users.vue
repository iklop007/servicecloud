<template>
  <el-card>
    <div style="display: flex; gap: 10px; margin-bottom: 12px">
      <el-input v-model="keyword" placeholder="账号/姓名" clearable style="width: 240px" />
      <el-button type="primary" @click="load">查询</el-button>
      <div style="flex: 1"></div>
      <el-button type="primary" @click="createVisible = true">新建用户</el-button>
    </div>
    <el-table :data="records" size="small">
      <el-table-column prop="account" label="账号" width="160" />
      <el-table-column prop="name" label="姓名" width="120" />
      <el-table-column label="角色" min-width="200">
        <template #default="{ row }">
          <el-tag v-for="r in row.roles" :key="r" size="small" style="margin-right: 4px">{{ roleName(r) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">
            {{ row.status === 1 ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="lastLoginAt" label="最近登录" width="170" />
      <el-table-column label="操作" width="240">
        <template #default="{ row }">
          <el-button size="small" @click="openRoles(row)">分配角色</el-button>
          <el-button size="small" type="warning" @click="resetPwd(row)">重置密码</el-button>
          <el-button size="small" :type="row.status === 1 ? 'info' : 'success'" @click="toggleStatus(row)">
            {{ row.status === 1 ? '禁用' : '启用' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination style="margin-top: 12px; justify-content: flex-end" background layout="total, prev, pager, next"
                   :total="total" :page-size="size" :current-page="page" @current-change="p => { page = p; load() }" />
  </el-card>

  <el-dialog v-model="createVisible" title="新建用户" width="460px">
    <el-form :model="form" label-width="90px">
      <el-form-item label="账号" required>
        <el-input v-model="form.account" />
      </el-form-item>
      <el-form-item label="姓名" required>
        <el-input v-model="form.name" />
      </el-form-item>
      <el-form-item label="手机号">
        <el-input v-model="form.phone" />
      </el-form-item>
      <el-form-item label="初始密码">
        <el-input v-model="form.password" placeholder="默认 Admin@123" />
      </el-form-item>
      <el-form-item label="角色">
        <el-checkbox-group v-model="form.roles">
          <el-checkbox v-for="r in roles" :key="r.code" :value="r.code" :label="r.code" style="display: block">
            {{ r.name }} ({{ r.code }})
          </el-checkbox>
        </el-checkbox-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="createVisible = false">取消</el-button>
      <el-button type="primary" @click="save">创建</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="rolesVisible" title="分配角色" width="400px">
    <el-checkbox-group v-model="roleForm.roles">
      <el-checkbox v-for="r in roles" :key="r.code" :value="r.code" :label="r.code" style="display: block">
        {{ r.name }} ({{ r.code }})
      </el-checkbox>
    </el-checkbox-group>
    <template #footer>
      <el-button @click="rolesVisible = false">取消</el-button>
      <el-button type="primary" @click="saveRoles">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { userApi } from '../api'

const records = ref<any[]>([])
const roles = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const createVisible = ref(false)
const rolesVisible = ref(false)
const form = reactive({ account: '', name: '', phone: '', password: '', roles: [] as string[] })
const roleForm = reactive({ userId: '', roles: [] as string[] })

const roleName = (code: string) =>
  ({ PLATFORM_ADMIN: '平台管理员', TENANT_ADMIN: '租户管理员', MANAGER: '服务主管', AGENT: '客服专员' } as any)[code] || code

const load = async () => {
  const r = await userApi.page({ keyword: keyword.value, page: page.value, size: size.value })
  records.value = r.data?.records || []
  total.value = Number(r.data?.total || 0)
}

const save = async () => {
  if (!form.account.trim() || !form.name.trim()) return ElMessage.warning('请填写账号与姓名')
  await userApi.create(form)
  ElMessage.success('用户已创建')
  createVisible.value = false
  Object.assign(form, { account: '', name: '', phone: '', password: '', roles: [] })
  load()
}

const openRoles = (row: any) => {
  roleForm.userId = row.id
  roleForm.roles = [...(row.roles || [])]
  rolesVisible.value = true
}

const saveRoles = async () => {
  await userApi.assignRoles(roleForm.userId, roleForm.roles)
  ElMessage.success('角色已更新')
  rolesVisible.value = false
  load()
}

const resetPwd = async (row: any) => {
  const { value } = await ElMessageBox.prompt(`为 ${row.name} 设置新密码(8-32位)`, '重置密码', {
    inputPattern: /^.{8,32}$/, inputErrorMessage: '密码长度 8-32 位'
  })
  await userApi.resetPassword(row.id, value)
  ElMessage.success('密码已重置')
}

const toggleStatus = async (row: any) => {
  await userApi.update(row.id, { status: row.status === 1 ? 0 : 1 })
  load()
}

onMounted(async () => {
  await load()
  roles.value = (await userApi.roles()).data || []
})
</script>
