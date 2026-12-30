"""Independent offline E10 CLI tests. No target project checkout or running app required."""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

HOME = Path(os.environ.get('E10_CODEGEN_HOME', Path(__file__).resolve().parents[1]))


class ProjectTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.cwd = Path(work.name).resolve()
        self.directory = self.cwd/'outside'
        shutil.copytree(HOME/'examples/independent', self.directory)
        self.project = self.directory/'project.json'
        self.settings = json.loads(self.project.read_text())
        self.doc = self.directory/'Transactions.java'
        self.backend = self.directory/'server'
        self.frontend = self.directory/'client/app'
        self.service = self.backend/'src/main/java/demo/erp/inventory/generated/transactions/TransactionsService.java'
        self.controller = self.backend/'src/main/java/demo/web/inventory/TransactionsController.java'
        self.vo = self.backend/'src/main/java/demo/output/TransactionsVO.java'
        self.entry = self.frontend/'src/screens/stock/history/index.vue'
        self.model = self.frontend/'src/models/transactions.js'
        self.extension = self.entry.with_name('business.js')

    def invoke(self, action, *args, success=True):
        proc = subprocess.run([sys.executable, '-B', HOME/'codegen', action, '-c', self.project, *args],
                              cwd=self.cwd, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        self.assertEqual(proc.returncode == 0, success, proc.stdout[-2500:])
        return proc.stdout

    def snapshot(self):
        return {f:f.read_bytes() for root in [self.backend, self.frontend]
                for f in root.rglob('*') if f.is_file()}

    def add_field(self):
        self.doc.write_text(self.doc.read_text().replace(
            '@Field(area="list", path="doc_date"',
            '@Field(area="list", path="employee_no", label="经办人员", type="text"),\n'
            '        @Field(area="list", path="doc_date"'))

    def test_isolated_init_is_executable_and_closed(self):
        out = self.directory/'trial'
        original = self.doc.read_bytes()
        self.invoke('init','-o',str(out))
        self.assertEqual(original,self.doc.read_bytes())
        self.invoke('init','-o',str(out),success=False)
        self.assertIn('请先声明 @Field', self.invoke('generate','-o',str(out),success=False))
        self.assertFalse(list(out.rglob('TransactionsService.java')))
        self.settings['documents'][0]['contractFields'] = True
        self.project.write_text(json.dumps(self.settings))
        self.invoke('generate','-o',str(out))
        self.invoke('check','-o',str(out))
        service = next(out.rglob('TransactionsService.java')).read_text()
        business = next(out.rglob('TransactionsBusiness.java')).read_text()
        self.assertIn('business.scopeKey()',service)
        self.assertNotIn('erpPlantCode',service)
        self.assertIn('尚未实现访问授权',business)
        self.assertIn('尚未授权 create',business)

    def test_grouped_annotations_and_external_capabilities(self):
        self.settings.pop('documents')
        b=self.settings['backend']
        b.pop('packages')
        b['groupByOapi']=True
        self.settings['capabilities']='capabilities.json'
        self.project.write_text(json.dumps(self.settings))
        self.assertEqual(json.loads(self.invoke('list')),[])
        self.assertIn('capabilities.json',self.invoke('validate','--side','frontend',success=False))
        (self.directory/'capabilities.json').write_text('{}')
        self.assertEqual(json.loads(self.invoke('list')),[])
        self.invoke('init','--code','Transactions','--source','OAPI_IM','TRANSACTION_DOC','inventory')
        folder=self.directory/'oapi_im/transactions'
        draft=folder/'Transactions.java'
        self.assertIn('package demo.erp.oapi_im.transactions;',draft.read_text())
        self.assertEqual([p.name for p in folder.iterdir()],['Transactions.java'])
        draft.write_text('package demo.erp.oapi_im.transactions;\n'+self.doc.read_text())
        (folder/'TransactionsService.java').write_text('// not a definition')
        self.assertEqual(json.loads(self.invoke('list')),[dict(code='Transactions',title='交易查询')])
        self.invoke('generate')
        self.invoke('check')
        self.assertIn('保护已有定义',self.invoke('init','--code','Transactions','--source','OAPI_IM','TRANSACTION_DOC','inventory',success=False))
        (self.directory/'capabilities.json').write_text('{"unused":{}}')
        self.assertIn('capabilities',self.invoke('check',success=False))

    def test_direct_paths_preview_and_determinism(self):
        before = self.snapshot()
        self.invoke('validate')
        self.assertIn('TransactionsController.java', self.invoke('preview'))
        self.assertEqual(self.snapshot(), before)
        self.invoke('generate')
        self.assertIn('package demo.web.inventory;', self.controller.read_text())
        self.assertIn('@access.allowed', self.controller.read_text())
        self.assertIn('/v1/transactions', self.controller.read_text())
        self.assertIn('/v1/transactions/query', (self.frontend/'src/network/reports/transactions.js').read_text())
        self.assertIn('@/ui/document/List.vue', self.entry.read_text())
        after = self.snapshot()
        self.assertEqual(len(after)-len(before), 9)
        for file in set(after)-set(before):
            if file.suffix != '.json':
                for token in ('com.ktg.', 'ktg-mes', '@ss.', '/mes/erp/', '@/utils/', '@/components/ErpDocumentV2'):
                    self.assertNotIn(token, file.read_text())
        self.invoke('generate')
        self.invoke('check')
        self.assertEqual(after, self.snapshot())

    def test_regenerate_add_remove_field_keep_extension(self):
        original = self.doc.read_text()
        self.invoke('generate')
        edited = self.extension.read_text()+'\n// local business\n'
        self.extension.write_text(edited)
        self.add_field()
        self.invoke('generate')
        self.assertIn('employeeNo', self.vo.read_text())
        self.assertIn('getEmployeeNo()', self.service.read_text())
        self.assertIn('employeeNo', self.model.read_text())
        self.assertIn('经办人员', self.model.read_text())
        self.assertEqual(edited,self.extension.read_text())
        self.doc.write_text(original)
        self.invoke('generate')
        for file in [self.vo, self.service, self.model]:
            self.assertNotIn('employeeNo', file.read_text())
        self.assertEqual(edited,self.extension.read_text())

    def test_once_and_reference(self):
        self.settings['mode']='ONCE'
        self.project.write_text(json.dumps(self.settings))
        self.invoke('generate')
        for f in [self.service,self.controller,self.entry]:
            f.write_text(f.read_text()+'\n// changed\n')
        expected = self.snapshot()
        self.add_field()
        self.assertIn('ONCE',self.invoke('generate'))
        self.invoke('check')
        self.invoke('generate','-o','reference')
        self.assertIn('employeeNo',next((self.cwd/'reference').rglob('TransactionsVO.java')).read_text())
        self.assertEqual(expected,self.snapshot())
        self.settings['mode']='REGENERATE'
        self.project.write_text(json.dumps(self.settings))
        self.invoke('generate',success=False)
        self.assertEqual(expected,self.snapshot())

    def test_side_plans_and_manual_lifecycle(self):
        manifest=self.backend/'.e10-codegen/Transactions.json'
        self.invoke('generate','--side','backend','--skip-business')
        self.assertFalse(self.entry.exists())
        self.assertIn('--skip-business',self.invoke('generate','--side','frontend','--skip-business',success=False))
        self.invoke('generate','--side','frontend')
        self.invoke('check')
        original=json.loads(manifest.read_text())
        self.add_field()
        self.invoke('validate','--side','backend')
        self.assertNotIn('--- '+str(self.model),self.invoke('preview','--side','backend'))
        self.invoke('generate','--side','backend')
        self.invoke('check','--side','backend')
        changed=json.loads(manifest.read_text())
        self.assertEqual(original['inputs']['frontend'],changed['inputs']['frontend'])
        self.assertNotEqual(original['inputs']['backend'],changed['inputs']['backend'])
        for k,v in original['files'].items():
            if k.startswith('frontend/'):
                self.assertEqual(changed['files'][k],v)
        self.assertNotIn('employeeNo',self.model.read_text())
        self.invoke('check','--side','frontend',success=False)
        self.invoke('generate','--side','frontend')
        self.assertIn('employeeNo',self.model.read_text())
        self.invoke('check')
        self.extension.unlink()
        before=self.snapshot()
        self.invoke('check','--side','backend')
        self.assertIn('人工文件缺失',self.invoke('generate',success=False))
        self.assertEqual(before,self.snapshot())

    def test_unselected_and_owned_templates_never_loaded(self):
        self.invoke('generate')
        custom=self.directory/'templates'
        for name in ['backend/Service.java.j2','frontend/business.js.j2']:
            path=custom/name
            path.parent.mkdir(exist_ok=True)
            path.write_text('{% broken %}')
        self.extension.write_text('export function configure() {}')
        self.invoke('check','--side','frontend','--code','Transactions')
        self.invoke('generate','--side','frontend','--code','Transactions','--code','Missing',success=False)
        self.invoke('validate','--side','backend',success=False)
        (custom/'backend/Service.java.j2').unlink()
        self.invoke('check')
        self.extension.unlink()
        self.assertIn('人工文件缺失',self.invoke('generate',success=False))

    def test_skip_requires_valid_extension(self):
        self.extension.parent.mkdir(parents=True,exist_ok=True)
        self.extension.write_text('export const configure = 4')
        self.assertIn('configure',self.invoke('generate','--skip-business',success=False))
        self.extension.write_text('export function configure() {}')
        self.invoke('generate','--skip-business')
        self.assertEqual(self.extension.read_text(),'export function configure() {}')

    def test_bilateral_conflict(self):
        self.invoke('generate')
        self.add_field()
        for file in [self.model,self.service]:
            original=file.read_bytes()
            file.write_bytes(original+b'\n// human\n')
            expected = self.snapshot()
            self.assertIn(file.name,self.invoke('generate',success=False))
            self.assertEqual(expected,self.snapshot())
            file.write_bytes(original)

    def test_partial_project_override(self):
        self.invoke('generate')
        override=self.directory/'templates/frontend'
        override.mkdir()
        template=override/'model.js.j2'
        template.write_text('{{ unbound }}')
        before = self.snapshot()
        self.assertIn('unbound',self.invoke('generate',success=False))
        self.assertEqual(before,self.snapshot())
        template.write_text('// reviewed\n'+(HOME/'templates/frontend/model.js.j2').read_text())
        self.invoke('check',success=False)
        self.invoke('generate')
        self.assertTrue(self.model.read_text().startswith('// reviewed'))

if __name__ == '__main__':
    unittest.main()
