// Exercise the actual dictionary and unit clients with a local transport boundary.
const assert = require('node:assert/strict')
const vm = require('node:vm')
const fs = require('node:fs')
const path = require('node:path')
const page = JSON.parse(fs.readFileSync(0,'utf8'))
const read = file => new vm.SourceTextModule(fs.readFileSync(path.join(process.argv[2],file),'utf8'))
const stub = value => new vm.SyntheticModule(['default'],function(){this.setExport('default',value)})
const calls = []
const request = stub(async ({url,method})=>{
  assert.equal(method,'get')
  calls.push(url)
  if(url==='/system/dict/data/type/sys_yes_no') return {data:[{dictValue:'Y',dictLabel:'是'}]}
  assert.equal(url,'/mes/md/unitmeasure/cache')
  return {data:[{measureCode:'EA',measureName:'件'}]}
})
async function run() {
  const units = read('store/modules/unitMeasure.js')
  await units.link(name=>{assert.equal(name,'@/utils/request');return request})
  await units.evaluate()
  const unit = units.namespace.default
  const state = unit.state()
  const store = stub({dispatch(action) {
    assert.equal(action,'unitMeasure/Load')
    return unit.actions.Load({state,commit:(key,payload)=>unit.mutations[key](state,payload)})
  }})
  const script = page.split('<script>')[1].split('</script>')[0]
  const options = script.match(/    async loadOptions\(\) \{[\s\S]*?\n    \}/)[0]
  const client = new vm.SourceTextModule(script.split('\n').filter(line=>/^import .* from '@\/api\/(system|mes\/md)\//.test(line)).join('\n')+'\nexport default {'+options+'}')
  const imports = {'@/api/system/dict/data':read('api/system/dict/data.js'),
    '@/api/mes/md/unitmeasure':read('api/mes/md/unitmeasure.js'),'@/store':store,'@/utils/request':request}
  await client.link(name=>{ assert.ok(imports[name],name); return imports[name] })
  await client.evaluate()
  const status = {field:'approveStatus'}, unitField = {field:'businessUnitNo'}
  const instance = {scope:'A',list:{searchFields:[status]},edit:{detailColumns:[unitField]}}
  await client.namespace.default.loadOptions.call(instance)
  assert.deepEqual(calls.sort(),['/mes/md/unitmeasure/cache','/system/dict/data/type/sys_yes_no'])
  assert.deepEqual(status.options,[{value:'Y',label:'是'}])
  assert.deepEqual(unitField.options,[{value:'EA',label:'件'}])
}
run().catch(err=>{console.error(err);process.exitCode=1})
