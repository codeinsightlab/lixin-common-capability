#!/usr/bin/env python3
"""Compile every E10 README/guide/Skill Java block against the packaged JAR; never execute examples."""
import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--jar', type=Path, default=ROOT / 'lixin-common-capability-digiwin-e10/target/lixin-common-capability-digiwin-e10-0.1.0-SNAPSHOT.jar')
    parser.add_argument('--classpath-file', required=True, type=Path, help='Maven dependency:build-classpath with includeScope=runtime')
    parser.add_argument('--self-test', action='store_true', help='Also prove that the removed isHttpSuccess API is rejected')
    args = parser.parse_args()
    java_home = os.environ.get('JAVA_HOME')
    javac = str(Path(java_home) / 'bin/javac') if java_home else shutil.which('javac')
    if not javac:
        raise SystemExit('Java 8 javac is required; configure JAVA_HOME')
    version = subprocess.run([javac, '-version'], capture_output=True, text=True, check=True)
    if not re.search(r'javac 1\.8\.', version.stdout + version.stderr):
        raise SystemExit('This check requires Java 8 javac, not merely -source 8')
    if not args.jar.is_file():
        raise SystemExit('Package the E10 module first; JAR is missing')
    dependencies = args.classpath_file.read_text(encoding='utf-8').strip().split(os.pathsep)
    for entry in dependencies:
        if not Path(entry).is_file() or not entry.endswith('.jar'):
            raise SystemExit('Classpath must contain dependency JARs only, never target/classes')
    classpath = os.pathsep.join([str(args.jar.resolve())] + dependencies)
    readme = (ROOT / 'README.md').read_text(encoding='utf-8')
    section = re.search(r'^### 鼎捷 E10\n(.*?)(?=^#{2,3} |\Z)', readme, re.M | re.S)
    if not section:
        raise SystemExit('Missing E10 quick start in README')
    documents = {
        'README E10': (section[1], 1),
        'E10 guide': ((ROOT / 'docs/digiwin-e10.md').read_text(encoding='utf-8'), 5),
        'E10 Skill': ((ROOT / 'skills/digiwin-e10-client-usage-skill.md').read_text(encoding='utf-8'), 4),
    }
    total = 0
    with tempfile.TemporaryDirectory(prefix='e10-doc-compile-') as folder:
        for label, (text, minimum) in documents.items():
            blocks = re.findall(r'```java\n(.*?)```', text, re.S)
            if len(blocks) < minimum:
                raise SystemExit(f'{label}: expected at least {minimum} Java examples, found {len(blocks)}')
            for number, code in enumerate(blocks, 1):
                names = re.findall(r'public final class ([A-Za-z][A-Za-z0-9]*)', code)
                if len(names) != 1:
                    raise SystemExit(label + ' block ' + str(number) + ': provide one complete public final class')
                source = Path(folder) / (names[0] + '.java')
                source.write_text(code, encoding='utf-8')
                result = subprocess.run([javac, '-encoding', 'UTF-8', '-cp', classpath, '-d', folder, str(source)], capture_output=True, text=True, timeout=30)
                if result.returncode:
                    raise SystemExit(label + ' block ' + str(number) + ' failed:\n' + result.stderr)
                total += 1
            print(label + ': ' + str(len(blocks)) + ' examples compiled')
        if args.self_test:
            source = Path(folder) / 'RemovedApiExample.java'
            source.write_text('import com.lixin.capability.digiwin.e10.response.E10OperationBusinessResponse;\n'
                              'class RemovedApiExample { boolean check(E10OperationBusinessResponse<?> response) { return response.isHttpSuccess(); } }\n', encoding='utf-8')
            rejected = subprocess.run([javac, '-encoding', 'UTF-8', '-cp', classpath, str(source)], capture_output=True, text=True, timeout=30)
            if rejected.returncode == 0 or 'isHttpSuccess' not in rejected.stderr:
                raise SystemExit('Removed-API negative compilation check failed')
            print('Removed isHttpSuccess example correctly rejected')
    print('PASS: ' + str(total) + ' Java 8 examples; compilation only, zero HTTP requests')


if __name__ == '__main__':
    main()
