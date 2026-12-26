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
        doc=cli.read(ROOT/'tests/fixtures/ui/Issue.java')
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

    def test_explicit_writes_only(self):
        del self.d['writeContracts']['create']
        with self.assertRaises(ValueError): self.check()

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
        self.d['capabilities'].pop('stockSelector')
        with self.assertRaises(ValueError): self.check()

    def test_missing_capability_files(self):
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

    def test_missing_template_and_parameter(self):
        self.check()
        with self.assertRaises(jinja2.TemplateNotFound):
            backend.render(self.d,self.sdk,jinja2.Environment(loader=jinja2.DictLoader({})))
        with self.assertRaises(jinja2.UndefinedError):
            backend.render(self.d,self.sdk,jinja2.Environment(loader=jinja2.DictLoader(
                {'backend/Controller.java.j2':'{{ missing }}'}),undefined=jinja2.StrictUndefined))
