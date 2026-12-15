# 第五阶段验收 · 2026-12-15

发布内容包括按车间过滤的质量看板、交互式 OpenAPI 文档、前后端镜像、完整 Compose 环境和 GitHub Actions。功能及端到端脚本版本为 `077c62a`。

| 编号 | 实际操作与结果 | 状态 |
|---|---|---|
| 5.1 | 使用新项目 `scc-release5`、新数据卷，设置 `DB_PORT=55433`、`MQTT_PORT=11884`，执行 `docker compose up -d --build --wait`。PostgreSQL、MQTT、API、Web 均健康。Flyway 载入初始数据，计划员、维修员、主管、B 车间质检员登录成功。| 通过 |
| 5.2 | `BATCH-A-001` 初检 9/10，`SN-A-010` 初检失败、复检通过。MQTT 模拟产生 2 单，第一单进入待复核时仍计为 2，主管通过后为 1。B 车间只能看到本车间统计。 | 通过 |
| 5.3 | Maven `clean verify` 共 18 项通过，无失败、错误或跳过。Vite 生产构建成功。Chrome 打开 Swagger UI，加载 18 个接口操作。另逐项验证看板两张图表、90% 数字和批次下钻。权限、幂等和状态冲突由集成测试覆盖。 | 通过 |
| 5.4 | 运行 `python simulator/verify_release.py --project scc-release5`，在服务就绪后以实际登录、HTTP、MQTT、BGE 和聊天模型走完整条业务链。自动演练用时 3.8 秒，引用 `A-COOL` v1.0 第 2.1 节。人工演示按五分钟脚本讲解。 | 通过 |
| 5.5 | GitHub Actions `Verify release` 在 `077c62a` 上运行完成，结论 `success`，测试使用模型替身。[远端运行及可下载的测试报告](https://github.com/DebugLife123/SmartControl-Cloud/actions/runs/49509187239)。 | 通过 |

## 一个实际修复

对版本 0 的草稿发起下发请求，只传 `state=RELEASED` 和幂等键，原接口返回 200。Java 原始类型 `int` 将缺失的版本反序列化为 0，使请求意外满足版本条件。回归用例首次运行得到 `expected: <400> but was: <200>`。提交 `55bdb96` 改为可空 `Integer` 并显式校验。`ProductionQualityTest.missingVersionMustNotReleaseDraft` 核对修复后响应 400、工单仍为草稿。

[测试输出摘要](phase-05/maven-summary.txt) · [实际浏览器截图](phase-05/dashboard.png) · [五分钟演示](../demo.md) · [部署与角色](../../README.md)
