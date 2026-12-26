"""SDK maintainers only. Package verified official metadata for offline distribution."""
import argparse
import hashlib
import json
from pathlib import Path
import sys
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from catalog import artifact_version


def pack(repo, jar, output):
    docs = repo / 'docs/contracts/digiwin-e10'
    sha = hashlib.sha256((docs / 'source/IntegrationObjects.zip').read_bytes()).hexdigest()
    index = json.loads((repo / 'scripts/e10-generated-contracts.json').read_text(encoding='utf8'))
    groups = {}
    for model in index['groups']:
        name = model['group']
        routes = json.loads((docs / 'groups' / (name + '.json')).read_text(encoding='utf8'))
        if routes['group'] != name or any(data['sourceSha256'] != sha for data in (index, model, routes)):
            raise ValueError(f'{name} 官方归档与生成索引摘要不一致，请先检查 SDK')
        services = [{k: s[k] for k in ('type', 'service', 'operation')} for s in routes['services']]
        groups[name] = dict(services=services, types=model['types'])
    metadata = dict(sourceSha256=sha, version=artifact_version(jar),
                    sha256=hashlib.sha256(jar.read_bytes()).hexdigest())
    with ZipFile(output, 'w') as archive:
        for name, value in sorted(dict(groups, metadata=metadata).items()):
            data = json.dumps(value, ensure_ascii=False, separators=(',', ':')).encode('utf8')
            archive.writestr(ZipInfo(name + '.json'), data, compress_type=ZIP_DEFLATED)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ('repo', 'jar', 'output'):
        parser.add_argument(key, type=Path)
    args = parser.parse_args()
    pack(args.repo, args.jar, args.output)
