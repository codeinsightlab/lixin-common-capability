// Chrome with deterministic, in-memory request fixtures. No ERP routes.
const { chromium } = require('playwright')
const fs = require('node:fs')
const http = require('node:http')
const path = require('node:path')
const assert = require('node:assert/strict')
const [dist, screens] = process.argv.slice(2)
fs.mkdirSync(screens, {recursive:true})
const server = http.createServer((req,res)=>{
  const file = path.resolve(dist, '.' + (req.url.split('?')[0] || '/').replace(/^\/$/,'/index.html'))
  if (!file.startsWith(dist+'/') || !fs.existsSync(file) || !fs.statSync(file).isFile()) return res.writeHead(404).end()
  res.setHeader('Content-Type', ({'.html':'text/html; charset=utf-8','.js':'application/javascript','.css':'text/css'})[path.extname(file)] || 'application/octet-stream')
  fs.createReadStream(file).pipe(res)
})
async function run(url) {
  const browser = await chromium.launch({channel:'chrome', headless:true})
  const page = await browser.newPage()
  const errors=[]
  page.on('pageerror', e=>errors.push(String(e)))
  page.on('console', m=>{ if(m.type()==='error') console.error(m.text().slice(0,300)) })
  page.setDefaultTimeout(6000)
  const button = name => page.locator('button:visible').filter({hasText:new RegExp('^\\s*'+name+'\\s*$')}).first()
  const click = name => button(name).click()
  const visible = sel => page.locator(sel+':visible').first()
  const shot = async name => {
    await page.waitForTimeout(400)
    await page.screenshot({path:path.join(screens,name+'.png')})
  }
  try {
    for(const [width,height] of [[1366,768],[1920,1080]]) {
      await page.setViewportSize({width,height})
      for(const code of ['WorkOrder','Issue']){
        const tag = code+'-'+width
        await page.goto(url+'/?'+tag+'#'+code)
        await button('TEST-1042').waitFor()
        await shot(tag+'-list')
        await page.locator('.btn-next').click()
        await button('TEST-1022').waitFor()
        assert.match(await page.locator('.el-pagination__total').innerText(), /42/)
        await page.locator('main .el-input__inner').first().fill('1042')
        await click('搜索')
        await button('TEST-1042').waitFor()
        await page.locator('.el-table__fixed button').first().click()
        await page.locator('.erp-detail').getByText('MAT-01').first().waitFor()
        await shot(tag+'-detail')
        await click('关闭')
        if(code==='Issue'){
          await click('新增')
          await click('保存')
          await visible('.erp-edit .el-alert').waitFor()
          for(const save of ['保存并新增','保存']){
            const edit=page.locator('.erp-edit')
            await edit.locator('.el-date-editor input').click()
            await visible('.el-picker-panel .available').click()
            const pick=async i=>{
              await edit.locator('.el-input-group__append button').nth(i).click()
              const row=visible('.erp-selector .el-table__row')
              await row.waitFor()
              if(save==='保存并新增') await shot(tag+'-'+['warehouse','employee','stock'][i])
              await row.dblclick()
              await page.locator('.erp-selector:visible').waitFor({state:'hidden'})
            }
            await pick(0)
            await pick(1)
            await click('新增明细')
            await pick(2)
            const qty=edit.locator('.el-input-number input')
            await qty.fill('3')
            await qty.press('Tab')
            if(save==='保存并新增') await shot(tag+'-edit')
            await click(save)
            await page.waitForFunction(n=>window.calls.filter(c=>c.url.endsWith('/create')).length===n,save==='保存'?2:1)
            await page.waitForTimeout(530)
            const data=await page.evaluate(()=>window.calls.filter(c=>c.url.endsWith('/create')).pop().data)
            assert.equal(data.header.departmentNo,'D1')
            assert.equal(data.header.limitWarehouseNo,'W1')
            assert.equal(data.lines[0].businessQty,3)
            assert.equal(data.lines[0].itemNo,'MAT-01')
            assert.equal(data.lines[0].lotNo,'LOT-A')
            assert.equal(data.lines[0].storageSpacesNo,'R1')
            assert.equal(data.lines[0].itemFeatureNo,'F1')
            assert.equal(data.lines[0].warehouseNo,'W1')
            assert.equal(data.lines[0].businessUnitNo,'件')
            assert.equal(data.header.employeeNo,'E1')
            assert.equal(await edit.isVisible(),save==='保存并新增')
          }
        }
        if (code==='Issue') {
          const chosen=await page.evaluate(()=>window.selections)
          assert.deepEqual(chosen.map(({key,pageSize})=>[key,pageSize]),
            Array(2).fill([['warehouses',20],['employees',20],['stock',10]]).flat())
        }
        const calls=await page.evaluate(()=>window.calls)
        assert(calls.every(c=>c.url.startsWith('/mes/erp/selector/') ? c.method==='get' : c.method==='post' && c.url.startsWith('/mes/') && !c.url.includes('/selector/')))
        console.log('PASS',tag,calls.length)
      }
    }
    await page.goto(url+'/?deny#Issue')
    await page.locator('.el-table__fixed').getByText('TEST-1042').first().waitFor()
    assert.equal(await button('新增').count()+await button('TEST-1042').count(),0)
    assert.deepEqual(errors,[])
    console.log('PASS permission')
  } catch (e) {
    console.error(errors, (await page.locator('body').innerText()).slice(-450))
    throw e
  } finally { await browser.close() }
}
server.listen(0,'127.0.0.1',()=>run('http://127.0.0.1:'+server.address().port)
  .catch(e=>{console.error(e);process.exitCode=1}).finally(()=>server.close()))
