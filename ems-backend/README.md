# 信息化项目管理系统 · 后端工程（P0 骨架 + 项目任务闭环）

> 依据产品经理「司南」出具的设计文档开发：`信息化项目管理系统_PRD_V1.0.md`、
> `项目管理模块详细设计_V1.1.md`、`项目管理模块_DDL_MySQL_V1.0.sql`、
> `采购与资金模块_DDL_MySQL_V1.0.sql`、`研发落地开发文档_V1.0.md`、
> `指标口径字典_V1.0.md`、`Excel导入导出能力设计_V1.0.md`。
> 本轮交付范围：**工程骨架 + 项目/任务核心闭环 + Excel IO 引擎**（居民选"首期范围"推荐项）。

---

## 一、环境与启动

| 项 | 版本 | 说明 |
|----|------|------|
| JDK | Temurin 17.0.21.1 | 装在 `D:\dev-tools\jdk-17.0.21.1+2`，**未改**全局 JAVA_HOME（仍是 JDK8） |
| Maven | 3.9.7 | `D:\apache-maven-3.9.7` |
| SpringBoot | 3.2.5 | 要求 Java 17 |
| MySQL | 8.0.16+ | CHECK 约束生效 |
| Redis | 任意稳定版 | 本期仅配置，未接入缓存逻辑 |

**编译（必须显式指定 JDK17，否则 Windows 下 mvn.bat 会用全局 JDK8 报错）**：

PowerShell：
```powershell
$env:JAVA_HOME = "D:\dev-tools\jdk-17.0.21.1+2"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
cd "E:\.workbuddy\2026-12-17-08-06-35\ems-backend"
mvn -DskipTests compile
```

Git Bash 下请用 PowerShell 方式，或在 IDE（IntelliJ IDEA）里把 Project SDK 设为该 JDK17 目录。

**建库顺序**：
1. 执行 `项目管理模块_DDL_MySQL_V1.0.sql`
2. 执行 `采购与资金模块_DDL_MySQL_V1.0.sql`
3. 执行 `src/main/resources/db/migration/V1__add_version.sql`（补乐观锁列，见下方"已知问题"）
4. 配置环境变量 `EMS_DB_URL` / `EMS_DB_USER` / `EMS_DB_PWD`（密码不入库不配置文件）
5. 启动 `EmsApplication`

---

## 二、已实现接口（/api/v1）

### 项目
| 接口 | 方法 | 说明 |
|------|------|------|
| `/projects` | GET | 项目分页列表（status/keyword 筛选） |
| `/projects/{id}` | GET | 项目详情 |
| `/projects` | POST | 新建项目（编号唯一校验） |
| `/projects/{id}/progress` | GET | **项目进度**：顶层任务完成数量口径，实时算 |

### 任务
| 接口 | 方法 | 说明 |
|------|------|------|
| `/tasks` | GET | 6 视图统一查询（project/status/priority/执行人/时间/逾期/关键词 + 分页） |
| `/tasks/board` | GET | 看板：按 6 状态分组 |
| `/tasks/{id}` | GET | 任务详情（带实时进度） |
| `/tasks` | POST | 新建任务（枚举校验、编号生成） |
| `/tasks/{id}` | PUT | 编辑（status/progress/actual_hours 不可改） |
| `/tasks/{id}/transition` | POST | **状态流转**（白名单校验、取消/重开审批、完成须进度100%、写日志+更新同事务、乐观锁） |
| `/tasks/{id}/move` | PUT | **改父任务**（递归 CTE 防环） |
| `/tasks/{id}/progress` | PUT/GET | 叶子填报进度 / 派生进度查询 |

### Excel IO（横切）
| 接口 | 方法 | 说明 |
|------|------|------|
| `/io/templates/{entityCode}` | GET | 下载动态表头模板（枚举列、派生列标注"勿填"） |
| `/io/import/preview` | POST | 上传预校验，返回错误回执行，不入库 |
| `/io/import/commit` | POST | 确认导入（batchNo、事务、台账跳过错误行/资金类整批回滚） |
| `/io/import/result/{batchNo}` | GET | 查询导入结果与错误回执 |
| `/io/export` | POST | 导出（本期返回空数据模板，待接入查询） |

---

## 三、关键口径落地位置

| 口径 | 实现位置 | 说明 |
|------|----------|------|
| A6 进度按完成数量 | `TaskProgressService` + `TaskMapper.xml` | 仅 `status=DONE 且 progress=100` 计入分子；父/项目进度不落库；取整四舍五入 |
| A7 任务类型 9 类 | `TaskTypeEnum` + `TemplateRegistry` | 字符串入库 |
| A8 防循环引用 | `TaskMapper.countAncestorHit`（递归 CTE）+ `TaskService.moveParent` | 候选父任务祖先链含自身则拒绝 |
| A9 周报三栏草稿 | 本轮未实现（属后续任务） | 详细设计已定义口径 |
| A4 含税金额拆分 | `MoneyUtils.splitTax` | 含税=不含税+税额，BigDecimal 禁用浮点 |
| 状态机 | `TaskStatusEnum`（迁移白名单 + 审批判定）+ `TaskService.transition` | 先写日志再更新主表，同一事务 |
| 乐观锁 | `Task.version` + `@Version` + `OptimisticLockerInnerInterceptor` | 防读-改-写竞态 |

---

## 四、已知问题与处理

1. **DDL 缺 version 列**：研发文档要求乐观锁，但项目管理 DDL 建表脚本未包含 `version`。
   已补 `db/migration/V1__add_version.sql`，建库后须执行；否则乐观锁不生效。
   建议产品经理同步把 `version` 列补进 DDL 主脚本（本轮未改产品文档，遵守"口径以 PRD/DDL 为准"约定，仅以迁移脚本兜底并在此说明）。
2. **任务编号生成**：`generateTaskNo()` 用时间戳保证单机唯一；生产应换序列表/Redis 原子自增，避免多实例并发重号。
3. **批次暂存内存化**：Excel 导入批次用 `ConcurrentHashMap`，重启丢失、不支持多实例；生产换 Redis TTL 或数据库表。
4. **关联反查未完全接入**：Excel 导入的"所属项目编号/父任务编号/执行人姓名"反查服务本期只做提示，`projectNo`→`projectId` 映射需接入 `ProjectService`（已留扩展点，注释标明）。
5. **导出返回空模板数据**：`/io/export` 本期接入 EasyExcel 写出但数据为空，待各实体查询接入。
6. **Security 暂排除**：启动类 `exclude = SecurityAutoConfiguration.class`，便于无库自检；联调阶段接入 JWT 过滤器后移除。
7. **驾驶舱 L1/L2/L3、资金/成本/风险、周报、成员、自助分析**：属 P1/P2 或本轮范围外，未实现。

---

## 五、验证边界（诚实说明）

- **已验证**：38 个源文件用 JDK17（Temurin 17.0.21.1）编译通过，`BUILD SUCCESS`（Maven `compile`，2026-12-19）。
- **已验证（单元测试）**：状态机白名单/审批判定、进度取整口径、金额 BigDecimal 精度、防环判定逻辑——见 `src/test`，可用 `mvn test` 复跑（同样需指定 JDK17 + 临时 settings）。
- **未验证**：因本机无 MySQL/Redis 运行实例、且示例数据为虚构，**未做接口运行时联调、未做数据库读写验证**（递归 CTE、乐观锁需在真实 MySQL 上验）。
- 建议下一步：接入本地 MySQL 执行两份 DDL + 迁移脚本，导入少量样例数据，按研发文档第十节 TC-01~TC-12 做接口联调。

**编译命令已固化在工程根目录**（PowerShell）：
```powershell
$env:JAVA_HOME = "D:\dev-tools\jdk-17.0.21.1+2"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
cd "E:\.workbuddy\2026-12-17-08-06-35\ems-backend"
mvn -B -gs ".mvn-settings.xml" -s ".mvn-settings.xml" -DskipTests compile
mvn -B -gs ".mvn-settings.xml" -s ".mvn-settings.xml" test
```
> `.mvn-settings.xml` 是临时镜像配置（https 阿里云），仅用于绕过全局 settings 里不可达的内网私服 `192.168.0.9`，**未改动**你的全局 Maven 配置。
