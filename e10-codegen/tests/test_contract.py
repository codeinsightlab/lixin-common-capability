import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import json
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import catalog


def configured_sdk():
    config = Path(os.environ['E10_CODEGEN_CONFIG']).resolve()
    sdk = json.loads(config.read_text(encoding='utf-8'))['sdk']
    def resolve(path):
        return config.parent / Path(os.path.expandvars(path)).expanduser()
    for key in ('jar', 'index'):
        if sdk.get(key):
            sdk[key] = resolve(sdk[key])
    sdk['classpath'] = [resolve(path) for path in sdk['classpath']]
    return sdk


class CatalogTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sdk = configured_sdk()
        cls.mo = catalog.load('OAPI_MO', 'e10.oapi.wo.list.data.query.get', cls.sdk)
        cls.issue = catalog.load('OAPI_IM', 'OAPI_IM_TRANSACTION_DOC', cls.sdk)
        cls.arrival = catalog.load('OAPI_PO', 'PURCHASE_ARRIVAL', cls.sdk)

    def test_operation_signatures(self):
        query = self.mo['operations']['query']
        self.assertEqual('OAPI_MO_MO', self.mo['type'])
        self.assertEqual('E10QueryRequest', query['request'].split('.')[-1])
        self.assertEqual('MoQueryRow', query['response'].split('.')[-1])
        self.assertEqual('Boolean', query['outputs']['is_emergency']['kind'])
        self.assertEqual('docNo', query['outputs']['doc_no']['name'])
        self.assertEqual('单号', query['outputs']['doc_no']['description'])
        self.assertNotIn('wo_product_info_seq', query['outputs'])  # Visible=False
        read = self.mo['operations']['read']
        self.assertEqual('String', read['outputs']['doc_date']['kind'])
        self.assertIn('Date', read['outputs']['doc_date']['typeSource'])
        self.assertEqual('BigDecimal', read['outputs']['wo_detail.required_qty']['kind'])
        self.assertEqual('PurchaseArrivalDisConfirmRequest',
                         self.arrival['operations']['disConfirm']['request'].split('.')[-1])
        self.assertNotIn('om_site_id', self.arrival['operations']['query']['outputs'])
        quantity = self.arrival['operations']['read']['outputs']['arrival_data_detail.accept_deviation_inventory_unit_qty']
        self.assertTrue(quantity['manualMapping'])
        self.assertEqual(('String', 'ManualMapping'), (quantity['kind'], quantity['typeSource']))

    def test_distinct_contracts(self):
        read = self.issue['operations']['read']['outputs']
        create = self.issue['operations']['create']['inputs']
        self.assertEqual('List<TransactionDocCreateDetail>', create['stock_in_detail']['kind'])
        self.assertEqual(create['stock_in_detail']['child'], create['stock_in_detail.business_qty']['owner'])
        self.assertNotEqual(create['stock_in_detail']['child'], read['stock_in_detail']['child'])
        self.assertIn('stock_in_detail.stock_in_sd.unit_cost', read)
        self.assertNotIn('stock_in_detail.stock_in_sd.unit_cost', create)
        self.assertEqual('ManualMapping', read['stock_in_detail.sn_collect_qty']['typeSource'])
        self.assertTrue(read['stock_in_detail.sn_collect_qty']['manualMapping'])
        self.assertEqual('default.String', create['stock_in_detail.item_feature_no']['typeSource'])

    def test_missing_or_unsupported(self):
        for module, name in [('OAPI_UNKNOWN', 'MO'), ('OAPI_MO', 'NotReal'), ('OAPI_CP', 'MDS')]:
            with self.subTest(name=name), self.assertRaises(ValueError):
                catalog.load(module, name, self.sdk)
        # No typed LocalDate or enum among current indexed scalar business properties.
        self.assertEqual('date', catalog._suggest('LocalDate', True))
        self.assertEqual('待确认', catalog._suggest('Enum', True))

    def test_mismatched_version_and_field(self):
        with self.assertRaisesRegex(ValueError, '9.9.9-test'):
            catalog.load('OAPI_MO', 'MO', dict(self.sdk, version='9.9.9-test'))
        with self.assertRaisesRegex(ValueError, 'SHA-256'):
            catalog.load('OAPI_MO', 'MO', dict(self.sdk, sha256='0' * 64))
        with self.assertRaisesRegex(ValueError, 'doc_no'):
            actual = self.mo['operations']['read']['inputs']['doc_no']
            catalog._fields(dict(service='mock', inputs=[actual]), 'inputs', [
                dict(path='', className='MoReadRequest', fields=[dict(actual, kind='BigDecimal')])])

    def test_draft_picker_suggestions_are_scoped(self):
        c = self.issue
        text = catalog.draft(c, 'Issue', 'wm')
        self.assertIn('@Op(value="void", permission="void"', text)
        self.assertIn('@Field(area="updateHeader", path="doc_no"', text)
        self.assertIn('@Field(area="updateLine", path="stock_in_detail.business_qty"', text)
        self.assertEqual(3, text.count('先核实业务来源与唯一行键'))
        field = c['operations']['create']['inputs']['employee_no']
        self.assertEqual('employeeSelector', catalog.picker_hint('create','employee_no',field))
        for change in (dict(description=''),dict(owner='Other'),dict(typeSource='default.String')):
            self.assertIsNone(catalog.picker_hint('create','employee_no',dict(field,**change)))
        self.assertIsNone(catalog.picker_hint('update','employee_no',field))
        self.assertNotRegex(text, r'(?m)^\s*@(Field|Op)\(')

    def test_stale_contract_bundle(self):
        with tempfile.TemporaryDirectory() as tmp:
            index = Path(tmp) / 'stale.zip'
            with ZipFile(index, 'w') as archive:
                archive.writestr('metadata.json', json.dumps(dict(version=self.sdk['version'], sha256='0' * 64)))
            with self.assertRaisesRegex(ValueError, '索引'):
                catalog.load('OAPI_MO', 'MO', dict(self.sdk, index=index))

    def test_return_quantity_mapping(self):
        contract = catalog.load('OAPI_PO', 'PURCHASE_RETURN', self.sdk)
        pieces = contract['operations']['query']['outputs']['pieces']
        self.assertTrue(pieces['manualMapping'])
        self.assertEqual(('String', 'ManualMapping'), (pieces['kind'], pieces['typeSource']))

    def test_draft_routing(self):
        text = catalog.draft(self.mo, 'Candidate', 'wk', path='external/page', permission='app:doc')
        self.assertIn('path="external/page"', text)
        self.assertIn('permission="app:doc"', text)

    def test_safe_draft(self):
        for model in [self.mo, self.issue, self.arrival]:
            text = catalog.draft(model, 'Candidate', 'wm')
            self.assertEqual(text, catalog.draft(model, 'Candidate', 'wm'))
            self.assertNotRegex(text, r'(?m)^\s*@(Field|Op)\(')
            self.assertIn('import com.lixin.capability.digiwin.e10.annotation.Schema.*;', text)
            self.assertIn('identity=""', text)
            self.assertIn('类型待确认', text)
            self.assertIn('path="doc_no"', text)
            with tempfile.TemporaryDirectory() as tmp:
                file = Path(tmp) / 'Candidate.java'
                file.write_text(text, encoding='utf8')
                subprocess.run([os.getenv('JAVAC', 'javac'), '-proc:none', '-encoding', 'UTF-8',
                                '-cp', str(self.sdk['jar']), '-d', tmp, file], check=True)


if __name__ == '__main__':
    unittest.main()
