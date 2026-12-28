"""Build a typed E10 document model. Engineering conventions live in the templates."""
import re
from catalog import document_operations, LABELS, READ, EDIT, SUPPORTED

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
    if not isinstance(required, list) or not required or not all(isinstance(p, str) and p for p in required):
        raise ValueError(f'{op}: 缺少已核验的 writeContracts 必填字段清单')
    if len(set(required)) != len(required):
        raise ValueError(f'{op}: writeContracts 必填字段重复')
    scope = string_accessor(inputs, site) if site in inputs else None
    category = string_accessor(inputs, 'doc_type_no') if 'doc_type_no' in inputs else None
    identity_setter = None if op == 'create' else string_accessor(inputs, identity)
    if op != 'create' and identity not in required:
        raise ValueError(f'{op}: writeContracts 需包含单据身份 {identity}')
    detail = None
    dual_update = op == 'update' and any(spec['value']=='create' for spec in doc['ops'])
    if op in EDIT:
        prefix = 'update' if dual_update else 'edit'
        header, lines = fields[prefix+'Header'], fields[prefix+'Line']
        edit = header + lines
        selected = {f['path'] for f in edit}
        if not selected - {identity}:
            raise ValueError(f'{op}: 缺少可写业务字段')
        if op == 'create' and (not scope or site not in required):
            raise ValueError(f'create: 需要可由服务端赋值的工厂字段 {site} 并登记为必填')
        if op == 'create' and kind and not category:
            raise ValueError('create: SDK 缺少固定单别字段 doc_type_no')
        if category and not kind:
            if op != 'create' or not any(f['path']=='doc_type_no' and f['required'] and not f['readonly'] for f in header):
                raise ValueError(f'{op}: 需固定单别或显式声明新增必填单别')
            category = None
        if op == 'create' and 'doc_type_no' in inputs and 'doc_type_no' not in required:
            raise ValueError('create: writeContracts 需包含 doc_type_no')
        if op == 'update' and identity not in {f['path'] for f in header}:
            raise ValueError('update: 编辑表头必须声明单据身份')
        detail = collection(inputs, lines)
        bound = selected | ({site} if scope else set()) | ({'doc_type_no'} if category else set())
        for f in edit:
            path = f['path']
            item = column(inputs, path)
            if item['kind'] != f['kind'] or item['name'] != f['name']:
                raise ValueError(f'{op}: {path} 请求类型或名称不一致')
            if path == site or (category and path == 'doc_type_no') or (op == 'create' and path == identity):
                raise ValueError(f'{op}: {path} 不可由用户提供')
    else:
        header, lines = [], []
        bound = {identity}
    missing = set(required) - bound
    if missing:
        raise ValueError(f'{op}: 必填参数不存在或未映射 {sorted(missing)}')
    return dict(scope=scope, category=category, identity=identity_setter,
                resultIdentity=string_accessor(info['outputs'], identity),
                dtoPrefix='Update' if dual_update else '',
                header=header, lines=lines, detail=detail,
                hook='before'+upper(op))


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
    sdk = document_operations(c)
    specs = {o['value']: o for o in d['ops']}
    if not READ <= specs.keys() or not specs.keys() <= SUPPORTED | {'print'}:
        raise ValueError('需要标准 query/read 及支持的操作')
    fields = {a: [field_model(f) for f in d['fields'] if f['area']==a] for a in AREAS}
    for area in ('search','list','header','editHeader','updateHeader'):
        if any('.' in f['path'] for f in fields[area]):
            raise ValueError(f'{area}: 集合字段仅支持明细区域')
    readScope = specs.get('read', {}).get('implementation') == 'BUSINESS_SCOPE' and 'read' in sdk
    businessScope = specs['query']['implementation']=='BUSINESS_SCOPE' and 'query' in sdk
    identity, site = d['identity'], d['site']
    match = re.fullmatch(re.escape(identity) + ' (asc|desc)', d['order'])
    if not match:
        raise ValueError('order: 请提供单一稳定键和 asc/desc')
    ops = {}
    for key, spec in specs.items():
        permission = d['permission']+':'+spec['permission']
        if key == 'print':
            if spec['mode'] != 'PRINT':
                raise ValueError('print: 需要打印模板')
            ops[key] = dict(key=key, method='print', service='read', dto='Action', vo='Detail', permission=permission)
            continue
        if spec['mode']=='MISSING' and key not in sdk and spec['source']=='SDK':
            method = 'voidOperation' if key=='void' else key
            ops[key] = dict(key=key, method=method, service=method, permission=permission,
                            dto='Query' if key=='query' else 'Action',
                            vo={'query':'Page','read':'Detail'}.get(key,'Result'), missing=LABELS[key])
            continue
        if spec['source'] != 'SDK' or spec['mode'] != 'STANDARD' or spec['hook']:
            raise ValueError(f'{key}: 仅支持标准 SDK 操作')
        info = sdk[key]
        if info.get('blocked') or info['method'] != ('voidOperation' if key == 'void' else key) or not info['request'] or not info['response']:
            raise ValueError(f'{key}: SDK 操作未绑定')
        if key not in EDIT | {'query'} and set(info['inputs']) != {identity}:
            raise ValueError(f'{key}: 需要单一字符串键 {identity}，复合身份请独立定位')
        dto = 'Query' if key=='query' else upper(key) if key in EDIT else 'Action'
        vo = {'query':'Page', 'read':'Detail'}.get(key,'Result')
        op = dict(key=key, request=simple(info['request']), response=simple(info['response']),
                  dto=dto, vo=vo, permission=permission, method=info['method'], service=info['method'])
        if key in READ:
            outputs = info['outputs']
            op.update(identity=string_accessor(outputs, identity), scope=None if businessScope and key=="query" else string_accessor(outputs, site),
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
                fields=fields, ops=list(ops.values()), writes=writes, edits=edits, edit=edit, direction=match[1],
                missingOps=missing, hasResult=any(op['vo']=='Result' for op in ops.values()),
                readScope=readScope,
                businessScope=businessScope, query=ops['query'], read=ops['read'])


def render(d, c, env):
    context = model(d, c)
    targets = ['Controller','Service','DTO','VO']
    if context['writes'] or context['businessScope']:
        targets.append('Business')
    return {key: env.get_template('backend/'+key+'.java.j2').render(**context).strip()+'\n'
            for key in targets}
