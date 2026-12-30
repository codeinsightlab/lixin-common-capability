"""Build a typed E10 document model. Engineering conventions live in the templates."""
from catalog import LABELS, READ, EDIT

SCALARS = {'String', 'BigDecimal', 'BigInteger', 'Integer', 'Long', 'Boolean', 'Double',
           'LocalDate', 'LocalDateTime', 'OffsetDateTime', 'LocalTime'}
AREAS = ('search', 'list', 'header', 'line', 'editHeader', 'editLine', 'updateHeader', 'updateLine')


def upper(name):
    return name[0].upper() + name[1:]


def simple(fqn):
    return fqn.rsplit('.', 1)[-1]


def column(meta, path):
    f = meta.get(path)
    if not f or f.get('child') or f['kind'] not in SCALARS:
        raise ValueError(f'{path}: 需要实际 SDK 标量字段，请核对模型及 Java 类型')
    return f


def string_accessor(meta, path):
    f = column(meta, path)
    if f['kind'] != 'String':
        raise ValueError(f'{path}: 需要 String 业务身份')
    return upper(f['name'])


def collection(meta, fields):
    if not fields:
        return None
    roots = {f['path'].split('.')[0] for f in fields}
    if len(roots) != 1 or any(f['path'].count('.') != 1 for f in fields):
        raise ValueError('单张明细表请引用同一个一级明细集合')
    parent = meta[next(iter(roots))]
    if not parent.get('child') or not parent['kind'].startswith('List<'):
        raise ValueError(f"{parent['name']}: 明细必须引用 SDK 集合")
    return dict(access=upper(parent['name']), child=parent['child'], type=simple(parent['child']))


def field_model(f):
    if f['kind'] not in SCALARS:
        raise ValueError(f"{f['path']}: 未支持的 SDK 类型 {f['kind']}")
    if f['operator'] == 'like' and f['kind'] != 'String':
        raise ValueError(f"{f['path']}: like 仅支持字符串")
    return dict(f, access=upper(f['name']), javaType='String[]' if f['operator']=='range' else f['kind'])


def write_model(doc, op, info, fields):
    identity, site, kind = doc['identity'], doc['site'], doc['kind']
    inputs = info['inputs']
    required = doc.get('writeContracts', {}).get(op)
    if required is not None and (not isinstance(required, list) or not required or not all(isinstance(p, str) and p for p in required)):
        raise ValueError(f'{op}: 缺少已核验的 writeContracts 必填字段清单')
    required = required or []
    if len(set(required)) != len(required):
        raise ValueError(f'{op}: writeContracts 必填字段重复')
    scope = string_accessor(inputs, site) if site in inputs else None
    category = string_accessor(inputs, 'doc_type_no') if 'doc_type_no' in inputs else None
    identity_setter = None if op == 'create' else string_accessor(inputs, identity)
    if required and op != 'create' and identity not in required:
        raise ValueError(f'{op}: writeContracts 需包含单据身份 {identity}')
    detail = None
    prefix = doc['operations'][op].get('prefix')
    if op in EDIT:
        header, lines = fields[prefix+'Header'], fields[prefix+'Line']
        edit = header + lines
        selected = {f['path'] for f in edit}
        if not selected - {identity}:
            raise ValueError(f'{op}: 缺少可写业务字段')
        if required and site and op == 'create' and (not scope or site not in required):
            raise ValueError(f'create: 需要可由服务端赋值的工厂字段 {site} 并登记为必填')
        if op == 'create' and kind and not category:
            raise ValueError('create: SDK 缺少固定单别字段 doc_type_no')
        if not kind:
            category = None
        if required and site and op == 'create' and 'doc_type_no' in inputs and 'doc_type_no' not in required:
            raise ValueError('create: writeContracts 需包含 doc_type_no')
        if op == 'update' and identity not in {f['path'] for f in header}:
            raise ValueError('update: 编辑表头必须声明单据身份')
        detail = collection(inputs, lines)
        selected.update(path for path in inputs if any(path.startswith(x['path']+'.') or path == x['path'] for x in doc['extraLists'].get(op, [])))
        bound = selected | ({site} if scope else set()) | ({'doc_type_no'} if category else set())
    else:
        header, lines = [], []
        bound = {identity}
    missing = set(required) - bound
    if missing:
        raise ValueError(f'{op}: 必填参数不存在或未映射 {sorted(missing)}')
    return dict(scope=scope, category=category, identity=identity_setter,
                resultIdentity=string_accessor(info['outputs'], identity),
                dtoPrefix='Update' if prefix == 'update' else '',
                header=header, lines=lines, detail=detail,
                hook=doc['operations'][op]['method'])


def complete_read_fields(fields, outputs):
    # 只补齐与写入字段路径完全一致的 Read 标量，类型以响应为准。
    for area, source in (('header', 'editHeader'), ('line', 'editLine')):
        declared = {f['name'] for f in fields[area]}
        for f in fields[source]:
            if f['name'] in declared:
                continue
            path = f['path']
            target = outputs.get(path)
            if not target or target['name'] != f['name'] or target['kind'] not in SCALARS:
                print('WARNING Read 无对应字段，详情仅保留位置', path)
                continue
            if area == 'line' and fields[area] and path.split('.')[0] != fields[area][0]['path'].split('.')[0]:
                print('WARNING Read 明细集合不同，详情仅保留位置', path)
                continue
            fields[area].append(field_model(dict(area=area, path=path, name=target['name'],
                                                 kind=target['kind'], operator='')))
            declared.add(f['name'])


def model(d, c):
    """Java projection after cli.validate, including input/output and required-field checks."""
    sdk, specs = d['sdkOps'], d['operations']
    fields = {a: [field_model(f) for f in d['fields'] if f['area']==a] for a in AREAS}
    for area in ('search','list','header','editHeader','updateHeader'):
        if any('.' in f['path'] for f in fields[area]):
            raise ValueError(f'{area}: 集合字段仅支持明细区域')
    readScope, businessScope = d['readScope'], d['businessScope']
    identity, site = d['identity'], d['site']
    ops = {}
    for key, spec in specs.items():
        permission = spec['acl']
        if key == 'print':
            ops[key] = dict(key=key, method='print', service='read', dto='Action', vo='Detail', permission=permission)
            continue
        if spec['mode']=='MISSING':
            method = spec['sdkMethod']
            ops[key] = dict(key=key, method=method, service=method, permission=permission,
                            dto='Query' if key=='query' else 'Action',
                            vo={'query':'Page','read':'Detail'}.get(key,'Result'), missing=LABELS[key])
            continue
        info = sdk[key]
        if key not in EDIT | {'query'} and set(info['inputs']) != {identity}:
            raise ValueError(f'{key}: 需要单一字符串键 {identity}，复合身份请独立定位')
        dto = 'Query' if key=='query' else upper(key) if key in EDIT else 'Action'
        vo = {'query':'Page', 'read':'Detail'}.get(key,'Result')
        op = dict(key=key, request=simple(info['request']), response=simple(info['response']),
                  dto=dto, vo=vo, permission=permission, method=spec['sdkMethod'], service=spec['sdkMethod'])
        if key in READ:
            outputs = info['outputs']
            op.update(identity=string_accessor(outputs, identity), scope=None if not site or (businessScope and key=="query") else string_accessor(outputs, site),
                      category=string_accessor(outputs, 'doc_type_no') if d['kind'] else None)
            if key=='read':
                complete_read_fields(fields, outputs)
                op.update(inputIdentity=string_accessor(info['inputs'], identity),
                          detail=collection(outputs, fields['line']))
        else:
            op.update(write_model(d, key, info, fields))
        ops[key] = op
    missing = [op for op in ops.values() if op.get('missing')]
    writes = [op for key,op in ops.items() if key not in READ and key != 'print' and not op.get('missing')]
    edits = [op for op in writes if op['key'] in EDIT]
    edit = next(iter(edits), None)
    imports = {c['gateway']}
    for key, op in ops.items():
        if key == 'print' or op.get('missing'):
            continue
        imports.update((sdk[key]['request'],sdk[key]['response']))
        if op.get('detail'):
            imports.add(op['detail']['child'])
    return dict(d=d, packages=d['packages'], name=d['code'], gateway=simple(c['gateway']),
                sdkImports=sorted(imports), hooks=sorted([sdk[op['key']]['request'] for op in writes] +
                             ([sdk['read']['response']] if readScope else [])),
                fields=fields, ops=list(ops.values()), writes=writes, edits=edits, edit=edit, direction=d['direction'],
                missingOps=missing, hasResult=any(op['vo']=='Result' for op in ops.values()),
                readScope=readScope,
                businessScope=businessScope, query=ops['query'], read=ops['read'])


def signatures(d):
    required = {'public void '+op['method']+'('+d['sdkOps'][key]['request']+')'
                for key,op in d['operations'].items() if op.get('method') and op['mode']=='STANDARD'}
    if not d['site']:
        required.add('public java.lang.String scopeKey()')
    if d['businessScope']:
        required.add('public com.fasterxml.jackson.databind.node.ArrayNode scopeFilters()')
    if d['readScope']:
        required.add('public void checkReadScope('+d['sdkOps']['read']['response']+')')
    return required


def render(d, c, env, skeleton=True):
    context = model(d, c)
    targets = ['Controller','Service','DTO','VO']
    if skeleton and (context['writes'] or context['businessScope']):
        targets.append('Business')
    return {key: env.get_template('backend/'+key+'.java.j2').render(**context).strip()+'\n'
            for key in targets}
