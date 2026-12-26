"""Build isolated generated pages with the sibling project's Vue CLI and run Chrome."""
from pathlib import Path
import argparse
import os
import shutil
import subprocess
import tempfile

here = Path(__file__).resolve().parent
p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--ui', type=Path, required=True)
p.add_argument('--examples', type=Path, required=True)
p.add_argument('--screens', type=Path, required=True)
p.add_argument('--full', action='store_true', help='also build entire project copy before fixture')
p.add_argument('--tsc', required=True)
args = p.parse_args()
ui = args.ui.resolve()
with tempfile.TemporaryDirectory() as tmp:
    cwd = Path(tmp)
    for name in ['vue.config.js','package.json','babel.config.js']:
        shutil.copy(ui/name,cwd/name)
    for folder in ['src','public','scripts']:
        shutil.copytree(ui/folder,cwd/folder)
    (cwd/'node_modules').symlink_to(ui/'node_modules')
    for code in ['WorkOrder','Issue']:
        root = args.examples/code/'frontend/src'
        if not root.is_dir(): raise ValueError(f"Missing generated files {root}")
        for f in root.rglob('*'):
            if f.is_file():
                dest = cwd/'src'/f.relative_to(root)
                if dest.exists():
                    raise ValueError(f'Existing file {dest}')
                dest.parent.mkdir(exist_ok=True,parents=True)
                shutil.copy(f,dest)
    models=[str(f) for f in (cwd/'src/views').glob('mes/*/sample-*/model.js')]
    if len(models)!=2: raise ValueError(models)
    import json
    tsconfig = cwd/'tsconfig.verify.json'
    tsconfig.write_text(json.dumps(dict(compilerOptions=dict(noEmit=True,allowJs=True,checkJs=True,types=[],strictNullChecks=True,target='ES2018',paths={'@/*':[str(cwd/'src/*')]}),files=models)))
    subprocess.run(['node',args.tsc,'-p',tsconfig],check=True)
    print('PASS TypeScript',len(models))
    def build():
        result = subprocess.run(['node','scripts/run-vue-cli-node22.cjs','build'],cwd=cwd, stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
        print(result.stdout[-2500:] if result.returncode else result.stdout[-240:])
        result.check_returncode()
    if args.full:
        build()
    # Keep actual API modules and business.js. Replace only the shared HTTP transport.
    (cwd/'public/index.html').write_text('<!doctype html><html lang="zh-CN"><meta charset="utf-8"><body><div id="app"></div></body></html>')
    for source,target in [('entry.js','main.js'),('mock.js','utils/request.js')]:
        shutil.copy(here/source,cwd/'src'/target)
    for file,code in [('store/index.js',"export default {getters:{name:'test'}}"),
                      ('utils/factory.js',"export const factoryState={factoryId:'F1'}"),
                      ('utils/permission.js',"export const checkPermi = keys => !keys.some(k => location.search.includes('deny') && !k.endsWith(':query'))")]:
        (cwd/'src'/file).write_text(code)
    build()
    env = dict(os.environ)
    subprocess.run(['node',here/'browser.cjs',cwd/'dist',args.screens.resolve()],env=env,check=True)
