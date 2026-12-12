<template>
  <el-card>
    <div style="display: flex; gap: 10px; margin-bottom: 12px">
      <el-input v-model="keyword" placeholder="租户编码/名称" clearable style="width: 240px" />
      <el-button type="primary" @click="load">查询</el-button>
      <div style="flex: 1"></div>
      <el-button type="primary" @click="openCreate">开通租户</el-button>
    </div>
    <el-table :data="records" size="small">
      <el-table-column prop="code" label="租户编码" width="140" />
      <el-table-column prop="name" label="企业名称" min-width="180" />
      <el-table-column prop="plan" label="套餐" width="110" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="配额(用户/工单/API QPS)" width="200">
        <template #default="{ row }">
          <span style="font-size: 12px">
            {{ row.quota?.maxUsers }}/{{ row.quota?.maxTickets }}/{{ row.quota?.apiQps }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="contact" label="联系人" width="110" />
      <el-table-column prop="createdAt" label="开通时间" width="170" />
      <el-table-column label="操作" width="200">
        <template #default="{ row }">
          <el-button size="small" @click="openEdit(row)">编辑</el-button>
          <el-button size="small" :type="row.status === 1 ? 'danger' : 'success'" @click="toggleStatus(row)">
            {{ row.status === 1 ? '停用' : '启用' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination style="margin-top: 12px; justify-content: flex-end" background layout="total, prev, pager, next"
                   :total="total" :page-size="size" :current-page="page" @current-change="p => { page = p; load() }" />
  </el-card>

  <el-dialog v-model="createVisible" title="开通租户" width="520px">
    <el-form :model="form" label-width="90px">
      <el-form-item label="租户编码" required>
        <el-input v-model="form.code" placeholder="小写字母开头, 3-32位字母数字" />
      </el-form-item>
      <el-form-item label="企业名称" required>
        <el-input v-model="form.name" />
      </el-form-item>
      <el-form-item label="套餐" required>
        <el-radio-group v-model="form.plan">
          <el-radio-button value="FREE">免费版</el-radio-button>
          <el-radio-button value="PRO">专业版</el-radio-button>
          <el-radio-button value="ULTIMATE">旗舰版</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="联系人">
        <el-input v-model="form.contact" />
      </el-form-item>
      <el-form-item label="联系电话">
        <el-input v-model="form.phone" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="createVisible = false">取消</el-button>
      <el-button type="primary" @click="save">提交</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { tenantApi } from '../api'

const records = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const createVisible = ref(false)
const editingId = ref('')
const form = reactive({ code: '', name: '', plan: 'PRO', contact: '', phone: '' })

const load = async () => {
  const r = await tenantApi.page({ keyword: keyword.value, page: page.value, size: size.value })
  records.value = r.data?.records || []
  total.value = Number(r.data?.total || 0)
}

const openCreate = () => {
  editingId.value = ''
  Object.assign(form, { code: '', name: '', plan: 'PRO', contact: '', phone: '' })
  createVisible.value = true
}

const openEdit = (row: any) => {
  editingId.value = row.id
  Object.assign(form, { code: row.code, name: row.name, plan: row.plan, contact: row.contact, phone: row.phone })
  createVisible.value = true
}

const save = async () => {
  if (!form.code.trim() || !form.name.trim()) return ElMessage.warning('请填写编码与名称')
  if (editingId.value) {
    await tenantApi.update(editingId.value, form)
  } else {
    await tenantApi.create(form)
  }
  ElMessage.success('已保存')
  createVisible.value = false
  editingId.value = ''
  Object.assign(form, { code: '', name: '', plan: 'PRO', contact: '', phone: '' })
  load()
}

const toggleStatus = async (row: any) => {
  await tenantApi.updateStatus(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success('状态已变更')
  load()
}

onMounted(load)
</script>
