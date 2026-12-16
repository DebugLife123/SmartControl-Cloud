# 智控云 · SmartControl Cloud

面向智能控制器制造的企业应用演示项目。已交付组织分层权限、生产工单与工序、质量追溯、设备告警与维修、维修知识助手、运营报表及观测能力。[项目功能与本地使用指南](docs/project-guide.md) · [第六阶段验收](docs/acceptance/06-manufacturing-core.md) · [第七阶段验收](docs/acceptance/07-insights/README.md) · [项目总验收报告](docs/acceptance/project-final-acceptance.md)


## 第五阶段 · 完整演示环境

安装 Docker Compose，在根目录复制 `.env.example` 为 `.env`，设置数据库密码、至少 32 字节的随机 JWT 密钥和演示账号密码。保留已有 `.env`。可选的 AI 配置见下文第四阶段。

```powershell
docker compose up -d --build --wait
docker compose ps
```

打开 [管理台](http://127.0.0.1:15178)，登录后进入「质量看板」。[接口文档](http://127.0.0.1:15178/swagger-ui/index.html) 支持登录后复制 JWT 到 Authorize。[五分钟演示](docs/demo.md) · [发布验收](docs/acceptance/05-release.md)。首次启动自动执行 Flyway V1–V8 和演示账号初始化，包含 `BATCH-A-001`、10 块板、11 条质检记录，Flyway 会从现有版本增量升级。维修单由模拟器生成。

| 账号 | 可演示的操作 |
|---|---|
| `planner.a` | A 车间创建与下发工单 |
| `quality.a`、`quality.b` | 对应车间质检与追溯 |
| `repair.a` | A 车间接单、查手册、提交 |
| `supervisor.a` | A 车间看板与维修复核 |
| `admin` | 跨 A、B 车间查看 |

在已有开发环境旁从空库演练，先在 PowerShell 设置一个未使用的项目名和端口，再执行上面的启动命令。同一终端运行模拟器。

```powershell
$env:COMPOSE_PROJECT_NAME = 'scc-rehearsal'
$env:WEB_PORT = '15179'
$env:DB_PORT = '55433'
$env:MQTT_PORT = '11884'
```

`user_workshop` 限定查询范围。生产工单关联单板，单板按序号关联历次质检，`batch_first_pass` 汇总初检。设备告警关联唯一维修单，维修动作逐条写入 `repair_history`。维修知识按型号和告警码检索。检测与维修记录用时间和工位辅助排查，实际原因由维修员确认。

容器通过 `EMBEDDING_URL` 连接 BGE（默认宿主机 `host.docker.internal:18119`）。Linux 部署须使用容器能访问的模型地址。聊天服务使用 `AI_BASE_URL`、`AI_MODEL`、`AI_API_KEY`。服务离线时助手显示暂不可用，仍可提交维修记录。匿名 MQTT Broker 及演示账号仅适用于本地演示。日报、Excel 导出、Redis 缓存、Grafana 和受限自然语言报表已在第七阶段交付；具体功能和限制见项目使用指南及验收报告。

项目代码与仓库内自编模拟手册、工单和检测样例使用 [MIT 许可证](LICENSE)。样例均为虚构场景。依赖包与另行下载的 BGE 模型沿用各自许可证。

## 本地开发（前后端热更新）

环境使用 JDK 17、Maven 3.9、Node 22 和 Docker Compose。在仓库根目录首次配置时，将 `.env.example` 复制为 `.env`，填写数据库密码、自定义的至少 32 字节 JWT 签名密钥、演示账号初始密码。已有 `.env` 时沿用当前配置。

```powershell
docker compose up -d --wait postgres mqtt
cd backend
mvn spring-boot:run
```

另开一个终端，从项目根目录启动管理台。

```powershell
cd frontend
npm ci
npm run dev
```

浏览器打开 `http://127.0.0.1:5178`。后端监听 `127.0.0.1:18081`，数据库映射到 `127.0.0.1:55432`。以 `quality.a` 或 `quality.b` 登录，密码取自首次建库时 `.env` 的 `DEMO_PASSWORD`。退出再切换账号可以检查两个车间的数据。应用重启保留已有账号与密码。

## 第二阶段演示

使用 `planner.a` 在「生产工单」创建草稿、下发并开工，使用 `quality.a` 在「质检录入」提交初检与复检，最后由计划员完工。使用 `supervisor.a` 打开「批次追溯」，查看 `BATCH-A-001` 的首次合格率，并在第 2 页打开 `SN-A-010` 的履历。账号密码沿用本地 `.env` 的 `DEMO_PASSWORD`。[验收结果与运行截图](docs/acceptance/02-production-quality.md)

## 第三阶段演示

运行 `docker compose up -d --wait postgres mqtt` 启动数据库和本地 MQTT Broker。后端完成订阅后，在项目根目录运行 `python simulator/replay.py --stage all`，即可在「设备告警」查看模拟测试台的超限和恢复过程。用 `repair.a` 接单并填写实际原因与处理措施，再用 `supervisor.a` 退回或关闭工单。用 `quality.a` 打开 `SN-A-010` 查看同工位告警。[验收记录、模拟器分步命令与截图](docs/acceptance/03-device-maintenance.md)

## 第四阶段演示

向量库使用 PostgreSQL 16 的 pgvector 镜像。新环境依照上方步骤启动。已有三期数据库的环境按下节迁移。在另一个终端从仓库根目录启动本地中文嵌入服务，初次下载的模型文件放在被 Git 忽略的 `.models` 目录中。

```powershell
cd knowledge/embedding
npm ci --ignore-scripts
./download-model.ps1
npm start
```

为启动后端的进程配置 `AI_BASE_URL`、`AI_API_KEY`、`AI_MODEL`，连接支持聊天补全接口的服务。也可写入本地 `.env`。嵌入服务监听 `127.0.0.1:18119`。用 `repair.a` 打开 `MT-002`，在「维修手册助手」输入「风扇滤网积尘和进风口堵塞应该怎么排查？」，展开引用核对原文章节。[四期验收记录与截图](docs/acceptance/04-ai-assistance.md)

### 从第三阶段数据库迁移

此工作区已完成迁移。其他使用三期 `db` 数据卷的工作区，应在更新前停止后端写入，使用旧 Compose 配置执行以下备份。将备份存放在仓库外，并确认 `pg_dump` 和复制均成功。

```powershell
docker compose exec -T postgres pg_dump -U smartcontrol -Fc -f /tmp/scc-before-vector.dump smartcontrol
docker compose cp postgres:/tmp/scc-before-vector.dump ../scc-before-vector.dump
```

更新到四期后，Compose 会连接新卷 `vector-db`。首次启动空库时，先执行以下恢复命令，再启动后端运行 Flyway V7。旧卷保留用于回退。

```powershell
docker compose up -d --wait postgres
docker compose cp ../scc-before-vector.dump postgres:/tmp/scc-before-vector.dump
docker compose exec -T postgres pg_restore --exit-on-error -U smartcontrol -d smartcontrol /tmp/scc-before-vector.dump
```

## 开发路线

阅读 [项目总纲与架构](agent.md) 了解项目定位、技术选型与跨模块规则。第六、七阶段已完成并验收；后续安全加固和运维扩展计划见[第六至第八阶段规划](docs/roadmap/06-08-completion-plan.md)。

1. [业务骨架与车间权限](docs/phases/01-foundation.md)
2. [生产工单与质量追溯](docs/phases/02-production-quality.md)
3. [设备告警与维修复核](docs/phases/03-device-maintenance.md)
4. [维修知识库与 AI 辅助](docs/phases/04-ai-assistance.md)
5. [质量报表与工程交付](docs/phases/05-release.md)
