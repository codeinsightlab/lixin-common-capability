"""Plan all documents before touching either project. Stage on each destination's volume."""
import difflib
import hashlib
import json
import os
from pathlib import Path
import tempfile
import unicodedata


def digest(data):
    return hashlib.sha256(data).hexdigest()


def safe(root, rel):
    path = Path(rel)
    if not path.parts or path.is_absolute() or '..' in path.parts or '\\' in str(rel):
        raise ValueError('非法相对目录 ' + str(rel))
    target = root / path
    if any(p.is_symlink() for p in (target, *target.parents)):
        raise ValueError('禁止符号链接 ' + str(target))
    if not target.resolve().is_relative_to(root.resolve()):
        raise ValueError('目标越界 ' + str(target))
    for parent in target.parents:
        if parent.exists():
            if not parent.is_dir():
                raise ValueError('父路径不是目录 ' + str(parent))
            break
    return target


def current(path):
    safe(path.parent, path.name)
    if path.exists():
        if not path.is_file():
            raise ValueError('不是普通文件 ' + str(path))
        return path.read_bytes()
    return None


def target_of(roots, key):
    side, _, rel = key.partition('/')
    if side not in roots:
        raise ValueError('未知工程 ' + side)
    return safe(Path(roots[side]), rel)


class Batch:
    def __init__(self, preview=False):
        self.preview = preview
        self.paths = set()
        self.changes = {}
        self.errors = []
        self.observed = {}

    def claim(self, target):
        key = unicodedata.normalize('NFC', str(target.resolve())).casefold()
        if key in self.paths or any(k.startswith(key+'/') or key.startswith(k+'/') for k in self.paths):
            raise ValueError('目标路径重复或嵌套 ' + str(target))
        self.paths.add(key)

    def stage(self, path, old, content):
        self.observed[path] = old
        if old == content:
            print('KEEP', path)
            return
        print('UPDATE' if old is not None else 'ADD', path)
        if self.preview:
            print(''.join(difflib.unified_diff((old or b'').decode().splitlines(True),
                        content.decode().splitlines(True), str(path), str(path))), end='')
        self.changes[path] = (old, content)

    def observe(self, path):
        data = current(path)
        if path in self.observed and self.observed[path] != data:
            raise ValueError('生成期间文件变化 ' + str(path))
        self.observed[path] = data
        return data

    def business(self, manifest, side, path, auto, original, skip, custom_scope=False):
        """None permits the first skeleton only. Existing manual code never enters Jinja."""
        data = self.observe(path)
        if data is not None:
            return data.decode()
        history = json.loads(self.observe(manifest) or b'{}').get('files', {})
        if any(k.startswith(side+'/') for k in history) or any(p.exists() for p in auto):
            raise ValueError('人工文件缺失，请恢复或手工补齐 '+str(path))
        if original != path and original.is_file():
            # Seed a fresh isolated project from the actual manual extension.
            return self.observe(original).decode()
        if custom_scope:
            raise ValueError('请在 Business.scopeFilters 中提供实际工厂条件 '+str(path))
        if skip:
            raise ValueError('--skip-business 需要预先提供人工文件 '+str(path))
        return None

    def plan(self, manifest, outputs, meta, mode, verify, portable=False, side='both'):
        if mode not in ('ONCE', 'REGENERATE'):
            raise ValueError('未知维护模式')
        self.claim(manifest)
        prior = self.observe(manifest)
        old = json.loads(prior) if prior is not None else {}
        roots = meta['roots']
        if portable:
            base = Path(roots['backend'])
            meta = dict(meta, roots={side:os.path.relpath(path, base) for side,path in roots.items()})
            if old.get('roots') == roots:
                old['roots'] = meta['roots']
        if prior is not None:
            if (old.get('code') != meta['code'] or old.get('roots') != meta['roots']
                    or old.get('mode') not in ('ONCE', 'REGENERATE') or not old.get('files')):
                raise ValueError('清单归属变化，请先核对 ' + str(manifest))
        previous = old.get('files', {})
        kept = {}
        if side != 'both':
            if mode == 'ONCE' or old.get('mode') == 'ONCE':
                raise ValueError('ONCE 接管必须使用 --side both')
            kept = {k:v for k,v in previous.items() if not k.startswith(side+'/')}
            previous = {k:v for k,v in previous.items() if k not in kept}
            for key in kept:
                self.claim(target_of(roots,key))
            meta['manual'] = sorted(meta['manual'] + [k for k in old.get('manual',[]) if k in kept])
            if kept:
                other = 'frontend' if side=='backend' else 'backend'
                legacy = {k:v for k,v in old.items() if k not in ('code','manual','roots','files','mode','inputs')}
                meta['inputs'][other] = old['inputs'][other] if 'inputs' in old else legacy
        if old:
            for k, v in meta.items():
                if old.get(k) != v:
                    print('WARNING 输入变化', k, manifest)
            for target,values in meta.get('inputs',{}).items():
                for k,v in values.items():
                    if old.get('inputs',{}).get(target,old).get(k) != v:
                        print('WARNING 输入变化',target,k,manifest)
        for key, (file, _) in outputs.items():
            if target_of(roots, key) != file:
                raise ValueError('清单路径与输出不一致 ' + key)
            self.claim(file)
        # Reserve historical destinations too. A second document cannot take them over.
        stale = {}
        for key in sorted(previous.keys() - outputs.keys()):
            stale[key] = target_of(roots, key)
            self.claim(stale[key])
        if old and (old['mode'] == 'ONCE' or mode == 'ONCE'):
            if mode != 'ONCE':
                raise ValueError('人工维护不可直接转回持续生成，请隔离生成并审核差异')
            print('ONCE 人工维护，全部源码保留', manifest)
            if old['mode'] != 'ONCE':
                old['mode'] = 'ONCE'
                for entry in previous.values():
                    entry['policy'] = 'manual'
                self.stage(manifest, prior, encode(old))
            return

        entries, retained = kept, {}
        for key, file in stale.items():
            if previous[key]['policy'] != 'manual':
                self.errors.append('不再生成的文件，请人工核对 ' + key)
                continue
            print('RETAIN 不再使用的人工文件', key)
            entries[key] = previous[key]
            if file.suffix == '.java':
                self.observed[file] = current(file)
                if self.observed[file] is not None:
                    retained[key] = self.observed[file]
        for key, (file, text) in outputs.items():
            old_bytes = self.observe(file)
            data = text.encode()
            extension = key in meta['manual']
            entry = previous.get(key)
            if old_bytes is not None:
                if extension:
                    print('MANUAL', file)
                    retained[key] = old_bytes
                    entries[key] = dict(policy='manual', sha256=(entry or {}).get('sha256', digest(old_bytes)))
                    continue
                if not entry or entry['policy'] != 'auto' or entry['sha256'] != digest(old_bytes):
                    self.errors.append('已有文件未授权或已人工修改 ' + str(file))
                    continue
            elif entry and entry['policy'] == 'manual':
                self.errors.append('人工文件缺失 ' + str(file))
                continue
            entries[key] = dict(policy='manual' if extension or mode == 'ONCE' else 'auto', sha256=digest(data))
            self.stage(file, old_bytes, data)
        if not self.errors:
            verify(retained)
            self.stage(manifest, prior, encode(dict(meta, files=entries, mode=mode)))

    def finish(self, action):
        if self.errors:
            raise ValueError('\n'.join(self.errors))
        if action == 'check' and self.changes:
            raise ValueError('清单或产物变化，请先 preview')
        if action == 'generate':
            for path, prior in self.observed.items():
                if current(path) != prior:
                    raise ValueError('生成期间文件变化 ' + str(path))
            apply(self.changes)


def encode(value):
    return (json.dumps(value, ensure_ascii=False, sort_keys=True, indent=2)+'\n').encode()


def stage_file(target, data):
    safe(target.parent, target.name)
    target.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=target.parent, delete=False) as f:
        try:
            f.write(data)
            f.flush()
            if target.is_file():
                os.chmod(f.name, target.stat().st_mode & 0o777)
        except BaseException:
            Path(f.name).unlink(missing_ok=True)
            raise
        return Path(f.name)


def apply(changes):
    staged, done = {}, []
    try:
        for file, (_, data) in changes.items():
            staged[file] = stage_file(file, data)
        for file, (prior, _) in changes.items():
            if current(file) != prior:
                raise ValueError('生成期间文件变化 ' + str(file))
            os.replace(staged[file], file)
            done.append(file)
    except BaseException as error:
        failures = []
        for file in reversed(done):
            prior, data = changes[file]
            try:
                if current(file) != data:
                    raise ValueError('回滚时发现外部修改')
                if prior is None:
                    file.unlink()
                else:
                    staged[file] = stage_file(file, prior)
                    os.replace(staged[file], file)
            except (OSError, ValueError) as rollback:
                failures.append(f'{file}: {rollback}')
        if failures:
            raise RuntimeError('未能恢复以下目标，请人工核对\n' + '\n'.join(failures)) from error
        raise
    finally:
        for path in staged.values():
            path.unlink(missing_ok=True)
