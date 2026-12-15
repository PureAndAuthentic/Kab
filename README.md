# Kab

项目平台演示网址：[http://123.57.21.28/](http://123.57.21.28/)（仅测试：12.15-12.17）

具身智能多模态数据标注平台。核心想解决两件事：标注数据版本可追溯，以及用消融实验量化数据质量对模型指标的实际贡献。

![status](https://img.shields.io/badge/status-demo%20%2F%203--hour%20timebox-yellow)
![AI-generated](https://img.shields.io/badge/AI--generated-90%25-lightgrey)
![tech-stack](https://img.shields.io/badge/JDK%2017%20%2B%20Spring%20Boot%203.3%20%2B%20Vue3-blue)

当前版本是 3 小时时间盒内完成的简化演示版，只保证「版本控制 + 消融实验」端到端可跑通。其余模块简化、mock 或砍掉，详见下文。完整设计文档在 `docs/` 下。

## 目录

- [这个项目解决什么问题](#这个项目解决什么问题)
- [怎么解决](#怎么解决)
- [演示路径](#演示路径)
- [实现程度：真实 / 简化 / Mock / 砍掉](#实现程度真实--简化--mock--砍掉)
- [技术栈](#技术栈)
- [快速启动](#快速启动)
- [验收标准](#验收标准)
- [明确不做的事](#明确不做的事)
- [关于 AI 生成](#关于-ai-生成)
- [参考](#参考)

## 这个项目解决什么问题

做具身智能数据建设，绕不开几个老问题：

- **数据底数不清**：一个数据集里到底有多少有效帧、多少场景、标定版本是哪个，说不清楚。
- **治理规则不一致**：标签树、模板字段、切分策略各家一套，跨数据集对不齐。
- **专业标注难度大**：2D 视频、3D 点云、IMU、雷达多模态混在一起，标注器不好做。
- **质量评价和模型训练脱节**：标完就交付，这批数据对模型涨点到底有没有用、有多大用，没人说得清。

落到一线，就是两句话：**标了的信不过，标好的算不清**。前者是质量不可追溯，后者是贡献不可量化。这两件事不解决，高质量数据集的规模化建设就只能靠堆人力。

> 上述问题引自《人工智能高质量数据集建设指南（2026年）》，平台的设计目标就是对着这几条来的。

## 怎么解决

### 1. 版本控制：让每一版数据都能追溯

平台把数据、模型、提示词都当成版本化制品来管，一共 5 类。每版数据绑定当时的模板版本、标定版本、切分策略和 Episode 列表，是不可变快照。标注、审核、质检动作写全量快照到 `annotation_history`，可以按时间回溯到某一帧的某一版标注。

> "这批数据是怎么来的、谁改过、改了什么"，都有账可查。

**演示版范围**：只保留了 DatasetVersion（A/B）、ModelVersion（C/D）、PromptVersion（E）的创建 / 列表 / 详情，以及血缘 DAG 查询。annotation_history 快照写入在演示版中是 mock。

### 2. 消融实验：量化数据对模型的贡献

`Experiment` 是平台里的一等实体，绑定 dataset_version × model_version × prompt_version 的矩阵组合，跑完之后落 6 类预设指标（2D/3D mAP、ID Switch、OKS、mIoU、属性准确率）。同一消融组下的实验可以拉出矩阵对比表，哪一版数据、哪个模型、哪套提示词对指标的贡献一目了然。

> "标好的算不清" 这一条，靠的就是这个。

**演示版范围**：实验同步生成、直接置 COMPARED，不接 MQ；指标用确定性函数 mock 生成（保证矩阵有差异、bestFlags 可计算）。

### 3. 回流标注：把评估结论变成下一轮数据

关键指标跌破阈值时，平台产生预警记录，由质检员或负责人确认后，选择回流模式（整集 / 切片 / 按类别）生成回流 Task 批次，走标准流程，产出新的 B 类数据集版本。

```mermaid
flowchart LR
    A["导入快照<br/>DatasetVersion-A"] --> B["标注切片<br/>DatasetVersion-B"]
    B --> C["Experiment<br/>矩阵消融"]
    M["ModelVersion<br/>C / D"] --> C
    P["PromptVersion<br/>E"] --> C
    C --> D{"指标达标?"}
    D -->|否| R["回流标注<br/>FULL / SLICE / BY_CATEGORY"]
    R --> B
    D -->|是| E["发布 / 交付"]
```

**演示版范围**：回流完整状态机砍掉。只保留 reflow_trace 表结构和 `GET /api/v1/reflows/trace/{expId}` 溯源链读取，不实现真实回流触发。

## 演示路径

从启动到看到矩阵对比，10 步以内：

```bash
# 1. 启动（Docker Compose 或本地 mvn）
cd deploy && docker compose up -d
# 或：cd kab-server && mvn spring-boot:run

# 2. 服务就绪后，初始化种子数据（或启动时自动初始化，看配置）
curl -X POST http://localhost:8080/api/v1/demo/seed

# 3. 查统一版本列表
curl 'http://localhost:8080/api/v1/versions?type=DATASET'

# 4. 查三个版本的详情（各取一个 id）
curl http://localhost:8080/api/v1/dataset-versions/1
curl http://localhost:8080/api/v1/model-versions/1
curl http://localhost:8080/api/v1/prompt-versions/1

# 5. 创建矩阵实验（2 数据集 × 2 模型 × 1 提示词 = 4 条）
curl -X POST http://localhost:8080/api/v1/experiments \
  -H 'Content-Type: application/json' \
  -d '{"datasetVersionIds":[1,2],"modelVersionIds":[1,2],"promptVersionIds":[1],"ablationGroup":"demo"}'

# 6. 查实验列表
curl 'http://localhost:8080/api/v1/experiments?ablationGroup=demo'

# 7. 查单条实验详情（含 metrics）
curl http://localhost:8080/api/v1/experiments/1

# 8. 查矩阵对比（含 bestFlags）
curl 'http://localhost:8080/api/v1/experiments/matrix?ablationGroup=demo'

# 9. 查血缘 DAG（节点 + 边）
curl http://localhost:8080/api/v1/versions/trace

# 10. 可选：打开最小演示页
open http://localhost:8080/demo.html
```

演示页 `demo.html` 是单个 HTML + 原生 fetch，三步展示：版本列表 → 创建实验 → 矩阵对比。不引入前端框架。

## 实现程度：真实 / 简化 / Mock / 砍掉

> 这是 README 最重要的部分，不把 mock 说成真实实现。

### 真实实现

| 项 | 说明 |
| --- | --- |
| POST/GET /api/v1/dataset-versions | 创建、列表、详情，版本号自增 v{M}.{m} |
| POST/GET /api/v1/model-versions | 同上，含 framework / sha256 / hyperparams 字段 |
| POST/GET /api/v1/prompt-versions | 同上，含提示词全文 |
| GET /api/v1/versions | 统一列表，支持 type 过滤（DATASET / MODEL / PROMPT） |
| POST /api/v1/experiments | 接收三维 ID 数组，笛卡尔积生成矩阵实验记录，同步置 COMPARED |
| GET /api/v1/experiments | 列表，支持 ablationGroup 过滤 |
| GET /api/v1/experiments/{id} | 详情，含 metrics_json |
| GET /api/v1/experiments/matrix | 矩阵对比，返回 columns + rows + bestFlags，ID Switch 越小越优，其余越大越优 |
| GET /api/v1/versions/trace | 血缘 DAG，返回 nodes + edges，覆盖 DATA_DERIVED / MODEL_TRAINED / PROMPT_APPLIED 三类边 |
| 种子数据初始化 | POST /api/v1/demo/seed，2 个数据集版本 + 2 个模型版本 + 1 个提示词版本 + 1 组矩阵实验（≥4 条），可重复执行 |
| demo.html 最小演示页 | 版本列表 → 创建实验 → 矩阵对比三步 |

### 简化实现

| 项 | 简化方式 | 影响 |
| --- | --- | --- |
| 认证与项目 | 固定单用户 / 单项目上下文，最简 JWT 或直接放行 | 不做多租户隔离演示 |
| 实验状态流转 | 创建即 COMPARED，不接 MQ、不调推理 | 状态机只剩起止两态 |
| 指标生成 | 确定性函数：map2d = 0.70 + 0.03\*seed，idSwitch = 0.20 - 0.01\*seed 等 | 矩阵有差异、可算 bestFlags，但不是真实模型评测 |
| 血缘边 | 只在创建实验时写三类边 | 无 ABLATION_COMPARED / REFLOW_GENERATED 边 |
| 版本号 | v{M}.{m} 简单自增，冲突加后缀 | 不实现语义化 + 实验标记的完整命名 |
| 数据集 / Episode | 只保留实验引用所需最小字段 | 不做完整导入管道 |

### Mock 项

| 项 | Mock 方式 | 影响 |
| --- | --- | --- |
| annotation_history 快照 | 不写真实快照 | 版本可追溯是设计能力，演示版未落地 |
| 预签名 URL | 返回假 URL 字符串 | 不接真实对象存储 |
| M4 任务分发 | 若已有代码保留可编译；抢单 / 租约 / 心跳返回固定成功或内存状态 | 不做并发演示 |
| M5 / M6 / M7 | 接口占位或最简实现 | 不影响版本 / 实验演示 |
| 回流触发 | 不实现 | 只留 reflow_trace 表结构和溯源读取 |

### 砍掉

| 项 | 原因 |
| --- | --- |
| Redis 锁、DB CAS 抢单、4h 租约、心跳、task_exclusion 过滤 | 非演示路径 |
| MQ 异步管道、导入 6 阶段、导出异步任务、下载审计 | 非演示路径 |
| 审核 / 质检乐观锁、绩效落库、回流完整状态机 | 非演示路径 |
| 完整 OpenAPI 注解、全量错误码、限流、幂等键 | 非演示路径 |
| 10 页原型前端、Three.js 血缘图、工作台标注交互 | 非演示路径 |

## 技术栈

| 层 | 选型 |
| --- | --- |
| 后端框架 | Spring Boot 3.3.x + Spring Security + JWT，JDK 17 |
| 持久层 | MyBatis-Plus |
| 数据库 | MySQL（InnoDB，UTC 存储，无物理外键） |
| 缓存 | Redis（演示版仅启动依赖，未深度使用） |
| 消息队列 | RabbitMQ（演示版未接） |
| 对象存储 | RustFS（S3 兼容服务端，演示版预签名返回假 URL） |
| 前端 | Vue 3 + TypeScript + Vite + Pinia + Element Plus（仅管理端骨架） |
| 3D 渲染 | 裸 Three.js（演示版未实现） |
| 部署 | Docker Compose 单机 5 容器（app / MySQL / Redis / RabbitMQ / RustFS），4C8G+ |

### 关于对象存储选 RustFS

这一项值得单独提一句，因为它不是拍脑袋换的。

> MinIO 开源版自 2025-10-16 起被官方归档停更：停止安全维护、不受理漏洞报告、二进制分发关闭（dl.min.io 全路径返回 410 Gone）。继续用 MinIO 意味着从部署那一天起就在用不再修安全漏洞的存储服务。

客户端仍用 MinIO Java SDK 8.5.x——它本身是通用 S3 客户端，能对接任意 S3 兼容端点。服务端换成 RustFS（S3 兼容实现），应用侧接口层不变。

## 快速启动

### 前置条件

- JDK 17
- Maven 3.8+
- Docker & Docker Compose（或本地已有 MySQL / Redis）

### 方式一：Docker Compose

```bash
cd deploy
cp .env.example .env
docker compose up -d
# 等待 5 容器就绪（约 30s），访问 http://localhost:8080/demo.html
```

### 方式二：本地运行

```bash
# 1. 启动依赖（MySQL / Redis，可只用 Docker 起这两个）
docker compose -f deploy/docker-compose.deps.yml up -d

# 2. 启动后端
cd kab-server
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# 3. 初始化种子数据
curl -X POST http://localhost:8080/api/v1/demo/seed
```

### 环境变量

全部外部化，关键项：

| 变量 | 说明 |
| --- | --- |
| MYSQL_HOST / MYSQL_PORT / MYSQL_USER / MYSQL_PASSWORD | MySQL 连接 |
| REDIS_HOST / REDIS_PORT / REDIS_PASSWORD | Redis 连接 |
| RUSTFS_ENDPOINT / RUSTFS_ACCESS_KEY / RUSTFS_SECRET_KEY | 对象存储 |
| RABBITMQ_HOST / RABBITMQ_PORT | MQ（演示版可留空） |
| JWT_SECRET | JWT 签名密钥 |

## 验收标准

演示版自检清单：

- ☑ 服务可启动，demo.html 可访问
- ☑ 能创建并查询 dataset / model / prompt 三类版本
- ☑ GET /versions 能按 type 返回统一列表
- ☑ GET /versions/trace 返回至少包含「数据集版本→实验」「模型版本→实验」的 nodes / edges
- ☑ POST /experiments 能生成 ≥4 条矩阵实验
- ☑ GET /experiments/matrix 返回 columns、rows、metrics、bestFlags，且 bestFlags 方向正确
- ☑ 种子数据可一键初始化，演示路径可重复执行

> 上表为演示版目标验收项，实际完成情况见仓库 docs/demo-report.md（如存在）。

## 明确不做的事

README 里说清楚边界，比列一堆功能更有用。

- 不做实时推送：没有 SSE/WebSocket
- 不做模板存量迁移：模板发新版不影响历史数据
- 不做多人协同标注：一任务一人
- 不做场景级 / 模板级看板下钻：首期看板只到项目维度
- 不做点云精细分割交互：首期只支持基础多面体 / 点集
- 不做关键点完整骨架编辑
- 不做超大团队支持：单机 4C8G 起

以上为完整产品的边界。3 小时演示版在上述基础上进一步砍掉了所有非「版本控制 + 消融实验」路径的功能，见 [实现程度](#实现程度真实--简化--mock--砍掉) 一节。

## 关于 AI 生成

坦白说，这个项目 90% 的内容是 AI 写的（Claude Code）。

目的不是做一个能直接上生产的系统，而是花最少的成本验证一件事：版本控制 + 消融实验这套思路，在具身智能数据标注场景里到底值不值得投入。

3 小时时间盒演示版是把这件事再推进一步：用最低成本验证"这件事能不能讲清楚、能不能跑起来"。所以你会看到：

- 完整设计文档在 docs/ 下，写得比较细
- 演示版代码只覆盖版本控制 + 消融实验最小闭环
- 大量 mock 和简化，在代码注释和本文档中明确标注

> 如果你是来找一个能直接用的开源标注平台的，这个项目可能不是你要的。如果你是来评估"数据版本化 + 消融实验"这个方向靠不靠谱的，欢迎看看设计文档、跑跑演示、提提意见。

## 参考

- 《人工智能高质量数据集建设指南（2026年）》

---

README 最后更新：2026-12-14

*本回答由 AI 生成，内容仅供参考，请仔细甄别*

*项目由 AI 生成，内容仅供参考，请仔细甄别*
