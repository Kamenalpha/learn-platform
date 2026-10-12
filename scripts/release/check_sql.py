#!/usr/bin/env python3
"""生成真实 SQL 回归；仅供 --network none 的空临时 MySQL 8 容器，禁止用于业务库。

本脚本只写 SQL 文件，不连接数据库。用 mysql 批量执行生成文件时不要加 --force，
否则会跳过空库保护或 SIGNAL 失败。临时容器及其私有数据卷由调用者创建和销毁。
"""

import argparse
import re
import textwrap
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
MAPPERS = ROOT / "services/src/main/java/com/rag/edu"


def mapper_sql(file, method, **params):
    """只支持本次 mapper 已有的 @Update 文本块；源码格式改变则明确失败。"""
    files = list(MAPPERS.glob(f"*/mapper/{file}"))
    if len(files) != 1:
        raise ValueError(f"无法唯一定位 mapper: {file}")
    source = files[0].read_text(encoding="utf-8")
    matches = [sql for sql, name in re.findall(
        r'@Update\("""(.*?)"""\)\s+int\s+(\w+)\(', source, re.S) if name == method]
    if len(matches) != 1:
        raise ValueError(f"无法唯一提取 {file}.{method}")
    sql = textwrap.dedent(matches[0]).strip()
    names = set(re.findall(r"#\{(\w+)\}", sql))
    if names != params.keys():
        raise ValueError(f"{method} 参数不匹配: SQL={names}, supplied={set(params)}")

    def literal(value):
        if value is None:
            return "NULL"
        if isinstance(value, (int, float)):
            return str(value)
        return "'" + str(value).replace("'", "''") + "'"

    return re.sub(r"#\{(\w+)\}", lambda match: literal(params[match[1]]), sql)


def generate():
    parts = ["""-- 仅供全新、--network none、私有数据卷的临时 MySQL 8 容器。
-- 禁止在实际业务库运行。mysql 批量执行不得使用 --force；任一断言失败必须停止。
SET NAMES utf8mb4;
-- 在创建表之前拒绝已有用户表或其他用户数据库的实例；JSON解析错误是硬失败。
SET @empty_temporary_instance = (
  NOT EXISTS (SELECT 1 FROM information_schema.SCHEMATA
    WHERE SCHEMA_NAME NOT IN ('mysql', 'sys', 'information_schema', 'performance_schema', 'learn_platform'))
  AND NOT EXISTS (SELECT 1 FROM information_schema.TABLES
    WHERE TABLE_SCHEMA NOT IN ('mysql', 'sys', 'information_schema', 'performance_schema'))
);
SELECT JSON_EXTRACT(IF(@empty_temporary_instance, '{}',
  'ABORT_USE_ONLY_AN_EMPTY_TEMPORARY_MYSQL_CONTAINER'), '$');
""", (ROOT / "services/sql/init_learning.sql").read_text(encoding="utf-8"), """
USE learn_platform;
DELIMITER $$
CREATE PROCEDURE assert_sql_check(IN passed BOOLEAN, IN detail VARCHAR(128))
BEGIN
  IF passed IS NULL OR NOT passed THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = detail;
  END IF;
END$$
DELIMITER ;

-- 模拟升级前数据库；此处只允许修改该空临时容器内刚初始化的表。
ALTER TABLE resource DROP COLUMN vector_generation;
ALTER TABLE exam_record DROP COLUMN grading_token, DROP COLUMN grading_until;
INSERT INTO exam_record (exam_id, user_id, paper_id, status) VALUES (1001, 11, 21, 1);
INSERT INTO exam_answer (exam_id, question_id, user_answer, ai_score, ai_comment)
VALUES (1001, 101, 'saved original answer', 0, 'AI评分失败,待人工复核'),
       (1001, 102, 'normal zero answer', 0, '真实零分');
"""]

    def check(condition, message):
        parts.append(f"SET @check = ({condition});\nCALL assert_sql_check(@check, '{message}');\n")

    def update(file, method, expected, **params):
        parts.append(f"-- 直接提取 {file}.{method}\n" + mapper_sql(file, method, **params) + ";\n")
        parts.append("SET @affected = ROW_COUNT();\n")
        check(f"@affected = {expected}", f"{method} affected rows must equal {expected}")

    upgrade = (ROOT / "services/sql/upgrade_audit_recovery.sql").read_text(encoding="utf-8")
    for attempt in (1, 2):
        parts.append(f"-- 幂等升级，第 {attempt} 次\n" + upgrade)
        check("SELECT COUNT(*) = 3 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
              "AND ((TABLE_NAME = 'resource' AND COLUMN_NAME = 'vector_generation') OR "
              "(TABLE_NAME = 'exam_record' AND COLUMN_NAME IN ('grading_token', 'grading_until')))",
              f"migration {attempt}: three columns must exist")
        check("SELECT COUNT(*) = 1 FROM exam_answer WHERE question_id = 101 AND ai_score IS NULL "
              "AND user_answer = 'saved original answer'", f"migration {attempt}: failure must remain retryable")
        check("SELECT COUNT(*) = 1 FROM exam_answer WHERE question_id = 102 AND ai_score = 0",
              f"migration {attempt}: normal zero must remain zero")
    check("SELECT IS_NULLABLE = 'YES' FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
          "AND TABLE_NAME = 'resource' AND COLUMN_NAME = 'vector_generation'", "legacy generation must allow NULL")

    now, until = "2030-01-01 12:00:00", "2030-01-01 12:30:00"
    exam_mapper = "ExamRecordMapper.java"
    parts.append("""
INSERT INTO exam_record (exam_id, user_id, paper_id, status, start_time)
VALUES (2001, 11, 21, 0, '2030-01-01 11:50:00');
""")
    begin = dict(examId=2001, userId=11, endTime=now, token="worker-old", until=until)
    update(exam_mapper, "beginGrading", 0, **{**begin, "userId": 12})
    update(exam_mapper, "beginGrading", 1, **begin)
    update(exam_mapper, "beginGrading", 0, **begin)
    parts.append("INSERT INTO exam_answer (exam_id, question_id, user_answer, is_correct) "
                 "VALUES (2001, 201, 'immutable answer', 1);\n")
    check("SELECT COUNT(*) = 0 FROM exam_answer WHERE exam_id = 2001 AND is_correct IS NULL AND ai_score IS NULL",
          "all answers must already be graded before crash recovery")
    resume = dict(examId=2001, userId=11, token="worker-new", until=until, now=now)
    update(exam_mapper, "resumeGrading", 0, **resume)  # 未到期不得接管。
    parts.append("UPDATE exam_record SET grading_until = '2030-01-01 11:59:59' WHERE exam_id = 2001;\n")
    update(exam_mapper, "resumeGrading", 0, **{**resume, "userId": 12})
    update(exam_mapper, "resumeGrading", 1, **resume)  # 无未评分题的status 3也能完成汇总。
    old = dict(examId=2001, userId=11, token="worker-old")
    update(exam_mapper, "renewGrading", 0, **old, until=until)
    update(exam_mapper, "releaseGrading", 0, **old)
    update(exam_mapper, "finishGrading", 0, **old, score=99)
    current = {**old, "token": "worker-new"}
    update(exam_mapper, "releaseGrading", 1, **current)
    update(exam_mapper, "resumeGrading", 1, **{**resume, "token": "worker-final"})
    current["token"] = "worker-final"
    update(exam_mapper, "renewGrading", 1, **current, until="2030-01-01 12:31:00")
    update(exam_mapper, "finishGrading", 1, **current, score=10)
    check("SELECT COUNT(*) = 1 FROM exam_record WHERE exam_id = 2001 AND status = 1 AND score = 10 "
          "AND grading_token IS NULL AND grading_until IS NULL", "finish must clear lease and save score")
    check("SELECT COUNT(*) = 1 FROM exam_answer WHERE exam_id = 2001 AND user_answer = 'immutable answer'",
          "recovery must preserve original answer")
    update(exam_mapper, "resumeGrading", 0, **resume)  # status 1无失败题不能重复领取。
    update(exam_mapper, "resumeGrading", 1, **{**resume, "examId": 1001})  # 旧失败NULL可恢复。

    parts.append("""
INSERT INTO mistake (mistake_id, user_id, question_id, review_stage, streak, next_review_time, mastered)
VALUES (3001, 11, 201, 1, 1, '2030-01-01 12:01:00', 0),
       (3002, 11, 202, 1, 1, NULL, 1), (3003, 11, 203, 0, 0, NULL, 0);
""")
    review = dict(mistakeId=3001, userId=11, expectedStage=1, expectedStreak=1,
                  stage=3, streak=2, nextReviewTime="2030-01-02 12:00:00", mastered=0, now=now)
    update("MistakeMapper.java", "claimReview", 0, **review)  # 未到期。
    parts.append("UPDATE mistake SET next_review_time = '2030-01-01 12:00:00' WHERE mistake_id = 3001;\n")
    update("MistakeMapper.java", "claimReview", 0, **{**review, "userId": 12})
    update("MistakeMapper.java", "claimReview", 0, **{**review, "expectedStage": 0})
    update("MistakeMapper.java", "claimReview", 0, **{**review, "expectedStreak": 0})
    update("MistakeMapper.java", "claimReview", 1, **review)  # 到期边界可推进。
    check("SELECT COUNT(*) = 1 FROM mistake WHERE mistake_id = 3001 AND review_stage = 3 AND streak = 2 "
          "AND next_review_time = '2030-01-02 12:00:00'", "review must persist proposed state")
    parts.append("UPDATE mistake SET next_review_time = NULL WHERE mistake_id = 3001;\n")
    update("MistakeMapper.java", "claimReview", 0, **review)  # 即使到期，旧档位也不能重放。
    update("MistakeMapper.java", "claimReview", 0, **{**review, "mistakeId": 3002})  # 已掌握。
    update("MistakeMapper.java", "claimReview", 1,
           **{**review, "mistakeId": 3003, "expectedStage": 0, "expectedStreak": 0})  # NULL旧排期。
    parts.append("DROP PROCEDURE assert_sql_check;\nSELECT 'SQL_CHECKS_PASSED' AS result;\n")
    return "\n".join(parts)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", required=True, type=Path, help="生成的自包含 SQL 文件路径")
    args = parser.parse_args()
    sql = generate()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(sql, encoding="utf-8", newline="\n")
    print(f"已生成 {args.output.resolve()}；仅供空临时MySQL容器，不代表SQL已执行或通过。")
