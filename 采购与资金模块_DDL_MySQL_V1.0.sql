-- =============================================================
-- 信息化项目管理系统 · 销售/采购/资金/成本/风险 建表脚本
-- 版本：V1.0  日期：2026-12-19
-- 数据库：MySQL 8.0.16+（utf8mb4；CHECK 约束自 8.0.16 起生效）
-- 依据：信息化项目管理系统_PRD_V1.0.md 7.1/7.2/7.5~7.9、十、数据与埋点
-- 衔接：人员主档 hr_employee、项目主档 pm_project 见《项目管理模块_DDL_MySQL_V1.0.sql》
-- 已落地口径：
--   A3 采购履约状态(6阶) 与 付款状态(3阶) 正交；付款状态由流水派生，禁止手工改
--   A4 订单金额含税口径（2026-12-19 确认）：amount 存含税，新增 amount_excluding_tax(不含税)、tax_amount(税额)，三者满足 含税=不含税+税额；毛利按不含税计
--   资金底线台账化：流水去重 / 月度对账标记 / 异常金额告警
-- 约定：金额 DECIMAL(18,2) 禁浮点；时间 DATETIME；软删除 deleted；派生字段不落库。
-- =============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- -------------------------------------------------------------
-- 1. 客户主档 sls_customer（FR-S01）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS sls_customer;
CREATE TABLE sls_customer (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  customer_no   VARCHAR(32)  NOT NULL COMMENT '客户编号',
  name          VARCHAR(200) NOT NULL COMMENT '客户名称（唯一）',
  credit_code   VARCHAR(32)  DEFAULT NULL COMMENT '统一社会信用代码',
  contact_name  VARCHAR(64)  DEFAULT NULL COMMENT '联系人',
  contact_phone VARCHAR(32)  DEFAULT NULL COMMENT '联系电话',
  industry      VARCHAR(64)  DEFAULT NULL COMMENT '行业（项目分布维度）',
  credit_level  VARCHAR(8)   DEFAULT NULL COMMENT '信用等级: AAA/AA/A/BBB/BB/B/C/D',
  status        VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT '状态: ACTIVE启用/INACTIVE停用',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_customer_name (name),
  UNIQUE KEY uk_customer_no (customer_no),
  KEY idx_customer_status (status),
  CONSTRAINT chk_customer_status CHECK (status IN ('ACTIVE','INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户主档';

-- -------------------------------------------------------------
-- 2. 供应商主档 pur_supplier（采购合同引用）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pur_supplier;
CREATE TABLE pur_supplier (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  supplier_no   VARCHAR(32)  NOT NULL COMMENT '供应商编号',
  name          VARCHAR(200) NOT NULL COMMENT '供应商名称',
  credit_code   VARCHAR(32)  DEFAULT NULL COMMENT '统一社会信用代码',
  contact_name  VARCHAR(64)  DEFAULT NULL COMMENT '联系人',
  contact_phone VARCHAR(32)  DEFAULT NULL COMMENT '联系电话',
  status        VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_supplier_no (supplier_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='供应商主档';

-- -------------------------------------------------------------
-- 3. 销售订单 sls_order（FR-S02/S03）
--    状态机: DRAFT→SIGNED→INVOICED→PARTIAL_RECEIVED→CLOSED；取消为独立分支
-- -------------------------------------------------------------
DROP TABLE IF EXISTS sls_order;
CREATE TABLE sls_order (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  order_no      VARCHAR(32)  NOT NULL COMMENT '订单编号（自动生成）',
  customer_id   BIGINT       NOT NULL COMMENT '客户ID',
  project_id    BIGINT       DEFAULT NULL COMMENT '关联项目（1订单:1项目，本期弱关联）',
  amount        DECIMAL(18,2) NOT NULL COMMENT '订单金额（含税，如100万即填1000000.00）',
  amount_excluding_tax DECIMAL(18,2) NOT NULL COMMENT '不含税金额（A4 新增）',
  tax_amount    DECIMAL(18,2) NOT NULL COMMENT '税额（A4 新增）',
  sign_date     DATE         DEFAULT NULL COMMENT '签订日期',
  invoice_date  DATE         DEFAULT NULL COMMENT '开票日期（本月应收口径依赖）',
  status        VARCHAR(20)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/SIGNED/INVOICED/PARTIAL_RECEIVED/CLOSED/CANCELLED',
  created_by    BIGINT       DEFAULT NULL,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_order_customer (customer_id),
  KEY idx_order_project (project_id),
  KEY idx_order_status (status),
  KEY idx_order_invoice_date (invoice_date),
  CONSTRAINT chk_order_amount CHECK (amount > 0),
  CONSTRAINT chk_order_tax_split CHECK (amount = amount_excluding_tax + tax_amount) COMMENT '含税=不含税+税额，三者须一致',
  CONSTRAINT chk_order_status CHECK (status IN ('DRAFT','SIGNED','INVOICED','PARTIAL_RECEIVED','CLOSED','CANCELLED')),
  CONSTRAINT fk_order_customer FOREIGN KEY (customer_id) REFERENCES sls_customer (id),
  CONSTRAINT fk_order_project FOREIGN KEY (project_id) REFERENCES pm_project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售订单';

-- -------------------------------------------------------------
-- 4. 销售订单状态流转日志（FR-S03 每次流转记录操作人时间）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS sls_order_status_log;
CREATE TABLE sls_order_status_log (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  order_id    BIGINT      NOT NULL,
  from_status VARCHAR(20) DEFAULT NULL,
  to_status   VARCHAR(20) NOT NULL,
  operator_id BIGINT      NOT NULL,
  remark      VARCHAR(500) DEFAULT NULL,
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_order_log (order_id),
  CONSTRAINT fk_orderlog_order FOREIGN KEY (order_id) REFERENCES sls_order (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售订单状态流转日志';

-- -------------------------------------------------------------
-- 5. 采购合同/订单 pur_contract（FR-P01/P02/P03，A3 正交状态）
--    fulfillment_status: 履约6阶；payment_status: 付款3阶（由付款流水派生）
--    累计已付款/累计未付款不落库，见文末视图 v_pur_contract_ledger。
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pur_contract;
CREATE TABLE pur_contract (
  id                 BIGINT       NOT NULL AUTO_INCREMENT,
  contract_no        VARCHAR(32)  NOT NULL COMMENT '合同编号',
  supplier_id        BIGINT       NOT NULL COMMENT '供应商',
  project_id         BIGINT       DEFAULT NULL COMMENT '关联项目',
  contract_amount    DECIMAL(18,2) NOT NULL COMMENT '合同金额（≥0）',
  sign_date          DATE         DEFAULT NULL COMMENT '签订日期',
  fulfillment_status VARCHAR(24)  NOT NULL DEFAULT 'INQUIRY' COMMENT '履约6阶: INQUIRY/BIDDING/CONTRACTING/SIGNED/NOT_DELIVERED/DELIVERED_ACCEPTED',
  payment_status     VARCHAR(16)  NOT NULL DEFAULT 'UNPAID' COMMENT '付款3阶(派生): UNPAID/PARTIAL/PAID',
  skip_bidding_reason VARCHAR(500) DEFAULT NULL COMMENT '跳过招标原因（单一来源等，A3）',
  created_by         BIGINT       DEFAULT NULL,
  created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted            TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_contract_no (contract_no),
  KEY idx_contract_supplier (supplier_id),
  KEY idx_contract_project (project_id),
  KEY idx_contract_fulfill (fulfillment_status),
  KEY idx_contract_pay (payment_status),
  CONSTRAINT chk_contract_amount CHECK (contract_amount >= 0),
  CONSTRAINT chk_contract_fulfill CHECK (fulfillment_status IN ('INQUIRY','BIDDING','CONTRACTING','SIGNED','NOT_DELIVERED','DELIVERED_ACCEPTED')),
  CONSTRAINT chk_contract_pay CHECK (payment_status IN ('UNPAID','PARTIAL','PAID')),
  CONSTRAINT fk_contract_supplier FOREIGN KEY (supplier_id) REFERENCES pur_supplier (id),
  CONSTRAINT fk_contract_project FOREIGN KEY (project_id) REFERENCES pm_project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购合同（履约/付款状态正交）';

-- -------------------------------------------------------------
-- 6. 采购履约状态流转日志（状态禁止回退，回退需审批留痕）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS pur_fulfill_log;
CREATE TABLE pur_fulfill_log (
  id           BIGINT      NOT NULL AUTO_INCREMENT,
  contract_id  BIGINT      NOT NULL,
  from_status  VARCHAR(24) DEFAULT NULL,
  to_status    VARCHAR(24) NOT NULL,
  is_rollback  TINYINT     NOT NULL DEFAULT 0 COMMENT '是否回退: 0否 1是',
  reason       VARCHAR(500) DEFAULT NULL,
  approver_id  BIGINT      DEFAULT NULL,
  operator_id  BIGINT      NOT NULL,
  created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_fulfill_contract (contract_id),
  CONSTRAINT fk_fulfill_contract FOREIGN KEY (contract_id) REFERENCES pur_contract (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购履约状态流转日志';

-- -------------------------------------------------------------
-- 7. 应付单 fin_payable（FR-O01：从已签订采购合同生成）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS fin_payable;
CREATE TABLE fin_payable (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  payable_no   VARCHAR(32)  NOT NULL COMMENT '应付单号',
  contract_id  BIGINT       NOT NULL COMMENT '关联采购合同',
  amount       DECIMAL(18,2) NOT NULL COMMENT '应付金额',
  due_date     DATE         DEFAULT NULL COMMENT '到期日',
  reconcile_status VARCHAR(16) NOT NULL DEFAULT 'UNRECONCILED' COMMENT '对账: UNRECONCILED未对账/RECONCILED已对账（FR-O03）',
  reconcile_date DATE        DEFAULT NULL COMMENT '对账日期',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted      TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_payable_no (payable_no),
  KEY idx_payable_contract (contract_id),
  KEY idx_payable_reconcile (reconcile_status, reconcile_date),
  CONSTRAINT chk_payable_amount CHECK (amount >= 0),
  CONSTRAINT chk_reconcile CHECK (reconcile_status IN ('UNRECONCILED','RECONCILED')),
  CONSTRAINT fk_payable_contract FOREIGN KEY (contract_id) REFERENCES pur_contract (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应付单';

-- -------------------------------------------------------------
-- 8. 付款流水 fin_payment（FR-O02/O04，台账模式幂等）
--    去重：contract_id + voucher_no 唯一；超额由应用层校验（≤合同金额）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS fin_payment;
CREATE TABLE fin_payment (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  payment_no   VARCHAR(32)  NOT NULL COMMENT '付款流水号',
  contract_id  BIGINT       NOT NULL COMMENT '关联采购合同',
  payable_id   BIGINT       DEFAULT NULL COMMENT '关联应付单',
  amount       DECIMAL(18,2) NOT NULL COMMENT '本次付款金额',
  payment_date DATE         NOT NULL COMMENT '付款日期',
  voucher_no   VARCHAR(64)  NOT NULL COMMENT '凭证号（去重键之一）',
  remark       VARCHAR(500) DEFAULT NULL,
  created_by   BIGINT       DEFAULT NULL,
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted      TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_payment_no (payment_no),
  UNIQUE KEY uk_payment_dedup (contract_id, voucher_no) COMMENT '台账幂等：同合同同凭证号禁止重复',
  KEY idx_payment_contract (contract_id),
  KEY idx_payment_date (payment_date),
  CONSTRAINT chk_payment_amount CHECK (amount > 0),
  CONSTRAINT fk_payment_contract FOREIGN KEY (contract_id) REFERENCES pur_contract (id),
  CONSTRAINT fk_payment_payable FOREIGN KEY (payable_id) REFERENCES fin_payable (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='付款流水';

-- -------------------------------------------------------------
-- 9. 应收单 fin_receivable（FR-A01：从已开票销售订单生成）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS fin_receivable;
CREATE TABLE fin_receivable (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  receivable_no VARCHAR(32)  NOT NULL COMMENT '应收单号',
  order_id      BIGINT       NOT NULL COMMENT '关联销售订单',
  customer_id   BIGINT       NOT NULL COMMENT '客户（冗余，便于账龄按客户查）',
  amount        DECIMAL(18,2) NOT NULL COMMENT '应收金额',
  invoice_date  DATE         DEFAULT NULL COMMENT '开票日期',
  due_date      DATE         DEFAULT NULL COMMENT '到期日（账龄起算）',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_receivable_no (receivable_no),
  KEY idx_receivable_order (order_id),
  KEY idx_receivable_due (due_date),
  CONSTRAINT chk_receivable_amount CHECK (amount >= 0),
  CONSTRAINT fk_receivable_order FOREIGN KEY (order_id) REFERENCES sls_order (id),
  CONSTRAINT fk_receivable_customer FOREIGN KEY (customer_id) REFERENCES sls_customer (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应收单';

-- -------------------------------------------------------------
-- 10. 收款流水 fin_receipt（FR-A02/A03/A04）
--     去重：receivable_id + voucher_no 唯一；超额收款由应用层校验
-- -------------------------------------------------------------
DROP TABLE IF EXISTS fin_receipt;
CREATE TABLE fin_receipt (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  receipt_no    VARCHAR(32)  NOT NULL COMMENT '收款流水号',
  receivable_id BIGINT       NOT NULL COMMENT '关联应收单',
  amount        DECIMAL(18,2) NOT NULL COMMENT '收款金额',
  receipt_date  DATE         NOT NULL COMMENT '收款日期',
  voucher_no    VARCHAR(64)  NOT NULL COMMENT '凭证号（去重键之一）',
  remark        VARCHAR(500) DEFAULT NULL,
  created_by    BIGINT       DEFAULT NULL,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_receipt_no (receipt_no),
  UNIQUE KEY uk_receipt_dedup (receivable_id, voucher_no) COMMENT '台账幂等：同应收单同凭证号禁止重复',
  KEY idx_receipt_receivable (receivable_id),
  KEY idx_receipt_date (receipt_date),
  CONSTRAINT chk_receipt_amount CHECK (amount > 0),
  CONSTRAINT fk_receipt_receivable FOREIGN KEY (receivable_id) REFERENCES fin_receivable (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收款流水';

-- -------------------------------------------------------------
-- 11. 资金异常告警 fin_fund_alert（FR-A04 负金额/超额收款/超额付款）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS fin_fund_alert;
CREATE TABLE fin_fund_alert (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  alert_type  VARCHAR(32) NOT NULL COMMENT '类型: NEGATIVE_AMOUNT/OVER_RECEIPT/OVER_PAYMENT',
  biz_type    VARCHAR(16) NOT NULL COMMENT 'RECEIPT收款/PAYMENT付款',
  biz_id      BIGINT      NOT NULL COMMENT '关联流水ID',
  detail      VARCHAR(500) DEFAULT NULL COMMENT '告警说明',
  handle_status VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/PROCESSED/IGNORED',
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_alert_biz (biz_type, biz_id),
  KEY idx_alert_status (handle_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资金异常告警';

-- -------------------------------------------------------------
-- 12. 项目预算 cst_budget（FR-C01 分科目：人工/采购/差旅/其他）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS cst_budget;
CREATE TABLE cst_budget (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  project_id   BIGINT       NOT NULL,
  subject      VARCHAR(20)  NOT NULL COMMENT '科目: LABOR人工/PROCUREMENT采购/TRAVEL差旅/OTHER其他',
  budget_amount DECIMAL(18,2) NOT NULL COMMENT '预算金额',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_budget_project_subject (project_id, subject),
  CONSTRAINT chk_budget_subject CHECK (subject IN ('LABOR','PROCUREMENT','TRAVEL','OTHER')),
  CONSTRAINT chk_budget_amount CHECK (budget_amount >= 0),
  CONSTRAINT fk_budget_project FOREIGN KEY (project_id) REFERENCES pm_project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='项目分科目预算';

-- -------------------------------------------------------------
-- 13. 其他费用 cst_expense（FR-C02 实际成本归集：人工+采购+其他费用）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS cst_expense;
CREATE TABLE cst_expense (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  project_id   BIGINT       NOT NULL,
  subject      VARCHAR(20)  NOT NULL COMMENT '科目: TRAVEL差旅/OTHER其他',
  amount       DECIMAL(18,2) NOT NULL,
  expense_date DATE         DEFAULT NULL,
  remark       VARCHAR(500) DEFAULT NULL,
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_expense_project (project_id),
  CONSTRAINT chk_expense_amount CHECK (amount >= 0),
  CONSTRAINT fk_expense_project FOREIGN KEY (project_id) REFERENCES pm_project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='其他费用';

-- -------------------------------------------------------------
-- 14. 风险项 rsk_item（FR-R01/R02，风险值=概率×影响，等级派生）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS rsk_item;
CREATE TABLE rsk_item (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  risk_no       VARCHAR(32)  NOT NULL COMMENT '风险编号',
  category      VARCHAR(20)  NOT NULL COMMENT '大类: PROJECT项目/PURCHASE采购/SALES销售/RECEIVABLE回款',
  sub_category  VARCHAR(32)  DEFAULT NULL COMMENT '子类: 需求变更/代码质量/范围变更/进度偏差/成本偏差等',
  name          VARCHAR(200) NOT NULL COMMENT '风险名称',
  project_id    BIGINT       DEFAULT NULL COMMENT '关联项目（采购/销售/回款风险可为空）',
  probability   TINYINT      NOT NULL COMMENT '概率1-5',
  impact        TINYINT      NOT NULL COMMENT '影响1-5',
  risk_value    TINYINT      NOT NULL COMMENT '风险值=概率×影响，系统计算禁止手工录入',
  level         VARCHAR(8)   NOT NULL COMMENT '等级: HIGH≥15/MID 8-14/LOW 1-7',
  threshold     VARCHAR(200) DEFAULT NULL COMMENT '触发阈值（可配置）',
  owner_id      BIGINT       DEFAULT NULL COMMENT '责任人',
  handle_status VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING待评估/PROCESSING处理中/CLOSED已关闭/ACCEPTED已接受',
  alert_enabled TINYINT      NOT NULL DEFAULT 1 COMMENT '预警开关',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_risk_no (risk_no),
  KEY idx_risk_category (category, sub_category),
  KEY idx_risk_project (project_id),
  CONSTRAINT chk_risk_prob CHECK (probability BETWEEN 1 AND 5),
  CONSTRAINT chk_risk_impact CHECK (impact BETWEEN 1 AND 5),
  CONSTRAINT chk_risk_level CHECK (level IN ('HIGH','MID','LOW')),
  CONSTRAINT chk_risk_status CHECK (handle_status IN ('PENDING','PROCESSING','CLOSED','ACCEPTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='风险项';

-- -------------------------------------------------------------
-- 15. 风险预警记录 rsk_alert（FR-R03 高风险自动预警）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS rsk_alert;
CREATE TABLE rsk_alert (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  risk_id     BIGINT      NOT NULL,
  trigger_value TINYINT   NOT NULL COMMENT '触发时风险值',
  level       VARCHAR(8)  NOT NULL COMMENT 'HIGH/MID/LOW',
  receiver_id BIGINT      DEFAULT NULL COMMENT '推送责任人',
  push_status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SENT/FAILED',
  handle_note VARCHAR(500) DEFAULT NULL,
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_alert_risk (risk_id),
  CONSTRAINT fk_alert_risk FOREIGN KEY (risk_id) REFERENCES rsk_item (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='风险预警记录';

-- -------------------------------------------------------------
-- 16. 埋点事件 ana_event（第十节埋点需求）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS ana_event;
CREATE TABLE ana_event (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  event_code  VARCHAR(64) NOT NULL COMMENT '事件: DASH_DRILL/dataSET_CREATE/CHART_SAVE等',
  user_id     BIGINT      DEFAULT NULL,
  biz_id      BIGINT      DEFAULT NULL COMMENT '关联对象ID',
  payload     JSON        DEFAULT NULL COMMENT '扩展参数',
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_event_code (event_code),
  KEY idx_event_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='埋点事件';

SET FOREIGN_KEY_CHECKS = 1;

-- =============================================================
-- 附：关键派生口径 SQL（供后端/视图实现，驾驶舱与自助分析共用）
-- =============================================================

-- 【A3 采购台账：累计已付款 / 累计未付款 / 付款状态】订单金额与付款流水派生，不落库。
-- CREATE OR REPLACE VIEW v_pur_contract_ledger AS
-- SELECT c.id AS contract_id, c.contract_no, c.supplier_id, c.project_id,
--        c.contract_amount, c.fulfillment_status,
--        COALESCE(SUM(p.amount),0) AS paid_amount,
--        c.contract_amount - COALESCE(SUM(p.amount),0) AS unpaid_amount,
--        CASE WHEN COALESCE(SUM(p.amount),0)=0 THEN 'UNPAID'
--             WHEN COALESCE(SUM(p.amount),0) < c.contract_amount THEN 'PARTIAL'
--             ELSE 'PAID' END AS payment_status_calc
-- FROM pur_contract c LEFT JOIN fin_payment p ON p.contract_id=c.id AND p.deleted=0
-- WHERE c.deleted=0 GROUP BY c.id;

-- 【本月应收】已开票未收款金额（自然月，按开票日期）：
-- SELECT SUM(r.amount - COALESCE(rc.received,0))
-- FROM fin_receivable r
-- LEFT JOIN (SELECT receivable_id, SUM(amount) received FROM fin_receipt WHERE deleted=0 GROUP BY receivable_id) rc
--   ON rc.receivable_id=r.id
-- WHERE r.invoice_date BETWEEN ? AND ? AND r.deleted=0 AND (r.amount-COALESCE(rc.received,0))>0;

-- 【本月应付】已对账未付款金额（自然月，按对账日期）：
-- SELECT SUM(p.amount - COALESCE(py.paid,0))
-- FROM fin_payable p
-- LEFT JOIN (SELECT payable_id, SUM(amount) paid FROM fin_payment WHERE deleted=0 GROUP BY payable_id) py
--   ON py.payable_id=p.id
-- WHERE p.reconcile_status='RECONCILED' AND p.reconcile_date BETWEEN ? AND ? AND p.deleted=0;

-- 【订单合计金额】有效销售订单含税金额之和（排除草稿/取消）：
-- SELECT SUM(amount) FROM sls_order WHERE status IN ('SIGNED','INVOICED','PARTIAL_RECEIVED','CLOSED') AND deleted=0;

-- 【应收账龄 30/60/90 三档】按到期日与未收金额：
-- 未收 = 应收额 - Σ收款；账龄 = 统计日 - 到期日；
-- 0-30天 / 31-60天 / 61-90天 / >90天 四档汇总（对应 30/60/90 三档阈值）。

-- 【驾驶舱 L1=L2=L3 口径一致硬约束】
-- 三层不得各写 SQL；应统一走同一组视图/服务（如 v_dash_*），L2 按 project_id 过滤、
-- L3 返回构成该指标的单据明细，汇总值必须与上层完全一致。

-- 【风险值/等级】应用层计算：risk_value = probability * impact；
-- level = CASE WHEN risk_value>=15 THEN 'HIGH' WHEN risk_value>=8 THEN 'MID' ELSE 'LOW' END；
-- 风险值跨档变更（如 12→16）时自动生成 rsk_alert 并推送 owner_id。
