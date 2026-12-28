"""Offline E10 contract lookup. Read the configured SDK JAR and its matched index."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
from zipfile import BadZipFile, ZipFile

HERE = Path(__file__).resolve().parent
ARTIFACT = 'lixin-common-capability-digiwin-e10'
BASE = 'com.lixin.capability.digiwin.e10'
INDEX = HERE / 'helpers/contracts.zip'
READ = {'query', 'read'}
LABELS = dict(query='查询', read='详情', create='新增', update='修改', delete='删除',
              confirm='审核', disConfirm='撤审', void='作废')
EDIT = {'create', 'update'}
SUPPORTED = READ | EDIT | {'confirm', 'disConfirm', 'delete', 'void'}


def artifact_version(jar):
    try:
        with ZipFile(jar) as archive:
            data = archive.read(f'META-INF/maven/com.lixin/{ARTIFACT}/pom.properties').decode('latin1')
        metadata = dict(line.split('=', 1) for line in data.splitlines() if '=' in line)
        if metadata['groupId'] == 'com.lixin' and metadata['artifactId'] == ARTIFACT:
            return metadata['version']
    except (KeyError, BadZipFile, OSError) as exc:
        raise ValueError(f'缺少可识别的 SDK Maven 元数据 {jar}') from exc
    raise ValueError(f'SDK Maven 坐标不匹配 {jar}')


def _probe(jar, classpath, group, key):
    cp = os.pathsep.join(map(str, [jar, *classpath]))
    prefix = BASE.replace('.', '/') + '/gateway/' + group[5:].lower() + '/'
    with ZipFile(jar) as archive:
        gateways = [n[:-6].replace('/', '.') for n in archive.namelist()
                    if n.startswith(prefix) and n.endswith('Gateway.class') and '$' not in n]
    with tempfile.TemporaryDirectory() as out:
        def run(command):
            res = subprocess.run(command, capture_output=True, encoding='utf-8')
            if res.returncode:
                raise ValueError(f'{key} SDK 签名读取失败，请核对 JDK、SDK 和 Jackson 依赖\n{res.stderr}')
            return res.stdout
        run([os.getenv('JAVAC', 'javac'), '-proc:none', '-encoding', 'UTF-8', '-cp', cp, '-d', out,
             str(HERE / 'helpers/CatalogProbe.java')])
        return json.loads(run([os.getenv('JAVA', 'java'), '-Dfile.encoding=UTF-8', '-cp',
                               out + os.pathsep + cp, 'CatalogProbe', group, key, *gateways]))


def _fields(operation, direction, nodes):
    """Match each child via its declared parent alias. DCXML paths are not wire names."""
    by_path = {r['path']: r for r in nodes}
    observed = {f['path']: f for f in operation[direction]}
    result = {}

    def visit(node, prefix):
        for f in node['fields']:
            if f.get('visibleRaw') == 'False':
                continue
            path = prefix + f['alias']
            actual = observed.get(path)
            if (not actual or actual['owner'].split('.')[-1] != node['className']
                    or any(actual[k] != f[k] for k in ('alias', 'name', 'kind'))
                    or actual['child'].split('.')[-1] != f.get('child', '')):
                raise ValueError(f"{operation['service']} {node['className']}.{path} 与 SDK jar 不一致，请同步索引")
            result[path] = dict(actual, description=f.get('description') or '',
                                typeSource=f.get('typeSource') or ('collection' if actual['child'] else 'unknown'),
                                manualMapping=bool(node.get('manualMapping')))
            if actual['child']:
                visit(by_path[f['childPath']], path + '.')

    if nodes:
        visit(by_path[''], '')
    if result.keys() != observed.keys():
        raise ValueError(f"{operation['service']} {direction} 额外的 SDK 字段 {sorted(observed.keys()-result.keys())}")
    return result


def _bind(api, model, routes):
    services = {row['service']: row for row in routes}
    if {op['service'] for op in api['operations']} != services.keys():
        raise ValueError(f"{api['type']} 服务名与 SDK jar 不一致")
    entries = {op['service']: op for op in model['operations']}
    bound = {}
    for op in sorted(api['operations'], key=lambda v: v['method']):
        name = op['method']
        service = op['service']
        if name in bound or services[service]['operation'] != op['operation']:
            raise ValueError(f'{service} 操作不匹配或重名，请核对实际 SDK')
        if op['operation'] == 'Query':
            inputs = []
            outputs = [dict(path='', className=model['queryClass'], fields=model['queryFields'],
                            manualMapping=model.get('manualMapping', False))]
            request = 'E10QueryRequest'
        else:
            if service not in entries:
                raise ValueError(f'{service} 未提供独立业务契约')
            spec = entries[service]
            inputs, outputs = spec['request'], spec['response']
            request = inputs[0]['className']
            if spec.get('contractStatus') or any(r['unbound'] or r.get('unresolvedRequestProperties') for r in inputs):
                op['blocked'] = '契约未确认或请求项目未绑定'
        if (request != op['request'].split('.')[-1] or outputs[0]['className'] != op['response'].split('.')[-1]):
            raise ValueError(f'{service} Request / Response 与 SDK jar 不一致')
        bound[name] = dict(op, inputs=_fields(op, 'inputs', inputs), outputs=_fields(op, 'outputs', outputs))
    return bound


def verify_sdk(sdk):
    jar = Path(sdk['jar'])
    version = artifact_version(jar)
    if version != sdk['version']:
        raise ValueError(f'SDK 版本不一致，配置 {sdk["version"]}，实际 {version}')
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    if digest != sdk['sha256']:
        raise ValueError('SDK JAR SHA-256 与项目锁定值不一致')
    return jar, version, digest


def load(group, obj, sdk):
    """Resolve a module-qualified type, short type or exact service name."""
    if not re.fullmatch('OAPI_[A-Z0-9]+', group):
        raise ValueError(f'无效 SDK 模块 {group}')
    jar, version, digest = verify_sdk(sdk)
    index = Path(sdk.get('index') or INDEX)
    try:
        with ZipFile(index) as archive:
            metadata = json.loads(archive.read('metadata.json'))
            if metadata['version'] != version or metadata['sha256'] != digest:
                raise ValueError('SDK JAR 与官方契约索引版本或 SHA-256 不一致，请使用对应版本的索引')
            section = json.loads(archive.read(group + '.json'))
    except (KeyError, OSError, BadZipFile) as exc:
        raise ValueError(f'{group} 缺少有效 SDK 索引 {index}') from exc
    routes = section['services']
    found = {r['type'] for r in routes if obj in (r['type'], r['type'][len(group)+1:], r['service'])}
    if len(found) != 1:
        raise ValueError(f'{group} 业务对象或服务 {obj} 不存在或不唯一')
    key = found.pop()
    model = next((o for o in section['types'] if o['type'] == key), None)
    if not model:
        raise ValueError(f'{key} 缺少独立 SDK 模型，不生成 JsonNode 映射')
    api = _probe(jar, sdk['classpath'], group, key)
    operations = _bind(api, model, [r for r in routes if r['type'] == key])
    result = dict(api, operations=operations, version=version, sourceSha256=metadata['sourceSha256'],
                  jarSha256=digest, indexSha256=hashlib.sha256(index.read_bytes()).hexdigest())
    result['digest'] = hashlib.sha256(json.dumps(result, sort_keys=True).encode()).hexdigest()
    return result


def _suggest(kind, edit):
    if kind in ('BigDecimal', 'BigInteger', 'Long', 'Integer', 'Double'):
        return 'number'
    if kind in ('LocalDate', 'LocalDateTime', 'Date'):
        return 'date'
    if kind == 'String':
        return 'input' if edit else 'text'
    if kind == 'Boolean' and not edit:
        return 'text'
    return '待确认'


# Only verified Create bindings from the typed inventory transaction request.
# These are UI suggestions, never data sources, row identities or enabled controls.
_PICKER_HINTS = {
    ('TransactionDocCreateRequest', 'employee_no', '人员编号'): 'employeeSelector',
    ('TransactionDocCreateRequest', 'limit_warehouse_no', '限用仓库编号'): 'warehouseSelector',
    ('TransactionDocCreateDetail', 'stock_in_detail.item_no', '品号'): 'materialSelector / stockSelector',
}


def picker_hint(operation, path, field):
    if (operation != 'create' or field['kind'] != 'String' or field['typeSource'] != 'KTG.Create'
            or not field['owner'].startswith(BASE + '.request.im.')):
        return None
    return _PICKER_HINTS.get((field['owner'].split('.')[-1], path, field['description']))


def document_operations(c):
    """Keep inspect keyed by real SDK method; definitions use the public /void route."""
    return {('void' if name == 'voidOperation' else name): op
            for name, op in c['operations'].items()}


def draft(c, code, module, path=None, permission=None):
    """Render a compilable but deliberately inactive candidate definition."""
    from jinja2 import Environment, FileSystemLoader, StrictUndefined
    if not re.fullmatch('[A-Z][A-Za-z0-9]*', code) or not re.fullmatch('[a-z][a-z0-9]*', module):
        raise ValueError('code 需为 PascalCase，module 需为小写模块名')
    slug = re.sub('(?<!^)(?=[A-Z])', '-', code).lower()
    key = code[0].lower() + code[1:]
    ops = document_operations(c)
    identity = ', '.join(ops.get('read', {}).get('inputs', {})) or '无明确 Read 键'
    groups = []
    for operation in ('query', 'read', 'create', 'update'):
        if operation not in ops:
            continue
        edit = operation in ('create', 'update')
        direction = 'inputs' if edit else 'outputs'
        rows = []
        for alias, field in ops[operation][direction].items():
            area = ('editLine' if '.' in alias else 'editHeader') if edit else (
                'list' if operation == 'query' else 'line' if '.' in alias else 'header')
            if operation == 'update':
                area = 'updateLine' if '.' in alias else 'updateHeader'
            source = field['typeSource']
            rows.append(dict(field, path=alias, area=area, hint=_suggest(field['kind'], edit),
                             uncertain=source.startswith('default.String') or source == 'unknown',
                             picker=picker_hint(operation, alias, field), deep=alias.count('.') > 1))
        groups.append(dict(name=operation, direction=direction, fields=rows))
    env = Environment(loader=FileSystemLoader(HERE / 'helpers'), undefined=StrictUndefined,
                      trim_blocks=True, lstrip_blocks=True, keep_trailing_newline=True)
    env.filters['literal'] = lambda s: json.dumps(s, ensure_ascii=False)
    return env.get_template('draft.java.j2').render(
        c=dict(c, operations=ops), identity=identity, code=code, module=module, groups=groups, supported=SUPPORTED, labels=LABELS,
        path=path or f'{module}/{slug}', permission=permission or f'{module}:{key}')
