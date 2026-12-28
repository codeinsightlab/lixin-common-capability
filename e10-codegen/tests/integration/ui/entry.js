import Vue from 'vue'
import Element from 'element-ui'
import 'element-ui/lib/theme-chalk/index.css'
import RightToolbar from '@/components/RightToolbar'
import WorkOrder from '@/views/mes/erp/generated/oapi_mo/workorder'
import Issue from '@/views/mes/erp/generated/oapi_im/issue'
Vue.use(Element)
Vue.component('RightToolbar', RightToolbar)
const name = location.hash.slice(1)
const page = {WorkOrder, Issue}[name]
const title = {WorkOrder:'工单', Issue:'普通出库'}[name]
new Vue({ render: h => h('main', {style:'padding: 0 20px;font:14px sans-serif;color:#303133'}, [
  h('h2',title + ' · 隔离验收'), h(page)
]) }).$mount('#app')
