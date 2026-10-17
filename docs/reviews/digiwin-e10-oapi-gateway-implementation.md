# 鼎捷 E10 OAPI 分层 Gateway 实现与验证

日期：2026-10-17。范围：依据用户授权提供全部 catalog Gateway，优先 OAPI_MO；按最新要求保留 `group → type → operation` 层级。

版本说明：第1—8节保留最初Gateway与MO测试的历史记录；本日后续用户确认的分层响应返回语义以第9节为准。

## 1. 结论与证据边界

- **源码事实：** 18 个分组入口、211 个服务类型 Gateway、1022 个操作。OAPI_MO 有 11 个类型、68 个操作，先完成其分层合同测试后再生成其余分组。
- **本地测试事实：** 全部操作经回环 HTTP Server 核对目录归属、固定服务名、请求字段别名与唯一公共信封。使用合成数据和 fixture 身份，本轮没有访问真实 ERP。
- **源资料限制：** 根目录 CSV/JSON 提供分组、类型、操作、服务名、中文描述、顶层参数 name/alias/default；没有完整参数类型、必填规则、嵌套 datas/data_keys 或响应 schema。
- **已有真实证据：** 品号 Query 有用户提供的成功响应及[历史只读联调记录](digiwin-e10-oapi-live-read-verification.md)。本轮仅据此提取 52 个行字段及观察类型，不保存业务值、身份或 Token。
- **未完成的字段建模：** MO 等未取得响应资料的操作返回公共响应并保留完整 parameter，不能宣称所有业务 Request/Response 已类型化或所有接口已通过 ERP 验收。

## 2. API 层级与调用链

```java
OapiMoGateway gateway = new OapiMoGateway(client);
E10GatewayResponse orders = gateway.mo().query(queryRequest);
E10GatewayResponse receipts = gateway.moReceipt().query(queryRequest);
// 其他入口：gateway.mo().read(keysRequest)
// gateway.issueReceipt().confirm(keysRequest)
// 这里只说明 API；本轮没有执行真实 ERP 业务操作。
```

调用链：`gateway/OapiMoGateway` → `gateway/mo/MoGateway` 等类型 → 操作方法 → `E10Gateway` 参数映射 → 原 `E10OapiClient.execute` → 公共 HTTP/认证/解析。

Gateway 不改变 endpoint、认证、错误规则或资源所有权。OAPI_MO 是目录分组，不是 digi-service.id/ip 的默认值。

| MO 服务类型 | Java 子入口 | 操作数 |
| --- | --- | ---: |
| OAPI_MO_MO | `mo()` | 8 |
| OAPI_MO_MO_CHANGE | `moChange()` | 6 |
| OAPI_MO_MO_RECEIPT | `moReceipt()` | 7 |
| OAPI_MO_SF_DATA_COLLECT | `sfDataCollect()` | 6 |
| OAPI_MO_ISSUE_RECEIPT | `issueReceipt()` | 8 |
| OAPI_MO_MATERIAL_SHIFT | `materialShift()` | 6 |
| OAPI_MO_MO_RECEIPT_REQUISTION | `moReceiptRequistion()` | 6 |
| OAPI_MO_ISSUE_RECEIPT_REQ | `issueReceiptReq()` | 8 |
| OAPI_MO_MO_RECEIPT_TO_ISSUE | `moReceiptToIssue()` | 5 |
| OAPI_MO_MO_SPLIT | `moSplit()` | 2 |
| OAPI_MO_MFG_QC_RESULT | `mfgQcResult()` | 6 |

操作名按 catalog 转小写首字母，例如 Query→query、DisConfirm→disConfirm。Void 因 Java 关键字改为 voidOperation；原始操作与服务名保留在函数注释及注解中。类型名保留目录拼写，例如 Requistion。

此前开发中的平铺 Gateway 未发布，本轮替换为三级结构；既有通用 execute、响应和异常 API 保持兼容。

## 3. 参数、响应与错误

- `request.E10BaseRequest` 集中公共参数；`E10QueryRequest`、`E10DataKeysRequest`、`E10DataRequest` 对应目录的三种顶层参数集合。目标操作不允许的非空字段在发送前抛 INVALID_REQUEST/NOT_SENT，不静默丢弃。
- Java 字段使用驼峰，显式 `@JsonProperty` 映射 page_size、page_no、is_get_schema、is_get_count、data_keys；queryProjectID/dataExchangeProjectID 保持外部大小写。
- 不注入目录默认值、不猜业务必填。Java null 省略字段，JsonNode NullNode 显式发送 null；无嵌套 schema 的字段保持 JsonNode。
- Request 可变，调用取快照时不得并发修改；JsonNode 设置/读出防御性复制。Gateway 子对象只读，可共享 Client；生命周期由调用方管理。
- `E10GatewayResponse` 代理原始 E10Response，保留 HTTP、原 execution、两个状态维度、完整 parameter、rawResponse、correlationId。底座失败原样抛 E10Exception，不返回 null/false 或假成功。
- 只有 `OapiImGateway.item().query` 返回 `E10ItemQueryResponse`，包含只读 `List<E10Item>`。已见 52 个字段检查 JSON 类型；未证实必填的字段允许缺失/null。日期和枚举保持字符串，整数为 BigInteger。外部 `proudct_life_cycle_name`、`sys_MainId` 别名原样保留。完整行由 getSource 防御性复制，未知 parameter 仍完整可读。
- rows 必须是数组，每行必须为对象；已知字段类型错误抛 PROTOCOL/RESPONSE_RECEIVED 并保留原响应，不伪造空列表。异常内原始响应的状态描述底座 execution/result，不能用该状态覆盖 Gateway 的 PROTOCOL 错误。
- HTTP 错误优先、整体失败与逐项部分成功、超时 UNKNOWN、超限 abort、正常连接复用均沿用未修改的底座。Gateway 不重试、不翻页，不新增 Token、Spring、数据库或业务状态能力。

## 4. 可重复生成与验证

`scripts/generate-e10-gateways.py` 要求 Python 3.9+，只使用标准库，无 HTTP 或 Maven 自动执行钩子。CSV/JSON 必须逐项一致；重复服务名、未知参数集合或 alias 变化会停止生成。注释与注解保留 catalog 来源。

```bash
python3 scripts/generate-e10-gateways.py
python3 scripts/generate-e10-gateways.py --check
python3 scripts/generate-e10-gateways.py --group OAPI_MO --check
```

生成结果覆盖 AM、AP、AR、BM、BPM、CMS、CNNM、CP、CST、EP、EQT、GL、IM、MO、PO、QM、SD、SF，共 18 组。修改源证据/生成器后重新生成，不手改生成输出。

全部 Maven 验证使用 Java 8 Corretto；E10_IT_ENABLED=false、WXPUSHER_REAL_TEST=false，不选择真实 IT。`-o` 仅禁止依赖下载；回环测试的固定目的地与不选择真实 IT 才是本次没有访问第三方的依据。

| 检查 | 实际命令/结果 |
| --- | --- |
| MO 优先专项 | `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test -Dtest=E10GatewayCatalogTest,E10GatewayRequestTest -Dsurefire.failIfNoSpecifiedTests=false -De10.catalog.group=OAPI_MO -Dsurefire.forkedProcessTimeoutInSeconds=90`：通过，11 类型/68 操作 |
| 全 Gateway 专项 | 同上，选择 `E10GatewayCatalogTest,E10GatewayRequestTest,E10GatewayResponseTest`，不指定 group：12 个测试通过，其中目录合同覆盖 1022 次回环调用 |
| E10 全部测试 | `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test -Dsurefire.forkedProcessTimeoutInSeconds=90`：109/109 通过 |
| Reactor | `mvn -o -q clean test -Dsurefire.forkedProcessTimeoutInSeconds=90`：316/316 通过，零失败/错误/跳过 |
| 独立模块 package | `mvn -o -q -pl lixin-common-capability-digiwin-e10 package -Dsurefire.forkedProcessTimeoutInSeconds=90`：通过，模块 109 项测试再次通过 |
| 生成一致性 | `python3 scripts/generate-e10-gateways.py --check`：18 组/1022 方法与源资料一致 |
| 运行时依赖 | `mvn -o -pl lixin-common-capability-digiwin-e10 dependency:tree -Dscope=runtime`：BUILD SUCCESS；仅HttpClient/HttpCore、Commons Codec、Jackson、SLF4J及JCL桥接，无Spring/数据库/Redis依赖，依赖未增加 |
| Java 8 字节码 | target/classes共252个class的major version均为52 |
| Diff与新增文件 | `git diff --check`通过；新增生成文件额外逐行检查无尾随空白 |

`E10GatewayCatalogTest` 限定最多 1022 次调用、16 个工作线程、60 秒集合等待预算，并关闭 Client/Server/Executor。逐接口断言固定服务名、类型归属、方法请求类型、参数别名和值及信封。它不验证 ERP 对业务字段的接受性。

`E10GatewayRequestTest` 验证别名、无默认填充、显式 null、JSON 复制、跨形状拒绝和共享 Client 生命周期。`E10GatewayResponseTest` 验证全部已见字段类型/别名、未知字段保留、畸形响应拒绝、execution=0/-1 混合结果保留以及 HTTP 错误分类不变。

## 5. 修改文件清单与同步

- 新增 main Java 共 239 个：`E10Gateway.java`；`gateway/E10OapiOperation.java`、`E10OapiType.java`；18 个 `gateway/Oapi*Gateway.java`；按分组子包组织的 211 个类型 Gateway；`request/` 下 4 个请求类；`response/` 下 E10GatewayResponse、E10ItemQueryResponse、E10Item。
- 新增测试：E10GatewayCatalogTest、E10GatewayRequestTest、E10GatewayResponseTest。
- 新增工具：`scripts/generate-e10-gateways.py`、`scripts/e10-item-response-fields.json`，后者只有字段/类型及来源，没有业务值。
- 模块 `pom.xml` 只修改 description，依赖与坐标未变。
- README 更新 E10 能力表、范围与三级调用章节；`skills/digiwin-e10-client-usage-skill.md` 同步 API、字段映射、响应限制和工具命令；AGENTS 第 17 节同步用户本轮授权范围，保留错误、安全、资源和业务边界规则。
- 新增本报告：记录层级、字段证据、验证和剩余边界；不覆盖历史协议审查、底座实现或只读联调结论。

原 Client/认证/响应/异常源码、两份 catalog、原有真实 IT 未修改。其他 Skill/质量报告的已有共享工作区改动不属于本轮编辑。未修改业务系统代码或 ktg-mes，未暂存、提交、发布、打 tag 或操作数据库。

## 6. 遗留风险与官方资料需求

1. MO 及其他接口的响应、datas/data_keys、条件/排序 schema、必填/枚举/数值范围、分页/cnt/返回单号尚待逐接口取得资料后建模。
2. 不同环境的身份、分组授权、service.id/ip 配置需确认；目录分组不能代替网关配置。
3. 除历史品号 Query 外，服务与写操作未真实验收；创建/审核的重复调用风险、幂等与超时后核对仍由业务项目负责。本轮模拟写操作不代表真实写入成功。
4. 已见字段在其他版本/租户中的类型、日期时区、null/缺失变体仍需确认；不匹配时类型视图明确报错，不静默转换。

验收范围为目录路由、已知字段映射和本地合同；全部业务模型及真实 ERP 验收尚未完成。

## 7. 回滚

只撤销第 5 节文件的本轮增量，保留工作区已有修改，不做全局 reset。无数据迁移、部署或外部副作用。移除新增目录/测试/工具后，通用 execute 仍按原方式工作。

## 8. 2026-10-17 追加：MO 调用链测试

用户要求确认实现范围并增加 MO 链路验证。范围结论不变：catalog 的 1022 个网关操作入口全部实现；嵌套业务请求/响应模型未全部完成，MO 尚无完整响应 schema，不能称为所有业务接口已真实验收。

本次只新增 `lixin-common-capability-digiwin-e10/src/test/java/com/lixin/capability/digiwin/e10/E10MoGatewayChainTest.java` 并追加本节；未修改业务代码、生产源码、配置或依赖，保留已有工作区修改。README 外部用法不变；本次不影响 Skill，无需更新。

新增 8 个测试，使用真实 Client 和回环 HTTP Server：

| 场景 | 验证内容 |
| --- | --- |
| 工单创建→读取→审核 | `mo()` 三个真实网关入口，调用方从模拟响应提取不透明键再传入下一步，服务名及请求形状正确 |
| 生产入库单创建→读取→审核 | `moReceipt()` 三个入口保持生产入库单路由，无工单/领退料串线 |
| 领退料单创建→审核 | `issueReceipt()` 路由、UTF-8 中文、引号转义及显式 null 保留 |
| 工单查询 | page_size 等别名、原始 parameter 与未知字段、原文和关联标识保留，只有一次请求、不自动翻页 |
| 创建部分失败 | execution=0/-1/未知码的三组混合 success/error 响应，整体状态分别 SUCCESS/FAILURE/UNKNOWN，逐项均为 PARTIAL_SUCCESS；异常保留完整结果，没有重试或隐式后续调用 |
| 审核 HTTP 503 | 非 JSON 正文不覆盖 HTTP_STATUS，保留 HTTP 码及原文，未重试 |
| 创建结果畸形 | result 为数组时抛 PROTOCOL，ItemStatus.UNKNOWN，未误判成功 |
| 创建超时→后续查询 | 服务端完整接收创建后阻塞响应，客户端返回 TIMEOUT/UNKNOWN、无伪造原文；在创建响应仍阻塞时另一查询正常完成，创建没有被重放 |

每次请求均独立断言 POST、固定 endpoint、不额外拼接服务名、唯一 std_data.parameter 信封、精确请求别名和值，以及 Content-Type、digi-type、交换协议、完整 host/service 身份字段、固定时钟下 17 位 timestamp 和按实际 Header 字符串计算的 UTF-8 大写 MD5。没有 Authorization 字段。全部身份为合成值。

**证据限制：** 测试内 fixture_keys、fixture_key、fixture_detail 等全部为不透明合成 JSON，只验证跨步骤原样传递，不是推定的 ERP 字段或合法业务单据。创建/读取/审核的组合由测试调用方编排，不表示 Library 增加业务工作流。所有请求只发往 127.0.0.1；未创建、审核或修改真实 ERP 单据。

资源与预算：8 个测试合计 16 次回环请求，部分失败矩阵固定 3 个样本；Server 最多 2 个处理线程，读取超时 1 秒、整体网络时限 3 秒，阻塞响应有 5 秒释放上限。结束时释放闩锁并关闭 Client/Server/线程池；处理线程异常带回测试线程，不能被吞掉后继续通过。

Java 8 / Maven 离线验证记录：

- 专项：`mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test -Dtest=E10MoGatewayChainTest,E10GatewayCatalogTest -De10.catalog.group=OAPI_MO -Dsurefire.failIfNoSpecifiedTests=false -Dsurefire.forkedProcessTimeoutInSeconds=90`，9 项通过，其中新增链路 8 项、MO 目录合同覆盖 11 类型/68 操作。
- 全模块：`mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test -Dsurefire.forkedProcessTimeoutInSeconds=90`，117/117 通过。
- Reactor：`mvn -o -q clean test -Dsurefire.forkedProcessTimeoutInSeconds=90`，324/324 通过，零失败、错误或跳过；相较第 4 节历史记录新增 8 项测试。两次运行均为 Java 8 Corretto，E10_IT_ENABLED=false、WXPUSHER_REAL_TEST=false，不选择真实 IT。
- `python3 scripts/generate-e10-gateways.py --check`：18 分组/1022 方法一致；`git diff --check` 及新增测试文件尾随空白检查通过。

回滚本次追加只需移除新测试及本节，不影响生产 API 或既有 Gateway 实现。

## 9. 2026-10-17 追加：HTTP外层与业务内层

用户明确选择：HTTP 200且业务信封合法时，execution失败或部分成功正常返回，由调用方逐层检查。Gateway据此调整，通用 `E10OapiClient.execute` 原有严格异常策略没有修改。

已只读核对ktg-mes：`erpapi/oapi/utils/OApiHttpUtils.java:72`仅HTTP 200时解析；`OApiResponseUtils.java:23-29`检查execution=-1，再读取success/error；`46-48`查询读取rows。旧实现只拒绝-1、混合结果可能只返回success，并有非200返回null，不作为新Client规范。本次保留严格code=0与两维状态规则，不复制这些宽松行为。

| 情况 | Gateway行为 |
| --- | --- |
| HTTP 2xx，业务成功 | 外层E10GatewayResponse，HTTP成功；内层E10BusinessResponse成功 |
| HTTP 2xx，execution失败/未知码、逐项失败或部分成功 | 正常返回外层HTTP成功与内层业务失败，完整execution/parameter及原分类异常保留 |
| HTTP非2xx | 正常返回外层HTTP失败，内层Optional为空；不解析或编造业务结果，getFailure保留原HTTP_STATUS/Outcome/cause |
| 超时/断连、配置/参数/关闭、2xx JSON/协议畸形 | 仍抛原E10Exception；不伪造HTTP码或空业务结果，UNKNOWN不折叠为业务未执行 |

外层新增 `isHttpSuccess/getBusinessResponse/requireBusinessResponse/getFailure`。内层提供execution、parameter与独立状态。旧平铺getter和isSuccess保留，但isSuccess仍是总成功，不能拿来判断HTTP；HTTP失败调用require或旧业务getter会抛原HTTP_STATUS。品号类型增加E10ItemBusinessResponse，只有业务成功才严格验证rows；失败不要求成功rows，也不返回伪造空列表。

**兼容性影响：** Gateway的HTTP_STATUS/EXECUTION/RESULT_ERROR由抛错变成正常分层返回。原来只写catch的调用方必须改为逐层检查；需要旧策略可显式抛出getFailure中的原异常。方法签名、通用execute、认证、状态枚举、大小限制、超时、连接池、重试与资源释放策略均未更改。

修改文件：E10Gateway、E10GatewayResponse、E10ItemQueryResponse；新增E10BusinessResponse/E10ItemBusinessResponse；调整E10GatewayResponseTest和E10MoGatewayChainTest；新增E10GatewayLayeredResponseTest（9项）；生成器及211个服务类型Gateway只同步响应注释；README、E10 Skill、AGENTS同步新返回语义。本报告追加本节，未修改ktg-mes、数据库或其他能力实现。

分层专项、模块与全量回归均为Java 8本地验证：模块126/126，reactor333/333，package通过，生成一致性及diff检查通过。本节计数记录公共操作模型加入前的时间点；后续公共契约增量与最终计数见[公共契约报告](digiwin-e10-oapi-common-contract-implementation.md)。没有新增ERP请求。
