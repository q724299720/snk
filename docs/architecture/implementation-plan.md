# 模块化实施计划

## 文档职责

本文件定义唯一有效的开发顺序、阶段目标、交付物和增量测试要求。后续开发必须严格按本文件执行。

## 执行总原则

- 不允许跳阶段开发
- 不允许在未完成上一阶段验证前进入下一阶段
- 每个阶段必须有明确交付物
- 每个阶段完成后必须执行增量测试并记录结果
- 若阶段目标变更，必须先更新本文件和 `agents.md`

## Phase 0：冷启动数据准备

### 目标

为名称搜索、OCR 文本辅助和手动创建提供可用的首批基础数据。

### 交付物

- 食物分类与标签体系
- 首批零食、饮料、菜品基础数据
- 外部开放数据源接入策略
- 数据导入脚本方案

### 子步骤

1. 固定食物分类与标签体系
2. 固定种子数据字段规范与校验规则
3. 整理首批品牌、常用名称别名和菜品样本
4. 明确外部开放数据源接入策略
5. 编写导入脚本方案或脚本骨架

### 增量测试

- 抽样验证首批数据可被文本搜索命中
- 验证导入数据字段完整性

## Phase 1：后端基础与数据库迁移

### 目标

建立后端工程基础、数据库迁移机制、核心表结构和上传闭环。

### 交付物

- 服务端项目初始化
- PostgreSQL 连接与迁移框架
- 核心表结构迁移脚本
- `ReviewConfigWord` / `ReviewConfigWordAuditLog` 等审核词典基础表迁移脚本
- 图片上传接口与对象存储接入
- 游客模式所需的最小身份标识能力（服务端匿名 `user_id`）

### 增量测试

- 迁移脚本可重复执行
- 本地 / 测试环境可完成建库与回滚
- 审核词典配置表与追加式审计日志表可随迁移成功创建
- 上传接口可成功写入对象存储并返回资源地址
- 匿名用户初始化后可获得稳定的服务端身份标识
- 同一安装周期内匿名身份稳定，卸载重装后视为新匿名用户

## Phase 2：安卓端名称搜索与记录闭环

### 目标

先完成不依赖智能识别的记录闭环。

### 交付物

- Android 项目初始化
- 游客模式基础流程
- 名称搜索页面
- 实时名称联想搜索
- 记录创建页
- Room 草稿存储
- WorkManager 离线补传
- 当前仓库已落地首页最近记录默认展示最近 5 条
- 当前仓库已落地首页正式最近记录与待上传草稿 / 失败重试项分区展示
- 当前仓库已落地记录创建页滚动容器：小屏、键盘弹出或内容变长时仍可滚动到底部保存记录
- 当前仓库已落地记录创建页图片保存保护：选择图片后必须等待上传成功才允许保存，避免生成无图记录
- 当前仓库已落地记录创建页保存反馈：保存成功、转存草稿或失败后在按钮附近给出明确提示，并自动滚动到结果区域

### 增量测试

- 名称搜索到创建记录的全链路可用
- 输入关键词后可返回可点击的候选条目
- 弱网 / 无网下可保存草稿
- 网络恢复后可自动补传
- 游客模式下新建记录可与同一匿名用户关联
- 草稿图片复制到 App 草稿目录后，原始相册路径变化不影响后续补传
- 草稿上传达到自动重试上限后，会进入 `failed` 状态并允许用户手动重试
- `failed` 草稿会向用户展示轻量分类后的失败原因
- 首页最近记录固定展示最近 5 条，不返回更多
- 首页正式最近记录与待上传草稿 / 失败重试项分区展示，且已同步草稿不重复出现在本地分区
- 记录创建页内容超过屏幕高度时必须可滚动，保存按钮和保存结果区域不得被底部导航栏或键盘遮挡
- 记录创建页选择图片但未上传成功时必须阻止保存，并提示用户重新选择或移除图片
- 记录保存成功后必须展示明确成功提示；带图记录应提示图片已保存

## Phase 3：OCR 文本辅助与搜索结果增强

### 目标

完成“名称搜索 > OCR 文本提取辅助 > 手动创建”的名称识别链路，并让搜索结果具备图片与评分辅助确认能力。

### 交付物

- 本地 ML Kit OCR 集成
- OCR 文本回填搜索框
- OCR 文本搜索复用逻辑
- 搜索结果卡片展示图片与全站平均分
- 搜索 / OCR 失败时的手动创建条目流程

### 增量测试

- 输入名称后可返回带图和评分的候选结果
- OCR 提取文本后可自动回填搜索框并复用同一搜索链路
- 无图片或无评分条目仍可稳定展示候选卡片
- 未命中时可手动创建 `pending` 条目

## Phase 4：后台治理与审核

### 目标

建立 UGC 审核、纠错治理和后台管理基础能力。

### 交付物

- 后台管理基础框架
- 当前仓库已落地轻量静态后台页 `/admin/index.html`，用于操作治理概览、食物条目、审核词典和审计日志
- 当前仓库已落地可选后台 API Token 保护，配置 `SNK_ADMIN_API_TOKEN` 后 `/api/admin/**` 需携带 `X-SNK-ADMIN-TOKEN`
- 食物条目管理
- UGC 待审核队列
- 当前仓库已落地食物条目列表 / 详情接口，可按状态与关键词查看条目
- 当前仓库已在轻量后台页落地食物条目列表详情查看入口
- 当前仓库已落地食物条目报错清零接口，可作为后台纠错处理结束动作
- 当前仓库已落地食物条目报错明细记录与后台查询接口
- 当前仓库已落地食物条目合并接口，可将重复条目的历史记录迁移到保留条目，并将重复条目标记为 `rejected`
- 当前仓库已在轻量后台页落地合并目标预览入口，降低输入错误目标 ID 的治理风险
- 当前仓库已落地搜索接口的创建者 `pending` 可见性：未传 `userId` 只返回已审核条目，传入创建者 `userId` 可看到自己的待审条目
- 审核词典配置与启停管理
- 审核词典追加式审计日志查询
- 当前仓库已落地审核词典配置、编辑、启停和审计日志查询接口
- 当前仓库已在轻量后台页落地审核词典新增、编辑、启停和审计日志入口
- 报错 / 纠错处理流程
- 搜索、报错与审核状态监控
- 历史预留识别任务监控接口仅保留兼容，不作为当前 MVP 的新增任务主线
- 当前仓库已在轻量后台页落地历史识别任务列表与详情监控入口
- 统计报表
- 当前仓库已落地后台治理汇总概览接口，可查看条目、任务与词典的关键总量
- 当前仓库已落地自动审核读取启用的 `valid_food_word` 词典，用于保守识别极短乱码并保留有效短词
- 当前仓库已落地后台手动触发自动审核接口与页面按钮，用于立即扫描超时待审核条目

### 增量测试

- 未审核条目仅创建者可见
- 审核通过后条目进入全局搜索
- App 主搜索会携带当前游客 `userId`，用于展示自己创建的待审核条目；OCR 文本搜索复用同一参数
- 后台可按 `auditStatus`、`q`、`limit` 查看食物条目列表并打开详情
- 后台食物条目列表 `auditStatus` 过滤参数必须拒绝未知状态，避免后台误判为空结果
- 后台食物条目列表 `limit` 必须拒绝 `0` 或负数，避免无效分页参数进入服务层
- 后台页面可点击条目“详情”并调用 `GET /api/admin/food-items/{foodItemId}` 展示完整管理视图
- 后台食物条目详情、报错明细、审核、驳回、清零与合并接口必须拒绝为 `0` 或负数的 `foodItemId`，避免无效请求进入服务层
- 后台可在处理报错后将目标条目的 `reportCount` 清零
- 后台页面处理条目后会刷新当前条目详情与报错明细，避免显示旧报错状态
- 报错记录可累计、保留明细，并触发人工处理
- 用户报错接口必须拒绝为 `0` 或负数的 `foodItemId` / `userId`，避免无效请求进入服务层
- 后台报错条目列表 `minReportCount` 必须拒绝 `0` 或负数，避免无效阈值参数进入服务层
- 后台可查看单个食物条目的报错用户、原因与提交时间
- 后台查询不存在条目的报错明细时必须返回 `404`，避免将错误 ID 误判为无报错
- 后台可将重复 / 错误食物条目合并到保留条目，历史记录需迁移到保留条目，重复条目不再进入全局搜索
- 条目合并目标必须是 `approved` 条目，禁止迁移历史记录到 `pending / rejected` 条目
- 后台页面可在合并前预览目标条目的 ID、名称、审核状态和报错数，避免误输入目标 ID
- 后台合并接口必须拒绝缺失、为 `0` 或负数的 `targetFoodItemId`，避免无效请求进入服务层
- 后台页面在未预览目标、预览目标与输入 ID 不一致、或预览目标不是 `approved` 时，必须阻止合并请求
- 后台页面在目标 ID 与当前条目 ID 相同时，必须阻止合并请求，避免无效自合并
- 后台页面合并目标 ID 输入变化后必须清空旧预览缓存，避免旧预览继续误导后续合并判断
- 后台页面合并成功后必须清空合并目标输入框与预览缓存，避免下一次操作误用旧目标
- 后台可查看报错条目、待审条目和审核配置状态
- 历史识别任务监控接口如继续保留，只做兼容性验证，不作为 App 当前链路验收项
- 后台页面可查看历史识别任务列表，并打开单个任务详情排查失败原因
- 后台历史识别任务列表 `status` 过滤参数必须拒绝未知状态，避免后台误判为空结果
- 后台历史识别任务列表 `userId` 过滤参数必须拒绝 `0` 或负数，避免无效用户 ID 进入服务层
- 后台历史识别任务列表 `limit` 必须拒绝 `0` 或负数，避免无效分页参数进入服务层
- 后台历史识别任务详情接口必须拒绝为 `0` 或负数的 `taskId`，避免无效请求进入服务层
- 后台可查看治理汇总概览，且数据口径与底层记录计数一致
- 后台识别任务总数需包含 `pending / processing / completed / failed` 等历史状态，避免遗留任务被低估
- 后台页面可展示历史识别任务总数以及 `pending / processing / completed / failed` 分状态数量
- 配置后台 API Token 后，缺少或错误 token 的后台 API 请求会被拒绝
- `pending` 条目 1 天内优先等待人工审核，超时后可进入自动审核流程
- 自动审核仅执行保守动作，不直接大范围批准 `pending` 条目
- 自动拒绝仅针对空白、纯符号、极短乱码等明显垃圾数据
- “极短乱码”需采用组合判断：长度短且不含有效词、且明显不像真实食物名
- 词典新增 / 编辑 / 启停后，对后续审核任务立即生效
- 自动审核每次运行需读取当前启用的 `valid_food_word` 词典，避免后台词典变更后仍按旧有效词判断
- 自动审核在没有超时待审候选时，不应继续读取审核词典，减少单机部署下的无效数据库访问
- 后台页面可手动触发一次自动审核，并展示扫描数、拒绝数、保留待审数与拒绝条目 ID
- 后台页面可直接编辑既有词条并调用 `PUT /api/admin/review-config-words/{wordId}`
- 后台审核词典列表过滤、新增和编辑的 `wordType` 参数必须拒绝未知类型，避免后台误判为空结果或写入不可治理词条
- 后台词典编辑、启停、审计日志接口必须拒绝为 `0` 或负数的 `wordId`，避免无效请求进入服务层
- 每次词典 `create / update / enable / disable` 操作都会追加审计日志
- 后台查询不存在词条的审计日志时必须返回 `404`，避免将错误 ID 误判为暂无日志
- 重新启用词条时沿用原 `ReviewConfigWord` 主记录，而不是新建新记录

## Phase 5：增强能力与优化

### 目标

在闭环稳定后再扩推荐、社区和高级检索能力。

### 交付物

- 相似食物推荐
- 社区分享能力
- 评论点赞
- 识别纠错闭环
- 搜索与向量检索优化
- 当前仓库已落地基于同品牌 / 同分类的相似食物推荐接口与记录页推荐卡片
- 当前仓库已落地记录分享按钮与系统分享摘要，便于社区传播和内容外发
- 当前仓库已落地记录点赞计数接口与创建成功页的点赞按钮，作为互动能力的最小闭环
- 当前仓库已落地公开记录流：记录创建时公开状态默认关闭，用户主动开启后才进入首页公开分享区
- 当前仓库已落地公开记录评论最小闭环：公开记录可查看最新评论并提交评论，私有记录不开放评论入口
- 当前仓库已落地名称搜索查询变体兜底：原始词组未命中时，服务端会继续尝试去空格紧凑词组并去重返回结果
- 当前仓库已落地公开分享卡片点赞按钮：用户可在首页公开分享区直接点赞并看到服务端返回的最新点赞数
- 当前仓库已落地手机端纠错原因输入：用户提交食物条目报错 / 纠错时需填写具体原因，并写入服务端报错明细
- 当前仓库已落地搜索查询长度上限：服务端拒绝超过 128 字符的搜索词，避免高并发下超长模糊搜索放大数据库压力
- 当前仓库已落地 Android 本地搜索长度拦截：手输或 OCR 回填超过 128 字符时，客户端直接提示并避免请求服务端
- 当前仓库已落地 OCR 超长候选跳过：OCR 生成的搜索候选超过 128 字符时，客户端跳过该候选并继续尝试后续短词组
- 当前仓库已落地推荐切换状态重置：记录页切换到相似推荐条目时，会清空上一条记录的临时提交状态、点赞数、公开开关、备注和图片选择
- 当前仓库已落地记录备注长度上限：记录创建备注最长 500 字符，Android 本地拦截，服务端同步校验
- 当前仓库已落地记录备注 UI 即时校验：记录页展示备注字数，超过 500 字符时直接提示并禁用保存按钮
- 当前仓库已落地公开分享评论长度即时校验：公开记录评论最长 500 字符，Android 数据层本地拦截，公开分享卡片展示字数并在超长时禁用发布按钮

### 增量测试

- 推荐结果与用户历史记录相关
- 相似食物推荐接口必须拒绝为 `0` 或负数的 `foodItemId`，避免无效请求进入推荐服务
- 社区内容权限和审核生效
- 公开记录流只返回 `is_public = true` 且未删除的记录，私有记录不得进入公开分享区
- 弱网草稿补传需保留用户创建记录时选择的公开状态
- 点赞按钮能在手机端直接更新记录点赞数
- 公开分享卡片点赞失败时应保留原点赞数，并向用户展示失败原因
- 公开记录评论列表可返回最新评论，评论提交后会立即回显
- 私有记录的评论接口必须拒绝访问，避免绕过公开权限边界
- OCR / 手输带空格词组在原始搜索为空时，可通过紧凑查询兜底命中同名条目
- 手机端提交食物条目纠错前必须填写原因，成功后清空输入并展示最新 `reportCount`
- 服务端搜索接口必须拒绝超过 128 字符的 `q`，并且不得继续调用搜索服务
- Android 搜索数据层必须在超过 128 字符时返回本地失败提示，且不得发起 HTTP 请求
- OCR 文本搜索遇到超过 128 字符的候选时，应跳过该候选并继续尝试后续较短候选
- 高并发下搜索与识别链路仍稳定
- 记录页可展示推荐结果，并支持切换到推荐条目继续记一笔
- 记录页切换到推荐条目后，不应继承上一条记录的已保存提示、点赞数、公开状态、备注或已选图片
- 记录创建备注超过 500 字符时，Android 数据层不得发起 HTTP 请求，服务端也必须返回 `400`
- 记录页备注超过 500 字符时，应展示即时错误提示并禁用保存按钮
- 公开分享评论超过 500 字符时，Android 数据层不得发起 HTTP 请求
- 公开分享卡片评论超过 500 字符时，应展示即时错误提示并禁用发布按钮
- 记录成功后可拉起系统分享面板并分享记录摘要

## 开发前检查单

每次准备开始一个新任务前，必须确认：

- 已阅读 `agents.md`
- 已确认当前任务所属阶段
- 已阅读本阶段关联文档
- 已明确本次增量的测试方式
- 已预留文档变更记录更新动作

## 阶段与文档映射

- `Phase 0`：`docs/product/prd.md`、`docs/product/external-data-strategy.md`、`docs/database/seed-data-spec.md`、`docs/database/import-script-plan.md`
- `Phase 1`：`docs/architecture/system-design.md`、`docs/database/schema.md`、`docs/api/api-contract.md`
- `Phase 2`：`docs/architecture/system-design.md`、`docs/api/api-contract.md`
- `Phase 3`：`docs/recognition/recognition-plan.md`、`docs/api/api-contract.md`
- `Phase 4`：`docs/api/api-contract.md`、`docs/database/schema.md`
- `Phase 5`：按具体增强项补充文档

## 变更记录维护规则

- 每次修改本文件时，必须在下方追加一条记录

## 变更记录

| 日期 | 修改人 | 变更范围 | 原因 |
| --- | --- | --- | --- |
| 2026-06-13 | Codex | 从 `agents.md` 拆出分阶段实施计划与增量测试规则 | 建立后续开发的硬性步骤约束 |
| 2026-06-13 | Codex | 细化 `Phase 0` 子步骤 | 按逐步推进要求，将冷启动数据准备拆成可单独交付的增量 |
| 2026-06-13 | Codex | 调整认证相关交付物为游客模式先行 | 已确认 MVP 第一阶段先打通匿名闭环，正式登录延后 |
| 2026-06-13 | Codex | 明确游客模式依赖服务端匿名身份 | 已确认游客不是纯本地匿名，需有稳定远程 `user_id` |
| 2026-06-13 | Codex | 明确匿名身份采用安装级生命周期 | 已确认 MVP 阶段不处理匿名身份恢复问题 |
| 2026-06-13 | Codex | 补充草稿媒体目录策略的测试要求 | 已确认离线图片需复制到 App 草稿目录并验证补传稳定性 |
| 2026-06-13 | Codex | 补充草稿重试上限与失败状态测试要求 | 已确认失败补传需要可见状态和人工接管路径 |
| 2026-06-13 | Codex | 补充草稿失败原因分类展示要求 | 已确认失败状态需要更可理解的用户提示 |
| 2026-06-13 | Codex | 明确 pending 条目超时自动审核要求 | 已确认人工审核为主，但需有 1 天超时兜底策略 |
| 2026-06-13 | Codex | 明确自动审核仅做保守动作 | 已确认审核自动化应优先控制脏数据风险 |
| 2026-06-13 | Codex | 明确自动拒绝只针对明显垃圾数据 | 已确认自动拒绝阈值必须极保守以降低误伤 |
| 2026-06-13 | Codex | 明确极短乱码采用组合判断 | 已确认自动拒绝需要结合长度、有效词和语义感知而非单阈值 |
| 2026-06-13 | Codex | 补充 Phase 1 / Phase 4 的审核词典迁移与审计测试要求 | 已确认评审词典配置表、立即生效和追加式日志属于既定实施范围，需体现在正式计划中 |
| 2026-06-13 | Codex | 更新 Phase 0 文档映射以纳入外部数据源策略文档 | Phase 0 已新增独立的外部开放数据源接入策略，需要进入阶段必读清单 |
| 2026-06-13 | Codex | 更新 Phase 0 文档映射以纳入种子导入脚本方案 | Phase 0 已新增导入脚本方案与脚本骨架，需要进入阶段必读清单 |
| 2026-06-14 | Codex | 回填审核词典后台 CRUD / 启停 / 审计日志能力 | 当前仓库已落地配置词典的编辑、启停和历史追踪闭环 |
| 2026-06-14 | Codex | 回填识别任务监控接口 | 当前仓库已落地后台识别任务列表与详情监控闭环 |
| 2026-06-14 | Codex | 回填食物条目管理列表 / 详情接口 | 当前仓库已落地后台食物条目基础管理闭环 |
| 2026-06-14 | Codex | 回填食物条目报错清零接口 | 当前仓库已落地后台报错 / 纠错处理的结束动作 |
| 2026-06-14 | Codex | 回填后台统计报表接口 | 当前仓库已落地后台治理汇总概览闭环 |
| 2026-06-14 | Codex | 回填相似食物推荐接口与记录页推荐卡片 | 当前仓库已落地 Phase 5 的最小推荐闭环 |
| 2026-06-14 | Codex | 回填记录分享按钮与系统分享摘要 | 当前仓库已落地 Phase 5 的社区分享最小闭环 |
| 2026-06-14 | Codex | 回填记录点赞计数接口与创建成功页点赞按钮 | 当前仓库已落地 Phase 5 的互动最小闭环 |
| 2026-06-16 | Codex | 将 Phase 2 / Phase 3 收敛为名称搜索优先路线 | 已确认新方案去掉条形码与以图搜图，保留 OCR 作为文本输入辅助并增强搜索结果卡片 |
| 2026-06-21 | ZCode | 回填首页最近记录 5 条上限与草稿分区展示 | 当前仓库已将首页最近记录对齐 PRD「最近 5 条」约束，并新增「待上传草稿 / 失败重试」分区，与正式最近记录分区展示 |
| 2026-06-21 | Codex | 收口 Phase 4 监控目标 | 当前 Android MVP 已去掉条码与图片识别任务入口，后台阶段改以条目、报错、审核状态监控为主 |
| 2026-06-21 | Codex | 回填轻量后台页与 Admin Token 保护 | Phase 4 需要能直接在浏览器操作治理接口，并为生产环境预留最小后台 API 访问保护 |
| 2026-06-21 | Codex | 回填后台页审核词典编辑入口 | Phase 4 词典治理需要在浏览器后台直接完成新增、编辑、启停和审计查看闭环 |
| 2026-06-21 | Codex | 回填后台页食物条目详情入口 | Phase 4 食物条目管理要求后台可按列表打开详情，需要在轻量后台页补齐可操作入口 |
| 2026-06-21 | Codex | 回填食物条目报错明细记录与查询 | Phase 4 报错治理需要保留用户报错原因明细，支撑后台人工核查 |
| 2026-06-21 | Codex | 回填后台页历史识别任务监控入口 | 历史识别任务接口仍作为兼容监控能力保留，后台页需要可查看列表和详情以排查遗留失败任务 |
| 2026-06-21 | Codex | 回填搜索接口创建者 pending 可见性 | Phase 4 要求待审核条目仅创建者可见，需要让 App 搜索在带当前用户上下文时可看到自己的待审条目 |
| 2026-06-21 | Codex | 修正后台识别任务总数统计口径 | Phase 4 后台治理汇总概览要求数据口径与底层记录计数一致，历史识别任务 pending 状态不能被遗漏 |
| 2026-06-21 | Codex | 补充后台页识别任务分状态统计展示 | Phase 4 后台页需要直接暴露 pending 历史识别任务数量，便于排查总数来源 |
| 2026-06-21 | Codex | 补充后台处理后详情刷新约束 | Phase 4 报错治理要求处理动作结束后页面不能继续显示旧详情或旧报错明细 |
| 2026-06-21 | Codex | 回填自动审核读取有效词典约束 | Phase 4 自动审核需要复用后台热更新词典，确保极短乱码组合判断不会误伤已配置有效短词 |
| 2026-06-21 | Codex | 回填后台手动触发自动审核入口 | Phase 4 需要后台可立即执行一次保守自动审核扫描，便于人工治理超时待审条目 |
| 2026-06-21 | Codex | 回填后台条目合并能力 | Phase 4 报错 / 纠错处理需要支持重复条目治理，并保留用户历史记录归属 |
| 2026-06-21 | Codex | 补充条目合并目标状态验收 | 合并操作会迁移历史记录，必须防止记录归属到不可全局搜索的待审或已拒绝条目 |
| 2026-06-21 | Codex | 补充后台合并目标预览入口 | 合并操作依赖人工输入目标 ID，需要在后台页预览目标条目以降低误操作风险 |
| 2026-06-21 | Codex | 补充后台合并前端防误操作校验 | 后台页应在发起合并请求前确认目标已预览且为已通过条目，减少无效请求和误操作 |
| 2026-06-21 | Codex | 补充合并成功后的目标预览清理约束 | 合并后继续保留旧目标 ID 和预览会增加下一次误操作风险，需要在后台页自动清空 |
| 2026-06-21 | Codex | 补充后台自合并前端拦截约束 | 后台条目合并不能把条目合并到自己，需要在页面侧提前阻止无效请求 |
| 2026-06-21 | Codex | 补充合并目标输入变更清理旧预览约束 | 管理员修改目标 ID 后旧预览不应继续显示，避免误导后续合并操作 |
| 2026-06-21 | Codex | 补充后台合并目标 ID 正数校验 | 合并接口应在入参阶段拒绝 `0` 或负数目标 ID，避免无效请求进入服务层 |
| 2026-06-21 | Codex | 补充未知条目报错明细 404 约束 | 后台报错治理需要区分“不存在的条目”和“存在但暂无报错”，避免人工误判 |
| 2026-06-21 | Codex | 补充未知词条审计日志 404 约束 | 后台词典治理需要区分“不存在的词条”和“存在但暂无日志”，避免人工误判 |
| 2026-06-21 | Codex | 补充自动审核无候选时跳过词典读取 | 单机部署下后台定时任务应减少无效数据库访问，候选为空时无需加载审核词典 |
| 2026-06-21 | Codex | 补充审核词典 `wordId` 正数校验 | 后台词典操作应在入参阶段拒绝 `0` 或负数 ID，避免无效请求进入服务层 |
| 2026-06-21 | Codex | 补充后台食物条目 `foodItemId` 正数校验 | 后台食物条目操作应在入参阶段拒绝 `0` 或负数 ID，避免无效请求进入服务层 |
| 2026-06-21 | Codex | 补充历史识别任务 `taskId` 正数校验 | 后台历史识别任务详情应在入参阶段拒绝 `0` 或负数 ID，避免无效请求进入服务层 |
| 2026-06-21 | Codex | 补充后台列表参数正数校验 | 后台食物条目、报错条目和历史识别任务列表应在入参阶段拒绝非正数分页 / 阈值参数，避免无效请求进入服务层 |
| 2026-06-21 | Codex | 补充用户报错接口 ID 正数校验 | 用户报错 / 纠错入口应在入参阶段拒绝非正数 `foodItemId` 和 `userId`，避免无效请求进入服务层 |
| 2026-06-21 | Codex | 补充相似推荐 `foodItemId` 正数校验 | 相似食物推荐入口应在入参阶段拒绝非正数食物 ID，避免无效请求进入推荐服务 |
| 2026-06-21 | Codex | 补充历史识别任务列表 `userId` 正数校验 | 后台历史识别任务列表按用户过滤时应在入参阶段拒绝非正数用户 ID，避免无效请求进入服务层 |
| 2026-06-21 | Codex | 补充历史识别任务列表 `status` 枚举校验 | 后台历史识别任务列表按状态过滤时应在入参阶段拒绝未知状态，避免后台误判为空结果 |
| 2026-06-21 | Codex | 补充后台食物条目列表 `auditStatus` 枚举校验 | 后台食物条目列表按审核状态过滤时应在入参阶段拒绝未知状态，避免后台误判为空结果 |
| 2026-06-21 | Codex | 补充审核词典列表 `wordType` 枚举校验 | 后台审核词典列表按类型过滤时应在入参阶段拒绝未知类型，避免后台误判为空结果 |
| 2026-06-21 | Codex | 扩展审核词典新增 / 编辑 `wordType` 枚举校验 | 后台新增或编辑审核词条时应在入参阶段拒绝未知类型，避免写入不可治理词条 |
| 2026-06-21 | Codex | 回填公开记录流与主动公开开关 | Phase 5 社区分享能力需要最小公开列表和权限边界，记录默认仍保持私有 |
| 2026-06-21 | Codex | 回填公开记录评论闭环 | Phase 5 评论点赞交付物需要先落地公开记录的最小评论能力，并验证私有记录不开放评论 |
| 2026-06-21 | Codex | 回填名称搜索查询变体兜底 | Phase 5 搜索优化需要提升 OCR / 手输分词场景的召回率，同时保持 All-in-PostgreSQL 低复杂度 |
| 2026-06-21 | Codex | 回填公开分享卡片点赞按钮 | Phase 5 评论点赞交付物需要让用户在首页公开分享区直接完成点赞并看到最新计数 |
| 2026-06-21 | Codex | 回填手机端纠错原因输入 | Phase 5 识别纠错闭环需要让用户提交可被后台核查的具体报错原因，而不是只提交固定文案 |
| 2026-06-21 | Codex | 回填搜索查询长度上限 | Phase 5 搜索优化需要限制超长模糊搜索请求进入数据库，降低高并发场景下的资源放大风险 |
| 2026-06-21 | Codex | 回填 Android 本地搜索长度拦截 | Phase 5 搜索优化需要在客户端提前拦截超长手输 / OCR 查询，减少无效网络请求和服务端压力 |
| 2026-06-21 | Codex | 回填 OCR 超长候选跳过 | Phase 5 搜索优化需要避免 OCR 首个长文本候选触发本地长度上限后中断后续短词组召回 |
| 2026-06-21 | Codex | 回填推荐切换状态重置 | Phase 5 记录页推荐切换需要避免上一条记录的提交成功、点赞、公开、备注和图片状态污染新条目 |
| 2026-06-21 | Codex | 回填记录备注长度上限 | Phase 5 稳定性优化需要限制记录创建备注体积，避免超长文本放大网络、存储和分享成本 |
| 2026-06-21 | Codex | 回填记录备注 UI 即时校验 | Phase 5 用户体验优化需要在记录页提前提示备注超长并阻止无效保存操作 |
| 2026-06-21 | Codex | 回填公开分享评论长度即时校验 | Phase 5 评论点赞能力需要限制公开评论体积，并在手机端提前阻止无效发布 |
| 2026-06-21 | Codex | 修复记录创建页底部不可达问题 | Phase 2 记录创建闭环要求手机端可滚动到底部并测试保存记录 |
| 2026-06-21 | Codex | 修复记录创建页图片保存与保存反馈 | Phase 2 记录创建闭环要求带图记录不能静默丢图，保存后必须给出用户可见反馈 |
# Audit Trail Addendum

| Date | Author | Scope | Reason |
| --- | --- | --- | --- |
| 2026-06-21 | Codex | Phase 2 record image upload/display increment | Mobile records can attach uploaded images and recent-record cards can display record photos |
| 2026-06-21 | Codex | Phase 5 public record feed increment | Add opt-in publication, public feed, and draft preservation of public visibility |

## Phase 2 Addendum: Record Images

- Record creation supports optional uploaded images by first calling `POST /api/upload/image`, then sending `images: [{ imageUrl, thumbnailUrl }]` to `POST /api/records`.
- Recent-record cards must prefer the record image thumbnail, then the record original image, then the food item cover image.
- This increment keeps offline draft media out of scope; text-only draft retry remains unchanged until a later Room migration.

## Phase 5 Addendum: Public Record Feed

- Record creation keeps `isPublic = false` by default and exposes a mobile switch for explicit user opt-in.
- `GET /api/records/public` powers the homepage public feed and must only return public, non-deleted records.
- Offline draft retry preserves the selected public/private state, but draft image retry remains out of scope until the later draft-media migration.

## Phase 5 Addendum: Public Record Comments

- Public feed cards can load latest comments from `GET /api/records/{recordId}/comments`.
- Signed anonymous users can submit a lightweight comment through `POST /api/records/{recordId}/comments`.
- Private or deleted records must not expose comments through the community endpoints.
- Public feed cards can call `POST /api/records/{recordId}/like` and refresh their displayed like count from the response.

## Phase 5 Addendum: Search Query Fallback

- Food search first uses the original query string.
- If the original spaced query misses, the server retries with a compacted no-space query.
- Results are de-duplicated by food item ID before being returned to the App.

## Phase 2 Addendum: Record Detail And Edit

- Homepage recent-record cards expose an `编辑记录` action for the current user's own records.
- The record edit page allows changing `rating`, `comment`, and `isPublic`.
- Existing record images are displayed read-only in this increment.
- Backend detail/update APIs enforce owner-only access and preserve existing record images.
- Increment tests must cover service/controller owner checks, Android repository PUT requests, edit-page feedback, APK build, ADB launch, and API connectivity.

| Date | Author | Scope | Reason |
| --- | --- | --- | --- |
| 2026-06-21 | Codex | Phase 2 record detail/edit increment | Complete the missing recent-record detail and owner edit loop |
| 2026-06-21 | Codex | Phase 2 record edit image replacement increment | Fix the edit flow so users can replace or remove record photos |
| 2026-06-21 | Codex | Phase 2 record image upload normalization | Mobile create/edit flows normalize selected gallery media to JPEG before upload to avoid server rejection for unsupported formats |

## Phase 2 Addendum: Record Edit Images

- Record edit supports selecting a new image from the device, uploading it through `POST /api/upload/image`, and saving the returned URL pair through `PUT /api/records/{recordId}`.
- Record edit supports removing all existing record images by saving `images: []`.
- Saving while a replacement image is still uploading must be blocked.
- Backend update replaces the complete image list for the record after owner validation.
- Record create and edit must normalize selected device media to `image/jpeg` before calling `POST /api/upload/image`, so HEIC/WEBP/PNG gallery formats do not fail server-side thumbnail generation.

## Local-First Repurchase Refactor Addendum (2026-11-29)

- Backend V11 migration adds `verdict`, `quick_tags`, `updated_at`, `idx_food_records_user_updated_at`, and `idx_food_items_search_blob_trgm`; `FoodRecordRepository` uses `@EntityGraph` to eliminate N+1 queries; `/uploads/**` sets 30-day immutable cache headers.
- Backend adds `GET /api/records/sync` and `POST /api/records/quick`, plus batch public comment summaries (`commentCount`, `latestComment`).
- Android upgrades Room to v3 (`cached_food_records`), restores cached anonymous `userId` immediately on launch for zero-blocking startup, configures Coil disk/memory caching, and refactors UI into 3 tabs (`零食本` / `发现` / `我的`) with 0ms local repurchase search, single-page `极速记一笔`, and `零食档案` history timeline.

| Date | Author | Scope | Reason |
| --- | --- | --- | --- |
| 2026-11-29 | Antigravity | Full-stack Local-First repurchase lookup & 5-second quick record refactor | Solve slow startup/search, home screen clutter, and multi-step manual entry friction |

## main 生产部署验证（2026-11-29）

- 部署代码：`57bbcc2`（包含 `b2d16fe`）；JAR SHA-256：`347630e4012cff16d61d08380ff637d28f520a5fdd041482bf4b7f76aa4e1b64`。沿用宝塔 `server-0` 项目、8080 端口及 `-Xms96m -Xmx384m`。
- 部署前、停服后及部署后数据库快照，以及旧 JAR、配置、图片和校验记录保存在服务器 `/www/backup/snk-before-main-20261129-1930`。数据库备份已实际恢复至独立副本，并用新 JAR 完成 Flyway V11、Hibernate 校验、健康与身份接口演练；试运行进程已停止，演练数据库保留供审计。
- 经用户明确授权，核对手机 DataStore 安装标识与数据库唯一匿名身份后，将密码账号的 4 条记录转入当前手机匿名用户。保留记录 ID、原有内容、图片关联和删除状态；其中 1 条原本已逻辑删除，未恢复为可见记录。
- 旧 Flyway 历史完整移入 `snk_legacy_20261129` schema，公共历史表保留 V1–V10 后由 main 执行 V11；未删除旧历史，也未批量改写食物分类或审核状态。该 schema 同时保留迁移前业务表快照。回滚必须先停服并保全上线后的新数据，不能直接换回旧 JAR。
- 最终逐条比较：原 21 条记录均存在，除授权的用户归属及 V11 新增字段外原有内容无差异；9 条记录图片关联与 18 个食物条目保持不变；备份中的 16 个存储文件与线上文件哈希全部一致。
- 迁移的 4 条记录关联的 8 个原图/缩略图地址全部可访问。另有 5 条更早的历史图片引用对应的 10 个文件在部署前备份中已经不存在，V11 验收时仍无法访问（补图结果见下文 V12 生产发布验收）；保留其引用，不以其他图片替代。旧分支遗留的 `none` 分类同样保留。
- 公网验证：健康 `UP`，匿名身份、名称搜索、历史同步正常；后台 HTML 为 main 的 31486 字节，后台 API 缺 token 返回 401；可用图片返回 30 天 immutable 缓存头。
- 华为真机验证：重新连接匿名身份后同步 4 条有效历史记录；首页、发现、我的、档案时间轴和迁入图片正常；无命中搜索及清空恢复正常。通过“极速记一笔”创建私有测试记录，公网确认入库后在 App 删除，增量同步正确返回删除标记；测试记录保留逻辑删除状态，未修改原历史记录。AndroidRuntime 未发现崩溃输出；未进行精确的搜索延迟基准测量。
- 本地服务端构建及重新执行测试通过：148 项，0 失败，2 项 Testcontainers 迁移测试跳过；真实 PostgreSQL 恢复副本演练补充验证了此次生产迁移路径。

### 变更记录

| 日期 | 修改人 | 变更范围 | 原因 |
| --- | --- | --- | --- |
| 2026-11-29 | Codex | 记录 main 部署、身份迁移、数据库恢复演练、数据保全与公网/真机验证结果 | 落实用户授权的保留历史数据部署，明确历史缺图及验证边界 |

## Phase 5 Repurchase Pro 8 项增强能力（V12，2026-11-29）

- **后端 V12**：新增 `V12__repurchase_pro_features.sql`（扩展 `wishlist` verdict 与 `users.recovery_code` 唯一索引）；新增用户级重复零食合并 `POST /api/records/merge-food`、换机迁移码生成与恢复 `POST /api/auth/recovery-code` / `POST /api/auth/recover`；`GET /api/foods/barcode/{code}?userId=` 支持命中创建者自己的待审核条目；记录同步返回 `foodBarcode`。
- **Android 端 8 项功能全量落地**：
  1. 录入页 0ms 防重名提示 + 详情页「合并重复」迁移历史记录；
  2. 点击任意零食照片全屏双指缩放查看 + 单条记录最多 3 张实拍图；
  3. 离线中文首字母/拼音 0ms 搜索（`PinyinSearchHelper`）+ 首页「最近 / 高分 / 常买」排序切换；
  4. 零等待后台静默传图 + 离线新建全新零食（本地乐观插入 + `DraftSyncWorker` 后台传图补传）；
  5. 「想买 / 种草」第 4 态（首页筛选胶囊 + 详情页一键转评价）；
  6. 纯端侧 CameraX + ML Kit 条码扫一扫（本地 0ms 弹超市决策卡，未命中查云端或带码极速建档）；
  7. 换机迁移码（生成/复制/恢复）+ Markdown 本地清单导出；
  8. 档案页价格历史比价汇总（历史最低价 + 购买地 + 均价 + 时间轴「历史最低」标签）。

### V12 生产发布验收（2026-11-29）

- 版本 `c3c1d47` 上线后，Flyway 已执行至 V12，公网健康探针返回 `200 / UP`。逐项比对切换前后的摘要，23 条历史记录、9 个记录图片关联及账号归属均一致。
- 从旧存储补齐记录 11、12、13、14、17 的原图和缩略图后，9 个图片关联的全部 18 个原地址均返回 `200`，逐个下载校验与磁盘文件一致。切换前和补图后的数据库及媒体备份均已归档，并附校验清单。
- 华为真机全量同步返回 `200`。Room 中当前匿名账户有 4 条有效记录（17、19、20、21），4 条记录的原图均已在手机上全屏打开并目视确认。

### 变更记录

| 日期 | 修改人 | 变更范围 | 原因 |
| --- | --- | --- | --- |
| 2026-11-29 | Antigravity | 落地 Phase 5 Repurchase Pro 8 项全栈增强功能（V12 后端 + Room v4 Android + 自动化测试） | 响应用户全量优化需求，覆盖超市扫码秒查、防重名合并、零等待传图、拼音搜索、想买清单、多图缩放、价格比价与换机备份 |
| 2026-11-29 | Codex | 补记 V12 生产发布、历史图片补齐和华为真机验收 | 跟进 V11 验收时的历史缺图，核对上线后的记录归属、媒体完整性和手机同步结果 |
