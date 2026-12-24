import Vue from 'vue'
import VueCompositionAPI from '@vue/composition-api'
import ElementUI from 'element-ui'
import 'element-ui/lib/theme-chalk/index.css'
import './styles/design-tokens.css'
import './styles/topicMessageEntry.css'
import App from './App'
import router from './router'
import store from './store'

import MagicSplitter from './components/base/MagicSplitter'
import MagicSplitterPanel from './components/base/MagicSplitterPanel'
import ChatFileService from './services/chat/file/ChatFileService'

Vue.use(VueCompositionAPI)
Vue.use(ElementUI)
Vue.component('magic-splitter', MagicSplitter)
Vue.component('magic-splitter-panel', MagicSplitterPanel)

Vue.config.productionTip = false

// 初始化文件 URL 缓存服务（对齐原版 ChatFileService.init）
ChatFileService.init()

new Vue({
  el: '#app',
  router,
  store,
  render: h => h(App)
})
