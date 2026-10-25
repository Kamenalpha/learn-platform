"""分块 token 实测:量出 500 字符分块对嵌入 512 token 上限的真实超限比例(R4 第一段)。

口径与嵌入服务严格同源:同一个 tokenizer.json, encode 含 [CLS]/[SEP](post-processor
自带),不启用截断测原始长度;嵌入侧 enable_truncation(512),故原始 token 数 > 512 即被截断。
嵌入服务 /v1/embeddings 返回的 usage 是截断后计数,不能反推损失,故必须独立统计。

数据源:doc_chunk 直连 MySQL;范围限定题集 11 份原生资料(0911 旧语料与题集英文资料
内容重复,排除,在报告注明)。tail 题交叉:证据短语是否落在超限块的高危截断区。
用法: python experiments/evaluation/chunk_token_stats.py
"""
import json
import re
import sys
import unicodedata
from pathlib import Path

import pymysql
from tokenizers import Tokenizer

ROOT = Path(__file__).resolve().parents[2]
QS = json.loads((ROOT / "docs/评估实验/题集-v1.json").read_text(encoding="utf-8"))
TOKENIZER = ROOT / "deploy/local/.runtime/data/models/bge-small-zh-v1.5/tokenizer.json"
MAX_LEN = 512


def db_password():
    for line in open(ROOT / ".env", encoding="utf-8"):
        if line.startswith("DB_PASSWORD="):
            return line.split("=", 1)[1].strip()
    raise SystemExit("未在 .env 找到 DB_PASSWORD")


def norm(s):
    s = unicodedata.normalize("NFKC", s)
    s = re.sub(r"(?<=[A-Za-z])-[ \t]*\r?\n[ \t]*(?=[A-Za-z])", "", s)
    return re.sub(r"\s+", "", s).lower()


def main():
    tok = Tokenizer.from_file(str(TOKENIZER))
    conn = pymysql.connect(host="localhost", port=3306, user="root",
                           password=db_password(), database="learn_platform", charset="utf8mb4")
    cur = conn.cursor()

    docs = {d["id"]: d for d in QS["documents"] if not d.get("ocr")}
    # 排除与题集英文资料内容重复的 0911 旧语料(不同标题的同章节)
    old_titles = {"OSTEP-01-Process", "OSTEP-02-Limited-Direct-Execution", "OSTEP-03-Address-Spaces",
                  "MIT18.01-01-Rates-and-Derivatives", "MIT18.01-02-Slope-Limits-Continuity"}

    rows, excluded = [], 0
    cur.execute("SELECT r.title, r.file_type, c.content FROM doc_chunk c "
                "JOIN resource r ON c.resource_id = r.resource_id")
    for title, ftype, content in cur.fetchall():
        if title in old_titles:
            excluded += 1
            continue
        rows.append((title, ftype, content))
    conn.close()

    per_doc, tokens_all = {}, []
    for title, ftype, content in rows:
        n = len(tok.encode(content).ids)
        tokens_all.append(n)
        lang = next((d["lang"] for d in QS["documents"]
                     if not d.get("ocr") and Path(d["file"]).stem == title), "?")
        d = per_doc.setdefault(title, {"lang": lang, "file_type": ftype, "chunks": []})
        d["chunks"].append((n, content))

    over = [t for t in tokens_all if t > MAX_LEN]
    tokens_sorted = sorted(tokens_all)

    def pct(p):
        return tokens_sorted[min(len(tokens_sorted) - 1, int(len(tokens_sorted) * p))]

    lines = ["# 分块 token 实测（2026-10-25）", "",
             f"- 语料：题集 11 份原生资料（OCR 扫描版未入库，0911 旧英文语料 {excluded} 块内容重复已排除）",
             f"- 分块总数：{len(tokens_all)}；tokenizer 与嵌入服务同源（bge-small-zh-v1.5，含 [CLS]/[SEP]）",
             f"- 上限：{MAX_LEN}（嵌入侧 enable_truncation 截断，原始 token 数 > {MAX_LEN} 即尾部丢失）", "",
             "## 总体", "",
             f"- 超 {MAX_LEN} 块：{len(over)} / {len(tokens_all)}（{len(over) / len(tokens_all) * 100:.1f}%）",
             f"- token 分布：p50={pct(0.5)}，p95={pct(0.95)}，max={tokens_sorted[-1]}",
             f"- 超限幅度：均值 {sum(over) / len(over) - MAX_LEN:.0f}（超出部分 token）" if over else "- 无超限块", "",
             "## 按资料", "",
             "| 资料 | 语言 | 块数 | 超限 | max token |", "|---|---|---|---|---|"]

    for title in sorted(per_doc):
        d = per_doc[title]
        ns = [n for n, _ in d["chunks"]]
        o = sum(1 for n in ns if n > MAX_LEN)
        lines.append(f"| {title} | {d['lang']} | {len(ns)} | {o} | {max(ns)} |")

    lines += ["", "## tail 题证据交叉", ""]
    tail_hits, tail_danger = 0, 0
    for q in QS["questions"]:
        if q["type"] != "tail":
            continue
        for ev in q["evidence"]:
            doc = docs.get(ev["doc"])
            if not doc:
                continue
            d = per_doc.get(Path(doc["file"]).stem)
            if not d:
                continue
            for n, content in d["chunks"]:
                nc = norm(content)
                for ph in ev["phrases"]:
                    pos = nc.find(norm(ph))
                    if pos < 0:
                        continue
                    tail_hits += 1
                    # 高危:块超限且短语位于块后 20%(该区域在截断后大概率丢失)
                    if n > MAX_LEN and pos > len(nc) * 0.8:
                        tail_danger += 1
                    break
                else:
                    continue
                break
    lines.append(f"- tail 型题证据短语在块内命中 {tail_hits} 处")
    lines.append(f"- 其中位于**超限块后 20% 高危截断区**的：{tail_danger} 处")

    # 跨块切断:证据单元的所有短语都不被任何单块完整包含——
    # 多为短语长于相邻块 overlap(50 字符),切断点两侧各持大部分但不完整;
    # 全文拼接因 overlap 回带重复段也不连续,故按单元级判定。
    lines += ["", "## 证据跨块切断（全部可回答题）", ""]
    cut_total, cut_cases = 0, []
    for q in QS["questions"]:
        if not q.get("answerable"):
            continue
        for ev in q["evidence"]:
            doc = docs.get(ev["doc"])
            if not doc:
                continue
            d = per_doc.get(Path(doc["file"]).stem)
            if not d:
                continue
            in_single = any(any(norm(ph) in norm(c) for _, c in d["chunks"])
                            for ph in ev["phrases"])
            if not in_single:
                cut_total += 1
                longest = max(len(p) for p in ev["phrases"])
                cut_cases.append(f"{q['id']}（最长短语 {longest} 字符 > overlap 50）")
    lines.append(f"- 证据单元无任何短语被单块完整包含：{cut_total} 处"
                 + (f"：{'、'.join(cut_cases)}" if cut_cases else ""))
    if cut_total:
        lines.append("- ⚠️ 此类题在 A 组实验按\"块内含短语\"判定会记 MISS，"
                     "解读时须区分\"判定口径边界\"与\"真实检索失败\"")

    trigger = len(over) / len(tokens_all) > 0.05 or tail_danger > 0
    lines += ["", "## 结论", "",
              f"- 是否触发阶段 3a（>5% 块超限或 tail 证据落高危区）：**{'是' if trigger else '否'}**",
              "- 本报告数字可由脚本重跑复现；语料含中文 5 份/英文 5 份/txt 1 份"]

    out = ROOT / "docs/评估实验/报告/分块token实测-20261025.md"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("\n".join(lines), encoding="utf-8")
    print("\n".join(lines))
    print(f"\n已写入 {out}")


if __name__ == "__main__":
    main()
