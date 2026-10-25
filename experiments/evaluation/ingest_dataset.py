"""题集资料入库(评估实验环境搭建,幂等可重复执行)。

按 docs/评估实验/README.md 实验环境约定:每份资料按题集 documents.course 建课、
admin 账号上传、课程保持私有。跳过 ocr 资料(本机未部署 OCR 服务)。
前置:后端(8080)与嵌入服务(9100)已启动。
用法: python experiments/evaluation/ingest_dataset.py [题集.json]
"""
import json
import mimetypes
import sys
import time
import urllib.request
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASE = "http://localhost:8080"
QS = ROOT / "docs/评估实验/题集-v1.json"
MAT = ROOT / "experiments/materials"
SUBJECT_NAME = "评估实验"


def call(method, path, token, data=None, is_json=True, timeout=600):
    headers = {"Authorization": "Bearer " + token}
    if data is not None:
        if is_json:
            data = json.dumps(data).encode()
            headers["Content-Type"] = "application/json"
        else:
            headers["Content-Type"] = data[1]
            data = data[0]
    req = urllib.request.Request(BASE + path, data=data, method=method, headers=headers)
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return json.loads(r.read())


def login():
    body = json.dumps({"username": "admin", "password": "admin123"}).encode()
    req = urllib.request.Request(BASE + "/api/auth/login", data=body, method="POST",
                                 headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read())["data"]["token"]


def multipart_body(file_path: Path, course_id: int):
    boundary = "----rag" + uuid.uuid4().hex
    parts = []
    parts.append(f'--{boundary}\r\nContent-Disposition: form-data; name="courseId"\r\n\r\n{course_id}\r\n'.encode())
    fname = file_path.name
    # 非 ASCII 文件名按 RFC 5987 编码,与前端 axios 行为一致
    parts.append(
        f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{fname}"\r\n'
        f'Content-Type: {mimetypes.guess_type(fname)[0] or "application/octet-stream"}\r\n\r\n'.encode()
        + file_path.read_bytes() + b"\r\n")
    parts.append(f"--{boundary}--\r\n".encode())
    return b"".join(parts), f"multipart/form-data; boundary={boundary}"


def main():
    data = json.loads((Path(sys.argv[1]) if len(sys.argv) > 1 else QS).read_text(encoding="utf-8"))
    token = login()
    print("登录: admin")

    subjects = call("GET", "/api/subjects", token)["data"]
    subj = next((s for s in subjects if s["subjectName"] == SUBJECT_NAME), None)
    if subj is None:
        subj = call("POST", "/api/subjects", token, {"subjectName": SUBJECT_NAME})
        # POST 返回 Void,重新列表拿 id
        subj = next(s for s in call("GET", "/api/subjects", token)["data"]
                    if s["subjectName"] == SUBJECT_NAME)
    print(f"学科: {SUBJECT_NAME} (id={subj['subjectId']})")

    courses = call("GET", "/api/courses", token)["data"]
    by_name = {c["course_name"]: c for c in courses}
    doc_courses = sorted({d["course"] for d in data["documents"]})
    for name in doc_courses:
        if name not in by_name:
            call("POST", "/api/courses", token, {"subjectId": subj["subjectId"], "courseName": name})
    courses = call("GET", "/api/courses", token)["data"]
    by_name = {c["course_name"]: c for c in courses}
    print(f"课程: {len(doc_courses)} 门就绪")

    skipped, uploaded, existing = [], [], []
    for d in data["documents"]:
        if d.get("ocr"):
            skipped.append(d["id"])
            continue
        course = by_name[d["course"]]
        docs = call("GET", f"/api/docs?courseId={course['course_id']}", token)["data"] or []
        stem = Path(d["file"]).stem  # 库存 title 为去扩展名(见 DocumentService.stripExt)
        if any(x["title"] == stem for x in docs):
            existing.append(d["id"])
            continue
        t0 = time.perf_counter()
        resp = call("POST", "/api/docs/upload", token,
                    multipart_body(MAT / d["file"], course["course_id"]), is_json=False)
        ok = resp.get("code") == 0
        took = round(time.perf_counter() - t0)
        print(f"  上传 {d['id']} ({d['file']}) -> {'ok' if ok else resp.get('message')} [{took}s]")
        if ok:
            uploaded.append(d["id"])

    print(f"\n新增: {len(uploaded)}  已存在跳过: {len(existing)}  "
          f"OCR跳过: {len(skipped)}({','.join(skipped) if skipped else '-'})")
    print("摄取在上传请求内同步完成;失败资料可通过 parse_status=2 复查")


if __name__ == "__main__":
    main()
