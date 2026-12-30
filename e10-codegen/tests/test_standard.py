"""Contract and project guards formerly spread over test_modes, contract, flows and delegation."""
from copy import deepcopy
import json
from pathlib import Path
import sys
import unittest
from tempfile import TemporaryDirectory
import jinja2

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT))
from test_contract import configured_sdk
import cli,backend,catalog,project


class StandardTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        doc=cli.read(ROOT/'tests/fixtures/ui/Issue.java',configured_sdk()['jar'])
        cls.sdk=catalog.load(doc['group'],doc['object'],configured_sdk())
        doc.update(json.loads((ROOT/'tests/fixtures/ui/bindings.json').read_text()),
                   apiPath=doc['path'],writeContracts={'create':['doc_type_no','om_site_id','stock_in_detail.item_no']})
        doc.update(packages={key:'demo.docs' for key in project.KINDS})
        cls.doc=doc

    def setUp(self):
        self.d=deepcopy(self.doc)

    def check(self):
        cli.validate(self.d,self.sdk)
        return backend.model(self.d,self.sdk)

    def test_read_projection_includes_matching_create_fields(self):
        fields = self.check()['fields']
        for area, names in [('header', ('employeeNo', 'departmentNo', 'limitWarehouseNo')),
                            ('line', ('lotNo', 'itemFeatureNo', 'storageSpacesNo'))]:
            projected = [f['name'] for f in fields[area]]
            self.assertEqual(len(set(projected)), len(projected))
            self.assertTrue(set(names) <= set(projected))
        self.assertNotIn('approveStatus', [f['name'] for f in fields['editHeader']])

    def test_write_contract_single_source(self):
        d=dict(ops=[dict(value='confirm', requiredInputs=['doc_no'])])
        self.assertEqual(cli.write_contracts(d,{}),{'confirm':['doc_no']})
        with self.assertRaisesRegex(ValueError,'重复声明'):
            cli.write_contracts(d,dict(writeContracts={'confirm':['doc_no']}))
        for key in ('print','query','read'):
            d['ops'][0]['value']=key
            with self.assertRaisesRegex(ValueError,'不接受'):
                cli.write_contracts(d,{})

    def test_grouped_sources(self):
        doc = dict(code='Issue', group='OAPI_IM')
        b = dict(groupByOapi=True, basePackage='demo.erp.generated')
        location = project.group_package(b, doc)
        paths = project.layout(self.d, doc, b, dict(imports={}, viewsDirectory='src/views/erp'), location)
        self.assertEqual(str(paths['Controller']), 'src/main/java/demo/erp/generated/oapi_im/issue/IssueController.java')
        self.assertEqual(str(paths['api']), 'src/views/erp/oapi_im/issue/api.js')
        self.assertEqual(self.d['imports']['api'], './api')
        self.assertEqual(location[1], 'oapi_im/issue/Issue.java')
        with self.assertRaises(ValueError):
            project.group_package(b, dict(doc, group='../escape'))

    def test_print_uses_detail_by_default_and_has_no_write_path(self):
        self.d['ops']=self.d['ops'][:2]
        self.d['fields']=[f for f in self.d['fields'] if not f['area'].startswith('edit')]
        op=dict(self.d['ops'][1],value='print',permission='print',label='打印')
        self.d['ops'].append(op)
        self.check()
        self.assertEqual(self.d['title'],op['templateName'])
        op['templateName']='示例单'
        self.assertFalse(self.check()['writes'])
        self.assertEqual(('PRINT','','lines'),(op['mode'],op['method'],op['detailField']))
        for name in ['constructor','__proto__','prototype','username','toString','docNo','line.rows','a-b']:
            op['detailField']=name
            with self.subTest(name=name),self.assertRaisesRegex(ValueError,'detailField'): self.check()
        op['detailField']='list_1'
        self.check()
        op['permission']='read'
        with self.assertRaisesRegex(ValueError,'权限'): self.check()
        self.d['ops'].pop()
        self.d['ops'][0]['detailField']='list_1'
        with self.assertRaisesRegex(ValueError,'打印配置'): self.check()

    def test_void_requires_independent_contract_and_real_sdk_binding(self):
        op=dict(self.d['ops'][1],value='void',permission='void',label='作废')
        self.d['ops'].append(op)
        self.check()
        self.d['writeContracts']['void']=['doc_no']
        model=self.check()
        action=model['writes'][-1]
        self.assertEqual(('voidOperation','beforeVoid','Action'),(action['method'],action['hook'],action['dto']))
        for invalid in ([],['doc_no','extra'],['unknown']):
            self.d['writeContracts']['void']=invalid
            with self.assertRaisesRegex(ValueError,'void'): self.check()
        self.d['writeContracts']['void']=['doc_no']
        sdk=deepcopy(self.sdk)
        sdk['operations'].pop('voidOperation')
        cli.validate(self.d,sdk)
        self.assertEqual('作废',backend.model(self.d,sdk)['missingOps'][0]['missing'])
        sdk['operations']['voidOperation']=dict(self.sdk['operations']['voidOperation'],blocked='invalid')
        with self.assertRaisesRegex(ValueError,'未绑定'): cli.validate(self.d,sdk)

    def test_missing_operations_keep_endpoints_without_guessing_sdk_types(self):
        import frontend
        env=jinja2.Environment(loader=jinja2.FileSystemLoader(ROOT/'templates'),undefined=jinja2.StrictUndefined)
        for key,label in catalog.LABELS.items():
            with self.subTest(operation=key):
                self.setUp()
                sdk=deepcopy(self.sdk)
                method='voidOperation' if key=='void' else key
                sdk['operations'].pop(method,None)
                if key not in ('query','read','create'):
                    self.d['ops'].append(dict(self.d['ops'][1],value=key,permission=key,label=label))
                cli.validate(self.d,sdk)
                code=backend.render(self.d,sdk,env)
                self.assertIn('@PostMapping("/'+key+'")',code['Controller'])
                self.assertIn("hasPermi('"+self.d['permission']+":"+key+"')",code['Controller'])
                self.assertIn('throw new ServiceException("OAPI '+label+'缺失（Issue.'+key+'）")',code['Service'])
                self.assertNotIn('Gateway.class).'+method+'(',code['Service'])
                self.assertNotIn('business.before'+backend.upper(key)+'(',code['Service'])
                page=frontend.render(self.d,env)
                self.assertIn('/'+key+"'",page['api'])
                if key=='update':
                    self.assertIn('return api.update({ docNo: row.docNo })',page['index'])
                    self.assertNotIn('updateEdit',page['index'])
                if key=='create':
                    self.assertIn('return api.create({})',page['index'])
                    self.assertNotIn('newHeader',page['index'])
                if key=='read':
                    self.assertIn('无法核验原单',code['Service'])

    def test_missing_operation_is_not_an_escape_for_typos(self):
        self.d['ops'].append(dict(self.d['ops'][1],value='udpate',permission='modify'))
        with self.assertRaisesRegex(ValueError,'不支持的标准操作'):
            self.check()

    def test_dual_edit_uses_distinct_fields(self):
        self.d['ops'].append(dict(self.d['ops'][2],value='update',permission='modify',label='修改'))
        self.d['writeContracts']['update']=['doc_no','stock_in_detail.business_qty']
        with self.assertRaisesRegex(ValueError,'update'): self.check()
        identity=dict(next(f for f in self.d['fields'] if f['area']=='header' and f['path']=='doc_no'),
                      area='updateHeader',type='input',readonly=True)
        qty=dict(next(f for f in self.d['fields'] if f['area']=='editLine' and f['path']=='stock_in_detail.business_qty'),
                 area='updateLine')
        self.d['fields'].extend([identity,qty])
        create,update=self.check()['edits']
        self.assertEqual(['docNo'],[f['name'] for f in update['header']])
        self.assertEqual(['businessQty'],[f['name'] for f in update['lines']])
        self.assertIn('itemNo',[f['name'] for f in create['lines']])
        self.assertNotIn('lineChecks', update)
        identity['readonly']=False
        with self.assertRaisesRegex(ValueError,'服务端字段'): self.check()
        identity['readonly']=True
        qty['path']='stock_in_detail.item_no'
        with self.assertRaisesRegex(ValueError,'字段不存在'): self.check()

    def test_missing_create_keeps_update_area_and_first_editor_ref(self):
        import frontend
        self.d['ops'].append(dict(self.d['ops'][2], value='update', permission='modify'))
        self.d['writeContracts']['update'] = ['doc_no','stock_in_detail.business_qty']
        fields = {f['path']:f for f in self.d['fields']}
        self.d['fields'].extend([
            dict(fields['doc_no'], area='updateHeader', type='input', readonly=True),
            dict(fields['stock_in_detail.business_qty'], area='updateLine')])
        sdk = deepcopy(self.sdk)
        del sdk['operations']['create']
        cli.validate(self.d, sdk)
        before = deepcopy(self.d)
        java = backend.model(self.d, sdk)
        page = frontend.model(self.d)
        self.assertEqual('Update', java['edit']['dtoPrefix'])
        self.assertEqual(['update'], list(page['editors']))
        self.assertEqual('edit', page['editors']['update']['ref'])
        self.assertEqual('updateLine', page['editors']['update']['line'])
        self.assertEqual(self.d, before)

    def test_shared_permission_and_read_only_projections(self):
        import frontend
        self.d['permission'] = 'erp:oapi_im:issue'
        self.d['ops'][2]['permission'] = 'add'
        cli.validate(self.d, self.sdk)
        before = deepcopy(self.d)
        java = backend.model(self.d, self.sdk)
        page = frontend.model(self.d)
        self.assertEqual('erp:oapi_im:issue:add', java['edit']['permission'])
        self.assertEqual(java['edit']['permission'], page['ops']['create']['acl'])
        editors = deepcopy(page['editors'])
        frontend.document_fields(page['fields'], page['editors'])
        self.assertEqual(page['editors'], editors)
        self.assertEqual(self.d, before)

    def test_update_only_new_or_legacy_areas(self):
        self.d.update(cli.read(ROOT/'tests/integration/IssueEdit.java',configured_sdk()['jar']))
        self.d['writeContracts']={'update':['doc_no','stock_in_detail.seq']}
        for f in self.d['fields']:
            f['area']=f['area'].replace('edit','update')
        self.d['fields'].append(dict(self.d['fields'][-1],area='editLine'))
        with self.assertRaisesRegex(ValueError,'混用'): self.check()
        self.d['fields'].pop()
        self.assertEqual('update',self.check()['edit']['key'])
        self.assertEqual('update',self.check()['edit']['key'])

    def test_standard_only(self):
        self.assertEqual(self.check()['edit']['key'],'create')
        self.assertEqual(self.d['ops'][2]['method'],'beforeCreate')

    def test_explicit_standard(self):
        for op in self.d['ops']:
            op['implementation']='STANDARD'
        self.check()

    def test_modes(self):
        for mode in ['BUSINESS','Other']:
            for op in self.d['ops']:
                op['implementation']=mode
                with self.assertRaisesRegex(ValueError,'STANDARD'):
                    self.check()
                op['implementation']=''

    def test_hooks(self):
        self.d['ops'][0]['hook']='scopedQuery'
        with self.assertRaises(ValueError): self.check()

    def test_db_custom_read_write_blocked(self):
        for src in ['DB','CUSTOM']:
            for op in self.d['ops']:
                op.update(hook='validName',source=src)
                with self.assertRaisesRegex(ValueError,'STANDARD'): self.check()
                op.update(hook='',source='SDK')

    def test_optional_write_contract(self):
        del self.d['writeContracts']['create']
        self.assertEqual('create', self.check()['edit']['key'])

    def test_auto_fields_and_frontend_boundary(self):
        self.d.update(site='', identity='', order='', kind='', fields=[], writeContracts={}, contractFields=True)
        self.check()
        self.assertEqual('doc_no', self.d['identity'])
        self.assertIn('public java.lang.String scopeKey()', backend.signatures(self.d))
        self.assertTrue(self.d['extraLists']['line'])
        self.d['contractFields'] = False
        self.d['fields'][0]['type']='unsupportedWidget'
        cli.validate(self.d,self.sdk,'backend')
        with self.assertRaisesRegex(ValueError,'unsupportedWidget'):
            cli.validate(self.d,self.sdk)


    def test_incomplete_write(self):
        for fields in ([],['doc_type_no'],['om_site_id'],['om_site_id','doc_type_no','invented']):
            self.d['writeContracts']['create']=fields
            with self.assertRaises(ValueError): self.check()

    def test_unavailable_operation(self):
        for key in ('records','voidOperation','recheck'):
            self.d['ops'][2]['value']=key
            with self.assertRaises(ValueError): self.check()

    def test_read_only_no_placeholder(self):
        self.d['ops']=self.d['ops'][:2]
        self.d['fields']=[f for f in self.d['fields'] if not f['area'].startswith('edit')]
        self.assertFalse(self.check()['writes'])

    def test_empty_detail(self):
        self.d['fields']=[f for f in self.d['fields'] if f['area']!='header']
        with self.assertRaises(ValueError): self.check()

    def test_business_scope_keeps_detail_guard(self):
        self.d['ops'][0]['implementation']='BUSINESS_SCOPE'
        with self.assertRaises(ValueError):
            self.check()
        self.d['ops']=self.d['ops'][:2]
        self.d['fields']=[f for f in self.d['fields'] if not f['area'].startswith('edit')]
        self.d.update(kind='',writeContracts={})
        self.check()
        env=jinja2.Environment(loader=jinja2.FileSystemLoader(ROOT/'templates'),undefined=jinja2.StrictUndefined)
        code=backend.render(self.d,self.sdk,env)
        self.assertIn('business.scopeFilters()',code['Service'])
        self.assertNotIn('checkRows',code['Service']+code['Business'])
        self.assertIn('!plant.equals(data.getOmSiteId())',code['Service'])
        self.assertNotIn('throw',code['Business'])
        self.assertIn('erpPlantCode()',code['Business'])
        for site in ('om_region_id','doc_no','missing'):
            self.d['site']=site
            with self.assertRaises(ValueError):
                self.check()

    def test_explicit_create_type_does_not_limit_query(self):
        self.d['kind']=''
        field=deepcopy(next(f for f in self.d['fields'] if f['area']=='editHeader'))
        field.update(path='doc_type_no',label='单别',type='input',required=True,readonly=False)
        self.d['fields'].append(field)
        self.check()
        env=jinja2.Environment(loader=jinja2.FileSystemLoader(ROOT/'templates'),undefined=jinja2.StrictUndefined)
        service=backend.render(self.d,self.sdk,env)['Service']
        self.assertIn('request.setDocTypeNo(input.header.docTypeNo)',service)
        self.assertNotIn('condition(filters, "doc_type_no"',service)
        field['required']=False
        self.check()

    def test_scope_and_identity(self):
        for k,v in [('kind',''),('site','om_region_id'),('identity','plant_name'),('order','missing desc'),('title','待确认')]:
            self.setUp()
            self.d[k]=v
            with self.subTest(k=k),self.assertRaises(ValueError): self.check()

    def test_unknown_field_or_wrong_area(self):
        for f in self.d['fields']:
            old=f['path']
            f['path']='not_a_field'
            with self.assertRaises(ValueError): self.check()
            f['path']=old

    def test_independent_permissions(self):
        self.d['ops'][2]['permission']='read'
        with self.assertRaises(ValueError): self.check()

    def test_missing_capability(self):
        self.d['capabilities'].pop('stock')
        with self.assertRaises(ValueError): self.check()

    def test_missing_capability_files(self):
        self.check()
        for cap in self.d['capabilities'].values():
            cap['clientFile']='missing.js'
        with TemporaryDirectory() as tmp, self.assertRaises(FileNotFoundError):
            project.verify_capabilities(self.d,Path(tmp).resolve(),Path(tmp).resolve())

    def test_deterministic_backend(self):
        self.check()
        env=jinja2.Environment(loader=jinja2.FileSystemLoader(ROOT/'templates'),undefined=jinja2.StrictUndefined)
        result=backend.render(self.d,self.sdk,env)
        self.assertEqual(result,backend.render(self.d,self.sdk,env))
        self.assertNotIn('throw',result['Business'])
        self.assertIn('beforeCreate',result['Business'])

    def test_list_identity_uses_exact_search_only(self):
        env=jinja2.Environment(loader=jinja2.FileSystemLoader(ROOT/'templates'),undefined=jinja2.StrictUndefined)
        self.check()
        fuzzy=backend.render(self.d,self.sdk,env)['Service']
        self.assertNotIn('visible(',fuzzy)
        self.assertNotIn('query(check)',fuzzy)
        self.assertNotIn('String identity = row.getDocNo()',fuzzy)
        self.assertIn('condition(filters, "doc_no", "like", input.docNo + "%");',fuzzy)
        self.assertNotIn('expectedIdentity',fuzzy)
        field=next(f for f in self.d['fields'] if f['area']=='search' and f['path']==self.d['identity'])
        field['operator']='eq'
        self.check()
        exact=backend.render(self.d,self.sdk,env)['Service']
        self.assertIn('condition(filters, "doc_no", "=", input.docNo.toString())',exact)
        self.assertNotIn('expectedIdentity',exact)

    def test_missing_template_and_parameter(self):
        self.check()
        with self.assertRaises(jinja2.TemplateNotFound):
            backend.render(self.d,self.sdk,jinja2.Environment(loader=jinja2.DictLoader({})))
        with self.assertRaises(jinja2.UndefinedError):
            backend.render(self.d,self.sdk,jinja2.Environment(loader=jinja2.DictLoader(
                {'backend/Controller.java.j2':'{{ missing }}'}),undefined=jinja2.StrictUndefined))
