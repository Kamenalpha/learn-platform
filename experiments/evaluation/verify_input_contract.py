"""输入契约真 HTTP 验证(R3 达标证据)。

对运行中的服务逐接口发送非法请求体,断言按项目错误契约(HTTP 200 + Result.code=400)被拒。
校验生效在 MVC 参数绑定层,直调 Controller 的单测不经过该层,故达标证据必须是真实 HTTP。
用法: 先启动后端(8080),再 python experiments/evaluation/verify_input_contract.py
"""
import json
import sys
import urllib.request

BASE = "http://localhost:8080"

OVER = 101  # 超过 varchar 列宽 1 个字符


def login():
    for user, pwd in (("admin", "admin123"), ("student", "123456")):
        body = json.dumps({"username": user, "password": pwd}).encode()
        req = urllib.request.Request(BASE + "/api/auth/login", data=body, method="POST",
                                     headers={"Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(req, timeout=15) as r:
                token = json.loads(r.read())["data"]["token"]
                return user, token
        except Exception:
            continue
    raise SystemExit("登录失败: admin/admin123 与 student/123456 均不可用")


# (编号, 方法, 路径, 非法体, 说明) —— 其余字段合法、仅目标字段非法,确保拒因就是目标约束
CASES = [
    ("01", "POST", "/api/subjects", {"subjectName": ""}, "学科名称为空"),
    ("02", "PUT", "/api/subjects", {"subjectId": 1, "subjectName": " "}, "学科名称为空白(update)"),
    ("03", "POST", "/api/courses", {"subjectId": 1, "courseName": ""}, "课程名称为空"),
    ("04", "PUT", "/api/courses", {"courseId": 1, "subjectId": 1, "courseName": "课" * OVER}, "课程名称超列宽101(update)"),
    ("05", "POST", "/api/chapters", {"chapterName": "第一章 函数"}, "缺所属课程courseId"),
    ("06", "PUT", "/api/chapters", {"chapterId": 1, "courseId": 1, "chapterName": ""}, "章节名称为空(update)"),
    ("07", "POST", "/api/knowledge-points", {"chapterId": 1, "kpName": ""}, "知识点名称为空"),
    ("08", "PUT", "/api/knowledge-points", {"kpId": 1, "chapterId": 1, "kpName": " "}, "知识点名称为空白(update)"),
    ("09", "POST", "/api/plans", {"title": ""}, "计划标题为空"),
    ("10", "PUT", "/api/plans", {"planId": 1, "title": "计" * OVER}, "计划标题超列宽101(update)"),
    ("11", "POST", "/api/plans/1/tasks", {"title": " "}, "任务标题为空白"),
    ("12", "PUT", "/api/plans/tasks", {"taskId": 1, "title": ""}, "任务标题为空(update)"),
    ("13", "POST", "/api/exam/generate", {"count": 5}, "出题缺课程courseId"),
    ("14", "POST", "/api/exam/submit", {"examId": 1}, "交卷缺answers列表"),
    ("15", "POST", "/api/community/posts", {"title": "", "content": "正文内容"}, "帖子标题为空"),
    ("16", "POST", "/api/community/posts/1/answers", {"content": " "}, "回答内容为空白"),
    ("17", "POST", "/api/community/posts/1/comments", {"content": ""}, "评论内容为空"),
    ("18", "POST", "/api/projects", {"projectTitle": "", "requirement": "需求"}, "项目标题为空"),
    ("19", "POST", "/api/assistants", {"name": ""}, "助手名称为空"),
    ("20", "PUT", "/api/assistants", {"assistantId": 1, "name": "助" * OVER}, "助手名称超列宽101(update)"),
]

# kb/config(第21处)存 Redis 无 DDL 列宽依据,只补了 @Valid 生效点未加字段约束,
# 无非法用例可验;其"不收紧"由单测 KnowledgeInputValidationTest.kbConfigPartialBodyNotTightened 覆盖。


def call(method, path, body, token):
    req = urllib.request.Request(BASE + path, data=json.dumps(body).encode(), method=method, headers={
        "Content-Type": "application/json", "Authorization": "Bearer " + token})
    with urllib.request.urlopen(req, timeout=15) as r:
        return r.status, json.loads(r.read())


def main():
    user, token = login()
    print(f"| # | 接口 | 非法项 | HTTP | code | 判定 |")
    print(f"|---|---|---|---|---|---|")
    fails = []
    for no, method, path, body, desc in CASES:
        http, resp = call(method, path, body, token)
        code = resp.get("code")
        msg = (resp.get("message") or "")[:40]
        ok = http == 200 and code == 400
        if not ok:
            fails.append(no)
        print(f"| {no} | {method} {path} | {desc} | {http} | {code} | {'PASS' if ok else 'FAIL ' + msg} |")
    print(f"\n登录账号: {user}; 用例: {len(CASES)}; 失败: {len(fails)}"
          f"{'(' + ','.join(fails) + ')' if fails else ''}")
    print("kb/config 无字段约束不适用非法验证,见脚本头注释")
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
