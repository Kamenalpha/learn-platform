-- ============================================================
-- 升级脚本:错题本升级为间隔重复复习队列(2026-10-09)
-- 用途:错题本不再只"收集",而是按间隔重复规则排期复习:
--        mistake 表补 4 列调度状态 + 1 个到期查询索引,并新增 review_log 作答历史表。
-- 老库直接执行本脚本;新库执行 init_learning.sql 已含这些列与表。
-- 可重复执行(information_schema 守卫):列/索引/表任一已存在即自动跳过,
--       重复执行不报错、不改变已有数据(与 upgrade_fulltext_index.sql 同一约定)。
-- 注意:本脚本只加列与建表,不改动既有数据;老库升级后已有错题
--       next_review_time 为 NULL(未排期),首次复习自评后进入调度。
-- ============================================================
USE learn_platform;

-- 1. mistake.review_stage(间隔档位)
SET @ddl = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'mistake'
        AND COLUMN_NAME = 'review_stage') = 0,
    'ALTER TABLE mistake ADD COLUMN review_stage INT NOT NULL DEFAULT 0 COMMENT ''间隔重复:当前档位(间隔表下标)''',
    'SELECT 1')
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. mistake.streak(连续答对次数)
SET @ddl = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'mistake'
        AND COLUMN_NAME = 'streak') = 0,
    'ALTER TABLE mistake ADD COLUMN streak INT NOT NULL DEFAULT 0 COMMENT ''间隔重复:连续答对次数(>=2 跳档)''',
    'SELECT 1')
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 3. mistake.next_review_time(下次到期时间)
SET @ddl = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'mistake'
        AND COLUMN_NAME = 'next_review_time') = 0,
    'ALTER TABLE mistake ADD COLUMN next_review_time DATETIME NULL DEFAULT NULL COMMENT ''下次复习到期时间(空=未排期)''',
    'SELECT 1')
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 4. mistake.last_review_time(最近一次复习时间)
SET @ddl = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'mistake'
        AND COLUMN_NAME = 'last_review_time') = 0,
    'ALTER TABLE mistake ADD COLUMN last_review_time DATETIME NULL DEFAULT NULL COMMENT ''最近一次复习时间''',
    'SELECT 1')
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 5. 到期队列查询索引(user_id + next_review_time)
SET @ddl = (
  SELECT IF(
    (SELECT COUNT(*) FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'mistake'
        AND INDEX_NAME = 'idx_user_review') = 0,
    'ALTER TABLE mistake ADD INDEX idx_user_review (user_id, next_review_time)',
    'SELECT 1')
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 6. review_log 作答历史表(掌握度评分的唯一历史来源;CREATE TABLE IF NOT EXISTS 天然幂等)
CREATE TABLE IF NOT EXISTS review_log (
  review_log_id BIGINT   NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  mistake_id    BIGINT   NOT NULL COMMENT '错题ID',
  user_id       BIGINT   NOT NULL COMMENT '用户ID',
  source        TINYINT  NOT NULL COMMENT '来源:0 复习自评 1 考试判分',
  correct       TINYINT  NOT NULL COMMENT '本次是否答对:0否 1是',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
  PRIMARY KEY (review_log_id),
  KEY idx_mistake_time (mistake_id, create_time),
  KEY idx_user_time (user_id, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '复习作答日志表';
