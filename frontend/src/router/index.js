import Vue from 'vue'
import Router from 'vue-router'

Vue.use(Router)

// 懒加载页面组件
const Home = () => import('@/views/Home')
const TopicPageAssembled = () => import('@/views/TopicPageAssembled')
const AssistantPage = () => import('@/views/AssistantPage')
const Login = () => import('@/views/Login')
const SetupWizard = () => import('@/views/SetupWizard')
const UserProfile = () => import('@/views/UserProfile')
const ShareView = () => import('@/views/ShareView')

// 已有组件的页面包装（同步导入以保持兼容）
import SkillsPage from '@/components/SkillsPage'
import McpPage from '@/components/McpPage'
import RecyclePage from '@/components/RecyclePage'
import AdminPanel from '@/components/AdminPanel'
import EmployeeDesigner from '@/components/EmployeeDesigner'
import { getMe } from '@/api/auth'

const router = new Router({
  mode: 'hash',
  routes: [
    {
      path: '/',
      name: 'Home',
      component: Home
    },
    {
      path: '/chat/:id?',
      name: 'Chat',
      redirect: (to) => {
        const id = to.params.id
        return id ? '/project/' + encodeURIComponent(id) : '/'
      },
    },
    // D20：旧话题 URL → 项目维聊天页
    {
      path: '/project/:projectId/topic/:topicId',
      redirect: (to) => '/project/' + encodeURIComponent(to.params.projectId)
    },
    {
      path: '/project/:projectId/topic-legacy/:topicId',
      redirect: (to) => '/project/' + encodeURIComponent(to.params.projectId)
    },
    {
      path: '/project/:projectId',
      name: 'ProjectChat',
      component: TopicPageAssembled
    },
    {
      path: '/assistant',
      name: 'AssistantPage',
      component: AssistantPage
    },
    {
      path: '/login',
      name: 'Login',
      component: Login
    },
    {
      path: '/setup',
      name: 'SetupWizard',
      component: SetupWizard
    },
    {
      path: '/skills',
      name: 'Skills',
      component: SkillsPage
    },
    {
      path: '/skills/:id',
      name: 'SkillEdit',
      component: SkillsPage
    },
    {
      path: '/mcp',
      name: 'Mcp',
      component: McpPage
    },
    {
      path: '/recycle-bin',
      name: 'RecycleBin',
      component: RecyclePage
    },
    {
      path: '/admin',
      name: 'Admin',
      component: AdminPanel
    },
    {
      path: '/employees',
      name: 'Employees',
      component: EmployeeDesigner
    },
    {
      path: '/user',
      name: 'UserProfile',
      component: UserProfile
    },
    {
      path: '/share/:shareId',
      name: 'Share',
      component: ShareView
    },

  ]
})

const PUBLIC_NAMES = new Set(['Login', 'Share'])

router.beforeEach(async (to, from, next) => {
  if (PUBLIC_NAMES.has(to.name)) {
    if (to.name === 'Login') {
      // 刚点退出：跳过 getMe，避免仍有效的 Cookie / 慢请求把用户弹回首页
      if (sessionStorage.getItem('jai_logging_out') === '1') {
        return next()
      }
      try {
        await getMe()
        return next('/')
      } catch (_) {
        return next()
      }
    }
    return next()
  }
  try {
    const user = await getMe()
    sessionStorage.setItem('auth_user', JSON.stringify(user || {}))
    next()
  } catch (_) {
    sessionStorage.removeItem('auth_user')
    // 不做 returnUrl，避免开放重定向；登录成功固定进首页
    next({ name: 'Login' })
  }
})

export default router
