# 知行教务 · 大学成绩管理系统

面向高校教学场景的全栈成绩管理平台，采用 **Spring Boot 4.2.1 + Vue 3.5** 构建。系统围绕“教务管理员—任课教师—学生”三类角色，覆盖教学基础数据、教学班编排、成绩录入与审核发布、成绩复查、成绩单和学业质量分析等核心业务，并提供完整的 MySQL 建表脚本、确定性演示数据和 Docker Compose 部署方案。

> 课程作业选题：**1. 大学成绩管理系统**。所有学生、教师、课程与成绩均为教学模拟数据，不对应任何真实个人或真实成绩。

## 一、功能概览

| 角色 | 核心能力 |
| --- | --- |
| 教务管理员（`ADMIN`） | 教务工作台；学期、学院、专业、班级、学生、教师、课程档案管理；教学班编排；成绩审核（发布 / 退回并填写原因）；成绩复查受理或驳回；账号启用/停用与密码重置；按学期查看成绩分布、专业表现和课程质量明细 |
| 任课教师（`TEACHER`） | 教学工作台；按学期查看本人教学班；逐条录入/保存平时、期中、期末成绩和考务状态；系统自动计算总评、绩点与等级；提交审核；查看审核退回与复查退回通知；更正后重新提交；查看成绩流转记录 |
| 学生（`STUDENT`） | 学业概览（加权绩点、学分、平均分）；按学期查询已发布成绩与成绩构成；对已发布成绩提交复查申请并跟踪处理结果；查看/打印按学期汇总的成绩单 |

### 核心业务闭环

```mermaid
flowchart LR
    A["教务：新建学期 / 教学班<br/>自动初始化班级在册学生成绩草稿"] --> B["教师：录入并保存成绩草稿"]
    B --> C{"提交前校验<br/>正常考务三项成绩是否齐全"}
    C -->|通过| D["教师提交 → 待审核"]
    D --> E{"教务审核"}
    E -->|退回并填写原因| B
    E -->|通过| F["成绩发布 → 学生可查询"]
    F --> G["学生：对已发布成绩申请复查"]
    G --> H{"教务受理复查"}
    H -->|驳回| F
    H -->|受理| I["对应成绩退回草稿<br/>其余成绩保持已发布"]
    I --> B
```

### 教学班状态说明

| 状态 | 含义 | 教师能否编辑 | 教务可执行操作 |
| --- | --- | --- | --- |
| `DRAFT` 待录入 | 全部为草稿；可能尚未录入或已保存部分成绩 | 可以 | 编辑、删除（仅草稿）、发布（无待审时不可） |
| `SUBMITTED` 待审核 | 存在已提交待审核成绩；审核期间锁定编辑 | 不可以 | 审核通过并发布 / 退回修改 |
| `PUBLISHED` 已发布 | 全部成绩已发布 | 不可以 | 如需更正须经学生复查并由教务受理 |
| `REOPENED` 更正中 | 曾在复查中受理退回：部分已发布、部分为草稿 | 仅可编辑退回的草稿成绩 | 不直接发布，需教师重新提交 |
| `EMPTY` 无名单 | 授课班级暂无在籍学生 | 不可以 | 编辑或删除教学班 |

## 二、技术架构

| 层次 | 技术选型 | 说明 |
| --- | --- | --- |
| 后端框架 | Spring Boot **4.2.1**、Java 21 | Spring MVC 单体 REST API；使用 Boot 4 模块化的 `spring-boot-starter-webmvc` |
| 安全 | Spring Security 7、HMAC-SHA256 签名访问令牌、PBKDF2-HMAC-SHA256 密码散列 | 无状态认证；接口按 `/api/admin/**`、`/api/teacher/**`、`/api/student/**` 分角色鉴权；业务层校验教师只能操作本人教学班、学生只能访问本人成绩 |
| 数据访问 | Spring JDBC `JdbcClient`、HikariCP、MySQL 8.4 | SQL 显式可控；唯一键、外键、检查约束保障数据一致性；关键流程使用行锁与事务保证并发正确 |
| 数据库迁移 | Flyway（Boot 4 模块化 starter `spring-boot-starter-flyway` + `flyway-mysql`） | 应用启动自动执行 `V1__schema.sql`、`V2__seed_data.sql` |
| 前端 | Vue **3.5.13**、Vue Router 4.5.0、Vite 6.0.7 | 自研设计系统与 SVG 图标，无重型 UI 框架；响应式布局、移动端抽屉导航、弹窗、Toast 与打印样式 |
| 部署 | Docker 多阶段构建、Docker Compose、Nginx 1.27 | Nginx 托管前端静态资源并同源反向代理 `/api`；MySQL 使用持久化卷与健康检查 |

```mermaid
flowchart TB
    U["浏览器 / 移动端"] -->|"HTTP :8080"| N["Nginx 前端容器<br/>Vue 3 SPA 静态资源"]
    N -->|"/api 反向代理"| B["Spring Boot 4 后端容器<br/>REST API + 安全过滤器链"]
    B -->|"JdbcClient / Flyway"| D[("MySQL 8.4 容器<br/>持久化卷")]
```

### 工程目录

```text
university-grade-system/
├── backend/                              # Spring Boot 4 后端 Maven 工程
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/campus/grade/
│       │   ├── controller/               # 认证、管理员、教学班、教师、学生、公共接口
│       │   ├── service/                  # 业务规则、成绩计算、统计、复查流程
│       │   ├── repository/               # JdbcClient 数据访问
│       │   ├── security/                 # 安全配置、令牌、密码散列
│       │   ├── dto/                      # 入参与视图记录（含 Bean Validation）
│       │   ├── domain/                   # 角色、状态与类别枚举
│       │   └── exception/                # 统一异常与错误响应
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/migration/V1__schema.sql, V2__seed_data.sql
│       └── test/java/…                   # 成绩计算与安全组件单元测试
├── frontend/                             # Vue 3 + Vite 前端工程
│   ├── package.json
│   ├── Dockerfile
│   ├── nginx.conf
│   └── src/
│       ├── api/http.js                   # fetch 封装、令牌携带、401 处理
│       ├── components/                   # 布局、弹窗、确认框、状态徽章、分布图等
│       ├── views/login, admin, teacher, student
│       ├── router/index.js               # 路由与角色守卫
│       ├── stores/                       # 登录态与全局提示
│       ├── styles/main.css               # 设计系统与响应式/打印样式
│       └── utils/format.js
├── sql/                                  # 供查阅、手动导入的数据库脚本
│   ├── 00_init_database.sql              # 创建数据库与应用账号（本地手动初始化）
│   ├── 01_schema.sql                     # 与 Flyway V1 完全一致的建表脚本
│   └── 02_seed_data.sql                  # 与 Flyway V2 完全一致的测试数据脚本
├── tools/
│   ├── generate_seed.py                  # 确定性测试数据生成器
│   ├── validate_seed.py                  # 跨表一致性校验
│   └── verify_static.py                  # 静态语法、API 契约与部署文件检查
├── docs/
│   ├── 大学成绩管理系统设计报告.docx     # 课程设计报告
│   ├── AI对话记录.md                     # AI 使用说明与对话整理
│   ├── VERIFICATION.md                   # 验证记录与未执行项
│   └── seed-summary.json                 # 演示数据统计汇总
├── docker-compose.yml
├── .env.example
├── .github/workflows/ci.yml
└── README.md
```

## 三、核心业务规则

1. **成绩权重**：教学班设置平时、期中、期末三项整数权重，之和必须为 100%；已进入审核或已发布的成绩不可修改权重、任课教师、学期、课程或班级。
2. **总评计算**：`总评 = 平时 × 平时权重% + 期中 × 期中权重% + 期末 × 期末权重%`，四舍五入保留 1 位小数。单项成绩在 0–100 分之间。
3. **绩点（5.0 制）**：总评 ≥ 60 时 `绩点 = 总评 ÷ 10 − 5`（四舍五入保留 1 位小数）；总评 < 60 时绩点为 0。等级：A（90–100）、B（80–89.9）、C（70–79.9）、D（60–69.9）、F（<60）。
4. **考务状态**：
   - `NORMAL` 正常：三项成绩齐全才可提交审核；草稿阶段允许部分录入。
   - `ABSENT` 缺考 / `CHEAT` 违纪：无需录入分数，总评与绩点记 0，等级 F。
   - `DEFERRED` 缓考：成绩、总评、绩点、等级为空，可随教学班提交；不计入均分、及格率与绩点，待补考成绩发布后更新。
5. **加权绩点**：`Σ(课程绩点 × 课程学分) ÷ Σ(计分课程学分)`；缓考（无绩点）不参与绩点分母；不及格课程绩点为 0 但学分仍计入分母。
6. **成绩流转**：草稿 →（教师提交）→ 待审核 →（教务发布）→ 已发布；教务退回则回到草稿。教师提交后成绩锁定；审核期间的并发写入由教学班行锁串行化。
7. **复查流程**：学生只能对本人「已发布」成绩发起复查；同一成绩存在待处理或已受理申请时不可重复提交；教务受理后该成绩退回草稿、教学班进入更正中，教师更正并重新提交、教务发布后生效；驳回则维持原成绩并记录意见。
8. **权限边界**：管理员不能停用或变更当前登录管理员自身的角色；教师只能访问本人教学班；学生只能访问本人成绩与复查；每个教师/学生档案最多绑定一个账号。
9. **删除保护**：已有下级数据的学院/专业/班级、已有教学班的课程/学期/教师、已有成绩或关联账号的学生均禁止删除；已进入审核或发布的教学班禁止删除。

## 四、演示数据与账号

测试数据由 `tools/generate_seed.py` 使用固定随机种子 `20261231` 生成，覆盖：

| 数据项 | 数量 | 说明 |
| --- | ---: | --- |
| 学院 / 专业 / 行政班 | 4 / 6 / 12 | 覆盖计算机、经管、外语等专业与两个年级 |
| 学生 / 教师 | 72 / 13 | 每班 6 名学生，教师覆盖四个学院 |
| 课程 / 学期 | 27 / 3 | 2025-2026 两学期 + 当前学期 2026-2027 第一学期 |
| 教学班 / 成绩记录 | 72 / 432 | 47 个已发布、5 个待审核、19 个草稿、1 个复查更正中 |
| 成绩状态 | 287 已发布、30 待审核、115 草稿 | 含正常、缺考、缓考、部分录入等场景 |
| 复查申请 | 4 | 2 条待处理、1 条已受理（成绩已退回）、1 条已驳回 |
| 账号 | 87 | 2 位管理员、13 位教师、72 名学生；全部启用 |
| 流转日志 | 177 | 覆盖新建、提交、发布、退回、复查受理/驳回 |

### 登录账号

| 角色 | 用户名 | 密码 | 说明 |
| --- | --- | --- | --- |
| 教务管理员 | `admin` | `Admin@123` | 教务处管理员；另有 `dean` / `Admin@123` |
| 任课教师 | `t1002` | `Teacher@123` | 林晓梅老师；当前学期有 5 个教学班（2 个待审核、2 个待录入、1 个退回待修改），并有 1 条待处理复查涉及本人课程 |
| 学生 | `2024010101` | `Student@123` | 刘子涵，计算机科学与技术专业计科2401班；已有 4 门已发布成绩与 1 条已驳回复查记录 |

其他教师账号为 `t1001` 至 `t1013`，密码均为 `Teacher@123`；其他学生账号为各自学号（如 `2023010101` … `2024010606`），密码均为 `Student@123`。登录页提供上述三个演示账号的一键进入按钮。

### 推荐演示路径

1. **管理员 `admin`**：工作台查看待办 → “教学班与成绩审核”筛选“待审核” → 打开一个教学班，核验成绩明细与流转记录 → 发布成绩，或填写原因退回 → “成绩复查”处理一条待处理申请（受理后可在教学班列表看到“更正中”）→ “学业质量分析”切换学期查看分布与课程明细 → 在“基础数据”中新增/编辑课程或学生。
2. **教师 `t1002`**：工作台查看当前教学班与待处理复查提醒 → 进入一个“待录入”教学班 → 查看分布与部分已录入成绩，补全缺失成绩并保存（可切换缺考/缓考观察自动计算）→ 提交审核 → 再查看一个“审核退回”的教学班，阅读退回原因，修改后重新提交。
3. **学生 `2024010101`**：学业概览查看绩点与最近成绩 → 成绩查询筛选学期，打开一门已发布课程查看成绩构成 → 提交复查申请 → 在复查申请页查看进度（可再登录管理员账号处理）→ 成绩单页打印或另存为 PDF。

> 重置演示数据：`docker compose down -v` 后重新 `docker compose up -d --build`。该命令会删除数据库卷，请勿对包含真实数据的卷执行。

## 五、快速开始

### 方式 A：Docker Compose 一键演示（推荐）

前置条件：已安装 Docker Desktop（含 Docker Compose v2），建议分配 4 GB 以上内存；首次执行需要网络拉取基础镜像与 Maven/npm 依赖。

```bash
cd university-grade-system
cp .env.example .env          # Windows PowerShell: Copy-Item .env.example .env
# 编辑 .env，至少替换 APP_TOKEN_SECRET
docker compose up -d --build
docker compose ps
```

启动完成后访问 **http://localhost:8080**。容器职责：

- `campus-grade-mysql`：MySQL 8.4，首次启动创建 `grade_management` 数据库与 `grade_app` 账号，数据存放在命名卷 `campus-grade-mysql-data`；映射本机 `127.0.0.1:3306`（可通过 `MYSQL_PORT` 修改）。
- `campus-grade-backend`：Maven 多阶段构建 Spring Boot Jar，连接 `mysql:3306`，启动时由 Flyway 自动建表并写入测试数据；仅在 Compose 内部网络暴露 8080。
- `campus-grade-frontend`：Node 构建 Vue 产物后由 Nginx 提供静态资源，并将 `/api` 反向代理到后端。

常用命令：

```bash
docker compose logs -f backend       # 查看后端启动与 Flyway 日志
docker compose logs -f frontend      # 查看 Nginx 访问日志
docker compose restart backend       # 重启后端（不会清空数据）
docker compose down                  # 停止并移除容器，保留数据库卷
docker compose down -v               # 停止并清空数据库卷（重置演示数据）
```

若 8080 被占用，在 `.env` 中设置 `APP_PORT=18080`，访问 `http://localhost:18080`。若本机 3306 被占用，可设置 `MYSQL_PORT=3307`（此变更只影响宿主机连接数据库的端口，容器内后端仍连接 `mysql:3306`）。

### 方式 B：本地开发（需要 JDK 21、Maven 3.9+、Node.js 20+）

1. 启动 MySQL（可复用 Compose 的 mysql 服务，已映射 `127.0.0.1:3306`）：

   ```bash
   docker compose up -d mysql
   ```

2. 启动后端（默认连接 `jdbc:mysql://localhost:3306/grade_management`，用户 `grade_app` / `grade_app_pwd`，可用环境变量 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` 覆盖）：

   ```bash
   cd backend
   mvn spring-boot:run
   # 或：mvn clean package && java -jar target/grade-management-1.0.0.jar
   ```

3. 启动前端开发服务器（Vite 将 `/api` 代理到 `http://localhost:8080`）：

   ```bash
   cd frontend
   npm install
   npm run dev
   ```

   浏览器访问 **http://localhost:5173**。如需调整后端代理目标，可设置 `VITE_PROXY_TARGET`。

4. 构建与测试：

   ```bash
   cd backend && mvn test
   cd frontend && npm run build
   ```

### 方式 C：仅用 SQL 脚本手动初始化（用于查阅或课程验收）

`sql/01_schema.sql`、`sql/02_seed_data.sql` 与后端 Flyway 脚本内容逐字节一致，也可直接导入 MySQL 8.0+（字符集 `utf8mb4`）：

```bash
mysql -uroot -p < sql/00_init_database.sql
mysql -uroot -p grade_management < sql/01_schema.sql
mysql -uroot -p grade_management < sql/02_seed_data.sql
```

手动导入后启动后端时请关闭 Flyway，避免对已存在表的非空 schema 重复迁移：

```bash
# Linux / macOS
SPRING_FLYWAY_ENABLED=false mvn spring-boot:run
# PowerShell
$env:SPRING_FLYWAY_ENABLED="false"; mvn spring-boot:run
```

> 推荐直接使用 Flyway 自动迁移，无需手动执行 SQL。`00_init_database.sql` 仅用于在本地 MySQL 创建数据库与最小权限应用账号，不参与 Flyway。

### 环境变量

| 变量 | 默认值（本地） | 说明 |
| --- | --- | --- |
| `APP_PORT` | `8080` | Compose 前端映射到宿主机的端口 |
| `MYSQL_PORT` | `3306` | Compose MySQL 映射到 `127.0.0.1` 的端口 |
| `MYSQL_ROOT_PASSWORD` | `root_demo_2026` | MySQL root 密码；仅用于容器初始化和健康检查 |
| `DB_PASSWORD` | `grade_app_pwd` | 应用数据库账号密码 |
| `DB_URL` | `jdbc:mysql://localhost:3306/grade_management?...` | 后端 JDBC 地址（Compose 中由环境变量覆盖为 `mysql:3306`） |
| `APP_TOKEN_SECRET` | 本地开发占位值 | 令牌签名密钥，**至少 32 字节**；生产或公网演示必须替换为随机长字符串 |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:5173`（本地）/ `http://localhost:8080`（Compose） | 允许的跨域来源，逗号分隔；同源 Nginx 部署无需额外配置 |
| `APP_TOKEN_TTL_MINUTES` | `480` | 访问令牌有效期（分钟） |
| `SPRING_FLYWAY_ENABLED` | `true` | 是否启用自动迁移；仅在手动导入 SQL 时设为 `false` |

## 六、接口与安全说明

- 登录：`POST /api/auth/login`，返回 HMAC 签名访问令牌与用户信息；前端通过 `Authorization: Bearer <token>` 调用后续接口。
- 角色接口前缀：管理员 `/api/admin/**`，教师 `/api/teacher/**`，学生 `/api/student/**`；公共学期选项 `/api/common/terms` 需登录；健康检查 `GET /api/health` 公开。
- 密码使用 PBKDF2-HMAC-SHA256（210,000 次迭代、每账号随机 16 字节盐）散列后存储；令牌不落库，每次请求重新读取账号并校验启用状态与角色。
- 所有请求参数通过 Jakarta Bean Validation 校验，业务异常统一返回 `{ "status": 400/403/404/409, "message": "中文错误说明", "timestamp": "…" }`；不向前端暴露堆栈。
- 生产部署前请修改 `.env` 中所有默认口令与 `APP_TOKEN_SECRET`，并将 MySQL、后端端口仅保留在受信网络；当前配置面向课程演示。
- 令牌过期或账号停用后，已签发令牌在有效期内的校验会失败（账号停用会立即失效）；修改密码不会主动吊销已签发令牌，生产场景可进一步引入令牌版本号或黑名单。

## 七、验证与测试

仓库包含：

- `backend/src/test/java/.../GradeCalculatorTest.java`：权重计算、四舍五入、及格边界、缺考/缓考/违纪、部分录入、异常输入等单元测试。
- `backend/src/test/java/.../SecurityComponentsTest.java`：PBKDF2 密码散列、签名令牌签发/解析/篡改检测、弱密钥拒绝。
- `tools/validate_seed.py`：不依赖数据库的种子数据跨表一致性检查（教学班唯一性、名单、权重、成绩公式、状态与复查关联、账号密码散列等）。
- `tools/verify_static.py`：Java 括号与包路径检查、Vue 脚本语法/模板标签/CSS 检查、前后端 API 路由契约检查、SQL 行数与字段检查、部署文件检查。
- `.github/workflows/ci.yml`：推送或 PR 时执行 Maven 单元测试与前端生产构建（需要 GitHub Actions 环境联网下载依赖）。

**当前交付环境的验证边界（如实说明）**：开始时环境中没有可用的 JDK、Maven、Node.js、Docker 或 Git。当前已安装并配置 Microsoft Build of OpenJDK 21.0.13.1、Maven 3.9.9、Node.js v24.22.3 / npm 11.19.1、Docker Desktop 4.103.0（Engine 29.10.2、Compose v5.8.1）以及 Git 2.56.1；GitHub CLI 2.108.0 用于仓库发布。编码会话的命令行进程访问 Maven 仓库时被拒绝，且 WSL 2 相关功能需重启 Windows 后才能启动 Docker 守护进程。本次已完成并执行的是静态检查、种子数据一致性检查、报告生成、压缩包校验与 GitHub 推送；**`mvn test`、`mvn package`、`npm install && npm run build`、Docker 镜像构建与容器端到端运行尚未实际执行**。重启并进入具备网络与工具的普通终端后，请按“第五节”执行构建验证；详细记录见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

## 八、GitHub 仓库与 Docker 演示建议

项目已创建并上传到公开仓库：[green118/university-grade-system](https://github.com/green118/university-grade-system)。克隆命令：

```bash
git clone https://github.com/green118/university-grade-system.git
```

如果是在当前工作目录继续修改后同步：

```bash
git add .
git commit -m "feat: 大学成绩管理系统（Spring Boot 4 + Vue 3）"
git push
```

仓库已配置 `.gitignore`，不会提交 `backend/target`、`frontend/node_modules`、`frontend/dist` 与本地 `.env`。**不要在提交记录、截图或演示视频中暴露 `.env` 密钥或数据库密码。** 部署演示时在具备 Docker 的机器上执行 `docker compose up -d --build`，并附上 `docker compose ps` 与登录后的关键业务流程截图或录屏，作为课程提交的补充材料。

## 九、课程提交材料对应关系

| 要求 | 本项目位置 |
| --- | --- |
| 项目源代码（不含 `target`、`node_modules`） | 本目录 `backend/`、`frontend/` 等；交付压缩包已排除构建产物与依赖目录 |
| 数据库建表语句与测试数据 SQL | `sql/01_schema.sql`、`sql/02_seed_data.sql`（与 Flyway 迁移一致）；`sql/00_init_database.sql` 辅助建库 |
| 设计报告（Word） | [docs/大学成绩管理系统设计报告.docx](docs/大学成绩管理系统设计报告.docx) |
| AI 使用说明与对话记录（Markdown） | [docs/AI对话记录.md](docs/AI对话记录.md) |
| Docker 演示配置 | `docker-compose.yml`、`backend/Dockerfile`、`frontend/Dockerfile`、`frontend/nginx.conf`、`.env.example` |
| 自动化与验证脚本 | `.github/workflows/ci.yml`、`tools/validate_seed.py`、`tools/verify_static.py`、[docs/VERIFICATION.md](docs/VERIFICATION.md) |

---

**设计取向**：把成绩业务中最容易出错的部分——权重计算、提交锁定、审核退回、复查回退、权限越界与数据口径——做成明确、可解释、可追溯的规则；界面以“墨绿 + 暖纸 + 陶土橙”的学术工作台风格呈现，优先保证教务批量核验的效率、教师录入的准确性与学生查询的清晰度。
