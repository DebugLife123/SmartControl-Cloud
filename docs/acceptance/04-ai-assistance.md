# 第四阶段验收记录

## 2026-12-16 · 双库与 DeepSeek 复测

在独立 MySQL 测试库和 PostgreSQL 测试 schema 运行 `KnowledgeLiveIT`，使用本地 BGE（512 维）和云端 `deepseek-flash`。5 道题均符合预期：A 型滤网、A 型探头、B 型循环泵分别引用 `A-COOL`、`A-SENSOR`、`B-COOL`；未收录型号在本地拦截，餐补问题返回无依据。该结果仅覆盖[本次题集](phase-04/deepseek-results.json)。

## 2026-12-15 · 历史验收

2026-12-15 使用维修账号 `repair.a` 登录本地管理台，打开 `MT-002`，询问风扇滤网积尘的排查方法。在 Edge 中展开 `A-COOL v1.0 §2.1`，页面显示风冷测试台的原文。实际原因和处理措施由维修员填写。

![维修单中展开手册章节](phase-04/ticket-advice.png)

## 验收结果

| 用例 | 输入及结果 | 验证方式 |
|---|---|---|
| 4.1 已知型号 | A 型滤网和探头问题分别命中 `A-COOL`、`A-SENSOR` | 真实模型评测，滤网题另经浏览器核对 |
| 4.2 易混型号与缺少依据 | B 型温度告警命中 `B-COOL`。未知型号与餐补问题均返回 `NO_EVIDENCE` | 真实模型评测 |
| 4.3 重复导入与降级 | 重新创建导入器后索引仍有 3 条。嵌入服务抛出异常时接口返回 `UNAVAILABLE`，同一维修员随后提交记录，工单进入待复核 | PostgreSQL 集成测试，模型异常由替身注入 |
| 4.4 车间隔离 | B 车间账号查询 A 车间维修单返回 404，嵌入及生成模型的调用次数均为零 | 接口集成测试 |

## 评测与复现

`mvn test` 通过 15 个测试，前端生产构建通过。另行运行 `mvn "-Dtest=KnowledgeLiveIT" test`，在独立 PostgreSQL schema 使用本地 BGE 和配置的 `gpt-5.6-sol` 完成 5 道预设题，5 项结果符合预期。评测集中有 3 道引用题及 2 道无依据题。

- [题目与预期](../../knowledge/evaluation/questions.json)
- [逐题实际结果](phase-04/live-results.json)
- [模拟手册原文](../../backend/src/main/resources/knowledge/manuals.json)

Spring AI 调用本机中文 BGE 量化模型生成 512 维向量，按设备型号、告警码和嵌入模型限定检索范围，pgvector 按余弦距离排序。聊天服务收到问题及候选段落，从中选择支持答案的章节，后端取出章节原文形成建议和引用。每个维修单请求均先校验用户的车间范围。
