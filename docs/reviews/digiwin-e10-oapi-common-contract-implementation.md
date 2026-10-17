# 鼎捷 E10 OAPI 公共操作契约实现

> 后续契约更新：Gateway已改为直接返回成功业务数据，旧外层包装已删除；本报告保留当时审查证据，当前API以[Gateway报告第11节](digiwin-e10-oapi-gateway-implementation.md#11-2026-10-17-追加sdk直接返回成功业务数据并清理旧分层)、README和Skill为准。
日期：2026-10-17。项目：lixin-common-capability；模块：lixin-common-capability-digiwin-e10。

## 1. 范围与结论

本轮依据Phase 3.1要求及用户随后提供的成功/失败响应，抽取公共Query参数、Query结果、Operation结果及逐项错误。没有新增具体业务API或业务字段DTO，没有向ERP发送请求。

公共HTTP和业务分层是用户另行明确确认的Gateway行为，见[Gateway报告第9节](digiwin-e10-oapi-gateway-implementation.md#9-2026-10-17-追加http外层与业务内层)。通用execute仍保持原有异常策略，公共结果模型可以从正常响应或异常getResponse读取，不依赖HTTP重放。

最初核对prompt时，四个公共模型尚未实现，可变E10QueryRequest及品号专用视图不能代替这些模型；用户明确要求先抽取公共部分后，本次补齐。已有18组Gateway和品号DTO保留，本轮不新增具体接口或探测业务写入。

## 2. 模型与字段

全部公共类型位于`com.lixin.capability.digiwin.e10`：

| 类型 | 职责与约束 |
| --- | --- |
| E10QueryParameter | 不可变对象；Builder配置，JsonProperty映射page_size/page_no/is_get_schema/is_get_count/conditions/orders；toParameterNode只返回内层参数的独立副本 |
| E10QueryResult | from(E10Response)显式提取rows，cnt可缺失；保留完整parameter与原响应，不转换业务字段 |
| E10OperationResult | from(E10Response)提取result.success/error；成功项保持原始JSON，错误列表完整结构化，保留result/parameter额外字段 |
| E10ItemError | 每项保留message/data/stack和未知字段；data不建模，保留全部嵌套JSON |
| E10ContractSupport | 包内安全验证/异常转换；不是公开API，不触发HTTP |

QueryParameter的本地默认策略为20条、第1页、两个false、空conditions/orders。它不是官方必填或上限，页长可覆盖，只本地验证pageSize/pageNo正数。Java null条件/排序不接受，明确JSON null可用NullNode；设置、构造、读出均复制。Builder可变且不承诺线程安全，构造后的参数可并发复用。不推定操作符或业务过滤规则，不发送queryProjectID。

原有E10QueryRequest仍是无自动默认填充的可变Gateway请求；本次新增不可变参数作为独立协议入口，没有改变原Request的默认策略或重写通用Client。

## 3. HTTP成功、执行成功与逐项成功

用户失败样例的公共结构是HTTP响应内的 `std_data.execution + parameter.result`。code=0但success为空、error非空，得到：

```text
外层HTTP：仅有实际HTTP状态时判断2xx
内层业务：ExecutionStatus.SUCCESS
          ItemStatus.ALL_FAILED
          E10OperationResult.isSuccess() == false
```

code=0只证明整体执行成功，不证明每项数据处理成功。OperationResult不重新定义状态，直接使用底座权威ExecutionStatus/ItemStatus；只有整体SUCCESS且逐项ALL_SUCCESS才判操作成功。非零execution即使存在success也不能提升成功；混合success/error完整保留为PARTIAL_SUCCESS。

## 4. 解析边界

- QueryResult显式要求parameter对象和rows数组。rows缺失/null/错误类型均抛PROTOCOL，但固定本地cause消息分别指出missing/null/array，异常原response中的节点仍可直接区分。空数组合法。
- cnt返回原始JsonNode，MissingNode、NullNode、值分别保留，不补0，不擅定所有服务的数量类型。未知parameter字段完整保留。
- OperationResult显式要求result对象；result缺失/null/数组等不是本解析器接受的操作形态，抛PROTOCOL保留原响应。通用Client仍接受其他未知parameter形态，不被迫要求rows或result。
- success/error接受缺失、null或数组；getSuccess/getErrorNode保留原节点。getErrors仅error数组存在时Optional有值，包括合法空数组；缺失/null时不伪造数组，两者由getErrorNode区分。
- 两空数组、无分类项等保持原ItemStatus.UNKNOWN，不伪造成功；这类结构可供OperationResult检查，不能因为解析完成就判业务成功。
- 每个error项必须为对象；已观察的message/stack允许字符串、缺失或null，其他类型明确报PROTOCOL并保留完整原响应，不强转或截取未知结构。错误列表全部保留，不只看第一项；data接受任意JSON，不假设包含docNo或工单字段。
- E10ItemError的所有字段通过JsonNode副本读取，原始错误通过getSource保留；错误额外字段不丢弃。message/data/stack可能敏感，默认toString不输出这些值，未增加任何日志；服务端.NET堆栈只作为远端字符串，不构造Java异常堆栈。
- 所有解析器只处理内存快照，无HTTP/数据库/Redis/Token调用，不更改原始execution状态、HTTP状态或Client资源行为。

## 5. 与旧API和分层Gateway集成

```java
E10QueryParameter query = E10QueryParameter.builder().pageSize(20).pageNo(1).build();
E10Response response = client.execute(serviceName, query.toParameterNode());
E10QueryResult queryResult = E10QueryResult.from(response);

// 操作类响应已知时，可从Gateway分层结果提取：
if (gatewayResponse.isHttpSuccess()) {
    E10OperationResult operation = E10OperationResult.from(gatewayResponse.getTransportResponse());
    boolean businessSuccess = operation.isSuccess();
}
// 严格execute发生业务失败时，直接对exception.getResponse()调用同一from；不能重发HTTP来取得失败结果。
```

通用 `execute(String, JsonNode)`、原E10Response/Execution/Exception及状态枚举源码均未修改。本轮公共模型为增量API，无Client破坏性变化。

**单独说明：** 此前用户确认的Gateway分层返回确实改变Gateway抛错行为，不能称为完全无行为变化；HTTP_STATUS/EXECUTION/RESULT_ERROR现在正常返回，网络/超时/JSON/协议错误仍抛异常。两种调用口径的区别已在README、Skill及Gateway报告明确说明。

## 6. 真实结构衍生Fixture

`src/test/resources/e10/query-success-redacted.json`来自用户本轮成功查询附件，仅保留第一行，非空字符串、数值、Token和业务标识均替换；保留字段和已见JSON类型。

`operation-failure-redacted.json`按用户粘贴的工厂无效响应转录。保留公共结构、message及data的wo_detail/wo_product_info/wo_demand_info嵌套数组、字符串数字、布尔字符串和占位日期；Token与完整.NET堆栈替换为固定脱敏标记。不是写入模板，业务字段只存在于测试JSON，未写进公共DTO。

Fixture说明见同目录README。不包含真实员工、账套、单据编号、凭据或完整服务端堆栈，不把Fixture验证等同于ERP验收。

## 7. 与Phase 3.1 prompt逐项对照

| 要求 | 本次结果 |
| --- | --- |
| 不可变QueryParameter、snake_case、可配置分页、原始条件排序 | 已实现与测试；本地默认/校验明确区别于官方规范 |
| QueryResult rows/cnt/未知字段、缺失/null/类型错误与防御性复制 | 已实现；cnt保持原始节点，不能声称通用数字类型已确认 |
| OperationResult从正常/异常响应解析、不覆盖状态、不丢批量项 | 已实现；从真实本地HTTP产生的E10Exception.getResponse解析失败Fixture |
| ItemError保留message/data/stack、额外字段和敏感边界 | 已实现；未知文本形状明确拒绝，原始响应仍保留 |
| 至少一份真实响应衍生脱敏Fixture | 两份，均记录来源/脱敏范围 |
| 不重写Client、不实现具体业务API | 未修改通用Client；已有Gateway/品号DTO保留，本轮没有新增具体接口 |
| HTTP与业务分层 | 这是用户额外确认的Gateway行为，prompt本身没有完整规定；与严格execute并存，需保留文档中的区别 |
| 真实协议状态 | prompt的Phase2失败历史需补充后续Java品号Query成功事实，不能仍理解成Java从未成功；其他接口未验收 |

建议后续沿用该prompt时将“禁止具体API”明确成“本轮不新增，保留已有Gateway和DTO”，并补充分层Gateway与严格execute的两种返回策略。否则执行者可能误删已有能力或误改Client异常语义。

## 8. 修改清单与验证

本公共契约增量：

- 新增E10QueryParameter.java、E10QueryResult.java、E10OperationResult.java、E10ItemError.java、包内E10ContractSupport.java。
- 新增E10CommonContractTest.java；新增上述两个JSON Fixture及其README。
- README与`skills/digiwin-e10-client-usage-skill.md`新增公共契约、默认值/校验、解析边界和使用方式；AGENTS第17节同步公共契约范围。
- 新增本报告，保留既有Gateway报告时间线；Gateway报告第9节另记录此前分层响应改动。

Java环境实测Corretto 1.8.0_504，Maven离线，E10_IT_ENABLED=false、WXPUSHER_REAL_TEST=false；不选择真实IT。公共契约专项11项通过，验证默认与自定义参数、不可变复制、查询缺失/错误结构、操作四种状态、exception.getResponse、脱敏嵌套数据、全部错误项和敏感toString。合同测试少于50次回环HTTP请求，每次整体网络时限3秒，全部关闭Client/Server。

最终验证如下（Maven命令均增加`-Dsurefire.forkedProcessTimeoutInSeconds=90`限制测试进程预算）：

| 命令/检查 | 结果 |
| --- | --- |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test` | 137/137，零失败/错误/跳过 |
| `mvn -o clean test` | Reactor BUILD SUCCESS，344/344，零失败/错误/跳过 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am package` | 通过，模块137项测试再次通过 |
| `python3 scripts/generate-e10-gateways.py --check` | 18组/1022方法与catalog一致 |
| `git diff --check`及源码尾随空白检查 | 通过 |
| JAR检查 | 261个class均major52；包含公共模型，不含测试类或测试Fixture |
| Fixture检查 | JSON合法、token_id为脱敏标记，不含32位十六进制Token或UUID业务值 |

未访问真实ERP、Base-MES或数据库，未增加Starter、依赖、重试或业务状态编排；本线程未执行提交、推送或发布命令，保护共享工作区已有变更。

## 9. 验证边界与结论

尚未确认：所有服务是否采用Query/Operation结构；cnt的跨服务类型与分页语义；message/stack在其他版本中的表示；所有具体data业务字段、必填、枚举、写入幂等及权限。未知parameter仍可直接从底座读取，不强制进入本解析器。

**GO：仅限本轮公共契约抽取、错误/未知信息保留、脱敏Fixture及Java 8离线验收。** 不代表具体业务接口或ERP写入可用。已停止在公共抽取，尚未开始具体业务接口探测。

回滚仅删除本公共契约新增源码/测试/Fixture及对应文档增量，不删除原Gateway、Client或用户已有改动；无数据迁移和部署。
