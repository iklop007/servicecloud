<template>
  <el-card>
    <div style="display: flex; gap: 10px; margin-bottom: 12px">
      <el-input v-model="action" placeholder="操作类型, 如 CREATE_TENANT" clearable style="width: 260px" />
      <el-button type="primary" @click="load">查询</el-button>
      <el-tag v-if="isPlatform" style="margin-left: 8px" type="info">平台视角: 全量操作日志</el-tag>
    </div>
    <el-table :data="records" size="small">
      <el-table-column prop="userName" label="操作人" width="110" />
      <el-table-column prop="tenantId" label="租户" width="200" show-overflow-tooltip />
      <el-table-column prop="action" label="操作类型" width="170" />
      <el-table-column prop="description" label="描述" width="140" />
      <el-table-column prop="requestUri" label="接口" min-width="220" show-overflow-tooltip />
      <el-table-column label="结果" width="80">
        <template #default="{ row }">
          <el-tag size="small" :type="row.success === 1 ? 'success' : 'danger'">
            {{ row.success === 1 ? '成功' : '失败' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="costMs" label="耗时ms" width="90" />
      <el-table-column prop="ip" label="IP" width="130" />
      <el-table-column prop="createdAt" label="时间" width="170" />
      <el-table-column type="expand">
        <template #default="{ row }">
          <pre style="font-size: 12px; margin: 0">{{ row.params }}</pre>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination style="margin-top: 12px; justify-content: flex-end" background layout="total, prev, pager, next"
                   :total="total" :page-size="size" :current-page="page" @current-change="p => { page = p; load() }" />
  </el-card>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { auditApi } from '../api'

const records = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const action = ref('')
const isPlatform = localStorage.getItem('sc_platform') === '1'

const load = async () => {
  const r = await auditApi.logs({ action: action.value || undefined, page: page.value, size: size.value })
  records.value = r.data?.records || []
  total.value = Number(r.data?.total || 0)
}

onMounted(load)
</script>
