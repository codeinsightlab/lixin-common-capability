"""KTG profile integration with the real SDK and generated Java, no application startup.

Use a project config containing the Issue sample and the KTG preset. All generated
files and registers are isolated. The SDK client connects to a local stub only.
"""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
from zipfile import ZipFile

HERE = Path(__file__).resolve().parent
HOME = HERE.parents[1]
sys.path.insert(0, str(HOME))
import project


def exercise(config, root):
    settings, sdk, backend, frontend, _, _ = project.load(config)
    issue = next(d for d in settings['documents'] if d['code'] == 'Issue')
    definitions = project.external(config.parent, settings.get('definitions', '.'))
    source = (definitions / issue.get('definition', 'Issue.java')).read_text()
    actions = ('confirm', 'disConfirm', 'delete')
    extra = ''.join(f',\n        @Op(value="{op}", permission="{op}", label="{op}")' for op in actions)
    if 'label="新增")' not in source:
        raise RuntimeError('Expected the Issue sample with create enabled')
    (root/'Issue.java').write_text(source.replace('label="新增")', 'label="新增")' + extra))
    shutil.copyfile(HERE/'IssueEdit.java', root/'IssueEdit.java')
    issue.pop('definition', None)
    issue['writeContracts'].update({op:['doc_no'] for op in actions})
    update = dict(code='IssueEdit', module='wm', group='OAPI_IM', object='TRANSACTION_DOC',
                  writeContracts=dict(update=['doc_no','stock_in_detail.seq','stock_in_detail.business_qty']))
    settings.update(sdk=sdk, definitions='.', documents=[issue,update])
    settings['backend']['root'] = str(backend)
    settings['frontend']['root'] = str(frontend)
    if settings.get('templates'):
        settings['templates'] = str(project.external(config.parent, settings['templates']))
    local = root/'test.json'
    local.write_text(json.dumps(settings, ensure_ascii=False))
    out = root/'output'
    subprocess.run([sys.executable,'-B', HOME/'codegen', 'generate', '-c',local, '-o',out], check=True)
    jars = root/'lib'
    jars.mkdir()
    back = settings['backend']
    with ZipFile(backend/back['bootArchive']) as archive:
        for item in archive.namelist():
            if item.startswith('BOOT-INF/lib/') and item.endswith('.jar') and 'capability-digiwin-e10-' not in item:
                (jars/Path(item).name).write_bytes(archive.read(item))
    classes = root/'classes'
    classes.mkdir()
    cp = os.pathsep.join([str(classes), sdk['jar'], *sdk['classpath'],
                          *(str(project.external(backend,p)) for p in back.get('classpath',[])), str(jars/'*')])
    subprocess.run([os.getenv('JAVAC','javac'), '-proc:none','-encoding','UTF-8','-d',classes,
                    '-cp',cp, *sorted(out.rglob('*.java')), HERE/'Loop.java'],check=True)
    subprocess.run([os.getenv('JAVA','java'),'-ea','-cp',cp,'Loop'],check=True,timeout=30)


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as tmp:
        exercise(Path(os.environ['E10_CODEGEN_CONFIG']).resolve(), Path(tmp).resolve())
