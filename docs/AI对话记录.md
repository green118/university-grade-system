# AI 使用说明与对话记录

> 项目：大学成绩管理系统（知行教务）  
> 记录日期：2026-12-31  
> 说明：以下内容为本次开发过程的**对话整理稿**，按任务推进顺序汇总了用户需求、AI 的关键分析、设计决策、工具调用摘要与最终说明；不包含模型内部不可见的推理细节，也不是逐字聊天导出。所有代码、脚本与文档的实际状态以项目文件为准。

## 一、使用的 AI 及辅助范围

| 项目 | 内容 |
| --- | --- |
| AI 工具 | DeepSeek Harness 编码智能体（AI 编程助手） |
| 模型标识 | `deepseek-flash`（由运行环境声明） |
| 使用时间 | 2026-12-31，单次持续会话 |
| 工作方式 | 在 Windows 沙箱工作区内读取需求、检查环境、编写项目文件、运行本地 Python/Node 静态检查、生成 Word 报告与压缩包 |

### AI 参与完成的内容

1. 将课程作业要求转化为“大学成绩管理系统”的完整需求范围、角色职责、状态机与业务规则。
2. 设计 Spring Boot 4 + Vue 3 的前后端分离架构、12 张表的数据模型与 REST API 契约。
3. 编写后端 Java 源代码（认证、基础数据、教学班、成绩、复查、统计、统一异常）、`pom.xml` 与 `application.yml`。
4. 编写 MySQL 建表脚本、确定性种子数据生成器 `tools/generate_seed.py` 及跨表校验脚本 `tools/validate_seed.py`。
5. 编写 Vue 3 前端源代码（登录页、三角色共 17 个业务页面、布局与通用组件、设计系统 CSS 与打印样式）。
6. 编写 Dockerfile、Docker Compose、Nginx 配置、环境变量示例、GitHub Actions CI、README 与验证记录。
7. 编写静态检查脚本 `tools/verify_static.py`，并在本地执行种子校验与静态检查。
8. 生成并修订 Word 设计报告 `docs/大学成绩管理系统设计报告.docx`。初版包含三张架构/流程/数据关系图和英文摘要；后续按用户意见删除插图与英文摘要、改为黑白朴素版并压缩测试章节（详见第六节）。

### 未由 AI 完成或未能完成的内容（如实说明）

- **未执行** Maven 编译与单元测试、npm 安装与 Vite 构建、Docker 镜像构建与容器运行：开始时环境中没有这些工具；后续已安装 JDK 21、Maven 3.9.9、Node.js 24.22.3、Docker Desktop 4.103.0 并配置环境变量，但当前命令行访问 Maven 仓库仍被拒绝，`mvn test` 因无法解析 Spring Boot 4.2.1 父 POM 失败；WSL 2 相关功能待重启，Docker 守护进程尚不可用。
- **后续已完成** GitHub 仓库创建与推送：最初环境缺少 Git、网络与用户凭据；在用户确认上传目标后，已安装 Git 2.56.1.2 与 GitHub CLI 2.108.0，通过设备授权登录账号 `green118`，创建公有仓库并推送 `main` 分支（见第七节）。
- **未完成** Docker 运行演示截图/录屏：无法启动容器。
- 设计报告封面中的学生姓名、学号、班级、指导教师留空，需由提交者本人填写；GitHub 仓库地址见第七节。

> 重要声明：AI 生成的内容可能存在错误或未经真实编译验证之处。提交者应亲自阅读并能解释成绩计算、状态流转、并发控制、权限边界与主要代码，且在具备工具链的环境完成构建、测试与演示后再提交课程作业。

## 二、对话整理

### 第 1 轮：用户提出课程作业要求

**用户：**

> 要求：
> 一、题目（每人选择一个题目独立完成）  
> 1、大学成绩管理系统  
> 2、计算机学科在线作业系统
>
> 二、要求  
> 1、使用 Spring Boot 4 + Vue 3  
> 2、系统需适配高校教学场景，满足大学实际业务使用需求  
> 3、需准备足够覆盖核心业务流程的测试数据，包含多角色、多专业、多班级、多课程的全量业务记录，支撑系统各功能场景的演示与验证  
> 4、系统需遵循现代 Web 应用的交互设计规范，具备响应式布局与友好的用户操作体验  
> 5、源代码上传至 GitHub  
> 6、项目部署在 Docker 中演示
>
> 三、提交材料  
> 1、项目源代码：整个项目目录，确保可正常编译运行，SpringBoot 项目不包含 target 目录，vue 项目不包含 node_modules 目录；以及数据库建表语句和测试数据的 SQL 脚本，以压缩包形式（小于 2M）。  
> 2、设计报告（word 文档）  
> 3、若使用 AI，则需要说明使用了何种 AI，用于完成什么功能，并提交与 AI 的对话（markdown 格式）。

**AI（本轮回复要点）：**

- 选择题目 1“大学成绩管理系统”，命名为“知行教务”。
- 计划交付：可编译的 Spring Boot 4 + Vue 3 全栈源码、SQL、响应式界面、Docker 配置、设计报告 Word、AI 对话 Markdown、小于 2 MB 的源码压缩包。
- 先检查工作区与工具链（Java、Maven、Node、Docker、Git），再决定可执行的验证范围。

### 第 2 轮：环境探测与版本路线确定

**AI 执行的检查与发现：**

| 检查 | 结果 |
| --- | --- |
| 工作区 | 初始为空目录 |
| 工具链 | `java`、`mvn`、系统 `node`/`npm`、`docker`、`git`、`gh` 均不存在；仅内置 Python 3.12 与 Node v24.22.3（无第三方前端包） |
| 网络 | DNS 可解析，但 `repo.maven.apache.org`、`registry.npmjs.org`、`nodejs.org`、`github.com` 的 TCP 443 连接失败；提升为完全访问后仍失败 |
| 替代方案 | 无可用 WSL 发行版、无已缓存的 Maven/npm 依赖、无可启动的 Docker |

**AI 的决策：**

- 不因环境限制放弃交付：使用纯文本编写完整工程与脚本，并用 Python/Node 做最大程度的静态与数据一致性验证。
- 通过官方渠道核对技术版本：
  - `start.spring.io/metadata/client` 显示当前稳定版为 **Spring Boot 4.2.1**，最新 4.0.x 为 4.0.11；本项目选用 **4.2.1**。
  - 官方迁移资料与 Initializr 元数据确认 Boot 4 的 Web 起步依赖为 `spring-boot-starter-webmvc`，Jackson 3 默认使用 `tools.jackson` 包（本项目未手写 ObjectMapper，避免直接依赖其 API）。
  - Maven Central 元数据确认 `spring-boot-starter-parent:4.2.1`、`spring-boot-starter-webmvc:4.2.1` 存在；SCM 搜索索引进一步确认 `spring-boot-starter-jdbc/security/validation/test`、`flyway-mysql` 等 artifact 存在。
  - 核对 Boot 4.2.1 依赖 BOM 与 starter POM 后确认：Boot 4.2.1 管理的 Flyway 版本为 12.11.0，Flyway 的自动配置由 `spring-boot-starter-flyway`（含 `spring-boot-flyway`）提供，因此 `pom.xml` 采用 `spring-boot-starter-flyway` + `flyway-mysql`，而不是仅引入 `flyway-core`。
  - 通过 Spring Framework 7.1 Javadoc 核对 `JdbcClient` 的 `.query(RowMapper).list()`、`.query(Long.class).single()`、`.params(Map)`、`.update(KeyHolder)` 等调用形式，后端据此编写。
- 明确在 README、报告与验证记录中标注：编译、单测、前端构建、Docker 运行与 GitHub 上传未执行/未完成，绝不虚构通过结果。

### 第 3 轮：需求范围与关键业务规则

**AI 的分析（摘要）：**

为了避免做成普通 CRUD 项目，系统必须覆盖真实成绩管理中的“提交—审核—发布—复查—更正”闭环。最终确定：

- 三种角色：教务管理员 `ADMIN`、任课教师 `TEACHER`、学生 `STUDENT`。
- 教学班 `course_offering` 是审核与权重配置单元；单条成绩 `grade_record` 是流转与复查调整粒度。
- 成绩状态：`DRAFT` → `SUBMITTED` → `PUBLISHED`；教务退回时待审核记录回到草稿。
- 教学班状态由成绩计数推导：待审核优先；有草稿且有已发布为 `REOPENED`；无待审且全为草稿为 `DRAFT`；全部已发布为 `PUBLISHED`；无成绩为 `EMPTY`。
- 复查受理只回退被申请的那一条已发布成绩，其余保持已发布，从而避免整班重录。
- 考务状态：`NORMAL`、`ABSENT`、`DEFERRED`、`CHEAT`；缺考/违纪无需分数并记 0/F，缓考允许空成绩提交且不参与统计。
- 绩点采用 **5.0 制**：总评 ≥ 60 时 `绩点 = 总评 ÷ 10 − 5`，否则为 0；等级 A/B/C/D/F 按 90/80/70/60 分界。
- 权限边界：路由级 RBAC + 服务层归属校验；停用账号即时使旧令牌失效；管理员不能停用或降级自身。

### 第 4 轮：技术方案与架构决策

**AI 提出的方案与取舍：**

1. **后端数据访问选 Spring JDBC `JdbcClient`，不使用 JPA/Hibernate。**  
   理由：审核列表状态计数、成绩单 JOIN、复查与统计需要明确的 SQL 与行锁；JdbcClient 命名参数便于避免注入，record + RowMapper 清晰。代价是手写 SQL 较多，需要更严格的静态检查。
2. **安全选 Spring Security 7 + 自研 HMAC-SHA256 签名令牌 + PBKDF2 密码散列。**  
   理由：不依赖额外 JWT 库；令牌包含用户 ID、角色、签发与过期时间，服务端每次请求重新读取账号校验启用状态。最初将 `TokenAuthFilter` 写成 `@Component`，复查时改为由 `SecurityConfig` 直接构造，避免 Servlet 容器在安全过滤链之外重复注册 Filter 带来的顺序隐患。
3. **Flyway 自动迁移，`sql/` 与 migration 保持逐字一致。**  
   数据库初始化由 `V1__schema.sql`、`V2__seed_data.sql` 完成；另提供 `00_init_database.sql` 便于本地手动建库。手动导入 SQL 时关闭 Flyway（`SPRING_FLYWAY_ENABLED=false`）。
4. **前端选 Vue 3 + Vue Router + Vite，自研设计系统而非重型 UI 库。**  
   理由：控制依赖与包体、统一视觉风格（墨绿 + 暖纸 + 陶土橙），自研弹窗、状态徽章、成绩分布、Toast、响应式导航与打印样式；用内置 Node 可对 SFC 的脚本与模板做基础校验。
5. **部署用 Compose 三服务：MySQL、Spring Boot、Nginx + Vue 静态产物。**  
   Nginx 同源代理 `/api`，MySQL 健康检查与命名卷，后端不直接映射宿主机端口；构建与运行镜像分离，后端以非 root UID 运行。

### 第 5 轮：数据库与确定性演示数据

**AI 的设计与产出：**

- 12 张表：`college`、`major`、`class_group`、`student`、`teacher`、`course`、`academic_term`、`course_offering`、`grade_record`、`sys_user`、`grade_appeal`、`grade_audit_log`。
- 关键约束：教学班 `(term_id, course_id, class_group_id)` 唯一；成绩 `(offering_id, student_id)` 唯一；账号 `(role, ref_id)` 唯一；权重和为 100 的 CHECK；成绩分数范围与状态枚举 CHECK；外键删除策略按业务区分 RESTRICT / CASCADE / SET NULL。
- 编写 `tools/generate_seed.py`，固定随机种子 `20261231`，生成：
  - 4 个学院、6 个专业、12 个班级、72 名学生（每班 6 人，男女各半）；
  - 13 名教师、27 门课程、3 个学期、72 个教学班、432 条成绩、87 个账号、177 条流转日志、4 条复查申请；
  - 教学班状态：已发布 47、待审核 5、草稿 19、复查更正中 1；
  - 成绩状态：已发布 287、待审核 30、草稿 115；含 1 条缺考、1 条缓考、多条部分录入草稿。
- 最初生成后统计的已发布及格率约 97.9%，AI 认为分布过于集中在及格以上，于是把学生能力均值从 77.5/8.6 调整为 74.5/9.2，重新生成后及格率约 95.47%、平均分约 76.41，不及格样本更能体现统计场景。
- 编写 `tools/validate_seed.py` 做跨表校验：教学班唯一性、每班 6 人名单、权重、逐条成绩公式、状态与明细一致性、复查归属、账号 PBKDF2 散列复核、唯一当前学期；执行结果通过。
- 复查逻辑细化时发现：若“已受理”永久阻止再次申请，成绩重新发布后学生无法就新问题再次申请，且界面会一直显示“等待更正”。于是修改 `existsActiveForGrade` 只阻止 PENDING，并在 `AppealRow` 中增加 `gradeStatus`，让学生端与管理员端按当前成绩状态展示进度，实现“历史记录保留、当前状态清晰、可再次申请”。

### 第 6 轮：后端实现

**AI 实现的主要内容：**

- `GradeManagementApplication`、`application.yml`、`pom.xml`（Boot 4.2.1、Java 21、webmvc/security/jdbc/validation/test、Flyway、MySQL 驱动）。
- `domain` 与 `dto`：7 个枚举；按模块分组的 Java record 请求/视图对象，使用 Jakarta Bean Validation 注解。
- `security`：`PasswordHasher`、`TokenService`、`TokenAuthFilter`、`AuthUser`、`SecurityConfig`；CORS 白名单从环境变量读取；401/403 JSON 响应。
- `repository`：`UserRepository`、`BaseDataRepository`、`OfferingRepository`、`GradeRepository`、`AppealRepository`、`AuditRepository`、`StatisticsRepository`；均使用 JdbcClient 参数化 SQL 与显式 RowMapper。
- `service`：`AuthService`、`UserService`、`BaseDataService`、`OfferingService`、`GradeCalculator`、`GradeService`、`AppealService`、`StudentService`、`StatisticsService`。
- `controller`：`AuthController`、`AdminController`、`AdminOfferingController`、`TeacherController`、`StudentController`、`CommonController`，共 59 条路由。
- 关键实现：
  - 创建教学班时在同一事务内自动为班级在籍学生初始化成绩草稿。
  - 成绩保存、提交、发布、退回、复查处理按“教学班 → 成绩/复查”顺序加行锁，防止并发状态覆盖。
  - 提交前检查正常考务学生的三项成绩是否齐全，错误消息包含学生姓名与学号。
  - 审核退回与发布都写入 `grade_audit_log`；发布/退回后更新教学班审核时间与备注。
  - 统计口径集中在 `StatisticsService`，学生成绩单集中在 `StudentService`，避免多处计算不一致。
- 编写 12 个 JUnit Jupiter 单元测试（`GradeCalculatorTest` 9 个、`SecurityComponentsTest` 3 个）；因无 JDK/Maven，仅完成代码与静态语法检查，未实际运行。

### 第 7 轮：前端实现与交互细节

**AI 实现的主要内容与设计说明：**

- 28 个 Vue SFC、7 个 JS 模块：
  - 公共：`App.vue`、`AppLayout`、`LoginView`、`BaseModal`、`ConfirmDialog`、`StatusBadge`、`ScoreDistribution`、`PaginationBar`、`EmptyState`、`ToastHost`、`AppIcon`。
  - 管理员 10 页：工作台、教学班与成绩审核、成绩复查、学业质量分析、学期管理、院系与班级、学生档案、教师档案、课程库、账号与权限。
  - 教师 3 页：教学工作台、我的教学班、成绩录入与提交。
  - 学生 4 页：学业概览、成绩查询、成绩单、复查申请。
- 视觉：深墨绿侧栏与 Hero、暖纸背景、陶土橙强调色；页面标题区、指标卡、成绩分布、时间线、弹窗与 Toast 统一设计语言。
- 交互：
  - 登录页提供三角色演示账号一键进入；错误统一中文提示。
  - 管理员审核弹窗内同时展示成绩明细、退回面板与流转时间线；发布、删除等危险操作二次确认。
  - 教师成绩页支持单条/全部保存、未保存高亮、考务状态下自动禁用分数输入、提交前校验提示、审核期间只读。
  - 学生成绩详情展示分项成绩的加权贡献；复查申请按 PENDING/ACCEPTED/REJECTED 与当前 `gradeStatus` 展示不同说明；支持再次申请。
  - 成绩单使用独立打印样式，`window.print()` 或另存为 PDF。
- 响应式：1080 px 以下侧栏变抽屉、1280/760/480 px 多级断点；表格横向滚动、表单降列、弹窗全宽；遵循 `prefers-reduced-motion`。
- 自查与修正：
  - 登录页最初把演示教师写为 `t1001`，核对种子数据后发现 `t1001`（陈志远）当前学期没有教学班，不利于演示，改为 `t1002`（林晓梅）：当前 5 个教学班覆盖 2 待审核、2 待录入、1 退回修改，并有 1 条待处理复查涉及本人课程。
  - `UsersView` 原按角色调用服务端筛选导致页签计数只反映当前子集，后改为一次加载全部账号并在前端做角色/关键字筛选，使计数与列表一致。
  - `http.js` 在登录请求中不再附加旧令牌，避免损坏的本地令牌阻断重新登录。

### 第 8 轮：静态检查、报告与交付

**AI 编写的验证脚本与执行结果：**

- `tools/verify_static.py`：检查 Java 词法级括号/包路径/顶层类名、Vue 脚本经 Node 语法检查、模板标签配平、CSS 花括号、前后端 API 路由方法+路径匹配、SQL 表覆盖与行数、JSON 可解析性、部署/POM/package 关键配置。
- 检查脚本调试过程：
  - 第一次运行时 API 契约报错，排查发现后端路由拼接在 base 与子路径之间多了一个 `/`，且去掉了 `/api` 前缀但前端路径不含 `/api`；修正测试脚本的路径归一化逻辑后，前端 69 处调用与后端 59 条路由全部匹配。
  - 剩余两处来自 `OrganizationView` 使用动态 base 变量调用 `http.put/delete`，静态解析器无法推断；将调用改为按类型显式写出 endpoint 后，既通过检查也提高可读性。
  - 最终 `python tools/verify_static.py` 退出码 0：47 个 Java 源文件、7 个 JS 模块、28 个 Vue SFC、69 处调用/59 条路由、12 张表等全部通过。
- `python tools/validate_seed.py` 退出码 0：72 个教学班、432 条成绩、4 条复查、87 个账号及各项规则校验通过。
- 文档：
  - 编写 `README.md`（功能、架构图、规则、演示数据与账号、三种启动方式、环境变量、安全说明、验证边界、GitHub 发布步骤、材料对应关系）。
  - 编写 `docs/VERIFICATION.md`，如实记录已执行与未执行的验证项、首次构建风险与手工验收清单。
  - 编写并修订 `tools/build_report.py`。初版用 Pillow 生成三张架构/流程/数据关系图，用 python-docx 生成含中英文摘要、7 章正文、两个附录的报告（曾为 38 页）。后续按用户要求重写为黑白朴素版：删除全部插图和英文摘要，测试章节压缩为 6.1、6.2 两节并只保留一张表，只留一个附录；章节标题改用段前分页以修正目录后的空白页。最终报告含 219 个段落、9 张表格、0 张图片，PDF 预览 22 页，已渲染检查。
- 打包计划：使用 Python `zipfile` 生成 `deliverables/大学成绩管理系统_项目源码.zip`，排除 `backend/target`、`frontend/node_modules`、`frontend/dist`、本地 `.env`、构建/测试临时输出与 `deliverables/` 自身；校验 CRC、条目列表与文件大小 < 2 MB；设计报告、AI 对话记录、验证记录与 README 均包含在源码包内。
- 初版最终说明中明确写出当时未完成项：GitHub 推送（当时无 Git/网络/凭据）、真实编译与测试、npm 构建、Docker 运行、演示截图/录屏；并给出在具备工具链环境中的操作步骤。其中 GitHub 推送已在后续请求中完成，见第七节。

## 三、关键设计决策摘要（便于答辩自查）

| 问题 | 结论 | 理由 |
| --- | --- | --- |
| 为什么成绩审核以教学班为单位？ | 教学班是课程、教师、班级与权重的组合，审核需要一次核验完整成绩单 | 便于发布/退回的原子语义，且复查时仍可按单条成绩最小回退 |
| 为什么教学班不直接存储状态列？ | 状态由成绩明细计数推导 | 避免冗余字段与明细不同步；代价是列表查询需要相关子查询计数 |
| 为什么教师提交后整班锁定？ | 只要 `submittedCount > 0` 就禁止修改任何成绩 | 防止“部分提交 + 部分修改”带来的审核歧义，规则简单且一致 |
| 为什么复查只回退一条成绩？ | 仅被申请成绩变为草稿，其余保持已发布 | 最小影响范围，避免其他学生成绩退回重录 |
| 为什么使用 HMAC 令牌而不是服务端 Session？ | 前后端分离、无状态、易扩展 | 每次请求重新查账号，实现停用即时生效 |
| 为什么使用 JdbcClient 而不是 JPA？ | SQL 与锁更可控，适合成绩统计与显式流转 | 代价是 SQL/RowMapper 编写量较大 |
| 为什么采用 5.0 制绩点？ | `总评/10−5` 与百分制自然对应，规则清晰 | 报告与界面均明确“5.0 制”，避免与 4.0 制混淆 |
| 为什么缓考不计入统计分母？ | 缓考尚无有效总评，不宜按 0 分处理 | 缺考/违纪才按 0 分计入 |

## 四、提交者应自行确认的事项

1. 我是否能解释 `GradeCalculator` 的四舍五入、绩点与等级边界，以及为什么使用 `BigDecimal` 而不是 `double`？
2. 我是否能说明教学班状态如何由草稿/待审核/已发布计数推导，`REOPENED` 何时出现？
3. 我是否能解释教师保存、提交、管理员发布/退回、复查受理各使用了哪些校验、锁与事务？为什么加锁顺序要一致？
4. 我是否能指出路由级权限与服务层归属校验分别在哪里，为什么两者都需要？
5. 我是否已在本机安装 JDK 21、Maven、Node 20+ 与 Docker，并成功完成 `mvn test`、`npm run build` 与 `docker compose up -d --build`？
6. 我是否已按 README 的演示路径走通三角色核心流程，并保存 Docker 运行截图/录屏？
7. 设计报告封面个人信息是否已填写？GitHub 仓库是否已创建并推送？
8. 我是否理解并愿意对 AI 辅助生成的代码与文档承担责任，而不是把“AI 写的”作为无法解释代码的理由？

## 五、最终交付说明（本次对话收尾）

本次会话的交付包括：

- 完整项目源目录 `university-grade-system/`；
- `deliverables/大学成绩管理系统_项目源码.zip`（不含构建产物与依赖，目标 < 2 MB）；
- `deliverables/大学成绩管理系统_设计报告.docx`（与项目内 `docs/大学成绩管理系统设计报告.docx` 相同）及 PDF 预览；
- `deliverables/AI对话记录.md`（与项目内 `docs/AI对话记录.md` 相同）；
- `deliverables/大学成绩管理系统_交付说明.md`（列出文件、校验值、验证边界与后续步骤）。

**仍未完成的事项（初版交付时）：** 当时命令行访问 Maven 仓库受限，WSL 2 功能需重启 Windows 后生效，Git 尚未安装；因此当时未实际执行 `mvn test/package`、`npm install/build`、`docker compose up`，也没有向 GitHub 推送代码或录制 Docker 演示视频。后续已安装 Git 并完成 GitHub 推送（见第七节）；其余编译、测试与 Docker 运行项仍未完成，请在提交课程作业前于具备网络与工具链的机器上完成。

## 六、后续修订记录（朴素版报告与工具链补充）

- 用户要求把设计报告改得更朴素、去掉英文摘要，并适当删减测试部分。
- 已重写 `tools/build_report.py`：报告改为黑白/灰度普通课程报告版式，去掉彩色装饰、全部插图和英文摘要，只保留中文摘要与中文关键词；测试章节由原来的多节、多张用例表压缩为 6.1“已完成的测试与检查”和 6.2“尚未完成的验证”，只保留一张检查结果表；附录只保留“演示账号与运行方式”。目录后的空白页已修正，最终 PDF 预览为 22 页。
- 用户还提出希望让报告看起来只使用了约一半的 AI 辅助。AI 明确拒绝伪造开发过程或压低 AI 使用比例，未改写为不符合实际的表述；报告 1.3 节与本记录继续如实说明：AI 参与了需求梳理、代码编写、测试数据生成、文档整理和校验脚本编写。
- 工具链补充：已下载、校验并安装 Microsoft Build of OpenJDK 21.0.13.1、Maven 3.9.9、Node.js v24.22.3 / npm 11.19.1、Docker Desktop 4.103.0（Engine 29.10.2、Compose v5.8.1），并配置系统环境变量。安装包 SHA-256 核对通过，Docker 安装包具有有效的 Docker Inc. 数字签名。
- 工具链验证边界：当前编码会话的命令行访问 Maven 仓库被拒绝，`mvn test` 因无法解析 `spring-boot-starter-parent:4.2.1` 失败；WSL 2 所需功能已启用但需重启 Windows，Docker 守护进程仍不可用；Git 尚未安装（后续已安装，见第七节）。因此没有新增任何真实编译、单元测试、前端构建或容器运行结果。

## 七、GitHub 仓库创建与上传记录

- 用户要求把项目上传到 GitHub，并选择新建公开仓库 `university-grade-system`。
- 已从 Git for Windows 官方发布页下载并校验 Git 2.56.1.2 安装包（SHA-256 与发布页一致，安装包签名有效），静默安装到本机；同时下载 GitHub CLI 2.108.0 并核对 SHA-256。`git ls-remote` 可正常访问 GitHub。
- 通过 GitHub 设备授权流程登录账号 `green118`。第一次浏览器授权成功后，GitHub CLI 轮询令牌时因本机解析到的 GitHub 地址超时；随后改用能够连通 GitHub 的网络请求完成同一设备授权，取得了具备 `repo`、`workflow`、`read:org`、`gist` 权限的访问令牌。令牌只保存在本机临时文件中用于本次发布，不写入项目或 Git 仓库。
- 已通过 GitHub API 创建公开仓库 `https://github.com/green118/university-grade-system`，默认分支为 `main`。上传内容包括 `backend/`、`frontend/`、`sql/`、`tools/`、`docs/`、`.github/workflows/ci.yml`、`docker-compose.yml`、`.env.example`、`.gitignore` 和 `README.md`。
- `.gitignore` 已排除 `backend/target/`、`frontend/node_modules/`、`frontend/dist/`、本地 `.env` 与 `deliverables/`；本次提交不包含构建产物、依赖目录、交付压缩包、令牌或真实密码配置。
- 推送会触发 `.github/workflows/ci.yml` 的后端单测和前端构建；该工作流的实际运行结果以仓库 Actions 页面为准。本次上传不代表 Java 编译、单元测试、前端构建或 Docker 运行已经通过。
