// Execute the emitted SFC script without installing a global selector API.
const assert = require('node:assert/strict')
const vm = require('node:vm')
const files = JSON.parse(require('node:fs').readFileSync(0, 'utf8'))
const source = suffix => files[Object.keys(files).find(path => path.endsWith(suffix))]
const stub = values => new vm.SyntheticModule(Object.keys(values), function() {
  for (const [key, value] of Object.entries(values)) this.setExport(key, value)
})

async function main() {
  const calls = []
  const imports = {
    './model': new vm.SourceTextModule(source('/model.js')),
    './business': new vm.SourceTextModule(source('/business.js')),
    '@/api/test/selector': stub({
      loadEmployees: async () => ({rows: [{}], total: 1}),
      loadWarehouses: async () => ({rows: [{warehouseId: 'W', warehouseCode: 'WH'}], total: 1}),
      loadStock: async () => ({rows: [], total: 0})
    }),
    '@/store': stub({default:{}}),
    '@/utils/factory': stub({factoryState:{}}),
    '@/api/mes/wm/sample-issue': stub({pager: () => {}}),
    '@/api/system/dict/data': stub({getDicts: async name => {
      calls.push(name)
      return {data:[{dictValue:'Y',dictLabel:'是'}]}
    }}),
    '@/api/mes/md/unitmeasure': stub({listAllUnitmeasure: async () => {
      calls.push('unit')
      return {data:[{measureCode:'EA',measureName:'件'}]}
    }})
  }
  const page = new vm.SourceTextModule(source('/index.vue').split('<script>')[1].split('</script>')[0])
  await page.link(name => {
    if (name.endsWith('.vue')) return stub({default:{}})
    assert.ok(imports[name], name)
    return imports[name]
  })
  await page.evaluate()
  const component = page.namespace.default
  const instance = {...component.methods, scope:'A'}
  Object.assign(instance, component.data.call(instance))
  await component.created.call(instance)
  assert.deepEqual(calls, ['sys_yes_no','unit'])
  const status = instance.list.searchFields.find(f => f.field === 'approveStatus')
  assert.deepEqual(status.options, [{value:'Y',label:'是'}])
  const unit = instance.edit.detailColumns.find(f => f.field === 'businessUnitNo')
  assert.deepEqual(unit.options, [{value:'EA', label:'件'}])
  const reload = component.watch.scope.call(instance)
  assert.deepEqual(unit.options, [])
  instance.scope = 'B'
  await reload
  assert.deepEqual(unit.options, [])
  assert.equal(instance.edit.saveLabel, '提交')
  assert.equal(instance.edit.continueLabel, '提交并新增')
  const employee = instance.edit.headerFields.find(f => f.field === 'employeeNo')
  assert.equal(employee.placeholder, '选择员工')
  const load = employee.selector.load
  await assert.rejects(load({}), /employeePostId/)
  instance.selectorLoaders.employeeSelector = () => ({rows:[{employeeCode:'E1',employeePostId:'EMP'}],total:1})
  await assert.rejects(load({}), /adminUnitCode/)
  instance.selectorLoaders.employeeSelector = () => ({rows:[{adminUnitCode:'D1',employeePostId:'EMP'}],total:1})
  await assert.rejects(load({}), /employeeCode/)
  const valid = {rows:[{employeeCode:'E1',employeePostId:'EMP',adminUnitCode:'D1'}],total:1}
  instance.selectorLoaders.employeeSelector = query => {
    assert.equal(query.pageSize, 20)
    return valid
  }
  assert.equal(await load({pageSize:20}), valid)
}

main().catch(error => { console.error(error); process.exitCode = 1 })
