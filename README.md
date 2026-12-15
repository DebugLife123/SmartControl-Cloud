# 智控云 · SmartControl Cloud

面向智能控制器制造的企业应用演示项目。当前已交付按车间隔离的设备台账、生产工单、质检录入、批次追溯、设备告警和维修复核。[验收记录与账号权限](docs/acceptance/01-foundation.md) · [UI 原型](docs/design/phase-01/README.md)

## 本地运行

环境使用 JDK 17、Maven 3.9、Node 22 和 Docker Compose。在仓库根目录首次配置时，将 `.env.example` 复制为 `.env`，填写数据库密码、自定义的至少 32 字节 JWT 签名密钥、演示账号初始密码。已有 `.env` 时沿用当前配置。

```powershell
docker compose up -d --wait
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

运行 `docker compose up -d --wait` 启动数据库和本地 MQTT Broker。后端完成订阅后，在项目根目录运行 `python simulator/replay.py --stage all`，即可在「设备告警」查看模拟测试台的超限和恢复过程。用 `repair.a` 接单并填写实际原因与处理措施，再用 `supervisor.a` 退回或关闭工单。用 `quality.a` 打开 `SN-A-010` 查看同工位告警。[验收记录、模拟器分步命令与截图](docs/acceptance/03-device-maintenance.md)

## 开发路线

阅读 [项目总纲与架构](agent.md)，了解六个业务模块、首版范围、技术选型和跨模块规则。按顺序实施五个阶段，每份规划包含工时、开发任务、验收样例和扩展边界。

1. [业务骨架与车间权限](docs/phases/01-foundation.md)
2. [生产工单与质量追溯](docs/phases/02-production-quality.md)
3. [设备告警与维修复核](docs/phases/03-device-maintenance.md)
4. [维修知识库与 AI 辅助](docs/phases/04-ai-assistance.md)
5. [质量报表与工程交付](docs/phases/05-release.md)
