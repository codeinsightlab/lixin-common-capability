# 鼎捷 E10 接入指南

从[独立依赖和最小工单查询](../README.md#鼎捷-e10)开始。业务项目通过 `E10GatewayRegistry` 获取 Gateway。查找其他操作和 DTO 时使用 [E10 Skill](../skills/digiwin-e10-client-usage-skill.md) 和[接口定义索引](contracts/digiwin-e10/README.md)。

## Registry 生命周期

同一 endpoint 和身份组合复用一个 Registry。纯 Java 在应用启动时创建，在工作期结束时关闭。初始化只校验配置和创建本地资源，不访问 ERP。

- `get(Class<T>)` 仅接受已生成的 18 个分组类和 211 个业务类。第一次访问才构造，按 Class 强引用缓存，最多 229 个。空值或不支持的类型抛 INVALID_REQUEST / NOT_SENT。分组链 `registry.get(OapiMoGateway.class).mo()` 与 `registry.get(MoGateway.class)` 取得同一实例。缓存不存业务请求或响应。
- `registry.execute(serviceName, parameter)` 复用同一 Client。需要完整原文的场景使用它。单独使用旧 `builder.build()` 时由调用方关闭 Client。不要同时 build 和 buildRegistry，也不要再为同一配置创建其他 Client。Registry 不接管外部 Client。
- `close()` 幂等，禁止后续获取与发送，清空缓存并中止在途 POST，释放调度器、连接池和清理线程。旧 Gateway 的新请求同样抛 CLOSED / NOT_SENT。已收到完整响应可正常完成处理。已发送但被中断的写请求按 UNKNOWN 回读核实，禁止自动重放。默认总连接与单路由上限均为 20，按服务端 Keep-Alive 复用连接，Apache 每 30 秒清理过期及空闲超过 30 秒的连接。

Builder 仅用于单线程初始化。所有身份字段显式提供，仅 host.id 允许显式空字符串；timezone 使用 +8、+7 等 UTC offset，service.id 原样发送，不自动追加后缀。

## Spring 配置

Spring Boot 2.x 使用 [E10Configuration](../lixin-common-capability-digiwin-e10/src/test/java/com/lixin/capability/digiwin/e10/example/E10Configuration.java) 和 [WarehouseService](../lixin-common-capability-digiwin-e10/src/test/java/com/lixin/capability/digiwin/e10/example/WarehouseService.java) 示例。将两类放在应用扫描范围，单例 Bean 使用 `@Bean(destroyMethod = "close")`，业务 Service 构造器注入 Registry。示例类只在测试目录，不进入 JAR。SDK 不读取 Spring 配置。下方前缀仅供示例 Configuration 使用。

```yaml
lixin:
  e10:
    endpoint: "${ERP_OAPI_ENDPOINT}"
    host:
      ver: "${ERP_HOST_VER}"
      prod: "${ERP_HOST_PROD}"
      timezone: "${ERP_HOST_TIMEZONE}"
      ip: "${ERP_HOST_IP}"
      id: "${ERP_HOST_ID}"
      lang: "${ERP_HOST_LANG}"
      acct: "${ERP_HOST_ACCT}"
    service:
      prod: "${ERP_SERVICE_PROD}"
      ip: "${ERP_SERVICE_IP}"
      id: "${ERP_SERVICE_ID}"
```

[生命周期验收、KTG-MES 映射与下一轮测试清单](reviews/e10-lifecycle.md)

## 工单与业务记录

Gateway保留catalog的三级结构：`OAPI_MO → OAPI_MO_MO / OAPI_MO_MO_RECEIPT → Query / Read / …`。代码按 `gateway/mo/`、`gateway/im/` 等包组织，分组入口按需从同一注册表取业务 Gateway，所有业务 Gateway 共享 Client。

```java
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.mo.MoQueryRow;
import com.lixin.capability.digiwin.e10.E10GatewayRegistry;

public final class E10MoQueryExample {
    public static java.util.List<MoQueryRow> query(E10GatewayRegistry registry) {

        // 通过分组入口和 Class 获取的业务 Gateway 是同一个对象。
        OapiMoGateway moGateway = registry.get(OapiMoGateway.class);
        E10QueryRequest request = E10QueryRequest.builder()
                .pageNo(1).pageSize(20)
                .getCount(false).getSchema(false)
                .build();

        // 正常返回即通过HTTP、execution/逐项状态及已知rows结构校验。
        // HTTP失败、业务失败、部分成功、未知码或协议错误均抛E10Exception。
        java.util.List<MoQueryRow> rows = moGateway.mo().query(request).getRows();
        // 如需cnt，可保留query()的返回DTO读取getCnt()；不要为取总数重复发请求。
        for (MoQueryRow row : rows) {
            String docNo = row.getDocNo();
            java.math.BigDecimal planQty = row.getPlanQty();
            // 由业务项目处理记录，避免默认记录完整业务数据。
        }
        // 不自动翻页；Registry在应用结束时close。
        return rows;
    }
}
```

Query 通过 `getRows()` 取行，Read 等交换操作通过 `getRecords()` 取记录。默认项目由服务定义决定，字段使用原始 Alias。翻页、批量参数、隐藏列和类型请查 [Skill 的请求与结果说明](../skills/digiwin-e10-client-usage-skill.md#4-请求字段与类型化构造)。

- 2026-12-26 工单、调拨、库存交易单只读样本中，页码 2 即使请求 `getCount(true)`，返回仍缺少 `cnt`。SDK 原样读取，不自动补查或缓存。相同工厂、身份、查询项目、筛选和排序下可沿用首页总数。范围变化或需要刷新时重新查首页。缺失、显式 null 和数值 0 必须区分。未确认 ERP 服务端内部计数规则。
- IM 的 Read_0001 明细中，调拨的 sn_collect_qty、transfer_business_qty、udf001–003、udf011–013 和库存交易的 sn_collect_qty、transfer_asset_status 接受数字或文本。库存交易 post_gl_indicator 接受布尔或文本。依据同日脱敏响应类型，仅补充原先缺少类型依据的字段。String getter 保持兼容，getSource() 保留 JSON 类型。其他类型不匹配仍报 PROTOCOL。该规则不用于请求或 Query。
- 工单 QPD_001 在本次 dev 样本里仅首页有 `cnt`。翻页前保存有效总数，后续 `getCnt().isMissingNode()` 不表示零。标量 getter 对缺失和显式 null 均返回 Java null。原始行 `getSource().get(alias)` 对缺失返回 Java null。见[真实只读结果和字段表](reviews/e10-api-round4.md)。
- 按页处理并释放对整页结果的引用。Gateway 成功结果保留业务行和额外字段，`getCnt()` 只复制总数节点。按服务响应大小限制页长和并发，响应字节上限不能直接作为堆内存上限。

### 已建模与未建模的查询

```java
import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10GatewayRegistry;
import com.lixin.capability.digiwin.e10.gateway.OapiCpGateway;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.mo.MoQueryRow;
import java.util.List;

public final class E10CoverageExample {
    public static List<MoQueryRow> typed(OapiMoGateway gateway, E10QueryRequest request) {
        return gateway.mo().query(request).getRows();
    }
    public static List<JsonNode> unmodeled(E10GatewayRegistry registry, E10QueryRequest request) {
        return registry.get(OapiCpGateway.class).mds().query(request).getRows();
    }
}
```

### 构造含明细的创建请求

只构造对象，不提交单据。写入前需核对目标账套的字段、权限与业务前置条件。参见[工单创建输入清单](reviews/digiwin-e10-oapi-mo-create-input-checklist.md)。

```java
import com.lixin.capability.digiwin.e10.request.mo.MoCreateRequest;
import com.lixin.capability.digiwin.e10.request.mo.MoCreateDetail;
import java.math.BigDecimal;
import java.util.Collections;

public final class E10CreateInputExample {
    // 仅构造示例。单据类型、组织、必填字段和数量需由业务方核对。
    public static MoCreateRequest build(String site, String item, String component, String warehouse) {
        MoCreateRequest data = new MoCreateRequest();
        data.setOmSiteId(site);
        data.setItemNo(item);
        data.setPlanQty(new BigDecimal("1.25"));
        MoCreateDetail line = new MoCreateDetail();
        line.setItemNo(component);
        line.setWarehouseNo(warehouse);
        line.setRequiredQty(new BigDecimal("2.50"));
        data.setWoDetail(Collections.singletonList(line));
        return data;
    }
}
```

## 通用协议与失败处理

常规业务优先使用类型化 Gateway。仅在项目或参数已核实、需要直接处理原始结果时使用同一个 Registry 的 `execute`。

调用方显式提供 serviceName 和按目标 schema 构造的内层 Object / Array JsonNode。

```java
import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10GatewayRegistry;

public final class E10RawExample {
    public static JsonNode execute(E10GatewayRegistry registry, String serviceName, JsonNode parameters) {
        return registry.execute(serviceName, parameters).getParameter();
    }
}
```

- 固定 POST；自动包裹 `std_data.parameter`，execute 只接收内层参数。不接收顶层 null / 标量或已含 std_data 的对象，不改字段名、不补业务参数、不将 serviceName 拼入 URL。
- 构造 digi-* Header；用实际发送的 host JSON + service JSON 的 UTF-8 字节计算大写 MD5。非 ASCII Header 值使用 JSON Unicode 转义，timestamp 按 host.timezone 生成 17 位时间字符串。该摘要不宣传为安全签名。
- 默认连接池等待 / 建连 / 读取 / 整体网络时限分别为 3000 / 3000 / 10000 / 30000ms，最大连接数 20，响应上限 4MiB。
- 通用 `execute` 响应保留 execution、parameter、HTTP 状态和完整解码原文。分别读取 `getExecutionStatus()` 与 `getItemStatus()`；只有 HTTP 2xx + execution SUCCESS + 逐项 ALL_SUCCESS / NOT_APPLICABLE 才正常返回。部分成功、整体失败、畸形结果均明确抛异常，适用时从异常 `getResponse()` 读取结构化结果。
- `E10Exception` 按 Reason 分类：CONFIGURATION、INVALID_REQUEST、CLOSED、CONNECTION、TIMEOUT、HTTP_STATUS、JSON_PARSE、PROTOCOL、EXECUTION、RESULT_ERROR。已取得非 2xx 时以 HTTP_STATUS 为主，正文诊断失败保留在 cause。
- SDK 不自动重试、重定向或刷新 Token。`NOT_SENT` 表示请求未发出。`RESPONSE_RECEIVED` 只表示收到响应。**超时或断连可能已在 ERP 产生副作用，遇到 `UNKNOWN` 先回读核对，禁止盲目重放写请求。**
- rawResponse 仅为完整 UTF-8 解码原文；超限或编码无效时不提供原文，不用截断文本代替。原文、parameter、description、tokenId、cause 可能含敏感数据，不直接写日志或返回前端；不要启用 Apache wire/header 日志。
- 面向当前用户的纯文本提示使用 `E10Exception.getErrorMessage()`，提取失败描述、逐项 message、网络原因或映射字段类型。不要将其当成 HTML 或写入公共日志。用 `getCorrelationId()` 追踪，`getMessage()` 仍为技术摘要。状态和重试判断只依据 reason、outcome 和业务结果。

**范围限制：** Gateway只做catalog路由与已知字段映射；Java运行时不实现DCXML解析、MES Adapter、数据库、业务状态机、业务幂等或自动重试。

完整状态映射和诊断约束见 [E10 接入 Skill](../skills/digiwin-e10-client-usage-skill.md#5-失败部分成功与未知结果)。

部分成功时从异常中核对成功项和失败项，不能重发整批。需要原文时在发送前选择通用调用，不要为补取原文再次调用。

## 公共结果提取

公共模型位于`com.lixin.capability.digiwin.e10`，与具体业务DTO分离：

```java
import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10Exception;
import com.lixin.capability.digiwin.e10.E10GatewayRegistry;
import com.lixin.capability.digiwin.e10.E10OperationResult;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.E10QueryResult;
import com.lixin.capability.digiwin.e10.E10Response;

public final class E10CommonResultExample {
    public static JsonNode queryRows(E10GatewayRegistry registry, String queryServiceName) {
        E10QueryRequest query = E10QueryRequest.builder()
                .pageSize(20).pageNo(1).getSchema(false).getCount(false).build();
        E10QueryResult result = E10QueryResult.from(registry.execute(queryServiceName, query.toParameterNode()));
        return result.getRows(); // cnt可在同一个result读取，不补0、不重复请求。
    }
    // 常规Gateway直接getRecords；仅在catch中有意核对部分成功时使用提取器。
    public static E10OperationResult partialResult(E10Exception failure) {
        E10Response response = failure.getResponse();
        if (response == null || response.getItemStatus() != E10Response.ItemStatus.PARTIAL_SUCCESS) throw failure;
        try { return E10OperationResult.from(response); }
        catch (E10Exception diagnosticFailure) {
            failure.addSuppressed(diagnosticFailure);
            throw failure; // 诊断失败不能替换原始调用异常。
        }
    }
}
```

- Gateway 与通用调用共用 `E10QueryRequest`。其 `toParameterNode()` 返回独立的内层 JSON，不含 `std_data`。
- `E10QueryResult.from(E10Response)`显式要求parameter对象及rows数组。rows缺失、null、类型错误分别报告固定本地原因的PROTOCOL，并保留原响应，可从原节点结构区分；空rows合法。cnt保持原始JsonNode，缺失、null及原值可区分，不擅定所有接口的数量类型。
- `E10OperationResult.from(E10Response)`只解析已收到的响应，不发送HTTP。要求result对象；success/error可缺失/null/数组，字段缺失不伪造成空数组。getSuccess/getErrorNode/getResult/getParameter/getResponse保留原始结构；getErrors仅error数组存在时返回Optional只读列表，包括合法空数组。两个空数组或无分类项保持UNKNOWN，不能判成功。
- OperationResult沿用原ExecutionStatus/ItemStatus，只有整体SUCCESS且逐项ALL_SUCCESS时isSuccess为true。Client/Gateway的业务失败或部分成功均从exception.getResponse调用同一解析器，保留全部批量成功/失败项，不要求docNo，不覆盖原执行码。正常Gateway调用方不需要重复判断业务状态。
- `E10OperationResult.requireSuccess(Function<JsonNode,T>)`要求明确success数组并返回只读列表；缺失/null抛PROTOCOL。`mapSuccess(Function<JsonNode,T>)`显式映射全部success项并返回Optional只读列表；不依赖整体成功状态，映射失败为PROTOCOL且保留原始响应。它不触发HTTP，不猜success项包装。
- `E10ItemError`保留完整错误及未知字段。message/stack按已见字符串结构解析，可缺失/null；其他类型明确报错，完整原文仍在原响应中，不强制转换或只保留第一条错误。data保留任意JSON及其字符串数字/布尔字符串/嵌套结构，不把工单明细写进公共类。
- stack/data/远端message可能敏感，只允许显式读取；默认toString不包含这些值，不把.NET堆栈转成Java异常。公共提取失败抛PROTOCOL并保留原始E10Response；原始调用能力、错误码及HTTP资源行为不变。

真实响应衍生Fixture只用于离线验证，凭据、业务值及完整服务端堆栈已脱敏。范围与验收见[公共契约实现报告](reviews/digiwin-e10-oapi-common-contract-implementation.md)。

## 离线核对字段

在仓库根目录执行 `python3 scripts/find-e10.py MO -o Create --fields`。按操作和明细路径核对 `alias`、`kind` 与 `typeSource`。标记为 `default.String` 的字段使用 SDK 本地约定，目标环境仍需核验。类型规则见 [e10_field_types.py](../scripts/e10_field_types.py)。

[全量清单](../scripts/e10-generated-contracts.json)保留隐藏列。207 个 Query 行模型包含 6,901 个可见定义列和 7 个样本补充字段。[MO 清单](../scripts/e10-mo-generated-contracts.json)中，1,040 个定义列有 634 个隐藏列，11 个行模型另有 6 个样本补充字段。已建模字段不代表必填字段。

## 已知限制与验收记录

- 目录含 18 个分组、211 个服务类型、1,022 个操作。3 个类型的 12 个操作缺少独立模型，部分明细缺少 Alias。具体对象、默认项目和版本差异见 [Skill 第 7 节](../skills/digiwin-e10-client-usage-skill.md#7-覆盖范围缺口与兼容性)。
- [8 个未确认操作与 10 个属性](reviews/digiwin-e10-stage-closeout.md)标记为 `DEFERRED / CONTRACT_UNVERIFIED`。标记不阻止运行，类型化请求仍不完整。未获新授权不恢复绑定研究或联调。
- [工单字段与 Query、Read 复验](reviews/e10-p0-field-audit.md)和[品号只读联调](reviews/digiwin-e10-oapi-live-read-verification.md)仅覆盖当次测试的服务、样本与身份。目录覆盖不代表写入或其他账套已通过验收。

| 查阅内容 | 记录 |
|---|---|
| 接口资料及生成规则 | [原始定义](contracts/digiwin-e10/README.md) · [Gateway 覆盖](reviews/digiwin-e10-oapi-gateway-implementation.md) · [绑定缺口](reviews/digiwin-e10-gateway-contract-p2-fixes.md) |
| 协议与历史决策 | [协议审查](reviews/digiwin-e10-oapi-protocol-audit.md) · [底座实现](reviews/digiwin-e10-oapi-foundation-implementation.md) · [API 迁移与分页实测](reviews/e10-api-round4.md) |
| 资源与性能 | [生命周期和连接池](reviews/e10-lifecycle.md) · [响应内存测试](reviews/e10-response-memory.md) |

## 真实环境只读测试

`E10OapiLiveReadIT` 是显式选择的测试工具，不是业务 API，普通 `mvn test` 不运行它。新一次真实调用需要另行明确授权和完整配置，不沿用历史调用预算。它固定执行一次 `e10.oapi.item.list.data.query.get`，第一页 5 条，不自动重试或翻页。

唯一配置来源为环境变量：

```text
E10_IT_ENABLED=true
E10_IT_ENDPOINT
E10_IT_HOST_VER
E10_IT_HOST_PROD
E10_IT_HOST_TIMEZONE
E10_IT_HOST_IP
E10_IT_HOST_ID
E10_IT_HOST_LANG
E10_IT_HOST_ACCT
E10_IT_SERVICE_PROD
E10_IT_SERVICE_IP
E10_IT_SERVICE_ID
```

HOST_ID 必须存在但允许空字符串，其余必须非空，endpoint 必须匹配 IT 中的固定目标。不从旧配置、截图推导身份。仅在已获得当次授权并注入配置后显式运行：

```bash
mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10OapiLiveReadIT test
```

`-o` 仅禁止 Maven 下载依赖，**不会阻止 IT 访问真实 ERP**。失败后停止定位，不能自动重跑。`E10_IT_DIAGNOSTICS=true` 单独不会触发 HTTP，仅控制受限诊断摘要；`E10OapiHeaderParityIT` 仅访问回环地址做 Header 对照，本地对照不能替代 ERP 验收。

生成器检查、Java 8 示例编译和其他测试的启用条件见 [Skill 第 8 节](../skills/digiwin-e10-client-usage-skill.md#8-验证与维护按当前任务选择)。历史记录不构成新授权。


## 人工维护 DTO

普通 DTO 继续自动生成。仅对需要保留手工实现的 Query 行或交换请求、响应类，在类声明前单独一行添加 `@E10ManualMapping`，导入 `com.lixin.capability.digiwin.e10.E10ManualMapping`。该注解只保留在源码。保护单位为整类，后续新字段也需要人工同步。

1. 首次运行 `python3 -B scripts/generate-e10-gateways.py --check`。未填写摘要时检查会停止，显示生成版本对照及待核对的注解。逐项核对官方定义、Java 接口及历史报文类型后填写 `@E10ManualMapping("核对后的摘要")`。摘要覆盖默认生成源码和字段定义，模板变化也可能触发复核。
2. 生成和检查都跳过已确认类的 Java 覆盖。摘要变化、缺失或受保护模型从分组中消失时，在写入前停止。按提示人工合并后再更新摘要。需要恢复自动维护时，移除注解并重新生成。不要只删除注解值。分组生成不会更新全量清单，正式同步须在仓库根目录运行全量生成和检查。
3. `find-e10.py --fields` 的 manualMapping 标记表示实际实现以手工 Java 为准。清单保留推导的字段契约，标准构造赋值中改变的标量读取器记为 ManualMapping。调拨、库存交易、采购到货 Read 单身和采购退货 Query 行及 Read 表头、明细使用类级保护。到货特采库存单位数量 accept_deviation_inventory_unit_qty 和退货件数（列表 pieces、详情 number_of_pieces）、退货表头原币和本币未税金额及税额、单据顺序、明细已出库业务数量和四项结算金额接受数字或文本。退货明细 minus_stock_in_qty 接受布尔或文本。采购订单 Read_0001 明细同样使用类级保护。DCXML 为 PURCHASE_ORDER_D.DIRECT_SUPPLY 声明别名 direct_supply，未指明 JSON 标量类型。实测返回布尔值，getDirectSupply() 接受布尔或原有文本并返回 String，数字、对象或数组仍触发 PROTOCOL。上述字段保留 String getter 和原始 JSON 类型。摘要不验证手工逻辑，修改后必须运行 Java 映射回归。
4. 本地有授权原包时运行 `python3 -B scripts/test_e10_manual_mapping.py`，覆盖保留、解除、契约变化和过期删除保护。测试仅操作临时 Java 目录。

### E10 单据提交和字段诊断

`E10Exception.isDefinitiveFailure()` 仅在未发送或 ERP 明确全部拒绝时返回 true。其他写入异常须核对原单。类型化 Query 和操作结果映射按响应聚合字段类型错误，`getErrorMessage()` 按行和明细路径列出每类冲突的首个位置，不含字段值。有冲突仍抛 PROTOCOL，不返回部分 DTO。JSON 语法或信封损坏时无法继续遍历。
