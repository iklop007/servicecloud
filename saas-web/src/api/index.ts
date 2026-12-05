import request from './request'

export const authApi = {
  login: (data: any) => request.post('/api/auth/login', data),
  me: () => request.get('/api/auth/me')
}

export const tenantApi = {
  page: (params: any) => request.get('/api/tenants', { params }),
  current: () => request.get('/api/tenants/current'),
  create: (data: any) => request.post('/api/tenants', data),
  updateStatus: (id: string, status: number) => request.put(`/api/tenants/${id}/status`, { status }),
  update: (id: string, data: any) => request.put(`/api/tenants/${id}`, data)
}

export const userApi = {
  page: (params: any) => request.get('/api/users', { params }),
  create: (data: any) => request.post('/api/users', data),
  update: (id: string, data: any) => request.put(`/api/users/${id}`, data),
  resetPassword: (id: string, password: string) => request.put(`/api/users/${id}/password`, { password }),
  assignRoles: (id: string, roleCodes: string[]) => request.put(`/api/users/${id}/roles`, { roleCodes }),
  roles: () => request.get('/api/roles')
}

export const ticketApi = {
  page: (params: any) => request.get('/api/tickets', { params }),
  detail: (id: string) => request.get(`/api/tickets/${id}`),
  create: (data: any, idemKey: string) =>
    request.post('/api/tickets', data, { headers: { 'Idempotency-Key': idemKey } }),
  assign: (id: string, data: any) => request.post(`/api/tickets/${id}/assign`, data),
  resolve: (id: string, data: any) => request.post(`/api/tickets/${id}/resolve`, data),
  close: (id: string, data: any) => request.post(`/api/tickets/${id}/close`, data),
  reopen: (id: string, data: any) => request.post(`/api/tickets/${id}/reopen`, data),
  comment: (id: string, content: string) => request.post(`/api/tickets/${id}/comments`, { content }),
  stats: () => request.get('/api/tickets/stats'),
  trend: (days: number) => request.get('/api/tickets/trend', { params: { days } }),
  categories: () => request.get('/api/tickets/categories')
}

export const workflowApi = {
  definitions: () => request.get('/api/workflow/definitions'),
  definition: (id: string) => request.get(`/api/workflow/definitions/${id}`),
  createDefinition: (data: any) => request.post('/api/workflow/definitions', data),
  updateDefinition: (id: string, data: any) => request.put(`/api/workflow/definitions/${id}`, data),
  publish: (id: string) => request.post(`/api/workflow/definitions/${id}/publish`),
  disable: (id: string) => request.post(`/api/workflow/definitions/${id}/disable`),
  removeDefinition: (id: string) => request.delete(`/api/workflow/definitions/${id}`),
  instances: (ticketId?: string) => request.get('/api/workflow/instances', { params: { ticketId } }),
  instanceDetail: (id: string) => request.get(`/api/workflow/instances/${id}`),
  myTasks: () => request.get('/api/workflow/tasks/my'),
  approve: (id: string, comment: string) => request.post(`/api/workflow/tasks/${id}/approve`, { comment }),
  reject: (id: string, comment: string) => request.post(`/api/workflow/tasks/${id}/reject`, { comment })
}

export const openApi = {
  apps: (params: any) => request.get('/api/console/apps', { params }),
  createApp: (data: any) => request.post('/api/console/apps', data),
  rotateSecret: (id: string) => request.post(`/api/console/apps/${id}/rotate-secret`),
  updateStatus: (id: string, status: number) => request.put(`/api/console/apps/${id}/status`, { status }),
  removeApp: (id: string) => request.delete(`/api/console/apps/${id}`),
  callLogs: (id: string, params: any) => request.get(`/api/console/apps/${id}/call-logs`, { params })
}

export const agentApi = {
  chat: (data: any) =>
    fetch('/api/agent/chat', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${localStorage.getItem('sc_token')}`,
        'X-Tenant-Id': localStorage.getItem('sc_tenant') || ''
      },
      body: JSON.stringify(data)
    }),
  sessions: () => request.get('/api/agent/sessions'),
  messages: (id: string) => request.get(`/api/agent/sessions/${id}/messages`),
  suggest: (title: string, description: string) => request.post('/api/agent/suggest', { title, description })
}

export const auditApi = {
  logs: (params: any) => request.get('/api/audit/logs', { params })
}
