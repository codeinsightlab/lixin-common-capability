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
    source = (definitions / project.definition_path(settings, issue)).read_text()
    grouped = settings['backend'].get('groupByOapi', False)
    actions = ('confirm', 'disConfirm', 'delete', 'void')
    if '@Op(value="void"' not in source:
        extra = ''.join(f',\n        @Op(value="{op}", permission="{op}", label="{op}")' for op in actions)
        if 'label="新增")' not in source:
            raise RuntimeError('Expected the Issue sample with create enabled')
        extra += ',\n        @Op(value="update", permission="update", label="修改"),'
        extra += '\n        @Op(value="print", permission="print", label="打印", templateName="回环模板")'
        source = source.replace('label="新增")', 'label="新增")' + extra)
        source = source.replace('fields={', '''fields={
        @Field(area="line", path="stock_in_detail.seq", label="序号", type="number"),
        @Field(area="updateHeader", path="doc_no", label="单号", type="input", readonly=true),
        @Field(area="updateLine", path="stock_in_detail.seq", label="序号", type="number", readonly=true),
        @Field(area="updateLine", path="stock_in_detail.business_qty", label="数量", type="number", required=true),''')
    issue.pop('definition', None)
    issue['writeContracts'].update({op:['doc_no'] for op in actions})
    update = dict(code='IssueEdit', module='wm', group='OAPI_IM', object='TRANSACTION_DOC',
                  writeContracts=dict(update=['doc_no','stock_in_detail.seq','stock_in_detail.business_qty']))
    issue['writeContracts'].update(update['writeContracts'])
    loop = (HERE/'Loop.java').read_text()
    if grouped:
        shutil.copyfile(definitions/'Schema.java',root/'Schema.java')
    for doc, text in [(issue,source),(update,(HERE/'IssueEdit.java').read_text())]:
        dest = root / project.definition_path(settings,doc)
        dest.parent.mkdir(parents=True,exist_ok=True)
        if grouped:
            package = project.group_package(settings['backend'],doc)
            if doc is update:
                text = 'package '+package+';\n'+text.replace('import erp.Schema.', 'import '+settings['backend']['basePackage']+'.Schema.')
            loop = loop.replace('com.ktg.mes.wm.generated.'+doc['code'].lower()+'.*', package+'.*')
        dest.write_text(text)
    (root/'Loop.java').write_text(loop)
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
                    '-cp',cp, *sorted(out.rglob('*.java')), root/'Loop.java'],check=True)
    subprocess.run([os.getenv('JAVA','java'),'-ea','-cp',cp,'Loop'],check=True,timeout=30)


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as tmp:
        exercise(Path(os.environ['E10_CODEGEN_CONFIG']).resolve(), Path(tmp).resolve())
