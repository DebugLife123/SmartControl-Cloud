# 智控云 SmartControl Cloud

面向智能控制器制造场景的全栈演示平台，以模拟数据串联组织权限、生产工单、工序执行、质量追溯、设备维修和运营分析。项目不连接真实工厂设备，不应直接用于生产环境。

## 功能

- 组织、角色、车间及班组范围授权，服务端执行越权校验。
- 生产工单、版本化工艺路线、工序状态机和操作历史。
- 单板质检、缺陷记录、批次首次/最终合格率和履历追溯。
- MQTT 遥测告警、RocketMQ 异步派单、维修记录与主管复核。
- 维修手册向量检索与引用、维修案例及反馈；由 DeepSeek 辅助选择有依据的手册章节。
- 质量/维修运营指标、班组日报、Excel 导出、受限自然语言报表。
- Prometheus 指标和 Grafana 运营面板（可选 profile）。

完整功能、演示流程与限制见[项目使用指南](docs/project-guide.md)、[五分钟演示](docs/demo.md)及[项目验收报告](docs/acceptance/project-final-acceptance.md)。

## 快速开始

### 环境

- Docker Desktop 和 Docker Compose v2；
- Windows PowerShell（以下命令使用 PowerShell）；
- 可用端口：Web `15178`、API `18081`、MySQL `53306`、PostgreSQL `55432`、MQTT `11883`。

首次启动前在仓库根目录创建 `.env`，填写独立密码和至少 32 字节的随机 JWT 密钥：

```powershell
if (!(Test-Path .env)) { Copy-Item .env.example .env }
```

修改 `.env` 中的 `MYSQL_PASSWORD`、`MYSQL_ROOT_PASSWORD`、`DB_PASSWORD`、`JWT_SECRET` 和 `DEMO_PASSWORD`。不要提交或分享 `.env`。已有 `.env` 和命名数据卷时，默认沿用而不重置。

启动完整演示环境：

```powershell
docker compose up -d --build --wait
docker compose ps
```

首次构建需要下载依赖。若容器内 Maven Central TLS 连接不可用，可使用 JDK 17、Maven 3.9 和 Node 22 在本机构建。以下命令只打包，测试步骤见文末：

```powershell
mvn -f backend/pom.xml -DskipTests package
npm --prefix frontend ci
npm --prefix frontend run build
docker compose -f compose.yaml -f compose.prebuilt.yaml up -d --build --wait
```

第二种方式使用 `backend/target/smartcontrol-service.jar` 和 `frontend/dist/`，应确保它们由当前源码构建。Web 管理台：<http://127.0.0.1:15178>；Swagger：<http://127.0.0.1:15178/swagger-ui/index.html>。

### 演示账号

首次初始化时创建以下账号，密码统一为 `.env` 中的 `DEMO_PASSWORD`：

| 账号 | 用途 |
|---|---|
| `admin` | 管理用户、角色和组织授权 |
| `plant.manager` | 工厂范围数据 |
| `lead.a` | A 班组数据 |
| `planner.a` | A 车间工单和工艺路线 |
| `operator.a` | A 车间工序执行 |
| `quality.a`、`quality.b` | 对应车间质检和追溯 |
| `repair.a` | A 车间维修处理和手册助手 |
| `supervisor.a` | A 车间分析、维修复核和日报 |

首次建库后，用 `quality.a` 在「批次追溯」查询 `BATCH-A-001`（10 块板、11 条质检），打开 `SN-A-010` 核对初检和复检。修改 `DEMO_PASSWORD` 不会重置已有账号。维修单可通过 MQTT 模拟器生成：

```powershell
python simulator/replay.py --stage all
```

## 数据库和服务

- **MySQL 8.4**：业务数据，使用 `backend/src/main/resources/db/mysql` 下的 Flyway 迁移。
- **PostgreSQL 16 + pgvector**：独立 `knowledge` schema 中的维修手册向量，使用 `db/vector` 迁移。
- **Redis、MQTT、RocketMQ**：缓存、设备遥测及异步派单。
- **Vue 3 管理台、Spring Boot API**：由 Compose 构建并在本机端口提供访问。

业务数据卷为 `business-db`，向量数据卷为 `knowledge-pgdata`。普通 `docker compose down` 保留卷。旧版 PostgreSQL 的业务数据不会自动导入 MySQL。若需保留旧数据，请先备份并单独迁移。

通过 [健康检查](http://127.0.0.1:15178/health/ready) 查看 API 及派单状态；`dispatch=DEGRADED` 时先检查 Broker 和积压事件。使用 `docker compose --profile observability up -d --wait` 启动监控后打开 [Grafana](http://127.0.0.1:13000)。使用预构建镜像时，继续带上两个 `-f` 参数。匿名 MQTT 和演示密码仅供本机使用。

## AI 维修助手

向量检索由本地 BGE 中文嵌入服务生成 512 维向量；聊天模型是可选项。启动嵌入服务：

```powershell
cd knowledge/embedding
npm ci --ignore-scripts
./download-model.ps1
npm start
```

从仓库根目录编辑本机 `.env`，三个变量一起设置，使用自己账号实际可用的模型 ID。原 `AI_*` 的 Compose 用户请迁移到以下项目专属名称，避免误用系统中其他项目的配置：

```dotenv
SCC_AI_BASE_URL=https://api.deepseek.com/v1
SCC_AI_MODEL=deepseek-flash
SCC_AI_API_KEY=填写自己的密钥
```

保持 BGE 终端运行。Compose 默认从 `host.docker.internal:18119` 访问它，本机 Java 默认走 `127.0.0.1:18119`；如需覆盖，使用 `EMBEDDING_URL`。修改配置后从根目录执行 `docker compose up -d --force-recreate --wait api web`，预构建模式沿用上文两份 Compose 文件。

用 `repair.a` 进入「维修工单」并打开 A01 温度告警，询问「风扇滤网积尘和进风口堵塞应该怎么排查？」。展开引用可核对 `A-COOL v1.0 §2.1`。若列表为空，先运行上面的模拟器。重复演示时增大 `--base` 并传入晚于上一批的 `--start`（带时区）。

服务端校验组织权限后，按型号、告警和嵌入模型筛选 pgvector 中的手册。发给 DeepSeek 的内容包括问题和候选手册片段，请勿输入敏感信息。模型选择章节编号，后端展示对应原文（`SUPPORTED`）；缺少依据时返回 `NO_EVIDENCE`，依赖故障时显示 `UNAVAILABLE`。实际原因和处理措施由维修员填写。运营分析中的自然语言查报表只用预定义只读模板，不调用聊天模型。

## 本地开发

推荐保留 Compose 的 API 和中间件，前端从根目录执行 `npm --prefix frontend ci`、`npm --prefix frontend run dev`。打开 [Vite 管理台](http://127.0.0.1:5178)，请求代理到本机 `18081`。修改后端后从根目录执行 `docker compose up -d --build --wait api web`，或重新打包并执行预构建命令。完整派单、只读报表和缓存依赖 Compose 内部网络及报表凭据卷。

## 验证与资料

前端：`npm --prefix frontend run lint` 和 `npm --prefix frontend run build`。后端需要 PostgreSQL/pgvector 及**独立测试 MySQL**（默认 53307，非业务库 53306）。以下 PowerShell 命令从根目录执行，临时容器需使用空闲端口，测试期间保留当前终端：

```powershell
docker compose up -d --wait postgres
$env:MYSQL_TEST_PASSWORD = [guid]::NewGuid().ToString('N')
$env:MYSQL_ROOT_PASSWORD = $env:MYSQL_TEST_PASSWORD
docker run -d --rm --name scc-verify-mysql -e MYSQL_ROOT_PASSWORD -e 'MYSQL_ROOT_HOST=%' -p 127.0.0.1:53307:3306 mysql:8.4
Remove-Item Env:MYSQL_ROOT_PASSWORD
# 等待以下命令返回 1 后再运行 Maven
docker exec scc-verify-mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -h 127.0.0.1 -uroot -N -e "SELECT 1"'
cd backend
mvn clean verify
# 可选：真实模型评测会调用付费接口，需要 BGE 和有效的聊天配置
mvn "-Dtest=KnowledgeLiveIT" test
cd ..
docker stop scc-verify-mysql
Remove-Item Env:MYSQL_TEST_PASSWORD
```

如 Windows 中文路径导致 JaCoCo 无法匹配类，可用 `subst` 将仓库映射到空闲盘符再执行。真实评测结果写入 `backend/target/knowledge-live.json`。参见 [DeepSeek 验收记录](docs/acceptance/04-ai-assistance.md)。

- [项目使用指南](docs/project-guide.md)
- [架构与开发约定](agent.md)
- [第六阶段：制造核心](docs/acceptance/06-manufacturing-core.md)
- [第七阶段：运营分析与 AI 扩展](docs/acceptance/07-insights/README.md)
- [完整验收报告](docs/acceptance/project-final-acceptance.md)

项目代码和仓库内自编示例采用 [MIT 许可证](LICENSE)。演示数据均为虚构内容；第三方依赖和模型遵循各自许可证。
