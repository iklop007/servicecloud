<template>
  <div>
    <el-card>
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between">
          <span>我的应用</span>
          <el-button size="small" type="primary" @click="createVisible = true">创建应用</el-button>
        </div>
      </template>
      <el-table :data="apps" size="small">
        <el-table-column prop="name" label="应用名称" min-width="160" />
        <el-table-column prop="appKey" label="AppKey" width="220" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="dailyQuota" label="日配额" width="100" />
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="300">
          <template #default="{ row }">
            <el-button size="small" @click="showLogs(row)">调用日志</el-button>
            <el-button size="small" type="warning" @click="rotate(row)">重置密钥</el-button>
            <el-button size="small" :type="row.status === 1 ? 'info' : 'success'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '禁用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card style="margin-top: 16px">
      <template #header>接入说明(签名算法)</template>
      <pre style="font-size: 12px; line-height: 1.8; background: #f8f9fb; padding: 12px; border-radius: 6px; overflow: auto">
请求头: X-App-Key / X-Timestamp(毫秒) / X-Nonce(随机串) / X-Sign

stringToSign = HTTP方法 + "\n" + 请求路径 + "\n" + 查询串(参数按字典序k=v&拼接) + "\n"
             + body SHA256(十六进制, GET 为空串) + "\n" + timestamp + "\n" + nonce
X-Sign = hex(HMAC-SHA256(appSecret, stringToSign))

示例: curl 'https://{host}/open/v1/tickets?status=PENDING&page=1&size=5' \
  -H "X-App-Key: {appKey}" -H "X-Timestamp: $(date +%s)000" -H "X-Nonce: $(uuidgen | tr -d '-')" \
  -H "X-Sign: {sign}"
在线文档: /open/docs (Swagger UI)</pre>
    </el-card>

    <el-dialog v-model="createVisible" title="创建应用" width="460px">
      <el-form label-width="90px">
        <el-form-item label="应用名称" required>
          <el-input v-model="createForm.name" placeholder="如: 工单系统对接" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="createForm.description" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="doCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="secretVisible" title="密钥信息(仅显示一次, 请妥善保存)" width="520px">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="AppKey">{{ secret?.appKey }}</el-descriptions-item>
        <el-descriptions-item label="AppSecret">
          <el-text type="danger" style="font-family: monospace">{{ secret?.appSecret }}</el-text>
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button type="primary" @click="secretVisible = false">我已保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="logsVisible" title="调用日志" width="760px">
      <el-table :data="logs" size="small" max-height="420">
        <el-table-column prop="apiPath" label="接口" width="180" />
        <el-table-column prop="httpMethod" label="方法" width="80" />
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.success === 1 ? 'success' : 'danger'">
              {{ row.success === 1 ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="costMs" label="耗时ms" width="90" />
        <el-table-column prop="ip" label="来源IP" width="130" />
        <el-table-column prop="createdAt" label="时间" width="170" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { openApi } from '../api'

const apps = ref<any[]>([])
const logs = ref<any[]>([])
const createVisible = ref(false)
const secretVisible = ref(false)
const logsVisible = ref(false)
const secret = ref<any>(null)
const createForm = reactive({ name: '', description: '' })

const load = async () => {
  apps.value = (await openApi.apps({ page: 1, size: 50 })).data?.records || []
}

const doCreate = async () => {
  if (!createForm.name.trim()) return ElMessage.warning('请填写应用名称')
  const r = await openApi.createApp(createForm)
  secret.value = r.data
  secretVisible.value = true
  createVisible.value = false
  createForm.name = ''
  createForm.description = ''
  load()
}

const rotate = async (row: any) => {
  const r = await openApi.rotateSecret(row.id)
  secret.value = r.data
  secretVisible.value = true
}

const toggleStatus = async (row: any) => {
  await openApi.updateStatus(row.id, row.status === 1 ? 0 : 1)
  load()
}

const showLogs = async (row: any) => {
  logs.value = (await openApi.callLogs(row.id, { page: 1, size: 50 })).data?.records || []
  logsVisible.value = true
}

onMounted(load)
</script>
