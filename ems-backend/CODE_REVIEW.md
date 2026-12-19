# 代码审查报告（性能 / 安全）· 2026-12-19

> 审查人：吴八哥（Senior Developer）｜范围：`ems-backend` 全部 39 个 Java 源文件 + mapper XML + 配置
> 依据：`研发落地开发文档_V1.0.md`（状态机、派生字段、事务幂等、@DataScope）、`Excel导入导出能力设计_V1.0.md`（5000 行/批、整批回滚）
> 结论：**发现 22 项，已修复 18 项，4 项列为上线阻断待架构决策**。编译与测试双绿：`mvn test` = BUILD SUCCESS / 17 tests 0 failures。

---

## 一、已修复（18 项）

### 安全
| # | 原问题 | 修复位置 |
|---|--------|----------|
| S1 | 操作人/审批人由客户端传参，可伪造审批 | 新增 `security/CurrentOperator`，身份只从 `SecurityContextHolder` 取；`TaskController` / `IOController` 移除 `operatorId` 请求参数 |
| S2 | `staged`/`reports` 无 TTL 无上限，内存泄漏可致 OOM | `ExcelIOService` 合并为 `Batch`（含 `createdAt`/`committed`），30min TTL + 上限 100 批淘汰，commit 后释放行数据 |
| S3 | 上传无大小/类型/行数限制 + `doReadSync` 全量入内存 | `assertUploadAllowed`：10MB、仅 `.xlsx`；`readRows` 限 5000 行 |
| S4 | `commit` 无 `@Transactional`，资金类"全部成功才提交"不成立 | `commit` 加 `@Transactional`，与 `taskService.create` 的 REQUIRED 合并为整批事务；资金类遇错抛出触发全回滚 |
| S5 | 无幂等，重复 commit 因 `staged` 已删触发 NPE | `Batch.committed` 标志 + `synchronized` 防并发；重复提交直接返回原报告 |
| S6 | 异常 `e.getMessage()` 回显客户端 | 改固定文案 + 服务端 `log.error` |
| S7 | Excel 公式注入（`=`/`+`/`@` 开头） | `escapeFormula()` 前置单引号，导入文本字段与导出字符串单元格均应用；负数金额不误伤 |
| S8 | `log-impl: StdOutImpl` 全量 SQL 及参数泄露到 stdout | 默认 `NoLoggingImpl`，按需用 `EMS_SQL_LOG` 临时开启 |
| S9 | 递归 CTE 无深度上限，脏环数据触发 1000 层报错 | `TaskMapper.xml` 加 `lvl < 100` 深度门限 |

### 性能
| # | 原问题 | 修复位置 |
|---|--------|----------|
| P1 | `hasErrorAt` 每行遍历全部错误列表 O(N×M) | `commit` 预计算 `Set<Integer> errorRows` |
| P2 | `pageSize` 无上限、分页插件无 `maxLimit` | `TaskQueryDTO.MAX_PAGE_SIZE=500`；`TaskService.page` / `ProjectService.list` 规范化并 clamp；`PaginationInnerInterceptor` 设 `maxLimit=500`、`overflow=false` |
| P3 | `groupByStatus` 6 次 stream 过滤 O(6N) | 一次遍历 `groupingBy` |
| P4 | `orderByDesc(updated_at)` 无索引致 filesort | 迁移脚本补 `idx_task_updated(updated_at, deleted)`、`idx_task_project_parent(project_id,parent_id,deleted)` |
| P5 | 模板每次请求重新生成 | `templateCache` 缓存 byte[] |

### 功能 bug（顺带修）
| # | 原问题 | 修复位置 |
|---|--------|----------|
| B1 | `headRowNumber(1)` 已剥表头却仍 `i=1` 起跳 → 丢第一条数据、少算 1 行 | `preview`/`commit` 改 `i=0` 起，Excel 行号 `=i+2` |
| B2 | `generateTaskNo` 纯毫秒时间戳，批量导入同毫秒撞唯一索引 | 追加 UUID 随机后缀 |
| B3 | 导入未反查 `projectNo`→`projectId`，`project_id NOT NULL` 必失败 | `resolveRef`/`requireRef`：projectNo、parentTaskNo、assigneeName 三类反查，带批次内缓存；预览阶段即报行号 |
| B4 | `update` 未校验 priority 且 null 覆盖原值 | 补枚举校验 + null 表示不修改 |

---

## 二、上线阻断项（4 项，需架构/产品决策，未擅自改）

| # | 问题 | 建议方案 |
|---|------|----------|
| 🔴C1 | `EmsApplication` 排除 `SecurityAutoConfiguration`，JWT 未接入 → `/api/v1/**` 完全无认证 | 移除 exclude，接入 `SecurityFilterChain` + JWT 过滤器；`CurrentOperator.resolve()` 已预留 userId 解析扩展点 |
| 🔴C2 | `approverId` 仍在 `TransitionDTO` 由客户端传，审批可自填 | 审批人须由服务端按角色/审批流解析，客户端不得指定；或引入审批记录表校验 |
| 🔴C3 | `@DataScope` 研发文档要求、代码未实现 → 无数据权限 | `@DataScope` 注解 + MyBatis-Plus 拦截器统一拼 `project_id IN (...)` / `created_by = ?`，禁止 Service 手写 |
| 🔴C4 | 看板全量分组受 500 行上限约束，超量项目数据不全 | 前端按项目/状态分页，或后端提供按状态分批接口；属产品取数上限决策 |

---

## 三、仍需后续处理（非本轮范围，已登记）

- 批次暂存仍是**单实例内存**，多实例须换 Redis TTL/DB 表并加分布式锁；`synchronized` 仅保护单实例内并发。
- `commit` 仍为**逐行 insert**（每行独立 `create` 调用 + 父任务 `selectById`）；5000 行场景应改批量 insert + 导入前一次性校验，需压测后定。
- `like '%keyword%'` 前置通配索引失效，量大后改后置匹配或全文索引。
- 导出仍全量 `byte[]` 在内存，>1万行应走异步流式导出（研发文档 2.6 已规划）。
- 递归 CTE、乐观锁、索引效果**未在真实 MySQL 验证**（本机无 DB 实例）；需按研发文档 TC-01~TC-12 联调。

---

## 四、自检清单执行结果

- [x] 编译无误；必要 import 齐全；命名无拼写错误
- [x] 无硬编码密钥（DB 密码走 `EMS_DB_PWD` 环境变量）
- [x] 边界条件：null/空文件/超大文件/超行数/重复提交/脏环数据 均处理
- [x] 自定义 SQL 全部 `#{}` 参数绑定；已打开 `TaskMapper.xml` 核对 WHERE，逻辑删除 `deleted=0` 下推到 SQL
- [x] 用户输入展示/导出已做公式注入转义
- [ ] 认证与数据权限：属阻断项 C1/C3，未实现，不冒充已完成
