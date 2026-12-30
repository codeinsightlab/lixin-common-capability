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


def read(path, sdk_jar, package=""):
    javac = os.getenv('JAVAC', 'javac')
    v = subprocess.check_output([javac, '-version'], stderr=subprocess.STDOUT, text=True)
    flags = [] if 'javac 1.8.' in v else ['--release', '8']
    with tempfile.TemporaryDirectory() as dest:
        subprocess.run([javac, *flags, '-Xlint:-options','-proc:none', '-encoding', 'UTF-8', '-d', dest,
                        '-cp', str(sdk_jar), HOME/'helpers/Definition.java', path], check=True)
        raw = subprocess.check_output([os.getenv('JAVA','java'), '-Dfile.encoding=UTF-8',
                                       '-cp', os.pathsep.join([dest, str(sdk_jar)]), 'Definition', package + '.' + path.stem if package else path.stem])
    d, defaults = map(json.loads, raw.splitlines())
    d['fieldDefaults'] = defaults
    require(path.stem == d['code'], '类名、文件名、code 应一致')
    return d


def contract_fields(d, areas):
    """Project SDK scalars and one editable detail. Retain other typed lists for Java."""
    import backend, copy
    # Explicit overlays replace a single SDK field. Search conditions are additive.
    overrides = {(f['area'], f['path']): f for f in d['fields']}
    require(len(overrides) == len(d['fields']), '重复配置同一区域的字段路径')
    fields = []
    for area, key in areas.items():
        if area == 'search' or key not in d['sdkOps']:
            continue
        editing = area.endswith(('Header', 'Line'))
        line = area == 'line' or area.endswith('Line')
        model = d['sdkOps'][key]['inputs' if editing else 'outputs']
        roots = [path for path, f in model.items() if '.' not in path and f['child']]
        if line:
            for root in roots[1:]:
                d['extraLists'].setdefault(key, []).append(model[root])
                print('WARNING', d['code'], key, root, '仅后端映射，页面明细为', roots[0])
        for path, f in model.items():
            if path.count('.') != int(line) or (line and path.split('.')[0] != roots[0]):
                continue
            if f['child']:
                if line:
                    require(not editing, f"{key}.{path} 不支持嵌套写入，请显式选择可映射的字段")
                    d['extraLists'].setdefault(area, []).append(f)
                    print('WARNING', key, path, '嵌套集合仅后端映射')
                continue
            if f['kind'] not in backend.SCALARS:
                raise ValueError(f'{key}.{path} 不支持 {f["kind"]}，请显式选择类型化字段')
            identity = path == d['identity']
            if editing and (path == d['site'] or (d['kind'] and path == 'doc_type_no') or
                            (identity and key == 'create')):
                continue
            if (area, path) in overrides:
                fields.append(overrides.pop((area, path)))
                continue
            kind = 'input' if editing else 'text'
            if area == 'list' and identity:
                kind = 'documentNo'
            elif f['kind'] in ('BigDecimal','BigInteger','Integer','Long','Double'):
                kind = 'number'
            elif f['kind'] == 'LocalDate':
                kind = 'date'
            field = copy.deepcopy(d['fieldDefaults'])
            field.update(area=area, path=path, type=kind, label=f['description'].strip() or f['name'],
                         readonly=editing and identity)
            if editing and f['kind'] == 'Boolean':
                field.update(type='select', options=['true=true','false=false'])
            fields.append(field)
    return fields + list(overrides.values())


def validate(d, c, side='both'):
    """Bind a fresh reflected declaration in place. Both projections consume these validated facts."""
    import frontend, catalog
    require(re.fullmatch('[A-Z][A-Za-z0-9]*', d['code']) and re.fullmatch('[a-z][a-z0-9]*', d['module']),
            'code 用大驼峰，module 用小写标识符')
    require(re.fullmatch(ROUTE, d['path']), '页面路径无效')
    require(re.fullmatch(r'[a-zA-Z][a-zA-Z0-9_-]*(?::[a-zA-Z0-9_-]+)*', d['permission']), '权限前缀无效')
    require(d['module'] not in RESERVED and d['code'].lower() not in RESERVED,'Java 包名不能使用关键字')
    require(d['title'] != '待确认' and d['title'].strip() and 1 <= d['pageSize'] <= 100, '标题或分页错误')
    ops = catalog.document_operations(c)
    enabled = {op['value']: op for op in d['ops']}
    require(len(enabled) == len(d['ops']) and {'query','read'} <= enabled.keys(), '需唯一 query/read 操作')
    require(len({o['permission'] for o in d['ops']}) == len(enabled), '操作权限必须独立')
    d.update(operations=enabled, sdkOps=ops)
    missing = {key for key in enabled if key in catalog.SUPPORTED and key not in ops}
    # Never let a dependent write bypass the original factory/identity checks.
    for key, op in enabled.items():
        require(re.fullmatch(IDENT,op['permission']) and op['label'].strip(), f'{key} 需独立权限及标签')
        op['acl'] = d['permission'] + ':' + op['permission']
        if key == 'print':
            require(op['source']=='SDK' and not op['implementation'] and not op['hook'],
                    'print 仅支持使用标准详情打印')
            op['templateName'] = op['templateName'] or d['title']
            require(op['templateName'].strip() and op['templateName']==op['templateName'].strip(),
                    'print 需指定有效 templateName')
            require(key not in d['writeContracts'], 'print 不属于写入操作')
            op.update(mode='PRINT', method='', detailField=op['detailField'] or 'lines')
            continue
        require(not op['templateName'] and not op['detailField'], '打印配置仅适用于 print')
        require(key in catalog.SUPPORTED, f'不支持的标准操作 {key}')
        require(op['source']=='SDK' and (op['implementation'] in ('','STANDARD') or (key in ('query','read') and op['implementation']=='BUSINESS_SCOPE')) and not op['hook'],
                f'{key} 仅支持 SDK STANDARD，DB/CUSTOM/完整业务实现请使用独立业务代码')
        op['sdkMethod'] = 'voidOperation' if key == 'void' else key
        if key in missing:
            op.update(mode='MISSING', method='')
            print('WARNING', d['code'], key, 'OAPI 缺失，仅生成报错入口')
            continue
        info = ops[key]
        require(not info.get('blocked') and info['method'] == op['sdkMethod'] and info['request'] and info['response'],
                f'{key} SDK 未绑定，请核对契约')
        op['mode'] = 'STANDARD'
        op['method'] = '' if key in ('query','read') else 'before' + key[0].upper() + key[1:]
        if op['method']:
            print('WARNING 写入操作需独立现场验收',key)
    identity = d['identity'] or catalog.read_identity(ops)
    site = d['site']
    d['identity'] = identity
    if not d['order']:
        d['order'] = identity + ' desc'
    scoped = enabled['query']['implementation']=='BUSINESS_SCOPE'
    read_scope = enabled['read']['implementation'] == 'BUSINESS_SCOPE'
    require(not site or not read_scope or (scoped and 'read' in ops and 'query' in ops),
            '详情业务范围需要同时提供 Query 业务范围和 Read 接口')
    d.update(businessScope=scoped and 'query' in ops, readScope=read_scope)
    if not site:
        d.update(businessScope=True, readScope='read' in ops)
        print('WARNING', d['code'], '未声明范围，需在 Business 中授权')
    elif scoped:
        require(not d['kind'] and ('update' not in enabled or 'update' in missing or (read_scope and site == 'om_site_id')),
                'Business 范围不支持固定单别，修改需工厂字段和详情业务范围')
        require(site not in (identity, 'om_region_id') and re.fullmatch('[a-z][a-z0-9_]*', site),
                '请指定详情中的工厂编码字段')
    require(re.fullmatch(r'[a-z][a-z0-9_]*',identity), '缺少明确单据身份')
    order = re.fullmatch(identity+' (asc|desc)', d['order'])
    require(order, '当前仅支持按唯一身份稳定排序 asc/desc')
    d['direction'] = order[1]
    require(not d['kind'] or re.fullmatch('[A-Za-z0-9_-]+', d['kind']), '非法单别')
    for key in ('query','read'):
        if key in missing:
            continue
        fields = ops[key]['outputs']
        require(identity in fields and fields[identity]['kind']=='String', f'{key} 缺少字符串身份 {identity}')
        if site and key == 'query' and site not in fields:
            d['businessScope'] = True
        elif site and (not scoped or key == 'read'):
            require((scoped or site == 'om_site_id') and site in fields and fields[site]['kind']=='String',
                    f'{key} 无法保障当前工厂，交由业务实现')
        require(not d['kind'] or 'doc_type_no' in fields, f'{key} 无法限定单别')
    d['idName'] = next((ops[k]['outputs'][identity]['name'] for k in ('query','read') if k in ops), identity)
    areas = {'search':'query','list':'query','header':'read','line':'read'}
    for key in enabled:
        if key not in catalog.EDIT:
            continue
        prefix = 'update' if key == 'update' and 'create' in enabled else 'edit'
        enabled[key]['prefix'] = prefix
        areas[prefix+'Header'] = areas[prefix+'Line'] = key
    if 'create' not in enabled and 'update' in enabled:
        selected = {f['area'] for f in d['fields']}
        if selected & {'updateHeader','updateLine'}:
            require(not selected & {'editHeader','editLine'}, '单独修改不能混用 edit 与 update 区域')
            for f in d['fields']:
                if f['area'] in ('updateHeader','updateLine'):
                    f['area'] = 'edit' + f['area'][6:]
    d['extraLists'] = {}
    d['automatic'] = d.get('contractFields', False)
    require(d['fields'] or d['automatic'], d['code'] + ' 请先声明 @Field。仅在需要 SDK 自动投影时为该单据显式设置 contractFields=true')
    if d['automatic']:
        print('INFO', d['code'], '按 SDK 类型投影，default.String 不推断业务含义，详见 inspect')
        d['fields'] = contract_fields(d, areas)
    for key, paths in d['writeContracts'].items():
        require(key in catalog.SUPPORTED - catalog.READ and (key in ops or key in missing), f'{key} 无有效 SDK 写入契约')
        if key in ops:
            require(isinstance(paths, list) and all(isinstance(x,str) and x in ops[key]['inputs'] for x in paths),
                    f'{key} requiredInputs 路径不存在，请 inspect 核对')
    if missing:
        d['fields'] = [f for f in d['fields'] if areas.get(f['area']) not in missing]
    names, roots = {area: set() for area in frontend.AREAS}, {}
    for f in d['fields']:
        a, path = f['area'], f['path']
        key = areas.get(a)
        require(key in enabled, f'{a} {path} 缺少对应操作')
        editing = key in catalog.EDIT
        model = ops[key]['inputs' if editing else 'outputs']
        context = f"{key} {ops[key]['request' if editing else 'response']} {a}.{path}"
        require(path in model, context+' 字段不存在，请按 inspect 路径修正')
        field = model[path]
        require(not field['child'] and field['kind'] not in ('Object','JsonNode','Map'), context+' 需选择具体标量')
        parts = path.split('.')
        lists = ['.'.join(parts[:i]) for i in range(1,len(parts))
                 if model['.'.join(parts[:i])]['kind'].startswith('List<')]
        require(len(lists)==int(a in ('line','editLine','updateLine')),context+' 明细集合层数不匹配')
        if lists:
            require(roots.setdefault(a,lists[0])==lists[0],context+' 单个明细区域仅支持一个集合')
        if a=='search':
            require(len(parts)==1 and f['operator'] in ('eq','like','range') and
                    (f['operator']=='range')==(f['type']=='dateRange'),context+' 检查查询操作符和日期范围')
            forbidden = {site, 'doc_type_no'} if d['kind'] else {site}
            require(field['name'] not in ('pageSize','pageNum') and path not in forbidden,context+' 禁止覆盖范围')
        if key in catalog.EDIT:
            input_kind = (key == 'create' and not d['kind'] and a == 'editHeader' and
                          path == 'doc_type_no' and not f['readonly'])
            require(path != site and (path != 'doc_type_no' or input_kind or (not site and not d['kind'])) and (path != identity or (key=='update' and f['readonly'])),context+' 服务端字段禁止用户赋值')
        require(field['name'] not in names[a],context+' 同一区域字段名冲突')
        names[a].add(field['name'])
        f.update(name=field['name'],kind=field['kind'])
        if 'default.String' in str(field.get('typeSource')) and not d.get('automatic'):
            print('WARNING default.String 需核查',context)
    require('query' in missing or d['idName'] in names['list'], '列表需投影身份字段')
    require('read' in missing or names['header'], '详情不能缺少表头字段')
    for key in (enabled.keys() & catalog.EDIT) - missing:
        require(any(names[a] for a in areas if areas[a]==key), f'{key} 编辑区域缺少字段')
    if 'print' in enabled:
        detail = enabled['print']['detailField']
        require(re.fullmatch('[a-zA-Z_][a-zA-Z0-9_]*',detail)
                and detail not in ('constructor','__proto__','prototype','username','toString','valueOf',
                                   'hasOwnProperty','isPrototypeOf','propertyIsEnumerable','toLocaleString',
                                   '__defineGetter__','__defineSetter__','__lookupGetter__','__lookupSetter__')
                and not {detail,'username'} & names['header'],
                'print 明细字段 detailField 非法或打印字段与表头冲突')
    if side != 'backend':
        frontend.validate(d, names)


def write_contracts(d, doc):
    contracts=dict(doc.get('writeContracts',{}))
    for op in d['ops']:
        key=op['value']
        fields=op.get('requiredInputs')
        if fields:
            require(key not in ('query','read','print'),f'{key} 不接受写入契约')
            require(key not in contracts, f'{key} 的写入契约不能在 Java 与 JSON 重复声明')
            contracts[key]=fields
    return contracts


def generate(args):
    import backend, catalog, frontend, project
    file=args.config.absolute()
    side=args.side or 'both'
    if args.command in ('list','inspect','init'):
        require(not args.side and not args.skip_business,'分端和跳过骨架只适用于 validate/preview/generate/check')
    config,sdk,back,ui,env,template_hash=project.load(file,'metadata' if args.command in ('list','inspect','init') else side)
    definitions=project.external(file.parent,config.get('definitions','.'))
    if args.out:
        isolated=project.external(Path.cwd(),args.out)/'definitions'
        if args.command=='init' or isolated.is_dir():
            definitions=isolated
            if config.get('discover'):
                config['documents']=project.discover(definitions)
    codes=args.code or []
    require(len(set(codes))==len(codes),'重复的 --code')
    docs=config['documents']
    if args.source:
        require(args.command in ('init','inspect') and len(codes)==1, '--source 仅供指定单个编码的 init 或 inspect 使用')
        require(len(args.source) in (2,3), '--source GROUP OBJECT [MODULE]')
        group,obj=args.source[:2]
        module=args.source[2] if len(args.source)==3 else 'erp'
        require(all(d['code'].lower()!=codes[0].lower() for d in docs),'保护已有定义 '+codes[0])
        docs=[dict(code=codes[0],group=group,object=obj,module=module)]
    if args.command=='list' or any('object' not in doc for doc in docs):
        catalog.verify_sdk(sdk)
    require((docs or args.command=='list') and len({d['code'].lower() for d in docs})==len(docs),'单据编码缺失或重复')
    unknown=set(codes)-{d['code'] for d in docs}
    require(not unknown,'未找到单据 '+', '.join(sorted(unknown)))
    selected=[d for d in docs if not codes or d['code'] in codes]
    require(selected or args.command=='list','未找到单据')
    batch=protect.Batch(args.command=='preview')
    result=[]
    for doc in selected:
        code=doc['code']
        location=project.group_package(config['backend'],doc)
        package, relative = location
        definition=protect.safe(definitions,relative)
        require(definition.name==code+'.java','定义文件名与 code 不一致')
        d=None
        if 'object' not in doc:
            d=read(definition,sdk['jar'],package)
            doc=dict(doc,object=d['object'],module=d['module'])
        if args.command=='list':
            if d is None:
                d=read(definition,sdk['jar'],package)
            result.append(dict(code=code,title=d['title']))
            continue
        module=doc.get('module','erp')
        require(re.fullmatch('[A-Z][a-zA-Z0-9]*',code) and re.fullmatch('[a-z][a-z0-9]*',module),'非法 code/module')
        contract=catalog.load(doc['group'],doc['object'],sdk)
        if args.command=='inspect':
            result.append(contract)
            continue
        if args.command=='init':
            require(not definition.exists(),'保护已有定义 '+str(definition))
            batch.claim(definition)
            draft=catalog.draft(contract,code,module,path=doc.get('pagePath'),permission=doc.get('permission'))
            if package:
                draft='package '+package+';\n\n'+draft
            batch.stage(definition,None,draft.encode())
            continue
        if d is None:
            d=read(definition,sdk['jar'],package)
        require((d['module'],d['group'],d['object'])==(module,doc['group'],contract['type']),'配置与 Java 业务对象不匹配')
        require(isinstance(doc.get('contractFields', False), bool), 'contractFields 必须为布尔值')
        d.update(contractFields=doc.get('contractFields', False), apiPath=doc.get('apiPath',d['path']),capabilities=config.get('capabilities',{}),
                 writeContracts=write_contracts(d,doc))
        require(re.fullmatch(ROUTE,d['apiPath']),'非法 API 路径')
        require(doc.get('pagePath',d['path'])==d['path'] and doc.get('permission',d['permission'])==d['permission'],'页面或权限声明冲突')
        paths=project.layout(d,doc,config['backend'],config['frontend'],location,side)
        validate(d,contract,side)
        base={'backend':back,'frontend':ui}
        roots=base
        if args.out:
            target=project.external(Path.cwd(),args.out)/code
            roots={k:target/k for k in base}
        manifest=protect.safe(roots['backend'],'.e10-codegen/'+code+'.json')
        def existing(target,kind,automatic):
            path=protect.safe(roots[target],paths[kind])
            # External fixtures may share a code with the host without sharing its Business.
            local=definition == back/paths['Business'].with_name(code+'.java')
            original=protect.safe(base[target],paths[kind]) if args.out and local else path
            return batch.business(manifest,target,path,
                (protect.safe(roots[target],paths[k]) for k in automatic),
                original,args.skip_business)
        sources={}
        if side!='frontend':
            required=backend.signatures(d)
            java=existing('backend','Business',(k for k in project.KINDS if k!='Business')) if required else None
            sources.update(backend.render(d,contract,env,skeleton=java is None))
            if java is not None:
                sources['Business']=java
        if side!='backend':
            project.verify_capabilities(d,back,ui)
            js=existing('frontend','business',('index','model','api'))
            sources.update(frontend.render(d,env,skeleton=js is None))
            if js is not None:
                sources['business']=js
        outputs={}
        manual=[]
        for k,text in sources.items():
            target='backend' if k in project.KINDS else 'frontend'
            path=protect.safe(roots[target],paths[k])
            key=target+'/'+paths[k].as_posix()
            require(key not in outputs and text.strip(),'重复或空文件 '+key)
            if target=='backend':
                require('package '+d['packages'][k]+';' in text,'模板目标包不一致 '+key)
            require(k in ('Business','business') or not re.search(r'{[%#]|{{\s*(?:d|imports|packages)\.',text),'未替换模板变量 '+key)
            outputs[key]=(path,text)
            if k in ('Business', 'business'):
                manual.append(key)
        common=dict(version=contract['version'],contract=contract['digest'],sdk=contract['jarSha256'],
                    definition=protect.digest(definition.read_bytes()),config=protect.digest(file.read_bytes()))
        meta=dict(code=code,manual=sorted(manual),roots={k:str(v) for k,v in roots.items()},
                  inputs={k:dict(common,templates=h) for k,h in template_hash.items()})
        if side!='backend' and config.get('capabilities'):
            meta['inputs']['frontend']['capabilities']=protect.digest(protect.encode(config['capabilities']))
        def verify(retained):
            if side!='backend':
                project.verify_ui(outputs,ui,config['frontend'].get('aliasRoot','src'))
                frontend.verify_extension(protect.safe(roots['frontend'],paths['business']),sources['business'])
            if side!='frontend':
                project.compile_java(outputs,retained,sdk,config['backend'],back,required)
        batch.plan(manifest,outputs,meta,doc.get('mode',config.get('mode','REGENERATE')),verify,
                   portable=bool(package),side=side)
    if args.command=='list':
        print(json.dumps(result,ensure_ascii=False))
    elif result:
        print(json.dumps(result[0] if len(result)==1 else result,ensure_ascii=False,indent=2))
    batch.finish('generate' if args.command=='init' else args.command)


def main():
    import jinja2
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command',choices=['list','inspect','init','validate','preview','generate','check'])
    parser.add_argument('-c','--config',type=Path,required=True)
    parser.add_argument('--code',action='append',help='可重复指定单据编码')
    parser.add_argument('--side',choices=['both','backend','frontend'],help='默认 both')
    parser.add_argument('--skip-business',action='store_true',help='不生成骨架，必须提供所需人工文件')
    parser.add_argument('--source',nargs='+',metavar='SOURCE')
    parser.add_argument('-o','--out',type=Path,help='隔离目录，不指定时使用配置中的工程根目录')
    args=parser.parse_args()
    try:
        generate(args)
        return 0
    except (ValueError,KeyError,TypeError,OSError,RuntimeError,subprocess.CalledProcessError,jinja2.TemplateError) as exc:
        print('ERROR',exc,file=sys.stderr)
        return 1
