"""题集格式与证据校验。

用法: python experiments/evaluation/check_questions.py [题集.json] [教材目录]
默认: docs/评估实验/题集-v1.json, experiments/materials

检查: 字段/枚举/ID 唯一; 证据资料存在; 每个证据短语确实出现在标注的资料(及页)中;
负例无证据; 输出按类型/语言/划分的统计。有错误时退出码为 1。
"""
import json, re, sys, unicodedata
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
QS = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "docs/评估实验/题集-v1.json"
MAT = Path(sys.argv[2]) if len(sys.argv) > 2 else ROOT / "experiments/materials"

TYPES = {"single", "tail", "cross", "followup", "ocr", "neg_nodata", "neg_noauth"}
NEG = {"neg_nodata", "neg_noauth"}
REQ = ["id", "q_lang", "type", "account", "answerable", "question", "evidence", "answer_points"]


def norm(s):
    """统一排版差异：兼容连字与英文单词的跨行断词，保留行内连字符。"""
    s = unicodedata.normalize("NFKC", s)
    s = re.sub(r"(?<=[A-Za-z])-[ \t]*\r?\n[ \t]*(?=[A-Za-z])", "", s)
    return re.sub(r"\s+", "", s).lower()


_cache = {}


_extractor_logged = False


def _log_extractor(name, warning=""):
    """打印实际命中的 PDF 提取器（整个进程一次），回退时警示失真风险。

    2026-10-24 事故: venv 缺 pymupdf 时静默回退 Poppler/pypdf, rCore 字体
    映射失真被误判成题集损坏(22 个假错)。回退提取器的失败 ≠ 题集损坏。
    """
    global _extractor_logged
    if not _extractor_logged:
        print(f"PDF 提取器: {name}{warning}", file=sys.stderr)
        _extractor_logged = True


def pdf_pages(path):
    """优先使用可用的 PyMuPDF，缺失时保留 Poppler / pypdf 回退。

    本机 rCore 字体映射在 pypdf 和部分 Poppler 版本下失真；不捕获解析异常，
    以免把损坏文件或运行故障伪装成“没有证据”。
    """
    try:
        import pymupdf
    except ModuleNotFoundError as exc:
        if exc.name != "pymupdf":
            raise
    else:
        _log_extractor("pymupdf")
        with pymupdf.open(path) as pdf:
            return [page.get_text() for page in pdf]
    import shutil, subprocess
    if shutil.which("pdftotext"):
        _log_extractor("pdftotext (Poppler 回退)",
                       "  ← 非首选, rCore 等字体可能失真, 请 pip install pymupdf")
        out = subprocess.run(["pdftotext", "-enc", "UTF-8", str(path), "-"],
                             capture_output=True, check=True).stdout.decode("utf-8", "replace")
        pages = out.split("\f")
        return pages[:-1] if pages and not pages[-1].strip() else pages
    from pypdf import PdfReader
    _log_extractor("pypdf (回退)",
                   "  ← 非首选, rCore 等字体可能失真, 请 pip install pymupdf")
    return [p.extract_text() or "" for p in PdfReader(str(path)).pages]


def doc_pages(doc):
    """返回 (pages: list[str] | None, whole: str)。txt 无页码时 pages 为 None。"""
    key = doc["id"]
    if key in _cache:
        return _cache[key]
    path = MAT / doc["file"]
    if doc.get("ocr"):
        side = Path(str(path) + ".pages.json")
        pages = json.loads(side.read_text(encoding="utf-8"))["pages"]
        res = (pages, "".join(pages))
    elif path.suffix.lower() == ".txt":
        res = (None, path.read_text(encoding="utf-8"))
    elif path.suffix.lower() == ".pdf":
        pages = pdf_pages(path)
        res = (pages, "".join(pages))
    else:
        raise ValueError(f"不支持的资料类型: {path.suffix}")
    _cache[key] = res
    return res


def main():
    data = json.loads(QS.read_text(encoding="utf-8"))
    errs, warns = [], []
    docs = {}
    for d in data["documents"]:
        if d["id"] in docs:
            errs.append(f"资料 ID 重复: {d['id']}")
        if d.get("split") not in ("dev", "holdout"):
            errs.append(f"资料 {d['id']} split 必须是 dev/holdout")
        if not (MAT / d["file"]).is_file():
            errs.append(f"资料 {d['id']} 文件不存在: {MAT / d['file']}")
        docs[d["id"]] = d

    seen, stat = set(), Counter()
    for q in data["questions"]:
        qid = q.get("id", "?")
        miss = [k for k in REQ if k not in q]
        if miss:
            errs.append(f"{qid}: 缺字段 {miss}")
            continue
        if qid in seen:
            errs.append(f"{qid}: 题目 ID 重复")
        seen.add(qid)
        if q["type"] not in TYPES:
            errs.append(f"{qid}: type 非法 {q['type']}")
        if (q["type"] in NEG) == bool(q["answerable"]):
            errs.append(f"{qid}: 负例类型必须 answerable=false, 其余必须 true")
        if q["answerable"] and not q["evidence"]:
            errs.append(f"{qid}: 可回答题必须有证据")
        if not q["answerable"] and q["evidence"]:
            errs.append(f"{qid}: 负例不应有证据")
        splits = set()
        for i, ev in enumerate(q["evidence"]):
            d = docs.get(ev.get("doc"))
            if not d:
                errs.append(f"{qid}#{i}: 未知资料 {ev.get('doc')}")
                continue
            splits.add(d["split"])
            if not ev.get("phrases"):
                errs.append(f"{qid}#{i}: phrases 为空")
                continue
            if not (MAT / d["file"]).is_file():
                continue
            pages, whole = doc_pages(d)
            page = ev.get("page")
            if pages is None:
                if page is not None:
                    errs.append(f"{qid}#{i}: txt 资料无页码, page 应为 null")
                hay = whole
            else:
                if not isinstance(page, int) or not 1 <= page <= len(pages):
                    errs.append(f"{qid}#{i}: page 应为 1..{len(pages)}")
                    continue
                hay = pages[page - 1]
            for ph in ev["phrases"]:
                if norm(ph) not in norm(hay):
                    where = [n + 1 for n, t in enumerate(pages or []) if norm(ph) in norm(t)]
                    hint = f"(实际在第 {where} 页)" if where else "(资料中找不到)"
                    errs.append(f"{qid}#{i}: 短语不在标注位置{hint}: {ph}")
        if len(splits) > 1:
            errs.append(f"{qid}: 证据跨越 dev/holdout, 违反按资料划分")
        split = splits.pop() if splits else "neg"
        langs = sorted({docs[e['doc']]['lang'] for e in q['evidence'] if e.get('doc') in docs}) or ["-"]
        stat[(split, q["type"], f"{q['q_lang']}->{'+'.join(langs)}")] += 1

    print(f"题集 {QS.name}: {len(data['questions'])} 题, 资料 {len(docs)} 份")
    for (sp, ty, lg), n in sorted(stat.items()):
        print(f"  {sp:8s} {ty:11s} {lg:10s} {n}")
    for w in warns:
        print("WARN", w)
    for e in errs:
        print("ERROR", e)
    print("OK" if not errs else f"{len(errs)} 个错误")
    sys.exit(1 if errs else 0)


if __name__ == "__main__":
    main()
