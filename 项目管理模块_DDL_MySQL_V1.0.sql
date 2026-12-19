-- =============================================================
-- 信息化项目管理系统 · 项目管理模块 建表脚本
-- 版本：V1.0  日期：2026-12-19
-- 数据库：MySQL 8.0.16+（utf8mb4；CHECK 约束自 8.0.16 起才真正生效）
-- 依据：项目管理模块详细设计_V1.1.md、信息化项目管理系统_PRD_V1.0.md
-- 已落地口径：
--   A6 进度按完成数量（不按工时加权）
--   A7 任务类型 9 类（新增实施、运维）
--   A8 父子层级不限制 + 防循环引用
--   A9 周报三栏自动生成草稿
-- 说明：金额统一 DECIMAL(18,2)；禁用浮点；时间 DATETIME；软删除用 deleted。
-- =============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- -------------------------------------------------------------
-- 1. 人员主档 hr_employee（对应 FR-H01，供任务执行人/项目成员/周报填报人引用）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS hr_employee;
CREATE TABLE hr_employee (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  employee_no   VARCHAR(32)  NOT NULL COMMENT '工号',
  name          VARCHAR(64)  NOT NULL COMMENT '姓名',
  department    VARCHAR(64)  DEFAULT NULL COMMENT '部门',
  position      VARCHAR(64)  DEFAULT NULL COMMENT '岗位',
  hourly_rate   DECIMAL(10,2) DEFAULT NULL COMMENT '标准工时费率(元/人时)，按职级设默认值；用于人工成本核算，项目成员可覆盖',
  role_code     VARCHAR(32)  NOT NULL DEFAULT 'EMPLOYEE' COMMENT '系统角色: MANAGER/PM/MEMBER/EMPLOYEE',
  hire_date     DATE         DEFAULT NULL COMMENT '入职日期',
  leave_date    DATE         DEFAULT NULL COMMENT '离职日期',
  status        TINYINT      NOT NULL DEFAULT 1 COMMENT '状态: 1在职 0离职',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0 COMMENT '软删除: 0否 1是',
  PRIMARY KEY (id),
  UNIQUE KEY uk_employee_no (employee_no),
  KEY idx_employee_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='人员主档';

-- -------------------------------------------------------------
-- 2. 项目主档 pm_project（对应 FR-J01）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pm_project;
CREATE TABLE pm_project (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  project_no    VARCHAR(32)  NOT NULL COMMENT '项目编号',
  name          VARCHAR(200) NOT NULL COMMENT '项目名称',
  customer_id   BIGINT       DEFAULT NULL COMMENT '客户ID（关联客户主档，本期可不建外键）',
  sales_order_id BIGINT      DEFAULT NULL COMMENT '销售订单ID（关联销售订单，本期可不建外键）',
  manager_id    BIGINT       DEFAULT NULL COMMENT '项目经理，引用 hr_employee.id',
  budget_amount DECIMAL(18,2) DEFAULT NULL COMMENT '项目预算金额',
  start_date    DATE         DEFAULT NULL COMMENT '计划开始日期',
  end_date      DATE         DEFAULT NULL COMMENT '计划结束日期',
  project_type  VARCHAR(32)  DEFAULT NULL COMMENT '项目类型',
  status        VARCHAR(20)  NOT NULL DEFAULT 'PLANNING' COMMENT '状态: PLANNING/IN_PROGRESS/ON_HOLD/CLOSED/CANCELLED',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_project_no (project_no),
  KEY idx_project_manager (manager_id),
  KEY idx_project_status (status),
  CONSTRAINT fk_project_manager FOREIGN KEY (manager_id) REFERENCES hr_employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='项目主档';

-- -------------------------------------------------------------
-- 3. 任务表 pm_task（对应 FR-J02，2.1 字段字典，A6/A7/A8）
--    父子自引用：parent_id 不限制层级；进度字段 progress 只存叶子填报值，
--    父任务与项目进度不落库，按 SQL 视图实时汇总（见文末视图）。
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pm_task;
CREATE TABLE pm_task (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  task_no       VARCHAR(32)  NOT NULL COMMENT '任务编号 TASK-年份-序号',
  name          VARCHAR(200) NOT NULL COMMENT '任务名称',
  task_type     VARCHAR(20)  NOT NULL COMMENT '任务类型(9类): REQ/PROTO/DEV/TEST/DEPLOY/BUG/IMPL/OPS/OTHER',
  project_id    BIGINT       NOT NULL COMMENT '所属项目',
  parent_id     BIGINT       DEFAULT NULL COMMENT '父任务ID，NULL为顶层；不限层级，须防循环引用',
  status        VARCHAR(20)  NOT NULL DEFAULT 'PLANNING' COMMENT '状态: PLANNING/NOT_STARTED/IN_PROGRESS/DONE/STALLED/CANCELLED',
  priority      VARCHAR(4)   NOT NULL DEFAULT 'P2' COMMENT '优先级: P0/P1/P2/P3',
  assignee_id   BIGINT       DEFAULT NULL COMMENT '执行人，引用 hr_employee.id；空为未分配',
  start_date    DATE         DEFAULT NULL COMMENT '开始时间',
  due_date      DATE         DEFAULT NULL COMMENT '截止时间（逾期预警依据）',
  actual_finish_date DATE     DEFAULT NULL COMMENT '实际完成时间，状态=DONE时系统自动写入',
  progress      TINYINT      NOT NULL DEFAULT 0 COMMENT '进度0-100；仅叶子由执行人填报，父级由视图汇总',
  estimated_hours DECIMAL(10,2) DEFAULT NULL COMMENT '预估工时(人时)，用于成本/工时加权，不参与进度汇总',
  actual_hours   DECIMAL(10,2) DEFAULT NULL COMMENT '实际工时，来自工时登记汇总，禁止手工修改',
  output_links   TEXT         DEFAULT NULL COMMENT '产出物链接（需求文档/原型/代码/测试报告/部署记录/Bug单）',
  description    TEXT         DEFAULT NULL COMMENT '任务说明',
  sort_no        INT          NOT NULL DEFAULT 0 COMMENT '同分组内手工排序号',
  created_by     BIGINT       DEFAULT NULL COMMENT '创建人',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted        TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_task_no (task_no),
  KEY idx_task_project (project_id),
  KEY idx_task_parent (parent_id),
  KEY idx_task_assignee (assignee_id),
  KEY idx_task_status (status),
  KEY idx_task_priority (priority),
  KEY idx_task_due (due_date),
  CONSTRAINT chk_task_type CHECK (task_type IN ('REQ','PROTO','DEV','TEST','DEPLOY','BUG','IMPL','OPS','OTHER')),
  CONSTRAINT chk_task_status CHECK (status IN ('PLANNING','NOT_STARTED','IN_PROGRESS','DONE','STALLED','CANCELLED')),
  CONSTRAINT chk_task_priority CHECK (priority IN ('P0','P1','P2','P3')),
  CONSTRAINT chk_task_progress CHECK (progress BETWEEN 0 AND 100),
  CONSTRAINT fk_task_project FOREIGN KEY (project_id) REFERENCES pm_project (id),
  CONSTRAINT fk_task_parent FOREIGN KEY (parent_id) REFERENCES pm_task (id),
  CONSTRAINT fk_task_assignee FOREIGN KEY (assignee_id) REFERENCES hr_employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务表';

-- -------------------------------------------------------------
-- 4. 任务状态变更留痕（对应取消/重开需审批，2.3 状态机）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pm_task_status_log;
CREATE TABLE pm_task_status_log (
  id           BIGINT      NOT NULL AUTO_INCREMENT,
  task_id      BIGINT      NOT NULL,
  from_status  VARCHAR(20) DEFAULT NULL COMMENT '原状态',
  to_status    VARCHAR(20) NOT NULL COMMENT '目标状态',
  reason       VARCHAR(500) DEFAULT NULL COMMENT '原因/停滞原因',
  need_approval TINYINT    NOT NULL DEFAULT 0 COMMENT '是否需审批: 0否 1是',
  approver_id  BIGINT      DEFAULT NULL COMMENT '审批人',
  approved     TINYINT     NOT NULL DEFAULT 0 COMMENT '审批结果: 0未审批/驳回 1通过',
  operator_id  BIGINT      NOT NULL COMMENT '操作人',
  created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_log_task (task_id),
  CONSTRAINT fk_log_task FOREIGN KEY (task_id) REFERENCES pm_task (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任务状态变更留痕';

-- -------------------------------------------------------------
-- 5. 工时登记表（对应 FR-H02，支撑 actual_hours / 周报工时合计 / 成员本周工时）
--    实际工时由此表汇总，任务表 actual_hours 禁止手工改。
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pm_timesheet;
CREATE TABLE pm_timesheet (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  task_id     BIGINT       NOT NULL COMMENT '关联任务',
  employee_id BIGINT       NOT NULL COMMENT '登记人',
  work_date   DATE         NOT NULL COMMENT '工时日期',
  hours       DECIMAL(10,2) NOT NULL COMMENT '工时数(人时)',
  remark      VARCHAR(500) DEFAULT NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_ts_task (task_id),
  KEY idx_ts_employee_date (employee_id, work_date),
  CONSTRAINT chk_ts_hours CHECK (hours > 0),
  CONSTRAINT fk_ts_task FOREIGN KEY (task_id) REFERENCES pm_task (id),
  CONSTRAINT fk_ts_employee FOREIGN KEY (employee_id) REFERENCES hr_employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工时登记';

-- -------------------------------------------------------------
-- 6. 项目成员表（对应第五节成员设计）
--    进行中任务数、本周工时为派生字段，不落库，按视图/SQL 汇总。
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pm_project_member;
CREATE TABLE pm_project_member (
  id           BIGINT      NOT NULL AUTO_INCREMENT,
  project_id   BIGINT      NOT NULL,
  employee_id  BIGINT      NOT NULL,
  project_role VARCHAR(20) NOT NULL COMMENT '项目角色: PM/PRODUCT/DEV/TEST/IMPLEMENT/OTHER',
  hourly_rate_override DECIMAL(10,2) DEFAULT NULL COMMENT '项目专属工时费率覆盖，空则取人员主档 hourly_rate',
  duty         VARCHAR(200) DEFAULT NULL COMMENT '项目内职责',
  join_date    DATE        DEFAULT NULL COMMENT '加入日期',
  exit_date    DATE        DEFAULT NULL COMMENT '退出日期',
  created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_project_member (project_id, employee_id),
  KEY idx_member_employee (employee_id),
  CONSTRAINT chk_member_role CHECK (project_role IN ('PM','PRODUCT','DEV','TEST','IMPLEMENT','OTHER')),
  CONSTRAINT fk_member_project FOREIGN KEY (project_id) REFERENCES pm_project (id),
  CONSTRAINT fk_member_employee FOREIGN KEY (employee_id) REFERENCES hr_employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='项目成员';

-- -------------------------------------------------------------
-- 7. 周报主表（对应第四节周报设计，A9 三栏自动生成草稿）
--    状态: DRAFT -> SUBMITTED -> REVIEWED；提交后不可编辑（应用层校验）。
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pm_weekly_report;
CREATE TABLE pm_weekly_report (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  report_no   VARCHAR(32) NOT NULL COMMENT '周报编号',
  reporter_id BIGINT      NOT NULL COMMENT '填报人',
  period_start DATE       NOT NULL COMMENT '周期开始（周一）',
  period_end  DATE        NOT NULL COMMENT '周期结束（周日）',
  this_week_done   TEXT   DEFAULT NULL COMMENT '本周完成（可自动生成草稿，可编辑）',
  next_week_plan   TEXT   DEFAULT NULL COMMENT '进行中/下周计划（可自动生成草稿，可编辑）',
  risk_and_block   TEXT   DEFAULT NULL COMMENT '风险与阻塞（可自动生成草稿，可编辑）',
  total_hours DECIMAL(10,2) DEFAULT NULL COMMENT '工时合计，由工时登记汇总，禁止手工改',
  status      VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态: DRAFT/SUBMITTED/REVIEWED',
  submitted_at DATETIME   DEFAULT NULL COMMENT '提交时间',
  reviewed_by BIGINT      DEFAULT NULL COMMENT '审阅人',
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_report_no (report_no),
  UNIQUE KEY uk_report_person_week (reporter_id, period_start) COMMENT '一人一周一份',
  KEY idx_report_reporter (reporter_id),
  KEY idx_report_status (status),
  CONSTRAINT chk_report_status CHECK (status IN ('DRAFT','SUBMITTED','REVIEWED')),
  CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES hr_employee (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='周报主表';

-- -------------------------------------------------------------
-- 8. 周报-项目关联表（周报关联项目可多选）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pm_weekly_report_project;
CREATE TABLE pm_weekly_report_project (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  report_id   BIGINT NOT NULL,
  project_id  BIGINT NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_report_project (report_id, project_id),
  KEY idx_wrp_project (project_id),
  CONSTRAINT fk_wrp_report FOREIGN KEY (report_id) REFERENCES pm_weekly_report (id),
  CONSTRAINT fk_wrp_project FOREIGN KEY (project_id) REFERENCES pm_project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='周报-项目关联';

SET FOREIGN_KEY_CHECKS = 1;

-- =============================================================
-- 附：关键派生口径的 SQL 说明（供后端实现参考，非建表语句）
-- =============================================================

-- 【A6 进度按完成数量】叶子任务进度存 pm_task.progress；父任务与项目进度不落库，
-- 由应用按"已完成子任务数 ÷ 子任务总数 × 100（四舍五入）"实时计算。
-- 计数规则：仅 status='DONE' 且 progress=100 的子任务计入分子。
-- 示例：某父任务下直接子任务完成情况汇总
-- SELECT
--   COUNT(*) AS total,
--   SUM(CASE WHEN status='DONE' AND progress=100 THEN 1 ELSE 0 END) AS done,
--   ROUND(SUM(CASE WHEN status='DONE' AND progress=100 THEN 1 ELSE 0 END) * 100.0 / COUNT(*)) AS progress_pct
-- FROM pm_task
-- WHERE parent_id = ? AND deleted = 0;
-- 项目进度：把条件改为 parent_id IS NULL AND project_id = ? 即可。

-- 【A8 防循环引用】给任务挂父任务前，须校验新父任务不是该任务自己的后代。
-- 递归向上找祖先，若结果中出现待改任务 id，则拒绝。
-- WITH RECURSIVE ancestors AS (
--   SELECT id, parent_id FROM pm_task WHERE id = ?   -- 候选父任务
--   UNION ALL
--   SELECT t.id, t.parent_id FROM pm_task t JOIN ancestors a ON t.id = a.parent_id
-- )
-- SELECT COUNT(*) FROM ancestors WHERE id = ?;       -- 待改任务id；>0 表示成环，拒绝
-- 说明：数据库无法用外键阻止环，须在应用层（或触发器）按上述逻辑校验。

-- 【实际工时】pm_task.actual_hours 由以下汇总回填，禁止手工改：
-- SELECT task_id, SUM(hours) FROM pm_timesheet WHERE task_id = ? GROUP BY task_id;

-- 【周报工时合计 / 成员本周工时】按工时登记按人按周汇总：
-- SELECT employee_id, SUM(hours) FROM pm_timesheet
-- WHERE employee_id = ? AND work_date BETWEEN ? AND ? GROUP BY employee_id;

-- 【A9 周报三栏草稿】由任务状态自动生成，示例：
-- 本周完成：status='DONE' 且 actual_finish_date 落在本周的任务
-- 进行中/下周计划：status IN ('IN_PROGRESS','NOT_STARTED') 的执行人任务
-- 风险与阻塞：status='STALLED' 的任务 + 关联高风险预警
-- 生成后写入草稿字段，员工可编辑；status=SUBMITTED 后应用层禁止再编辑。
