# 杨程模块评分表对照与证据（review / claim / audit）

负责人：杨程　分支：`feature/yangcheng-review-claim`　更新：2026-12-02

本文按《JAVA 框架技术(一)》课程项目设计评分表逐项对照，只覆盖我负责的**内容审核、认领核实、交接结案、操作日志**四个业务闭环。用户、角色权限、分类、文章 CRUD、公开列表由郭金滔、孙睿、袁运轩负责，本文只说明本模块如何接入这些正式契约，不把队友工作计入本人完成量。

## 一、评分维度对照

| 评分维度 | 分值 | 本模块对应证据 | 状态 |
|---|---:|---|---|
| 需求分析文档 | 5 | `docs/yangcheng-implementation.md` 交付范围、状态机、接口；本文“业务闭环”一节 | 已有 |
| 数据库架构设计 | 7.5 | `cms_review_record`、`cms_claim_request`、`sys_operation_log` 三表；主键、外键、CHECK、生成列唯一索引、复合索引；见 `docs/database-schema.md` | 已有，本次补索引 |
| 设计图绘制 | 5 | `docs/architecture.md` 的架构/ER/流程图；本文补审核、并发批准、交接三张时序图 | 本次补齐 |
| 工程结构 | 2.5 | 按 `review` / `claim` / `audit` 业务域分包；Controller → Service → Mapper 单向依赖；DTO 与实体分离 | 已有 |
| 用户权限管理 | 10 | `@RequirePermission` AOP + Service 所有权双重校验；`review:handle`、`claim:handle`、`claim:resolve`、`audit:view`、`claim:create`、`claim:cancel:own`、`claim:handover:own` | 已有 |
| 内容分类管理 | 7.5 | 我不实现分类 CRUD；审核/认领通过 `CategoryAccessService.requireBindable` 接入分类启停与祖先校验 | 队友模块 |
| 文章内容管理 | 7.5 | 我提供提审、撤回、审核、发布、下架、删除校验的 Service 与审核工作台；文章 CRUD 页面/批量入口由袁运轩负责 | 分工协作 |
| 系统基础运维 | 5 | 操作日志、CSRF、统一异常、Bean Validation、私密字段 DTO 隔离；`audit/logs.html` | 已有，本次补检索 |
| 高级数据处理 | 5 | 审核/认领/日志分页；审核按更新时间/活动时间排序；认领按关键字/时间/排序；批量 Service；逻辑删除过滤；MP 自动填充 | 本次补齐 |
| MP 高级特性 | 5 | `PaginationInnerInterceptor`、`OptimisticLockerInnerInterceptor`、`AuditFieldHandler`、`LambdaQueryWrapper`、自定义 Mapper XML | 已有 |
| SQL 专项优化 | 5 | 列表 JOIN 一次取回作者/分类/申请人，避免 N+1；队列复合索引；锁定查询走主键；见本文第四节 | 本次补证据 |
| RESTful 与联调 | 5 | 统一 `Result`/`PageResult`、HTTP 状态码；`docs/openapi-yangcheng.json` 可导入 ApiFox；`docs/api-yangcheng.http` 可手工回归 | 本次补齐 |
| 编码规范 | 5 | 构造器注入、无字段注入；DTO 校验；Service 单一职责；关键并发/事务注释 | 已有 |
| 工程化质量 | 5 | 业务域分层；`ReviewService`/`ClaimService`/`AuditService` 边界清晰；无跨模块 Mapper 直连（除正式 Article/Category 契约） | 已有 |
| 健壮稳定性 | 5 | 409 版本冲突、唯一索引兜底、事务回滚测试、并发批准测试、审计失败不阻断业务 | 已有 |
| AI 合理应用 | 10 | 见本文第六节“AI 使用边界与人工校验” | 已有（过程材料另存） |
| 项目文档与部署 | 5 | 实现说明、测试记录、每日计划、OpenAPI、SQL 脚本；部署由高鸣远统一复验 | 分工协作 |

## 二、业务闭环

```mermaid
flowchart LR
    A[作者 DRAFT] -->|提审| B[PENDING_REVIEW]
    B -->|审核通过| C[APPROVED]
    B -->|审核驳回| D[REJECTED]
    D -->|改稿提审| B
    C -->|发布| E[PUBLISHED / OPEN]
    E -->|学生申请| F[PENDING 认领]
    F -->|批准| G[APPROVED 认领]
    F -->|驳回| H[REJECTED 认领]
    G -->|作者确认交接| I[COMPLETED + RESOLVED]
    E -->|下架| J[OFFLINE]
```

关键边界：**审核通过 ≠ 发布，批准认领 ≠ 已归还**。四个动作分别留痕，避免把“内容合规”“对外可见”“归属确认”“实际交接”混成一个状态。

## 三、时序图

### 3.1 审核决定

```mermaid
sequenceDiagram
    autonumber
    participant U as 审核员
    participant C as ReviewController
    participant S as ReviewServiceImpl
    participant A as ArticleMapper
    participant R as ReviewRecordMapper
    U->>C: POST /api/reviews/{itemId}/decision
    C->>C: CSRF + review:handle
    C->>S: decide(itemId, request, actor)
    S->>A: selectByIdForUpdate(itemId)
    A-->>S: article(status/version/author)
    S->>S: 拒绝自审、非 PENDING_REVIEW、version 不符
    S->>A: updateStatus(PENDING_REVIEW→APPROVED/REJECTED, version)
    A-->>S: 1 行 / 0 行(409)
    S->>R: insert(cms_review_record)
    S-->>C: ReviewRecordView
    C-->>U: Result.success
```

### 3.2 并发批准认领

```mermaid
sequenceDiagram
    autonumber
    participant T1 as 审核员 A
    participant T2 as 审核员 B
    participant S as ClaimServiceImpl
    participant A as cms_article
    participant Q as cms_claim_request
    T1->>S: decide(claim1, APPROVED, v)
    T2->>S: decide(claim2, APPROVED, v)
    S->>A: SELECT ... FOR UPDATE (同一物品)
    Note over S,A: 第一事务持锁，第二事务等待
    S->>Q: SELECT ... FOR UPDATE (claim)
    S->>Q: UPDATE ... WHERE status='PENDING' AND version=?
    S->>A: 校验 PUBLISHED + OPEN + 无其他 APPROVED
    S->>Q: UPDATE claim1 = APPROVED
    S-->>T1: 成功
    Note over S,A: 锁释放后 T2 继续
    S->>Q: claim2 条件更新
    S->>A: 已存在 APPROVED
    S-->>T2: 409
```

外层还有数据库唯一索引 `approved_article_id` 兜底；即使应用层判断被绕过，也只可能落一条 APPROVED。

### 3.3 交接结案

```mermaid
sequenceDiagram
    autonumber
    participant U as 发布者
    participant C as ClaimController
    participant S as ItemWorkflowServiceImpl
    participant A as cms_article
    participant Q as cms_claim_request
    U->>C: POST /api/items/{id}/resolve {version,claimId}
    C->>C: CSRF + claim:handover:own
    C->>S: resolve(itemId, version, claimId)
    S->>A: SELECT ... FOR UPDATE
    S->>S: 作者校验、PUBLISHED/OPEN、version
    S->>Q: selectApprovedForUpdate(itemId)
    S->>Q: complete(claimId, version) → COMPLETED
    S->>A: resolve(itemId, version) → RESOLVED
    S->>Q: closePendingByItem(itemId)
    Note over S: 以上同一事务，任一步失败全部回滚
    S-->>U: 成功
```

## 四、查询、索引与 N+1

| 查询 | SQL 位置 | 索引 | 说明 |
|---|---|---|---|
| 审核待办 | `src/main/resources/mapper/review/ReviewTaskMapper.xml` | `idx_article_review_queue(status,deleted,updated_at,id)` | 过滤条件固定 `status='PENDING_REVIEW' AND deleted=0`，排序字段进入索引，避免 filesort |
| 审核历史 | `ReviewRecordMapper.xml` | `idx_review_article(article_id,created_at)`、`idx_review_decision(decision,created_at,id)` | 按物品/决定筛选，时间倒序 |
| 我的认领 | `ClaimRequestMapper.xml` | `idx_claim_applicant(applicant_id,created_at,id)` | 申请人 + 时间排序 |
| 认领队列 | `ClaimRequestMapper.xml` | `idx_claim_status(status,created_at,id)`、`idx_claim_item(article_id,status,created_at,id)` | 状态/物品/关键字/时间组合 |
| 操作日志 | `AuditService.query` | `idx_log_time(created_at,id)`、`idx_log_operator(operator_id,created_at)`、`idx_log_module(module,created_at,id)`、`idx_log_action(action,created_at,id)` | 时间倒序 + 操作者/模块/动作 |
| 列表展示 | 各列表 Mapper | 主键/外键索引 | 列表 SQL 一次 JOIN `cms_article`、`sys_user`、`sys_operation_log`，不逐行查作者/分类，避免 N+1 |

排序字段不接受前端原始 SQL：审核 `sort` 只允许 `UPDATED_ASC/UPDATED_DESC/EVENT_ASC/EVENT_DESC`，认领只允许 `CREATED_ASC/CREATED_DESC`，由 MyBatis `<choose>` 输出固定片段；关键字全部使用 `#{}` 参数化 LIKE。

## 五、接口文档与联调

- OpenAPI 3：`docs/openapi-yangcheng.json`。可导入 ApiFox / Swagger Editor，覆盖 13 个本模块端点、统一 `Result`、错误码、CSRF 请求头与分页 schema。
- 手工回归：`docs/api-yangcheng.http`。先 `GET /api/auth/csrf` 取 token，再调用写接口。
- 页面入口：`/review/review.html`、`/claim/manage.html`、`/claim/mine.html`、`/claim/handover.html`、`/audit/logs.html`。
- 本次页面新增：审核历史页签、分类筛选、四种排序；认领关键字/时间范围/排序；日志操作者名称与模块筛选。

## 六、AI 使用边界与人工校验

AI 仅用于：Spring/MyBatis 样板配置、DTO/Mapper 模板、页面表格骨架、测试数据构造的初稿。以下部分由本人逐行校验并修改：

1. 锁顺序与事务边界：`article → claim`，审核/交接同事务，审计 `REQUIRES_NEW`。
2. 条件更新语义：`status + version` 同时匹配，0 行转 409；不把“查到”当成“改成功”。
3. 唯一索引与生成列：`active_applicant_id`、`approved_article_id` 的数据库兜底。
4. 权限与隐私：自审拒绝、本人申请拒绝、FOUND 联系方式策略、日志不落正文/联系方式。
5. 测试断言：并发批准恰好一个成功、交接回滚、审核回滚、CSRF 403。
