"""Render static Vue 2 source against ErpDocumentV2. No runtime schema reader."""
import json
import re
import subprocess

# ErpDocumentV2/*Selector.vue display fields, in component order. These specify
# the shape an adapter can expose, not a backend route or a unique identity.
PICKERS = {
    'supplyCenterSelector': ('omRegionId', 'supplyCenterName'),
    'supplierSelector': ('supplierNo', 'supplierName', 'supplierFullName'),
    'employeeSelector': ('employeeCode', 'employeeName', 'adminUnitCode', 'adminUnitName'),
    'docTypeSelector': ('docTypeNo', 'docTypeName', 'docTypeFullName'),
    'warehouseSelector': ('warehouseCode', 'warehouseName'),
    'itemSelector': ('itemCode', 'itemName', 'specification', 'unitName'),
}
STOCK_FIELDS = {'warehouseName', 'lotCode', 'binCode', 'featureCode', 'inventoryQty', 'unitCode', 'warehouseCode'}
PICKER_PROPS = {
    'splitItem': 'itemSelector', 'lotFilter': 'stock', 'showAvailable': 'stock',
    'keywordOnly': 'itemSelector', 'categoryOptions': 'material', 'typeOptions': 'warehouseSelector',
}
FIELDS = {'input', 'textarea', 'number', 'date', 'dateRange', 'select'} | set(PICKERS)
CELLS = {'text', 'number', 'amount', 'date', 'status'}
READ_ONLY = {'text', 'status', 'amount'}
AREAS = {'search': FIELDS, 'list': CELLS | {'documentNo'}, 'header': CELLS, 'line': CELLS,
         'editHeader': FIELDS, 'editLine': FIELDS | READ_ONLY,
         'updateHeader': FIELDS, 'updateLine': FIELDS | READ_ONLY}
WRITE_ICONS = {'delete': 'delete', 'confirm': 'check', 'disConfirm': 'refresh-left', 'void': 'circle-close'}


def js(value):
    return json.dumps(value, ensure_ascii=False, allow_nan=False).replace('<', '\\u003c')


def valid_key(key):
    return re.fullmatch('[a-zA-Z][a-zA-Z0-9_]*', key) and key not in {'constructor', 'prototype'}


def pairs(entries):
    result = {}
    for entry in entries:
        k, sep, v = entry.partition('=')
        if not sep or not k or not v or k in result:
            raise ValueError(f'需要唯一的 key=value，收到 {entry!r}')
        result[k] = v
    return result


def options(entries):
    return [{'value': k, 'label': v} for k, v in pairs(entries).items()]


def initial(f):
    value = f['initial']
    if f['type'] == 'number':
        value = json.loads(value)
        if type(value) not in (float, int):
            raise ValueError('number 默认值必须是数值')
        js(value)
    if f['type'] == 'select' and value not in pairs(f['options']):
        raise ValueError('select 默认值不在 options 中')
    return value


def capability_key(f):
    if f['type'] == 'itemSelector' and not f['picker']['source']:
        raise ValueError('品号 itemSelector 需要 Picker.source')
    if f['type'] in PICKERS:
        return f['picker']['source'] or f['type']
    if f['dictType']:
        return 'dict'
    if f['optionSource']:
        return 'unit'
    return None


def binding(f, capabilities):
    key = capability_key(f)
    if not key:
        return None
    if key not in capabilities:
        raise ValueError(f'目标项目未登记公共能力 {key}')
    cap = capabilities[key]
    required = ['import', 'export', 'url', 'method', 'permission', 'fields', 'displayField', 'valueField']
    if any(not cap.get(k) for k in required):
        raise ValueError(f'{key} 公共能力绑定不完整，需提供 {required}')
    if not valid_key(cap['export']) or not re.fullmatch(r'[a-zA-Z0-9@_./-]+', cap['import']):
        raise ValueError('公共能力导入无效')
    if not isinstance(cap['fields'], list) or not all(map(valid_key, cap['fields'])) or not {cap['valueField'], cap['displayField']} <= set(cap['fields']):
        raise ValueError('公共能力 fields 缺少值字段或名称字段')
    return cap


def check_picker(f, names, cap):
    f.pop("itemSource", None)
    p = f['picker']
    if f['type'] == 'itemSelector':
        source = cap.get('itemSource', p['source'])
        if source not in ('material', 'stock'):
            raise ValueError('品号来源需登记为 material 或 stock')
        if p['splitItem'] and p['keywordOnly']:
            raise ValueError('splitItem 与 keywordOnly 不能同时启用')
        f['itemSource'] = source
    for key, component in PICKER_PROPS.items():
        if p[key] and component not in (f['type'], f.get('itemSource')):
            raise ValueError(f'Picker.{key} 仅用于 {component}')
    if f['type'] not in PICKERS:
        if any(p[k] for k in ('source', 'rowKey', 'fill', 'valueField', 'displayField',
                             'multiple', 'fixedFilters', 'hiddenFilters')) or p['pageSize'] != 20 or not p['allowPageSizeChange'] or p['fields'] != ['@columns']:
            raise ValueError('普通字段不能设置 Picker')
        return
    if p['source'] and not valid_key(p['source']):
        raise ValueError('Picker.source 需要合法的加载函数名')
    if cap.get('pagination') != 'rows-total' or not isinstance(cap.get('filters'), list):
        raise ValueError('选择器需登记 rows-total 分页契约和 filters')
    if not isinstance(cap.get('pageSizeMax'), int) or p['pageSize'] > cap['pageSizeMax']:
        raise ValueError('选择器 pageSize 超过登记的分页上限')
    if not set(pairs(p['fixedFilters'])) <= set(cap['filters']) or not set(p['hiddenFilters']) <= set(cap['filters']):
        raise ValueError('公共 Picker 不支持该查询条件')
    if f.get('itemSource') == 'stock':
        if p['rowKey'] and p['rowKey'] != cap.get('rowKey'):
            raise ValueError('库存 Picker 必须使用已登记的行身份')
        if not p['valueField'] and f['path'].split('.')[-1] != 'item_no':
            raise ValueError('库存 Picker 仅品号支持默认回填，其他目标须明确 valueField')
    p['rowKey'] = p['rowKey'] or cap.get('rowKey', '')
    p['valueField'] = p['valueField'] or cap['valueField']
    if not valid_key(p['rowKey']) or p['pageSize'] < 1:
        raise ValueError('Picker 需明确 rowKey 和正数 pageSize')
    for key in ('typeOptions', 'categoryOptions'):
        pairs(p[key])
    if p['fields'] == ['@columns']:
        p['fields'] = list(cap['fields'])
    if not set(p['fields']) <= set(cap['fields']):
        raise ValueError('公共 Picker.fields 包含接口未返回的字段')
    visible = set(PICKERS[f['type']])
    if f.get('itemSource') == 'stock':
        visible.update(STOCK_FIELDS)
    if p['showAvailable']:
        visible.add('availableQty')
    if p['categoryOptions']:
        visible.add('itemTypeName')
    if not visible <= set(cap['fields']):
        raise ValueError(f'选择器缺少显示字段 {sorted(visible - set(cap["fields"]))}')
    keys = set(p['fields'])
    if not all(map(valid_key, keys)) or len(keys) != len(p['fields']):
        raise ValueError('Picker.fields 需要唯一合法列名')
    for key in ('rowKey', 'valueField'):
        if p[key] not in keys:
            raise ValueError(f'Picker.{key} 必须指定且存在于 fields')
    mapping = pairs(p['fill'])
    if not mapping.keys() <= keys or not set(mapping.values()) <= names - {f['name']}:
        raise ValueError('Picker.fill 应从 fields 映射到本区域的其他字段')
    if len(set(mapping.values())) != len(mapping):
        raise ValueError('Picker.fill 不能重复写入同一字段')
    if p['displayField'] and p['displayField'] not in mapping.values():
        raise ValueError('Picker.displayField 必须是 fill 回填的目标字段')
    if not all(map(valid_key, [*pairs(p['fixedFilters']), *p['hiddenFilters']])):
        raise ValueError('Picker 过滤项名称无效')
    if p['multiple'] and (f['area'] not in ('editLine', 'updateLine') or f['type'] != 'itemSelector'
                          or p['displayField'] or f['readonly']):
        raise ValueError('多选仅限独立库存或物料弹窗追加编辑明细，明细展示 valueField')


def check_field(f, names, ops, capabilities):
    area, kind = f['area'], f['type']
    editing = area in ('editHeader', 'editLine', 'updateHeader', 'updateLine')
    if kind not in AREAS.get(area, set()) or not valid_key(f['name']) or not f['label'].strip():
        raise ValueError(f'检查名称、label 和区域 type，可用 {sorted(AREAS.get(area, set()))}')
    if kind in ('date','dateRange') and f['kind'] not in ('String','LocalDate','LocalDateTime','OffsetDateTime'):
        raise ValueError('日期控件无法映射 ' + f['kind'])
    if kind in ('amount','number') and f['kind'] not in ('BigDecimal','BigInteger','Integer','Long','Double'):
        raise ValueError('数值控件需 SDK 数值字段，实际为 ' + f['kind'])
    if kind == 'documentNo' and 'read' not in ops:
        raise ValueError('documentNo 需启用 read，否则使用 text')
    if (kind == 'dateRange') != (area == 'search' and f['operator'] == 'range'):
        raise ValueError('dateRange 仅用于 range 查询')
    if any(f[k] for k in ('width', 'minWidth', 'fixed')) and area not in ('line', 'list', 'editLine', 'updateLine'):
        raise ValueError('布局属性仅适用于列')
    if min(f['width'], f['minWidth']) < 0 or f['fixed'] not in ('', 'left', 'right'):
        raise ValueError('检查列宽和 fixed')
    if (f['readonly'] or f['required'] or f['initial']) and not editing:
        raise ValueError('required、readonly、initial 仅用于编辑')
    if f['required'] and kind in READ_ONLY:
        raise ValueError('编辑只读列不支持 required，改用禁用的 Field')
    if f['placeholder'] and ((area != 'search' and not editing) or kind in READ_ONLY or f['picker']['multiple']):
        raise ValueError('placeholder 仅用于可显示提示的表单字段')
    if f['dictType'] and not re.fullmatch('[a-zA-Z][a-zA-Z0-9_-]*', f['dictType']):
        raise ValueError('dictType 需要已核实的静态字典名')
    if f['optionSource'] not in ('', 'unit', 'mesUnit'):
        raise ValueError('未登记的 optionSource，请使用 unit')
    if (f['dictType'] or f['optionSource']) and f['kind'] != 'String':
        raise ValueError('公共字典和 单位选项只支持 String 字段')
    if sum(bool(f[k]) for k in ('options', 'dictType', 'optionSource')) != int(kind == 'select'):
        raise ValueError('仅 select 可选且必须指定 options、dictType 或 optionSource 之一')
    pairs(f['options'])
    if f['initial']:
        initial(f)
    check_picker(f, names, binding(f, capabilities))


def validate(d):
    ops = {o['value'] for o in d['ops']}
    if 'query' not in ops or d['pageSize'] <= 0:
        raise ValueError(f"{d['code']} V2 List 需要 query 和正数 pageSize")
    missing = {o['value'] for o in d['ops'] if o.get('mode')=='MISSING'}
    dual = {'create', 'update'} <= ops
    for op in d['ops']:
        if op['value'] not in ('create', 'update') and (op['saveLabel'] or op['continueLabel']):
            raise ValueError('saveLabel 和 continueLabel 仅适用于编辑操作')
    names = {area: set() for area in AREAS}
    for f in d['fields']:
        area = f['area']
        if area not in names or f['name'] in names[area]:
            raise ValueError(f"{d['code']} {area} {f['path']} 区域无效或字段重名")
        names[area].add(f['name'])
    for f in d['fields']:
        try:
            targets = names[f['area']]
            if f['currentFactoryName'] and (f['area'] != 'header' or f['type'] != 'text' or f['name'] in names['editHeader']):
                raise ValueError('currentFactoryName 仅用于新增时只读的 header 文本字段')
            if f['area'] == 'editHeader' and f['type'] == 'docTypeSelector':
                if not re.fullmatch(r'[A-Za-z0-9_]+[.][A-Za-z0-9_]+', d.get('program', '')):
                    raise ValueError('单据类型选择器需要 @Document.program')
                fixed = pairs(f['picker']['fixedFilters'])
                if 'program' in fixed or 'doc_category' in fixed:
                    raise ValueError('程序编号和单据性质由 @Document.program 决定')
                f['headerBindings'] = []
                for value in fixed.values():
                    if value.startswith('$header.') and value[8:] in targets - {f['name']}:
                        f['headerBindings'].append(value[8:])
                    elif value.startswith('$') and value != '$factory':
                        raise ValueError(f'无效表头绑定 {value}')
                if 'om_site_id' in fixed and fixed['om_site_id'] != '$factory':
                    raise ValueError('工厂需要绑定 $factory')
                f['documentCode'] = d['code']
            elif f['type'] == 'docTypeSelector':
                raise ValueError('单据类型选择器仅支持新增表头')
            elif f['type'] in PICKERS:
                for value in pairs(f['picker']['fixedFilters']).values():
                    if value.startswith('$header.') and (f['area'] != 'editHeader' or value[8:] not in targets - {f['name']}):
                        raise ValueError(f'无效表头绑定 {value}')
            if f['area'] == 'editHeader' and f['type'] in PICKERS:
                targets = targets | names['header']
            if f['area'] in ('editLine', 'updateLine') and f['type'] in PICKERS:
                targets = targets | names['line']
            check_field(f, targets, ops, d.get('capabilities', {}))
        except ValueError as exc:
            raise ValueError(f"{d['code']} {d['object']} {f['area']}/{f['path']} V2 {f['type']}: {exc}") from exc
    if 'query' not in missing and 'read' in ops and not any(f['type'] == 'documentNo' for f in d['fields']):
        raise ValueError(f"{d['code']} read 需要 List.documentNo 入口")
    if ops & (WRITE_ICONS.keys() | {'print'}) and 'read' not in ops:
        raise ValueError(f"{d['code']} 详情动作需要 read")
    for area in ('editLine', 'updateLine'):
        if sum(f['picker']['multiple'] for f in d['fields'] if f['area'] == area) > 1:
            raise ValueError(f"{d['code']} {area} onAdd 仅支持一个多选入口")
    for op in d['ops']:
        tools = op.get('lineTools', [])
        qty, warehouse = op.get('quantityField'), op.get('warehouseField')
        if not (tools or qty or warehouse):
            continue
        if op['value'] not in ('create', 'update') or not tools or set(tools) - {'bom', 'workOrder', 'stock'}:
            raise ValueError('lineTools 仅用于新增或修改，支持 bom、workOrder、stock')
        prefix = 'update' if dual and op['value'] == 'update' else 'edit'
        lines = [f for f in d['fields'] if f['area'] == prefix + 'Line']
        stocks = [f for f in lines if f.get('itemSource') == 'stock' and not f['picker']['multiple']]
        if len(stocks) != 1 or not any(f['name'] == qty and f['type'] == 'number' for f in lines):
            raise ValueError('lineTools 需要一个库存来源的行内 itemSelector 和数字明细 quantityField')
        if warehouse and warehouse not in names[prefix + 'Header']:
            raise ValueError('warehouseField 必须是当前表头字段')
    if not dual and (names['updateHeader'] or names['updateLine']):
        raise ValueError('updateHeader、updateLine 用于同时启用新增与修改的定义')

    if 'update' in ops and not missing.intersection({'update','read'}):
        if 'read' not in ops:
            raise ValueError('update 需要读取原单')
        projection = {(f['area'], f['path']): f for f in d['fields']}
        prefix = 'update' if dual else 'edit'
        identity = projection.get((prefix + 'Header', d['identity']))
        if not identity:
            raise ValueError('update 缺少只读单据身份')
        for f in d['fields']:
            if f['area'] not in (prefix + 'Header', prefix + 'Line'):
                continue
            area = 'header' if f['area'] == prefix + 'Header' else 'line'
            source = projection.get((area, f['path']))
            if not source or source['kind'] != f['kind'] or source['name'] != f['name']:
                raise ValueError(f"update 需要同类型读取字段 {area}.{f['path']}")
            if area == 'header' and identity['name'] in pairs(f['picker']['fill']).values():
                raise ValueError('update 单据身份不能由选择器回填')
            if f['path'] == d['identity'] and not f['readonly']:
                raise ValueError('update 单据身份必须只读')


def selector(f):
    p = f['picker']
    config = {k: p[k] for k in ('rowKey', 'pageSize', 'allowPageSizeChange')}
    if f['type'] == 'itemSelector':
        config['source'] = f['itemSource']
    for key in PICKER_PROPS:
        if p[key]:
            config[key] = options(p[key]) if key.endswith('Options') else p[key]
    if p['hiddenFilters']:
        config['hiddenFilters'] = p['hiddenFilters']
    if f['type'] == 'docTypeSelector':
        config['fixedFilters'] = {'documentCode': f['documentCode'], 'fieldPath': f['path']}
        config['headerBindings'] = f['headerBindings']
    elif p['fixedFilters']:
        config['fixedFilters'] = pairs(p['fixedFilters'])
    fill = pairs(p['fill'])
    bindings = {}
    if f['area'] in ('editLine', 'updateLine'):
        bindings = {f['name']: p['valueField'], **{dst: src for src, dst in fill.items()}}
    return dict(props=config, source=capability_key(f), fill=fill, bindings=bindings)


def field(f):
    p = f['picker']
    data = {'field': f['name'], 'label': f['label'], 'type': 'text' if p['multiple'] else f['type']}
    if f['currentFactoryName']:
        data['currentFactoryName'] = True
    if not f['print']:
        data['print'] = False
    for k in ('width', 'minWidth', 'fixed', 'required', 'placeholder'):
        if f[k] and not (k == 'required' and p['multiple']):
            data[k] = f[k]
    if f['readonly'] and f['type'] not in READ_ONLY:
        data['props'] = {'disabled': True}
    if f['options'] or f['dictType'] or f['optionSource']:
        data['options'] = options(f['options'])
    inline = f['type'] in PICKERS and not p['multiple']
    if inline:
        data['valueField'] = p['valueField']
        if p['displayField']:
            data['displayField'] = p['displayField']
    return dict(props=data, picker=selector(f) if inline else None)


def document_fields(fields, editors):
    """One ordered definition per header/line key. Keep operation-specific input contracts."""
    groups = {'headerFields': {}, 'detailColumns': {}}
    sources = [('view', 'header', 'line')]
    for key, editor in editors.items():
        editor['mode'] = 'add' if key == 'create' else 'edit'
        sources.append((editor['mode'], editor['header'], editor['line']))
    for mode, header, line in sources:
        for group, area in zip(groups.values(), (header, line)):
            for col in fields[area]:
                props = col['props'].copy()
                name, label = props.pop('field'), props.pop('label')
                entry = group.setdefault(name, dict(field=name, label=label, layout={}, modes={}))
                for key in ('width', 'minWidth', 'fixed', 'print', 'currentFactoryName'):
                    if key in props:
                        entry['layout'].setdefault(key, props.pop(key))
                entry['modes'][mode] = dict(props=props, picker=col['picker'])
                display = props.get('displayField')
                if display and not display.startswith('_display_') and 'view' in entry['modes']:
                    entry['modes']['view']['props'].setdefault('displayField', display)
    return {key: list(group.values()) for key, group in groups.items()}


def model(d):
    ops = {op['value']: dict(op, acl=d['permission'] + ':' + op['permission'],
                             client={'delete': 'remove', 'void': 'voidOperation'}.get(op['value'], op['value']))
           for op in d['ops']}
    missing = {k for k in ('create','update') if k in ops and ops[k].get('mode')=='MISSING'}
    # TODO: 出现其他审核字段时，按单据契约指定表头路径，不在运行时猜测字段别名。
    approval_field = next((f['name'] for f in d['fields']
                           if f['area'] == 'header' and f['path'] == 'approve_status'), None)
    list_approval = next((f['name'] for f in d['fields']
                          if f['area'] == 'list' and f['path'] == 'approve_status'), None)
    buttons = [dict(ops[key], icon='el-icon-' + icon) for key, icon in WRITE_ICONS.items() if key in ops]
    editors = {}
    option_paths = {'search': 'list.searchFields'}
    for key in ('create', 'update'):
        if key not in ops or key in missing:
            continue
        second = bool(editors)
        ref = 'updateEdit' if second else 'edit'
        prefix = 'update' if key=='update' and 'create' in ops else 'edit'
        editors[key] = dict(op=ops[key], ref=ref, header=prefix + 'Header', line=prefix + 'Line',
                            save='saveUpdate' if second else 'save', saved='savedUpdate' if second else 'saved',
                            picker='updatePicker' if second else 'picker', suffix='Update' if second else '',
                            multi=None)
        option_paths[prefix + 'Header'] = ref + '.headerFields'
        option_paths[prefix + 'Line'] = ref + '.detailColumns'
    edit = next((e['op'] for e in editors.values()), None)
    fields = {area: [] for area in AREAS}
    defaults = {area: {} for area in AREAS}
    option_groups, clients, selectors = {}, {}, {}
    components = []
    for f in d['fields']:
        fields[f['area']].append(field(f))
        if f['initial']:
            defaults[f['area']][f['name']] = initial(f)
        source = capability_key(f)
        if not source:
            continue
        cap = d['capabilities'][source]
        client = clients.setdefault(source, dict(cap, alias='client' + str(len(clients))))
        if f['type'] in PICKERS:
            selectors[source] = client
            p = f['picker']
            if not p['multiple']:
                props = fields[f['area']][-1]['props']
                label = p['displayField'] or pairs(p['fill']).get(cap['displayField'])
                if label:
                    props['displayField'] = label
                elif f['area'] in ('editLine', 'updateLine'):
                    # Keep the selected label with its row across copy and remount.
                    label = '_display_' + f['name']
                    props['displayField'] = label
                    fields[f['area']][-1]['picker']['bindings'][label] = cap['displayField']
                else:
                    props['selectedNameField'] = cap['displayField']
            if p['multiple']:
                multi = dict(component=f['type'][0].upper()+f['type'][1:], selector=selector(f),
                             value=p['valueField'])
                editor = next(e for e in editors.values() if f['area'] == e['line'])
                editor['multi'] = multi
                if multi['component'] not in components:
                    components.append(multi['component'])
        else:
            group = option_groups.setdefault((source, f['dictType']),
                                             dict(client=client, arg=f['dictType'], targets=[]))
            group['targets'].append((option_paths[f['area']], f['name']))
    for editor in editors.values():
        columns = fields[editor['line']]
        # Document already strips displayOnly columns. These labels have no column.
        editor['displayTargets'] = [col['props']['displayField'] for col in columns
                                    if col['props'].get('displayField', '').startswith('_display_')]
    return dict(d=d, imports=d['imports'], ops=ops, edit=edit, buttons=buttons, fields=fields, approval_field=approval_field, list_approval=list_approval,
                document=document_fields(fields, editors), editors=editors, components=components, defaults=defaults,
                multi=next(iter(editors.values()))['multi'] if editors else None, clients=clients, selectors=selectors,
                option_groups=list(option_groups.values()), js=js)


def render(d, env):
    context = model(d)
    templates = {'api': 'api.js', 'index': 'index.vue', 'model': 'model.js', 'business': 'business.js'}
    return {key: env.get_template('frontend/' + name + '.j2').render(**context)
            for key, name in templates.items()}


def verify_extension(file, ui):
    """Parse, never execute, the user-owned ES module. Node's built-in parser works without npm."""
    if not file.exists():
        return
    if file.is_symlink() or not file.is_file():
        raise ValueError(f'{file} 人工扩展路径无效')
    result = subprocess.run(['node', '--experimental-vm-modules', '-e', """
const vm = require('node:vm')
const moduleText = require('node:fs').readFileSync(0, 'utf8')
const source = new vm.SourceTextModule(moduleText)
// Link against inert export names. Function declarations are initialized by linking,
// so the configure signature can be checked before top-level statements execute.
const names = [...new Set(['default', ...moduleText.matchAll(/[A-Za-z_$][A-Za-z_$0-9]*/g)].map(x => typeof x === 'string' ? x : x[0]))]
source.link(() => new vm.SyntheticModule(names, () => {})).then(() => {
  if (typeof source.namespace.configure !== 'function') process.exitCode = 1
})
"""], input=file.read_text(), capture_output=True, text=True)
    if result.returncode:
        raise ValueError(f'{file} 需使用 export function configure(...) 声明，请检查语法和模块绑定。{result.stderr[:500]}')
