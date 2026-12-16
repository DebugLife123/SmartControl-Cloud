# 第七阶段验收：运营分析与 AI 扩展

**验收日期：** 2026-12-16  
**实现分支：** `codex/phase-07-insights`  
**Flyway 最终版本：** V17

## 功能验收

| 模块 | 交付内容 | 验收结果 |
|---|---|---|
| 统一运营查询 | 质量、缺陷和设备维修统计共用筛选、组织范围解析和查询服务；支持日期、车间、工序、批次维度 | 通过。页面和 Excel 使用相同查询结果；结果行数受限 |
| 日报 | 按业务日、班组和报表类型归档；唯一键与重复请求幂等 | 通过。同班组同日重复生成不产生重复归档，主管可补生成 |
| Excel | EasyExcel 导出批次质量、缺陷分布和维修统计，记录导出审计 | 通过。跨车间导出返回 404。样例见[导出文件](operations-2026-12-15.xlsx) |
| Redis | 查询缓存键包含用户、授权范围和筛选条件，并设置 TTL；缓存异常回源数据库 | 通过。停止 Redis 后查询仍成功，见[live-check.json](live-check.json) |
| 相似维修案例 | 仅返回授权范围内、同型号及告警类型、主管确认过的案例；记录采纳/忽略反馈 | 通过。跨车间案例返回 404；反馈不会覆盖维修单真实诊断。页面明示“相似案例参考，不是诊断结论” |
| 受限自然语言报表 | 固定意图映射至受控只读查询；只读数据库账号、超时、结果行数限制、审计 | 通过。支持首次合格率、最终合格率和不良数等固定意图；不接受任意 SQL。未支持问题返回 400，跨范围查询返回 404 |
| 监控与压测 | Actuator/Prometheus 指标、Grafana 运营看板、固定 k6 脚本 | 通过。Grafana 载入 11 个面板。k6 业务 checks 通过；原始结果的 `http_req_failed` 全部记为失败且阈值未通过，因此不能据此宣称 HTTP 错误率为零 |
| 数据升级恢复 | 从 V8 备份恢复至隔离数据库，再迁移至当前应用版本 | 通过。关键数据恢复前后均为工单 2、质检 11、告警 2、维修单 2、手册片段 3；V17 readiness 为 UP。详见[upgrade.txt](upgrade.txt) |

## 验收证据

- [实时功能检查 JSON](live-check.json)：Redis 故障回源、越权导出与案例查询、固定意图拒绝、Grafana 面板数。
- [日报结果样例](daily-sample.json)：首次合格率 90%、最终合格率 100%、返工 1。
- [运营分析页面截图](insights.png)和[工序执行流程截图](workflow.png)。
- [未启用缓存的 k6 结果](k6-cache-false.json)与[启用缓存的 k6 结果](k6-cache-true.json)。文件已剔除登录令牌；性能结果只用于本地演示环境观察，不外推生产容量。
- [Excel 导出样例](operations-2026-12-15.xlsx)。

## 自动化验证

最终 Maven `clean verify`：25 tests，0 failures，0 errors；JaCoCo 报告生成并执行关键类覆盖率门槛。前端 `npm run build` 成功。Compose 演示环境包含 PostgreSQL、MQTT、RocketMQ NameServer/Broker、Redis、API、Web，以及通过 `observability` profile 启用的 Prometheus/Grafana。

## 限制说明

自然语言报表通过有限意图模板实现，不是任意 NL2SQL；AI/相似案例均为辅助信息，不替代主管或维修人员判断。k6 的 `http_req_failed` 字段与业务 checks 的观测不一致，报告保留该异常，后续应先修正负载脚本的响应判定并重新测量，再给出请求错误率或容量结论。