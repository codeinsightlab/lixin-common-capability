const rows = Array.from({length: 42}, (_,i) => ({
  docNo: 'TEST-' + (1042-i), docDate: '2026-10-01', itemNo: 'MAT-'+(100+i),
  approveStatus: 'N', supplierNo:'S-01'
}))
const selectors = {
  employees:{employeePostId:'EP1', employeeCode:'E1', employeeName:'测试员', adminUnitCode:'D1', adminUnitName:'仓储部'},
  warehouses:{warehouseId:'WH1', warehouseCode:'W1',warehouseName:'原料仓', warehouseType:'1'},
  materials:{itemId:'M1', itemCode:'MAT-01', itemName:'测试物料', specification:'A1', unitName:'件'},
  stock:{stockId:'S1', itemCode:'MAT-01',itemName:'测试物料',warehouseCode:'W1',warehouseName:'原料仓',
    unitCode:'件',lotCode:'LOT-A',binCode:'R1',featureCode:'F1',inventoryQty:6}
}
window.selections=[]
window.calls=[]
export default async function request({url,method,data,headers,params}) {
  const op = url.split('/').pop()
  window.calls.push(JSON.parse(JSON.stringify({url,method,data})))
  await new Promise(resolve=>setTimeout(resolve,180))
  if (url === '/mes/erp/selector/'+op && selectors[op]) {
    if(method!=='get' || params.pageNum!==1 || !params.pageSize) throw Error('selector request')
    window.selections.push({key:op,...params})
    return {data:{rows:[{...selectors[op]}],total:1}}
  }
  if ((['query','read'].includes(op)) !== !!(headers && headers.repeatSubmit===false)) throw Error('repeatSubmit')
  if (method!=='post') throw Error(method)
  if (op==='query') {
    const all=rows.filter(r=> !data.docNo || r.docNo.includes(data.docNo))
    const i=(data.pageNum-1)*data.pageSize
    return {data:{rows:all.slice(i,i+data.pageSize), total:data.pageNum===1?all.length:null,scope:'F1/test'}}
  }
  if (url.includes('/selector/')) throw Error('Unregistered HTTP route')
  const row=rows.find(r=>r.docNo===data.docNo)
  if (op==='read') return {data:{header:{...row}, lines:[{itemNo:'MAT-01',requiredQty:3,businessQty:3}]}}
  if (op==='confirm'||op==='disConfirm') row.approveStatus=op==='confirm'?'Y':'N'
  else if (op!=='create') throw Error(url)
  return {data:{status:'success',message:'模拟成功'}}
}
