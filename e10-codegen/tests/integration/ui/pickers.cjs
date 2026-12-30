
const fs = require('node:fs')
const vm = require('node:vm')
const assert = require('node:assert/strict')
const samples = JSON.parse(fs.readFileSync(0, 'utf8'))
const calls = []
const rows = {
  employees: { employeePostId:'P1', employeeCode:'E1', employeeName:'A', adminUnitCode:'D1', adminUnitName:'D' },
  warehouses: { warehouseId:'W1', warehouseCode:'WH1', warehouseName:'Warehouse', warehouseType:'1' },
  stock: { stockId:'S1', itemName:'Item', specification:'Spec', warehouseName:'Warehouse', unitName:'件', itemCode:'M1', warehouseCode:'WH1', unitCode:'EA', lotCode:'L1', binCode:'B1', featureCode:'F1' },
  materials: { itemId:'I1', itemCode:'M1', itemName:'Item', specification:'Spec', unitName:'EA' }
}
const client = new vm.SourceTextModule(fs.readFileSync(process.argv[2], 'utf8'))
const transport = new vm.SyntheticModule(['default'], function(){
  this.setExport('default', async req => {
    calls.push(req)
    const row = rows[req.url.split('/').pop()]
    assert.ok(row)
    return {data: {rows:[row], total:73}}
  })
})
async function mount(files) {
  const page = new vm.SourceTextModule(files['index.vue'].split('<script>')[1].split('</script>')[0])
  await page.link(name => {
    if(name === '@/api/mes/erp/selector') return client
    if(name === '@/api/system/dict/data') return new vm.SourceTextModule('export function getDicts(){throw Error("unexpected dictionary request")}')
    if(name === '@/utils/request') return transport
    if(name === './model' || name === './business') return new vm.SourceTextModule(files[name.slice(2)+'.js'])
    if(name === '@/utils/permission') return new vm.SourceTextModule('export function checkPermi(){return true}')
    if(name === '@/components/ErpDocumentV2/printDocument') return new vm.SourceTextModule('export function printDocument(){}')
    if(name === './api' || name.endsWith('sample-issue')) return new vm.SourceTextModule('export function pager(){ return async () => {} }')
    if(name === '@/utils/factory') return new vm.SourceTextModule('export const factoryState = {}')
    if(name === '@/store' || name.endsWith('.vue')) return new vm.SourceTextModule('export default {}')
    throw Error(name)
  })
  await page.evaluate()
  const component = page.namespace.default
  const instance = {...component.methods, $set(row, field, value){row[field]=value}}
  Object.assign(instance, component.data.call(instance))
  return [...instance.edit.headerFields, ...instance.edit.detailColumns].filter(f=>f.selector)
}
async function test() {
  const issue = await mount(samples.Issue)
  const material = await mount(samples.MaterialPick)

  assert.equal(issue.length,4)
  assert.ok(issue.some(f=>f.field==='docTypeNo'))
  assert.equal(material.length,1)
  for(const [field,route,key,value,filters,size] of [
    ['employeeNo','employees','employeePostId','employeeCode',{keyword:'E',adminUnitCode:'D1'},20],
    ['limitWarehouseNo','warehouses','warehouseId','warehouseCode',{warehouseType:'1'},20],
    ['itemNo','stock','stockId','itemCode',{warehouseCode:'WH1',lotCode:'L1',binCode:'B1',featureCode:'F1'},10],
    ['itemNo','materials','itemId','itemCode',{itemTypeId:'T1',itemName:'Item'},20]
  ]) {
    const f = (route === 'materials' ? material : issue).find(f=>f.field===field)
    assert.equal(f.selector.rowKey,key)
    assert.equal(f.valueField,value)
    assert.equal(f.selector.pageSize,size)
    assert.equal(f.selector.allowPageSizeChange,route!=='stock')
    const result = await f.selector.load({filters:{...filters,plant:'forged',pageSize:999},pageNum:2,pageSize:size,context:{ignored:true}})
    assert.equal(result.total,73)
    assert.equal(result.rows[0],rows[route])
    const call = calls.at(-1)
    assert.equal(call.url,'/mes/erp/selector/'+route)
    assert.equal(call.method,'get')
    assert.deepEqual(call.params,{...filters,pageNum:2,pageSize:size})
    if(route==='stock') {
      assert.equal(f.displayField,'_display_itemNo')
      assert.deepEqual(f.copyLine(rows.stock), {itemNo:'M1',_display_itemNo:'Item',itemSpec:'Spec',
        warehouseNo:'WH1',businessUnitNo:'EA',businessUnitName:'件',lotNo:'L1',storageSpacesNo:'B1',itemFeatureNo:'F1'})
    } else if(route==='employees' || route==='warehouses') {
      const draft={}
      f.onChange(rows[route][value],draft,rows[route])
      if(route==='employees') assert.equal(f.selectedNameField,'employeeName')
      assert.deepEqual(draft,route==='employees'?{departmentNo:'D1'}:{limitWarehouseName:'Warehouse'})
    }
  }
  assert.equal(calls.length,4)
  console.log('PASS generated four picker integrations and real client boundaries')
}
test().catch(error => {console.error(error);process.exitCode=1})
