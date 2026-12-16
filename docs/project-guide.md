# SmartControl-Cloud 项目介绍与使用指南

## 1. 项目是什么

SmartControl-Cloud（智控云）是一个面向智能控制器制造场景的数字化运营与 AI 运维演示平台。它用模拟设备、工单、质检及维修数据，串联生产执行、质量追溯、设备维护和运营分析流程，适合本地体验、学习和项目演示；不连接真实工厂控制设备，也不应直接作为生产系统部署。

## 2. 功能模块

| 模块 | 能做什么 | 从哪里进入 |
|---|---|---|
| 设备台账 | 查看授权范围内的测试设备、设备详情和状态 | 设备台账 |
| 组织与权限 | 平台管理员管理用户、角色及工厂/车间/班组授权；服务端按角色与组织范围共同校验 | 组织与授权（平台管理员可见） |
| 生产工单 | 计划员创建草稿、下发、开工和完工；工单操作支持版本检查、幂等及历史记录 | 生产工单 |
| 工艺路线与工序 | 路线以版本追加；工单下发后冻结工序快照；按顺序执行、暂停、待检、返工及完成 | 生产工单中的工序执行区 |
| 质检录入 | 质检员按单板 SN 录入初检/复检结果，失败时记录缺陷码并关联工序 | 质检录入 |
| 批次追溯 | 按批次查看首次/最终质量结果，并下钻到单板检测履历 | 批次追溯、质量看板 |
| 设备告警与维修 | MQTT 模拟遥测触发告警；Outbox/RocketMQ 异步派单；维修员填写处理过程，主管复核 | 设备告警、维修工单 |
| 维修知识助手与案例 | 检索维修手册并展示引用；查看主管确认的相似维修案例并反馈。仅作辅助参考 | 维修工单详情 |
| 运营分析 | 查看质量、缺陷和维修指标；按日期、车间、工序、批次筛选 | 运营分析 |
| 日报与 Excel | 查看或由主管补生成班组日报；导出质量、缺陷、维修工作簿 | 运营分析 |
| 受限自然语言报表 | 用“批次首次合格率”“最终合格率”“不良数”等固定问题查询只读统计 | 运营分析底部“自然语言查报表” |
| 可观测性 | Prometheus 采集应用指标，Grafana 展示运行面板 | Grafana 页面 |

自然语言查询是固定意图模板，不执行任意 SQL；相似案例和知识助手不替代人员判断。首次合格率与最终合格率分开统计，返工/复检不会覆盖首次记录。

## 3. 本机启动

### 环境要求

- Docker Desktop（Docker Compose v2）并已启动；
- 本仓库中的 `.env` 已配置；
- 当前配置端口未被其他程序占用。

首次使用时复制 `.env.example` 为 `.env`，分别设置 `MYSQL_PASSWORD`（业务库）、`MYSQL_ROOT_PASSWORD`（初始化管理凭据）、`DB_PASSWORD`（仅 PostgreSQL 向量库）、`JWT_SECRET`（至少 32 字节随机值）和 `DEMO_PASSWORD`。MySQL 保存业务数据，PostgreSQL 的 `knowledge` schema 保存 pgvector 手册索引。不要把 `.env` 分享或提交到 Git。已有 `.env` 或数据库卷时保留原配置和数据。

在仓库根目录 PowerShell 执行：

```powershell
docker compose --profile observability up -d --build --wait
docker compose --profile observability ps
```

`--build` 会构建 Web 和 API 镜像；首次运行需要下载依赖，时间取决于网络。正常运行时应看到 MySQL、PostgreSQL、MQTT、NameServer、RocketMQ Broker、Redis、API、Web、Prometheus 和 Grafana 服务处于运行/健康状态。若 Maven Central 下载失败，可先本地构建：

```powershell
# 构建本机产物（此处仅打包；测试环境见根 README）
mvn -f backend/pom.xml -DskipTests package
npm --prefix frontend ci
npm --prefix frontend run build
docker compose --profile observability -f compose.yaml -f compose.prebuilt.yaml up -d --build --wait
```

后一个命令使用 `backend/target/smartcontrol-service.jar` 与 `frontend/dist/` 作为本地镜像输入；需先确保这两个构建产物存在且为最新。若只需要日常使用 Web/API 和消息链路、不需要监控，可去掉 `--profile observability`。

### 访问地址

默认配置下：

- 管理台：<http://127.0.0.1:15178>
- OpenAPI/Swagger：<http://127.0.0.1:15178/swagger-ui/index.html>
- Grafana：<http://127.0.0.1:13000>（观测 profile）
- API readiness：<http://127.0.0.1:15178/health/ready>（经 Web 代理转发到 API）

如果端口使用了环境变量覆盖，请按 `.env` 中的 `WEB_PORT`、`GRAFANA_PORT` 修改访问地址。API 在 Compose 网络内部监听 8080，映射到本机 `127.0.0.1:18081`（`API_PORT`），MySQL 与 PostgreSQL 宿主机端口分别由 `MYSQL_PORT` 和 `DB_PORT` 控制。业务数据卷为 `business-db`，向量数据卷为 `knowledge-pgdata`；普通停止和重启会保留两个卷。MySQL 与 PostgreSQL 分别使用独立 Flyway 迁移。

### 演示账号

以下账号在首次初始化数据库时创建；**所有演示账号共用当时的 `DEMO_PASSWORD`**：

| 用户名 | 角色/范围 | 推荐用途 |
|---|---|---|
| `admin` | 平台管理员，演示数据范围 | 组织与授权、管理操作 |
| `plant.manager` | 工厂负责人 | 工厂授权范围及路线版本发布 |
| `planner.a` | A 车间计划员 | 创建和流转工单 |
| `lead.a` | A 班组班组长 | 查看班组工作范围 |
| `operator.a` | A 班组操作员 | 执行授权工序 |
| `quality.a`、`quality.b` | A/B 车间质检员 | 录入质检并对比车间隔离 |
| `repair.a` | A 车间维修员 | 接单、查看知识建议、提交维修 |
| `supervisor.a` | A 车间主管 | 复核、运营分析、生成日报 |

初始密码是数据库创建这些账号时读取的 `.env` `DEMO_PASSWORD`。账号已存在时，重启不会重置其密码；修改 `.env` 中密码不会自动改写已有账号。

## 4. 推荐演示流程

### A. 看板与数据范围

1. 用 `supervisor.a` 登录，在「质量看板」或「批次追溯」打开 `BATCH-A-001`；样例首检是 9/10，单板 `SN-A-010` 有初检失败和复检通过两条历史。
2. 退出后用 `quality.b` 登录，查看其 B 车间数据范围；尝试访问 A 车间数据应被拒绝，不能通过修改筛选条件越权。

### B. 工单到工序质检

1. 用 `planner.a` 在「生产工单」创建唯一工单号/批次号，选 A 车间、班组及路线，保存草稿后依次下发、开工。
2. 打开该工单的工序执行区域，用 `operator.a` 执行当前可执行工序。操作使用服务端状态机；不能跳过前置工序。
3. 工序到待检后，用 `quality.a` 在「质检录入」填写单板 SN、检测设备和结果。失败结果选择/填写缺陷码；复检通过后回到批次或单板履历核对首次结果仍保留。
4. 完成路线内所有工序后再由有权限的计划员完工。

### C. MQTT 告警到维修闭环

1. 确认本机 Python 可运行，在仓库根目录执行：

   ```powershell
   python simulator/replay.py --stage all
   ```

2. 用 `supervisor.a` 打开「设备告警」，再用 `repair.a` 进入「维修工单」，接单、填写真实原因与处理措施并提交复核。
3. 用 `supervisor.a` 完成复核，观察未关闭数量变化。告警由 MQTT 模拟数据触发，RocketMQ 消费具备幂等防重。
4. 若同一数据库卷再次产生模拟事件，使用更大的 `--base` 和更新的 `--start`，避免重放旧序号/时间。更多脚本细节见[设备维修验收说明](acceptance/03-device-maintenance.md)。

维修助手需先按 [DeepSeek 与 BGE 配置](../README.md#ai-维修助手) 启动嵌入服务并配置聊天模型。用 `repair.a` 打开 A01 温度告警对应的维修工单，询问滤网堵塞问题，展开手册引用；历史案例也在维修单详情中查看。

### D. 分析、日报和导出

1. 用 `supervisor.a` 打开「运营分析」，选择日期和授权车间，查询质量、缺陷、设备维修统计。
2. 使用“导出 Excel”下载工作簿；选择班组后可补生成日报并查看存档快照。
3. 在页面底部测试“批次首次合格率”“最终合格率”或“不良数”。这是受限只读意图，不是通用聊天或任意 SQL 控制台。


### E. Grafana

打开 Grafana 地址查看已配置的运营监控面板。此演示数据来自本机容器运行，不代表生产容量或 SLA 结论。

## 5. 常用维护命令

```powershell
# 查看服务状态与健康检查
docker compose --profile observability ps

# 查看 API 日志
docker compose logs --tail 200 api

# 跟踪服务日志
docker compose --profile observability logs -f api web mqtt broker

# 停止并保留数据库/消息数据卷
docker compose --profile observability down
```

`down` 会停止并移除 Compose 容器/网络，命名数据卷默认保留。不要在不备份的情况下使用 `down -v`，它会删除数据库及持久化数据。

## 6. 相关资料

- [五分钟演示脚本](demo.md)
- [第六阶段验收：制造核心与分层权限](acceptance/06-manufacturing-core.md)
- [第七阶段验收：运营分析与 AI 扩展](acceptance/07-insights/README.md)
- [完整项目验收报告](acceptance/project-final-acceptance.md)
- [架构和项目总纲](../agent.md)
