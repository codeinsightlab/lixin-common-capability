// Load the real Vue API module. Only the request transport is simulated.
const assert = require('node:assert/strict')
const fs = require('node:fs')
const vm = require('node:vm')
const path = require('node:path')
const source = fs.readFileSync(path.resolve(process.argv[2], 'src/api/mes/erp/selector.js'),'utf8')
const api = new vm.SourceTextModule(source)
let sent
const transport = new vm.SyntheticModule(['default'],function(){
  this.setExport('default', async payload => {
    sent = payload
    return {data:{rows:[{code:'R1'}],total:2}}
  })
})
async function test(){
  await api.link(name=>{assert.equal(name,'@/utils/request');return transport})
  await api.evaluate()
  for (const [fn,route,field] of [['loadEmployees','employees','adminUnitCode'],
    ['loadWarehouses','warehouses','warehouseType'],['loadMaterials','materials','itemTypeId'],
    ['loadStock','stock','lotCode']]) {
    const query = {pageNum:2,pageSize:10,filters:{[field]:'X',keyword:'abc',factoryId:8,plant:'BAD',pageNum:1},context:{row:{}}}
    assert.deepEqual(await api.namespace[fn](query),{rows:[{code:'R1'}],total:2})
    assert.deepEqual(sent,{method:'get',erpDocument:true,url:'/mes/erp/selector/'+route,params:{[field]:'X',keyword:'abc',pageNum:2,pageSize:10}})
  }
  console.log('PASS four real GET clients, pagination and filter boundaries')
}
test().catch(e=>{console.error(e);process.exitCode=1})
