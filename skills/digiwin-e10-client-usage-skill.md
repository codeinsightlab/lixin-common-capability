# 鼎捷 E10 Client 与业务结果 Gateway 接入契约

## 范围与依赖

以当前 [README 的“鼎捷 E10”章节](../README.md#鼎捷-e10)和源码为准。

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-digiwin-e10</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

这是 Java 8 独立 JAR；不依赖 Spring，不包含在 all-starter，不提供 AutoConfiguration 或 application.yml 配置前缀。

已提供catalog分层Gateway及公共参数DTO；不得宣称所有业务字段、接口或写入已通过真实ERP验证。Java运行时没有DCXML解析、Token获取/刷新、数据库、FactoryContext、LOCAL/ERP路由、MES Adapter、业务幂等或状态机。业务方决定身份、调用时机、未知嵌套parameter与结果核对。

## 对外 API

包名 `com.lixin.capability.digiwin.e10`：

- `E10OapiClient.builder()` → Builder；`build()` → 独立 Client；`execute(String serviceName, JsonNode parameter)` → E10Response；`close()` 关闭自有连接池与调度器，并中止进行中的请求。
- `new E10Host(ver, prod, timezone, ip, id, lang, acct)`，不可变；全部身份显式提供，只有 id 允许显式空字符串；timezone 必须为合法 UTC offset，例如 `+8`。
- `new E10Service(prod, ip, id)`，不可变；ip 允许逻辑标识，id 为最终值，不追加后缀。
- Builder 必须设置 `endpoint(String)`、`host(E10Host)`、`service(E10Service)`；endpoint 为完整 HTTP(S) URL，不允许 URL userinfo 或 fragment，不拼接 serviceName 或更改 endpoint 路径。
- Builder 可选 `clock(Clock)`、`connectTimeoutMillis(int)`、`connectionRequestTimeoutMillis(int)`、`responseTimeoutMillis(int)`、`requestTimeoutMillis(int)`、`maxConnections(int)`、`maxResponseBytes(int)`。默认 Clock.systemUTC，超时依次3000/3000/10000/30000ms，最大连接20，响应大小4MiB；数值必须大于0。
- Builder 不承诺线程安全；构造后的 Client 可并发复用，多实例独立身份和资源。每次执行独立请求及 timestamp；同毫秒可能相同，不伪造时钟单调递增。

使用形式：

```java
try (E10OapiClient client = E10OapiClient.builder()
        .endpoint(endpoint).host(host).service(service).build()) {
    E10Response response = client.execute(serviceName, parameters);
    JsonNode output = response.getParameter();
}
```

生产应用通常按生命周期复用 Client，在退出时关闭。关闭后新调用抛 CLOSED，重复 close 无副作用。

## 协议定义来源与当前核对状态

接口定义以[IntegrationObjects资料入口](../docs/contracts/digiwin-e10/README.md)中的原始ZIP/DCXML为主来源；CSV/JSON是摘要，真实响应补充运行时字段和类型表示。已导入18组/1022服务索引，OAPI_MO的11类请求、响应、Query、映射及实体定义已完整展开到独立JSON，可按类型/操作读取。

```bash
# 只读工单Create的请求/响应配置，不生成Java、不请求ERP。
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show exchange --operation Create
python3 scripts/import-e10-integration-objects.py --group OAPI_MO --check
```

库运行时不解析DCXML。OAPI_MO现已按包生成11类Query DTO、57个交换操作的请求/响应契约与明细，5个工单数量字段已按Decimal修正为BigDecimal。生成覆盖不等于真实ERP验收；复合定位键、未定义的嵌套别名、wire类型及版本差异见下方约束。

## 按 OAPI 分组、服务类型、操作调用

Gateway保留catalog的三级结构：`OAPI_MO → OAPI_MO_MO / OAPI_MO_MO_RECEIPT → Query / Read / …`。代码按 `gateway/mo/`、`gateway/im/` 等包组织，分组入口持有服务类型Gateway；这些对象共享调用方的Client，不创建或关闭连接池。

```java
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.mo.MoQueryRow;

// client由调用方按已确认endpoint/host/service配置创建，按应用生命周期复用。
OapiMoGateway moGateway = new OapiMoGateway(client);
E10QueryRequest request = new E10QueryRequest();
request.setPageSize(20);
request.setPageNo(1);
request.setIsGetSchema(false);
request.setIsGetCount(false);
request.setConditions(new com.fasterxml.jackson.databind.ObjectMapper().createArrayNode());
request.setOrders(new com.fasterxml.jackson.databind.ObjectMapper().createArrayNode());

// 正常返回即通过HTTP、execution/逐项状态及已知rows结构校验。
// HTTP失败、业务失败、部分成功、未知码或协议错误均抛E10Exception。
java.util.List<MoQueryRow> rows = moGateway.mo().query(request).getRows();
// 如需cnt，可保留query()的返回DTO读取getCnt()；不要为取总数重复发请求。
for (MoQueryRow row : rows) {
    String docNo = row.getDocNo();
    java.math.BigDecimal planQty = row.getPlanQty();
    // 由业务项目处理记录，避免默认记录完整业务数据。
}
// 不需要isHttpSuccess()/requireBusinessResponse()/isSuccess()分支。
// 不自动翻页；Client在应用结束时close。
```

- 全部18个OAPI分组、211个服务类型、1022个操作已提供入口；OAPI_MO优先验证，共11个服务类型、68个操作。服务类型不平铺到分组根类。
- 操作名按catalog转小写首字母：`Query → query`、`DisConfirm → disConfirm`；`Void`因Java关键字改为`voidOperation`。原始服务名和操作名保持不变，见函数注释及`@E10OapiOperation`。
- `request.E10BaseRequest`收录公共参数。`E10QueryRequest`用于Query；`E10DataKeysRequest`增加`dataKeys`用于键值操作；`E10DataRequest`增加`datas`用于数据操作。具体方法签名决定请求形状。
- Java使用驼峰及显式`@JsonProperty`：`pageSize → page_size`、`dataKeys → data_keys`、`queryProjectId → queryProjectID`、`dataExchangeProjectId → dataExchangeProjectID`。Base中不适用于当前操作的非空字段会在发送前抛`INVALID_REQUEST / NOT_SENT`。
- 不自动填写catalog默认值或推定业务必填。Java null省略字段，JsonNode的NullNode显式发送null；未知的conditions/orders/datas/data_keys内部结构由调用方按证据提供。JsonNode传入/读出时防御性复制；Request可变，调用取快照时不得并发修改。
- 未取得响应schema的操作直接返回`E10BusinessResponse`，通过`getParameter()`读取完整业务数据；内部已经完成HTTP与execution/result状态检查，不猜未知字段。MO及品号Query另提供类型化DTO。入口覆盖不表示未知业务字段已全部建模或真实ERP验收。
- 品号`OapiImGateway.item().query(request)`直接返回`E10ItemBusinessResponse`，正常返回后使用`getRows()`读取只读`List<E10Item>`。已见52字段按原别名映射；缺失或畸形rows/字段类型在返回前抛PROTOCOL并保留原始响应。
- HTTP非2xx直接抛`HTTP_STATUS`，不解析/伪造业务结果；非法UTF-8或超限的诊断读取不覆盖主要分类。HTTP 2xx下的execution非成功、逐项错误或部分成功抛原`EXECUTION/RESULT_ERROR`；完整成功/失败项保留在异常`getResponse()`。
- 配置/请求/关闭、网络/超时、2xx JSON或协议畸形仍抛原E10Exception；没有HTTP响应时不伪造HTTP码。即使已知HTTP码，读取超时仍可能UNKNOWN；HTTP失败的诊断未读全时Outcome也可能UNKNOWN。禁止对失败或未知的写入自动重试。
- **兼容性变化：** 所有1022个Gateway操作现在直接返回业务DTO，并统一采用严格抛错策略。原`E10GatewayResponse`赋值及requireBusinessResponse调用需要迁移，旧源码/二进制都需重新编译。四种旧外层Response类型已Deprecated，仅保留手工诊断视图，Gateway不再返回它们。
- 通用`E10OapiClient.execute`的严格抛错策略不变。Gateway不再捕获业务/HTTP失败并转成正常返回；超时、大小上限abort、连接池、状态分类、无重试策略继续复用底座。分组名不充当service.id/ip。

MO服务与DTO以IntegrationObjects DCXML的分组索引、逐项目定义为依据，并校验源包SHA-256及CSV/JSON摘要；其他分组继续按CSV/JSON生成入口。工具要求Python 3.9+，可重复性检查不写文件、不发送HTTP：

```bash
python3 scripts/generate-e10-gateways.py --check
# 只检查MO及公共模型：
python3 scripts/generate-e10-gateways.py --group OAPI_MO --check
```

覆盖与证据边界见[Gateway实现报告](../docs/reviews/digiwin-e10-oapi-gateway-implementation.md)。


## OAPI_MO 生成契约与使用约束

- 11类Query统一直接返回`E10QueryBusinessResponse<XxxQueryRow>`；外部直接`getRows()`及`getCnt()`。1040个DCXML列（含隐藏列）与6个已观察sys_MainId补充字段按原定义保留；不补齐未返回列。
- 57个非Query操作直接返回`E10OperationBusinessResponse<XxxContract.OperationResponseData>`，外部直接`getRecords()`。网关返回前完成已知项目result与成功项/明细结构校验，缺失或畸形数据抛PROTOCOL；不把未知结果或部分成功当作正常成功数据。
- 成功记录按实际result.success单项对象映射，不猜success[].data包装。`getSuccessRecords()`仍保留Optional提取接口，但正常Gateway成功路径可直接用getRecords。失败/部分成功从E10Exception.getResponse读取，再用E10OperationResult保留原success/error；缺失/null/空数组不混淆，不伪造空成功。
- 请求位于`contract.mo.XxxContract`：例如`MoContract.CreateRequest/CreateData`、`MoContract.ReadRequest/ReadKey`；所有类按项目区分，明细按Path建立集合，Java驼峰与显式JsonProperty保持外部别名。Query继续用`E10QueryRequest`。每个交换操作有`*_PROJECT_ID`常量，调用方显式选择，不自动发送默认值。
- 数据请求的标量使用交换Alias；Update额外收录其定位器声明的定位字段（如datas[].doc_no/明细seq），与data_keys内部键名分开，实际部署绑定仍待确认。
- 类型化Request继承原`E10DataRequest/E10DataKeysRequest`，原通用JsonNode入口仍可用；`setRecords/setKeys`在设置时取独立JSON快照，DTO后续修改不影响已设置正文。公共Request仍可变，取快照/执行时不得并发修改同一个实例。
- Query明确Decimal/Int32/Boolean分别用BigDecimal/BigInteger/Boolean；无明确类型时，只有已观察的表示才收窄。其余字段保留JsonNode。交换数据标量均保留JsonNode，避免把已知样本的字符串数字、布尔字符串或日期擅自改成JSON数值/布尔。字段白名单不是必填清单。
- 业务DTO的getRawResponse/getTransportResponse仅用于显式诊断，并标JsonIgnore避免默认序列化完整诊断；正常调用不需要这两个getter。
- 响应DTO不可变，getSource/toJson保留完整原始对象，含未知字段和缺失/null区别；集合只读，JsonNode读出复制。`error.data`保留原始任意JSON，不强制套用成功响应DTO；成功与错误数据未证明具有同一字段集。
- 定位器键与交换Alias分开：单据键使用用户确认的`DOC_NO`；MO_CHANGE、MO_SPLIT、SF_DATA_COLLECT、MFG_QC_RESULT按DCXML内部定位属性生成复合Key，**复合键的真实data_keys拼写/绑定尚未联调**，不能把响应的doc_no直接当作全部请求键。其他项目、额外允许字段可用通用JsonNode入口，但不得猜测。
- SF_DATA_COLLECT Read的两个明细路径没有外部Alias，不生成猜测的父集合字段；原始对象保留，见生成清单的`unbound=true`。MO_RECEIPT Read原定义Alias `is_generate_org_ledger_entry `末尾有空格，JsonProperty原样保留，不自动trim，真实部署拼写待确认。
- **兼容性：** MO与其他分组均改为直接返回业务结果，需更新调用方返回类型并移除外层判断；失败统一catch E10Exception。五个数量getter由BigInteger改BigDecimal需适配；E10DataRequest/E10DataKeysRequest允许类型化子类。HTTP协议、身份配置和通用execute保持不变。

```java
// 离线构造示例，不代表该单据满足ERP必填条件；本示例不发送创建请求。
com.fasterxml.jackson.databind.ObjectMapper json = new com.fasterxml.jackson.databind.ObjectMapper();
com.lixin.capability.digiwin.e10.contract.mo.MoContract.CreateData data =
        new com.lixin.capability.digiwin.e10.contract.mo.MoContract.CreateData();
data.setOmSiteId(json.getNodeFactory().textNode("<由调用方提供>"));
data.setPlanQty(json.getNodeFactory().textNode("1.25")); // 保留调用方确认的wire表示。
com.lixin.capability.digiwin.e10.contract.mo.MoContract.CreateRequest typedRequest =
        new com.lixin.capability.digiwin.e10.contract.mo.MoContract.CreateRequest();
typedRequest.setRecords(java.util.Collections.singletonList(data));
// 如已确认采用该项目：typedRequest.setDataExchangeProjectId(MoContract.CREATE_PROJECT_ID);
// 明确授权写操作后才调用 moGateway.mo().create(typedRequest)。
```

字段/项目/未绑定路径清单见`scripts/e10-mo-generated-contracts.json`；生成工具为`generate-e10-gateways.py`与`e10_mo_contracts.py`。只生成MO：

```bash
python3 scripts/import-e10-integration-objects.py --group OAPI_MO --check
python3 scripts/generate-e10-gateways.py --group OAPI_MO
python3 scripts/generate-e10-gateways.py --group OAPI_MO --check
```

## 公共 Query / Operation 契约

公共模型位于`com.lixin.capability.digiwin.e10`，与具体业务DTO分离：

```java
E10QueryParameter query = E10QueryParameter.builder()
        .pageSize(20).pageNo(1).isGetSchema(false).isGetCount(false).build();
E10Response raw = client.execute(queryServiceName, query.toParameterNode());
E10QueryResult result = E10QueryResult.from(raw);
JsonNode rows = result.getRows();
JsonNode cnt = result.getCnt(); // 缺失时为MissingNode，不补0。

// 对已收到的操作类Gateway响应，只在HTTP成功后提取公共业务结果：
if (operationResponse.isHttpSuccess()) {
    E10OperationResult operation = E10OperationResult.from(operationResponse.getTransportResponse());
    boolean businessSuccess = operation.isSuccess();
    // getExecutionStatus()/getItemStatus()分别表示整体与逐项状态。
    // getErrors()是Optional只读列表；E10ItemError的message/data/stack均保留为JsonNode。
}
```

- `E10QueryParameter`不可变；Builder默认20条、第1页、两个false、空conditions/orders，是库的本地策略，不是官方默认/上限。pageSize/pageNo本地要求正数，可覆盖；不定义过滤操作符、不做业务过滤。条件/排序及`toParameterNode()`均防御性复制，输出六个已验证字段，不包std_data、不注入queryProjectID。原`E10QueryRequest`仍是无自动默认值的可变Gateway请求，两者用途及默认策略不同。
- `E10QueryResult.from(E10Response)`显式要求parameter对象及rows数组。rows缺失、null、类型错误分别报告固定本地原因的PROTOCOL，并保留原响应，可从原节点结构区分；空rows合法。cnt保持原始JsonNode，缺失、null及原值可区分，不擅定所有接口的数量类型。
- `E10OperationResult.from(E10Response)`只解析已收到的响应，不发送HTTP。要求result对象；success/error可缺失/null/数组，字段缺失不伪造成空数组。getSuccess/getErrorNode/getResult/getParameter/getResponse保留原始结构；getErrors仅error数组存在时返回Optional只读列表，包括合法空数组。两个空数组或无分类项保持UNKNOWN，不能判成功。
- OperationResult沿用原ExecutionStatus/ItemStatus，只有整体SUCCESS且逐项ALL_SUCCESS时isSuccess为true。Client/Gateway的业务失败或部分成功均从exception.getResponse调用同一解析器，保留全部批量成功/失败项，不要求docNo，不覆盖原执行码。正常Gateway调用方不需要重复判断业务状态。
- `E10OperationResult.requireSuccess(Function<JsonNode,T>)`要求明确success数组并返回只读列表；缺失/null抛PROTOCOL。`mapSuccess(Function<JsonNode,T>)`显式映射全部success项并返回Optional只读列表；不依赖整体成功状态，映射失败为PROTOCOL且保留原始响应。它不触发HTTP，不猜success项包装。
- `E10ItemError`保留完整错误及未知字段。message/stack按已见字符串结构解析，可缺失/null；其他类型明确报错，完整原文仍在原响应中，不强制转换或只保留第一条错误。data保留任意JSON及其字符串数字/布尔字符串/嵌套结构，不把工单明细写进公共类。
- stack/data/远端message可能敏感，只允许显式读取；默认toString不包含这些值，不把.NET堆栈转成Java异常。公共提取失败抛PROTOCOL并保留原始E10Response；原始调用能力、错误码及HTTP资源行为不变。

真实响应衍生Fixture只用于离线验证，凭据、业务值及完整服务端堆栈已脱敏。范围与验收见[公共契约实现报告](../docs/reviews/digiwin-e10-oapi-common-contract-implementation.md)。

## 请求协议

- 固定 POST，Content-Type=application/json、digi-type=sync、digi-data-exchange-protocol=1.0。
- Host 字段 ver/prod/timezone/ip/id/lang/acct/timestamp；Service 字段 prod/ip/name/id。name 为调用参数原值，当前只接受1–200个 ASCII 字母、数字、下划线、点或连字符。
- timestamp 使用 clock.instant 转 host.timezone offset，格式 yyyyMMddHHmmssSSS；不可缓存可变 Host。
- 两份 Header JSON 各序列化一次，同一原字符串发送并计算 `UPPER_HEX(MD5(UTF8(H + S)))`。非 ASCII Header 值转义为 JSON Unicode 转义；不额外拼 secret/Body/URL，不声称是已获官方证明的安全签名。
- Body 仅增加 `std_data.parameter`。传入 Object/Array JsonNode；顶层 null/标量和已含 std_data 的对象被拒绝。保留字段名/类型/Null/空字符串/空数组，不固化业务操作结构。不要在调用取快照时并发修改输入。
- 不增加未经验证的 ERP Header；本地 correlationId 不发送到 ERP。
- 明确禁用重试、重定向和自动认证，无 Cookie 管理，无 Token 流程。

## 通用 execute 的响应与错误处理（Gateway返回规则见上节）

E10Response 的 getter：`getHttpStatus/getExecution/getParameter/getRawResponse/getCorrelationId/getStatus/isSuccess/getExecutionStatus/getItemStatus`。parameter 为防御性副本；缺失返回 MissingNode，未知结构原样保留；不强制 rows/cnt/result。浮点数按 BigDecimal 解析。

E10Execution 的 getter：`getCode/getSqlCode/getDescription/getTokenId`；除 code 外可缺失/null。tokenId 只是响应字段，绝不能当登录 Token。

两个状态维度必须分别读取，不得仅靠异常文本或 legacy getStatus 推断逐项结果：

| 维度 | 映射 |
| --- | --- |
| ExecutionStatus | execution.code 字符串0 → SUCCESS；已知-1 → FAILURE；其余非零/未知码 → UNKNOWN。原始 code 仍完整保留 |
| ItemStatus | success/error 均非空 → PARTIAL_SUCCESS；仅error非空 → ALL_FAILED；仅success非空 → ALL_SUCCESS；无result → NOT_APPLICABLE；畸形或无法确定条目 → UNKNOWN |

present result 必须为对象；success/error 非null时必须是数组，缺失/null按无该类条目处理。result=null/数组/标量、success/error类型错误、result对象无任何分类条目（包括两空数组），均为ItemStatus.UNKNOWN并抛PROTOCOL。可解析的原始execution、完整parameter和原文保留在异常getResponse中。

仅HTTP 2xx + ExecutionStatus.SUCCESS + ItemStatus.ALL_SUCCESS/NOT_APPLICABLE为成功。ExecutionStatus.FAILURE/UNKNOWN抛EXECUTION；execution成功但ItemStatus.PARTIAL_SUCCESS/ALL_FAILED抛RESULT_ERROR。逐项畸形PROTOCOL优先于execution失败；完整合法混合结果即使execution=-1也保留ItemStatus.PARTIAL_SUCCESS，绝不能把整体失败提升为成功。空204/205或缺std_data/execution/code仍不成功。

兼容保留原getStatus、isSuccess、既有Status枚举值及异常Reason。新增两个getter及枚举；legacy Status增加PROTOCOL_FAILURE。legacy映射优先逐项UNKNOWN→PROTOCOL_FAILURE，再整体非SUCCESS→EXECUTION_FAILURE，之后映射PARTIAL_SUCCESS、RESULT_ERROR、SUCCESS。旧enum switch应覆盖新增值。execution=-1混合结果的legacy值仍为EXECUTION_FAILURE，独立ItemStatus才是PARTIAL_SUCCESS。

一旦取得非2xx，主要Reason必须为HTTP_STATUS，优先于诊断正文失败并保留HTTP状态。可选正文仍受大小限制，不解析JSON；完整解码原文可通过getRawResponse读取，否则不伪造原文，cause保存E10Exception（如JSON_PARSE/PROTOCOL）或IOException。诊断未读全时Outcome=UNKNOWN，完整收到时RESPONSE_RECEIVED；已知HTTP失败不会被诊断超时覆盖成TIMEOUT。HTTP 2xx仍严格JSON/UTF-8校验；200非法UTF-8仍为JSON_PARSE。

统一 E10Exception：

| Reason | 含义 |
| --- | --- |
| CONFIGURATION / INVALID_REQUEST / CLOSED | 配置、参数、生命周期错误 |
| CONNECTION / TIMEOUT | 网络失败、阶段或整体网络超时 |
| HTTP_STATUS | 已知非2xx，包括3xx/401/403/429/5xx；正文错误仅作cause，不改变主要Reason |
| JSON_PARSE | 无法解析 JSON、重复键/多根值或 UTF-8 无效 |
| PROTOCOL | 缺必要结构/字段、code类型错误、result/条目类型错误或无法分类、2xx响应超过限制 |
| EXECUTION | execution.code非0，含未知值 |
| RESULT_ERROR | result.error非空，可能部分成功 |

读取 `getReason/getOutcome/getHttpStatus/getCorrelationId/getCause` 处理分类。`getResponse` 在 execution/item 失败及可解析的逐项畸形时保留解析结果；HTTP/协议/JSON异常在适用时保留 `getRawResponse`，不会编造原文或以截断文本代替原文。原始响应仅按 UTF-8 完整解码；编码无效/超限时不返回原文。超限先abort当前请求并丢弃该连接，再退出读取；不依赖实体流close消费尾部。正常读取EOF的连接仍支持池复用；只丢弃本次异常连接，不关闭Client或其他租约。

Outcome：NOT_SENT 是校验/关闭/确定未发送的连接失败；UNKNOWN 是投递结果不明；RESPONSE_RECEIVED 只是收到了完整响应，不是业务落库保证。任何写入可能已有副作用，不得对超时、断连、错误响应自动重试。

## 安全与验证边界

默认不输出报文；仅 DEBUG 元数据。rawResponse、parameter、description、tokenId 和 cause 可能含敏感诊断数据，不要直接写日志、返回前端或序列化异常。不要启用 Apache wire/header 日志。

默认测试只用本地 Mock Server 验证。禁止运行 ktg-mes 真实创建测试，不读取业务库。测试命令 `mvn -q -pl lixin-common-capability-digiwin-e10 -am test`。

UTF-8 摘要/Body/响应、Header Unicode 转义、timestamp offset、必填身份及官方错误码仍需目标网关联调；不能把离线测试表述为真实 ERP 验收。不得将历史源码架构作为新业务项目的标准。


## Phase 2 只读联调入口（测试工具，不是业务 API）

`E10OapiLiveReadIT` 默认禁用且不被普通 Surefire `mvn test` 选择。必须显式 `-Dtest=E10OapiLiveReadIT` 并设置精确的 `E10_IT_ENABLED=true` 才运行。不得将跳过当作验收通过，当前真实验证状态以 `docs/reviews/digiwin-e10-oapi-live-read-verification.md` 为准。

只使用环境变量：`E10_IT_ENDPOINT`、`E10_IT_HOST_VER/PROD/TIMEZONE/IP/ID/LANG/ACCT`、`E10_IT_SERVICE_PROD/IP/ID`（斜杠代表分别展开前缀的多个变量）。无身份默认值；HOST_ID必须存在但可为空，其余非空。完整endpoint须匹配本轮指定TARGET；service.id原值传递，service.ip允许逻辑标识。操作者必须先确认身份、最终账套、权限，禁止用旧配置或截图补全缺失字段。

入口当前固定 `e10.oapi.item.list.data.query.get`，只一次execute，parameter当前为page_size=5/page_no=1/is_get_schema=false/is_get_count=false/conditions=[]/orders=[]，不传queryProjectID；字段名来自用户提供的工具成功报文，并经本次Java只读调用成功验证，不能推广为所有接口schema。不扩页、不改其他接口、不创建业务DTO。连接/借连接/读取/整体网络超时3000/3000/10000/15000ms，1MiB响应上限、最大连接1，关闭自有资源；底座仍无重试/重定向。失败后停止，禁止循环运行；本轮一次正式请求，只有证实本地配置错误并修复后允许一次受控复验。

显式命令见README；Maven的`-o`不代表IT不访问网络。常规模块/全量回归不选择任何真实IT。默认诊断输出不含身份/摘要/原始远端描述/token_id值/业务正文，仅稳定分类、状态、耗时、受限数字execution/sql_code（其他值隐藏）、固定成功描述分类、token_id存在性及结构统计；不保留真实raw文件。响应在内存中比较parameter树和execution已知字段，rows为空允许，cnt可缺。未观察到的字段类型、额外认证、时间/摘要兼容性不能因入口存在或离线通过就宣称真实验证完成。


## Phase 2.1 测试诊断约束

`E10_IT_DIAGNOSTICS=true`只属于真实IT/test辅助类，不能增加到Library API或通用日志配置。它单独不触发HTTP；必须另行明确授权真实请求、显式选择IT且 `E10_IT_ENABLED=true`。Phase 2.1阶段只有离线回环重放；后续真实调用另有用户明确授权，不能因诊断准备完成就自动重试旧调用。

默认错误description仍隐藏。双开关均精确小写true才允许固定安全摘要：输入≤1024个UTF-16代码单元、输出≤96字符；超限整段隐藏，控制字符过滤，已知身份/IP/URL/疑似凭据清理后仍不回显任意远端文本。只输出固定 `SUMMARY_*_MENTION`（参数/权限/签名/时间戳/服务不存在/内部执行错误词组命中）；它不是根因判定。JSON/HTTP描述和无法安全识别的内容继续隐藏，禁止为提高可读性直接打印剩余字符串。

结构化字段来自E10Exception.getResponse：HTTP、elapsedMs、Reason、Outcome、code/sql_code、description安全摘要、ExecutionStatus和ItemStatus。无response时状态UNAVAILABLE，缺HTTP仍可记录null；数值code与已知身份完全相同也隐藏。不解析异常message，不输出cause/堆栈、原始报文、Header、digi-key、Token值或人员/单据。不保存或上传诊断报文，不增加配置来源，不改变底座协议、异常、重试、认证或日志策略。离线重放中的模拟描述不得当作历史真实失败原因。

本地catalog只提供name/alias/default，没有required/type证明；禁止因queryProjectID默认值或snake_case alias就自动改候选Body。后续用户已授权继续只读尝试，当前IT已切换为通用品号Query；具体授权与早期3次失败见联调报告第12节，随后成功实证见第13节。不得把历史“本阶段禁止调用”视作这次授权后的实证，也不得将新授权扩展到写入或其他账套猜测。


## 授权后的Header对照入口

`E10OapiHeaderParityIT`显式运行时复用E10_IT_ENABLED和完整身份环境变量，但目的地始终是127.0.0.1随机端口，完全不请求ERP。它使用真实Client验证截图参考服务/通用品号服务的Header字段、原JSON字符串和实际收到的H+S的UTF-8大写MD5。默认Maven不选择IT；输出仅固定服务名及布尔结果，不能打印断言的expected/actual身份字符串，不输出旧截图digest或timestamp。不得将本地摘要一致性标记为服务端签名验收。

诊断现在还支持双开关下的固定indicators词典标签（如SERVICE、RUNTIME、PARAMETER、QUERY_PROJECT_ID），仅表明词语命中，不输出描述子串，不推断根因。正式Library无新API/协议变更，无自动重试。每次真实IT仅发一次；手工受控复验需符合当前明确授权和数据范围，已取得官方工具成功报文，并按其snake_case字段完成Java成功复验；当前已停止追加ERP调用。


用户提供的原始Header文本向量已按H+S验算MD5匹配；实际身份/摘要不落盘。该向量timestamp为16位，Client当前仍生成17位新timestamp，不自动采用旧模板值，不将本地摘要一致性当作服务端成功。随后工具成功Body和Java成功响应已补齐：Java17位新timestamp可用于当前服务，不据此改为旧16位模板。


## 当前成功实证的限制

用户提供的工具成功Body使用snake_case，未传queryProjectID；Java IT缩为第一页5条后获得HTTP200、字符串code0及5条rows，execution/parameter保留校验通过。测试入口只修改wire参数，通用Client/摘要/17位新timestamp/公开API不变。禁止在SDK中自动改字段名或补业务参数；调用方必须提供目标服务已确认的wire schema。真实业务内容、token_id、人员、品号值不落盘，不把示例字段/业务接口加入Library。成功仅限本次OAPI_IM_ITEM只读查询和确认身份，不证明其他账套、接口或写入安全。


本次Query已验证name/alias含义：name为元数据参数名，alias为当前服务对外JSON字段名；调用方构造JsonNode时按alias原值提供，不能只复制name或统一做snake_case转换。其他服务仍需对应schema/成功Body证据；default不是强制发送标记。
