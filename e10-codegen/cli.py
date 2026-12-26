"""Offline ERP document generator. Java definitions are trusted project sources."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

import protect

HOME = Path(__file__).resolve().parent
ROUTE = r'[A-Za-z0-9][A-Za-z0-9_-]*(?:/[A-Za-z0-9][A-Za-z0-9_-]*)*'
IDENT = r'[A-Za-z][A-Za-z0-9]*'


RESERVED = set('''abstract assert boolean break byte case catch char class const continue default do double
else enum extends final finally float for goto if implements import instanceof int interface long native new
package private protected public return short static strictfp super switch synchronized this throw throws
transient try void volatile while true false null'''.split())


def require(ok, message):
    if not ok:
        raise ValueError(message)


def read(path):
    javac = os.getenv('JAVAC', 'javac')
    v = subprocess.check_output([javac, '-version'], stderr=subprocess.STDOUT, text=True)
    flags = [] if 'javac 1.8.' in v else ['--release', '8']
    with tempfile.TemporaryDirectory() as dest:
        subprocess.run([javac, *flags, '-Xlint:-options','-proc:none', '-encoding', 'UTF-8', '-d', dest,
                        HOME/'Schema.java', HOME/'helpers/Definition.java', path], check=True)
        raw = subprocess.check_output([os.getenv('JAVA','java'), '-Dfile.encoding=UTF-8',
                                       '-cp', dest, 'Definition', path.stem])
    d = json.loads(raw)
    require(path.stem == d['code'], '类名、文件名、code 应一致')
    return d


def validate(d, c):
    import frontend
    require(re.fullmatch('[A-Z][A-Za-z0-9]*', d['code']) and re.fullmatch('[a-z][a-z0-9]*', d['module']),
            'code 用大驼峰，module 用小写标识符')
    require(re.fullmatch(ROUTE, d['path']), '页面路径无效')
    require(re.fullmatch(r'[a-zA-Z][a-zA-Z0-9_-]*(?::[a-zA-Z0-9_-]+)*', d['permission']), '权限前缀无效')
    require(d['module'] not in RESERVED and d['code'].lower() not in RESERVED,'Java 包名不能使用关键字')
    require(d['title'] != '待确认' and d['title'].strip() and 1 <= d['pageSize'] <= 100, '标题或分页错误')
    ops = c['operations']
    enabled = {op['value']: op for op in d['ops']}
    require(len(enabled) == len(d['ops']) and {'query','read'} <= enabled.keys(), '需唯一 query/read 操作')
    require(len({o['permission'] for o in d['ops']}) == len(enabled), '操作权限必须独立')
    for key, op in enabled.items():
        require(key in ('query','read','create','update','confirm','disConfirm','delete') and key in ops,
                f"{c['type']} 缺少支持的操作 {key}，请 inspect")
        require(not ops[key].get('blocked'), f'{key} SDK 未绑定，请核对契约')
        require(re.fullmatch(IDENT,op['permission']) and op['label'].strip(), f'{key} 需独立权限及标签')
        require(op['source']=='SDK' and op['implementation'] in ('','STANDARD') and not op['hook'],
                f'{key} 仅支持 SDK STANDARD，DB/CUSTOM/完整业务实现请使用独立业务代码')
        op['mode'] = 'STANDARD'
        op['method'] = '' if key in ('query','read') else 'before' + key[0].upper() + key[1:]
        if op['method']:
            require(key in d['writeContracts'], f'{key} 未配置已核对的必填字段和写入授权')
            print('WARNING 写入操作需独立现场验收',key)
    identity, site = d['identity'], d['site']
    require(re.fullmatch(r'[a-z][a-z0-9_]*',identity), '缺少明确单据身份')
    require(re.fullmatch(identity+' (asc|desc)', d['order']), '当前仅支持按唯一身份稳定排序 asc/desc')
    require(not d['kind'] or re.fullmatch('[A-Za-z0-9_-]+', d['kind']), '非法单别')
    for key in ('query','read'):
        fields = ops[key]['outputs']
        require(identity in fields and fields[identity]['kind']=='String', f'{key} 缺少字符串身份 {identity}')
        require(site == 'om_site_id' and site in fields, f'{key} 无法保障当前工厂，交由业务实现')
        require(not d['kind'] or 'doc_type_no' in fields, f'{key} 无法限定单别')
    d['idName'] = ops['query']['outputs'][identity]['name']
    areas = {'search':'query','list':'query','header':'read','line':'read',
             'editHeader':'create' if 'create' in enabled else 'update',
             'editLine':'create' if 'create' in enabled else 'update'}
    seen, roots = set(), {}
    for f in d['fields']:
        a, path = f['area'], f['path']
        key = areas.get(a)
        require(key in enabled, f'{a} {path} 缺少对应操作')
        side = 'inputs' if a.startswith('edit') else 'outputs'
        model = ops[key][side]
        context = f"{key} {ops[key]['request' if side=='inputs' else 'response']} {a}.{path}"
        require(path in model, context+' 字段不存在，请按 inspect 路径修正')
        field = model[path]
        require(not field['child'] and field['kind'] not in ('Object','JsonNode','Map'), context+' 需选择具体标量')
        parts = path.split('.')
        lists = ['.'.join(parts[:i]) for i in range(1,len(parts))
                 if model['.'.join(parts[:i])]['kind'].startswith('List<')]
        require(len(lists)==int(a in ('line','editLine')),context+' 明细集合层数不匹配')
        if lists:
            require(roots.setdefault(a,lists[0])==lists[0],context+' 单个明细区域仅支持一个集合')
        if a=='search':
            require(len(parts)==1 and f['operator'] in ('eq','like','range') and
                    (f['operator']=='range')==(f['type']=='dateRange'),context+' 检查查询操作符和日期范围')
            forbidden = {site, 'doc_type_no'} if d['kind'] else {site}
            require(field['name'] not in ('pageSize','pageNum') and path not in forbidden,context+' 禁止覆盖范围')
        if a.startswith('edit'):
            require(path not in (site, 'doc_type_no') and (path != identity or (key=='update' and f['readonly'])),context+' 服务端字段禁止用户赋值')
        require((a,field['name']) not in seen,context+' 同一区域字段名冲突')
        seen.add((a,field['name']))
        f.update(name=field['name'],kind=field['kind'])
        if 'default.String' in str(field.get('typeSource')):
            print('WARNING default.String 需核查',context)
    require(('list',d['idName']) in seen, '列表需投影身份字段')
    require(any(a=='header' for a,n in seen), '详情不能缺少表头字段')
    if enabled.keys() & {'create','update'}:
        require(any(a.startswith('edit') for a,n in seen), '编辑区域缺少字段')
    frontend.validate(d)


def generate(args):
    import backend, catalog, frontend, project
    file=args.config.absolute()
    config,sdk,back,ui,env,template_hash=project.load(file)
    docs=config['documents']
    require(docs and len({d['code'].lower() for d in docs})==len(docs),'单据编码缺失或重复')
    selected=[d for d in docs if not args.code or d['code']==args.code]
    require(selected,'未找到单据')
    batch=protect.Batch(args.command=='preview')
    result=[]
    for doc in selected:
        code=doc['code']
        module=doc.get('module','erp')
        require(re.fullmatch('[A-Z][a-zA-Z0-9]*',code) and re.fullmatch('[a-z][a-z0-9]*',module),'非法 code/module')
        contract=catalog.load(doc['group'],doc['object'],sdk)
        if args.command=='inspect':
            result.append(contract)
            continue
        definition=protect.safe(project.external(file.parent,config.get('definitions','.')),doc.get('definition',code+'.java'))
        require(definition.name==code+'.java','定义文件名与 code 不一致')
        if args.command=='init':
            require(not definition.exists(),'保护已有定义 '+str(definition))
            batch.claim(definition)
            draft=catalog.draft(contract,code,module,path=doc.get('pagePath'),permission=doc.get('permission'))
            batch.stage(definition,None,draft.encode())
            continue
        d=read(definition)
        require((d['module'],d['group'],d['object'])==(module,doc['group'],contract['type']),'配置与 Java 业务对象不匹配')
        d.update(apiPath=doc.get('apiPath',d['path']),capabilities=config.get('capabilities',{}),
                 writeContracts=doc.get('writeContracts',{}))
        require(re.fullmatch(ROUTE,d['apiPath']),'非法 API 路径')
        require(doc.get('pagePath',d['path'])==d['path'] and doc.get('permission',d['permission'])==d['permission'],'页面或权限声明冲突')
        paths=project.layout(d,doc,config['backend'],config['frontend'])
        validate(d,contract)
        project.verify_capabilities(d,back,ui)
        sources={**backend.render(d,contract,env),**frontend.render(d,env)}
        roots={'backend':back,'frontend':ui}
        if args.out:
            target=project.external(Path.cwd(),args.out)/code
            roots={k:target/k for k in roots}
        outputs={}
        for k,text in sources.items():
            side='backend' if k in project.KINDS else 'frontend'
            path=protect.safe(roots[side],paths[k])
            key=side+'/'+paths[k].as_posix()
            require(key not in outputs and text.strip(),'重复或空文件 '+key)
            if side=='backend':
                require('package '+d['packages'][k]+';' in text,'模板目标包不一致 '+key)
            require(not re.search(r'{[%#]|{{\s*(?:d|imports|packages)\.',text),'未替换模板变量 '+key)
            outputs[key]=(path,text)
        meta=dict(code=code,manual=[key for key,(p,_) in outputs.items() if p.name==code+'Business.java' or p==roots['frontend']/paths['business']],roots={k:str(v) for k,v in roots.items()},version=contract['version'],
                  contract=contract['digest'],sdk=contract['jarSha256'],templates=template_hash,
                  definition=protect.digest(definition.read_bytes()),config=protect.digest(file.read_bytes()))
        manifest=protect.safe(roots['backend'],'.e10-codegen/'+code+'.json')
        def verify(retained):
            project.verify_ui(outputs,ui,config['frontend'].get('aliasRoot','src'))
            for k in retained:
                if k.startswith('frontend/') and k in outputs:
                    frontend.verify_extension(outputs[k][0],ui)
            project.compile_java(outputs,retained,sdk,config['backend'],back)
        batch.plan(manifest,outputs,meta,doc.get('mode',config.get('mode','REGENERATE')),verify)
    if result:
        print(json.dumps(result[0] if len(result)==1 else result,ensure_ascii=False,indent=2))
    batch.finish('generate' if args.command=='init' else args.command)


def main():
    import jinja2
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command',choices=['inspect','init','validate','preview','generate','check'])
    parser.add_argument('-c','--config',type=Path,required=True)
    parser.add_argument('--code')
    parser.add_argument('-o','--out',type=Path,help='隔离目录，不指定时使用配置中的工程根目录')
    args=parser.parse_args()
    try:
        generate(args)
        return 0
    except (ValueError,KeyError,TypeError,OSError,RuntimeError,subprocess.CalledProcessError,jinja2.TemplateError) as exc:
        print('ERROR',exc,file=sys.stderr)
        return 1
