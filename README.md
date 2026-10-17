# lixin-common-capability

这是我在个人项目开发中，持续积累和沉淀通用应用能力的仓库。把用过的第三方接入方式整理成可复用的 Java 模块，并配套提供 Skill，方便自己和 AI 在后续项目中继续使用。

AI 时代，代码可以更快生成，已经验证过的接入方式也值得保留下来。这里同时沉淀实现代码、配置示例、使用约束和验证记录，让 AI 接手新项目时有现成依据，减少重复查文档、封装 SDK 和踩同样的坑，避免重复造轮子。“已验证”的具体范围以各模块的测试和联调记录为准。

目前包含微信、阿里云 OSS、网易云信 IM、高德天气、WxPusher 的 Spring Boot Starter，以及鼎捷 E10 独立 Java Client。模块负责 SDK 初始化、API 调用、签名 / 验签 / 解密、参数校验、响应解析和错误分类；用户绑定、订单、钱包、业务幂等、Controller 和数据库仍由使用它的项目负责。

## 导航

- [配合 AI 使用](#配合-ai-使用)：让 AI 复用已有实现与接入约束
- [模块与能力](#模块与能力)：选择需要的依赖
- [快速开始](#快速开始)：安装、引入与自动装配
- [微信](#微信)：小程序、订阅消息、普通商户支付与回调解析
- [阿里云 OSS](#阿里云-oss)：上传、删除、签名 URL
- [网易云信 IM](#网易云信-im)：账号、Token 与回调验签
- [高德天气](#高德天气)：实况天气与本地缓存
- [WxPusher](#wxpusher)：标准消息推送
- [鼎捷 E10](#鼎捷-e10)：独立 Java Client
- [错误处理与原始响应](#错误处理与原始响应)
- [开发与验证](#开发与验证)
- [其他文档](#其他文档)

## 配合 AI 使用

[skills/](skills/) 中按能力提供接入说明，包含依赖、配置、Client / Service、调用示例、错误语义和不支持的范围。让 AI 协助接入时，将对应 Skill 作为上下文，并要求它先复用已有模块。

例如，接入阿里云 OSS 时，可以这样描述任务：

> 请先阅读本仓库的 `skills/oss-starter-usage-skill.md`，按其中的依赖、配置和调用方式接入阿里云 OSS。复用已有上传、删除和签名 URL 能力；业务目录、附件关系和落库逻辑放在当前项目中。

接入后仍需在目标项目中验证配置、依赖和实际调用结果；Skill 用来传递已有经验与约束，不替代环境验证。

## 模块与能力

所有 Maven 模块的 `groupId` 均为 `com.lixin`，当前源码版本为 `0.1.0-SNAPSHOT`。

| 模块 / artifactId | 当前提供的能力 | 对外入口 |
| --- | --- | --- |
| `lixin-common-capability-wechat-spring-boot-starter` | 小程序登录凭证、手机号、access token、小程序码；订阅消息；普通商户 JSAPI 下单、退款及回调解析 | `WechatMiniappClient`、`WechatSubscribeClient`、`WechatPayClient`、`WechatPayNotifyClient` |
| `lixin-common-capability-oss-spring-boot-starter` | 阿里云 OSS 流 / 字节上传、删除、签名 URL | `LixinOssClient` |
| `lixin-common-capability-netease-im-spring-boot-starter` | 网易云信账号创建、资料更新、Token 刷新、回调验签 | `NeteaseImAccountClient`、`NeteaseImCallbackVerifier` |
| `lixin-common-capability-weather-spring-boot-starter` | 高德实况天气、按 provider + cityCode 本地缓存 | `WeatherService` |
| `lixin-common-capability-wxpusher-spring-boot-starter` | 向单个 UID、多个 UID 或 Topic 发送标准消息 | `WxPusherService` |
| `lixin-common-capability-digiwin-e10` | 通用 OAPI POST、按 OAPI 分层 Gateway、公共参数和有证据的响应模型 | `E10OapiClient`、`Oapi*Gateway` |
| `lixin-common-capability-all-spring-boot-starter` | 聚合以上五个 Spring Boot Starter，不包含 E10 | 仅聚合依赖 |
| `lixin-common-capability-core` | 跨能力共用的基础模块 | 随能力模块引入 |

优先按需引入单个模块。`all-starter` 适用于明确需要全部五个 Starter 的项目；引入依赖不会自动开启所有能力。

## 快速开始

### 1. 准备依赖

当前为本地 / 内部模块，不假定已发布到 Maven Central。未配置内部 Maven 仓库时，先在本仓库根目录安装到本地：

```bash
mvn -q install
```

父 POM 使用 Java 8 source / target，Spring Boot 依赖管理基线为 `2.7.18`。各 Starter 同时保留 Boot 2 的 `spring.factories` 和 Boot 3/4 的 `AutoConfiguration.imports` 注册入口；这不等于已完成所有 Boot / JDK 组合的运行验证，业务项目仍需验证自己的依赖组合。

### 2. 引入所需模块

例如，只需要阿里云 OSS 时：

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-oss-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

接入其他能力时，将 `artifactId` 替换为上表对应模块，保持同一版本。需要全部 Starter 时使用 `lixin-common-capability-all-spring-boot-starter`；E10 始终单独引入。

### 3. 配置并注入

按下文复制所需能力的 YAML，并通过环境变量提供真实凭据。多个 YAML 片段合并到同一个 `application.yml` 时，共用一组 `lixin.capability` 根节点，不要重复定义同名键。

默认自动装配条件如下；各 `enabled` 默认均为 `false`：

| 配置开关 | 开启后提供的主要 Bean | 条件说明 |
| --- | --- | --- |
| `lixin.capability.wechat.miniapp.enabled` | `WechatMiniappClient`、`WxMaService` | 要求 app-id、secret；storage 仅支持 memory |
| `lixin.capability.wechat.subscribe.enabled` | `WechatSubscribeClient` | 还需要 `WxMaService`，通常同时启用 miniapp |
| `lixin.capability.wechat.pay.enabled` | `WechatPayClient`、`WechatPayNotifyClient` | 要求商户配置及 notify-url |
| `lixin.capability.oss.enabled` | `LixinOssClient` | 仅支持 aliyun，校验凭据与 Bucket 配置 |
| `lixin.capability.netease.im.enabled` | `NeteaseImAccountClient`、`NeteaseImCallbackVerifier` | 校验 app-key、app-secret、地址和超时 |
| `lixin.capability.weather.enabled` | `WeatherService`、高德 Provider、本地缓存 | 校验 Key、城市、地址、extensions 和超时 / 缓存设置 |
| `lixin.capability.wxpusher.enabled` | `WxPusherService` | 缺少 app-token 时，调用返回失败结果 |

未启用时，默认不注册对应能力 Bean。不要把 Service 内部的“关闭时返回失败结果”理解为关闭配置后仍能直接注入 Service。默认 Bean 使用 `@ConditionalOnMissingBean`，可按对应类型提供自定义实现；不需要在业务项目长期维护 `@Import` 桥接类。

下文 Java 示例的 import 放在业务类文件顶部，调用语句放在方法体内；Client / Service 由构造器注入。完整 DTO、其他方法和约束见各能力对应的 Skill。

## 微信

### 配置

配置前缀：`lixin.capability.wechat`。按需开启 miniapp、subscribe、pay；仅使用小程序时可删除 subscribe 和 pay 段。

```yaml
lixin:
  capability:
    wechat:
      miniapp:
        enabled: true
        app-id: ${WECHAT_MINIAPP_APP_ID}
        secret: ${WECHAT_MINIAPP_SECRET}
        storage:
          type: memory
          key-prefix: lixin:wechat:miniapp
      subscribe:
        enabled: true
        default-mini-program-state: formal
        default-lang: zh_CN
      pay:
        enabled: true
        app-id: ${WECHAT_PAY_APP_ID}
        mch-id: ${WECHAT_PAY_MCH_ID}
        private-key-path: ${WECHAT_PAY_PRIVATE_KEY_PATH}
        merchant-serial-number: ${WECHAT_PAY_MERCHANT_SERIAL_NUMBER}
        api-v3-key: ${WECHAT_PAY_API_V3_KEY}
        notify-url: https://example.com/pay/notify
        refund-notify-url: https://example.com/pay/refund/notify
```

回调 URL 替换为业务项目自己的地址；商户私钥路径必须在部署环境可读。小程序还可按需设置 `miniapp.token`、`miniapp.aes-key`，V1 的 storage 仅支持内存。

### 调用入口

| Client | 方法 |
| --- | --- |
| `WechatMiniappClient` | `code2Session`、`getPhoneNumber`、`getAccessToken`、`createWxaCodeUnlimit` |
| `WechatSubscribeClient` | `send` |
| `WechatPayClient` | `jsapiPrepay`、`refund` |
| `WechatPayNotifyClient` | `parsePaymentNotify`、`parseRefundNotify` |

小程序登录凭证示例，注入 `com.lixin.capability.wechat.miniapp.client.WechatMiniappClient`：

```java
import com.lixin.capability.wechat.miniapp.dto.Code2SessionRequest;
import com.lixin.capability.wechat.miniapp.dto.Code2SessionResponse;

Code2SessionRequest request = new Code2SessionRequest();
request.setCode(code); // 小程序端取得的临时 code
Code2SessionResponse response = wechatMiniappClient.code2Session(request);
```

`code2Session` 只交换微信会话信息，业务方自行完成登录和用户绑定。

小程序码的 `scene`、`page` 由业务方提供：scene 非空且不超过 32 字符；page 不以 `/` 开头，不含 query / fragment。`envVersion` 支持 release / trial / develop，默认 release；`checkPath` 默认 true，`width` 默认 430。响应提供 PNG 字节和 Base64，不生成邀请规则或扫码后的业务流程。

支付回调由业务方收集原始 Header 与 Body，构造 `WechatNotifyRequest` 后调用解析方法。验签 / 解密完成后，业务方仍须核对结构化字段、实现幂等及业务状态处理。

**范围限制：** 仅普通商户模式；不支持收付通、服务商模式、subMchId / spMchId / subAppId、商户进件、分账、转账到零钱，不处理订单、会员、钱包和交易流水。

完整配置、支付 / 退款 / 回调示例：[微信接入 Skill](skills/wechat-starter-usage-skill.md)。小程序码说明：[小程序码文档](docs/wechat-miniapp-code.md)。

## 阿里云 OSS

### 配置

配置前缀：`lixin.capability.oss`。启用时要求 provider、endpoint、bucket-name、access-key-id、access-key-secret；仅支持 `aliyun`。

```yaml
lixin:
  capability:
    oss:
      enabled: true
      provider: aliyun
      endpoint: https://oss-cn-hangzhou.aliyuncs.com
      bucket-name: example-bucket
      access-key-id: ${ALIYUN_OSS_ACCESS_KEY_ID}
      access-key-secret: ${ALIYUN_OSS_ACCESS_KEY_SECRET}
      default-expire-seconds: 3600
      object-key-prefix: dev/
```

将 endpoint 和 bucket-name 替换为实际值。`object-key-prefix` 用于 dev/、test/、prod/ 等环境前缀；业务方仍须传入 objectKey，并自行决定业务目录。

### 上传示例

注入 `com.lixin.capability.oss.client.LixinOssClient`：

```java
import com.lixin.capability.oss.dto.UploadBytesRequest;
import com.lixin.capability.oss.dto.UploadObjectResponse;

UploadBytesRequest request = new UploadBytesRequest();
request.setObjectKey(objectKey);
request.setBytes(bytes);
request.setContentType("image/png");
UploadObjectResponse response = lixinOssClient.uploadBytes(request);
```

另外支持 `uploadInputStream`、`deleteObject`、`generateUrl`。流上传要求正数 contentLength；`generateUrl` 生成阿里云签名 URL，未传有效期时使用 default-expire-seconds。

**范围限制：** 不支持 COS / MinIO / 七牛、多厂商 SPI、公开 URL 拼接、自动 objectKey、本地文件上传、图片处理、附件落库或业务关系绑定。

完整请求字段和示例：[OSS 接入 Skill](skills/oss-starter-usage-skill.md)。

## 网易云信 IM

### 配置

配置前缀：`lixin.capability.netease.im`。启用时要求 app-key、app-secret；base-url 非空，timeout-millis 必须大于 0。

```yaml
lixin:
  capability:
    netease:
      im:
        enabled: true
        app-key: ${NETEASE_IM_APP_KEY}
        app-secret: ${NETEASE_IM_APP_SECRET}
        timeout-millis: 10000
        base-url: https://api.yunxinapi.com/nimserver
```

### 创建账号示例

注入 `com.lixin.capability.netease.im.client.NeteaseImAccountClient`：

```java
import com.lixin.capability.netease.im.dto.CreateImAccountRequest;
import com.lixin.capability.netease.im.dto.CreateImAccountResponse;

CreateImAccountRequest request = new CreateImAccountRequest();
request.setAccountId(accountId);
CreateImAccountResponse response = accountClient.createAccount(request);
```

另外支持 `updateAccountProfile`、`refreshToken`。accountId 由业务方提供，扩展字段使用 extensionJson 字符串；Starter 只返回 Token，不负责保存。

回调注入 `com.lixin.capability.netease.im.callback.NeteaseImCallbackVerifier`，调用 `verify`。请求中的 bodyMd5 表达原始 Body 的 MD5；签名不匹配返回 `verified=false`，参数缺失仍抛异常。

**范围限制：** 不处理用户注册 / 登录、用户与 accid 绑定、会话、消息、已读未读、历史同步、事件分发、订单聊天关系；不对业务方暴露第三方 SDK DTO。

完整请求字段和回调示例：[网易云信接入 Skill](skills/netease-im-starter-usage-skill.md)。手工验收入口：[手工测试说明](docs/manual-test/netease-im-manual-test.md)。

## 高德天气

### 配置

配置前缀：`lixin.capability.weather`。仅支持 `provider: amap`、`extensions: base` 实况天气。

```yaml
lixin:
  capability:
    weather:
      enabled: true
      provider: amap
      amap:
        key: ${AMAP_WEATHER_KEY:}
        city-code: 330100
        extensions: base
        cache-minutes: 10
        timeout-millis: 5000
```

Key 使用高德 Web 服务 API Key，启用时不能为空。city-code 为城市 adcode，例如杭州 330100，可由 WeatherQuery.cityCode 覆盖。缓存按 provider + cityCode 保存在当前进程内，默认 10 分钟；cache-minutes 为 0 时不缓存，不能为负数。

### 查询示例

注入 `com.lixin.capability.weather.service.WeatherService`：

```java
import com.lixin.capability.weather.dto.WeatherQuery;
import com.lixin.capability.weather.dto.WeatherResult;

WeatherQuery query = new WeatherQuery();
query.setCityCode("330100");
WeatherResult result = weatherService.getCurrentWeather(query);
```

必须检查 `result.isSuccess()`；调用失败以 `success=false` 和 message 表达。结果统一提供城市、省份、天气、温度、湿度、风向、风力、报告时间和 provider，不暴露高德原始 JSON。启动配置错误与调用前参数错误仍可能抛异常，不能只用 try/catch 判断查询是否成功。

**范围限制：** 不支持自动定位、经纬度反查、多城市管理、未来 / 小时预报、多供应商复杂路由；不提供 MES 看板接口、前端集成或默认 Controller。

完整结果字段与错误约束：[天气接入 Skill](skills/weather-starter-usage-skill.md)。

## WxPusher

### 配置

配置前缀：`lixin.capability.wxpusher`。app-token 从后端配置读取，不写入源码或日志。

```yaml
lixin:
  capability:
    wxpusher:
      enabled: true
      app-token: ${WXPUSHER_APP_TOKEN:}
      base-url: https://wxpusher.zjiecode.com/api
      connect-timeout-ms: 3000
      read-timeout-ms: 5000
```

**当前实现限制：** 内部使用官方 SDK `com.smjcco.wxpusher:client-sdk:3.0.2`。base-url、connect-timeout-ms、read-timeout-ms 仅保留配置兼容性，SDK 模式下不生效，地址和超时由 SDK 内部固定。

### 发送示例

注入 `com.lixin.capability.wxpusher.service.WxPusherService`，业务模块不直接使用官方 SDK 类型：

```java
import com.lixin.capability.wxpusher.dto.WxPusherSendResult;

WxPusherSendResult result = wxPusherService.sendToUid(
        uid,
        "待办提醒",
        "你有一条新的待办，请及时处理。",
        1,
        "https://example.com/todo");
```

另外支持 `sendToUids` 和 `sendToTopic`。title 映射到标准 `/send/message` 接口的 summary；contentType 支持 1（文本）、2（HTML）、3（Markdown），未传默认 1。当前校验 content ≤ 40000、summary ≤ 100、url ≤ 1000、uids ≤ 2000、topicIds ≤ 5。

必须检查 `result.isSuccess()`。缺少 app-token、参数不合法、第三方失败等返回 `success=false`；直接持有的 Service 在关闭状态下也返回失败且不发送。结果包含 message、providerCode、providerMessage、messageContentId、sendRecordIds、rawResponse；官方 SDK 未暴露的新 ID 字段可能为空。

**范围限制：** 仅标准推送，不支持 SPT、UID 绑定、参数二维码、回调、发送状态查询、删除消息、付费授权查询、消息队列、重试中心或异步线程池。发送结果只作为通知结果，不能作为订单、待办、调拨等业务状态的依据。

完整方法签名和结果约束：[WxPusher 接入 Skill](skills/wxpusher-starter-usage-skill.md)。

## 鼎捷 E10

### 依赖与初始化

E10 Phase 1 是 Java 8 独立 JAR，无 Spring 自动装配和配置前缀，不包含在 all-starter 中：

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-digiwin-e10</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

调用方显式提供完整 endpoint、ERP 身份、serviceName 和 parameter。以下片段中的身份变量来自业务方已确认的配置，parameters 为按目标服务实际 schema 构造的 Object / Array JsonNode：

```java
import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10Host;
import com.lixin.capability.digiwin.e10.E10OapiClient;
import com.lixin.capability.digiwin.e10.E10Response;
import com.lixin.capability.digiwin.e10.E10Service;

E10Host host = new E10Host(ver, callerProduct, timezoneOffset, callerIp,
        callerId, language, erpAccount);
E10Service service = new E10Service(serviceProduct, serviceIdentifier, finalServiceId);

try (E10OapiClient client = E10OapiClient.builder()
        .endpoint(endpoint)
        .host(host)
        .service(service)
        .connectTimeoutMillis(3000)
        .connectionRequestTimeoutMillis(3000)
        .responseTimeoutMillis(10000)
        .requestTimeoutMillis(30000)
        .maxConnections(20)
        .maxResponseBytes(4 * 1024 * 1024)
        .build()) {
    E10Response response = client.execute(serviceName, parameters);
    JsonNode output = response.getParameter();
}
```

上例展示资源所有权；应用中通常按生命周期复用线程安全 Client，退出时 close。Builder 仅用于单线程初始化。所有身份字段显式提供，仅 host.id 允许显式空字符串；timezone 使用 +8、+7 等 UTC offset，service.id 原样发送，不自动追加后缀。

### 通用 execute 的协议与结果处理

- 固定 POST；自动包裹 `std_data.parameter`，execute 只接收内层参数。不接收顶层 null / 标量或已含 std_data 的对象，不改字段名、不补业务参数、不将 serviceName 拼入 URL。
- 构造 digi-* Header；用实际发送的 host JSON + service JSON 的 UTF-8 字节计算大写 MD5。非 ASCII Header 值使用 JSON Unicode 转义，timestamp 按 host.timezone 生成 17 位时间字符串。该摘要不宣传为安全签名。
- 默认连接池等待 / 建连 / 读取 / 整体网络时限分别为 3000 / 3000 / 10000 / 30000ms，最大连接数 20，响应上限 4MiB。
- 响应保留 execution、parameter、HTTP 状态和完整解码原文。分别读取 `getExecutionStatus()` 与 `getItemStatus()`；只有 HTTP 2xx + execution SUCCESS + 逐项 ALL_SUCCESS / NOT_APPLICABLE 才正常返回。部分成功、整体失败、畸形结果均明确抛异常，适用时从异常 `getResponse()` 读取结构化结果。
- `E10Exception` 按 Reason 分类：CONFIGURATION、INVALID_REQUEST、CLOSED、CONNECTION、TIMEOUT、HTTP_STATUS、JSON_PARSE、PROTOCOL、EXECUTION、RESULT_ERROR。已取得非 2xx 时以 HTTP_STATUS 为主，正文诊断失败保留在 cause。
- Outcome 为 NOT_SENT / UNKNOWN / RESPONSE_RECEIVED。**超时或断连可能已在 ERP 产生副作用，UNKNOWN 必须交业务方核对；收到响应也不等于业务已落库。** 默认禁用自动重试、重定向和自动认证，不获取 / 刷新 Token，不得盲目重放请求。
- rawResponse 仅为完整 UTF-8 解码原文；超限或编码无效时不提供原文，不用截断文本代替。原文、parameter、description、tokenId、cause 可能含敏感数据，不直接写日志或返回前端；不要启用 Apache wire/header 日志。

**范围限制：** Gateway只做catalog路由与已知字段映射；Java运行时不实现DCXML解析、MES Adapter、数据库、业务状态机、业务幂等或自动重试。

完整状态映射、legacy API 兼容性和诊断约束：[E10 接入 Skill](skills/digiwin-e10-client-usage-skill.md)。

### 协议定义来源与当前核对状态

接口定义以[IntegrationObjects资料入口](docs/contracts/digiwin-e10/README.md)中的原始ZIP/DCXML为主来源；CSV/JSON是摘要，真实响应补充运行时字段和类型表示。已导入18组/1022服务索引，OAPI_MO的11类请求、响应、Query、映射及实体定义已完整展开到独立JSON，可按类型/操作读取。

```bash
# 只读工单Create的请求/响应配置，不生成Java、不请求ERP。
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show exchange --operation Create
python3 scripts/import-e10-integration-objects.py --group OAPI_MO --check
```

库运行时不解析DCXML，离线脚本只整理资料。当前Java DTO尚未完成按包校正：已发现5个工单数量字段按单条样本收窄为整数，与包内Decimal不一致；部分MO服务使用复合业务键，不能推广单个DOC_NO。详见[压缩包审查](docs/reviews/digiwin-e10-integration-objects-review.md)。资料已可读取，不代表这些差异已修复。

### 按 OAPI 分组、服务类型、操作调用

Gateway保留catalog的三级结构：`OAPI_MO → OAPI_MO_MO / OAPI_MO_MO_RECEIPT → Query / Read / …`。代码按 `gateway/mo/`、`gateway/im/` 等包组织，分组入口持有服务类型Gateway；这些对象共享调用方的Client，不创建或关闭连接池。

```java
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10GatewayResponse;

// client为上文创建的共享Client；请求仅演示已知公共参数，不触发自动翻页。
OapiMoGateway moGateway = new OapiMoGateway(client);
E10QueryRequest request = new E10QueryRequest();
request.setPageSize(5);
request.setPageNo(1);
request.setIsGetSchema(false);
request.setIsGetCount(false);
request.setConditions(new com.fasterxml.jackson.databind.ObjectMapper().createArrayNode());
request.setOrders(new com.fasterxml.jackson.databind.ObjectMapper().createArrayNode());
E10GatewayResponse response = moGateway.mo().query(request);
if (response.isHttpSuccess()) {
    com.lixin.capability.digiwin.e10.response.E10BusinessResponse business = response.requireBusinessResponse();
    boolean businessSuccess = business.isSuccess();
    // 结合business.getExecutionStatus()/getItemStatus()处理成功、失败、部分成功或未知码。
    com.fasterxml.jackson.databind.JsonNode parameter = business.getParameter();
} else {
    com.lixin.capability.digiwin.e10.E10Exception diagnostic = response.getFailure().get();
    // 已知HTTP失败；按diagnostic的Reason/Outcome处理，不能进入业务层或盲目重试。
}
// 入库单查询入口：moGateway.moReceipt().query(request)
// 工单读取入口：moGateway.mo().read(keysRequest)，keysRequest为E10DataKeysRequest。
```

- 全部18个OAPI分组、211个服务类型、1022个操作已提供入口；OAPI_MO优先验证，共11个服务类型、68个操作。服务类型不平铺到分组根类。
- 操作名按catalog转小写首字母：`Query → query`、`DisConfirm → disConfirm`；`Void`因Java关键字改为`voidOperation`。原始服务名和操作名保持不变，见函数注释及`@E10OapiOperation`。
- `request.E10BaseRequest`收录公共参数。`E10QueryRequest`用于Query；`E10DataKeysRequest`增加`dataKeys`用于键值操作；`E10DataRequest`增加`datas`用于数据操作。具体方法签名决定请求形状。
- Java使用驼峰及显式`@JsonProperty`：`pageSize → page_size`、`dataKeys → data_keys`、`queryProjectId → queryProjectID`、`dataExchangeProjectId → dataExchangeProjectID`。Base中不适用于当前操作的非空字段会在发送前抛`INVALID_REQUEST / NOT_SENT`。
- 不自动填写catalog默认值或推定业务必填。Java null省略字段，JsonNode的NullNode显式发送null；未知的conditions/orders/datas/data_keys内部结构由调用方按证据提供。JsonNode传入/读出时防御性复制；Request可变，调用取快照时不得并发修改。
- 未取得响应schema的操作返回外层`response.E10GatewayResponse`：`getHttpStatus()/isHttpSuccess()`只判断HTTP，`getBusinessResponse()`返回Optional业务层，HTTP成功后可用`requireBusinessResponse()`读取`E10BusinessResponse`。内层保留execution、完整parameter及两维状态，由调用方检查`isSuccess()`；业务失败与部分成功正常返回。**这些入口不代表已完成嵌套业务字段建模或真实ERP验收。**
- 仅已取得成功样例的`OapiImGateway.item().query(request)`返回`E10ItemQueryResponse`，其内层`E10ItemBusinessResponse`在业务成功时包含只读`List<E10Item>`，使用`response.requireBusinessResponse().getRows()`。已见52个行字段按别名映射，日期/枚举保留字符串、整数使用BigInteger；保留`proudct_life_cycle_name`和`sys_MainId`原别名。完整未知行字段由`getSource()`保留，完整parameter仍可读。业务失败不要求成功rows，读取rows明确抛IllegalStateException，不能伪造空列表；成功响应中已知字段类型或rows结构错误抛`PROTOCOL / RESPONSE_RECEIVED`并保留原响应，不返回空成功列表。
- Gateway收到HTTP非2xx时正常返回外层失败，`getBusinessResponse()`为空，不解析/伪造业务结果；`getFailure()`保留原HTTP_STATUS异常及HTTP、Outcome、cause，非法UTF-8/超限诊断不覆盖主要分类。`getRawResponse()`只保留完整解码原文。
- 配置/请求/关闭、网络/超时、2xx JSON或协议畸形仍抛原E10Exception；没有HTTP响应时不伪造HTTP码。即使已知HTTP码，读取超时仍可能UNKNOWN；HTTP失败的诊断未读全时Outcome也可能UNKNOWN。禁止对失败或未知的写入自动重试。
- **兼容性变化：** Gateway方法签名与旧平铺getter保留，`isSuccess()`仍表示HTTP与业务均成功，不能当HTTP成功使用。HTTP_STATUS/EXECUTION/RESULT_ERROR在Gateway改为正常响应中的`getFailure()`，旧的仅catch处理不再足够，必须逐层检查；需要旧抛错策略可显式抛`response.getFailure().get()`。HTTP失败调用旧业务getter或requireBusinessResponse仍抛原HTTP_STATUS，不能返回假空值。
- 通用`E10OapiClient.execute`不改变：这些失败仍按原语义抛异常。Gateway只适配结果，不改变超时、超限abort、连接池、状态分类或无重试策略。分组名不充当service.id或service.ip；两者仍由调用方显式配置。

源码由根目录CSV/JSON离线映射，工具要求Python 3.9+。两个catalog必须完全一致才生成；可重复性检查不写文件、不发送HTTP：

```bash
python3 scripts/generate-e10-gateways.py --check
# 只检查MO及公共模型：
python3 scripts/generate-e10-gateways.py --group OAPI_MO --check
```

覆盖与证据边界见[Gateway实现报告](docs/reviews/digiwin-e10-oapi-gateway-implementation.md)。

### 公共 Query / Operation 契约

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
- OperationResult沿用原ExecutionStatus/ItemStatus，只有整体SUCCESS且逐项ALL_SUCCESS时isSuccess为true；execution=0且error非空仍失败。通用Client抛错时，可对`exception.getResponse()`调用同一解析器；Gateway的业务失败正常返回时，对`response.getTransportResponse()`解析。两种路径均保留全部批量成功/失败项，不要求docNo，不覆盖原执行码。
- `E10ItemError`保留完整错误及未知字段。message/stack按已见字符串结构解析，可缺失/null；其他类型明确报错，完整原文仍在原响应中，不强制转换或只保留第一条错误。data保留任意JSON及其字符串数字/布尔字符串/嵌套结构，不把工单明细写进公共类。
- stack/data/远端message可能敏感，只允许显式读取；默认toString不包含这些值，不把.NET堆栈转成Java异常。公共提取失败抛PROTOCOL并保留原始E10Response；原始调用能力、错误码及HTTP资源行为不变。

真实响应衍生Fixture只用于离线验证，凭据、业务值及完整服务端堆栈已脱敏。范围与验收见[公共契约实现报告](docs/reviews/digiwin-e10-oapi-common-contract-implementation.md)。

### 联调证据与真实测试入口

已有报告记录了一次指定身份下的品号只读查询成功（HTTP 200、execution.code=0、5 条 rows）。这只证明当次查询，不证明其他接口、账套、写入或所有字段类型已通过验收；授权、失败历史、参数和验证边界见[只读联调报告](docs/reviews/digiwin-e10-oapi-live-read-verification.md)。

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

## 错误处理与原始响应

不同能力的失败契约不同，调用方必须同时考虑异常和结果字段：

| 能力 | 失败处理 |
| --- | --- |
| 微信 | `WechatCapabilityConfigException` / `InvalidRequestException` / `ApiException` / `NotifyVerifyException` / `NotifyDecryptException` / `ParseException`（后五者均带 WechatCapability 前缀） |
| OSS | `OssCapabilityConfigException` / `InvalidRequestException` / `ApiException` / `ParseException`（后三者均带 OssCapability 前缀） |
| 网易云信 IM | `NeteaseImConfigException` / `InvalidRequestException` / `ApiException` / `ParseException` / `CallbackVerifyException`（后四者均带 NeteaseIm 前缀）；签名不匹配返回 verified=false |
| 天气 | 启动校验抛 `WeatherConfigException`，参数错误可能抛 `WeatherInvalidRequestException`；Service 将 Provider 调用失败表达为 success=false |
| WxPusher | Service 将校验 / 发送失败表达为 success=false，不以“没有抛异常”判断发送成功 |
| E10 | `E10Exception`，结合 Reason、Outcome、execution 与逐项状态处理 |

禁止吞异常、返回假成功或伪造原始报文。SDK 返回 null、缺少关键字段时不能包装为成功 DTO。

原始响应字段遵守以下语义：

- 微信订阅消息成功时 SDK 不暴露响应体，rawResponse 为 null；退款 SDK 未提供原文时也为 null。回调 rawPlaintext 来自验签解密后的明文或其序列化表示，业务判断使用 outTradeNo、tradeState、outRefundNo、refundStatus 等结构化字段。
- OSS rawResponse 仅来自 SDK 实际提供的信息；网易云信 rawResponse 为真实 HTTP 响应体，不伪造回调原文。
- 天气统一结果不暴露高德原始 JSON。
- WxPusher 原始响应受官方 SDK 暴露信息限制；E10 只保留完整解码原文。

原始响应和解密明文用于受控诊断 / 审计，可能包含敏感信息，不能直接当作业务接口返回或无差别记录日志。

## 开发与验证

在仓库根目录执行：

```bash
# 全量测试
mvn -q test

# 单模块及其依赖测试（替换为需要验证的模块）
mvn -q -pl lixin-common-capability-oss-spring-boot-starter -am test

# E10 默认离线测试：仅回环 Mock HTTP Server
mvn -q -pl lixin-common-capability-digiwin-e10 -am test
```

单元测试 / Mock 通过只证明对应测试范围，不代表第三方真实环境或生产验收通过。真实测试必须遵守各入口的授权和凭据约束。

影响公共 API、DTO、配置、异常语义、支持范围或使用示例时，必须同步 README 与对应 `skills/*.md`。业务状态始终留在业务项目，未实现能力必须明确失败，不加入静默兜底。

发布前按 [AGENTS.md](AGENTS.md) 完成源码 / README / Skill 一致性检查、单模块与全量测试，确认工作区干净、tag 指向包含发布内容的 commit 后，才可打 tag 或发布。

## 其他文档

| 文档 | 用途 |
| --- | --- |
| [skills/](skills/) | 外部 AI / Codex 接入契约，包含完整方法、DTO、示例和禁止事项 |
| [E10 实现报告](docs/reviews/digiwin-e10-oapi-foundation-implementation.md) | 底座实现与离线验证边界 |
| [E10 协议审查](docs/reviews/digiwin-e10-oapi-protocol-audit.md) | 历史协议证据与假设 |
| [大屏自动滚动](docs/big-screen-auto-scroll.md) | rAF、循环位移、固定高度虚拟列表规则 |
| [大屏运行时 Skill](skills/big-screen-runtime-usage-skill.md) | `runtime/big-screen-runtime.mjs` 无界面辅助函数的使用约束 |
| [工业产品扩图](docs/industrial-product-outpainting.md) | 产品主体锁定、展厅宽屏素材生产规则 |

大屏运行时与素材文档属于独立的孵化内容，不是 Spring Boot Starter、Vue 组件包或业务看板实现。
