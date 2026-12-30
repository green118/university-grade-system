# 验证记录与未执行项说明

记录日期：2026-12-31（Asia/Shanghai）

## 1. 交付环境与限制

本次交付在 Windows 沙箱中完成。环境探测与后续安装结果：

- 项目开始时的会话环境中没有可用的 JDK、Maven、Node.js、Docker 或 Git。后续已下载并安装 Microsoft Build of OpenJDK 21.0.13.1、Maven 3.9.9、Node.js v24.22.3 / npm 11.19.1 与 Docker Desktop 4.103.0（Engine 29.10.2、Compose v5.8.1），安装了对应的系统环境变量，并核验了安装包校验和及 Docker 安装包签名。
- 当前编码会话的命令行进程仍有出站网络限制：`mvn test` 在解析父 POM `org.springframework.boot:spring-boot-starter-parent:4.2.1` 时失败，未能下载依赖。该失败是网络受限，不是 JDK 或 Maven 未安装。
- Docker Desktop 所需的功能已通过 DISM 启用（`Microsoft-Windows-Subsystem-Linux`、`VirtualMachinePlatform`），但系统仍处于待重启状态，Docker 守护进程尚不可用。
- `git` 2.56.1 与 GitHub CLI 2.108.0 已安装；通过 GitHub 设备授权登录账号 `green118`，并创建公开仓库 `university-grade-system`。网页上传/推送不能替代编译、测试和容器运行验证。
- 本地 Python 运行时包含 python-docx、Pillow、pypdf 等库，用于静态检查、种子校验、文档生成与压缩包校验。

因此，本次能执行的是**不依赖外部依赖下载的静态检查、种子数据一致性检查、文档生成与压缩包校验**；Java 编译与单测、Vite 构建、Docker 镜像构建与容器端到端测试仍不能执行。以下如实列明。

## 2. 已执行的验证

### 2.1 静态与契约检查 `tools/verify_static.py`

执行命令（PowerShell）：

```powershell
$env:NODE_BIN = "<path-to-node.exe>"
python tools/verify_static.py
```

本次结果（退出码 0）：

| 检查项 | 结果 |
| --- | --- |
| Java 源文件（47 个）字面量/注释剥离后的括号配平、package 与目录一致、顶层 public 类名与文件名一致、无 Lombok 依赖 | 通过 |
| 前端 7 个 JS 模块与 28 个 Vue SFC：`<script setup>` 提取后经 `node --check` 语法解析；模板标签配平；CSS 花括号配平 | 通过 |
| API 契约：静态识别前端 69 处 HTTP 调用、后端 59 条路由（方法 + 路径，忽略路径变量名），全部匹配 | 通过 |
| SQL：12 张表齐全，建表与 Flyway V1 一致，种子与 Flyway V2 一致；12 张表行数与汇总一致；单引号配平；成绩字段基本一致性 | 通过 |
| JSON：`frontend/package.json`、`docs/seed-summary.json` 可解析 | 通过 |
| 部署文件：Compose 三服务、Dockerfile、Nginx、`.env.example`、CI、Boot 4.2.1 POM 关键依赖、Vue 3 版本 | 通过 |

说明：该脚本使用正则与词法级检查，不能替代 `javac` 的类型检查、Spring 上下文启动或浏览器运行；它主要用于发现括号/模板/路由/配置类错误。

### 2.2 种子数据跨表一致性 `tools/validate_seed.py`

执行命令：`python tools/validate_seed.py`。结果（退出码 0）：

- 72 个教学班、432 条成绩、4 条复查申请、87 个账号；教学班 `(term, course, class)` 唯一。
- 每个教学班 6 名在籍学生，名单与班级花名册一致，无重复成绩；权重之和均为 100。
- 对每条成绩按存储权重重新计算总评、绩点、等级并与种子值比对；缓考/缺考/违纪/草稿部分录入均符合规则。
- 待审核与已发布记录没有缺失成绩；教学班状态与明细状态计数一致（47 已发布 / 5 待审核 / 19 草稿 / 1 复查更正中）。
- 复查申请与成绩归属一致：已受理申请对应成绩为草稿，待处理/驳回对应成绩为已发布；已处理记录均有处理人与意见。
- 87 个账号的 PBKDF2 散列可通过密码复核；学期起止日期有效，且有且仅有一个当前学期。

### 2.3 其它已验证事项

- SQL 文件由同一生成器输出到 `sql/` 与 `backend/src/main/resources/db/migration/`，静态脚本逐字比对一致；生成脚本固定随机种子，可复现。
- 种子数据体积约 119 KB，核心源代码与 SQL（不含 Word 报告、示意图与交付物）约 0.95 MB；最终压缩包实测大小与 SHA-256 记录在 `deliverables/大学成绩管理系统_交付说明.md`，要求小于 2 MB。
- 设计报告已改为黑白朴素版：无彩色装饰、无插图、只有中文摘要，旧版插图目录 `docs/images/` 已删除。可用 `python-docx` 重新打开并读取 219 个段落、9 张表格、0 张内嵌图片；PDF 预览为 22 页，逐页提取文字检查未发现空白页。AI 对话记录为 UTF-8 Markdown。
- GitHub：已创建公开仓库 `https://github.com/green118/university-grade-system`，并将 `.gitignore` 约束后的项目源码、SQL、文档与交付脚本推送到 `main` 分支。GitHub Actions 的实际运行结果需以仓库 Actions 页面为准。

## 3. 尚未执行的验证（必须在具备工具链的机器上补做）

| 项目 | 状态 | 建议命令 / 说明 |
| --- | --- | --- |
| `mvn test`（12 个单元测试） | **未执行** | `cd backend && mvn test`；需要 JDK 21 与 Maven 3.9+，首次需联网下载依赖 |
| `mvn clean package` | **未执行** | 验证 Spring Boot 4.2.1 编译、插件打包与依赖解析 |
| `npm install`、`npm run build` | **未执行** | 需要 Node.js 20+ 与 npm registry；验证 Vue SFC 编译与 Vite 打包 |
| `docker compose config` / `build` / `up -d --build` | **未执行** | 需要 Docker Desktop/Engine 与网络；验证 MySQL 初始化、Flyway 迁移、Nginx 代理 |
| 浏览器端到端手工测试 | **未执行** | 按 README “推荐演示路径”验证三种角色核心流程、移动端布局与成绩单打印 |
| 登录态过期、403 越权、并发提交等异常场景 | **未执行** | 可通过接口工具或浏览器验证；后端已实现对应逻辑与行锁处理 |
| Docker 部署演示截图/录屏 | **未完成** | 无法在本环境启动 Docker；需在具备 Docker 的机器补做 |

## 4. 首次构建时建议重点确认的风险点

以下内容按 Spring Boot 4.2.1 / Spring Framework 7.1 / Spring Security 7 / Vue 3 / Vite 6 的公开 API 编写，但因未实际编译，首次在有网环境构建时仍建议优先确认：

1. Spring Boot 4.2.1 及其 starter BOM 是否可正常下载（已通过官方 Initializr 元数据确认 4.2.1 为当前稳定版、Web 起步依赖名为 `spring-boot-starter-webmvc`）。
2. `JdbcClient` 链式 API 与生成主键写法（`update(KeyHolder)`）在当前 Boot 4.2.1 管理的 Spring Framework 版本中是否完全兼容；若出现编译差异，按 IDE 提示调整 `repository/` 下的少量调用。
3. Spring Security 7 的 `HttpSecurity` DSL 与 `UsernamePasswordAuthenticationToken` 构造方法是否与现有配置一致。
4. Flyway 当前版本对 MySQL 8.4 的支持，以及 `V1__schema.sql` 中 `CHECK` 约束、`COLLATE utf8mb4_0900_ai_ci` 在目标 MySQL 版本的兼容性。
5. 前端依赖版本（Vue 3.5.13、vue-router 4.5.0、Vite 6.0.7、@vitejs/plugin-vue 5.2.1）能否从 npm 正常安装；若 npm registry 或安全策略限制旧版本，可在确认兼容后升级小版本并重新构建。
6. 首次启动后查看后端日志中的 Flyway 迁移结果；若迁移失败，先修复 SQL 再重新创建数据库卷（`docker compose down -v`）。

## 5. 端到端手工验收清单（有工具链时执行）

### 后端/接口

- [ ] `docker compose up -d mysql` 后 MySQL 健康检查通过；`docker compose logs backend` 可见 Flyway 迁移成功与应用启动。
- [ ] `GET http://localhost:8080/api/health` 返回 `UP`；未登录访问 `/api/admin/dashboard` 返回 401。
- [ ] 分别用 `admin`、`t1002`、`2024010101` 登录成功；错误密码返回 401。
- [ ] 教师访问他人教学班成绩返回 403；学生访问他人成绩/提交他人 `gradeId` 的复查申请返回 403。
- [ ] 教师保存成绩后总评、绩点、等级按规则更新；缺考/缓考/违纪表现正确。
- [ ] 正常考务有缺项时提交返回 400 并提示学生姓名与学号；补齐后可提交。
- [ ] 管理员发布后学生成绩查询可见；退回后教师端可见退回原因；审核期间修改成绩返回 409。
- [ ] 管理员受理复查后对应成绩变为草稿、教学班“更正中”；教师更正并提交、管理员再次发布后学生可见新成绩/新状态。
- [ ] 新建教学班自动生成名单；已有审核/发布成绩的教学班不能修改受限字段或删除。
- [ ] 账号停用后旧令牌访问返回 401。

### 前端/界面

- [ ] 登录页三个演示账号一键登录与错误提示。
- [ ] 管理员 10 个页面、教师 3 个页面、学生 4 个页面的加载、筛选、分页、新建/编辑/删除确认、Toast 正常。
- [ ] 375 px、768 px、1440 px 宽度下侧栏抽屉、表格横向滚动、表单换行、弹窗不溢出。
- [ ] 成绩单“打印 / 另存为 PDF”隐藏导航与操作栏，保留成绩单正文，分页不截断表格。
- [ ] 无未捕获的控制台错误与失败的网络请求（除刻意测试的异常）。

## 6. 复现文档与压缩包校验

```powershell
# 重新生成演示数据（种子不变时结果逐字节一致）
python tools/generate_seed.py
python tools/validate_seed.py
python tools/verify_static.py
# 重新生成设计报告（需 python-docx；朴素版不生成插图）
python tools/build_report.py
```

压缩包校验要求：不包含 `backend/target`、`frontend/node_modules`、`frontend/dist`、`.env`；大小小于 2 MB；解压后的源码与工作目录一致。
