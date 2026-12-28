// Exercise the generated modules unmodified, with an isolated request import.
const assert = require('node:assert/strict')
const vm = require('node:vm')
const files = JSON.parse(require('node:fs').readFileSync(0, 'utf8'))
const source = suffix => files[Object.keys(files).find(path => path.endsWith(suffix))]

async function main() {
  const queue = []
  const request = new vm.SyntheticModule(['default'], function() {
    this.setExport('default', ({ url, method, data }) => {
      assert.equal(url, '/mes/wm/sample-issue/query')
      assert.equal(method, 'post')
      const next = queue.shift()
      assert.equal(data.pageNum, next.page)
      return { data: next.result }
    })
  })
  const api = new vm.SourceTextModule(source('/sample-issue.js'))
  await api.link(name => {
    assert.equal(name, '@/utils/request')
    return request
  })
  await api.evaluate()
  const load = api.namespace.pager()
  function fetch(page, scope, total, filters = {}, pageSize = 20) {
    queue.push({ page, result: { scope, rows: [], total } })
    return load({ pageNum: page, pageSize, filters })
  }
  assert.equal((await fetch(1, 'A', 79)).total, 79)
  assert.equal((await fetch(2, 'A', null)).total, 79)
  function recount(scope, total, filters, size) {
    const current = fetch(3, scope, null, filters, size)
    queue.push({ page: 1, result: { scope, rows: [], total } })
    return current
  }
  assert.equal((await recount('B', 80)).total, 80)
  assert.equal((await recount('B', 81, { docNo: 'X' })).total, 81)
  assert.equal((await recount('B', 82, { docNo: 'X' }, 10)).total, 82)
  await assert.rejects(fetch(1, 'B', null), /总数/)
  assert.equal(queue.length, 0)

  const model = new vm.SourceTextModule(source('/model.js'))
  await model.link(() => { throw new Error('unexpected import') })
  await model.evaluate()
  const picker = model.namespace.picker({})
  assert.equal(picker.pageSize, 10)
  assert.equal(picker.allowPageSizeChange, false)
  assert.deepEqual(picker.fixedFilters, { warehouseCode: 'W1' })
  assert.deepEqual(picker.hiddenFilters, ['keyword'])
  const line = model.namespace.makeLine({ itemCode: 'M1', lotCode: 'L1' })
  assert.equal(line.itemNo, 'M1')
  assert.equal(line.lotNo, 'L1')
  const edit = model.namespace.documentModel({ $set(row, k, v) { row[k] = v } }).add
  const employee = edit.headerFields.find(field => field.type === 'employeeSelector')
  const header = {}
  employee.onChange('E1', header, { adminUnitCode: 'D1' })
  assert.equal(header.departmentNo, 'D1')
}

main().catch(error => { console.error(error); process.exitCode = 1 })
