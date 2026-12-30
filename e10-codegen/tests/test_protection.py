"""File ownership and dual-target regression tests. No project checkout or ERP required."""
from contextlib import redirect_stdout
from io import StringIO
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

HOME = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(HOME))
import frontend
import project
import protect


class ProtectionTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name).resolve()
        self.roots = dict(backend=str(self.root/'java'), frontend=str(self.root/'independent/ui'))
        self.meta = dict(code='Demo', roots=self.roots, definition='original', sdk='v1', contract='a',
                         templates='default', config='json', manual=['backend/DemoBusiness.java','frontend/ext.js'])
        self.manifest = self.root/'java/.e10-codegen/Demo.json'
        self.files = {'backend/DemoBusiness.java': 'hook', 'backend/Controller.java': 'controller',
                      'backend/Service.java': 'service', 'frontend/index.vue': 'view',
                      'frontend/ext.js': 'export function configure() {}'}
        self.capture = StringIO()
        context = redirect_stdout(self.capture)
        context.__enter__()
        self.addCleanup(context.__exit__, None, None, None)

    def target(self, key):
        return protect.target_of(self.roots, key)

    def snapshot(self):
        return {p:p.read_bytes() for p in self.root.rglob('*') if p.is_file()}

    def plan(self, mode='REGENERATE', preview=False):
        batch = protect.Batch(preview)
        outputs = {key:(self.target(key), source) for key, source in self.files.items()}
        batch.plan(self.manifest, outputs, self.meta, mode, lambda r: setattr(self, 'retained', r))
        return batch

    def publish(self, mode='REGENERATE'):
        self.plan(mode).finish('generate')
        return self.snapshot()

    def test_portable_manifest_keeps_target_identity(self):
        self.publish()
        def generate():
            batch=protect.Batch()
            outputs={key:(self.target(key), text) for key,text in self.files.items()}
            batch.plan(self.manifest, outputs, self.meta, 'REGENERATE', lambda _: None, portable=True)
            batch.finish('generate')
        generate()
        self.assertEqual(json.loads(self.manifest.read_text())['roots'], {'backend':'.','frontend':'../independent/ui'})
        generate()
        self.roots['frontend']=str(self.root/'different')
        with self.assertRaisesRegex(ValueError,'归属'):
            generate()

    def test_legacy_partial_preserves_ownership_and_inputs(self):
        self.publish()
        old=json.loads(self.manifest.read_text())
        outputs={k:(self.target(k),v+' changed') for k,v in self.files.items() if k.startswith('frontend/')}
        meta=dict(code='Demo', roots=self.roots, manual=['frontend/ext.js'], inputs={'frontend':{'definition':'new'}})
        batch=protect.Batch()
        batch.plan(self.manifest,outputs,meta,'REGENERATE',lambda _:None,side='frontend')
        batch.finish('generate')
        new=json.loads(self.manifest.read_text())
        self.assertEqual(new['inputs']['backend']['definition'],'original')
        self.assertEqual(new['manual'],old['manual'])
        for k,v in old['files'].items():
            if k.startswith('backend/'):
                self.assertEqual(v,new['files'][k])
        self.assertEqual(set(new['files']),set(old['files']))

    def test_deterministic_preview_and_hashes(self):
        self.plan(preview=True).finish('preview')
        self.assertIn('+controller', self.capture.getvalue())
        self.assertEqual([], list(self.root.iterdir()))
        before = self.publish()
        manifest = json.loads(before[self.manifest])
        for key, value in self.meta.items():
            self.assertEqual(value, manifest[key])
        for key, text in self.files.items():
            entry = manifest['files'][key]
            self.assertEqual(protect.digest(text.encode()), entry['sha256'])
            self.assertEqual('manual' if key in self.meta['manual'] else 'auto', entry['policy'])
        self.files = dict(reversed(list(self.files.items())))
        self.assertEqual({}, self.plan().changes)
        self.assertEqual(before, self.publish())

    def test_new_field_and_removed_field(self):
        before = self.publish()
        self.files.update({'frontend/index.vue':'view + supplier', 'backend/Service.java':'service + supplier'})
        self.files['backend/VO.java'] = 'supplier'
        after = self.publish()
        for path in ('frontend/index.vue','backend/Service.java','backend/VO.java'):
            self.assertIn(b'supplier', after[self.target(path)])
            self.files[path] = 'without field'
        updated = self.publish()
        for key in self.meta['manual']:
            self.assertEqual(before[self.target(key)], updated[self.target(key)])
        self.assertNotIn(b'supplier', updated[self.target('backend/VO.java')])
        self.plan().finish('check')

    def test_conflicting_auto_stops_whole_batch_in_both_directions(self):
        self.publish()
        for edited, update in [('frontend/index.vue','backend/Service.java'),
                               ('backend/Controller.java','frontend/index.vue')]:
            self.target(edited).write_text('manual')
            self.files[update] += ' next'
            before = self.snapshot()
            with self.assertRaisesRegex(ValueError, Path(edited).name):
                self.publish()
            self.assertEqual(before, self.snapshot())
            self.target(edited).write_text(self.files[edited])
        self.manifest.unlink()
        with self.assertRaisesRegex(ValueError, 'Controller.java'):
            self.publish()

    def test_second_document_conflict_blocks_first(self):
        batch = self.plan()
        foreign = self.target('frontend/foreign.vue')
        foreign.parent.mkdir(parents=True)
        foreign.write_text('foreign')
        batch.plan(self.manifest.with_name('Other.json'), {'frontend/foreign.vue':(foreign,'replace')},
                   dict(self.meta,code='Other'), 'REGENERATE', lambda _: None)
        with self.assertRaisesRegex(ValueError, 'foreign.vue'):
            batch.finish('generate')
        self.assertEqual({foreign:b'foreign'},self.snapshot())

    def test_manual_paths_and_repeat_preserved(self):
        manual = self.target('frontend/ext.js')
        manual.parent.mkdir(parents=True)
        manual.write_text('export function configure() { /* user */ }')
        self.publish()
        java = self.target('backend/DemoBusiness.java')
        java.write_text('manual extension')
        self.files['frontend/ext.js']='new template'
        self.files['backend/DemoBusiness.java']='new template'
        self.publish()
        self.assertIn(b'user', self.retained['frontend/ext.js'])
        self.assertEqual(b'manual extension', self.retained['backend/DemoBusiness.java'])
        self.assertEqual('manual extension', java.read_text())
        self.assertIn('user', manual.read_text())
        del self.files['backend/DemoBusiness.java']
        self.publish()
        self.assertEqual(b'manual extension', self.retained['backend/DemoBusiness.java'])
        manual.unlink()
        with self.assertRaisesRegex(ValueError,'人工文件缺失'):
            self.publish()

    def test_inputs_and_stale_ownership(self):
        before = self.publish()
        for key in ('definition','contract','sdk','config','templates'):
            with patch.dict(self.meta, {key:'next'}), self.assertRaisesRegex(ValueError, 'preview'):
                self.plan().finish('check')
            self.assertIn(key, self.capture.getvalue())
        with patch.dict(self.meta, code='Other'), self.assertRaisesRegex(ValueError, '归属'):
            self.publish()
        del self.files['frontend/index.vue']
        with self.assertRaisesRegex(ValueError, '不再生成'):
            self.publish()
        self.assertEqual(before, self.snapshot())

    def test_traversal_symlinks_and_ambiguous_destinations(self):
        (self.root/'outside').symlink_to(self.root, target_is_directory=True)
        (self.root/'link').symlink_to(self.root/'missing')
        for path in ('/unowned.js','../unowned.js','outside/file','link','bad\\path','a/../b'):
            with self.subTest(path=path), self.assertRaises(ValueError):
                protect.safe(self.root, path)
        batch = self.plan()
        for key in ('frontend/index.vue','frontend/INDEX.vue','frontend/index.vue/nested'):
            with self.assertRaisesRegex(ValueError,'重复'):
                batch.claim(self.target(key))

    def test_mid_batch_rollback(self):
        before = self.publish()
        self.files.update({'backend/Service.java':'next','frontend/index.vue':'next','backend/Added.java':'new'})
        batch = self.plan()
        original = os.replace
        def fail_once(source, target):
            if target == self.manifest:
                raise OSError('injected manifest failure')
            original(source, target)
        with patch.object(os,'replace',fail_once), self.assertRaisesRegex(OSError,'injected'):
            batch.finish('generate')
        self.assertEqual(before, self.snapshot())

    def test_intervening_edit_to_unchanged_hook_blocks_publish(self):
        self.publish()
        self.files['backend/Service.java']='changed'
        batch = self.plan()
        self.target('frontend/ext.js').write_text('concurrent edit')
        before = self.snapshot()
        with self.assertRaisesRegex(ValueError, 'ext.js'):
            batch.finish('generate')
        self.assertEqual(before, self.snapshot())

    def test_once_initial_and_conversion(self):
        for initial in ['ONCE','REGENERATE']:
            with self.subTest(initial=initial):
                self.roots = {k:str(self.root/initial/k) for k in self.roots}
                self.meta['roots'] = self.roots
                self.manifest = self.target('backend/.e10-codegen/Demo.json')
                self.publish(initial)
                for key in ('backend/Controller.java','backend/Service.java','frontend/index.vue'):
                    self.target(key).write_text('manual')
                before = self.snapshot()
                after = self.publish('ONCE')
                self.assertEqual(before | {self.manifest:after[self.manifest]}, after)
                self.assertTrue(all(f['policy']=='manual' for f in json.loads(after[self.manifest])['files'].values()))
                self.files['backend/New.java'] = 'new'
                self.assertEqual(after, self.publish('ONCE'))
                self.plan('ONCE').finish('check')
                self.assertIn('ONCE 人工维护', self.capture.getvalue())
                with self.assertRaisesRegex(ValueError,'转回'):
                    self.publish()
                del self.files['backend/New.java']

    def test_frontend_hook_signature(self):
        hook = self.root/'custom.js'
        hook.write_text("import {a} from './business'\nexport function configure(list) { a(list) }")
        frontend.verify_extension(hook)
        for text in ['// export function configure() {}', 'export const configure = 3']:
            hook.write_text(text)
            with self.assertRaisesRegex(ValueError, 'configure'):
                frontend.verify_extension(hook)

    def test_java_hook_signature_and_visibility(self):
        key = 'backend/DemoBusiness.java'
        method = 'public void beforeConfirm(String request) {}'
        source = 'package probe; public class DemoBusiness { ' + method + ' }'
        outputs = {key:(self.target(key),source)}
        sdk = dict(jar=str(self.root),classpath=[])
        def verify(candidate):
            project.compile_java(outputs, {key:candidate.encode()}, sdk, {}, self.root, {'public void beforeConfirm(java.lang.String)'})
        verify(source)
        for replacement in ('private void','public static void','public int'):
            candidate = source.replace('public void', replacement).replace(') {}', ') {throw new Error();}')
            with self.subTest(replacement=replacement), self.assertRaisesRegex(ValueError, 'beforeConfirm'):
                verify(candidate)
        with self.assertRaisesRegex(ValueError, 'beforeConfirm'):
            verify(source.replace(method,''))


if __name__ == '__main__':
    unittest.main()
