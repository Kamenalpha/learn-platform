-- 审查整改:向量代次原子切换及考试评分恢复。旧索引NULL代次仍可读。
-- 单Java实例摄取/删除串行;本脚本不删除任何资料、向量或原作答。
USE learn_platform;

SET @ddl = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'resource' AND COLUMN_NAME = 'vector_generation') = 0,
    'ALTER TABLE resource ADD COLUMN vector_generation VARCHAR(36) NULL DEFAULT NULL COMMENT ''当前可检索向量代次;NULL兼容旧索引''',
    'SELECT 1')
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_record' AND COLUMN_NAME = 'grading_token') = 0,
    'ALTER TABLE exam_record ADD COLUMN grading_token VARCHAR(36) NULL DEFAULT NULL COMMENT ''评分工作者令牌''',
    'SELECT 1')
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_record' AND COLUMN_NAME = 'grading_until') = 0,
    'ALTER TABLE exam_record ADD COLUMN grading_until DATETIME NULL DEFAULT NULL COMMENT ''评分租约;空或到期可恢复''',
    'SELECT 1')
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 旧版AI失败0分是占位而非真实分数,转为NULL使已保存的作答可以重试。
UPDATE exam_answer SET ai_score = NULL
WHERE ai_score = 0 AND ai_comment LIKE 'AI评分失败%';
