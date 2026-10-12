-- =============================================================================
-- 答辩演示数据准备:社区帖子 / 回答 / 评论(冷启动)
--
-- 【为什么放在 backend/sql/demo/ 子目录,且不会被自动执行】
--   docker-compose.yml 把 ./sql 挂载到 MySQL 入口目录 /docker-entrypoint-initdb.d,
--   但 MySQL 官方入口脚本只处理该目录【顶层】的可识别文件;子目录会落进
--   "*)" 的 ignoring 分支被忽略。所以本文件【不会被自动执行】——这是刻意设计:
--   演示数据不应在每次空数据卷初始化时被写进任何(含生产)数据库。
--   本脚本是"答辩演示前手动执行一次"的准备步骤,不是自动迁移。
--   详见 README「答辩演示数据准备」。
--
-- 【前置条件】后端至少成功启动过一次(DataInitializer 已创建 admin / student 账号)。
-- 【幂等与安全】重复执行不产生重复行;账号不存在时整体空操作(每处 INSERT 均有守卫)。
-- 【编码】UTF-8;每条语句以 ; 结尾。
-- =============================================================================

USE learn_platform;

-- 取现有账号(取不到则为 NULL,后续所有 INSERT 因守卫条件而空操作;不新建任何用户)
SET @student_id := (SELECT user_id FROM sys_user WHERE username = 'student' LIMIT 1);
SET @admin_id   := (SELECT user_id FROM sys_user WHERE username = 'admin'   LIMIT 1);

-- ---------------------------------------------------------------------------
-- 1) 帖子(audit_status = 1 已过审;type:0=帖子/文章 1=问题)
--    列清单固定为:(user_id, title, content, `type`, view_count, like_count,
--                  comment_count, is_ai, audit_status) —— 共 9 列
-- ---------------------------------------------------------------------------

-- P1 学生提问(问题)
SET @p1_exists := (SELECT COUNT(*) FROM post WHERE title = 'RAG 问答里关键词检索总是不命中,是不是没建全文索引?');
INSERT INTO post (user_id, title, content, `type`, view_count, like_count, comment_count, is_ai, audit_status)
SELECT @student_id,
       'RAG 问答里关键词检索总是不命中,是不是没建全文索引?',
       '用 AI 助手问专业课问题时,回答里的 [1][2] 引用偶尔会跳,感觉语义检索不太稳。文档里提到还有一路关键词召回,但我的库里好像没生效。请问关键词那一路依赖什么?新库还需要额外建索引吗?',
       1, 42, 3, 0, 0, 1
WHERE @student_id IS NOT NULL AND @p1_exists = 0;

-- P2 管理员指南(文章)
SET @p2_exists := (SELECT COUNT(*) FROM post WHERE title = '平台使用指南:5 步跑通「知识库 → AI 助手 → 出题模拟」');
INSERT INTO post (user_id, title, content, `type`, view_count, like_count, comment_count, is_ai, audit_status)
SELECT @admin_id,
       '平台使用指南:5 步跑通「知识库 → AI 助手 → 出题模拟」',
       '很多同学第一次进来不知道从哪开始,这里给一条最小路径:1) 在「我的知识库」新建课程并上传一本 PDF 教材；2) 等解析完成后新建 AI 助手并绑定该课程；3) 提问,观察回答里带 [1][2] 的引用；4) 到「出题模拟」按教材块生成一套题；5) 交卷后查看逐题解析与错题本。',
       0, 128, 15, 1, 0, 1
WHERE @admin_id IS NOT NULL AND @p2_exists = 0;

-- P3 学生提问(问题)
SET @p3_exists := (SELECT COUNT(*) FROM post WHERE title = '扫描版 PDF 上传后解析出来是空的,怎么处理?');
INSERT INTO post (user_id, title, content, `type`, view_count, like_count, comment_count, is_ai, audit_status)
SELECT @student_id,
       '扫描版 PDF 上传后解析出来是空的,怎么处理?',
       '把一本影印版教材传上去,解析状态显示已完成,但分块预览里几乎没有文字,基本都是空的。是不是因为 PDF 本身是扫描件(图片)的原因?这种情况需要额外配置什么服务吗?',
       1, 33, 1, 0, 0, 1
WHERE @student_id IS NOT NULL AND @p3_exists = 0;

-- P4 管理员经验(文章)
SET @p4_exists := (SELECT COUNT(*) FROM post WHERE title = '错题本这样用:把「变式训练」当成二次复习的入口');
INSERT INTO post (user_id, title, content, `type`, view_count, like_count, comment_count, is_ai, audit_status)
SELECT @admin_id,
       '错题本这样用:把「变式训练」当成二次复习的入口',
       '错题本不只是收藏夹。建议的做法是:每次交卷后先看逐题解析,再对错题点「变式训练」生成同考点的新题,当场做一遍确认真的会了；一周后回到错题本,把已经拿手的标记为「已掌握」。这样错题才是被消化的,而不是躺在一张表里。',
       0, 96, 11, 1, 0, 1
WHERE @admin_id IS NOT NULL AND @p4_exists = 0;

-- P5 学生分享(帖子)
SET @p5_exists := (SELECT COUNT(*) FROM post WHERE title = '分享:我用「学习计划」把通勤时间用起来的一周');
INSERT INTO post (user_id, title, content, `type`, view_count, like_count, comment_count, is_ai, audit_status)
SELECT @student_id,
       '分享:我用「学习计划」把通勤时间用起来的一周',
       '这一周把每天通勤的 40 分钟排进了学习计划:早上背 15 个专业名词,晚上回家做一节变式训练。打卡 7 天没断,比之前漫无目的地刷页面踏实多了。计划可以拆成小任务,当天完不成顺延也不焦虑。',
       0, 57, 8, 0, 0, 1
WHERE @student_id IS NOT NULL AND @p5_exists = 0;

-- P6 管理员公告(帖子)
SET @p6_exists := (SELECT COUNT(*) FROM post WHERE title = '关于社区内容审核:发帖后为什么只有自己能看到?');
INSERT INTO post (user_id, title, content, `type`, view_count, like_count, comment_count, is_ai, audit_status)
SELECT @admin_id,
       '关于社区内容审核:发帖后为什么只有自己能看到?',
       '为保持社区质量,新帖默认进入待审核:作者本人可见、其他人不可见；管理员在「内容审核 → 社区帖子」通过后才对所有人可见。这是平台设定,不是发帖失败,请耐心等待审核结果。',
       0, 74, 5, 0, 0, 1
WHERE @admin_id IS NOT NULL AND @p6_exists = 0;

-- 取回本次要挂回答/评论的帖子 ID(取不到则为 NULL,对应 INSERT 空操作)
SET @q1 := (SELECT post_id FROM post WHERE title = 'RAG 问答里关键词检索总是不命中,是不是没建全文索引?' LIMIT 1);
SET @q3 := (SELECT post_id FROM post WHERE title = '扫描版 PDF 上传后解析出来是空的,怎么处理?' LIMIT 1);
SET @p2 := (SELECT post_id FROM post WHERE title = '平台使用指南:5 步跑通「知识库 → AI 助手 → 出题模拟」' LIMIT 1);
SET @p4 := (SELECT post_id FROM post WHERE title = '错题本这样用:把「变式训练」当成二次复习的入口' LIMIT 1);

-- ---------------------------------------------------------------------------
-- 2) 回答(仅挂在 type=1 的问题帖上)
--    列清单固定为:(post_id, user_id, content, is_accepted, like_count) —— 共 5 列
-- ---------------------------------------------------------------------------

-- A1:管理员回答 P1,并被采纳
SET @a1_exists := (SELECT COUNT(*) FROM answer WHERE post_id = @q1 AND user_id = @admin_id);
INSERT INTO answer (post_id, user_id, content, is_accepted, like_count)
SELECT @q1, @admin_id,
       '关键词那一路上的是 doc_chunk 的 ngram 全文索引。新库的 init_learning.sql 已经建好索引,开箱即可用；如果你的库是从更早的脚本升级来的,需要手动执行 backend/sql/upgrade_fulltext_index.sql。没有索引时检索会自动降级为「仅向量」,不会报错,所以你会觉得「不太准」却看不到明确的报错信息。',
       1, 6
WHERE @q1 IS NOT NULL AND @admin_id IS NOT NULL AND @a1_exists = 0;

-- A2:管理员回答 P3,并被采纳
SET @a2_exists := (SELECT COUNT(*) FROM answer WHERE post_id = @q3 AND user_id = @admin_id);
INSERT INTO answer (post_id, user_id, content, is_accepted, like_count)
SELECT @q3, @admin_id,
       '影印/扫描件本身没有文字层,需要 OCR 才能抽出文字。部署时把 OCR_BASE_URL 指向 PaddleOCR 服务即可启用 OCR；不配置时 OCR 关闭,解析结果自然是空的。配置好之后重新上传,或对已传文档触发重新解析即可。',
       1, 4
WHERE @q3 IS NOT NULL AND @admin_id IS NOT NULL AND @a2_exists = 0;

-- ---------------------------------------------------------------------------
-- 3) 评论 列清单固定为:(post_id, user_id, content) —— 共 3 列
-- ---------------------------------------------------------------------------

-- C1:学生评论 P2
SET @c1_exists := (SELECT COUNT(*) FROM comment WHERE post_id = @p2 AND user_id = @student_id AND content = '按这个路径走了一遍,绑定课程后 AI 助手的引用确实能点开对照原文,比直接问通用大模型靠谱。');
INSERT INTO comment (post_id, user_id, content)
SELECT @p2, @student_id,
       '按这个路径走了一遍,绑定课程后 AI 助手的引用确实能点开对照原文,比直接问通用大模型靠谱。'
WHERE @p2 IS NOT NULL AND @student_id IS NOT NULL AND @c1_exists = 0;

-- C2:学生评论 P4
SET @c2_exists := (SELECT COUNT(*) FROM comment WHERE post_id = @p4 AND user_id = @student_id AND content = '试了变式训练,生成的题和错题同一考点但换了情境,再做一遍才发现上次是蒙对的。');
INSERT INTO comment (post_id, user_id, content)
SELECT @p4, @student_id,
       '试了变式训练,生成的题和错题同一考点但换了情境,再做一遍才发现上次是蒙对的。'
WHERE @p4 IS NOT NULL AND @student_id IS NOT NULL AND @c2_exists = 0;

-- 说明:本脚本不插入 resource(公共教材库)行——resource.file_url 指向上传目录内的
-- 真实文件,纯 SQL 造出的行点开必然 404。公共教材请按 README「答辩演示数据准备」
-- 手动上传一份 experiments/materials/ 下的 PDF 并设为公开,顺带演示审核流。
