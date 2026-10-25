# 评估实验

对应 [毕设收尾实施方案](../优化/毕设收尾实施方案.md) 工作包 A/B；方法约束沿用 [项目优化实施方案-20261010](../优化/项目优化实施方案-20261010.md) S1/S3。

| 文件 | 说明 |
|---|---|
| `题集-v1.json` | 检索对照题集 v1：79 题（开发集 47 / 留出集 24 可回答题，负例 8），12 份资料 |
| `报告/` | 每次实验的汇总报告与逐题 CSV（待建） |

教材在 `experiments/materials/`（不入 Git），来源与许可见各子目录的 `来源与许可.md`。

## 题集格式

- `documents`：每份资料一条，含 `split`（dev / holdout）。**划分按资料定**：同一资料的题全在同一侧，题目不单独标 split，跨 dev/holdout 取证据的题会被校验拒绝。
- `questions`：
  - `type`：`single` 普通单点 / `tail` 证据在块尾或章节末尾 / `cross` 需要多个证据单元 / `followup` 指代追问（只用于问答接口，不计检索指标）/ `ocr` 证据在扫描件 / `neg_nodata` 资料中无答案 / `neg_noauth` 答案在无权读取的资料中
  - `evidence`：证据单元列表；`phrases` 命中任一即该单元命中；txt 资料 `page` 为 null，PDF 为 1 起始页码
  - `answer_points`：答案要点，生成质量评估（工作包 B）复用
- 扫描件（`ocr: true`）没有文字层，页码按生成时输出的 `.pages.json` 校验。
- 同一内容的原生文本版和扫描版放在**不同课程**，避免互相干扰；同题在两版各出一次，用来对照 OCR 对召回的影响（LX01↔LXS1、LX05↔LXS2）。

## 实验环境约定

- **一键入库**：后端(8080)与嵌入服务(9100)启动后，`python experiments/evaluation/ingest_dataset.py`（幂等：按题集 documents 建课上传，OCR 资料自动跳过——本机未部署 OCR 服务）。
- **入库**：每份资料按 `documents.course` 建课程、用 admin 账号上传；课程保持**私有**（不公开、不分享），否则越权负例（`neg_noauth`，用 student 账号提问）不成立。
- **检索范围**（调试接口的 `courseIds` 参数）：普通题在除 `实验-OCR对照` 以外的全部实验课程中检索，让同学科、异语言的资料互为干扰项（如 rCore 第四章与 OSTEP 地址空间）；`ocr` 题只在 `实验-OCR对照` 中检索。
- **划分**：留出集 = Pro Git 第 3 章、rCore 第四章、OSTEP 地址空间、MIT 第 2 讲；其余为开发集。调参只看开发集，冻结后再跑留出集。
- **已排除**：`EFL-developing-writing.pdf` 文件被截断，无法解析，见题集 `excluded` 字段。

## 判定规则

top-K 里某块来自证据资料，且正文（去空白、忽略大小写）包含该单元任一短语 → 该单元命中。

- Hit@K：至少一个证据单元命中
- MRR@K：首个命中块排名的倒数，未命中记 0
- 证据 Recall@K：命中单元数 / 证据单元总数，逐题宏平均

校验器会做 Unicode NFKC 规范化（例如 `ﬁ` → `fi`），并拼回英文单词的跨行断词（`mem-` 换行 `ory` → `memory`）；行内连字符、标点与页码边界保留。
PDF 优先使用可用的 `pymupdf`，缺失时依次回退到 PATH 中的 `pdftotext`、`pypdf`。本机 2026-10-20 核验发现：`pypdf` 和 Git 自带的 Poppler 对 rCore 字体映射会失真；PyMuPDF 可正确提取当前 12 份资料中的 PDF。不同提取器的失败不能直接解释成题目标注错误，需核对原页；解析异常直接报错。

## 改题后

```
pip install -r experiments/evaluation/requirements.txt
python experiments/evaluation/check_questions.py
python -m unittest discover -s experiments/evaluation -p "test_*.py"
```

退出码 0 才算可用；它会核对每个短语确实出现在标注的资料和页里，并给出按划分、类型、语言组合的统计。
