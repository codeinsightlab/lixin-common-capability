# 鼎捷 E10 Client 与业务结果 Gateway 接入契约

适用于业务项目接入 `lixin-common-capability-digiwin-e10`，或 AI 为调用方编写接入代码。以当前源码及 [README](../README.md#鼎捷-e10) 为准；历史联调授权与阶段报告不构成新一轮 ERP 调用授权。

## 单据生成注解

单据定义使用 `import com.lixin.capability.digiwin.e10.annotation.Schema.*;`。写入契约可用 `@Op.requiredInputs` 声明已核实的 ERP 必填路径。注解随 E10 SDK 提供，项目无需额外注解依赖。生成前核对 SDK JAR 和契约索引摘要，升级时移除旧的项目内 Schema 副本并更新定义导入。详见 [CodeGen Skill](../e10-codegen/skills/erp-document-generation/SKILL.md)。

## KTG-MES 接入前先判断新旧接口

先在 KTG-MES 按 E10 服务名、业务对象和操作查找调用方，遵守其根目录 AGENTS.md。下表只适用于 KTG-MES。

| 场景 | 处理方式 |
|---|---|
| 已有且验证过的 E10 接口，包括新页面复用旧接口 | 复用原调用链，未经明确授权不迁移。无需套用下方 SDK 示例 |
| 新增 E10 接口或已明确授权的迁移 | 在公共仓库用 `scripts/find-e10.py` 定位契约，核对实际依赖版本，按下文接入 |
| 同一流程涉及新旧操作 | 逐操作选择入口。例如已有 Query、新增 Read 时，只为 Read 接入 SDK |
| 找不到接口或字段绑定未确认 | 记录缺口，先核对定义。不得复制旧 HTTP 实现、双发或失败后切换实现重试 |

已标记 `DEFERRED` 的 8 项操作另见第 7 节。没有明确的新阶段授权，不恢复绑定研究或真实 ERP 验证。

## 1. 先选择调用入口

- 常规业务注入一个 E10GatewayRegistry，使用 `registry.get(MoGateway.class).query(request).getRows()`；非 Query 操作使用 `getRecords()`。SDK 已完成 HTTP、OAPI 执行状态、逐项结果及已知结构校验，正常返回就是本次调用的成功结果。
- 不要求业务代码拼 Header、信封或 serviceName，不再逐层调用 `isHttpSuccess()` / `requireBusinessResponse()`。失败、部分成功和结果未知统一处理 `E10Exception`，不得返回空集合掩盖异常。
- 需要未建模的已确认项目时才使用同一实例的 `registry.execute(serviceName, parameter)`。它执行相同公共协议与状态检查，但不替代具体业务字段校验。
- SDK 不负责业务落库、业务幂等、业务状态机或多接口编排。一次成功返回不代表跨系统事务提交或后续状态流转已完成。

这是 Java 8 独立 JAR，无 Spring 自动装配、application.yml 配置前缀，也未加入 all-starter：

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-digiwin-e10</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

### 初始化与释放

- 同一 endpoint 和身份组合只调用一次 `E10OapiClient.builder().endpoint(...).host(...).service(...).buildRegistry()`。校验配置并创建一个 Client、一个池，不发 HTTP。纯 Java 用 try-with-resources 包住整个工作期。不要在循环、Controller 或每次同步任务中重新创建。
- Spring Boot 2.x 按 [Spring 配置与 YAML](../docs/digiwin-e10.md#spring-配置) 和 [E10Configuration](../lixin-common-capability-digiwin-e10/src/test/java/com/lixin/capability/digiwin/e10/example/E10Configuration.java) 显式绑定，在应用侧使用 `@Bean(destroyMethod = "close")`。照 [WarehouseService](../lixin-common-capability-digiwin-e10/src/test/java/com/lixin/capability/digiwin/e10/example/WarehouseService.java) 构造器注入同一个 Registry。已有配置可直接组装 E10Host、E10Service。SDK 不依赖 Spring，不提供自动配置或动态注册。
- 通过 `registry.get(具体Gateway.class)` 按需取用。支持 18 分组和 211 业务类，最多 229 个缓存项。未知 Class 和 null 抛 INVALID_REQUEST / NOT_SENT。分组入口与 Class 入口共享实例。不要手动 new Gateway、暴露底层 Client Bean 或逐个关闭 Gateway。
- 旧的 `builder.build()` 仅用于独立 Client，由创建方关闭。Registry 没有接管外部 Client 的构造器。需要通用请求使用 `registry.execute(...)`，不要另建池。可变请求只在单次调用中使用。
- [KTG-MES 配置映射和分阶段验收](../docs/reviews/e10-lifecycle.md)。下一轮真实只读与写入分别需要授权，本地回环不构成开放证明。

### 在公共仓库定位新增接口

以下命令在公共仓库根目录运行，只读本地资料。已知服务名可直接用作检索词。

```bash
python3 scripts/find-e10.py --group OAPI_PO
python3 scripts/find-e10.py 到货单 -o Confirm
python3 scripts/find-e10.py PURCHASE_ARRIVAL -o Confirm --fields
python3 scripts/find-e10.py PURCHASE_RETURN -o Confirm --fields
python3 scripts/find-e10.py TRANSACTION_DOC -o Create --fields
python3 scripts/find-e10.py TRANSACTION_DOC -o Confirm --fields
python3 scripts/find-e10.py ITEM_WAREHOUSE_BIN -o Query --fields
python3 scripts/find-e10.py OAPI_MO_MO -o Read --fields
```

| 业务候选 | 分组和调用路径 | 请求入口 | 成功记录 |
|---|---|---|---|
| 工单列表 | OapiMoGateway.mo().query | E10QueryRequest | MoQueryRow |
| 到货单审核 | OapiPoGateway.purchaseArrival().confirm | PurchaseArrivalConfirmRequest | PurchaseArrivalConfirmResponseData |
| 采购退货审核 | OapiPoGateway.purchaseReturn().confirm | PurchaseReturnConfirmRequest | PurchaseReturnConfirmResponseData |
| 普通出库创建 | OapiImGateway.transactionDoc().create | TransactionDocCreateRequest | TransactionDocCreateResponseData |
| 普通出库审核 | OapiImGateway.transactionDoc().confirm | TransactionDocConfirmRequest | TransactionDocConfirmResponseData |
| 实时库存候选 | OapiImGateway.itemWarehouseBin().query | E10QueryRequest | ItemWarehouseBinQueryRow.inventory_qty |

1. 按中文、数据库对象名或服务别名检索，操作用 Query、Read、Create、Confirm。普通出库对应库存交易单候选，须由客户核实单据类型和出库方向。实时库存对应存货余额明细候选，不能从名称推断实时性、可用量或汇总维度。
2. 唯一命中后加 `--fields`。index.parameters 给出顶层 Alias 和原始默认值，java 给出源码位置、签名和调用路径。Query 的 queryFields 列出 Java 属性，hiddenQueryFields 仅供核对隐藏列，不能据此生成 getter 调用。交换看 exchange.projectId、request、response 及每个 path 的 fields、child、unbound。仅列已有模型。三项审核的默认项目为 Confirm_0001，创建为 Create_0001。类型化交换自动发送默认项目。
3. 原始 ZIP 和完整展开定义仅在授权环境本地保存，不提交到 Git。缺少原包时使用离线索引检索，不宣称已完成原文比对。需要原文时按[本地资料准备](../docs/contracts/digiwin-e10/README.md#本地资料准备)操作。核对 [分组索引](../docs/contracts/digiwin-e10/index.json) 和原始 ZIP 的目标 DCXML。例如 `python3 scripts/import-e10-integration-objects.py --type OAPI_IM_TRANSACTION_DOC --show exchange --operation Create`。未展开的 contractPath 不代表没有契约。对照第 7 节的已知缺口，禁止填造字段。历史样本只补充实际表示。
4. 分别记录官方定义、Java 入口、本地回环、目标 ERP 实测。前三级不能推断目标租户已开放、身份有权限或审核成功。回环 1022 项仅校验本地行为。无新授权不调用目标 ERP。
5. 客户端用匹配版本的独立 JAR，按 endpoint 和身份复用 Client。制造质检结果 Read 的复合键绑定待实测。以下方法彼此独立，每个调用一次，创建所需完整单头和明细由调用方核实。明细类型是 TransactionDocCreateDetail，使用 setStockInDetail，对应 stock_in_detail，不能按出库方向自行改名。这三项审核定位按定义发送 doc_no，响应 doc_no 由 getDocNo() 读取。三项审核传 String 单号。返回的 doc_no 也是 String，保留前导零。

```java
import com.lixin.capability.digiwin.e10.request.po.*;
import com.lixin.capability.digiwin.e10.response.po.*;
import com.lixin.capability.digiwin.e10.request.im.*;
import com.lixin.capability.digiwin.e10.response.im.*;
import com.lixin.capability.digiwin.e10.gateway.mo.MfgQcResultGateway;
import com.lixin.capability.digiwin.e10.request.mo.MfgQcResultReadRequest;
import com.lixin.capability.digiwin.e10.response.mo.MfgQcResultReadResponseData;
import com.lixin.capability.digiwin.e10.E10GatewayRegistry;
import com.lixin.capability.digiwin.e10.gateway.po.PurchaseArrivalGateway;
import com.lixin.capability.digiwin.e10.gateway.po.PurchaseReturnGateway;
import com.lixin.capability.digiwin.e10.gateway.im.TransactionDocGateway;
import com.lixin.capability.digiwin.e10.gateway.im.ItemWarehouseBinGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import java.util.List;

public final class E10WarehouseCalls {
    public static List<PurchaseArrivalConfirmResponseData> arrival(E10GatewayRegistry registry, String docNo) {
        PurchaseArrivalConfirmRequest req = new PurchaseArrivalConfirmRequest();
        req.setDocNo(docNo);
        return registry.get(PurchaseArrivalGateway.class).confirm(req).getRecords();
    }

    public static List<PurchaseReturnConfirmResponseData> purchaseReturn(E10GatewayRegistry registry, String docNo) {
        PurchaseReturnConfirmRequest req = new PurchaseReturnConfirmRequest();
        req.setDocNo(docNo);
        return registry.get(PurchaseReturnGateway.class).confirm(req).getRecords();
    }

    public static List<TransactionDocCreateResponseData> create(
            E10GatewayRegistry registry, String docTypeNo, String plant, List<TransactionDocCreateDetail> details) {
        TransactionDocCreateRequest req = new TransactionDocCreateRequest();
        req.setDocTypeNo(docTypeNo);
        req.setOmSiteId(plant);
        req.setStockInDetail(details);
        return registry.get(TransactionDocGateway.class).create(req).getRecords();
    }

    public static List<TransactionDocConfirmResponseData> confirm(E10GatewayRegistry registry, String docNo) {
        TransactionDocConfirmRequest req = new TransactionDocConfirmRequest();
        req.setDocNo(docNo);
        return registry.get(TransactionDocGateway.class).confirm(req).getRecords();
    }

    public static List<PurchaseArrivalConfirmResponseData> batch(E10GatewayRegistry registry,
            List<PurchaseArrivalConfirmRequest> requests) {
        return registry.get(PurchaseArrivalGateway.class).confirm(requests).getRecords();
    }

    public static List<MfgQcResultReadResponseData> inspect(E10GatewayRegistry registry,
            String parentDocNo, java.math.BigInteger sequenceNumber) {
        MfgQcResultReadRequest req = new MfgQcResultReadRequest();
        req.setStockInNo(parentDocNo);
        req.setSeq(sequenceNumber);
        return registry.get(MfgQcResultGateway.class).read(req).getRecords();
    }

    public static List<ItemWarehouseBinQueryRow> balance(E10GatewayRegistry registry, E10QueryRequest req) {
        return registry.get(ItemWarehouseBinGateway.class).query(req).getRows();
    }
}
```

## 2. 工单 Query 与 Read

以下方法独立使用，每次调用查询或读取方法只发送一次请求。已有单号可直接调用 `readMo`，无需先执行 Query。单号保留前导零，SDK 自动包装 `data_keys[].doc_no`。

```java
import com.lixin.capability.digiwin.e10.E10Host;
import com.lixin.capability.digiwin.e10.E10OapiClient;
import com.lixin.capability.digiwin.e10.E10Service;
import com.lixin.capability.digiwin.e10.E10GatewayRegistry;
import com.lixin.capability.digiwin.e10.gateway.mo.MoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10QueryBusinessResponse;
import com.lixin.capability.digiwin.e10.response.mo.MoQueryRow;
import com.lixin.capability.digiwin.e10.request.mo.MoReadRequest;
import com.lixin.capability.digiwin.e10.response.mo.MoReadResponseData;
import java.util.List;

public final class E10UsageExample {
    public static E10GatewayRegistry newRegistry(String endpoint, String ver,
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
                .buildRegistry();
    }

    public static List<MoReadResponseData> readMo(E10GatewayRegistry registry, String docNo) {
        if (docNo == null || docNo.trim().isEmpty()) {
            throw new IllegalArgumentException("docNo is required");
        }
        MoReadRequest request = new MoReadRequest();
        request.setDocNo(docNo);
        return registry.get(MoGateway.class).read(request).getRecords();
    }

    public static List<MoQueryRow> queryMo(E10GatewayRegistry registry) {
        E10QueryRequest request = E10QueryRequest.builder()
                .pageNo(1).pageSize(20)
                .getCount(false).getSchema(false)
                .build();
        return registry.get(MoGateway.class).query(request).getRows();
    }

    public static E10QueryBusinessResponse<MoQueryRow> queryMoWithCount(
            E10GatewayRegistry registry, int pageNo) {
        E10QueryRequest request = E10QueryRequest.builder().pageNo(pageNo).getCount(true).build();
        return registry.get(MoGateway.class).query(request);
        // 调用方在同一个结果上读取getRows()和getCnt()，无需重复请求。
    }
}
```

- `mo()` 是 `OAPI_MO_MO`，`moReceipt()` 是 `OAPI_MO_MO_RECEIPT`；根类是 `OapiMoGateway`，不是一个平铺所有操作的 Gateway。
- Query 统一使用 `E10QueryRequest.builder()`，已移除旧的可变 Query 请求构造方式和独立的 `E10QueryParameter`。默认发送第 1 页、每页 20 条、两个 false 和空条件、空排序数组。这是 SDK 本地策略。仅显式设置 `queryProjectId(...)` 时发送方案编号。
- `conditions(JsonNode)` 和 `orders(JsonNode)` 接受调用方已核对的原始结构，设置时复制。显式 JSON null 使用 NullNode。传入 Java null 或非正分页值时，`build()` 抛 `INVALID_REQUEST / NOT_SENT`。查询请求构建后可复用。需要省略这六个字段中的某项时，用通用 `execute` 传入已核实的原始 JSON。
- 原始查询结果可用 `E10QueryResult.mapRows(mapper)` 逐行映射为只读列表。每次传入单行副本，返回 null 或抛 IllegalArgumentException 时按 PROTOCOL 报错，保留响应和从 0 开始的行索引。该方法不发起 HTTP，也不改变执行状态。
- 默认 Query 行模型只排除 DCXML 明确标记 `Visible=False` 的列。省略 Visible 的列仍生成属性。此规则不影响 Read、Create 等交换模型，也不改变请求或服务器返回的列。
- **迁移** 旧隐藏列 getter 已移除，调用方需重新编译。以工单为例，`MoQueryRow` 现有 70 个属性。若需要检查隐藏列，先取一次 `JsonNode source = row.getSource();`，再用 `source.get("warehouse_no")` 等原始 Alias 读取。缺失时返回 Java null，显式 null 返回 NullNode。原始行及 JSON 回写保留实际返回的隐藏字段。
- 2026-12-26 工单、调拨、库存交易单只读样本中，页码 2 即使请求 `getCount(true)`，返回仍缺少 `cnt`。SDK 原样读取，不自动补查或缓存。相同工厂、身份、查询项目、筛选和排序下可沿用首页总数。范围变化或需要刷新时重新查首页。缺失、显式 null 和数值 0 必须区分。未确认 ERP 服务端内部计数规则。
- IM 的 Read_0001 明细中，调拨的 sn_collect_qty、transfer_business_qty、udf001–003、udf011–013 和库存交易的 sn_collect_qty、transfer_asset_status 接受数字或文本。库存交易 post_gl_indicator 接受布尔或文本。依据同日脱敏响应类型，仅补充原先缺少类型依据的字段。String getter 保持兼容，getSource() 保留 JSON 类型。其他类型不匹配仍报 PROTOCOL。该规则不用于请求或 Query。
- 工单 QPD_001 在本次 dev 样本里仅首页有 `cnt`。翻页前保存有效总数，后续 `getCnt().isMissingNode()` 不表示零。标量 getter 对缺失和显式 null 均返回 Java null。原始行 `getSource().get(alias)` 对缺失返回 Java null。见[真实只读结果和字段表](../docs/reviews/e10-api-round4.md)。
- 按页处理并释放对整页结果的引用。Gateway 成功结果保留业务行和额外字段，`getCnt()` 只复制总数节点。按服务响应大小限制页长和并发，响应字节上限不能直接作为堆内存上限。
- `getRows()` 是只读列表，合法空查询得到空列表。`getCnt()` 返回原始 JsonNode：缺失为 MissingNode，JSON null 为 NullNode，不补 0，不保证所有服务均返回相同数值类型。
- 示例只查询第一页。SDK 不自动翻页，不定义过滤操作符；按对应服务证据构造 conditions/orders，禁止猜测条件结构。
- `MoQueryRow.getDocNo()` 返回 String，`getPlanQty()` 返回 BigDecimal；缺失字段不补业务默认值。

## 3. 查找其他网关、请求与响应

保留原目录三级结构：`OAPI 分组 → 服务类型 → 操作`。包根为 `com.lixin.capability.digiwin.e10`。

| 需要查找 | 位置与规则 |
| --- | --- |
| 分组入口 | `gateway/Oapi*Gateway.java`；18组包为 am/ap/ar/bm/bpm/cms/cnnm/cp/cst/ep/eqt/gl/im/mo/po/qm/sd/sf |
| 服务类型与方法 | `gateway/{group}/*Gateway.java`；查看函数注释、`@E10OapiType` 和 `@E10OapiOperation` 的真实服务名 |
| Query 请求 | `request.E10QueryRequest`，不可变，使用 `builder()` 构建 |
| Query 行 | `response/{group}/*QueryRow`；品号使用 `response.E10Item` |
| 交换请求及记录 | `request/{group}/业务对象操作Request` 和 `response/{group}/业务对象操作ResponseData`，明细同包 |
| Query 返回 | `E10QueryBusinessResponse<T>`：`getRows()` / `getCnt()` |
| 非 Query 返回 | `E10OperationBusinessResponse<T>`：`getRecords()`，包括 Read |

操作名首字母小写，如 `query`、`read`、`create`、`confirm`、`disConfirm`；`Void` 使用 `voidOperation`。按方法签名选择 Query 或具体操作请求，只有未建模交换用通用键值或数据请求。

**不要凭服务名猜参数或 DTO。** 先查现有方法和对应操作请求，再按需读取 [IntegrationObjects 资料入口](../docs/contracts/digiwin-e10/README.md)。ZIP/DCXML 是主来源，CSV/JSON 是索引摘要，真实样本补充运行表示；Alias 才是对外字段名，不能把内部 Name 直接当作外部字段，也不能统一机械转 snake_case。

```bash
# 在仓库根目录执行；只读定义，不生成Java、不发送HTTP。
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show exchange --operation Create
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show query
```

## 4. 请求字段与类型化构造

只使用目标操作和明细路径中声明的字段。相同业务对象的 Query、Read、Create 可能使用不同名称和类型，不能复制整行作为写入请求。

| Java 字段 | 外部别名 | 规则 |
| --- | --- | --- |
| queryProjectId | queryProjectID | Query 方案；不自动注入默认方案 |
| dataExchangeProjectId | dataExchangeProjectID | 已建模交换由 Gateway 写入服务默认项目 |
| pageSize / pageNo | page_size / page_no | 正整数，默认每页 20 条、第 1 页 |
| isGetSchema / isGetCount | is_get_schema / is_get_count | 通过 getSchema(boolean) / getCount(boolean) 设置，均默认 false |
| conditions / orders | conditions / orders | JsonNode，内部结构不推测 |
| dataKeys | data_keys | Gateway 包装定位字段，未建模时用 E10DataKeysRequest |
| datas | datas | Gateway 包装业务数据，未建模时用 E10DataRequest |

Java 字段用驼峰，DTO 通过显式 `@JsonProperty` 输出准确 Alias。交换请求 Java null 省略。只有 JsonNode 属性可用 NullNode 显式发送 JSON null，其他属性如需显式 null 或项目特有表示，请用 registry.execute 发送已核实的原始参数。Gateway 发送前拒绝当前操作不支持的非空公共参数，抛 `INVALID_REQUEST / NOT_SENT`。

下面只构造创建参数，不发送写请求，也不是 ERP 必填字段清单：

```java
import java.math.BigDecimal;
import com.lixin.capability.digiwin.e10.request.mo.MoCreateRequest;

public final class E10SkillInputExample {
    public static MoCreateRequest build() {
        MoCreateRequest data = new MoCreateRequest();
        data.setOmSiteId("<由调用方提供>");
        data.setPlanQty(new BigDecimal("1.25"));
        return data;
    }
}
```

- 单条传 Request，批量传同类型 List。空列表发送 []，null 请求或 null 项触发 INVALID_REQUEST / NOT_SENT。Gateway 调用时取快照，期间不要修改请求、列表或明细。部分成功从 E10Exception.getResponse() 逐项核对，不整批重试。
- 先读 `find-e10.py --fields` 中与调用方向和明细路径对应的 kind、typeSource。Query.DataType 为查询列类型，Query.Path 是同对象内部路径关联，Metadata 和 Datatable 来自实体与临时表定义，DOC_NO 是根单号映射，KTG.Create 来自已核对的创建代码。Query.sample 仅表示查询有样本。不要把任何关联推导当作目标 ERP 写入验收。
- String、BigDecimal、BigInteger 属性直接用 Java 值。日期时间保留 String。工单 Create 的 stock_in_application 和 is_emergency 使用 String。禁止按字段名猜类型或把复合定位器简化为单号。
- 生成器离线运行。Query、Request、Response 中类型未确定的普通标量默认使用 String，清单标记为 `default.String`。仅确认逻辑布尔类型、尚未核实写入格式的请求字段也按字符串发送，标记含 `unconfirmed-wire`。这是 SDK 本地约定，不能据此推断 ERP 默认类型或布尔值拼写。明确冲突及未建模的动态结构保留 JsonNode。
- 迁移时将原 JsonNode 标量参数改为 String 并重新编译。保留空串和前导零，Java null 省略。显式 JSON null 请用 registry.execute。默认严格读取的 String 响应字段收到数字、布尔或复杂对象会触发 PROTOCOL，排查时按操作、路径和 Alias 修正生成规则。
- Query 对数字、布尔严格校验。交换响应支持数值和对应的数字字符串，布尔支持 JSON 布尔和大小写不同的 true/false 字符串。整数不截断小数。错误类型触发 PROTOCOL。标量缺失与显式 null 均为 Java null，getSource()/toJson() 保留原值和 JSON 类型。错误项 data 仍为原始 JSON。
- 字段白名单不是必填清单，default 不是必须发送标记。不补齐未返回列，不猜业务枚举或服务端默认行为。
- `data_keys` 用定位器的 Property 选字段，按对应对象和路径的 DCXML Alias 原样发送。工单 Read 继续调用 `setDocNo`，JSON 键由 `DOC_NO` 改为 `doc_no`。复合键也按 Alias 命名，工单变更用 `setDocNo`、`setChangeVersion`，工单拆分用 `setWoNo`、`setSplitSeq`。调用方需重新编译，手写参数须核对 Alias。工单 Read 的验证结论不能推广到复合键和写入操作。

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
- 面向当前用户的纯文本提示使用 `E10Exception.getErrorMessage()`，提取失败描述、逐项 message、网络原因或映射字段类型。不要将其当成 HTML 或写入公共日志。用 `getCorrelationId()` 追踪，`getMessage()` 仍为技术摘要。状态和重试判断只依据 reason、outcome 和业务结果。

## 6. 生命周期、协议与诊断入口

- Registry 可并发获取，首次构造与关闭互斥，网络调用不占用该锁。退出时 Registry.close() 清空缓存并中止在途请求，关闭连接池、清理线程及调度器。重复关闭无副作用，关闭后 get 或旧 Gateway 新调用抛 CLOSED / NOT_SENT。已发送但中断的请求按 UNKNOWN 核实。Apache 复用 Keep-Alive 连接，每 30 秒清理过期和空闲超过 30 秒的连接。
- Builder 必填完整 endpoint、E10Host、E10Service；身份全部显式提供，仅 host.id 允许显式空字符串。timezone 为合法 UTC offset（如 +8）；service.ip 可以是逻辑标识，service.id 原样发送不加后缀。**OAPI_MO 等分组不是 service.id 或 service.ip。**
- endpoint 为完整 HTTP(S) URL，不允许 userinfo/fragment，不拼接服务名。固定 POST、Content-Type=application/json、digi-type=sync、digi-data-exchange-protocol=1.0；digi-service.name 由 Gateway 方法决定。
- Host Header 字段为 ver/prod/timezone/ip/id/lang/acct/timestamp；Service 为 prod/ip/name/id。对实际发送的两份 JSON 原字符串按 `UPPER_HEX(MD5(UTF8(hostJson + serviceJson)))` 计算 digi-key；不拼 secret/Body/URL，不宣称该摘要是安全签名。非 ASCII Header 字符使用 JSON Unicode 转义。
- 默认 Clock.systemUTC；timestamp 按 host.timezone 生成 yyyyMMddHHmmssSSS（17位）。同毫秒可能相同，不承诺单调时间或 Nonce。
- 自动包裹唯一 `std_data.parameter` 信封。底层 execute 只接收内层 Object/Array JsonNode；拒绝顶层 null/标量和已含 std_data 的对象，不自动改字段名或注入业务参数。本地 correlationId 不发给 ERP。
- 默认建连/借连接/读取/整体网络超时为 3000/3000/10000/30000ms，最大连接20、响应上限4MiB；Builder 对应值均须大于0，可显式调整。
- 响应超限先 abort 当前请求并废弃该连接，不依靠 InputStream.close 消费剩余正文；不保存截断原文。正常读完的连接可复用，异常不关闭整个 Client 或其他租用连接。
- 非2xx始终以 HTTP_STATUS 为主；非法编码、空正文、超限、诊断读取失败不覆盖状态，cause 可保留辅助失败；诊断未读全时 Outcome 可为 UNKNOWN。2xx 保持严格 UTF-8/JSON/协议校验。
- 禁用自动重试、重定向、Cookie 管理及自动认证，不提供 Token 获取/刷新。execution.token_id 只是响应字段，不能当登录 Token 使用。无数据库、Redis、FactoryContext、MES Adapter、运行时 DCXML 解析或业务状态机。
- Gateway 成功时直接读取 `getRows()` 或 `getRecords()`，单行用 `getSource()` 读取未知字段，未建模记录直接为 JsonNode。`getMetadata()` 返回 parameter 中除查询 rows 或交换 result.success 外的字段副本，保留 cnt、schema、其他扩展及 result.error 原始结构。公共提取器 E10QueryResult / E10OperationResult 也支持 getMetadata()。
- 成功 DTO 新增 `getHttpStatus()`，保留 `getCorrelationId()`、`getExecution()` 和 `getItemStatus()`。移除成功 DTO 的 getRawResponse、getTransportResponse、getParameter、getStatus、getExecutionStatus 和 isSuccess。需要完整原文时在发请求前选择通用 execute，禁止为补原文重复调用。不要把 SDK 对象直接作为业务接口或日志输出。
- `E10Exception.getServiceName()` 返回调用边界已知的服务别名，构造请求前或名称非法时可能为空。结合 getCorrelationId、getReason、getOutcome 定位故障。只有完整、未超限且 UTF-8 解码成功的响应才有原文。

高级调用可将同一个查询请求的 `toParameterNode()` 传给 `execute`。`E10QueryResult.from(E10Response)` 提取原始 rows/cnt；`E10OperationResult.from(E10Response)` 提取 result。它们不发送请求。legacy `E10Response.getStatus()/isSuccess()` 仍保留，但新诊断应分别读取 ExecutionStatus/ItemStatus，避免丢失部分成功维度。legacy Status 含 PROTOCOL_FAILURE；旧 enum switch 需覆盖新增值，execution=-1 的混合结果在该合并视图仍为 EXECUTION_FAILURE。

## 7. 覆盖范围、缺口与兼容性

- 18组、211类型、1022操作已有入口：210个 Query、812个非 Query。208个有独立定义的类型生成207个 Query 行 DTO、803个交换操作契约；一个已定义类型没有 Query，不生成空类。
- `OAPI_AP_EXP_PAYABLE_DOC`、`OAPI_BPM_GP_SIGN_INFO`、`OAPI_CP_MDS` 缺少独立定义，共12操作仍使用公共请求与 List<JsonNode>，不能宣称业务字段已完整建模。例：`registry.get(MdsGateway.class).query(request).getRows()`。
- 另有8个键值操作、10个Request.Properties属性的外部绑定未闭合（AP员工报销/借款ReqConfirm、PO/SD供应商/客户相关ReqConfirm或ReqApproval）。ZIP证明项目声明和交换Alias，但只提供data_keys服务参数及.NET处理器类型引用，不能确认这些属性是否由客户端传入、内部键名或Alias及其逐项JSON路径；不擅自合并到Key DTO，不宣称这8项契约完整。生成清单以lifecycleStatus=DEFERRED、contractStatus=CONTRACT_UNVERIFIED、unresolvedRequestProperties、jsonPath=null和REQUEST_PROPERTY_WIRE_BINDING_UNRESOLVED记录，详见[修复报告](../docs/reviews/digiwin-e10-gateway-contract-p2-fixes.md)。
- 13条明细路径缺父级外部 Alias，以 `COLLECTION_ALIAS_MISSING` / `unbound=true` 标记，不猜集合字段。完整清单见 [Gateway 报告第12节](../docs/reviews/digiwin-e10-oapi-gateway-implementation.md#12-2026-10-17-追加全分组推广评估与实现)及 `scripts/e10-generated-contracts.json`；按 group/type 筛选读取，勿默认加载整份大清单。
- `MO_RECEIPT Read` 的 `is_generate_org_ledger_entry ` 尾随空格按源定义保留，目标部署拼写未确认。复合定位键绑定、其他项目、必填/枚举/默认规则、日期/数值/布尔表示和部署版本均不能凭生成通过确认。
- 模型对应服务声明的默认项目。非默认自定义项目先核对字段及类型；未建模但已确认的项目可用底层 execute 保留原始 parameter。
- 结果已统一为业务 DTO。旧 `E10GatewayResponse`、`E10QueryGatewayResponse`、`E10OperationGatewayResponse`、`E10ItemQueryResponse` 和品号专用 `E10ItemBusinessResponse` 已删除；更新返回类型与异常处理后重新编译，不恢复旧分层兼容通道。
- 品号同样使用 `E10QueryBusinessResponse<E10Item>`，含 51 个非隐藏定义列与观察补充 sys_MainId。原别名 `proudct_life_cycle_name` 保留；Java 字段为 productLifeCycleName。品号三个天数字段与 MO 五个数量字段按 Decimal 改为 BigDecimal，旧调用方需适配。

## 8. 验证与维护：按当前任务选择

只写业务接入代码时无需运行生成器。修改 SDK 契约或生成模板时，同步 README、本 Skill 与测试；生成源码不要手工改字段。下列检查需要本地授权原包，导入检查还需展开对应定义。缺少原包时，常规测试跳过 6 项 XML 比对。命令在仓库根目录运行，不请求 ERP：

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

- 本地 Mock/Fixture 只证明路由、序列化、响应映射、状态、并发与资源行为，不证明真实 ERP 的字段接受性或写入效果。
- [工单 Query 与 Read 只读复验](../docs/reviews/e10-p0-field-audit.md)已验证 dev 工单单号映射。已有真实品号 Query 成功证据见 [联调记录第13节](../docs/reviews/digiwin-e10-oapi-live-read-verification.md#13-官方成功body到java真实成功问题闭环)。Read 即使 HTTP 200、execution=0，若逐项失败也不能当成读取业务成功。全网关及写操作没有真实验收证明。
- `E10OapiLiveReadIT` 与 `E10OapiMoReadProbeIT` 是显式测试工具，普通 mvn test 不选择；真实调用还需要本轮明确授权、确认目标与完整身份、显式选择 IT 及对应精确 true 开关。不得沿用历史授权、截图或擅自读取旧项目 dev 配置补齐身份，不因 Maven -o 就认为不会联网。没有授权时只做本地验证。
- IT 身份变量为 `E10_IT_ENDPOINT`、`E10_IT_HOST_VER/PROD/TIMEZONE/IP/ID/LANG/ACCT`、`E10_IT_SERVICE_PROD/IP/ID`（斜杠表示分别展开变量）。HOST_ID 必须存在但可为空，不提供身份默认值；MO 工具另需 `E10_MO_IT_ENABLED=true`。具体预算与允许服务先读对应测试和历史报告，不扩大到写操作或自动循环重试。
- `E10OapiHeaderParityIT` 目的地仅本地回环；摘要对照通过不等于 ERP 接受请求。`E10_IT_DIAGNOSTICS=true` 仅启用测试中的固定安全摘要，不触发 HTTP、不改变 SDK 日志/API，禁止输出身份、原文、token值或任意远端描述。

文档中的全部 E10 Java 示例均为完整类；使用当前模块 JAR 与运行时依赖独立编译，仅编译、不执行示例。Java8 下在仓库根目录运行（先完成模块 package）：

```bash
mvn -o -q -pl lixin-common-capability-digiwin-e10 dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=/private/tmp/e10-runtime-classpath.txt
python3 scripts/check-e10-doc-examples.py --classpath-file /private/tmp/e10-runtime-classpath.txt --self-test
```

检查覆盖 README 的 E10 示例、[接入指南](../docs/digiwin-e10.md)及本 Skill 的全部 Java 代码块，不使用 target/classes 或测试依赖；负向检查要求已删除的 isHttpSuccess 示例编译失败。JAVA_HOME 必须指向 Java8。本地包、依赖清单和源码契约检查不代表真实 ERP 验收。


## 人工维护 DTO

普通 DTO 继续自动生成。仅对需要保留手工实现的 Query 行或交换请求、响应类，在类声明前单独一行添加 `@E10ManualMapping`，导入 `com.lixin.capability.digiwin.e10.E10ManualMapping`。该注解只保留在源码。保护单位为整类，后续新字段也需要人工同步。

1. 首次运行 `python3 -B scripts/generate-e10-gateways.py --check`。未填写摘要时检查会停止，显示生成版本对照及待核对的注解。逐项核对官方定义、Java 接口及历史报文类型后填写 `@E10ManualMapping("核对后的摘要")`。摘要覆盖默认生成源码和字段定义，模板变化也可能触发复核。
2. 生成和检查都跳过已确认类的 Java 覆盖。摘要变化、缺失或受保护模型从分组中消失时，在写入前停止。按提示人工合并后再更新摘要。需要恢复自动维护时，移除注解并重新生成。不要只删除注解值。分组生成不会更新全量清单，正式同步须在仓库根目录运行全量生成和检查。
3. `find-e10.py --fields` 的 manualMapping 标记表示实际实现以手工 Java 为准。清单保留推导的字段契约，标准构造赋值中改变的标量读取器记为 ManualMapping。调拨、库存交易、采购到货 Read 单身和采购退货 Query 行及 Read 表头、明细使用类级保护。到货特采库存单位数量 accept_deviation_inventory_unit_qty 和退货件数（列表 pieces、详情 number_of_pieces）、退货表头原币和本币未税金额及税额、单据顺序、明细已出库业务数量和四项结算金额接受数字或文本。退货明细 minus_stock_in_qty 接受布尔或文本。采购订单 Read_0001 明细同样使用类级保护。DCXML 为 PURCHASE_ORDER_D.DIRECT_SUPPLY 声明别名 direct_supply，未指明 JSON 标量类型。实测返回布尔值，getDirectSupply() 接受布尔或原有文本并返回 String，数字、对象或数组仍触发 PROTOCOL。上述字段保留 String getter 和原始 JSON 类型。摘要不验证手工逻辑，修改后必须运行 Java 映射回归。
4. 本地有授权原包时运行 `python3 -B scripts/test_e10_manual_mapping.py`，覆盖保留、解除、契约变化和过期删除保护。测试仅操作临时 Java 目录。

### E10 单据提交和字段诊断

`E10Exception.isDefinitiveFailure()` 仅在未发送或 ERP 明确全部拒绝时返回 true。其他写入异常须核对原单。类型化 Query 和操作结果映射按响应聚合字段类型错误，`getErrorMessage()` 按行和明细路径列出每类冲突的首个位置，不含字段值。有冲突仍抛 PROTOCOL，不返回部分 DTO。JSON 语法或信封损坏时无法继续遍历。
