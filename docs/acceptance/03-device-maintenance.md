# 第三阶段验收记录

2026-12-15 使用 Compose 中的 Mosquitto 2、PostgreSQL 16、Java 17 和 Edge 进行了验收。模拟器以 MQTT QoS 1 发布至 `factory/1/devices/A01/telemetry`。设备读数使用带时区的模拟时间，操作历史使用实际处理时间，页面统一显示北京时间。

| 用例 | 实测结果 |
|---|---|
| 3.1 连续超限 | 先执行 `burst`。A01 的 10 条 75°C 新读数对应 1 条活动告警、1 张待接维修单，`sample_count=10`。 |
| 3.2 重复与迟到 | 执行 `replay`，原事件再次发送后计数仍为 10。旧序号的 68°C 读数被标记为迟到，AL-001 保持活动。 |
| 3.3 恢复与再超限 | `recover` 在模拟时间 09:18 发布 70°C，AL-001 恢复。`again` 在 09:45 发布 76°C，AL-002 和 MT-002 创建。两张维修单初始状态均为待接单。 |
| 3.4 提交与复核 | 浏览器以 `repair.a` 接 MT-001 并提交，以 `supervisor.a` 退回，再由维修员补充和主管批准。关闭后历史含创建、接单、两次提交、退回和批准。集成测试验证维修员自审得到 403，重复接单返回 409，B 车间读取详情返回 404。 |
| 3.5 事务回滚 | 在独立 PostgreSQL 测试 schema 临时增加约束使派单写入失败，确认本事件与新告警均回滚。解除约束后两次投递原事件，最终查到唯一维修单。 |

质检员在 `SN-A-010` 履历以 A01 和 09:00–09:30 查询，仅得到 AL-001，点击查看告警可核对十条连续超限读数。维修详情分别显示设备恢复与维修复核关闭时间。

![维修单关闭与处理历史](phase-03/closed-ticket.png)

![质量追溯相关告警](phase-03/quality-context.png)

## 复现

从仓库根目录运行 `docker compose up -d --wait`。依照 README 启动前后端，等后端输出 `Subscribed to device telemetry`。在新数据库上依次运行以下命令，每步后均可在「设备告警」中点击查询，在「维修工单」中点击刷新。

```powershell
python simulator/replay.py --stage burst
python simulator/replay.py --stage replay
python simulator/replay.py --stage recover
python simulator/replay.py --stage again
```

相同 `--base` 产生相同事件号，重放全套输入可检验幂等。模拟阈值为 70°C，设备序号持久化在数据库中，时间窗口查询采用告警时段与所选时段的交集。Broker 以匿名模式绑定本机 `127.0.0.1:11883`，供本地模拟器使用。

在 `backend` 运行 `mvn test`。本次 13 个测试通过，包含 `MaintenanceTest` 的 4 个测试。测试使用独立 schema 并关闭测试进程的 MQTT 订阅。前端 `npm run build` 通过。
