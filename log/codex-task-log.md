### 2026-06-08 00:00 - WxPusher topic 发送能力收口

- 原始目标：在 `lixin-common-capability-wxpusher-spring-boot-starter` 中支持按 Topic 发送 WxPusher 消息，并保持 UID 推送不受影响。
- 本轮轮次：WxPusher starter 多轮收口后的 topic 验收补充。
- 上一轮做法：已完成官方 SDK provider、公共 `WxPusherService`、结果对象、README / Skill 与 Maven 验收，并清理手写 HTTP 遗留。
- 用户反馈 / 否定点：需要明确按 Topic 发送能力，并补默认不触发真实发送的集成测试入口；不得接 MES 或业务状态。
- 本轮调整方向：不重复实现已有 `sendToTopic`，仅补 `WxPusherRealSendIT` 的 topic 真实发送测试入口，依赖 `WXPUSHER_REAL_TEST_TOPIC` 环境变量。
- 涉及文件：`lixin-common-capability-wxpusher-spring-boot-starter/src/test/java/com/lixin/capability/wxpusher/integration/WxPusherRealSendIT.java`，`log/codex-task-log.md`。
- 沿用内容：继续沿用 `WxPusherService.sendToTopic`、内部 SDK `Message.setTopicIds`、`WxPusherSendResult`、现有配置前缀和业务边界。
- 回滚 / 放弃内容：不新增业务模块调用、不新增数据库表、不新增队列 / 重试 / 回调，不暴露 SDK 类型。
- 当前状态：topic 公共接口和内部 SDK 映射已存在，本轮补齐 topic 真实发送测试入口后待 Maven 验证。
- 后续注意：MES 接入时只注入 `WxPusherService`，推送结果不得作为调拨或待办状态流转依据。
