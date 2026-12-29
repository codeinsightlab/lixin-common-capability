"""V2 model and runtime contracts, using a local fixture for the target's API bindings."""
import copy
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from jinja2 import Environment, FileSystemLoader, StrictUndefined

ROOT = Path(__file__).resolve().parents[1]
FIX = ROOT / 'tests/fixtures/ui'
sys.path.insert(0, str(ROOT))
sys.path.insert(0, str(ROOT/'tests'))
import catalog
import cli
import frontend
from test_contract import configured_sdk


class FrontendTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.env = Environment(loader=FileSystemLoader(ROOT/'templates'), undefined=StrictUndefined,
                              trim_blocks=True, lstrip_blocks=True, keep_trailing_newline=True)
        cls.document = cli.read(FIX/'Issue.java', configured_sdk()['jar'])
        cls.contract = catalog.load('OAPI_IM', 'TRANSACTION_DOC', configured_sdk())
        cls.document.update(json.loads((FIX/'bindings.json').read_text()),
                            apiPath=cls.document['path'], writeContracts={'create': {}})
        cli.validate(cls.document, cls.contract)

    def setUp(self):
        self.d = copy.deepcopy(self.document)
        self.fields = {(f['area'], f['name']): f for f in self.d['fields']}
        self.item = self.fields['editLine', 'itemNo']
        self.stock = self.item['picker']

    def render(self):
        cli.validate(self.d, self.contract)
        return frontend.render(self.d, self.env)

    def run_module(self, name):
        files = self.render()
        payload = {'/index.vue': files['index'], '/model.js': files['model'],
                   '/business.js': files['business'], '/sample-issue.js': files['api']}
        subprocess.run(['node', '--experimental-vm-modules', FIX/name], input=json.dumps(payload),
                       text=True, check=True)

    def test_picking_is_opt_in_per_operation(self):
        self.assertNotIn('picking:', self.render()['model'])
        op = next(o for o in self.d['ops'] if o['value'] == 'create')
        op.update(lineTools=['workOrder'], quantityField='businessQty', warehouseField='')
        self.assertIn('picking: { tools: ["workOrder"]', self.render()['model'])
        op['warehouseField'] = 'unknown'
        with self.assertRaisesRegex(ValueError, 'warehouseField'):
            self.render()
        op.update(warehouseField='', quantityField='itemNo')
        with self.assertRaisesRegex(ValueError, 'quantityField'):
            self.render()

    def test_line_picker_label_is_local_to_draft(self):
        self.stock['fill'] = []
        files = self.render()
        self.assertIn('"_display_itemNo": "itemName"', files['model'])
        self.assertIn('delete row["_display_itemNo"]', files['index'])
        self.assertNotIn('delete row["itemNo"]', files['index'])

    def test_factory_name_is_explicit_readonly_header(self):
        self.assertNotIn('currentFactoryName', self.render()['model'])
        self.fields['header', 'docNo']['currentFactoryName'] = True
        self.assertIn('field: "docNo", label: "单号", currentFactoryName: true', self.render()['model'])
        self.fields['line', 'itemNo']['currentFactoryName'] = True
        with self.assertRaisesRegex(ValueError, 'currentFactoryName'):
            self.render()

    def test_print_opt_out(self):
        self.assertTrue(self.fields['header', 'docNo']['print'])
        self.assertNotIn('print: false', self.render()['model'])
        self.fields['header', 'docDate']['print'] = False
        self.fields['line', 'itemNo']['print'] = False
        model = self.render()['model']
        self.assertEqual(model.count('print: false'), 2)
        for name in ('docDate', 'itemNo'):
            self.assertRegex(model, 'field: "' + name + '",[^\n]*print: false')

    def test_area_specific_types(self):
        self.fields['header', 'docNo']['type'] = 'documentNo'
        with self.assertRaisesRegex(ValueError, 'header/doc_no'):
            self.render()
        self.fields['header', 'docNo']['type'] = 'text'
        self.fields['search', 'docNo']['required'] = True
        with self.assertRaisesRegex(ValueError, 'required'):
            self.render()

    def test_approval_buttons_only_use_declared_header_status(self):
        for key in ('confirm', 'disConfirm'):
            self.d['ops'].append(dict(self.d['ops'][0], value=key, permission=key, label=key))
        self.d['writeContracts'].update(confirm=['doc_no'], disConfirm=['doc_no'])
        model = self.render()['model']
        self.assertEqual(model.count("key === 'disConfirm' ? 'Y' : 'N'"), 1)
        for key in ('confirm', 'disConfirm'):
            self.assertIn(f"disabled: ({{ header }}) => !eligible(header.approveStatus, '{key}')", model)
        self.d['fields'].remove(self.fields['header', 'approveStatus'])
        self.assertNotIn('header.approveStatus', self.render()['model'])

    def test_purchase_picker_header_binding(self):
        field = next(f for f in self.d['fields'] if f['area'] == 'editHeader' and f['type'] == 'warehouseSelector')
        other = next(f['name'] for f in self.d['fields'] if f['area'] == 'editHeader' and f != field)
        field.update(type='supplierSelector')
        self.d['capabilities']['supplierSelector'] = dict(self.d['capabilities']['warehouseSelector'],
            fields=['supplierNo', 'supplierName', 'supplierFullName'], filters=['omRegionId'],
            valueField='supplierNo', displayField='supplierName', rowKey='supplierNo')
        field['picker'].update(source='', fixedFilters=['omRegionId=$header.' + other], valueField='', rowKey='', fields=['@columns'], fill=[])
        model = self.render()['model']
        self.assertIn('$header.' + other, model)
        self.assertIn('"selectedNameField": "supplierName"', model)
        field['picker']['fixedFilters'] = ['omRegionId=$header.unknown']
        with self.assertRaisesRegex(ValueError, '无效表头绑定'):
            self.render()

    def test_doc_type_program_and_fixed_filters(self):
        field = next(f for f in self.d['fields'] if f['area'] == 'editHeader' and f['type'] == 'warehouseSelector')
        field.update(type='docTypeSelector')
        cap = dict(self.d['capabilities']['warehouseSelector'], fields=['docTypeNo', 'docTypeName', 'docTypeFullName'],
                   valueField='docTypeNo', displayField='docTypeName', rowKey='docTypeNo', filters=['om_site_id'])
        self.d['capabilities']['docTypeSelector'] = cap
        field['picker'].update(source='', fixedFilters=['om_site_id=$factory'], valueField='', rowKey='', fields=['@columns'], fill=[])
        with self.assertRaisesRegex(ValueError, 'Document.program'):
            self.render()
        self.d['program'] = 'EXAMPLE.I02'
        model = self.render()['model']
        self.assertEqual(field['fixed'], '')
        self.assertEqual(field['fixedFilters'], {'om_site_id':'$factory'})
        self.assertIn('"documentCode": "' + self.d['code'] + '"', model)
        self.assertIn('"fieldPath": "' + field['path'] + '"', model)
        cap['filters'].append('scope_no')
        other = next(x['name'] for x in self.d['fields'] if x['area'] == 'editHeader' and x != field)
        field['picker']['fixedFilters'] = ['scope_no=$header.' + other]
        self.assertIn('"headerBindings": ["' + other + '"]', self.render()['model'])
        field['picker']['fixedFilters'] = ['scope_no=$header.unknown']
        with self.assertRaisesRegex(ValueError, '无效表头绑定'):
            self.render()
        self.assertNotIn('$factory', model)
        field['picker']['fixedFilters'] = ['om_site_id=1']
        with self.assertRaisesRegex(ValueError, '工厂'):
            self.render()

    def test_picker_contract(self):
        for key, value in [('rowKey', 'wrong'), ('valueField', 'absent'), ('fields', []),
                           ('pageSize', 0), ('fill', ['unitCode=missing']), ('displayField', 'warehouseNoX')]:
            with self.subTest(key=key):
                original = self.stock[key]
                self.stock[key] = value
                with self.assertRaisesRegex(ValueError, 'Picker'):
                    self.render()
                self.stock[key] = original

    def test_update_only_with_readable_fields(self):
        op = next(o for o in self.d['ops'] if o['value'] == 'create')
        op.update(value='update', permission='update', label='修改')
        self.d['writeContracts'] = {'update': {}}
        self.d['fields'] = [f for f in self.d['fields'] if not f['area'].startswith('edit')]
        self.d['fields'].extend([dict(self.fields['header', 'docNo'], area='editHeader', type='input', readonly=True),
                                 self.fields['editLine', 'businessQty']])
        cli.validate(self.d, self.contract)
        page = self.render()['index']
        self.assertIn('api.update(draft)', page)
        self.assertIn('openUpdate({ header, lines })', page)
        self.assertIn('businessQty: row.businessQty',page)
        self.assertNotIn('openCreate', page)
        self.assertNotIn('api.create', page)
        self.d['fields'].remove(self.fields['line','businessQty'])
        with self.assertRaisesRegex(ValueError, 'update'):
            self.render()

    def test_generated_pager_and_selectors(self):
        self.stock.update(multiple=True, fixedFilters=['warehouseCode=W1'], hiddenFilters=['keyword'])
        self.run_module('frontend.cjs')

    def test_picker_defaults_and_override(self):
        for kind, expected, column in [
            ('employeeSelector', 'employeeCode', 'adminUnitName'),
            ('warehouseSelector', 'warehouseCode', 'warehouseName'),
            ('material', 'itemCode', 'specification'),
            ('stock', 'itemCode', 'binCode')
        ]:
            with self.subTest(kind=kind):
                f = copy.deepcopy(self.item)
                item = kind in ('stock', 'material')
                f['type'] = 'itemSelector' if item else kind
                p = f['picker']
                p['source'] = kind if item else ''
                p.update(fields=['@columns'], fill=[], valueField='', rowKey='')
                cap = self.d['capabilities'][kind]
                frontend.check_picker(f, {'itemNo'},cap)
                self.assertEqual(expected, p['valueField'])
                self.assertIn(column, p['fields'])
                self.assertEqual(cap['rowKey'],p['rowKey'])
                p.update(valueField=column, fields=[column,cap['rowKey']])
                frontend.check_picker(f, {'itemNo'},cap)
                self.assertEqual(column,p['valueField'])
        self.stock.update(fields=['@columns'],valueField='',splitItem=True,lotFilter=True,showAvailable=True)
        self.d['capabilities']['stock']['fields'].append('availableQty')
        self.render()
        self.assertIn('availableQty',self.stock['fields'])
        for key in ('splitItem','lotFilter','showAvailable'):
            self.assertTrue(frontend.selector(self.item)['props'][key])

    def test_unsupported_capabilities(self):
        for attrs in (dict(keywordOnly=True,splitItem=True),dict(typeOptions=['A=类型']),dict(source='unknown'),
                      dict(source='/made/up'),dict(categoryOptions=['A=分类'])):
            with self.subTest(attrs=attrs), self.assertRaises(ValueError):
                f=copy.deepcopy(self.item)
                f['picker'].update(attrs)
                frontend.check_field(f, {'itemNo'}, self.d['capabilities'])
        for attrs in (dict(dictType='../foo'),dict(optionSource='missing'),
                      dict(dictType='sys_yes_no',options=['Y=是']),
                      dict(dictType='sys_yes_no',optionSource='unit'),
                      dict(optionSource='mesUnit', kind='BigDecimal')):
            with self.subTest(attrs=attrs), self.assertRaises(ValueError):
                f = dict(self.fields['search', 'approveStatus'],type='select',**attrs)
                frontend.check_field(f,set(),self.d['capabilities'])
        self.d['ops'][0]['saveLabel']='不适用'
        with self.assertRaisesRegex(ValueError,'saveLabel'):
            self.render()

    def test_option_adapters_and_selector_passthrough(self):
        self.fields['search', 'approveStatus'].update(type='select',dictType='sys_yes_no')
        self.fields['editLine', 'businessUnitNo'].update(type='select',optionSource='unit')
        self.fields['editHeader', 'employeeNo']['placeholder']='选择员工'
        self.d['ops'][-1].update(saveLabel='提交',continueLabel='提交并新增')
        page=self.render()['index']
        for slot in ('history','lineTools','editLineTools'):
            self.assertIn(f'<slot name="{slot}"',page)
        self.run_module('options.cjs')

    def test_public_stock_guards_and_explicit_value(self):
        names={'itemNo','warehouseNo','businessUnitNo','lotNo','storageSpacesNo','itemFeatureNo'}
        cap=self.d['capabilities']['stock']
        for attrs in (dict(showAvailable=True),dict(pageSize=101),dict(rowKey='itemCode'),
                      dict(fixedFilters=['plantCode=OTHER']),dict(fields=['stockId','itemCode','availableQty'])):
            with self.subTest(attrs=attrs), self.assertRaises(ValueError):
                f=copy.deepcopy(self.item)
                f['picker'].update(attrs)
                frontend.check_picker(f,names,cap)
        self.item.update(path='stock_in_detail.lot_no', name='lotNo')
        self.stock.update(fill=[],fixedFilters=['warehouseCode=WH1'],pageSize=37,valueField='')
        with self.assertRaisesRegex(ValueError,'valueField'):
            frontend.check_picker(self.item,names,cap)
        self.stock['valueField']='lotCode'
        frontend.check_picker(self.item,names,cap)
        output=frontend.selector(self.item)['props']
        self.assertEqual('stockId',output['rowKey'])
        self.assertEqual('WH1',output['fixedFilters']['warehouseCode'])
        self.assertEqual(37,output['pageSize'])

    def test_item_selector_requires_source(self):
        self.stock['source'] = ''
        with self.assertRaisesRegex(ValueError, 'Picker.source'):
            self.render()

    def test_explicit_source_requires_registration(self):
        self.stock['source']='alternate'
        with self.assertRaisesRegex(ValueError,'未登记'):
            self.render()
        cap=dict(self.d['capabilities']['stock'])
        cap['itemSource']='stock'
        cap['import']='@/inventory'
        cap['export']='loadBalance'
        self.d['capabilities']['alternate']=cap
        files=self.render()
        self.assertIn('loadBalance as ',files['index'])
        self.assertNotIn('loadStock',files['index'])
        self.assertNotIn('@/inventory',files['business'])

    def test_undeclared_selector_fails_before_render(self):
        del self.d['capabilities']['stock']
        with self.assertRaisesRegex(ValueError,'未登记'):
            self.render()

    def test_defaults_and_explicit_binding_are_equivalent(self):
        default=self.render()
        self.stock.update(rowKey='stockId',valueField='itemCode')
        self.assertEqual(default,self.render())

    def test_extension_is_parsed_not_executed(self):
        with tempfile.TemporaryDirectory() as tmp:
            js=Path(tmp)/'business.js'
            js.write_text("import demo from './demo'; throw new Error('must not run'); export function configure() {}")
            frontend.verify_extension(js)
            for invalid in ('// export function configure() {}','export const configure=1','invalid js ...'):
                js.write_text(invalid)
                with self.assertRaisesRegex(ValueError,'configure'):
                    frontend.verify_extension(js)

    def test_document_actions(self):
        for key in ('print', 'void', 'disConfirm', 'update', 'confirm', 'delete'):
            self.d['ops'].append(dict(self.d['ops'][0], value=key, permission=key, label=key,
                                       templateName='单据模板' if key == 'print' else '', detailField=''))
        self.d['fields'].extend([
            dict(self.fields['header', 'docNo'], area='updateHeader', type='input', readonly=True),
            dict(self.fields['editLine', 'businessQty'], area='updateLine')
        ])
        self.d['writeContracts'].update(update={}, confirm=['doc_no'], disConfirm=['doc_no'],
                                        delete=['doc_no'], void=['doc_no'])
        cli.validate(self.d, self.contract)
        files = self.render()
        self.assertEqual(files['index'].count('<erp-document '), 1)
        self.assertNotIn('<erp-edit', files['index'])
        self.assertEqual(files['model'].count('field: "businessQty"'), 1)
        subprocess.run(['node', '--experimental-vm-modules', '-e', """
const assert = require('node:assert/strict')
const vm = require('node:vm')
const files = JSON.parse(require('node:fs').readFileSync(0, 'utf8'))
const stub = values => new vm.SyntheticModule(Object.keys(values), function() {
  for (const key in values) this.setExport(key, values[key])
})
async function main() {
  const row = { docNo: 'D1' }
  const record = { header: { ...row, other: 2 }, lines: [{ businessQty: 0, itemNo: 'A' }] }
  const calls = [], printed = []
  let canEdit = true, status = 'success'
  const modules = {
    './model': new vm.SourceTextModule(files.model),
    './business': new vm.SourceTextModule(files.business),
    '@/utils/permission': stub({ checkPermi: ([acl]) => canEdit && acl === 'mes:wm:sample-issue:update' }),
    '@/utils/factory': stub({ factoryState: {} }),
    '@/store': stub({ default: { getters: { name: 'user' } } }),
    '@/api/mes/wm/sample-issue': new vm.SourceTextModule(files.api),
    '@/api/test/selector': stub({ loadEmployees: null, loadWarehouses: null, loadStock: null }),
    '@/components/ErpDocumentV2/printDocument': stub({ printDocument: args => printed.push(args) }),
    '@/utils/request': stub({ default: request => {
      assert.equal(request.method, 'post')
      assert.equal(request.erpDocument, true)
      const key = request.url.split('/').pop()
      calls.push([key, request.data])
      if (key === 'print') assert.equal(request.headers.repeatSubmit, false)
      if (['create','update'].includes(key)) assert.equal(request.erpSave, true)
      return { data: key === 'print' ? record : { status } }
    } })
  }
  const page = new vm.SourceTextModule(files.index.split('<script>')[1].split('</script>')[0])
  await page.link(name => name.endsWith('.vue') ? stub({ default: {} }) : modules[name])
  await page.evaluate()
  const component = page.namespace.default
  let closed = 0, refreshed = 0, created, updated
  const detail = { row, record, close() { closed++ } }
  const instance = {
    ...component.methods, scope: 'A', $nextTick() {}, $message: { success() {} },
    $refs: {
      list: { $refs: { detail }, refresh() { refreshed++ }, search() { refreshed++ } },
      document: Object.assign(detail, {
        open(draft, mode) { if (mode === 'add') created = draft; else if (mode === 'edit') updated = draft },
        reset(draft) { created = draft }
      })
    }
  }
  Object.assign(instance, component.data.call(instance))
  const list = instance.list
  const actions = [...list.toolbarActions, ...list.detail.actions]
  assert.deepEqual(actions.map(a => a.key), ['create','update','delete','confirm','disConfirm','void','print'])
  for (const action of actions) {
    assert.equal(action.permission, 'mes:wm:sample-issue:' + action.key)
    assert.ok(action.icon)
  }
  assert.equal(instance.edit.savePermission, actions[0].permission)
  assert.equal(instance.updateEdit.savePermission, actions[1].permission)
  assert.equal(instance.updateEdit.showContinue, false)
  assert.equal(instance.edit.showContinue, undefined)
  const ctx = { row, ...record, refresh() { refreshed++ } }
  actions[0].action()
  created.header.employeeNo = 'E1'
  await instance.save(created)
  await instance.saved({}, true)
  assert.equal(created.header.employeeNo, 'E1') // Document owns reset
  assert.deepEqual(instance.edit.newHeader(), {})
  actions[1].action(ctx)
  assert.equal(closed, 0)
  assert.deepEqual(updated, { header: row, lines: [{ businessQty: 0 }] })
  updated.lines[0].businessQty = 3
  assert.equal(record.lines[0].businessQty, 0)
  canEdit = false
  assert.equal((await instance.saveUpdate(updated)).status, 'failed')
  canEdit = true
  await instance.saveUpdate(updated)
  assert.deepEqual(calls, [['create', { header: { employeeNo: 'E1' }, lines: [] }], ['update', updated]])
  for (const action of actions.slice(2, 6)) {
    assert.ok(action.confirm)
    await action.action(ctx)
    assert.deepEqual(calls.at(-1), [action.key, row])
  }
  assert.equal(closed, 1)
  assert.equal(refreshed, 5)
  status = 'unknown'
  await assert.rejects(actions[5].action(ctx), /核对/)
  assert.equal(refreshed, 5)
  assert.equal(list.detail.busy, false)
  await actions[6].action(ctx)
  assert.deepEqual(calls.at(-1), ['print', row])
  assert.equal(printed[0].templateName, '单据模板')
  assert.equal(printed[0].detailField, 'lines')
  assert.equal(printed[0].username, 'user')
  assert.equal(printed[0].record, record)
  assert.equal(printed[0].detail, list.detail)
  const pending = actions[6].action(ctx)
  instance.scope = 'B'
  await pending
  assert.equal(printed.length, 1)
  assert.equal(printed[0].isCurrent(), false)
  assert.equal(list.detail.busy, false)
}
main().catch(error => { console.error(error); process.exitCode = 1 })
"""], input=json.dumps(files), text=True, check=True)
