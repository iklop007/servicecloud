<template>
  <div>
    <el-card>
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between">
          <span>流程定义</span>
          <el-button size="small" type="primary" @click="openEditor()">新建流程</el-button>
        </div>
      </template>
      <el-table :data="definitions" size="small">
        <el-table-column prop="code" label="流程编码" width="200" />
        <el-table-column prop="name" label="名称" width="200" />
        <el-table-column prop="version" label="版本" width="70" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'PUBLISHED' ? 'success' : 'info'">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="260">
          <template #default="{ row }">
            <el-button size="small" @click="openEditor(row)">查看/编辑</el-button>
            <el-button v-if="row.status === 'DRAFT'" size="small" type="success" @click="publish(row)">发布</el-button>
            <el-button v-if="row.status === 'PUBLISHED'" size="small" type="warning" @click="disable(row)">停用</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card style="margin-top: 16px">
      <template #header>我的待办审批</template>
      <el-table :data="tasks" size="small">
        <el-table-column prop="nodeName" label="审批节点" width="180" />
        <el-table-column prop="approverName" label="待审批人" width="120" />
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="320">
          <template #default="{ row }">
            <el-input v-model="row._comment" placeholder="审批意见" size="small" style="width: 180px; margin-right: 8px" />
            <el-button size="small" type="success" @click="approve(row)">通过</el-button>
            <el-button size="small" type="danger" @click="reject(row)">驳回</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 流程编辑器(JSON DSL, 低代码引擎一期形态) -->
    <el-dialog v-model="editorVisible" :title="editingId ? '编辑流程' : '新建流程'" width="720px">
      <el-form label-width="90px">
        <el-form-item label="流程编码" required>
          <el-input v-model="editorForm.code" :disabled="!!editingId" placeholder="如 ticket_priority_approval" />
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="editorForm.name" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="editorForm.description" />
        </el-form-item>
        <el-form-item label="定义 DSL">
          <el-input v-model="editorForm.definitionJson" type="textarea" :rows="16"
                    style="font-family: monospace; font-size: 12px" />
          <div style="font-size: 12px; color: #909399; margin-top: 4px">
            节点类型: start / approval(config.approverType=ROLE, config.approverValue=角色编码) / notify / end
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editorVisible = false">取消</el-button>
        <el-button type="primary" @click="saveDefinition">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { workflowApi } from '../api'

const definitions = ref<any[]>([])
const tasks = ref<any[]>([])
const editorVisible = ref(false)
const editingId = ref('')
const editorForm = reactive({
  code: '',
  name: '',
  description: '',
  definitionJson: `{
  "name": "流程名称",
  "description": "流程说明",
  "nodes": [
    {"id": "n1", "type": "start", "label": "开始"},
    {"id": "n2", "type": "approval", "label": "主管审批",
     "config": {"approverType": "ROLE", "approverValue": "MANAGER"}},
    {"id": "n3", "type": "notify", "label": "通知坐席",
     "config": {"message": "审批通过, 请及时处理"}},
    {"id": "n4", "type": "end", "label": "结束"}
  ]
}`
})

const load = async () => {
  definitions.value = (await workflowApi.definitions()).data || []
  tasks.value = (await workflowApi.myTasks()).data || []
  tasks.value.forEach(t => (t._comment = ''))
}

const openEditor = (row?: any) => {
  editingId.value = row?.id || ''
  if (row) {
    Object.assign(editorForm, {
      code: row.code, name: row.name, description: row.description || '', definitionJson: row.definitionJson
    })
  } else {
    Object.assign(editorForm, {
      code: '', name: '', description: '',
      definitionJson: editorForm.definitionJson
    })
  }
  editorVisible.value = true
}

const saveDefinition = async () => {
  if (!editorForm.code.trim()) return ElMessage.warning('请填写流程编码')
  try {
    JSON.parse(editorForm.definitionJson)
  } catch {
    return ElMessage.error('DSL 不是合法 JSON')
  }
  if (editingId.value) {
    await workflowApi.updateDefinition(editingId.value, editorForm)
  } else {
    await workflowApi.createDefinition(editorForm)
  }
  ElMessage.success('已保存')
  editorVisible.value = false
  load()
}

const publish = async (row: any) => {
  await workflowApi.publish(row.id)
  ElMessage.success('已发布, 新工单将按此流程流转')
  load()
}
const disable = async (row: any) => {
  await workflowApi.disable(row.id)
  ElMessage.success('已停用')
  load()
}
const approve = async (row: any) => {
  await workflowApi.approve(row.id, row._comment)
  ElMessage.success('审批通过')
  load()
}
const reject = async (row: any) => {
  await workflowApi.reject(row.id, row._comment)
  ElMessage.success('已驳回')
  load()
}

onMounted(load)
</script>
