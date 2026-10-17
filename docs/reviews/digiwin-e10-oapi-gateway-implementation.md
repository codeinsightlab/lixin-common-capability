# 鼎捷 E10 OAPI 分层 Gateway 实现与验证

阶段性收尾（2026-10-17）：当前暂停进一步开发和协议研究；8项已转为`DEFERRED / CONTRACT_UNVERIFIED`，不改变既有调用能力。最新状态、Known Limitations、验证及恢复条件见[阶段性收尾报告](digiwin-e10-stage-closeout.md)。以下内容保留为历史证据。

日期：2026-10-17。范围：依据用户授权提供全部 catalog Gateway，优先 OAPI_MO；按最新要求保留 `group → type → operation` 层级。

版本说明：第1—8节保留最初Gateway与MO测试的历史记录；本日后续用户确认的分层响应返回语义以第9节为准。

最新验收补充（2026-10-17）：[全量Gateway契约P2/P3修复报告](digiwin-e10-gateway-contract-p2-fixes.md)记录8个操作的额外项目声明尚缺外部绑定证据，当前全量契约放行结论为NO-GO；第12节GO仅为当时离线生成验收，不代表这些字段已闭合。当前成功DTO使用契约以第11—13节及最新Skill为准。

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

> 历史实现记录。用户后续要求SDK内部处理HTTP/业务失败并清理旧包装，当前契约以第11节为准。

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

## 10. 2026-10-17 追加：按IntegrationObjects生成OAPI_MO

> 本节记录生成完成时的返回API；后续成功结果API及旧代码清理见第11节，字段来源/未知协议边界仍适用。

### 10.1 范围、来源与验收结论

用户授权“执行生成mo”。本次将OAPI_MO的定义生成接入已有Gateway体系，保持`OapiMoGateway → 类型Gateway → 操作`，没有新增ERP调用，没有执行真实创建、更新、审核、删除或撤销。

定义主来源为`docs/contracts/digiwin-e10/source/IntegrationObjects.zip`（SHA-256 `7fe9dad5000e86c7a9323760a5bc0b7a27a74aa382a6c78e07c9de913c5573e8`），读取已按类型展开的DCXML定义。服务索引、源包哈希及CSV/JSON摘要必须一致；真实只读观察仅补充运行表示和6个sys_MainId字段。

**GO：MO定义生成与离线合同验收。不是全部真实ERP接口验收。** 11类型/68操作均有入口，11类Query、57个非Query操作均接入项目响应视图；57个类型化Request、75个请求数据/定位键DTO、76个响应数据/明细DTO按项目分开。Query包含1040个定义列与6个观察扩展。请求/响应字段出现次数分别324/1258（包含明细集合及不同项目重复字段，不是唯一字段数）。未知JSON表示仍保留JsonNode，不能宣称所有字段均有已确认的强标量类型。

| 服务类型 | 操作数 | Query DTO | 交换契约容器 |
| --- | ---: | --- | --- |
| OAPI_MO_ISSUE_RECEIPT | 8 | IssueReceiptQueryRow (95字段) | IssueReceiptContract |
| OAPI_MO_ISSUE_RECEIPT_REQ | 8 | IssueReceiptReqQueryRow (81字段) | IssueReceiptReqContract |
| OAPI_MO_MATERIAL_SHIFT | 6 | MaterialShiftQueryRow (113字段) | MaterialShiftContract |
| OAPI_MO_MFG_QC_RESULT | 6 | MfgQcResultQueryRow (47字段) | MfgQcResultContract |
| OAPI_MO_MO | 8 | MoQueryRow (131字段) | MoContract |
| OAPI_MO_MO_CHANGE | 6 | MoChangeQueryRow (121字段) | MoChangeContract |
| OAPI_MO_MO_RECEIPT | 7 | MoReceiptQueryRow (74字段) | MoReceiptContract |
| OAPI_MO_MO_RECEIPT_REQUISTION | 6 | MoReceiptRequistionQueryRow (92字段) | MoReceiptRequistionContract |
| OAPI_MO_MO_RECEIPT_TO_ISSUE | 5 | MoReceiptToIssueQueryRow (134字段) | MoReceiptToIssueContract |
| OAPI_MO_MO_SPLIT | 2 | MoSplitQueryRow (70字段) | MoSplitContract |
| OAPI_MO_SF_DATA_COLLECT | 6 | SfDataCollectQueryRow (88字段) | SfDataCollectContract |

### 10.2 请求、响应与错误行为

- 请求公共参数继续继承Base，Query仍用E10QueryRequest。交换DTO按操作/方向/Path区分；Create白名单不等同必填，不用Read全部字段反推Create。
- `contract.mo.XxxContract.OperationRequest`继承原E10DataRequest或E10DataKeysRequest；setRecords/setKeys对DTO取JSON快照。调用方显式设置项目ID；生成的`*_PROJECT_ID`仅为常量，不自动注入。
- Java属性驼峰，注解精确保留Alias。datas按交换Alias，Update单独收录定位器字段；data_keys按定位器内部属性生成，不和响应Alias混淆。复合键的真实绑定仍待测试环境确认。
- Query明确Decimal/Int32/Boolean映射BigDecimal/BigInteger/Boolean，其余只在有运行表示证据时收窄；无证据字段保留JsonNode。修正MoQueryRow原先5个BigInteger数量getter为BigDecimal：woBatchQty、stockInApplicationQty、stockInQty、scrapQty、damageQty。
- 交换字段标量保留JsonNode，不把字符串数字、布尔字符串或日期擅自规范化。嵌套集合只按实际项目Path与PropertyMappings连接。
- 非Query返回E10OperationGatewayResponse，仍先判断HTTP再进入E10OperationBusinessResponse。execution失败/部分成功正常返回，原getFailure/parameter/execution/状态不变。
- getSuccessRecords显式提取result.success的单项为项目响应数据；不根据整体失败删掉已有成功项，不自动猜success[].data包装。缺失/null为Optional.empty；空数组为存在的空列表，原节点始终保留。结果结构错误或项目明细类型不符时抛PROTOCOL，保留HTTP、完整原文、原响应和cause。
- getErrors通过公共E10ItemError保留完整error数组及message/data/stack；error.data不强制复用成功DTO。未知字段、缺失/null和原始执行码均保留。
- 普通业务状态读取不触发操作数据映射；只有显式提取项目数据时校验项目结构。基础Client的严格JSON/result验证仍先执行，两个空分类数组等既有PROTOCOL规则不放宽。
- 响应记录及列表只读，原始节点读出复制；序列化返回原始对象，不增加null字段、不丢未知字段。可变Request/数据DTO仍不能在快照或调用期间并发修改；共享Gateway/Client不新增可变请求状态。
- 通用execute、HTTP错误优先级、正文超限abort、连接池、超时与结果未知分类、无自动重试/重定向/Token策略均未改变。

### 10.3 未闭合边界与兼容性

1. SF_DATA_COLLECT Read的`SF_DATA_COLLECT_D.SHIFT_STAFFS_BY_OP_REPORT`及`SF_DATA_COLLECT_D.SF_DATA_COLLECT_SD`没有父级外部Alias，不生成猜测的集合字段，清单标`unbound=true`；保留完整原始对象。它们的字段白名单也未给出，不能声称已经建立完整内部字段模型。
2. MO_RECEIPT Read的Alias `is_generate_org_ledger_entry `在原定义中带尾随空格，JsonProperty原样保存，未自动trim；真实部署是否一致需核对。
3. MO_CHANGE、SF_DATA_COLLECT、MFG_QC_RESULT、MO_SPLIT保留复合定位属性；包中内部键与交换Alias都可确认，真实data_keys绑定、日期/数字表示及Update定位绑定仍需官方说明或测试环境确认，不能称为已联调成功。
4. 原始实体基类不完全随包提供；业务必填、枚举、权限、缺省行为、并发/批量原子性、服务程序集处理与实际目标版本不能由生成器补猜。Create成功、Read成功及真实写入仍需按用户授权另行验收。
5. 57个非Query及原先5个通用Query返回类型改为类型化子类，赋值到E10GatewayResponse的源码仍可编译，但JVM返回描述符变化，旧二进制调用方必须重新编译；5个数量getter返回BigDecimal也需适配。E10DataRequest/E10DataKeysRequest移除final以允许生成子类。其他分组不改变返回契约。
6. 类型化Request是便利入口，不替代ERP业务校验；原JsonNode入口保留，用于已核实但未闭合的字段/表示，不能当作猜测协议的许可。

### 10.4 文件清单与职责

生产代码根目录`lixin-common-capability-digiwin-e10/src/main/java/com/lixin/capability/digiwin/e10/`：

- `E10Gateway.java`：增加类型化键/数据响应适配，不改HTTP传输。
- `E10OperationResult.java`：新增mapSuccess显式映射，保留原始结果与错误分类。
- `request/E10DataRequest.java`、`request/E10DataKeysRequest.java`：允许类型化子类。
- `response/E10ObservedRecord.java`：原始对象序列化及只读明细映射；DTO与原始结构保持一致。
- 新增`response/E10OperationBusinessResponse.java`、`response/E10OperationGatewayResponse.java`。
- 上表11个`gateway/mo/*Gateway.java`：Query/交换响应类型适配（类型名去OAPI_MO_转驼峰加Gateway）。
- 上表11个`response/mo/*QueryRow.java`：5类新增，6类以完整DCXML列重生成。
- 上表11个`contract/mo/*Contract.java`：新增各项目Request、输入、定位键、响应和明细，函数/字段注释保留来源和未知边界。

测试：新增`src/test/java/com/lixin/capability/digiwin/e10/E10MoDcxmlContractTest.java`（12项）；调整`E10MoObservedResponseTest.java`，历史273个已观察字段必须仍存在，允许DCXML新增列。

生成与资料文件：

- `scripts/generate-e10-gateways.py`：MO改用主定义，保留其他分组catalog入口；--check包含契约清单校验。
- `scripts/e10_mo_contracts.py`：新增离线MO定义帮助器，不执行公式、程序集或网络。
- `scripts/e10-mo-generated-contracts.json`：新增逐类/项目/方向/路径/字段清单，标出未绑定路径。
- `.gitignore`：原scripts全忽略规则为六个E10离线工具/脱敏输入开窄例外，保证生成可复现；不执行git add。
- 既有但被忽略的`generate-e10-gateways.py`、`import-e10-integration-objects.py`、`e10-mo-read-observed-schema.json`、`e10-item-response-fields.json`随例外可被纳入版本控制；只对前者及新增文件作本轮实现修改，其余原内容未修改。

文档：README新增“OAPI_MO生成契约与使用约束”，同步当前支持范围/兼容性；`skills/digiwin-e10-client-usage-skill.md`同步同一API/异常/数据模型；`docs/contracts/digiwin-e10/README.md`追加Java生成入口与边界；本报告追加第10节；`docs/reviews/digiwin-e10-integration-objects-review.md`保留原审查结论并追加第10节更新实现状态。

没有修改业务系统代码、ktg-mes、POM依赖、数据库或部署配置。开始时仅压缩包分析报告未跟踪，保留其已有内容；没有reset、暂存、提交、推送或打tag。

### 10.5 Java 8离线验证

环境为Amazon Corretto 1.8.0_504 / Maven 3.9.10；设置E10_IT_ENABLED=false、E10_MO_IT_ENABLED=false、WXPUSHER_REAL_TEST=false。普通test不选择真实IT。

| 命令 | 最终结果 |
| --- | --- |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10MoDcxmlContractTest,E10MoObservedResponseTest test` | 专项18/18通过，新增12项 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 test -Dsurefire.forkedProcessTimeoutInSeconds=120` | E10模块157/157，零失败/错误/跳过 |
| `mvn -o -q clean test -Dsurefire.forkedProcessTimeoutInSeconds=120` | 首轮reactor364/364通过 |
| `mvn -o -q test -Dsurefire.forkedProcessTimeoutInSeconds=120` | 最终实现（含Update定位分离与二级明细）reactor364/364通过 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 package -Dsurefire.forkedProcessTimeoutInSeconds=120` | 独立模块package通过，157项再次通过 |
| `mvn -o -pl lixin-common-capability-digiwin-e10 dependency:tree -Dscope=runtime` | 通过；HttpClient4.5.14/HttpCore4.4.16、Jackson2.13.5、SLF4J1.7.36，无Spring/数据库/Token依赖 |
| `python3 scripts/import-e10-integration-objects.py --group OAPI_MO --check` | 原ZIP、索引与规范化定义一致 |
| `python3 scripts/generate-e10-gateways.py --check` | 18组/1022入口及MO契约生成一致 |
| `git diff --check` | 通过；新增源码/脚本另检尾随空白 |

新增合同测试直接读取原ZIP的QueryProjectContainer/DataExchangeProjectContainer，独立比较所有列、类型、57项目方向白名单、定位字段和父子Alias，未仅以生成清单自证。包含7个Create DTO的纯离线序列化、27根字段+3集合、复合定位键、5数量小数精度、二级响应明细、原Alias空格、缺失/null/空数组、整体失败与部分成功、HTTP失败与映射畸形。并发合同用4个工作线程、4个Server线程、最多68个请求/30秒；新增专项总共76个回环请求，全部关闭Client/Server/线程池。既有1022路由、正文慢速超限废弃连接、HTTP错误优先级与UNKNOWN回归也通过。

本次所有数据为定义或合成fixture；真实ERP请求为0。模块打包和回归不构成协议版本、业务必填或真实写入验收。独立JAR包含497个class，逐个检查major version均为52（Java 8）；未打包DCXML解析工具、原始ZIP或生成资料。

### 10.6 回滚与后续

若回滚，仅恢复本节列出的本轮增量；保留既有压缩包审查内容与用户其他工作，不执行全仓reset。无数据迁移、真实外部副作用或发布动作。下一阶段先确认上述未闭合协议，再按用户明确授权安排逐项联调；不得自动执行生成器中列出的写操作。

## 11. 2026-10-17 追加：SDK直接返回成功业务数据并清理旧分层

> 后续已把具体DTO推广到全部有定义的分组，品号特殊包装也已移除；最新覆盖和兼容性见第12节。

### 11.1 用户要求与最终调用方式

用户明确要求网络/业务检查都在SDK完成，业务开发只需：

```java
List<MoQueryRow> rows = gateway.mo().query(request).getRows();
```

当前所有18组/1022个操作均采用“成功返回业务DTO，失败抛E10Exception”。MO Query直接返回E10QueryBusinessResponse<MoQueryRow>，getRows返回只读记录；getCnt保留缺失/null/值。品号Query返回E10ItemBusinessResponse；MO其他57操作直接返回E10OperationBusinessResponse，使用getRecords读取已验证成功数据。未建模的其他服务返回E10BusinessResponse保留parameter，不猜内部字段。

HTTP、execution、逐项结果和已知DTO结构在Gateway返回前校验；调用方不写isHttpSuccess、requireBusinessResponse或isSuccess分支。HTTP非2xx、非成功/未知execution、全部失败或部分成功均直接抛原分类异常。超时和断连的UNKNOWN不折叠为未执行，不自动重试。部分成功异常保留完整success/error、execution、parameter、原文、HTTP与关联标识，必要时用E10OperationResult.from(exception.getResponse())独立提取；不会只取成功项并宣称全部成功。

已知MO操作缺少result、success项或明细结构畸形时，在调用边界抛PROTOCOL；正常返回前完成映射并保存只读结果，getRecords不会再次映射或发HTTP。Query/Item缺少rows或字段类型畸形同样抛PROTOCOL。未确认的其他服务字段不擅加业务必填校验；通用execute不变。

### 11.2 已移除的过时代码与测试

- 删除response/E10GatewayResponse.java、E10ItemQueryResponse.java、E10QueryGatewayResponse.java、E10OperationGatewayResponse.java；不保留Deprecated外层通道。
- 删除Gateway的HTTP_STATUS/EXECUTION/RESULT_ERROR catch后转正常结果路径。
- 移除Query/Item DTO中失败时rows=null及调用方再检查失败状态的旧分支；业务DTO构造参数必须是成功响应。
- 操作DTO移除旧getSuccessRecords/getOperationResult/getErrors分层提取API，只直接暴露getRecords；独立公共E10OperationResult/E10ItemError继续负责异常诊断，仍有实际用途。
- 原E10GatewayLayeredResponseTest、E10GatewayResponseTest已移除，仍有效的用例迁移到E10GatewaySuccessResultTest、E10GatewayResultTest。旧“失败正常返回”断言改成调用处assertThrows；不保留断言旧契约的测试。
- 旧链路/目录fixture补齐明确result.success，继续检查路由、Header、MD5、唯一信封、资源和无重试；不为维持旧fixture放宽生产校验。

### 11.3 文件清单与兼容性

- E10Gateway：直接返回业务DTO、传递原异常、提前完成已知数据映射。
- response/E10BusinessResponse、E10QueryBusinessResponse、E10ItemBusinessResponse、E10OperationBusinessResponse：直接成功数据契约，Query增加getCnt，操作记录只读且提前映射。原文/底座快照为显式高级诊断，标JsonIgnore，不是正常SDK调用步骤。
- E10OperationResult：requireSuccess显式要求成功数组，mapSuccess继续供异常结果提取，不抹掉缺失/null区别。
- scripts/generate-e10-gateways.py及211个gateway子类型：同步全部1022个返回签名与成功/失败注释。服务名、参数别名、请求正文、MD5身份构造没有改变。
- 测试：E10GatewaySuccessResultTest（含精确外部调用模板、cnt三态、其他分组异常传播）、E10GatewayResultTest、E10GatewayCatalogTest、E10MoGatewayChainTest、E10MoObservedResponseTest、E10MoDcxmlContractTest同步当前契约；只读探测IT适配返回类型，未运行真实探测，预算/Query-Read白名单不变。
- README与skills/digiwin-e10-client-usage-skill.md同步直接取rows/getRecords、异常、删除类型和迁移方式；AGENTS第17节同步新契约，本报告追加第11节并标记旧章节时点。

这是有意的破坏性API变更：旧外层类型和requireBusinessResponse调用不能继续使用，调用方需要改源码并重新编译。E10OapiClient底座、超时/UNKNOWN、无重试、资源释放、业务幂等边界及其他模块没有改变。没有修改ktg-mes、POM、数据库或部署配置。

本轮开始保留上轮未提交工作；期间Git HEAD由外部推进至9e71d4d，本代理未执行git add/commit/reset/push/tag，也未回退外部提交。最终以工作区源码和clean构建验证，新增/改名测试需随实现纳入后续提交。

### 11.4 验证与边界

Java 8 Corretto 1.8.0_504，Maven3.9.10；E10_IT_ENABLED=false、E10_MO_IT_ENABLED=false、WXPUSHER_REAL_TEST=false。所有请求测试只访问127.0.0.1，真实ERP请求0。

- 模块回归与reactor最终结果、独立package、删除class和Java8字节码检查见本节末尾验证回执。
- 生成器/importer的--check和git diff --check必须通过；清理后使用clean，防止已删除外层class或旧测试留在target。
- 仍未确认：复合data_keys真实绑定、缺Alias的两条采集路径、尾随空格Alias、目标ERP版本/必填/日期数值表示、真实写入与批量原子性。本次API收敛没有把离线证据升级为真实验收。

GO范围为成功数据API、旧代码清理与离线合同。回滚需同时恢复Gateway签名、DTO、生成器、测试和README/Skill；禁止只恢复catch失败正常返回路径而留下新使用契约。回滚不涉及数据或部署，不执行全仓reset。

#### 第11节最终验证回执

- `mvn -o -q clean test -Dsurefire.forkedProcessTimeoutInSeconds=120`：Java8 reactor **367/367**，其中E10模块 **160/160**，零失败/错误/跳过；最新清理后执行，测试包含所有1022路由和精确的query(request).getRows()调用。
- `mvn -o -q -pl lixin-common-capability-digiwin-e10 package -Dsurefire.forkedProcessTimeoutInSeconds=120`：独立模块package通过，模块160项再次通过。
- importer/generator `--check`及`git diff --check`通过；源码、target/classes、target/test-classes均无四种旧包装/两个旧测试类。JAR493个class全部major52，确认没有旧包装残留。
- README、E10 Skill、AGENTS已同步；旧公共契约报告加当前契约提示，不删除历史验证事实。本次没有新增依赖，真实ERP请求0；未确认的真实协议边界见11.4。

## 12. 2026-10-17 追加：全分组推广评估与实现

### 12.1 评估结论

**值得推广的是SDK调用契约与可重复的定义生成流程，已完成全部网关的本地实现；不是宣称全部真实ERP接口已验收。**

依据：HTTP/业务失败在底座集中分类，所有Gateway正常返回前完成共同状态和已知结构检查；MO已经验证的成功数据入口、两维状态、部分成功保留、超限abort与无重试不需要按分组复制。原ZIP的18组/211类型/1022操作清单与CSV/JSON完全一致，208个独立类型的默认项目可对应1010服务，足以按同一流程推广。新增全包测试直接读取原ZIP进行独立比较，避免只用生成文件互相证明。

推广也有实际成本：源码约30.6万行，最终JAR约5.44MB/3506个class；通过维护生成器与源定义替代手工逐份维护这些DTO。离线合同覆盖不替代真实版本、权限、数据表示、批量原子性和生产性能验证，调用方仍负责业务幂等与结果核对。

### 12.2 全量覆盖

- 全部18组/211类型/1022操作继续按group → type → operation组织；210个Query统一返回E10QueryBusinessResponse<T>，812个非Query统一返回E10OperationBusinessResponse<T>。
- 208个有独立定义的类型生成207个Query行DTO、803个交换操作契约；另3类型含3个Query/9个非Query，返回相同成功数据容器但T为JsonNode，不猜业务字段。
- Query包含15835个定义列与7个已观察扩展（MO六个sys_MainId、品号一个sys_MainId），含隐藏列；实际返回由服务器决定，不补齐缺失字段。
- 803个操作Request，925个输入/定位节点，1127个响应/明细节点。183个有交换操作的类型生成Contract容器；25个只有Query的类型不生成空容器。默认项目按服务声明解析，常量不自动发送。

| 分组 | 有独立定义的类型 | Query DTO | 已建模交换操作 |
| --- | ---: | ---: | ---: |
| OAPI_AM | 10 | 10 | 50 |
| OAPI_AP | 13 | 13 | 68 |
| OAPI_AR | 8 | 8 | 30 |
| OAPI_BM | 4 | 4 | 19 |
| OAPI_BPM | 1 | 1 | 0 |
| OAPI_CMS | 38 | 38 | 62 |
| OAPI_CNNM | 3 | 3 | 16 |
| OAPI_CP | 2 | 2 | 6 |
| OAPI_CST | 3 | 3 | 4 |
| OAPI_EP | 2 | 2 | 10 |
| OAPI_EQT | 7 | 7 | 35 |
| OAPI_GL | 4 | 4 | 4 |
| OAPI_IM | 38 | 38 | 142 |
| OAPI_MO | 11 | 11 | 57 |
| OAPI_PO | 25 | 25 | 130 |
| OAPI_QM | 6 | 6 | 24 |
| OAPI_SD | 25 | 25 | 121 |
| OAPI_SF | 8 | 7 | 25 |

所有网关的调用形式统一为：

```java
List<MoQueryRow> rows = gateway.mo().query(request).getRows();
// 其他已确认类型同样直接getRows，数据操作直接getRecords。
// 缺模型的类型仍可调用公共协议，但记录只能是JsonNode，不能伪造具体字段。
```

HTTP/业务失败、部分成功、未知执行码在调用处抛E10Exception，保留原始结果；没有新的自动重试、Token获取、数据落库或业务流程编排。未知结果不得视为ERP未处理。返回的列表只读，JsonNode型记录每次读取深拷贝，防止调用方修改后污染共享结果。

### 12.3 明确保留的缺口

缺独立目录的类型：

| 类型 | Query数 | 其他操作数 | 当前契约 |
| --- | ---: | ---: | --- |
| OAPI_AP_EXP_PAYABLE_DOC | 1 | 5 | 通用参数，List<JsonNode>结果 |
| OAPI_BPM_GP_SIGN_INFO | 1 | 1 | 通用参数，List<JsonNode>结果 |
| OAPI_CP_MDS | 1 | 3 | 通用参数，List<JsonNode>结果 |

以下13条项目路径没有父级外部Alias，生成清单标记COLLECTION_ALIAS_MISSING/unbound=true，不补猜集合名；原始节点保留，已明确的独立明细字段仍可从定义读取：

- `OAPI_BM_ECN/Read_0001/ECN_ATTCHMENT`
- `OAPI_BM_ECN/Read_0001/ECN_DOC`
- `OAPI_BM_ECN/Read_0001/ECN_DRAW`
- `OAPI_BM_ECN/Read_0001/ECN_ECR`
- `OAPI_BM_ECN/Read_0001/ECN_TASK`
- `OAPI_BM_ECN/Read_0001/ECN_D.ECN_AUTO_CONFIG`
- `OAPI_BM_ECN/Read_0001/ECN_D.ECN_AUTO_CONFIG.ECN_AUTO_CONFIG_D`
- `OAPI_BM_ECN/Read_0001/ECN_D.ECN_AUTO_CONFIG.ECN_AUTO_CONFIG_D.ECN_AUTO_CONFIG_SD`
- `OAPI_CMS_BP_PROPERTY/Read_0001/BP_PROPERTY_D`
- `OAPI_CMS_EMPLOYEE/Read_0001/EMPLOYEE_D.EMPLOYEE_SD`
- `OAPI_MO_SF_DATA_COLLECT/Read_0001/SF_DATA_COLLECT_D.SF_DATA_COLLECT_SD`
- `OAPI_MO_SF_DATA_COLLECT/Read_0001/SF_DATA_COLLECT_D.SHIFT_STAFFS_BY_OP_REPORT`
- `OAPI_SD_CUSTOMER_SALES/Read_0001/CUSTOMER_CONTACT.CRM_CUSTOMER_CONTACT_SD`

两项未解析PropertyMapping位于OAPI_QM_SALES_ISSUE_INSPECTION/Create_0001/request（ITEM_FEATURE_ID_ITEM_FEATURE_CODE、ITEM_SPECIFICATION）；该项目未被已导出服务选中，不机械生成错误字段。所有交换字段的JSON标量表示未证明时保留JsonNode；Query只在DataType明确或有运行表示证据时收窄。字段白名单不等于必填；内部定位属性名不自动等价于已验证的外部data_keys，复合键仍需联调。

类型视图依据服务默认项目，不把自定义项目、公式/服务器程序集、缺失基类、业务枚举与默认规则猜成已支持。尾随空格Alias原样保留。原包版本6.0.0与部署是否一致、日期/数字/布尔表示、授权、成功/失败包装和写入行为，均未通过本轮真实环境验证。本轮没有新增ERP请求。

### 12.4 清理与兼容性

- 用scripts/e10_contracts.py替换并删除e10_mo_contracts.py；生成器对全部分组校验原包/索引哈希及CSV/JSON参数一致性，Java生成直接按类型读取ZIP，不默认展开另外197份规范化大JSON。
- 删除E10ItemBusinessResponse及executeItemQuery特殊路径。品号也使用E10QueryBusinessResponse<E10Item>，直接getRows/getCnt；E10Item扩展为66定义列+1运行补充。
- 品号lotWaitDays、lotReinspectionDays、lotEffectiveDays按Decimal改BigDecimal；此前整数样本不能证明这些字段永久为整数。三个getter为破坏性类型变更，需更新调用方。
- 删除已无调用者的executeQuery/executeKeys/executeData旧通用执行分支；保留三种类型化执行入口与原始Client.execute。没有重新引入第11节已删除的四种外层包装或失败正常返回路径。
- 不生成未提供Query方法的空QueryRow或只有Query的空Contract；只在选中分组的管理目录中清理带生成标记的过时文件，保留手工源码。
- 其他分组原返回E10BusinessResponse的操作改为其类型化子类，旧赋值到基类的源码仍可适配，但JVM方法描述符变化必须重新编译。旧品号专用类型引用需改为统一Query结果。

### 12.5 修改文件清单

- scripts/generate-e10-gateways.py：全分组生成、类型化入口、完整manifest与过时生成文件检测/清理；新增scripts/e10_contracts.py，删除scripts/e10_mo_contracts.py。
- 新增scripts/e10-generated-contracts.json（全量字段/路径/缺口清单），更新scripts/e10-mo-generated-contracts.json（专项子集仍有测试用途）；.gitignore给新工具与全量清单开窄例外。
- gateway/{group}/*Gateway.java的211个类型：按定义选择具体DTO或明确JsonNode边界，不改变服务名/参数别名/HTTP Header。
- 生成模型共207个Query DTO（response/{group}/*QueryRow.java及response/E10Item.java）、183个contract/{group}/*Contract.java；含既有MO文件，新增195个其他分组QueryRow与172个Contract文件。
- E10Gateway.java：清理旧执行入口；E10BusinessResponse.java、E10QueryBusinessResponse.java、E10OperationBusinessResponse.java：通用JSON记录的防御性复制；删除response/E10ItemBusinessResponse.java。
- 新增E10AllGatewayContractTest.java（7项）：原ZIP服务和默认项目/全部字段/嵌套Alias核对、所有请求与响应序列化、缺模型JsonNode与部分成功、结果防御性复制。
- E10GatewayCatalogTest.java：全部1022条路由发送非空记录并检查实际映射对象与方法泛型一致；E10GatewayResultTest.java：品号67字段及Decimal类型；E10GatewaySuccessResultTest.java：统一品号返回类型，不保留旧专用路径测试。
- README、skills/digiwin-e10-client-usage-skill.md同步全分组范围、调用方式、JSON边界、兼容性与生成指令；AGENTS第17节同步统一契约；docs/contracts/digiwin-e10/README.md追加全量生成与按需阅读规则；本报告第12节记录本轮证据。

工作区开始干净，HEAD=bda9674；期间发现外部暂存动作，保留其暂存状态。本代理未执行git add/commit/reset/push/tag。不修改POM、ktg-mes、数据库、其他能力模块或部署配置。所有新增文件仍为本地工作区交付，发布另行执行。

### 12.6 实际验证结果

环境：Java8 Corretto1.8.0_504、Maven3.9.10，E10_IT_ENABLED=false、E10_MO_IT_ENABLED=false、WXPUSHER_REAL_TEST=false。全部请求只用回环HTTP Server；真实ERP请求0。

| 命令/检查 | 结果 |
| --- | --- |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10AllGatewayContractTest,E10GatewayCatalogTest test` | 全包字段/序列化专项与1022请求合同通过；最终补充的JSON快照测试包含在下方完整回归 |
| `mvn -o -q clean test -Dsurefire.forkedProcessTimeoutInSeconds=180` | E10模块167/167；reactor374/374，零失败/错误/跳过 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 package -Dsurefire.forkedProcessTimeoutInSeconds=180` | 独立模块package通过，167项再次通过 |
| `mvn -o -pl lixin-common-capability-digiwin-e10 dependency:tree -Dscope=runtime` | 通过；仍为HttpClient4.5.14/HttpCore4.4.16、Jackson2.13.5、SLF4J1.7.36，无新增依赖 |
| `python3 scripts/generate-e10-gateways.py --check` | 18组/1022操作及全部契约可重复生成 |
| `python3 scripts/import-e10-integration-objects.py --group OAPI_MO --check` | 已展开资料与原包一致；其他类型由全包ZIP合同直接核对 |
| `git diff --check`与新增文本尾随空白检查 | 通过 |
| JAR与clean残留检查 | 3506个class全部major52；JAR 5,442,677字节；旧五种包装/专用结果不在JAR中，旧MO帮助器与空模型已清理 |

原ZIP直接核对18组/1022服务、207个Query默认项目的15835列，以及803个交换服务的方向白名单、定位器、13条未绑定路径。全部803个类型化请求和1127个响应节点用合成值做序列化/快照验证；所有Gateway路由用16工作线程、16处理线程、最多1022次/60秒预算验证并关闭资源；新增全包缺定义/快照用例共7次回环请求。既有MO链路、慢速大正文超限断开、HTTP错误优先级、部分成功与UNKNOWN回归仍通过。

**GO：全网关离线实现与统一SDK使用契约。真实ERP全服务/写入验收尚未完成。** 下一阶段仅在用户明确授权下确认资料缺口与目标环境；不因本轮测试通过自动执行真实写入。回滚只撤销本节本轮增量并同步恢复生成器/生成结果/文档，不执行全仓reset。

## 13. 2026-10-17 追加：E10 接入 Skill 完善

### 13.1 修改文件与内容

- `skills/digiwin-e10-client-usage-skill.md`：按接入入口、可编译MO查询模板、分组/DTO定位、参数构造、失败与部分结果、生命周期/协议、覆盖缺口、验证维护重组为8节。删除过时的`operationResponse.isHttpSuccess()`示例，把正常业务调用统一为`getRows()/getRecords()`；补齐不发送创建请求的类型化参数构造和部分成功提取示例。
- 以上Skill明确Alias与内部Name、请求快照、Query/交换标量类型、HTTP错误优先级、ExecutionStatus/ItemStatus/Outcome、敏感诊断和无重试约束；保留3类型/12操作的JsonNode边界、13条未绑定路径、版本与自定义项目限制。历史阶段授权移出当前操作规则，历史真实调用仅链接证据，不作为新请求许可。
- 本报告新增第13节，保留第12节及更早的实现/验证时间线。

本次未修改业务代码、生成器、配置或依赖；未修改README：当前README已描述统一成功结果API、相同覆盖范围及协议限制，本次仅完善Skill的表达、可复制模板和证据导航。已同步更新`skills/digiwin-e10-client-usage-skill.md`，无新增公共API或兼容性变化。保留已有工作区与暂存内容，未提交或发布。

### 13.2 本轮实际验证及边界

- Java8 Corretto1.8.0_504：直接提取Skill的3段Java代码，用当前模块与Maven解析的依赖类路径编译；初始化/Query完整类、仅构造创建参数的片段、部分结果辅助方法全部通过。片段在临时目录包装编译，未执行调用方法，未请求ERP。
- `mvn -o -q -pl lixin-common-capability-digiwin-e10 dependency:build-classpath -Dmdep.outputFile=/private/tmp/e10-skill-classpath.txt`：通过，仅输出临时编译类路径。
- `mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10GatewaySuccessResultTest,E10GatewayRequestTest test`：18/18通过（12+6），零失败/错误/跳过。Java8；E10_IT_ENABLED=false、E10_MO_IT_ENABLED=false、WXPUSHER_REAL_TEST=false；只用本地回环测试。
- Skill内相对文件链接及标题锚点检查、`git diff --check`通过。该文件是项目既有`skills/*.md`消费者契约，不改造为个人安装式SKILL.md包；按实际格式验证Markdown、示例及源码一致性。
- 未重跑完整reactor/package：此次无Java或依赖变更，第12节167/374等结果仅为历史证据，不宣称本次全量回归。真实ERP请求0，所有真实全网关/写入、缺失定义/集合Alias、复合定位绑定及目标部署差异仍未验证。
