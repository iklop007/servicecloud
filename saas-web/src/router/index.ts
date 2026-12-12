import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: () => import('../views/Login.vue') },
    {
      path: '/',
      component: () => import('../layout/MainLayout.vue'),
      children: [
        { path: '', redirect: '/dashboard' },
        { path: 'dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '工作台' } },
        { path: 'tickets', component: () => import('../views/Tickets.vue'), meta: { title: '工单中心' } },
        { path: 'workflow', component: () => import('../views/Workflow.vue'), meta: { title: '流程中心' } },
        { path: 'open-platform', component: () => import('../views/OpenPlatform.vue'), meta: { title: '开放平台' } },
        { path: 'assistant', component: () => import('../views/Assistant.vue'), meta: { title: '智能助手' } },
        { path: 'tenants', component: () => import('../views/Tenants.vue'), meta: { title: '租户管理', admin: true } },
        { path: 'users', component: () => import('../views/Users.vue'), meta: { title: '用户与角色' } },
        { path: 'audit', component: () => import('../views/Audit.vue'), meta: { title: '审计日志' } }
      ]
    }
  ]
})

router.beforeEach(to => {
  if (to.path !== '/login' && !localStorage.getItem('sc_token')) {
    return '/login'
  }
  return true
})

export default router
