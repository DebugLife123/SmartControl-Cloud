# 第六阶段数据库、组织范围与状态流设计

## 兼容策略

新增 Flyway V9+，保留 V1–V8 和现有 A/B 账号、工单、质检、AI 手册数据。A/B 车间各新增两个班组；旧设备与工单回填至各自默认班组，已有 `user_workshop` 关系继续代表该车间全部班组，不在迁移时删除或收窄。新建纯班组账号只授予 `user_team`。平台管理员绑定工厂范围。授权查询通过 `user_authorized_team` 统一解析班组直授、兼容车间授予、工厂授予。查询层必须按团队 ID 过滤，不得仅校验前端传入的 workshopId。

## 新组织表

- `team(id, workshop_id, name)`，一个班组唯一归属一个车间。
- `user_factory(username, factory_id)`、`user_team(username, team_id)`；兼容保留 `user_workshop`。
- `device.team_id`、`production_order.team_id` 必须与原 `workshop_id` 对应；`inspection` 从工位继承组织。
- `app_user.enabled` 缺省 true；新增 `audit_event` 记录用户/角色/组织管理动作，密钥和密码不得落日志。

## 工序

路线与工序模板带 route version。草稿引用可选路线；首次 RELEASED 时复制路线及版本、工序顺序和名称到工单快照，之后模板修改不得影响既有订单。订单工序按顺序流转：`WAITING → RUNNING → WAITING_INSPECTION → COMPLETED`；RUNNING 可 PAUSE，PAUSED 可 RESUME，质检可 RETURN 为 REWORK，返工完成后回 WAITING_INSPECTION。状态、version、操作历史事务一致。顺序约束保证前置工序完成；工单 DONE 仅在全部工序 COMPLETED 后成立。每条命令使用幂等键和版本检查。

拖拽仅是上述命令的 UI 输入：只允许拖到状态机定义的下一可达状态，服务端重新校验。客户端不可以提交任意 from/to 并直接覆盖状态。

## 缺陷

缺陷字典有稳定 code、名称、严重级别和启用状态。新失败质检必须提交启用缺陷 code；旧 defect 文本保留用于迁移兼容和显示。初检、末检与缺陷统计从原始质检历史计算，不覆写首次结果。验收 fixture 的首检 9/10 仍为 90%。

## RocketMQ Outbox

告警事务写 `device_alarm` 与唯一 `outbox_event`（稳定 event_id、aggregate_id、payload、状态、尝试数、下次重试时间）；本阶段先不在 MQTT 回调事务内直接产生维修单。独立发布器领取有锁事件、发布消息后标记 SENT；存在“消息已送达但确认丢失”的重复投递窗口，消费者按 event_id / alarm_id 幂等，`repair_ticket.alarm_id UNIQUE` 是最后防线。超过有限重试进入 DEAD，管理员授权重放时写审计，并恢复为待发布；已派单事件重放为 no-op。事件保留用于审计，禁止无界日志 payload。

## 角色能力初稿

- `ADMIN`：工厂/车间/班组、用户、角色分配与审计，可跨授权工厂。
- `PLANT_MANAGER`：查询所授权工厂；管理/发布该厂工艺路线；不得赋权。
- `SUPERVISOR`：查询授权车间、工序复核/退回、维修复核。
- `TEAM_LEAD`：查看授权班组生产任务，执行获准的工序动作。
- `PLANNER`：创建和流转被授权组织的工单。
- `QUALITY`：授权范围内质检与缺陷录入/复核。
- `OPERATOR`：仅执行所分配班组的生产工序。
- `REPAIR`：沿用现有维修状态操作。

授权组合按“角色能力 AND 被授权组织范围”判定。工厂/车间/班组不代表隐式角色，且反之亦然。管理用户的 API 只允许 ADMIN，禁止自我提权，账户停用应立即拒绝新 JWT 请求。

## 回滚与部署

- 生产容器的 RocketMQ 配置不可用时，Outbox 持久化保留待发事件，指标和 readiness 显示 broker degraded；不得丢弃告警。测试 profile 使用 producer stub，不要求外部模型或 RocketMQ。
- V9+ 只向前；回滚应用时保留新增表和列。禁止在旧版应用运行期间删除 schema。恢复演练以五期备份恢复后再迁移验证。
- Compose 新增 Broker/name server 与健康检查；本地端口绑定 localhost，CI 使用测试 profile 的 producer double。
