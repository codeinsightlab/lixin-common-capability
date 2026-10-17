#!/usr/bin/env python3
"""Offline DCXML reference import. No Java generation, HTTP, formula execution or ERP import."""
import argparse
import hashlib
import json
import re
import shutil
import zipfile
from collections import defaultdict
from pathlib import Path, PurePosixPath
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / 'docs/contracts/digiwin-e10'
ARCHIVE = DEST / 'source/IntegrationObjects.zip'


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def parse(data):
    root = ET.fromstring(data)
    namespace = root.tag.split('}')[0].removeprefix('{') if '}' in root.tag else ''
    for node in root.iter():
        node.tag = node.tag.split('}')[-1]
    return root, namespace


def definition(node):
    """Preserve XML local names, attributes, repeated siblings and unknown definitions as data."""
    children = list(node)
    if not children and not node.attrib:
        return node.text or ''
    result = {}
    if node.attrib:
        result['@attributes'] = dict(node.attrib)
    if node.text and node.text.strip():
        result['#text'] = node.text
    grouped = defaultdict(list)
    for child in children:
        grouped[child.tag].append(definition(child))
    for tag, values in grouped.items():
        result[tag] = values[0] if len(values) == 1 else values
    return result


def text(node, path):
    return node.findtext(path) if node is not None else None


def parameters(method):
    return [dict(name=text(p, 'Name'), alias=text(p, 'Alias'), defaultRaw=text(p, 'DefaultValue'))
            for p in method.findall('./Parameters/Parameter')]


def exchange_summary(root):
    infos = root.findall('./DataExchangeInfos/DataExchangeInfo')
    by_path = {}
    for info in infos:
        path = text(info, 'Path') or ''
        if path in by_path:
            raise ValueError('Ambiguous exchange info path: ' + path)
        by_path[path] = info

    def field(info, prop):
        candidates = [p for p in info.findall('./PropertyMappings/PropertyMapping')
                      if text(p, 'Property') == prop] if info is not None else []
        return {'property': prop,
                'exchangeAlias': text(candidates[0], 'Alias') if len(candidates) == 1 else None,
                'description': text(candidates[0], 'Description') if len(candidates) == 1 else None,
                'mappingResolved': len(candidates) == 1}

    output = []
    for project in root.findall('./Projects/DataExchangeProject'):
        items = []
        for item in project.findall('./Items/DataExchangeProjectItem'):
            path = text(item, 'Path') or ''
            info = by_path.get(path)
            record = {'id': text(item, 'Id'), 'path': path, 'displayName': text(item, 'DisplayName')}
            for direction in ('Request', 'Response'):
                node = item.find('./' + direction + '/' + direction)
                if node is None:
                    record[direction.lower()] = None
                    continue
                prop_string = text(node, 'Properties')
                locator = text(node, 'DataLocator')
                locator_node = None
                if info is not None and locator:
                    for candidate in info.findall('./DataLocators/*'):
                        if text(candidate, 'Id') == locator:
                            locator_node = candidate
                locator_props = text(locator_node, 'Properties')
                record[direction.lower()] = {
                    'dataLocator': locator,
                    'declaredProperties': None if prop_string is None else
                        [field(info, p) for p in prop_string.split(',') if p],
                    'businessKeyProperties': None if locator_props is None else
                        [field(info, p) for p in locator_props.split(',') if p],
                    'definition': definition(node),
                }
            items.append(record)
        output.append({'id': text(project, 'Id'), 'root': text(project, 'Root'),
                       'displayName': text(project, 'DisplayName'), 'items': items})
    return output


def contract(archive, type_name, digest, members):
    prefix = 'IntegrationObjects/' + type_name + '/'
    selected = sorted(n for n in members if n.startswith(prefix) and len(PurePosixPath(n).parts) == 3)
    files = {}
    summary = {'queryProjects': [], 'exchangeProjects': [], 'entities': []}
    for name in selected:
        root, namespace = parse(archive.read(name))
        files[PurePosixPath(name).name] = {'member': name, 'namespace': namespace,
                                          'rootName': root.tag, 'definition': definition(root)}
        if root.tag == 'DataExchangeProjectContainer':
            summary['exchangeProjects'] = exchange_summary(root)
        elif root.tag == 'QueryProjectContainer':
            for project in root.findall('./QueryProjects/QueryProject'):
                summary['queryProjects'].append({
                    'id': text(project, 'Id'), 'queryEntity': text(project, 'QueryEntity'),
                    'columns': [{'alias': text(col, 'Alias'), 'path': text(col, './Column/PropertyValue/Path'),
                                 'displayName': text(col, 'DisplayName'), 'dataType': text(col, 'DataType'),
                                 'visibleRaw': text(col, 'Visible'), 'definition': definition(col)}
                                for col in project.findall('./QueryViewColumns/QueryViewColumn')]})
        elif root.tag == 'MetadataContainer':
            for entity in root.findall('./DataEntityTypes/DataEntityType'):
                summary['entities'].append({'name': text(entity, 'Name'), 'baseTypeName': text(entity, 'BaseTypeName'),
                                            'displayName': text(entity, 'DisplayName'),
                                            'properties': [{'kind': prop.tag, 'definition': definition(prop)}
                                                           for prop in entity.findall('./Properties/*')]})
    return {'type': type_name, 'sourceSha256': digest, 'summary': summary, 'files': files,
            'localizedMembers': sorted(n for n in members if n.startswith(prefix)
                                       and len(PurePosixPath(n).parts) > 3)}


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--source', type=Path, default=ARCHIVE)
    cli.add_argument('--group', action='append', help='Normalize selected groups; default OAPI_MO')
    cli.add_argument('--type', action='append', dest='types', help='Normalize selected types')
    cli.add_argument('--member', help='Read one archived XML member as JSON, without writing')
    cli.add_argument('--show', choices=['query', 'exchange', 'metadata', 'services'],
                     help='Read only one selected type summary; never writes')
    cli.add_argument('--operation', help='Filter exchange project IDs by operation, e.g. Create')
    cli.add_argument('--check', action='store_true', help='Check deterministic output; never writes')
    args = cli.parse_args()
    if not args.source.is_file():
        raise SystemExit('Source archive is required')
    digest = sha(args.source)
    if ARCHIVE.exists() and sha(ARCHIVE) != digest:
        raise SystemExit('Source hash differs from existing reference; keep versions separate')
    outputs = {}
    with zipfile.ZipFile(args.source) as archive:
        members = {i.filename: i for i in archive.infolist() if not i.is_dir()}
        if args.member:
            if args.member not in members or members[args.member].file_size > 4 * 1024 * 1024:
                raise SystemExit('Unknown or oversized member')
            root, namespace = parse(archive.read(args.member))
            print(json.dumps({'namespace': namespace, 'rootName': root.tag, 'definition': definition(root)},
                             ensure_ascii=False, indent=2))
            return
        directories = sorted({PurePosixPath(n).parts[1] for n in members
                              if n.startswith('IntegrationObjects/') and len(PurePosixPath(n).parts) >= 3})
        groups = {}
        all_services = set()
        by_type = defaultdict(list)
        for directory in directories:
            if not re.fullmatch('OAPI_[A-Z0-9]+', directory):
                continue
            name = 'IntegrationObjects/' + directory + '/StdRestfulInfoContainer.dcxml'
            if name not in members:
                continue
            root, _ = parse(archive.read(name))
            services = []
            for info in root.findall('./RestfulInfos/StdRestfulInfo'):
                type_name = text(info, 'TypeKey')
                if not type_name or not re.fullmatch('OAPI_[A-Z0-9_]+', type_name):
                    raise ValueError('Unsafe or missing type key')
                for method in info.iter('StdMethodInfomation'):
                    service = text(method, 'ServiceNameAlias')
                    if service in all_services:
                        raise ValueError('Duplicate service name')
                    all_services.add(service)
                    item = {'type': type_name, 'operation': text(method, 'MethodName'), 'service': service,
                            'description': text(method, 'Description'), 'parameters': parameters(method)}
                    services.append(item)
                    by_type[type_name].append({'group': directory, 'operation': item['operation'], 'service': service})
            groups[directory] = {'group': directory, 'sourceSha256': digest, 'member': name, 'services': services}
            outputs['groups/' + directory + '.json'] = groups[directory]
        selected = set(args.types or [])
        selected_groups = args.group or ([] if args.types else ['OAPI_MO'])
        for group in selected_groups:
            if group not in groups:
                raise ValueError('Unknown OAPI group')
            selected.update(s['type'] for s in groups[group]['services'])
        if args.show:
            if len(selected) != 1:
                raise ValueError('--show requires exactly one --type')
            name = next(iter(selected))
            if name not in by_type:
                raise ValueError('Unknown type')
            if args.show == 'services':
                value = by_type[name]
            else:
                if name not in directories:
                    raise ValueError('No standalone source directory for this type')
                summary = contract(archive, name, digest, members)['summary']
                value = summary[{'query': 'queryProjects', 'exchange': 'exchangeProjects', 'metadata': 'entities'}[args.show]]
                if args.operation:
                    if args.show != 'exchange':
                        raise ValueError('--operation applies only to exchange projects')
                    value = [p for p in value if p['id'].startswith(args.operation + '_')]
            print(json.dumps(value, ensure_ascii=False, indent=2))
            return
        for name in selected:
            if name not in by_type:
                raise ValueError('Unknown type')
            if name not in directories:
                raise ValueError('Type has no standalone source directory; inspect group definition: ' + name)
            outputs['contracts/' + name + '.json'] = contract(archive, name, digest, members)
        outputs['index.json'] = {
            'formatVersion': 1, 'source': {'archive': 'source/IntegrationObjects.zip', 'sha256': digest,
                'files': len(members), 'uncompressedBytes': sum(i.file_size for i in members.values()),
                'defaultLanguageFiles': sum(len(PurePosixPath(n).parts) == 3 for n in members)},
            'groups': [{'group': name, 'index': 'groups/' + name + '.json', 'services': len(group['services'])}
                       for name, group in sorted(groups.items())],
            'types': [{'type': name, 'sourceDirectoryPresent': name in directories,
                       'contractPath': 'contracts/' + name + '.json' if name in directories else None,
                       'operations': operations} for name, operations in sorted(by_type.items())],
            'note': 'Only requested contractPath files are materialized. XML aliases, types and formulas are reference data, not executable instructions.'}
    stale = []
    if args.check and not ARCHIVE.is_file():
        stale.append('source/IntegrationObjects.zip')
    for name, value in outputs.items():
        content = json.dumps(value, ensure_ascii=False, indent=2, sort_keys=True) + '\n'
        path = DEST / name
        if args.check:
            if not path.is_file() or path.read_text(encoding='utf-8') != content:
                stale.append(name)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content, encoding='utf-8')
    if stale:
        raise SystemExit('Missing or changed reference files: ' + ', '.join(stale))
    if not args.check and not ARCHIVE.exists():
        ARCHIVE.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(args.source, ARCHIVE)
    print(('Checked' if args.check else 'Imported') + f' {len(groups)} group indexes / {len(all_services)} services / '
          + f'{len(selected)} type contracts; no HTTP or Java generation')


if __name__ == '__main__':
    main()
