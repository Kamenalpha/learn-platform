"""Run: python scripts/release/check_layout.py — 检查工程归属与移动后失效的路径。"""
import re
from pathlib import Path
from urllib.parse import unquote

ROOT = Path(__file__).resolve().parents[2]
for old in ('sql', 'data', 'tools', 'sample-materials', '毕设.md', '项目规范.md'):
    assert not (ROOT / old).exists(), f'仍有未归位的根目录文件: {old}'
for old in ('backend', 'frontend'):
    assert not (ROOT / old).exists(), f'旧工程目录仍存在: {old}（已拆为 clientview/api/services）'
for module in ('api', 'services'):
    assert (ROOT / module / 'pom.xml').is_file(), f'缺少 Maven 模块: {module}'
    assert f'<module>{module}</module>' in (ROOT / 'pom.xml').read_text(encoding='utf-8'), f'根 pom 未聚合 {module}'
for base in ('api/src/main/java', 'services/src/main/java', 'services/src/test/java'):
    for file in (ROOT / base).rglob('*.java'):
        text = file.read_text(encoding='utf-8')
        package = re.search(r'^package ([\w.]+);', text, re.M)[1]
        assert file.parent.relative_to(ROOT / base).as_posix() == package.replace('.', '/'), file
        assert not re.search(r'com\.rag\.edu\.(controller|service|mapper|entity|dto)\b', text), file
        if base.startswith('api/'):
            # 契约层只放实体、DTO 与公共返回体，且不得依赖服务层实现或 Spring/MyBatis 运行时。
            assert re.match(r'com\.rag\.edu\.(\w+\.(entity|dto)|common)$', package), f'api 只允许 entity/dto/common: {file}'
            for name in re.findall(r'^import ([\w.]+);', text, re.M):
                assert not re.match(r'com\.rag\.edu\.\w+\.(controller|service|mapper)|com\.rag\.edu\.config|org\.springframework', name), f'api 反向依赖: {file} -> {name}'
        elif base == 'services/src/main/java':
            assert not re.search(r'\.(entity|dto)$', package), f'entity/dto 应在 api 模块: {file}'

for file in [ROOT / 'README.md', ROOT / 'api/README.md', ROOT / 'services/README.md', ROOT / 'clientview/README.md', *(ROOT / 'docs').rglob('*.md'), *(ROOT / 'experiments').rglob('*.md')]:
    text = file.read_text(encoding='utf-8')
    for target in re.findall(r'\]\(([^)]+)\)', text):
        if re.match(r'^[a-zA-Z][\w+.-]*:', target) or target.startswith(('#', '/')):
            continue
        path = unquote(target.split('#', 1)[0])
        assert (file.parent / path).exists(), f'{file.relative_to(ROOT)}: 失效链接 {target}'

checks = {
    'deploy/local/compose.yaml': './services/sql:/docker-entrypoint-initdb.d:ro',
    'deploy/server/compose.yaml': '../../services/sql:/docker-entrypoint-initdb.d:ro',
    'deploy/server/Dockerfile.embeddings': 'COPY services/embedding/embed_server.py ./embed_server.py',
    'scripts/release/package.ps1': '"$taskRelease/services/sql"',
}
for file, expected in checks.items():
    assert expected in (ROOT / file).read_text(encoding='utf-8'), f'发布路径不匹配: {file}'
assert (ROOT / 'services/sql/init_learning.sql').is_file()
assert (ROOT / 'services/embedding/requirements.txt').is_file()
print('LAYOUT_CHECKS_PASSED')
