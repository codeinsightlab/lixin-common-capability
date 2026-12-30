"""Project paths are relative to the JSON file. Templates and Java definitions are trusted."""
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from zipfile import ZipFile

import jinja2
from protect import safe, digest, encode

HOME = Path(__file__).resolve().parent
KINDS = ('Controller','Service','DTO','VO','Business')


def external(base, value):
    if not value:
        raise ValueError('空路径')
    text=os.path.expandvars(str(value))
    if '$' in text:
        raise ValueError('未定义环境变量 '+text)
    path=base / Path(text).expanduser()
    if any(p.is_symlink() for p in (path,*path.parents) if str(p) not in ('/tmp','/var')):
        raise ValueError('路径含符号链接 '+str(path))
    return path.resolve()


def discover(folder):
    # The definition's filename matches its directory. Ignore generated service/DTO files.
    docs=[]
    for path in sorted(folder.glob('oapi_*/*/*.java')):
        if path.parent.name == path.stem.lower():
            safe(folder, path.relative_to(folder))
            docs.append(dict(code=path.stem, group=path.parent.parent.name.upper()))
    return docs


def load(file, side='both'):
    config=json.loads(file.read_text())
    base=file.parent
    if side in ('metadata','backend'):
        config.pop('capabilities',None)
    if isinstance(config.get('capabilities'),str):
        resource=safe(base,config['capabilities'])
        config['capabilities']=json.loads(resource.read_text(encoding='utf-8'))
        if not isinstance(config['capabilities'],dict):
            raise ValueError('公共能力文件应为 JSON 对象')
    if 'documents' not in config and config['backend'].get('groupByOapi'):
        config['discover']=True
        config['documents']=discover(external(base,config.get('definitions','.')))
    sdk=dict(config['sdk'])
    for key in ('jar','index'):
        if key in sdk:
            sdk[key]=str(external(base,sdk[key]))
    sdk['classpath']=[str(external(base,p)) for p in sdk.get('classpath',[])]
    b=config['backend']
    f=config.setdefault('frontend', {}) if side in ('metadata','backend') else config['frontend']
    back,ui=external(base,b['root']),external(base,f.get('root','.'))
    if not back.is_dir() or (side in ('both','frontend') and not ui.is_dir()):
        raise ValueError('请先创建已授权的目标工程根目录')
    if side in ('both','backend') and b.get('pom'):
        pom=ET.parse(safe(back,b['pom']))
        versions=[dep.findtext('{*}version') for dep in pom.findall('./{*}dependencies/{*}dependency')
                  if dep.findtext('{*}artifactId')=='lixin-common-capability-digiwin-e10']
        if versions!=[sdk['version']]:
            raise ValueError('目标 Maven 直接依赖版本不匹配')
    roots=[HOME/'templates']
    if config.get('templates'):
        custom=external(base,config['templates'])
        if not custom.is_dir():
            raise ValueError('模板目录不存在')
        roots.insert(0,custom)
    env=jinja2.Environment(loader=jinja2.FileSystemLoader(roots),undefined=jinja2.StrictUndefined,
                           trim_blocks=True,lstrip_blocks=True,keep_trailing_newline=True,autoescape=False)
    hashes={}
    for target in ('backend','frontend'):
        if side in ('both',target):
            sources={name:digest(env.loader.get_source(env,name)[0].encode())
                     for name in env.list_templates() if name.endswith('.j2')
                     and not name.startswith(('frontend/' if target=='backend' else 'backend/'))
                     and name not in ('backend/Business.java.j2','frontend/business.js.j2')}
            hashes[target]=digest(encode(sources))
    return config,sdk,back,ui,env,hashes


def group_package(b, doc):
    """Return the declaration package and relative file. Grouped views share its directory."""
    name = doc['code'] + '.java'
    if not b.get('groupByOapi', False):
        return '', doc.get('definition', name)
    if not re.fullmatch(r'[a-zA-Z_]\w*(\.[a-zA-Z_]\w*)*', b['basePackage']):
        raise ValueError('非法生成根包')
    if not re.fullmatch(r'OAPI_[A-Z0-9_]+',doc['group']) or not re.fullmatch('[A-Z][a-zA-Z0-9]*',doc['code']):
        raise ValueError('非法 OAPI 分组或单据编码')
    if b.get('packages') or any(k in doc for k in ('files','view','apiFile','definition')):
        raise ValueError('按 OAPI 分组时不能另行覆盖包名或文件路径')
    group, code = doc['group'].lower(), doc['code'].lower()
    return f"{b['basePackage']}.{group}.{code}", f'{group}/{code}/{name}'


def layout(d,doc,b,f,location,side='both'):
    grouped, definition = location
    name=d['code']
    base=grouped or b['basePackage']+'.'+d['module']+'.generated.'+name.lower()
    if not re.fullmatch(r'[a-zA-Z_]\w*(\.[a-zA-Z_]\w*)*',base):
        raise ValueError('Java 包名不合法')
    d['packages']={k:b.get('packages',{}).get(k,base) for k in KINDS}
    paths={}
    source=Path(b.get('module',''))/b.get('sourceDirectory','src/main/java')
    for k,p in d['packages'].items():
        if not re.fullmatch(r'[a-zA-Z_]\w*(\.[a-zA-Z_]\w*)*',p):
            raise ValueError('非法目标包名 '+p)
        paths[k]=source / p.replace('.','/') / (name+k+'.java')
    if side=='backend':
        return paths
    folder = Path(definition).parent if grouped else doc.get('view',d['path'])
    view=Path(f.get('viewsDirectory','src/views'))/folder
    paths.update(index=view/'index.vue',business=view/'business.js',model=view/'model.js',
                 api=view/'api.js' if grouped else Path(f.get('apiDirectory','src/api'))/(doc.get('apiFile',d['path'])+'.js'))
    for kind,value in doc.get('files',{}).items():
        if kind not in ('model','index','api','business') or not value.endswith('.vue' if kind=='index' else '.js'):
            raise ValueError('非法前端文件 '+kind)
        paths[kind]=Path(value)
    d['imports']=dict(f.get('imports',{}))
    for k in ('model','business','api'):
        rel=os.path.relpath(paths[k].with_suffix(''),paths['index'].parent).replace(os.sep,'/')
        d['imports'][k]=rel if rel.startswith('.') else './'+rel
    return paths


def verify_capabilities(d,back,ui):
    used = {f['capability'] for f in d['fields'] if f['capability']}
    for name in used:
        cap=d['capabilities'][name]
        client=safe(ui,cap['clientFile']).read_text()
        transport=safe(ui,cap['transportFile']).read_text() if cap.get('transportFile') else client
        server=safe(back,cap['controllerFile']).read_text()
        url=cap['url'].rstrip('/')
        method=cap['method'].lower()
        function=re.search(r'export\s+(?:async\s+)?function\s+'+re.escape(cap['export'])+r'\s*\(.*?(?=\nexport |\Z)',client,re.S)
        prefix=re.search(r'@RequestMapping\(\s*(?:value\s*=\s*)?"([^"]+)"',server)
        base=prefix[1].rstrip('/') if prefix else ''
        endpoints=re.findall('@'+method.title()+r'Mapping\(([^)]*)\)(.*?)(?=public\s|$)',server,re.S)
        matched=any(base+re.sub(r'/\{[^}]+\}$','',route)==url and
                    (cap['permission']=='authenticated' or cap['permission'] in block)
                    for mapping,block in endpoints for route in re.findall(r'"([^"]+)"',mapping))
        if not (function and url in (transport if cap.get('transportFile') else function[0])
                and re.search(r"""method\s*:\s*['"]"""+method+r"""['"]""",transport,re.I) and matched):
            raise ValueError('公共能力来源或路由未验证 '+name)


def verify_ui(sources,ui,alias):
    produced={p.resolve().with_suffix('') for p,_ in sources.values()}
    for p,text in sources.values():
        if p.suffix not in ('.js','.vue'):
            continue
        for name in re.findall(r"""(?m)^import .*? from ['"]([^'"]+)['"]""",text):
            if name.startswith('@/'):
                candidate=safe(ui,alias)/name[2:]
            elif name.startswith('.'):
                candidate=p.parent/name
            else:
                candidate=ui/'node_modules'/name
            if not candidate.resolve().is_relative_to(ui.resolve()) and candidate.resolve() not in produced:
                raise ValueError('导入越界 '+name)
            if candidate.resolve() not in produced and not any(x.is_file() for x in
                    [candidate,candidate.with_suffix('.js'),candidate.with_suffix('.vue'),candidate/'index.js',candidate/'package.json']):
                raise ValueError('导入不存在 '+name)


def compile_java(outputs, retained, sdk, b, back, expected):
    """javac checks actual candidate calls, including retained before methods. No application startup."""
    javac=os.environ.get('JAVAC','javac')
    flags=[] if '1.8.' in subprocess.check_output([javac,'-version'],stderr=subprocess.STDOUT,text=True) else ['--release','8']
    with tempfile.TemporaryDirectory() as path:
        tmp=Path(path)
        cp=[sdk['jar'],*sdk['classpath']]
        cp.extend(str(external(back,p)) for p in b.get('classpath',[]))
        if b.get('bootArchive'):
            with ZipFile(safe(back,b['bootArchive'])) as archive:
                for item in archive.namelist():
                    if item.startswith('BOOT-INF/lib/') and item.endswith('.jar') and 'capability-digiwin-e10-' not in item:
                        (tmp/Path(item).name).write_bytes(archive.read(item))
            cp.append(str(tmp/'*'))
        files = []
        actual = None
        # Compare resolved declarations too. A Java call alone accepts e.g. static methods
        # and discarded return values, which would silently change the extension contract.
        for key, (file, text) in outputs.items():
            if file.suffix != '.java':
                continue
            source = tmp / file.name
            source.write_bytes(retained.get(key, text.encode()))
            files.append(source)
            if file.name.endswith('Business.java'):
                package = re.search(r'\bpackage\s+([\w.]+)\s*;', text).group(1)
                actual = package + '.' + file.stem
        for key, data in retained.items():
            if key not in outputs and key.endswith('.java'):
                source = tmp / 'retained' / Path(key).name
                source.parent.mkdir(exist_ok=True)
                source.write_bytes(data)
                files.append(source)
        command = [javac, *flags, '-encoding', 'UTF-8', '-d', tmp]
        processing = ['-proc:none']
        if expected:
            subprocess.run([*command, '-proc:none', HOME/'helpers/BusinessSignatures.java'], check=True)
            # Only enable the project's own Lombok for manual Java that uses it.
            processors = ['BusinessSignatures']
            processor_path = [str(tmp)]
            lombok = next(tmp.glob('lombok-*.jar'), None)
            if lombok and any(p.name.endswith('Business.java') and 'lombok.' in p.read_text() for p in files):
                processor_path.append(str(lombok))
                processors.append('lombok.launch.AnnotationProcessorHider$AnnotationProcessor')
            processing = ['-processorpath', os.pathsep.join(processor_path), '-processor', ','.join(processors)]
        proc = subprocess.run([*command, *processing, '-cp', os.pathsep.join(cp), *files],
                              text=True, capture_output=True)
        errors = []
        if expected:
            signatures = {sig for line in proc.stdout.splitlines()
                          for owner,sep,sig in [line.partition('\t')] if sep and owner == actual}
            for missing in sorted(expected - signatures):
                errors.append('人工扩展缺少方法或签名不匹配 ' + missing)
        if proc.returncode:
            errors.append(proc.stderr)
        if errors:
            raise ValueError('Java 编译或人工扩展方法签名错误，先补全 import 和方法\n' + '\n'.join(errors))
