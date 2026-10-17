# 鼎捷 E10 OAPI HTTP 协议审查

审查日期：2026-10-17。交付性质：只读协议事实审查，非实现方案批准、非官方协议说明、非 ERP 联调验收。

## 1. 范围、版本与证据等级

- 样本仓库：`/Users/user/work/heri/ktg-mes`，分支 `master`，HEAD `14f486d24c0162758ee10dc05aa69253760be89e`；审查开始时 Git 工作区干净。
- 报告仓库：`/Users/user/work/lixin/lixin-common-capability`，分支 `main`，起始 HEAD `703477db2f1c90bfc4458fb56aa6f23d885d2f48`。已有 WxPusher 测试修改及未跟踪 `log/`，本轮保留。
- 唯一新增交付物为本文。未修改任何业务代码、配置、数据库、依赖，未启动应用、执行 Maven、调用 ERP 或下载依赖。
- 搜索 Java、配置、测试、`docs/`、`doc/`、可见本地 `.log`；未找到可核验本次协议的完整历史 HTTP 报文。样本 `knowledge/` 不存在，报告仓库未找到同主题文档。
- `ktg-mes/AGENTS.md` 的“代码审查范围”明确排除 `ktg-wheel`。全局检索识别到该目录的历史副本，但不把它作为本报告协议或质量判断依据；`archive/` 同样不作为活跃调用链。

证据标签：**S**＝当前源码/配置事实；**T**＝已有测试源码中的 Mock/断言，未在本轮运行；**H**＝历史文档/Fixture 声称的事实，缺少完整传输证据；**U**＝未知/待官方或测试环境验证；**R**＝基于源码的风险推理。

核心结论：样本的主链路是 **POST 完整配置 URL + JSON Body + `digi-*` Header**。不存在已发现的出站 Bearer Token 获取/刷新流程。`digi-key` 为两个 Header JSON 原字符串拼接后的大写 MD5。此结论只适用于已审查的 E10 数据交换入口，不能推广为鼎捷所有 OAPI 产品/网关的认证协议。

## 2. 完整调用链与证据索引

以下链接均指向当前样本仓库绝对路径；代码行号以本次工作树为准。

| ID | 文件、类、方法与关键行 | 能证明的事实 |
| --- | --- | --- |
| S01 | [WorkorderRequestController.approve](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/pro/request/controller/WorkorderRequestController.java:82)，82–84；类路由18 | MES 入口 `POST /mes/pro/workorder-request/{id}/approve` → `service.approve`，这是 MES 路由，不是 ERP URL |
| S02 | [WorkorderRequestService.approve](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/pro/request/service/WorkorderRequestService.java:137)，137–189；注入38 | 准备参数、保存创建中状态 → 163 `erp.create` → 校验返回单号 → 181 `erp.confirm`；异常进入 UNKNOWN |
| S03 | [OapiWorkorderErpGateway.create / toE10Payload](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/pro/request/gateway/OapiWorkorderErpGateway.java:25)，25–61 | `@Value("${oapi.YWMS.url}")`；选用 `E10_WO_DATA_CREATE`；组装 DTO；以 `MoResult.class` 解析；31取首条 `docNo` |
| S04 | [OApiHttpUtils.insertService / post / buildHeaders](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/oapi/utils/OApiHttpUtils.java:45)，45–80、149–155、202–213 | prototype Host/Service → 公共信封 → Headers/摘要 → Fastjson → `HttpPost(url)` → HttpClient.execute → 仅 HTTP 200 解析 |
| S05 | [HeaderUtils.addHeader / addMd5Header](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/utils/HeaderUtils.java:50)，50–58、69–89 | 根据 `@Header` 命名并序列化；有序拼接 Header 值，用默认字符集 MD5、转大写；无 secret/Body 参与 |
| S06 | [DiGiHost](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/oapi/domain/DiGiHost.java:13)，13–46、105–111 | prototype；绑定 `oapi.ywms.host`；8 个字段；timestamp 懒生成 |
| S07 | [DiGiService.getQualifiedName](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/oapi/domain/DiGiService.java:11)，11–37、65–101 | prototype；绑定 `oapi.ywms.service`；仅 ywms/ytest 服务替换 namespace；标准 e10 服务原样 |
| S08 | [OApiRequestUtils](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/oapi/utils/OApiRequestUtils.java:21)，21–58、70–79、118–132 | 创建 `std_data.parameter`；写入用 datas、读取/确认/删除用 dataKeys，query 用分页/条件 |
| S09 | [HttpUtils.getEntity / parseObject](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/utils/HttpUtils.java:39)，39–49 | EntityUtils 解码、consume；Fastjson 反序列化 |
| S10 | [OApiResponseUtils](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/oapi/utils/OApiResponseUtils.java:15)，15–72 | execution、result.success/error、rows/cnt 读取；没有完整统一成功判定 |
| S11 | [HttpClientConfig.closeableHttpClient](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/config/HttpClientConfig.java:28)，28–54 | 连接池、连接/Socket/响应/借连接超时、默认 HTTP/HTTPS Socket Factory |
| S12 | [HttpClientProperties](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/config/properties/HttpClientProperties.java:7)，7–19 | `httpclient` 绑定与 Java 默认值 |
| S13 | [application.yml](/Users/user/work/heri/ktg-mes/ktg-admin/src/main/resources/application.yml:69)，69；[application-thailand-dev.yml](/Users/user/work/heri/ktg-mes/ktg-admin/src/main/resources/application-thailand-dev.yml:99)，99–145 | 源文件默认 profile thailand-dev，Host/Service/URL 及超时配置；不是运行进程实际 profile 证明 |
| S14 | [application-dev.yml](/Users/user/work/heri/ktg-mes/ktg-admin/src/main/resources/application-dev.yml:137)，137–181；[application-prod.yml](/Users/user/work/heri/ktg-mes/ktg-admin/src/main/resources/application-prod.yml:117)，117–161 | 国内配置完整 URL `/External` 与 httpclient 覆盖值 |
| S15 | [E10MoCreatePayload](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/pro/request/gateway/payload/E10MoCreatePayload.java:11)，11–40；[E10MoProductPayload](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/pro/request/gateway/payload/E10MoProductPayload.java:9)，9–16 | DTO → 外部 JSON 字段名、类型 |
| S16 | [Response](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/oapi/domain/Response.java:5)，5–14；同目录 `Request`3–4、`StdData`3–23、`Parameter`7–28、`Execution`5–15、`Result`5–8、`Error`5–8 | 请求/响应公共模型、字段映射 |
| T01 | [OapiWorkorderTransportTest](/Users/user/work/heri/ktg-mes/ktg-mes/src/test/java/com/ktg/mes/pro/request/OapiWorkorderTransportTest.java:38)，38–105、153–186 | Mock HTTP 200 成功/业务拒绝、503、异常 cause 与响应 close 断言；不是服务端报文 |
| T02 | [DiGiServiceTest](/Users/user/work/heri/ktg-mes/ktg-mes/src/test/java/com/ktg/mes/erpapi/oapi/domain/DiGiServiceTest.java:13)，13–43 | namespace 序列化预期与 e10 原名保留 |

主链还原：S01 → S02 → S03 → S04.insertService → S06/S07 → S08 → S04.buildHeaders/S05 → S04.post/共享 S11 Client → S09 → S10 → S03.docNo → S02 后续处理。

**认证处理发生在发送前的 Header 构造环节，没有独立登录 HTTP 请求。** `FactoryContext.erpPlantCode()` 在 S03:39 填 Body 的 `om_site_id`；在已审查链路中，没有发现其覆盖 URL、Host 或 Service Header 的处理器。不能把工厂 Body 字段等同于独立租户认证。

## 3. Header 及认证参数矩阵（最高优先级）

“必需”区分客户端固定发送与服务端必填。本轮未做删除字段试验，不能据“客户端发送”证明“服务端必填”。

| Header 名称 | 值的来源 | 是否必需 | 生成方式 | 证据 |
| --- | --- | --- | --- | --- |
| Content-Type | 固定 `application/json` | 客户端固定发送；服务端要求 U | setHeaders；Entity 另使用 APPLICATION_JSON | S04:50–54、149–155 |
| digi-type | 固定 `sync` | 客户端固定发送；服务端要求 U | 字面量 | S04:152 |
| digi-data-exchange-protocol | 固定 `1.0` | 客户端固定发送；服务端要求 U | 字面量 | S04:152 |
| digi-host | `oapi.YWMS.host` 配置及 timestamp | 客户端固定发送；各子字段必填 U | Fastjson JSON 字符串 | S05:50–58、S06 |
| digi-service | `oapi.YWMS.service` 配置及调用选择的服务名 | 客户端固定发送；各子字段必填 U | Fastjson JSON 字符串，name 来自 getQualifiedName | S05、S07 |
| digi-key | digi-host 字符串 + digi-service 字符串 | 客户端固定发送；服务端校验规则 U | 有序无分隔拼接 → MD5 hex → 大写 | S04:154、S05:74–88 |
| Accept | 主链未设置 | 无显式发送要求 | 不可把 postMes 的 Accept 复制到主链事实 | S04:45–80；postMes:121–122 |
| Authorization / Bearer | 主链未发现 | 无客户端依赖证据 | 无 Token 注入或拦截器 | S04/S05；全局检索 |
| appKey / appSecret | 主链未发现 | 无客户端依赖证据 | 无 Header/Query/Body 注入 | S04–S08 |
| 独立 tenant/company/factory Header | 未发现 | 未知 | 账号和产品标识位于 digi-* JSON；工厂字段位于业务 Body | S06/S07、S03:39 |
| 独立 timestamp / Nonce / Signature | 未发现独立 Header | 未知 | timestamp 在 digi-host；摘要 Header 名为 digi-key；无 Nonce | S04–S07 |
| Host、Content-Length、User-Agent、Connection 等 | HTTP 库传输处理 | 不是源码业务 Header 清单的一部分 | 实际自动附加值未抓包核验 | S11；U |

`digi-host` JSON 可序列化字段：`ver, prod, timezone, ip, id, lang, acct, timestamp`。配置前缀是 `oapi.ywms.host`，YAML 使用 `oapi.YWMS.host`。`acct` 注释写“用于集成的 E10 账号，模拟登录”（S06:41–43），但服务端实际身份校验和授权方式仍待官方确认，不能断言仅有 acct 就足够认证。

`digi-service` JSON 字段：`prod, ip, id, name`。`namespace` 与 `issueReceiptConfirmEnabled` 被 `serialize=false` 排除；name 是 `getQualifiedName()` 输出。id 注释以 `{E10帐套ID}_External` 为例，这是注释约定，不是客户端自动追加规则；源码按配置原样发送。

摘要的精确源码规则（S05）：

```text
H = 实际发送的 digi-host Header 值（Fastjson 输出）
S = 实际发送的 digi-service Header 值（Fastjson 输出）
digi-key = UPPERCASE(HEX(MD5((H + S).getBytes())))
```

没有冒号、换行、分隔符、appSecret、Body、URL 或独立时间戳再次拼入摘要；timestamp 已包含在 H 中。`getBytes()` 未显式指定字符集，依赖 JVM 默认字符集。必须对**同一份已序列化 Header 字符串**计算并发送，不能先算 MD5 后重排 JSON 字段、修改空格或重建 timestamp。源码没有 JSON canonicalization；字段顺序是否可任选及服务端如何校验仍为 U。MD5 无 secret 参与是源码事实，不能把它当作已证明安全的密码学身份认证。

## 4. 认证生命周期与 Token 刷新流程

源码生命周期：读取完整 URL/Host/Service 配置 → 本次调用从 Spring 获取 prototype Host/Service → 设置接口名 → Host 第一次 getTimestamp 时生成时间 → JSON Header → digi-key → POST → 读取 HTTP/业务结果。首次与后续请求采用同一路径。

| 问题 | 已确认结论 | 边界 |
| --- | --- | --- |
| 首次如何认证 | 发送上节身份描述与 MD5 Header；无前置 Token HTTP 调用 | 服务端信任配置、账号权限、网络白名单 U |
| Token 获取/缓存/有效期 | 未发现出站 access-token 获取、Cache、TTL 或 expiry 字段 | 不能据此认定其他 E10 网关也无需 Token |
| Token 自动刷新/失效 | 无已实现刷新、过期重试或撤销流程 | 不得虚构 OAuth/refresh_token 接口 |
| HTTP 401/403 | 与其他非 200 一样由 post 返回 null | 后续调用易 NPE；不刷新、不特别分类，S04:72–79 |
| HTTP 200 的认证业务错误 | 通用响应解析；execution=-1 可抛 ServiceException | 无认证错误码专用识别、刷新或重放，S10 |
| 并发重复刷新 | 没有刷新实现，因此无刷新锁/single-flight | 无法评价不存在的刷新过程 |
| 并发参数共享 | 标准封装每次 getBean prototype，减少 Service.name 串写 | 直接 post 调用可传共享对象；timestamp getter 会缓存到对象，复用时可能陈旧 |
| token_id 是什么 | `Execution.tokenId` 映射 `execution.token_id`，S16 | 只有字段/工具 getter，没有找到业务调用 getter 后回填请求；不能认定为访问 Token 或 Trace ID |

时间戳格式 `yyyyMMddHHmmssSSS`；使用 `LocalDateTime.now()`，没有按 `host.timezone` 转换。配置时区字段与 JVM 时间可能不一致（R）；服务端容差、时区解释、重放校验 U。传入显式 timestamp 时 getter 不会刷新。

全局搜索命中的 `ktg-framework/.../openapi/OpenApiTokenController.java:18–24` 是 **MES 自己的入站 `/open-api/token`**，使用 appKey/appSecret；同目录 AuthorizationInterceptor 是入站 MVC 拦截器。与 E10 出站 HttpClient 主链没有已发现的调用依赖，不能把它的 Token 协议套到 E10。WebClient/Feign/RestTemplate/HttpHeaders 搜索未找到主链中的使用。

## 5. URL、Method、传输与 Body

### 5.1 最终 URL 构造规则

S03 与各 ERP Service/Manager 都注入 `${oapi.YWMS.url}`，S04 直接 `new HttpPost(url)`。这里配置项已经是完整端点，**不存在 baseUrl + serviceName 或额外 API path 的拼接**，也未添加认证 Query 参数。

| 配置 | 脱敏后的完整端点形态 | 证据 |
| --- | --- | --- |
| dev / prod / test / dev-database 的 YWMS | `http://<ERP_HOST>:<PORT>/External` | application-dev.yml:152；prod:132；test:142；dev-database:147 |
| thailand-dev 的 YWMS | `http://<ERP_HOST>:<PORT>/CROSS/RESTful` | application-thailand-dev.yml:116 |

这些 YWMS 配置 URL 未带 Query。源码默认 profile 为 thailand-dev，但环境变量、启动参数和外部配置可覆盖，**未查看实际进程或生产配置**。不能报告当前部署一定访问哪个主机。接口名称 `e10.oapi.wo.data.create` 只放入 `digi-service.name`，不出现在 Body 或 URL（S03/S07）。`ywms.*` / `ytest.*` 可替换第一段 namespace，`e10.*` 保持原样（T02 有对应断言）。

### 5.2 传输参数

| 项目 | 当前实现 |
| --- | --- |
| Method | 主链所有 query/read/create/update/delete/confirm 都是 HTTP POST；方法名 delete 不代表 HTTP DELETE |
| 请求编码 | Fastjson → StringEntity(ContentType.APPLICATION_JSON)；构造调用未显式传 Charset，具体库编码行为未在本轮按字节运行核验；主链 Content-Type 显式值没有 charset |
| 响应编码 | EntityUtils.toString(entity)，没有主链固定 UTF-8 参数；由实体声明/库解码规则决定 |
| TLS | S11 注册标准 SSLConnectionSocketFactory；没有自定义 trust-all、HostnameVerifier、证书或 TLS 版本/密码套件设置；已查看 YWMS 配置为 HTTP，不能据客户端支持 HTTPS 宣称链路已加密 |
| Redirect | 未设置专用重定向策略；依赖 HttpClient 默认，未验证 POST 遇 301/302/307/308 的行为和跨主机 Header 传播 |
| Proxy | 未发现本主链显式代理、代理认证、route planner 或 useSystemProperties；外部网络代理情况未知 |
| Retry | 无业务重试循环、无定制 retry strategy，也未显式 disableAutomaticRetries；不能宣称“绝不重试”，具体库默认触发条件 U |

超时及池大小（S11/S12；各所查 profile 一致覆盖）：

| 配置键（httpclient 前缀） | Java 默认 | profile 配置值 | 用途 |
| --- | --- | --- | --- |
| max-total | 50 | 50 | 总连接数 |
| default-max-per-route | 50 | 25 | 单路由连接数 |
| connection-request-timeout | 5000ms | 3000ms | 借连接等待 |
| connect-timeout | 3000ms | 50000ms | 建连 |
| socket-timeout | 5000ms | 5000ms | Socket 超时配置 |
| response-timeout | 3000ms | 30000ms | 响应等待配置 |
| validate-after-inactivity | 2000ms | 未覆盖，沿用2000ms | 空闲后连接校验 |

这些是设置项，不等于一次调用的总时限；Socket 与 response 超时在实际执行中的作用边界未验证。无显式整体 deadline、连接 TTL（代码注释掉）、空闲回收调度；共享 Spring Client 的销毁关闭行为未运行验证。依赖声明：根 `pom.xml:28` Fastjson 1.2.80、`:37/70–71` HttpClient5 5.3.1；未执行 dependency:tree，不能把声明等同于最终运行 classpath。

### 5.3 公共请求信封

`Request<T>` 继承 `Response<T>`，不是独立 HTTP Request 类型（S16）；顶层 `std_data` 来自 `@JSONField`。S08 构造：

| 操作 | `std_data.parameter` 下字段 | 发送路径 |
| --- | --- | --- |
| create / update | `datas: [...]` | S04:202–235 |
| read / delete / confirm / disconfirm | `dataKeys: [...]` | S04:173–185、282–318 |
| query | `pageSize, pageNo, isGetSchema, isGetCount, conditions, orders` | S04:252–267；S08:50–58 |

`conditions` 元素使用 `field_name, operator, value`（[Condition.java:9](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/oapi/domain/Condition.java:9)）；`orders` 元素使用 `field_name, order_type`（同目录 Order.java:9–13）。pageNo=1 的调用样本存在于 MoManagerImpl:57–66，但零基页码是否允许、最大页长、排序/过滤操作符全集 U。参数区没有统一认证字段。

### 5.4 工单新增 DTO 序列化

S03:34–61 实际赋值，S15 映射 JSON：

- 工厂 `om_site_id` 来自 FactoryContext；`doc_type_no` 来自生产参数；`item_no` 来自输出品号。
- `doc_date` / `bom_date` 为字符串，DateUtils.getDate 使用 `yyyy-MM-dd`（`ktg-common/.../DateUtils.java:26,52–54`）；计划起止日期经 toString 成字符串，空值保持 null。
- `plan_qty` 为 BigDecimal，主表及 MO_PRODUCT 均为数值类型；`seq` / `output_type` 是字符串；`stock_in_application` 是字符串 `"True"`，不能改写成 JSON boolean 并声称等价。
- 非空的生产/管制部门、管制人员、工作中心和仓库由业务命令或当前用户名提供；它们不是通用协议固定值。
- `MO_PRODUCT` 是嵌套数组。实际 create 路径未设置 `MO_D`、`MO_DEMAND`，不可从测试中的不同模型补入主链。
- 主链调用无自定义序列化 feature，未检出全局 WriteMapNullValue 等改写；null 字段按默认序列化省略的源码预期处理（未运行序列化验证）。DTO 声明字段不代表本次请求一定携带，也不证明服务端可选。
- 无 form-urlencoded、Base64、加密 Body、手工 URL 编码或双重 JSON 字符串包装。特殊字符交由 JSON 序列化；服务端对中文 Header、字符转义、超大/高精度数值的接受规则 U。

### 5.5 脱敏完整 HTTP 请求模板

这是 **S03–S08 源码推导的完整应用请求模板，不是抓包，不是已在 ERP 成功执行的报文**。值全部为虚构占位，日期固定仅为展示。Header JSON 按展示原字符串计算摘要；实际传输 Host/长度由客户端生成。`<RECOMPUTE_DIGI_KEY>` 必须对最终 H+S 重新计算，不能直接发送；未补猜未知业务字段。

```http
POST /External HTTP/1.1
Host: erp.example.invalid:8014
Content-Type: application/json
digi-type: sync
digi-data-exchange-protocol: 1.0
digi-host: {"acct":"<ERP_ACCOUNT>","id":"<CALLER_ID>","ip":"<CALLER_IP>","lang":"zh_CN","prod":"<CALLER_PRODUCT>","timestamp":"20261017103000000","timezone":"+8","ver":"5.7"}
digi-service: {"id":"<ERP_SERVICE_ID>","ip":"<ERP_SERVICE_IP>","name":"e10.oapi.wo.data.create","prod":"E10"}
digi-key: <RECOMPUTE_DIGI_KEY>

{
  "std_data": {
    "parameter": {
      "datas": [{
        "om_site_id": "<PLANT_CODE>",
        "doc_type_no": "<DOC_TYPE>",
        "doc_date": "2026-10-17",
        "item_no": "<ITEM_CODE>",
        "bom_date": "2026-10-17",
        "production_department_no": "<DEPARTMENT>",
        "production_control_department_no": "<CONTROL_DEPARTMENT>",
        "production_control_no": "<CONTROL_PERSON>",
        "plan_qty": 100,
        "plan_start_date": "2026-10-17",
        "plan_complete_date": "2026-10-18",
        "stock_in_warehouse_no": "<WAREHOUSE>",
        "stock_in_application": "True",
        "workstation_source_type": "WORK_CENTER",
        "workstation_no": "<WORK_CENTER>",
        "MO_PRODUCT": [{
          "seq": "1",
          "output_type": "1",
          "item_no": "<ITEM_CODE>",
          "plan_qty": 100,
          "warehouse_no": "<WAREHOUSE>"
        }]
      }]
    }
  }
}
```

若选泰国配置，request-target 改为 `/CROSS/RESTful`，Host/Service 身份取对应环境配置；标准 e10 服务名不改前缀。完整 URL 为 `http://erp.example.invalid:8014/External` 的示意形态，域名不可解析用于防止误投递。正文空白仅为可读性，源码通常输出紧凑 JSON；Body 不参与该摘要。

## 6. Response 结构与 HTTP/业务错误处理

### 6.1 结构与单号

- 公共外壳：`std_data.execution`、`std_data.parameter`（S16）。execution 字段 `code, sql_code, description, token_id`；不保证每次都出现。
- 写入/按键 read 的旧封装读取 `parameter.result.success` 与 `parameter.result.error`。Error DTO 仅定义 `message`、`data`；**未建模统一 item-level 错误码字段**。CE1805 等出现在历史消息文本中，不能自行补出 `error.code`。
- query 读取 `parameter.rows` 与 `parameter.cnt`，请求有分页参数；未确认响应必带 pageNo/pageSize、总数启用条件或 schema 返回形态。
- 标准工单新增用 `parameter.result.success[0].docNo`（S03:31；[MoResult.java:3–5](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/pro/request/gateway/payload/MoResult.java:3)）；老业务 DTO 如 Mo 使用 `DOC_NO` 等映射。不能把所有接口返回单号统一硬编码成同一个 JSON 属性。

### 6.2 有来源的成功、失败样例

**真实完整成功/失败 HTTP 响应：本轮未取得，不能提供“已联调确认”样例。** 以下结构确实存在于已有 Mock 测试，证明本地代码的解析预期；不证明 ERP 一定返回这些字段。

T01:63–66：HTTP 状态由 Mock 指定为200，成功 Body 原样样例（MO-1 为 Fixture）：

```json
{"std_data":{"execution":{"code":"0"},"parameter":{"result":{"success":[{"docNo":"MO-1"}]}}}}
```

T01:158–167：HTTP 同为 Mock 200，业务拒绝 Body 原样样例：

```json
{"std_data":{"execution":{"code":"-1","description":"fixture ERP rejected"}}}
```

T01:170–178：确认/删除的 Mock 响应允许成功项没有单号，不能将其推广到 create：

```json
{"std_data":{"execution":{"code":"0"},"parameter":{"result":{"success":[{}]}}}}
```

H：[purchase-arrival-create-minimal-fields.md:82–100](/Users/user/work/heri/ktg-mes/ktg-mes/src/test/resources/oapi/purchase-arrival-create-minimal-fields.md:82) 记录历史新增/回读试验及 CE1805 校验失败文字，但缺少请求 Header、HTTP 状态与完整响应外壳。相邻 `.non-empty.json` 是单据对象 Fixture，顶层 DOC_NO 等，不是完整 OAPI HTTP Response。两者只可作字段/历史错误交叉线索，不可包装成完整成功/失败响应。

### 6.3 当前成功判断与缺陷

| 层次 | 当前代码行为 | 审查结论 |
| --- | --- | --- |
| 网络异常/超时 | S04 catch 后 RuntimeException(message,cause) | 主链保留 cause，但没有稳定网络错误分类；写入结果可能未知 |
| HTTP 非200 | S04 返回 null，连401/403/503也相同 | 丢失结构化状态/响应，后续容易 NPE；不能认定 ERP 未处理 |
| HTTP 200 | 直接反序列化 Response | 仅说明本地进入解析，不代表业务成功 |
| execution.code | S10 只比较字符串 `"-1"` 失败 | T01 的 `"0"` 是成功样本；不能确认所有非 -1 值都是成功；缺 code 会 NPE |
| result.success/error | getSuccessOrError 只在 success 空时检查错误 | success 与 error 同时非空时错误可能被忽略，批量部分成功未显式表达 |
| getSuccess | execution 非 -1 后直接返回 success | 未统一校验 item-level error |
| getReadSuccessOrNotFound | 任意 success 为空/null 都返回空集合 | 注释提 CE66033 未找到，但实现未验证错误码，可能把其他错误当未找到（S10:36–44） |
| getErrorMessage | error 为 null 返回空；否则直接 get(0) | error 空数组会越界；只取第一条丢失其余错误（S10:57–59） |
| 单号 | Gateway 取首条；Service 再检查非空 | 空 success 易越界；无单号不等于创建未发生；S02会记UNKNOWN |
| query | getRows 只排除 execution=-1；getCnt 无成功校验 | 缺失/畸形外壳、错误码全集未处理 |

因此目前可以确认“HTTP 200 与业务成功是两个层次”，本地存在 HTTP 200 业务失败的 Mock 证据；真实环境同类报文仍待联调。未来成功规则应至少区分 HTTP、execution、逐项结果、必需返回数据；最终码表须来自官方/测试环境，不照搬 `code != -1`。

## 7. 公共能力现状、问题与证据

| 能力/风险 | 现状和证据 | 等级 |
| --- | --- | --- |
| HTTP 连接池/超时 | 已有 S11/S12；多调用共享 Spring Bean；无统一整体调用预算 | S/R |
| Retry/重复写入 | 无显式业务 retry；未关闭底层默认 retry；写超时不能知道服务端是否落单或审核 | S/R，默认重试具体行为 U |
| 已选工单入口的超时保护 | S02:165–184 将异常记 UNKNOWN，不自动重新创建/审核；不等于所有其他入口都有保护 | S |
| 幂等/并发 | 通用 transport 无幂等 Header/键、并发限流、结果核对协议；prototype 隔离 Header 可变对象 | S；ERP 幂等保证 U |
| Token Cache/刷新锁 | 无出站 Token Cache 或刷新实现 | S，不应要求复制 MES 入站 Token 实现 |
| 日志 | S04:55–70 只对选中的领料/入库等服务打印 INFO 请求/响应原文和 URL；标准工单 e10 create 不在这个白名单 | S；可能包含敏感业务数据 R |
| Trace ID | 未设置统一 trace/request-id Header；执行结果 token_id 语义未知 | S/U |
| 异常转换 | 网络统一包装 RuntimeException，业务部分抛 ServiceException；非200返回null | S04/S10；风险为诊断信息丢失/错误类型模糊 |
| 响应/资源释放 | 主链 try-with-resources 关闭响应；getEntity consume；共享 Client 不在每次调用关闭 | S04:65–77、S09:45–49；应用关闭行为 U |
| 配置/必填校验 | 仅 Java assert 校验 service.name，生产 JVM 可禁用；Host/Service 各项没有完整校验 | S04:46；R |
| 签名字节/时间 | 默认字符集 getBytes、JVM 本地时间、对象内缓存 timestamp；无 canonicalization | S05/S06；非ASCII、跨区、复用对象兼容风险 R |
| 真实测试误执行 | 两份测试注释声称需要开关，但 assumeTrue 实际已被注释；直接创建 HttpClient 并写 ERP | 下述源码事实；本轮未运行 |

真实写测试风险证据：

- [OapiMoCreateIntegrationTest.java:30–57](/Users/user/work/heri/ktg-mes/ktg-mes/src/test/java/com/ktg/mes/pro/request/OapiMoCreateIntegrationTest.java:30)：36的开关断言被注释，53提供默认真实端点，56–57发送 `e10.oapi.wo.data.create`。
- [OapiWorkorderLiveCreateTest.java:28–55](/Users/user/work/heri/ktg-mes/ktg-mes/src/test/java/com/ktg/mes/pro/request/OapiWorkorderLiveCreateTest.java:28)：36同样注释开关，52–55发送旧工单 create。

这两者都不是“只读测试”。本报告不执行 `mvn test`，也不运行所谓 live/integration 探测。测试类存在不证明曾成功运行；没有使用注释中的“现场抓取”声明替代完整运行证据。

辅助路径识别：`OapiMesProBuckleServiceImpl.sendPostRequest():19–45` 使用 `${oapi.MES.url}` → `OApiHttpUtils.postMes():109–146`，Body 为 ApiMesRequest，经 Jackson 序列化，设置 Content-Type/Accept。配置路径为 `/SMES_Production_Services/InvokeJSON` 或 dev 的 Test 路径，使用 Body header/content 的另一协议。它不调用主链 buildHeaders，没有 digi-key；不可把此分支 JSON/Accept/UTF-8/异常行为混入 E10 `/External` / `/CROSS/RESTful` 契约。

## 8. 新 Java Client 的最小能力清单（建议，未实施）

1. 独立配置完整 endpoint、Host/Service 身份和每次调用的 serviceName；配置缺失显式失败，配置值不得从旧项目复制为默认身份。
2. 构造 JSON digi-host/digi-service、timestamp 与 digi-key；固定序列化一次并复用原字符串；字符集/时区/字段必填和签名规范以待确认项为准。
3. POST JSON 公共信封传输；将公共传输与具体业务 DTO 分离，支持明确响应类型；不把 MES 用户、FactoryContext、单据状态或落库流程引入 Client。
4. 连接池、借连接/建连/响应/整体超时、资源释放；重定向与底层 retry 必须明确配置并测试，写请求结果未知时不得自动重放。
5. HTTP、网络、解析、协议缺字段、execution 失败、逐项错误/部分成功、结果未知分别显式表达；保留安全的原始响应及状态，禁止返回 null 或假成功。
6. 可脱敏日志与调用关联信息，不输出账号、摘要、Token 或业务原文；不能将 token_id 擅定为访问凭证或 Trace ID。
7. 针对 Header 原字符串/MD5、Null/数值/日期、200业务失败、非200、畸形响应、部分成功、超时及响应关闭建立离线合同测试；真实测试必须显式 opt-in，默认不得访问 ERP。
8. 当前样本没有 Token 流程，不凭空实现 Token API。若目标网关经官方确认另有 Token，再定义缓存、TTL、并发刷新、失效分类及安全重试边界。

本轮只列最低要求，不创建模块、Client、业务 API、DTO 或依赖。不将旧项目封装、继承结构、全局 SpringUtils 或静态工具视作新实现标准。

## 9. 尚未确认与下一阶段验证清单

| 待确认问题 | 所需证据/方式（本轮未执行） |
| --- | --- |
| 目标 E10 版本、数据交换项目和网关类型；External 与 CROSS/RESTful 是否完全等价 | 官方版本协议、目标环境配置；先确定要接哪个入口 |
| Header/子字段必填、acct 权限、id 精确格式、IP 字段用途、网络信任边界 | 官方接口配置与授权说明；测试环境只读请求受控删字段验证 |
| 是否有额外 Token/appKey/appSecret/网关前置认证 | 官方目标入口认证规范；不能由当前样本无 Token 推导全产品无 Token |
| digi-key 的算法、大小写、拼接顺序、字符编码与JSON空白/顺序规则 | 官方规范和固定测试向量；中文/非ASCII离线对照，再测试网关 |
| timestamp 时区、容差、精度、重复请求/防重放要求 | 官方文档及测试网关可控时间偏差用例 |
| 成功码全集、认证错误码、sql_code/token_id 含义 | 完整脱敏真实响应与官方错误码表 |
| result.success/error 共存、批量原子性、错误数据关联、read未找到 | 测试环境完整样本；区分无数据、权限错误和部分成功 |
| 标准 e10 与自定义 ywms/ytest 的 Body/Response 差异 | 分服务 schema；不能只靠旧公共模型覆盖所有API |
| docNo/DOC_NO/doc_no、单号生成、必需返回单号规则 | 已部署服务的 schema 与脱敏实际响应；测试环境受控写入需下一阶段另行授权 |
| 分页起始、最大条数、cnt/schema 语义、Null/缺失/空数组差异 | 官方 schema 与只读分页合同验证 |
| 日期格式/时区、数值精度/科学计数法、字符串枚举、中文编码 | 官方字段类型及对照报文，不能仅凭 Java 类型确定服务端要求 |
| 3xx/401/403/429/5xx 行为、重定向敏感 Header 与默认重试 | 离线本地 HTTP 合同测试及实际依赖版本核验；未经授权不打 ERP |
| HTTPS/证书/代理/运行超时覆盖值及真实 profile | 测试部署配置和安全脱敏观测；源码配置不等于部署事实 |
| 创建/审核超时后查询方式、幂等键、重复请求语义 | 官方幂等说明、测试环境专项验证；未确认前不能自动重试写入 |

## 10. 检索覆盖与只读验证回执

已检索关键词：`oapi, digiwin, e10, appKey, appSecret, token, Authorization, HttpHeaders, RestTemplate, WebClient, FeignClient`，以及 `digi-* / closeableHttpClient / HttpPost / OApiHttpUtils / HeaderUtils`。全局命中经过调用关系判别：MES 入站 OpenAPI、外部 MES Gateway、微信等认证不合并到 E10。

主协议资产覆盖：`erpapi/oapi/domain` 的 Request/Response/StdData/Parameter/Execution/Result/Error/Condition/Order/DiGiHost/DiGiService；`oapi/annotation/Header`、`oapi/enums/OApiService`、`oapi/utils/OApiRequestUtils/OApiResponseUtils/OApiHttpUtils`；`erpapi/utils/HeaderUtils/HttpUtils`；HttpClient 配置与 Properties；工单 Gateway 和实际 Payload；所有 profile 的 oapi/httpclient 配置。`oapi/config/ServiceEnumSerializer` 属于相关序列化资产，当前 DiGiService.name 由 getQualifiedName 输出，不按未使用配置推断请求。

下表由当前源码直接调用点检索生成，列出主 transport 的外围调用者，定位业务差异；不是逐个接口已联调清单。

| 调用者文件 | 调用行号 | 调用的封装方法 |
| --- | --- | --- |
| [erpapi/service/impl/EmployeeServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/EmployeeServiceImpl.java:30) | 30 | queryService |
| [erpapi/service/impl/IssueReceiptServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/IssueReceiptServiceImpl.java:192) | 192, 405, 523, 677, 685, 697, 706, 716, 723, 738, 816, 1102, 1259 | confirm, deleteService, disConfirm, insertService, queryService, readService, updateService |
| [erpapi/service/impl/ItemLotServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/ItemLotServiceImpl.java:23) | 23, 32, 39, 45, 63, 82 | deleteService, insertService, readService |
| [erpapi/service/impl/ItemWarehouseBinServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/ItemWarehouseBinServiceImpl.java:38) | 38, 53 | queryService, readService |
| [erpapi/service/impl/MoReceiptServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/MoReceiptServiceImpl.java:95) | 95, 124, 147, 155, 237, 245, 362, 381 | confirm, deleteService, insertService, queryService |
| [erpapi/service/impl/MoServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/MoServiceImpl.java:24) | 24 | readService |
| [erpapi/service/impl/OapiMesProBuckleServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/OapiMesProBuckleServiceImpl.java:45) | 45 | postMes |
| [erpapi/service/impl/OapiMoReceiptRequistionServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/OapiMoReceiptRequistionServiceImpl.java:164) | 164, 226, 234, 363, 429 | confirm, deleteService, insertService, queryService |
| [erpapi/service/impl/OapiTransferDocServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/OapiTransferDocServiceImpl.java:111) | 111, 211, 270, 359, 441, 450, 459, 468, 476, 486 | confirm, disConfirm, insertService, readService, voidService |
| [erpapi/service/impl/ScrapDocServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/ScrapDocServiceImpl.java:85) | 85, 161, 204, 226, 235, 245 | deleteService, disConfirm, insertService, readService |
| [erpapi/service/impl/TransactionDocServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/TransactionDocServiceImpl.java:60) | 60, 303 | insertService |
| [erpapi/service/impl/WarehouseServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/erpapi/service/impl/WarehouseServiceImpl.java:27) | 27, 36 | queryService |
| [manager/impl/EmployeeManagerImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/manager/impl/EmployeeManagerImpl.java:35) | 35 | queryService |
| [manager/impl/IssueReceiptManagerImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/manager/impl/IssueReceiptManagerImpl.java:49) | 49, 65, 91, 107 | queryService |
| [manager/impl/ItemLotManagerImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/manager/impl/ItemLotManagerImpl.java:28) | 28, 38, 49 | insertService, readService |
| [manager/impl/MoManagerImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/manager/impl/MoManagerImpl.java:44) | 44, 57 | queryService, readService |
| [manager/impl/MoReceiptManagerImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/manager/impl/MoReceiptManagerImpl.java:51) | 51, 95, 189, 194, 210, 425, 440, 449, 458, 476, 496 | confirm, deleteService, disConfirm, insertService, queryService, readService |
| [manager/impl/MoReceiptRequistionManagerImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/manager/impl/MoReceiptRequistionManagerImpl.java:38) | 38, 59, 136, 152, 162, 172, 187 | confirm, deleteService, disConfirm, insertService, queryService, readService |
| [manager/impl/TransactionDocManagerImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/manager/impl/TransactionDocManagerImpl.java:33) | 33 | readService |
| [pro/request/gateway/OapiWorkorderErpGateway.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/pro/request/gateway/OapiWorkorderErpGateway.java:29) | 29, 66, 73, 80 | confirm, deleteService, disConfirm, insertService |
| [pro/service/impl/ProAntirustCycleServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/pro/service/impl/ProAntirustCycleServiceImpl.java:263) | 263, 281 | queryService |
| [wm/service/impl/WmTransferServiceImpl.java](/Users/user/work/heri/ktg-mes/ktg-mes/src/main/java/com/ktg/mes/wm/service/impl/WmTransferServiceImpl.java:947) | 947, 1242, 1375, 1754 | deleteService, insertService, queryService, updateService |

### 本轮检查结果

- 运行：规则读取、Git 状态/版本检查、静态全局搜索、逐行调用链/序列化/配置检查、本地日志事件检索、已有测试源码及 Fixture 结构审查。
- Maven 命令和结果：**未执行任何 Maven 命令**。本轮只交付文档，且已发现真实写测试开关被注释，执行全量测试不符合只读约束。
- 未执行：ERP/数据库/Redis/生产请求、单元测试、应用启动、构建、联调、部署、提交、tag、发布。
- 修改文件清单：仅本报告。未修改业务代码；README 不受影响；**本次不影响 Skill，无需更新**。
- 遗留风险：协议必填/认证安全、完整真实响应、错误码、时间戳/字符集、写入幂等与超时未知结果、实际依赖默认 retry/redirect 均未取得真实环境验证。

## 11. 最终回答

**A. 是否已经掌握构造一条 OAPI 请求所需的全部参数？**

**已掌握样本请求的构造字段与算法，但尚未掌握保证目标环境调用成功的全部已验证参数。** 可以按配置构造 URL、POST、digi-* Headers 和公共 Body；目标账号/帐套/项目配置合法性、服务端必填约束、摘要编码与完整业务 schema 仍待确认。不能回答“全部已验证”。

**B. 是否可以在不依赖 ktg-mes 代码的情况下独立实现 HTTP Client？**

**可以独立实现面向该已观察协议的 HTTP 传输与解析层，并用离线合同测试验证。** 不需要依赖或复制 ktg-mes 的类、SpringUtils、业务逻辑及架构。正式接入验收仍依赖官方协议和测试环境；本轮未开始实现。

**C. 哪些协议细节必须通过官方文档或测试环境确认？**

目标网关与版本、真实 endpoint/身份配置、必填 Header/权限及是否另有认证、MD5 字符编码/序列化/时间戳规则、完整真实成功/失败与部分成功响应、错误码及 token_id 含义、接口 schema/返回单号/分页语义、HTTPS/重定向/重试行为，以及写操作幂等和超时后核对方式。详见第9节；未确认前不得宣称生产可用或盲目重试写操作。
