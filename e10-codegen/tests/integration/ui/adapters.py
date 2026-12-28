"""Exercise generated selector/option bindings with the real target API modules and mock HTTP."""
from pathlib import Path
import os,json,sys,subprocess,copy
base=Path(__file__).resolve().parent
sys.path.insert(0,str(base.parents[2]))
import cli,project,frontend,catalog
cfg=Path(os.environ['E10_CODEGEN_CONFIG']).resolve()
conf,sdk,back,ui,env,_=project.load(cfg)
issue=next(x for x in conf['documents'] if x['code']=='Issue')
d=cli.read(cfg.parent/conf.get('definitions','.')/project.definition_path(conf,issue),sdk["jar"],project.group_package(conf['backend'],issue))
d.update(capabilities=conf['capabilities'],apiPath=d['path'],writeContracts=cli.write_contracts(d,issue))
project.layout(d,issue,conf['backend'],conf['frontend'])
cli.validate(d,catalog.load(d['group'],d['object'],sdk))
def render(doc):
    frontend.validate(doc)
    project.verify_capabilities(doc,back,ui)
    files=frontend.render(doc,env)
    return {k+('.vue' if k=='index' else '.js'):v for k,v in files.items()}
i=render(d)
m=copy.deepcopy(d)
m['fields']=[f for f in m['fields'] if f['type'] not in ('employeeSelector','warehouseSelector')]
next(f for f in m['fields'] if f['type']=='stockSelector').update(type='materialSelector')
next(f for f in m['fields'] if f['type']=='materialSelector')['picker'].update(fill=[],fields=['@columns'],rowKey='',valueField='',pageSize=20,allowPageSizeChange=True)
for f in d['fields']:
    if f['area']=='search' and f['path']=='approve_status':
        f.update(type='select',dictType='sys_yes_no')
    if f['label']=='单位':
        f.update(type='select',optionSource='unit')
for script,path,payload in [('public-selector-client.cjs',ui,None),('pickers.cjs',ui/'src/api/mes/erp/selector.js',dict(Issue=i,MaterialPick=render(m))),('transport.cjs',ui/'src',render(d)['index.vue'])]:
    subprocess.run(['node','--experimental-vm-modules',base/script,path],input=json.dumps(payload),text=True,check=True)
    print('PASS',script)
