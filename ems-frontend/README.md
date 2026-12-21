# ems-frontend · 信息化项目管理系统前端工程

## 一、定位与边界（先看这个）

| 项 | 现状 |
|---|---|
| 技术栈 | Vite 5 + 原生 ES Module（未引入 Vue/React 组件框架） |
| 已有能力 | 工程入口页、`src/api/` 后端接口封装层、开发代理、构建产物、交互原型静态托管 |
| 交互原型 | `../系统原型_可交互演示.html`（14 页、11 模块），构建前自动同步到 `public/`，**仍使用内存演示数据** |
| 尚未完成 | 原型页面组件化、真实 API 数据接入、登录鉴权、路由、权限菜单、生产部署 |
| 关系 | 与 `../ems-backend/` 是两条平行线；后端已提供 `/api/v1/**`，但前端尚未消费，未做联调 |

> 结论：工程层面**前后端都有**（后端 SpringBoot3 工程 + 前端 Vite 工程），但**尚未前后端联通**。

## 二、启动与构建

```bash
cd ems-frontend
npm install --registry=https://registry.npmmirror.com
npm run dev       # http://localhost:5173 ，/api 代理到 localhost:8080
npm run build     # 产物 dist/，含原型副本
npm run preview   # http://localhost:4173 预览构建产物
```

`predev` / `prebuild` 会自动执行 `scripts/sync-prototype.mjs`，把根目录原型同步进 `public/`，无需手工复制。

## 三、目录

```
ems-frontend/
├── index.html                 入口页（原型入口 + 后端连通性检测）
├── vite.config.js             dev server、/api 代理、构建配置
├── scripts/sync-prototype.mjs 原型同步脚本
├── src/
│   ├── main.js                入口页逻辑
│   ├── styles.css             样式
│   └── api/
│       ├── client.js          统一请求封装（对齐后端 R<T>，含 ApiError）
│       ├── project.js         项目接口 + 模板下载
│       ├── task.js            任务接口（含看板、状态流转、改父、进度）
│       └── io.js              Excel 导入导出接口
├── .env.development / .env.production
└── public/                    构建时自动生成的原型副本（不入库）
```

## 四、后端接口对齐（`/api/v1`）

| 前端方法 | 后端路由 | 来源 |
|---|---|---|
| `listProjects` / `getProject` / `createProject` / `getProjectProgress` | `/projects`、`/projects/{id}`、`/projects/{id}/progress` | ProjectController |
| `listTasks` / `getBoard` / `getTask` / `createTask` / `updateTask` | `/tasks`、`/tasks/board`、`/tasks/{id}` | TaskController |
| `transitionTask` / `moveTask` / `setTaskProgress` / `getTaskProgress` | `/tasks/{id}/transition`、`/move`、`/progress` | TaskController |
| `getTemplate` / `previewImport` / `commitImport` / `getImportResult` / `exportData` | `/io/**` | IOController |

`client.js` 统一解包后端 `R<T>` 的 `data`；非 0/200 的 `code` 抛 `ApiError`。后端 C1（Security/JWT）闭合后，需在 `client.js` 的 `headers` 中补 `Authorization: Bearer <token>`。

## 五、联调前置条件

1. 后端 `ems-backend` 以 JDK17 启动，且本机有 MySQL/Redis 实例并执行两份 DDL + `V1__add_version.sql`
2. 闭合 `CODE_REVIEW.md` 的 C1（JWT 鉴权）、C2（审批人服务端解析）、C3（`@DataScope`）
3. 生产部署时由 Nginx/网关把 `/api` 反代到后端，前端只托管 `dist/`

## 六、下一步建议

- 把 14 页原型逐步拆成组件化页面，数据层由内存数组切到 `src/api/`
- 引入路由与登录态，菜单按 RBAC 渲染
- 补齐 P0 其余模块（客户/销售/采购 CRUD、驾驶舱 L1/L2）后再做全链路联调
