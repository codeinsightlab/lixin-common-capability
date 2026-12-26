"""Offline generator regression. Only the temporary Java directory is writable by the test."""
import importlib.util
from pathlib import Path
import re
import sys
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('generator', Path(__file__).with_name('generate-e10-gateways.py'))
generator = importlib.util.module_from_spec(spec)
spec.loader.exec_module(generator)


class ManualMappingTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.java = Path(temp.name)
        original_java = generator.JAVA
        redirect = patch.object(generator, 'JAVA', self.java)
        redirect.start()
        self.addCleanup(redirect.stop)
        self.files = []
        for name in ('TransferDoc', 'TransactionDoc'):
            rel = Path('response/im') / (name + 'ReadResponseData' + name + 'D.java')
            target = self.java / rel
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes((original_java / rel).read_bytes())
            self.files.append(target)
        self.generate()

    def generate(self, *args):
        with patch.object(sys, 'argv', ['generator', '--group', 'OAPI_IM', *args]):
            generator.main()

    def test_protect_and_release(self):
        for file in self.files:
            self.assertIn('@E10ManualMapping(', file.read_text())
            file.write_text(file.read_text() + '// handwritten\n')
        self.generate('--check')
        self.generate()
        for file in self.files:
            self.assertTrue(file.read_text().endswith('// handwritten\n'))
        file = self.files[0]
        file.write_text(re.sub(r'@E10ManualMapping\("[a-f0-9]+"\)', '', file.read_text()))
        with self.assertRaisesRegex(SystemExit, 'Generated source differs'):
            self.generate('--check')
        self.generate()
        self.assertNotIn('handwritten', file.read_text())
        self.assertIn('text("sn_collect_qty")', file.read_text())
        self.assertIn('numberText("sn_collect_qty")', self.files[1].read_text())

    def test_drift_stops_before_writes(self):
        untouched = self.java / 'response/im/TransferDocReadResponseData.java'
        untouched.write_text('manual fixture')
        original = generator.IntegrationContracts.outputs

        def changed(model):
            result = original(model)
            key = self.files[0].relative_to(self.java).as_posix()
            result[key] += '// changed contract'
            return result

        with patch.object(generator.IntegrationContracts, 'outputs', changed):
            for args in [(), ('--check',)]:
                with self.assertRaisesRegex(SystemExit, 'review generated contract'):
                    self.generate(*args)
        self.assertEqual('manual fixture', untouched.read_text())

    def test_stale_manual_file_is_never_deleted(self):
        stale = self.files[0].with_name('RemovedModel.java')
        stale.write_text(generator.HEADER + '@E10ManualMapping\nclass RemovedModel {}')
        with self.assertRaisesRegex(SystemExit, 'review removal'):
            self.generate()
        self.assertTrue(stale.exists())


if __name__ == '__main__':
    unittest.main()
