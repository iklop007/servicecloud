<template>
  <div>
    <el-card>
      <div style="display: flex; gap: 10px; margin-bottom: 12px; flex-wrap: wrap">
        <el-input v-model="query.keyword" placeholder="标题/描述关键词" clearable style="width: 220px" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 140px">
          <el-option label="待接单" value="PENDING" />
          <el-option label="审批中" value="APPROVING" />
          <el-option label="处理中" value="PROCESSING" />
          <el-option label="已解决" value="RESOLVED" />
          <el-option label="已关闭" value="CLOSED" />
        </el-select>
        <el-select v-model="query.priority" placeholder="优先级" clearable style="width: 120px">
          <el-option label="P0" :value="0" />
          <el-option label="P1" :value="1" />
          <el-option label="P2" :value="2" />
          <el-option label="P3" :value="3" />
        </el-select>
        <el-select v-model="query.categoryId" placeholder="分类" clearable style="width: 140px">
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <div style="flex: 1"></div>
        <el-button type="primary" @click="createVisible = true">新建工单</el-button>
      </div>

      <el-table :data="records" v-loading="loading" @row-click="openDetail">
        <el-table-column prop="no" label="工单号" width="150" />
        <el-table-column prop="title" label="标题" min-width="240" show-overflow-tooltip />
        <el-table-column prop="categoryName" label="分类" width="110" />
        <el-table-column label="优先级" width="80">
          <template #default="{ row }">
            <el-tag :type="row.priority <= 1 ? 'danger' : row.priority === 2 ? 'warning' : 'info'" size="small">
              P{{ row.priority }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="SLA" width="80">
          <template #default="{ row }">
            <el-tag v-if="row.slaBreached === 1" type="danger" size="small">已超时</el-tag>
            <span v-else style="color: #909399">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="assigneeName" label="处理人" width="100" />
        <el-table-column prop="creatorName" label="创建人" width="100" />
        <el-table-column prop="createdAt" label="创建时间" width="160" />
      </el-table>
      <el-pagination style="margin-top: 12px; justify-content: flex-end" background layout="total, prev, pager, next"
                     :total="total" :page-size="query.size" :current-page="query.page"
                     @current-change="p => { query.page = p; load() }" />
    </el-card>

    <!-- 新建工单 -->
    <el-dialog v-model="createVisible" title="新建工单" width="560px">
      <el-form :model="createForm" label-width="90px">
        <el-form-item label="标题" required>
          <el-input v-model="createForm.title" maxlength="200" @blur="aiSuggest" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="createForm.categoryId" placeholder="选择分类(可让 AI 建议)" clearable style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
          <div v-if="aiSuggestion" style="font-size: 12px; color: #409EFF; margin-top: 4px">
            AI 建议分类: {{ aiSuggestion }} (点击应用)
            <el-button link type="primary" size="small" @click="applyAiCategory">应用</el-button>
          </div>
        </el-form-item>
        <el-form-item label="优先级">
          <el-radio-group v-model="createForm.priority">
            <el-radio-button :value="0">P0 紧急</el-radio-button>
            <el-radio-button :value="1">P1 高</el-radio-button>
            <el-radio-button :value="2">P2 中</el-radio-button>
            <el-radio-button :value="3">P3 低</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="createForm.description" type="textarea" :rows="4" maxlength="5000" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="doCreate">提交工单</el-button>
      </template>
    </el-dialog>

    <!-- 工单详情 -->
    <el-drawer v-model="detailVisible" :title="detail?.no" size="620px">
      <template v-if="detail">
        <div style="margin-bottom: 12px">
          <el-tag size="small" :type="statusType(detail.status)">{{ statusText(detail.status) }}</el-tag>
          <el-tag size="small" :type="detail.priority <= 1 ? 'danger' : 'info'" style="margin-left: 6px">
            P{{ detail.priority }}
          </el-tag>
          <el-tag v-if="detail.slaBreached === 1" size="small" type="danger" style="margin-left: 6px">SLA 超时</el-tag>
        </div>
        <h3 style="margin: 6px 0">{{ detail.title }}</h3>
        <p style="color: #606266; white-space: pre-wrap">{{ detail.description }}</p>
        <el-descriptions :column="2" size="small" border style="margin-bottom: 14px">
          <el-descriptions-item label="分类">{{ detail.categoryName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="创建人">{{ detail.creatorName }}</el-descriptions-item>
          <el-descriptions-item label="处理人">{{ detail.assigneeName || '未指派' }}</el-descriptions-item>
          <el-descriptions-item label="来源">{{ detail.channel }}</el-descriptions-item>
          <el-descriptions-item label="响应时限">{{ detail.respondDueAt || '-' }}</el-descriptions-item>
          <el-descriptions-item label="解决时限">{{ detail.resolveDueAt || '-' }}</el-descriptions-item>
        </el-descriptions>

        <div style="margin-bottom: 14px; display: flex; gap: 8px; flex-wrap: wrap">
          <template v-if="detail.availableActions?.includes('ASSIGN')">
            <el-select v-model="assignForm.assigneeId" placeholder="选择处理人" size="small" style="width: 160px">
              <el-option v-for="u in users" :key="u.id" :label="u.name" :value="u.id" />
            </el-select>
            <el-button size="small" type="primary" @click="doAssign">指派接单</el-button>
          </template>
          <el-button v-if="detail.availableActions?.includes('RESOLVE')" size="small" type="success" @click="doResolve">
            标记解决
          </el-button>
          <el-button v-if="detail.availableActions?.includes('CLOSE')" size="small" type="info" @click="doClose">关闭</el-button>
          <el-button v-if="detail.availableActions?.includes('REOPEN')" size="small" type="warning" @click="doReopen">重开</el-button>
        </div>

        <el-divider content-position="left">评论</el-divider>
        <div v-for="c in detail.comments" :key="c.id" style="margin-bottom: 8px">
          <b style="font-size: 13px">{{ c.userName }}</b>
          <span style="color: #909399; font-size: 12px; margin-left: 8px">{{ c.createdAt }}</span>
          <div style="font-size: 13px; margin-top: 2px">{{ c.content }}</div>
        </div>
        <el-input v-model="commentText" placeholder="补充说明..." style="margin-bottom: 8px" />
        <el-button size="small" type="primary" @click="doComment">发表评论</el-button>

        <el-divider content-position="left">流转记录</el-divider>
        <el-timeline style="padding-left: 4px">
          <el-timeline-item v-for="l in detail.logs" :key="l.id" :timestamp="l.createdAt">
            <b>{{ l.action }}</b>
            <span v-if="l.fromStatus && l.toStatus" style="color: #909399; font-size: 12px">
              {{ statusText(l.fromStatus) }} → {{ statusText(l.toStatus) }}
            </span>
            <div style="font-size: 13px">{{ l.content || '' }} ({{ l.operatorName || '系统' }})</div>
          </el-timeline-item>
        </el-timeline>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ticketApi, userApi, agentApi } from '../api'

const query = reactive({ keyword: '', status: '', priority: undefined as any, categoryId: undefined as any, page: 1, size: 10 })
const records = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const categories = ref<any[]>([])
const users = ref<any[]>([])
const detail = ref<any>(null)
const detailVisible = ref(false)
const createVisible = ref(false)
const creating = ref(false)
const createForm = reactive({ title: '', description: '', categoryId: undefined as any, priority: 2 })
const aiSuggestion = ref('')
const commentText = ref('')
const assignForm = reactive({ assigneeId: undefined as any })

const statusText = (s: string) =>
  ({ PENDING: '待接单', APPROVING: '审批中', PROCESSING: '处理中', RESOLVED: '已解决', CLOSED: '已关闭' } as any)[s] || s
const statusType = (s: string) =>
  ({ PENDING: 'warning', APPROVING: 'danger', PROCESSING: 'primary', RESOLVED: 'success', CLOSED: 'info' } as any)[s] || 'info'

const load = async () => {
  loading.value = true
  try {
    const r = await ticketApi.page(query)
    records.value = r.data?.records || []
    total.value = Number(r.data?.total || 0)
  } finally {
    loading.value = false
  }
}

const openDetail = async (row: any) => {
  const r = await ticketApi.detail(row.id)
  detail.value = r.data
  detailVisible.value = true
}

const doCreate = async () => {
  if (!createForm.title.trim()) return ElMessage.warning('请填写标题')
  creating.value = true
  try {
    const idemKey = `web-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
    await ticketApi.create({ ...createForm }, idemKey)
    ElMessage.success('工单创建成功')
    createVisible.value = false
    Object.assign(createForm, { title: '', description: '', categoryId: undefined, priority: 2 })
    aiSuggestion.value = ''
    load()
  } finally {
    creating.value = false
  }
}

const aiSuggest = async () => {
  if (!createForm.title.trim()) return
  const r = await agentApi.suggest(createForm.title, createForm.description)
  aiSuggestion.value = r.data?.category || ''
}

const applyAiCategory = () => {
  const c = categories.value.find(x => x.name === aiSuggestion.value)
  if (c) createForm.categoryId = c.id
}

const doAssign = async () => {
  if (!assignForm.assigneeId) return ElMessage.warning('请选择处理人')
  const u = users.value.find(x => x.id === assignForm.assigneeId)
  await ticketApi.assign(detail.value.id, { assigneeId: assignForm.assigneeId, assigneeName: u?.name })
  ElMessage.success('已指派')
  openDetail({ id: detail.value.id })
  load()
}
const doResolve = async () => {
  await ticketApi.resolve(detail.value.id, {})
  ElMessage.success('已标记解决')
  openDetail({ id: detail.value.id })
  load()
}
const doClose = async () => {
  await ticketApi.close(detail.value.id, {})
  openDetail({ id: detail.value.id })
  load()
}
const doReopen = async () => {
  await ticketApi.reopen(detail.value.id, {})
  openDetail({ id: detail.value.id })
  load()
}
const doComment = async () => {
  if (!commentText.value.trim()) return
  await ticketApi.comment(detail.value.id, commentText.value)
  commentText.value = ''
  openDetail({ id: detail.value.id })
}

onMounted(async () => {
  await load()
  categories.value = (await ticketApi.categories()).data || []
  const usersR = await userApi.page({ page: 1, size: 50 })
  users.value = usersR.data?.records || []
})
</script>
