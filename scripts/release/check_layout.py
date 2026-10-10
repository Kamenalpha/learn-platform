"""Run: python scripts/release/check_layout.py — 检查工程归属与移动后失效的路径。"""
import re
from pathlib import Path
from urllib.parse import unquote

ROOT = Path(__file__).resolve().parents[2]
for old in ('sql', 'data', 'tools', 'sample-materials', '毕设.md', '项目规范.md'):
    assert not (ROOT / old).exists(), f'仍有未归位的根目录文件: {old}'
for base in ('backend/src/main/java', 'backend/src/test/java'):
    for file in (ROOT / base).rglob('*.java'):
        text = file.read_text(encoding='utf-8')
        package = re.search(r'^package ([\w.]+);', text, re.M)[1]
        assert file.parent.relative_to(ROOT / base).as_posix() == package.replace('.', '/'), file
        assert not re.search(r'com\.rag\.edu\.(controller|service|mapper|entity|dto)\b', text), file

for file in [ROOT / 'README.md', ROOT / 'backend/README.md', ROOT / 'frontend/README.md', *(ROOT / 'docs').rglob('*.md'), *(ROOT / 'experiments').rglob('*.md')]:
    text = file.read_text(encoding='utf-8')
    for target in re.findall(r'\]\(([^)]+)\)', text):
        if re.match(r'^[a-zA-Z][\w+.-]*:', target) or target.startswith(('#', '/')):
            continue
        path = unquote(target.split('#', 1)[0])
        assert (file.parent / path).exists(), f'{file.relative_to(ROOT)}: 失效链接 {target}'

checks = {
    'deploy/local/compose.yaml': './backend/sql:/docker-entrypoint-initdb.d:ro',
    'deploy/server/compose.yaml': '../../backend/sql:/docker-entrypoint-initdb.d:ro',
    'deploy/server/Dockerfile.embeddings': 'COPY backend/embedding/embed_server.py ./embed_server.py',
    'scripts/release/package.ps1': '"$taskRelease/backend/sql"',
}
for file, expected in checks.items():
    assert expected in (ROOT / file).read_text(encoding='utf-8'), f'发布路径不匹配: {file}'
assert (ROOT / 'backend/sql/init_learning.sql').is_file()
assert (ROOT / 'backend/embedding/requirements.txt').is_file()
print('LAYOUT_CHECKS_PASSED')
