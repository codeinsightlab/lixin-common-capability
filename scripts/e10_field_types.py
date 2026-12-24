"""Offline field typing. Resolve the property in its entity before choosing a JSON representation."""
from collections import defaultdict


SCALARS = {
    'string': 'String', 'text': 'String', 'guid': 'String', 'date': 'String', 'datetime': 'String',
    'decimal': 'BigDecimal', 'int32': 'BigInteger', 'boolean': 'Boolean',
}
READERS = {'String': 'text', 'BigDecimal': 'decimal', 'BigInteger': 'integer', 'Boolean': 'bool',
           'JsonNode': 'value'}
OBSERVED = {'STRING': 'String', 'BOOLEAN': 'Boolean', 'INTEGER': 'BigInteger', 'DECIMAL': 'BigDecimal'}


def scalar(kind, origin, exchange=False):
    reader = READERS[kind]
    if exchange and kind in ('BigDecimal', 'BigInteger', 'Boolean'):
        reader = 'exchange' + reader.capitalize()
    return dict(kind=kind, reader=reader, typeSource=origin)


def query_type(declared, observed):
    """Query numeric definitions take precedence over a sample containing only whole numbers."""
    kind = SCALARS.get((declared or '').lower())
    samples = set(observed) - {'NULL'}
    if kind:
        allowed = {key for key, target in OBSERVED.items() if target == kind}
        if kind == 'BigDecimal':
            allowed.add('INTEGER')
        if samples - allowed:
            return scalar('JsonNode', 'conflict')
        return scalar(kind, 'Query.DataType')
    if len(samples) == 1:
        sample = OBSERVED.get(next(iter(samples)))
        if sample:
            return scalar(sample, 'Query.sample')
    if samples:
        return scalar('JsonNode', 'conflict')
    return scalar('String', 'default.String')


# Source-only evidence, never a runtime dependency. Entries apply exclusively to Create_0001 input.
# KTG-MES E10MoCreatePayload / E10MoProductPayload and OutboundService. Do not copy the
# legacy MO_PRODUCT container alias, workstation_source_type or fields absent in the project.
CREATE_INPUT = {
    ('OAPI_MO_MO', ''): {
        'String': '''extract_mode om_site_id doc_type_no doc_date item_no item_feature_no bom_version
                     bom_date production_department_no is_emergency op_control process_no
                     production_control_department_no production_control_no plan_start_date
                     plan_complete_date picking_by_op_seq plot_no stock_in_warehouse_no project_no
                     stock_in_application workstation_no remark upper_level_wo_no mother_wo_no'''.split(),
        'BigDecimal': ['plan_qty'],
    },
    ('OAPI_MO_MO', 'MO_PRODUCT'): {
        'String': 'output_type item_no item_feature_no warehouse_no remark'.split(),
        'BigDecimal': ['plan_qty'],
    },
    ('OAPI_IM_TRANSACTION_DOC', ''): {
        'String': 'om_site_id doc_type_no doc_date limit_warehouse_no employee_no department_no remark'.split(),
    },
    ('OAPI_IM_TRANSACTION_DOC', 'TRANSACTION_DOC_D'): {
        'String': 'item_no warehouse_no business_unit_no'.split(), 'BigDecimal': ['business_qty'],
    },
}


class ExchangeTypes:
    """One business object and its service-selected Query project. Never join on alias alone."""
    def __init__(self, name, entities, columns, tables, observed):
        self.name = name
        self.columns = defaultdict(set)
        self.observed_text = set()
        self.root_text = set()
        self.tables = defaultdict(set)
        for table in tables:
            mappings = table.get('ColumnMappings', {}).get('ColumnMapping', [])
            for col in mappings if isinstance(mappings, list) else [mappings]:
                if not col.get('Property'):
                    continue
                key = (table['Id'], col['Property'])
                if col.get('DbType'):
                    self.tables[key].add(('Datatable.DbType', col['DbType']))
                elif col.get('BusinessType') in ('ItemCode', 'WarehouseCode', 'LotCode', 'DocNo', 'Remark', 'Quantity'):
                    self.tables[key].add(('Datatable.BusinessType', col['BusinessType']))
        for col in columns:
            sample = observed.get(col.get('alias'), {})
            if col.get('path') and set(sample.get('types', [])) - {'NULL'} == {'STRING'}:
                self.observed_text.add((col['path'], col['alias']))
                # Only a single root reference with matching Alias AND declared metadata property.
                if col['path'].count('.') == 1 and '(' not in col['path']:
                    self.root_text.add((col['path'].replace('.', '_'), col['alias']))
            if col.get('path') and col.get('dataType'):
                self.columns[col['path']].add(col['dataType'])
        self.entity = defaultdict(list)
        for entity in entities:
            for prop in entity['properties']:
                definition = prop['definition']
                self.entity[entity['name'], definition.get('Name')].append(definition)

    def property(self, root, path, name):
        for part in path.split('.') if path else ():
            children = self.entity.get((root, part), ())
            if len(children) != 1 or not children[0].get('ItemDataEntityTypeName'):
                return {}
            root = children[0]['ItemDataEntityTypeName']
        props = self.entity.get((root, name), ())
        return props[0] if len(props) == 1 else {}

    def resolve(self, project, direction, path, prop, alias):
        full = path + '.' + prop if path else prop
        definition = self.property(project['root'], path, prop)
        db = definition.get('DbType')
        kinds = self.columns.get(full, set())
        request = direction == 'request'
        if request and project['id'] == 'Create_0001':
            for kind, aliases in CREATE_INPUT.get((self.name, path), {}).items():
                if alias in aliases:
                    return scalar(kind, 'KTG.Create')
        # The same document identity as E10DocumentKey. Never match a composite key suffix.
        if not path and prop == 'DOC_NO' and alias in ('DOC_NO', 'doc_no'):
            return scalar('String', 'DOC_NO')
        signals = [('Query.Path', k) for k in sorted(kinds)]
        if db:
            signals.append(('Metadata.DbType', db))
        signals.extend(sorted(self.tables.get((project['root'] + '.' + path, prop), ())))
        if not request and (full, alias) in self.observed_text:
            signals.append(('Query.sample', 'String'))
        elif not request and not path and definition.get('Alias') == prop and (prop, alias) in self.root_text:
            signals.append(('Metadata+Query.sample', 'String'))
        candidates = set()
        for source, declared in signals:
            if source == 'Datatable.BusinessType':
                candidates.add('BigDecimal' if declared == 'Quantity' else 'String')
            else:
                candidates.add(SCALARS.get(declared.lower()))
        if not candidates or candidates == {None}:
            return scalar('String', 'default.String')
        if len(candidates) > 1:
            return scalar('JsonNode', 'conflict')
        kind = candidates.pop()
        origin = '+'.join(src + ':' + dt for src, dt in signals)
        # Query flags alone cannot distinguish true from "True" on a write.
        if request and kind == 'Boolean':
            return scalar('String', 'default.String:unconfirmed-wire:' + origin)
        return scalar(kind, origin, exchange=not request)
