# 拾光 · 校园失物招领平台 (Spring Boot 3 + Vue 3)

一个面向高校场景、具备高颜值 Bento 极简交互与完整业务闭环的 Web 课程设计工程。

## 目录结构

```text
Web课设/
├── prototype.html          # 高保真可点击交互原型（直接浏览器打开即可演示）
├── docs/API_SPEC.md        # 三人前后端接口契约文档
├── sql/
│   ├── schema.sql          # MySQL 8 建表脚本（7张核心表）
│   └── seed.sql            # 演示初始化数据（默认密码 123456）
├── backend/                # Spring Boot 3.3 + Java 17 + MyBatis-Plus + Security JWT + Knife4j
└── frontend/               # Vue 3 + Vite + Pinia + Vue Router + Axios + Tailwind CSS + ECharts
```

## 快速启动

### 1. 初始化数据库 (MySQL 8)
```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/seed.sql
```
修改 `backend/src/main/resources/application.yml` 中的 MySQL 用户名与密码。

### 2. 启动后端 (Spring Boot 3 / JDK 17)
> 注意：如果本机 Maven 默认指向 JDK 8，请先指定 `JAVA_HOME` 为 JDK 17。
```bash
cd backend
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
mvn spring-boot:run
```
- 后端服务：`http://localhost:8080`
- 在线接口文档 (Knife4j)：`http://localhost:8080/doc.html`
- 演示账号：`20230001`（学生林知夏）/ `admin001`（管理员张老师），密码均为 `123456`

### 3. 启动前端 (Vue 3 + Vite)
```bash
cd frontend
npm install
npm run dev
```
- 前端地址：`http://localhost:5173`（已配置 `/api` 自动代理到 `http://localhost:8080`）

---

## 三人分工与代码边界

| 成员 | 负责模块 | 后端包目录 | 前端目录 | 核心技术亮点 |
| :--- | :--- | :--- | :--- | :--- |
| **成员 A** | 身份安全、线索评论、实时消息、信用体系 | `module/user`, `module/comment`, `module/notify` | `views/auth`, `views/profile` | JWT + RBAC、DFA 敏感词过滤、WebSocket/SSE 实时推送 |
| **成员 B** | 失物广场、防冒领核验状态机、校园热力地图 | `module/item`, `module/claim`, `module/file` | `views/plaza`, `views/map` | `@Transactional` + 乐观锁防抢领、多维动态 SQL、SVG 地图联动 |
| **成员 C** | 智能撮合引擎、管理员审核台、ECharts 看板 | `module/match`, `module/admin`, `module/stats` | `views/match`, `views/admin` | `@EventListener` + `@Async` 异步撮合算法、聚合 SQL、EasyExcel 导出 |

## Git 协作规范
1. `main` 分支保持随时可编译运行，禁止直接向 `main` 强推。
2. 每人从 `main` 拉取个人开发分支：`feat/member-a-auth`、`feat/member-b-plaza`、`feat/member-c-match`。
3. 跨模块调用遵循接口解耦：
   - 成员 B 发布新帖后，只需发布 `ItemPublishedEvent` 事件，成员 C 的 `MatchEventListener` 自动异步响应，互不强耦合。
   - 成员 B/C 需要发站内通知时，统一调用成员 A 提供的 `NotificationService.send(...)`。
