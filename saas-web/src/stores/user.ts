import { defineStore } from 'pinia'
import { authApi } from '../api'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('sc_token') || '',
    name: localStorage.getItem('sc_name') || '',
    roles: JSON.parse(localStorage.getItem('sc_roles') || '[]') as string[],
    platformAdmin: localStorage.getItem('sc_platform') === '1',
    tenantId: localStorage.getItem('sc_user_tenant') || '',
    tenantName: localStorage.getItem('sc_tenant_name') || '',
    switchTenantId: localStorage.getItem('sc_tenant') || ''
  }),
  actions: {
    async login(account: string, password: string) {
      const r = await authApi.login({ account, password })
      const d = r.data
      this.token = d.token
      this.name = d.name
      this.roles = d.roles || []
      this.platformAdmin = d.platformAdmin
      this.tenantId = String(d.tenantId ?? '')
      this.tenantName = d.tenantName || ''
      localStorage.setItem('sc_token', d.token)
      localStorage.setItem('sc_name', d.name)
      localStorage.setItem('sc_roles', JSON.stringify(d.roles || []))
      localStorage.setItem('sc_platform', d.platformAdmin ? '1' : '0')
      localStorage.setItem('sc_user_tenant', String(d.tenantId ?? ''))
      localStorage.setItem('sc_tenant_name', d.tenantName || '')
    },
    logout() {
      this.token = ''
      localStorage.removeItem('sc_token')
      localStorage.removeItem('sc_name')
      localStorage.removeItem('sc_roles')
      localStorage.removeItem('sc_platform')
      localStorage.removeItem('sc_user_tenant')
      localStorage.removeItem('sc_tenant_name')
      localStorage.removeItem('sc_tenant')
      location.href = '/login'
    },
    switchTenant(id: string) {
      this.switchTenantId = id
      if (id) localStorage.setItem('sc_tenant', id)
      else localStorage.removeItem('sc_tenant')
      location.reload()
    }
  }
})
