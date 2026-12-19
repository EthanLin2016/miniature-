-- =============================================================
-- 迁移脚本 V1：为状态流转加乐观锁字段 version
-- 背景：研发落地文档第五节要求主表加 version 乐观锁防读-改-写竞态；
--       但项目管理模块_DDL_MySQL_V1.0.sql 建表脚本未包含该列，故补此迁移。
-- 执行：在执行完原始 DDL 之后运行本脚本。MySQL 8.0.16+。
-- =============================================================

ALTER TABLE pm_task
    ADD COLUMN version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号' AFTER created_by;

-- 列表/看板统一 orderByDesc(updated_at)，原 DDL 无该列索引，数据量大后 filesort 全表。
ALTER TABLE pm_task ADD INDEX idx_task_updated (updated_at, deleted);

-- project_id + parent_id IS NULL 的项目进度汇总/顶层任务筛选复合索引。
ALTER TABLE pm_task ADD INDEX idx_task_project_parent (project_id, parent_id, deleted);

-- 若后续 pm_project/sls_order 等也启用乐观锁，按同法追加：
-- ALTER TABLE pm_project ADD COLUMN version INT NOT NULL DEFAULT 0;
