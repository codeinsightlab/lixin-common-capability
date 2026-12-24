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

先查 [E10 接入 Skill 和仓储示例](skills/digiwin-e10-client-usage-skill.md)。在仓库根目录执行 `python3 scripts/find-e10.py PURCHASE_ARRIVAL -o Confirm --fields` 可定位服务、Gateway、交换项目与字段。支持中文、对象名和服务别名。运行数据见[第二轮响应与内存审查](docs/reviews/e10-response-memory.md)。

**下列未确认交换契约仍暂停研究。** 8个操作标记为`DEFERRED / CONTRACT_UNVERIFIED`，涉及10个外部JSON绑定未确认的属性，类型化请求不完整；该标记不新增异常、编译限制或运行时拦截。完整清单、Known Limitations及恢复条件见[阶段性收尾报告](docs/reviews/digiwin-e10-stage-closeout.md)。离线合同验证不等于真实ERP验收，不自动启动下一阶段。

### 依赖与初始化

E10 Phase 1 是 Java 8 独立 JAR，无 Spring 自动装配和配置前缀，不包含在 all-starter 中：

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-digiwin-e10</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

### 一套应用创建一个 Registry

在启动时提供完整 endpoint、E10Host 和 E10Service。调用 `buildRegistry()` 立即校验配置并初始化本地 Client 和连接池，不访问 ERP。纯 Java 示例中的 try 块代表应用工作期，不要每笔业务都执行初始化。

```java
import com.lixin.capability.digiwin.e10.E10GatewayRegistry;
import com.lixin.capability.digiwin.e10.E10Host;
import com.lixin.capability.digiwin.e10.E10OapiClient;
import com.lixin.capability.digiwin.e10.E10Service;
import com.lixin.capability.digiwin.e10.gateway.mo.MoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.mo.MoQueryRow;
import java.util.List;

public final class E10JavaApplication {
    public static List<MoQueryRow> run(String endpoint, E10Host host, E10Service service) {
        try (E10GatewayRegistry registry = E10OapiClient.builder()
                .endpoint(endpoint).host(host).service(service).buildRegistry()) {
            return registry.get(MoGateway.class).query(E10QueryRequest.builder().build()).getRows();
        }
    }
}
```

- `get(Class<T>)` 仅接受已生成的 18 个分组类和 211 个业务类。第一次访问才构造，按 Class 强引用缓存，最多 229 个。空值或不支持的类型抛 INVALID_REQUEST / NOT_SENT。分组链 `registry.get(OapiMoGateway.class).mo()` 与 `registry.get(MoGateway.class)` 取得同一实例。缓存不存业务请求或响应。
- `registry.execute(serviceName, parameter)` 复用同一 Client。需要完整原文的场景使用它。单独使用旧 `builder.build()` 时由调用方关闭 Client。不要同时 build 和 buildRegistry，也不要再为同一配置创建其他 Client。Registry 不接管外部 Client。
- `close()` 幂等，禁止后续获取与发送，清空缓存并中止在途 POST，释放调度器、连接池和清理线程。旧 Gateway 的新请求同样抛 CLOSED / NOT_SENT。已收到完整响应可正常完成处理。已发送但被中断的写请求按 UNKNOWN 回读核实，禁止自动重放。默认总连接与单路由上限均为 20，按服务端 Keep-Alive 复用连接，Apache 每 30 秒清理过期及空闲超过 30 秒的连接。
- Spring Boot 2.x 使用 [E10Configuration](lixin-common-capability-digiwin-e10/src/test/java/com/lixin/capability/digiwin/e10/example/E10Configuration.java) 和 [WarehouseService](lixin-common-capability-digiwin-e10/src/test/java/com/lixin/capability/digiwin/e10/example/WarehouseService.java) 示例。将两类放在应用扫描范围，单例 Bean 使用 `@Bean(destroyMethod = "close")`，业务 Service 构造器注入 Registry。示例类只在测试目录，不进入 JAR。SDK 不读取 Spring 配置。下方前缀仅供示例 Configuration 使用。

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

[生命周期验收、KTG-MES 映射与下一轮测试清单](docs/reviews/e10-lifecycle.md)

### 通用协议调用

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

Builder 仅用于单线程初始化。所有身份字段显式提供，仅 host.id 允许显式空字符串；timezone 使用 +8、+7 等 UTC offset，service.id 原样发送，不自动追加后缀。

### 通用 execute 的协议与结果处理

- 固定 POST；自动包裹 `std_data.parameter`，execute 只接收内层参数。不接收顶层 null / 标量或已含 std_data 的对象，不改字段名、不补业务参数、不将 serviceName 拼入 URL。
- 构造 digi-* Header；用实际发送的 host JSON + service JSON 的 UTF-8 字节计算大写 MD5。非 ASCII Header 值使用 JSON Unicode 转义，timestamp 按 host.timezone 生成 17 位时间字符串。该摘要不宣传为安全签名。
- 默认连接池等待 / 建连 / 读取 / 整体网络时限分别为 3000 / 3000 / 10000 / 30000ms，最大连接数 20，响应上限 4MiB。
- 通用 `execute` 响应保留 execution、parameter、HTTP 状态和完整解码原文。分别读取 `getExecutionStatus()` 与 `getItemStatus()`；只有 HTTP 2xx + execution SUCCESS + 逐项 ALL_SUCCESS / NOT_APPLICABLE 才正常返回。部分成功、整体失败、畸形结果均明确抛异常，适用时从异常 `getResponse()` 读取结构化结果。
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

库运行时不解析DCXML。已推广到全部18组/1022个操作：208个有独立定义的类型生成207个Query行DTO及803个交换操作契约；另3类型/12操作仅保留JsonNode业务数据。MO五个数量字段和品号三个天数字段按Decimal修正为BigDecimal。生成覆盖不等于真实ERP验收，缺定义、缺Alias及wire/版本边界见下方约束。

### 按 OAPI 分组、服务类型、操作调用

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
        // 不需要isHttpSuccess()/requireBusinessResponse()/isSuccess()分支。
        // 不自动翻页；Registry在应用结束时close。
        return rows;
    }
}
```

- 全部18个OAPI分组、211个服务类型、1022个操作均有入口；210个Query直接getRows，812个非Query直接getRecords。类型不平铺到分组根类，208类型有字段定义，3类型/12操作是明确标记的通用JSON边界。
- 操作名按catalog转小写首字母：`Query → query`、`DisConfirm → disConfirm`；`Void`因Java关键字改为`voidOperation`。原始服务名和操作名保持不变，见函数注释及`@E10OapiOperation`。
- 803 个已建模交换操作直接接收 `request.<分组>.<业务对象><操作>Request` 或其 List，返回 `E10OperationBusinessResponse<业务对象操作ResponseData>`。单项与批量均发送一次。Gateway 自动写入 DCXML 默认项目编号、datas 或 data_keys，空列表按 [] 发送，null 请求或 null 元素在发送前拒绝。批量部分成功抛 E10Exception，必须逐项核对。
- 只有缺少独立模型的交换操作仍用 E10DataKeysRequest 或 E10DataRequest 显式提供已核实的协议参数。非默认项目用 registry.execute。交换字段 Java null 省略。仅 JsonNode 属性可直接传 NullNode，其他属性需要显式 JSON null 时用 registry.execute。调用期间不要并发修改输入及明细。参见[仓储、批量及复合键示例](skills/digiwin-e10-client-usage-skill.md)。
- Query 统一使用 `E10QueryRequest.builder()`，已移除旧的可变 Query 请求构造方式和独立的 `E10QueryParameter`。默认发送第 1 页、每页 20 条、两个 false 和空条件、空排序数组。这是 SDK 本地策略。仅显式设置 `queryProjectId(...)` 时发送方案编号。
- `conditions(JsonNode)` 和 `orders(JsonNode)` 接受调用方已核对的原始结构，设置时复制。显式 JSON null 使用 NullNode。传入 Java null 或非正分页值时，`build()` 抛 `INVALID_REQUEST / NOT_SENT`。查询请求构建后可复用。需要省略这六个字段中的某项时，用通用 `execute` 传入已核实的原始 JSON。
- 原始查询结果可用 `E10QueryResult.mapRows(mapper)` 逐行映射为只读列表。每次传入单行副本，返回 null 或抛 IllegalArgumentException 时按 PROTOCOL 报错，保留响应和从 0 开始的行索引。该方法不发起 HTTP，也不改变执行状态。
- 默认 Query 行模型只排除 DCXML 明确标记 `Visible=False` 的列。省略 Visible 的列仍生成属性。此规则不影响 Read、Create 等交换模型，也不改变请求或服务器返回的列。
- **迁移** 旧隐藏列 getter 已移除，调用方需重新编译。以工单为例，`MoQueryRow` 现有 70 个属性。若需要检查隐藏列，先取一次 `JsonNode source = row.getSource();`，再用 `source.get("warehouse_no")` 等原始 Alias 读取。缺失时返回 Java null，显式 null 返回 NullNode。原始行及 JSON 回写保留实际返回的隐藏字段。
- 工单 QPD_001 在本次 dev 样本里仅首页有 `cnt`。翻页前保存有效总数，后续 `getCnt().isMissingNode()` 不表示零。标量 getter 对缺失和显式 null 均返回 Java null。原始行 `getSource().get(alias)` 对缺失返回 Java null。见[真实只读结果和字段表](docs/reviews/e10-api-round4.md)。
- 按页处理并释放对整页结果的引用。Gateway 成功结果保留业务行和额外字段，`getCnt()` 只复制总数节点。按服务响应大小限制页长和并发，响应字节上限不能直接作为堆内存上限。
- 全部Query返回`E10QueryBusinessResponse<T>`，非Query返回`E10OperationBusinessResponse<T>`；缺少独立定义时T为JsonNode，参数继续使用E10QueryRequest/E10DataKeysRequest/E10DataRequest，不生成猜测的业务字段。入口与定义覆盖不代表全部真实ERP接口已验收。
- 品号`OapiImGateway.item().query(request)`统一返回`E10QueryBusinessResponse<E10Item>`，直接getRows/getCnt。E10Item 含 51 个非隐藏定义列和观察补充的 sys_MainId；proudct_life_cycle_name等原别名保留。lotWaitDays/lotReinspectionDays/lotEffectiveDays按Decimal改为BigDecimal，调用方需适配；已删除旧E10ItemBusinessResponse特殊包装。
- HTTP非2xx直接抛`HTTP_STATUS`，不解析/伪造业务结果；非法UTF-8或超限的诊断读取不覆盖主要分类。HTTP 2xx下的execution非成功、逐项错误或部分成功抛原`EXECUTION/RESULT_ERROR`；完整成功/失败项保留在异常`getResponse()`。
- 配置/请求/关闭、网络/超时、2xx JSON或协议畸形仍抛原E10Exception；没有HTTP响应时不伪造HTTP码。即使已知HTTP码，读取超时仍可能UNKNOWN；HTTP失败的诊断未读全时Outcome也可能UNKNOWN。禁止对失败或未知的写入自动重试。
- **兼容性变化：** 所有1022个Gateway操作现在直接返回业务DTO，并统一采用严格抛错策略。原`E10GatewayResponse`赋值及requireBusinessResponse调用需要迁移，旧源码/二进制都需重新编译。四种旧外层Response包装类型已删除，不保留过时分层调用通道。
- 通用`E10OapiClient.execute`的严格抛错策略不变。Gateway不再捕获业务/HTTP失败并转成正常返回；超时、大小上限abort、连接池、状态分类、无重试策略继续复用底座。分组名不充当service.id/ip。

所有服务与DTO以IntegrationObjects DCXML的分组索引、默认项目定义为依据，并校验源包SHA-256及CSV/JSON摘要；Java生成直接读取ZIP，其余类型的规范化JSON仍可按需展开。工具要求Python 3.9+，可重复性检查不写文件、不发送HTTP：

```bash
python3 scripts/generate-e10-gateways.py --check
# 只检查MO及公共模型：
python3 scripts/generate-e10-gateways.py --group OAPI_MO --check
```

覆盖与证据边界见[Gateway实现报告](docs/reviews/digiwin-e10-oapi-gateway-implementation.md)。

字段及getter/setter注释同步显示已有中文含义与外部Alias。交换映射Description缺失时，仅复用同一类型、相同完整内部属性Path且含义唯一的Query列DisplayName；不按英文Alias猜翻译，不跨类型套用。此关联只补说明，不改变请求/响应字段、JSON类型、必填性或协议绑定。


### 全分组推广范围与缺口

- 分组与包：gateway/{am,ap,ar,bm,bpm,cms,cnnm,cp,cst,ep,eqt,gl,im,mo,po,qm,sd,sf}。有业务定义的请求/响应分别位于contract/{分组}、response/{分组}；品号沿用response.E10Item。
- 208类型按已导出服务的默认项目生成字段、嵌套集合与显式Alias；207 个 Query DTO 共 6908 个属性，包含 6901 个非隐藏列和 7 个观察补充字段。完整索引保留 15835 个官方定义列，其中 8934 个为隐藏列。Query 优先使用明确的 DataType 和已有样本，未确定类型的标量默认使用 String；交换字段按对象、项目、方向和明细路径单独解析。
- 交换输入共 925 个模型，含 803 个请求和 122 个明细。响应共 1127 个交换模型，含 803 个根记录和 324 个明细。字段清单不代表必填规则。
- OAPI_AP_EXP_PAYABLE_DOC、OAPI_BPM_GP_SIGN_INFO、OAPI_CP_MDS缺少独立定义，共3个Query/9个非Query仍完整执行公共HTTP/业务检查，但结果为List<JsonNode>，未知参数使用通用datas/data_keys。不得称这12操作已具有完整业务DTO。
- 另有8个键值操作、10个Request.Properties属性的外部绑定未闭合（AP员工报销/借款ReqConfirm、PO/SD供应商/客户相关ReqConfirm或ReqApproval）。ZIP证明项目声明和交换Alias，但只提供data_keys服务参数及.NET处理器类型引用，不能确认这些属性是否由客户端传入、内部键名或Alias及其逐项JSON路径；不擅自合并到Key DTO，不宣称这8项契约完整。生成清单以lifecycleStatus=DEFERRED、contractStatus=CONTRACT_UNVERIFIED、unresolvedRequestProperties、jsonPath=null和REQUEST_PROPERTY_WIRE_BINDING_UNRESOLVED记录，详见[修复报告](docs/reviews/digiwin-e10-gateway-contract-p2-fixes.md)。
- 13条明细路径缺少外部集合Alias，清单以unbound=true与COLLECTION_ALIAS_MISSING标记，不补猜父级字段。可从所在行的 getSource() 读取实际返回字段。复合定位键、尾随空格Alias、业务必填、目标版本及真实操作仍需联调。
- 类型化视图对应服务声明的默认项目，其他自定义项目的字段/类型不保证相同；需要非默认项目时先核对定义，未建模结果可用通用execute保留原始parameter。库不擅定所有部署的默认值与可用项目。
- 所有结果列表只读；JsonNode型结果每次读取深拷贝，调用方修改节点不污染后续读取或并发共享。强DTO记录保留未知字段且getSource防御性复制。
- 原e10_mo_contracts.py和品号特殊执行路径已删除；所有分组统一使用e10_contracts.py与三种类型化执行入口，不保留旧的通用分层返回入口。HTTP协议、依赖和无重试/UNKNOWN规则不变。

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

全部生成或核对使用`python3 scripts/generate-e10-gateways.py` / `--check`；`--group OAPI_PO`可只处理指定分组，保留其他分组。生成器只清理其管理的选中分组目录中、带生成标记的过时文件，不删除手工源码。它不请求ERP，也不编排任何业务流程。

### OAPI_MO 生成契约与使用约束

- 11类Query统一直接返回`E10QueryBusinessResponse<XxxQueryRow>`；外部直接`getRows()`及`getCnt()`。MO 分组 1040 个定义列中有 634 个隐藏列。11 个行模型共生成 406 个非隐藏列和 6 个已观察的 sys_MainId 属性。
- 57个非Query操作按操作返回对应记录，例如 Read 返回`E10OperationBusinessResponse<MoReadResponseData>`，外部直接`getRecords()`。网关返回前完成已知项目result与成功项/明细结构校验，缺失或畸形数据抛PROTOCOL；不把未知结果或部分成功当作正常成功数据。
- 成功记录按实际result.success单项对象映射，不猜success[].data包装。操作DTO直接提供getRecords，已移除旧的getSuccessRecords/getOperationResult/getErrors分层提取接口。失败/部分成功从E10Exception.getResponse读取，再由独立E10OperationResult解析原success/error；缺失/null/空数组不混淆，不伪造空成功。
- 工单创建用 `request.mo.MoCreateRequest`，明细用 `MoCreateDetail`。读取用 `MoReadRequest`。响应记录位于 `response.mo`。
- 数据请求的标量使用交换Alias；Update额外收录其定位器声明的定位字段（如datas[].doc_no/明细seq），data_keys 也使用交换 Alias，实际部署绑定仍待确认。
- **字段类型迁移** 已确认单据号使用 String，数量用 BigDecimal，整型用 BigInteger。日期与时间按字符串传递，不补时区。工单 Create 的 stock_in_application 传字符串，Read 的对应属性读为 Boolean。旧版 TextNode/DecimalNode 调用需改用相应的 Java 值，重新编译。不要对已返回 String 的 getDocNo() 调用 textValue()。
- 生成器离线运行。Query、Request、Response 中类型未确定的普通标量默认使用 String，清单标记为 `default.String`。仅确认逻辑布尔类型、尚未核实写入格式的请求字段也按字符串发送，标记含 `unconfirmed-wire`。这是 SDK 本地约定，不能据此推断 ERP 默认类型或布尔值拼写。明确冲突及未建模的动态结构保留 JsonNode。
- 迁移时将原 JsonNode 标量参数改为 String 并重新编译。保留空串和前导零，Java null 省略。显式 JSON null 请用 registry.execute。String 响应字段收到数字、布尔或复杂对象会触发 PROTOCOL，排查时按操作、路径和 Alias 修正生成规则。
- Query 按声明和样本严格映射。交换响应的数值、布尔 getter 还接受可解析的数字字符串与大小写不同的 true/false。缺失或显式 null 对 Java 标量均返回 null，原始区别及字符串表示由 getSource()/toJson() 保留。无法解析的类型触发 PROTOCOL。业务错误项仍按原始 JSON 保留。
- 用 `python3 scripts/find-e10.py MO -o Create --fields` 查看 kind 和 typeSource。生成规则在 [e10_field_types.py](scripts/e10_field_types.py)。类型来源包含同对象属性路径、实体及临时表定义、单据键和已核对的调用方源码。关联定义给出本地类型选择，目标环境是否接受该 JSON 表示仍需按操作核验。
- Gateway 成功时直接读取 `getRows()` 或 `getRecords()`，单行用 `getSource()` 读取未知字段，未建模记录直接为 JsonNode。`getMetadata()` 返回 parameter 中除查询 rows 或交换 result.success 外的字段副本，保留 cnt、schema、其他扩展及 result.error 原始结构。公共提取器 E10QueryResult / E10OperationResult 也支持 getMetadata()。
- 成功 DTO 新增 `getHttpStatus()`，保留 `getCorrelationId()`、`getExecution()` 和 `getItemStatus()`。移除成功 DTO 的 getRawResponse、getTransportResponse、getParameter、getStatus、getExecutionStatus 和 isSuccess。需要完整原文时在发请求前选择通用 execute，禁止为补原文重复调用。不要把 SDK 对象直接作为业务接口或日志输出。
- `E10Exception.getServiceName()` 返回调用边界已知的服务别名，构造请求前或名称非法时可能为空。结合 getCorrelationId、getReason、getOutcome 定位故障。只有完整、未超限且 UTF-8 解码成功的响应才有原文。
- 响应DTO不可变，getSource/toJson保留完整原始对象，含未知字段和缺失/null区别；集合只读，JsonNode读出复制。`error.data`保留原始任意JSON，不强制套用成功响应DTO；成功与错误数据未证明具有同一字段集。
- `data_keys` 用定位器的 Property 选字段，按对应对象和路径的 DCXML Alias 原样发送。工单 Read 继续调用 `setDocNo`，JSON 键由 `DOC_NO` 改为 `doc_no`。复合键也按 Alias 命名，工单变更用 `setDocNo`、`setChangeVersion`，工单拆分用 `setWoNo`、`setSplitSeq`。调用方需重新编译，手写参数须核对 Alias。工单 Read 的验证结论不能推广到复合键和写入操作。
- SF_DATA_COLLECT Read的两个明细路径没有外部Alias，不生成猜测的父集合字段；原始对象保留，见生成清单的`unbound=true`。MO_RECEIPT Read原定义Alias `is_generate_org_ledger_entry `末尾有空格，JsonProperty原样保留，不自动trim，真实部署拼写待确认。
- **兼容性：** MO与其他分组均改为直接返回业务结果，需更新调用方返回类型并移除外层判断；失败统一catch E10Exception。五个数量getter由BigInteger改BigDecimal需适配；HTTP协议、身份配置和通用execute保持不变。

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

全部分组的字段/项目/未绑定路径清单见`scripts/e10-generated-contracts.json`；MO专项仍使用`scripts/e10-mo-generated-contracts.json`；生成工具为`generate-e10-gateways.py`与`e10_contracts.py`。只生成MO：

```bash
python3 scripts/import-e10-integration-objects.py --group OAPI_MO --check
python3 scripts/generate-e10-gateways.py --group OAPI_MO
python3 scripts/generate-e10-gateways.py --group OAPI_MO --check
```

### 公共 Query / Operation 契约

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

文档中的全部 E10 Java 示例均为完整类；使用当前模块 JAR 与运行时依赖独立编译，仅编译、不执行示例。Java8 下在仓库根目录运行（先完成模块 package）：

```bash
mvn -o -q -pl lixin-common-capability-digiwin-e10 dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=/private/tmp/e10-runtime-classpath.txt
python3 scripts/check-e10-doc-examples.py --classpath-file /private/tmp/e10-runtime-classpath.txt --self-test
```

检查覆盖 README 的 E10 章节及 E10 Skill 的全部 Java 代码块，不使用 target/classes 或测试依赖；负向检查要求已删除的 isHttpSuccess 示例编译失败。JAVA_HOME 必须指向 Java8。本地包、依赖清单和源码契约检查不代表真实 ERP 验收。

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
