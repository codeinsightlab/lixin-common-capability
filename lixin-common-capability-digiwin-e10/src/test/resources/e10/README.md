# 脱敏协议 Fixture（2026-10-17）

- query-success-redacted.json：来自用户本轮附件的真实成功查询结构，仅保留第一行；非空字符串、数值、token_id和业务标识均替换，字段及已见JSON类型保留。不是新的ERP调用结果。
- operation-failure-redacted.json：按用户粘贴的execution=0但工厂无效的失败响应转录，保留message/data及三个嵌套数组的字段、字符串数字、布尔字符串和占位日期；token_id与完整.NET堆栈替换为固定脱敏标记。
- 两份Fixture只证明公共结构提取与信息保留。error.data不是合法写入模板，不据此推定业务必填、字段全集或接口可用性。
- 不包含真实员工、账套、单据编号、凭据或完整服务端堆栈。只用于本地测试，禁止发送到ERP。
