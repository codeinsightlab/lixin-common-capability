# 鼎捷 E10 Client 与业务结果 Gateway 接入契约

适用于业务项目接入 `lixin-common-capability-digiwin-e10`，或 AI 为调用方编写接入代码。以当前源码及 [README](../README.md#鼎捷-e10) 为准；历史联调授权与阶段报告不构成新一轮 ERP 调用授权。

**当前阶段已暂停开发和协议研究。** 8项已知操作的生命周期为`DEFERRED`、契约状态为`CONTRACT_UNVERIFIED`，共10个额外项目属性尚未确认外部JSON绑定，类型化请求不完整。状态仅为元数据及API文档标记，不改变既有调用能力。不得因发现这些Known Limitations自动研究DCXML、修复绑定或请求ERP；恢复须有用户明确的新阶段指令。详见[阶段性收尾报告](../docs/reviews/digiwin-e10-stage-closeout.md)。

## 1. 先选择调用入口

- 常规业务使用分组 Gateway：`gateway.mo().query(request).getRows()`；非 Query 操作使用 `getRecords()`。SDK 已完成 HTTP、OAPI 执行状态、逐项结果及已知结构校验，正常返回就是本次调用的成功结果。
- 不要求业务代码拼 Header、信封或 serviceName，不再逐层调用 `isHttpSuccess()` / `requireBusinessResponse()`。失败、部分成功和结果未知统一处理 `E10Exception`，不得返回空集合掩盖异常。
- 需要未建模的已确认项目时才使用底层 `E10OapiClient.execute(serviceName, parameter)`。它执行相同公共协议与状态检查，但不替代具体业务字段校验。
- SDK 不负责业务落库、业务幂等、业务状态机或多接口编排。一次成功返回不代表跨系统事务提交或后续状态流转已完成。

这是 Java 8 独立 JAR，无 Spring 自动装配、application.yml 配置前缀，也未加入 all-starter：

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-digiwin-e10</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

## 2. 最小外部调用模板：查询工单

以下类可直接编译；初始化参数由调用方提供已确认配置。定义方法不会发送请求，调用 `queryMo` 才发送一次查询。客户端按应用生命周期复用并在退出时关闭，不要每次查询新建连接池。

```java
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.lixin.capability.digiwin.e10.E10Host;
import com.lixin.capability.digiwin.e10.E10OapiClient;
import com.lixin.capability.digiwin.e10.E10Service;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10QueryBusinessResponse;
import com.lixin.capability.digiwin.e10.response.mo.MoQueryRow;
import java.util.List;

public final class E10UsageExample {
    public static E10OapiClient newClient(String endpoint, String ver,
            String callerProduct, String timezoneOffset, String callerIp,
            String callerId, String language, String erpAccount,
            String serviceProduct, String serviceIdentifier, String finalServiceId) {
        return E10OapiClient.builder()
                .endpoint(endpoint)
                .host(new E10Host(ver, callerProduct, timezoneOffset, callerIp,
                        callerId, language, erpAccount))
                .service(new E10Service(serviceProduct, serviceIdentifier, finalServiceId))
                .connectTimeoutMillis(3000)
                .connectionRequestTimeoutMillis(3000)
                .responseTimeoutMillis(10000)
                .requestTimeoutMillis(30000)
                .maxConnections(20)
                .maxResponseBytes(4 * 1024 * 1024)
                .build();
    }

    public static List<MoQueryRow> queryMo(E10OapiClient client) {
        OapiMoGateway gateway = new OapiMoGateway(client);
        E10QueryRequest request = new E10QueryRequest();
        request.setPageSize(20);
        request.setPageNo(1);
        request.setIsGetSchema(false);
        request.setIsGetCount(false);
        request.setConditions(JsonNodeFactory.instance.arrayNode());
        request.setOrders(JsonNodeFactory.instance.arrayNode());
        return gateway.mo().query(request).getRows();
    }

    public static E10QueryBusinessResponse<MoQueryRow> queryMoWithCount(
            OapiMoGateway gateway, E10QueryRequest request) {
        request.setIsGetCount(true);
        return gateway.mo().query(request);
        // 调用方在同一个结果上读取getRows()和getCnt()，无需重复请求。
    }
}
```

- `mo()` 是 `OAPI_MO_MO`，`moReceipt()` 是 `OAPI_MO_MO_RECEIPT`；根类是 `OapiMoGateway`，不是一个平铺所有操作的 Gateway。
- `getRows()` 是只读列表，合法空查询得到空列表。`getCnt()` 返回原始 JsonNode：缺失为 MissingNode，JSON null 为 NullNode，不补 0，不保证所有服务均返回相同数值类型。
- 示例只查询第一页。SDK 不自动翻页，不定义过滤操作符；按对应服务证据构造 conditions/orders，禁止猜测条件结构。
- `MoQueryRow.getDocNo()` 返回 String，`getPlanQty()` 返回 BigDecimal；缺失字段不补业务默认值。

## 3. 查找其他网关、请求与响应

保留原目录三级结构：`OAPI 分组 → 服务类型 → 操作`。包根为 `com.lixin.capability.digiwin.e10`。

| 需要查找 | 位置与规则 |
| --- | --- |
| 分组入口 | `gateway/Oapi*Gateway.java`；18组包为 am/ap/ar/bm/bpm/cms/cnnm/cp/cst/ep/eqt/gl/im/mo/po/qm/sd/sf |
| 服务类型与方法 | `gateway/{group}/*Gateway.java`；查看函数注释、`@E10OapiType` 和 `@E10OapiOperation` 的真实服务名 |
| Query 请求 | `request.E10QueryRequest`，公共字段来自 `E10BaseRequest` |
| Query 行 | `response/{group}/*QueryRow`；品号使用 `response.E10Item` |
| 交换请求、数据及响应 | `contract/{group}/XxxContract` 内的 `OperationRequest`、`OperationData/Key`、`OperationResponseData` 及明细类 |
| Query 返回 | `E10QueryBusinessResponse<T>`：`getRows()` / `getCnt()` |
| 非 Query 返回 | `E10OperationBusinessResponse<T>`：`getRecords()`，包括 Read |

操作名首字母小写，如 `query`、`read`、`create`、`confirm`、`disConfirm`；`Void` 使用 `voidOperation`。实际方法签名决定使用 `E10QueryRequest`、`E10DataKeysRequest` 或 `E10DataRequest`；生成的操作请求是这些公共类的子类。

**不要凭服务名猜参数或 DTO。** 先查现有方法和对应 Contract，再按需读取 [IntegrationObjects 资料入口](../docs/contracts/digiwin-e10/README.md)。ZIP/DCXML 是主来源，CSV/JSON 是索引摘要，真实样本补充运行表示；Alias 才是对外字段名，不能把内部 Name 直接当作外部字段，也不能统一机械转 snake_case。

```bash
# 在仓库根目录执行；只读定义，不生成Java、不发送HTTP。
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show exchange --operation Create
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show query
```

## 4. 请求字段与类型化构造

字段及getter/setter注释同步显示已有中文含义与外部Alias。交换映射Description缺失时，仅复用同一类型、相同完整内部属性Path且含义唯一的Query列DisplayName；不按英文Alias猜翻译，不跨类型套用。此关联只补说明，不改变请求/响应字段、JSON类型、必填性或协议绑定。

| Java 字段 | 外部别名 | 规则 |
| --- | --- | --- |
| queryProjectId | queryProjectID | Query 方案；不自动注入默认方案 |
| dataExchangeProjectId | dataExchangeProjectID | 交换方案；Contract 提供 `*_PROJECT_ID` 常量，需显式选择 |
| pageSize / pageNo | page_size / page_no | Integer；无自动默认值 |
| isGetSchema / isGetCount | is_get_schema / is_get_count | Boolean，未提供与 false 可区分 |
| conditions / orders | conditions / orders | JsonNode，内部结构不推测 |
| dataKeys | data_keys | E10DataKeysRequest，按目标操作的定位器提供 |
| datas | datas | E10DataRequest，按目标项目交换 Alias 提供 |

Java 字段用驼峰，DTO 通过显式 `@JsonProperty` 输出准确 Alias。Java null 省略；JsonNode 的 NullNode 显式发送 JSON null。Gateway 发送前拒绝当前操作不支持的非空公共参数，抛 `INVALID_REQUEST / NOT_SENT`。

下面只构造创建参数，不发送写请求，也不是 ERP 必填字段清单：

```java
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.lixin.capability.digiwin.e10.contract.mo.MoContract;
import java.util.Collections;

public final class E10SkillInputExample {
    public static MoContract.CreateRequest build() {

    MoContract.CreateData data = new MoContract.CreateData();
    data.setOmSiteId(JsonNodeFactory.instance.textNode("<由调用方提供>"));
    data.setPlanQty(JsonNodeFactory.instance.textNode("1.25")); // 示例保留字符串表示。
    MoContract.CreateRequest request = new MoContract.CreateRequest();
    request.setRecords(Collections.singletonList(data));
    // 已确认使用该项目时才设置：
    // request.setDataExchangeProjectId(MoContract.CREATE_PROJECT_ID);
    // 本示例不调用create；实际写入需另行明确授权并核对业务必填。
    return request;
    }
}
```

- `setRecords` / `setKeys` 设置时生成独立 JSON 快照；之后修改数据 DTO 不会更改已设置正文。Request、Builder 可变，不承诺线程安全，执行取快照时不得并发修改。
- 已定义的嵌套集合使用对应明细 DTO；交换标量保留 JsonNode，不擅自将字符串数字、`"False"`、日期转成 JSON 数值、布尔或 Java 日期。
- Query 的明确 Decimal/Int32/Boolean 分别映射 BigDecimal/BigInteger/Boolean；无明确类型时仅在有观察证据后收窄，否则保留 JsonNode。
- 字段白名单不是必填清单，default 不是必须发送标记。不补齐未返回列，不猜业务枚举或服务端默认行为。
- 用户确认的简单审核/删除单据键为 `DOC_NO`。不得推广到所有服务；复合定位键使用对应 Contract，内部定位属性与真实 data_keys 绑定仍需目标环境确认。请求定位键与响应 doc_no 不能互相替代。

## 5. 失败、部分成功与未知结果

SDK 正常返回前已校验成功状态，调用方无需再次检查业务成功。失败按 `E10Exception.getReason()` 和 `getOutcome()` 分类，不能解析异常文本决定业务分支。

| Reason | 调用方应理解的含义 |
| --- | --- |
| CONFIGURATION / INVALID_REQUEST / CLOSED | 配置、参数或客户端生命周期错误 |
| CONNECTION / TIMEOUT | 连接或超时失败；结合 Outcome 判断是否可能已投递 |
| HTTP_STATUS | 已取得非 2xx，包括 3xx、401、403、429、5xx；保留 HTTP 状态，正文诊断错误不能覆盖它 |
| JSON_PARSE | 2xx 的非法 UTF-8、非法 JSON、重复键或多根值 |
| PROTOCOL | 必要结构/类型错误、未知逐项结构、响应超限或具体 DTO 映射不符合已知结构 |
| EXECUTION | execution.code 非成功，包括未知值 |
| RESULT_ERROR | execution 成功但逐项有错误，包含部分成功 |

`getHttpStatus()` 可能为 null；没有 HTTP 响应时不伪造状态码。`getResponse()` 也可能为 null；存在时保留原始 execution、完整 parameter 与成功/失败项。`getRawResponse()` 仅在受限范围内完整 UTF-8 解码后可用，不提供截断正文。

| 状态维度 | 映射 |
| --- | --- |
| ExecutionStatus | 字符串 `"0"` → SUCCESS，已知 `"-1"` → FAILURE，其余非零码 → UNKNOWN；原始 code 保留 |
| ItemStatus | success/error 均非空 → PARTIAL_SUCCESS；仅 error 非空 → ALL_FAILED；仅 success 非空 → ALL_SUCCESS；无 result → NOT_APPLICABLE；畸形或无法分类 → UNKNOWN |
| Outcome | NOT_SENT：确定未发送；UNKNOWN：结果不明；RESPONSE_RECEIVED：收到完整响应，不代表数据库提交保证 |

公共解析先拒绝逐项畸形（PROTOCOL），再检查整体执行（EXECUTION），最后检查逐项失败（RESULT_ERROR）。因此 execution=-1 且混合成功/失败时 Reason=EXECUTION，ItemStatus 仍是 PARTIAL_SUCCESS；不能因存在 success 提升整体状态。

result 为 null/非对象、success/error 非 null 且非数组、两类均没有条目（包括两个空数组）都不能判成功。HTTP 204/205 空正文也不是合法 OAPI 成功。Query 还必须有合法 rows 数组；交换操作还必须符合已知 result/success 项结构。

需要核对部分成功时，可在捕获异常的业务处理路径中读取公共提取器，**不重新发送 HTTP**：

```java
import com.lixin.capability.digiwin.e10.E10Exception;
import com.lixin.capability.digiwin.e10.E10OperationResult;
import com.lixin.capability.digiwin.e10.E10Response;

public final class E10SkillPartialExample {

    // 辅助方法：调用方在catch(E10Exception failure)中有意选择部分结果核对时使用。
    public static E10OperationResult partialResult(E10Exception failure) {
        E10Response response = failure.getResponse();
        if (response == null || response.getItemStatus() != E10Response.ItemStatus.PARTIAL_SUCCESS) {
            throw failure;
        }
        try { return E10OperationResult.from(response); }
        catch (E10Exception diagnosticFailure) {
            failure.addSuppressed(diagnosticFailure);
            throw failure;
        }
    }
}
```

- `getSuccess()` / `getErrorNode()` 保留完整原始节点；`getErrors()` 是 Optional 只读列表，含每项原始 message/data/stack；字段缺失/null 不伪造为空数组。
- `mapSuccess(Function)` 可显式映射已有成功项，不提升整体状态，也不触发补偿或重试。`error.data` 不保证与成功项同结构，不能直接套成功 DTO。
- 提取器自身遇到畸形条目会抛 PROTOCOL；原始异常的 `getResponse().getParameter()` 仍保留全部数据。诊断提取失败不能覆盖正在处理的原始调用失败。
- UNKNOWN、部分成功或失败的写操作禁止盲目重放；由业务方核对 ERP 实际结果、安排补偿。不得 catch 后返回 null、false、空列表或成功 DTO。
- 建议普通日志只记录 Reason、Outcome、HTTP 状态、correlationId。rawResponse、parameter、远端 description、tokenId、cause 和 .NET stack 可能含敏感数据，不能直接写日志、返回前端或序列化异常；不要启用 Apache wire/header 日志。

## 6. 生命周期、协议与诊断入口

- 构造后的 Client 可并发复用，所有 Gateway 共享调用方 Client，不创建或关闭连接池。调用方退出时 `close()` 关闭自有连接池/调度器并中止进行中的请求；重复关闭无副作用，关闭后调用抛 CLOSED。
- Builder 必填完整 endpoint、E10Host、E10Service；身份全部显式提供，仅 host.id 允许显式空字符串。timezone 为合法 UTC offset（如 +8）；service.ip 可以是逻辑标识，service.id 原样发送不加后缀。**OAPI_MO 等分组不是 service.id 或 service.ip。**
- endpoint 为完整 HTTP(S) URL，不允许 userinfo/fragment，不拼接服务名。固定 POST、Content-Type=application/json、digi-type=sync、digi-data-exchange-protocol=1.0；digi-service.name 由 Gateway 方法决定。
- Host Header 字段为 ver/prod/timezone/ip/id/lang/acct/timestamp；Service 为 prod/ip/name/id。对实际发送的两份 JSON 原字符串按 `UPPER_HEX(MD5(UTF8(hostJson + serviceJson)))` 计算 digi-key；不拼 secret/Body/URL，不宣称该摘要是安全签名。非 ASCII Header 字符使用 JSON Unicode 转义。
- 默认 Clock.systemUTC；timestamp 按 host.timezone 生成 yyyyMMddHHmmssSSS（17位）。同毫秒可能相同，不承诺单调时间或 Nonce。
- 自动包裹唯一 `std_data.parameter` 信封。底层 execute 只接收内层 Object/Array JsonNode；拒绝顶层 null/标量和已含 std_data 的对象，不自动改字段名或注入业务参数。本地 correlationId 不发给 ERP。
- 默认建连/借连接/读取/整体网络超时为 3000/3000/10000/30000ms，最大连接20、响应上限4MiB；Builder 对应值均须大于0，可显式调整。
- 响应超限先 abort 当前请求并废弃该连接，不依靠 InputStream.close 消费剩余正文；不保存截断原文。正常读完的连接可复用，异常不关闭整个 Client 或其他租用连接。
- 非2xx始终以 HTTP_STATUS 为主；非法编码、空正文、超限、诊断读取失败不覆盖状态，cause 可保留辅助失败；诊断未读全时 Outcome 可为 UNKNOWN。2xx 保持严格 UTF-8/JSON/协议校验。
- 禁用自动重试、重定向、Cookie 管理及自动认证，不提供 Token 获取/刷新。execution.token_id 只是响应字段，不能当登录 Token 使用。无数据库、Redis、FactoryContext、MES Adapter、运行时 DCXML 解析或业务状态机。
- 响应 DTO 不可变，列表只读；JsonNode 读出防御性复制，未知字段及缺失/null 区别保留在原始对象。`getRawResponse()` / `getTransportResponse()` 是显式诊断能力并标 JsonIgnore，正常业务无需读取。

高级调用仅按需使用：`E10QueryParameter.builder()` 是不可变公共查询参数（本地默认20/1/false/false/空条件排序，不代表官方默认）；与无自动默认值的 Gateway `E10QueryRequest` 不同。`E10QueryResult.from(E10Response)` 提取原始 rows/cnt；`E10OperationResult.from(E10Response)` 提取 result。它们不发送请求。legacy `E10Response.getStatus()/isSuccess()` 仍保留，但新诊断应分别读取 ExecutionStatus/ItemStatus，避免丢失部分成功维度。legacy Status 含 PROTOCOL_FAILURE；旧 enum switch 需覆盖新增值，execution=-1 的混合结果在该合并视图仍为 EXECUTION_FAILURE。

## 7. 覆盖范围、缺口与兼容性

- 18组、211类型、1022操作已有入口：210个 Query、812个非 Query。208个有独立定义的类型生成207个 Query 行 DTO、803个交换操作契约；一个已定义类型没有 Query，不生成空类。
- `OAPI_AP_EXP_PAYABLE_DOC`、`OAPI_BPM_GP_SIGN_INFO`、`OAPI_CP_MDS` 缺少独立定义，共12操作仍使用公共请求与 List<JsonNode>，不能宣称业务字段已完整建模。例：`new OapiCpGateway(client).mds().query(request).getRows()`。
- 另有8个键值操作、10个Request.Properties属性的外部绑定未闭合（AP员工报销/借款ReqConfirm、PO/SD供应商/客户相关ReqConfirm或ReqApproval）。ZIP证明项目声明和交换Alias，但只提供data_keys服务参数及.NET处理器类型引用，不能确认这些属性是否由客户端传入、内部键名或Alias及其逐项JSON路径；不擅自合并到Key DTO，不宣称这8项契约完整。生成清单以lifecycleStatus=DEFERRED、contractStatus=CONTRACT_UNVERIFIED、unresolvedRequestProperties、jsonPath=null和REQUEST_PROPERTY_WIRE_BINDING_UNRESOLVED记录，详见[修复报告](../docs/reviews/digiwin-e10-gateway-contract-p2-fixes.md)。
- 13条明细路径缺父级外部 Alias，以 `COLLECTION_ALIAS_MISSING` / `unbound=true` 标记，不猜集合字段。完整清单见 [Gateway 报告第12节](../docs/reviews/digiwin-e10-oapi-gateway-implementation.md#12-2026-10-17-追加全分组推广评估与实现)及 `scripts/e10-generated-contracts.json`；按 group/type 筛选读取，勿默认加载整份大清单。
- `MO_RECEIPT Read` 的 `is_generate_org_ledger_entry ` 尾随空格按源定义保留，目标部署拼写未确认。复合定位键绑定、其他项目、必填/枚举/默认规则、日期/数值/布尔表示和部署版本均不能凭生成通过确认。
- 模型对应服务声明的默认项目。非默认自定义项目先核对字段及类型；未建模但已确认的项目可用底层 execute 保留原始 parameter。
- 结果已统一为业务 DTO。旧 `E10GatewayResponse`、`E10QueryGatewayResponse`、`E10OperationGatewayResponse`、`E10ItemQueryResponse` 和品号专用 `E10ItemBusinessResponse` 已删除；更新返回类型与异常处理后重新编译，不恢复旧分层兼容通道。
- 品号同样使用 `E10QueryBusinessResponse<E10Item>`，含66定义列与观察补充 sys_MainId。原别名 `proudct_life_cycle_name` 保留；Java 字段为 productLifeCycleName。品号三个天数字段与 MO 五个数量字段按 Decimal 改为 BigDecimal，旧调用方需适配。

## 8. 验证与维护：按当前任务选择

只写业务接入代码时无需运行生成器。修改 SDK 契约或生成模板时，同步 README、本 Skill 与测试；生成源码不要手工改字段。检查命令在仓库根目录运行，不请求 ERP：

```bash
python3 scripts/generate-e10-gateways.py --check
python3 scripts/generate-e10-gateways.py --group OAPI_MO --check
python3 scripts/import-e10-integration-objects.py --group OAPI_MO --check
# 只有明确要求重新生成时，才使用不带--check的生成命令。
```

离线 Java8 回归示例；JAVA_HOME 由当前机器提供，真实 IT 开关显式关闭：

```bash
E10_IT_ENABLED=false E10_MO_IT_ENABLED=false WXPUSHER_REAL_TEST=false \
  mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test
# 全量回归：同样关闭上述开关后运行 mvn -o -q test。
```

- 本地 Mock/Fixture 只证明路由、序列化、响应映射、状态、并发与资源行为，不证明真实 ERP 的字段接受性或写入效果。历史离线167项/E10、374项/reactor的验收见 [实现报告](../docs/reviews/digiwin-e10-oapi-gateway-implementation.md)，不视作本次重新运行结果。
- 已有真实品号 Query 成功证据见 [联调记录第13节](../docs/reviews/digiwin-e10-oapi-live-read-verification.md#13-官方成功body到java真实成功问题闭环)。Read 即使 HTTP 200、execution=0，若逐项失败也不能当成读取业务成功。全网关及写操作没有真实验收证明。
- `E10OapiLiveReadIT` 与 `E10OapiMoReadProbeIT` 是显式测试工具，普通 mvn test 不选择；真实调用还需要本轮明确授权、确认目标与完整身份、显式选择 IT 及对应精确 true 开关。不得沿用历史授权、截图或擅自读取旧项目 dev 配置补齐身份，不因 Maven -o 就认为不会联网。没有授权时只做本地验证。
- IT 身份变量为 `E10_IT_ENDPOINT`、`E10_IT_HOST_VER/PROD/TIMEZONE/IP/ID/LANG/ACCT`、`E10_IT_SERVICE_PROD/IP/ID`（斜杠表示分别展开变量）。HOST_ID 必须存在但可为空，不提供身份默认值；MO 工具另需 `E10_MO_IT_ENABLED=true`。具体预算与允许服务先读对应测试和历史报告，不扩大到写操作或自动循环重试。
- `E10OapiHeaderParityIT` 目的地仅本地回环；摘要对照通过不等于 ERP 接受请求。`E10_IT_DIAGNOSTICS=true` 仅启用测试中的固定安全摘要，不触发 HTTP、不改变 SDK 日志/API，禁止输出身份、原文、token值或任意远端描述。

文档中的全部 E10 Java 示例均为完整类；使用当前模块 JAR 与运行时依赖独立编译，仅编译、不执行示例。Java8 下在仓库根目录运行（先完成模块 package）：

```bash
mvn -o -q -pl lixin-common-capability-digiwin-e10 dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=/private/tmp/e10-runtime-classpath.txt
python3 scripts/check-e10-doc-examples.py --classpath-file /private/tmp/e10-runtime-classpath.txt --self-test
```

检查覆盖 README 的 E10 章节及 E10 Skill 的全部 Java 代码块，不使用 target/classes 或测试依赖；负向检查要求已删除的 isHttpSuccess 示例编译失败。JAVA_HOME 必须指向 Java8。本地包、依赖清单和源码契约检查不代表真实 ERP 验收。
