# Spring Boot Starter 接入指南

先按[首页安装说明](../README.md#安装)添加所需依赖。按能力跳转到[微信](#微信)、[阿里云 OSS](#阿里云-oss)、[网易云信 IM](#网易云信-im)、[高德天气](#高德天气)或 [WxPusher](#wxpusher)。每节末尾的 Skill 列出完整 DTO 和接口约束。

## 启用与注入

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

完整配置、支付 / 退款 / 回调示例：[微信接入 Skill](../skills/wechat-starter-usage-skill.md)。小程序码说明：[小程序码文档](wechat-miniapp-code.md)。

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

完整请求字段和示例：[OSS 接入 Skill](../skills/oss-starter-usage-skill.md)。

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

完整请求字段和回调示例：[网易云信接入 Skill](../skills/netease-im-starter-usage-skill.md)。手工验收入口：[手工测试说明](manual-test/netease-im-manual-test.md)。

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

完整结果字段与错误约束：[天气接入 Skill](../skills/weather-starter-usage-skill.md)。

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

完整方法签名和结果约束：[WxPusher 接入 Skill](../skills/wxpusher-starter-usage-skill.md)。

## 错误处理与原始响应

不同能力的失败契约不同，调用方必须同时考虑异常和结果字段：

| 能力 | 失败处理 |
| --- | --- |
| 微信 | `WechatCapabilityConfigException` / `InvalidRequestException` / `ApiException` / `NotifyVerifyException` / `NotifyDecryptException` / `ParseException`（后五者均带 WechatCapability 前缀） |
| OSS | `OssCapabilityConfigException` / `InvalidRequestException` / `ApiException` / `ParseException`（后三者均带 OssCapability 前缀） |
| 网易云信 IM | `NeteaseImConfigException` / `InvalidRequestException` / `ApiException` / `ParseException` / `CallbackVerifyException`（后四者均带 NeteaseIm 前缀）；签名不匹配返回 verified=false |
| 天气 | 启动校验抛 `WeatherConfigException`，参数错误可能抛 `WeatherInvalidRequestException`；Service 将 Provider 调用失败表达为 success=false |
| WxPusher | Service 将校验 / 发送失败表达为 success=false，不以“没有抛异常”判断发送成功 |

禁止吞异常、返回假成功或伪造原始报文。SDK 返回 null、缺少关键字段时不能包装为成功 DTO。

原始响应字段遵守以下语义：

- 微信订阅消息成功时 SDK 不暴露响应体，rawResponse 为 null；退款 SDK 未提供原文时也为 null。回调 rawPlaintext 来自验签解密后的明文或其序列化表示，业务判断使用 outTradeNo、tradeState、outRefundNo、refundStatus 等结构化字段。
- OSS rawResponse 仅来自 SDK 实际提供的信息；网易云信 rawResponse 为真实 HTTP 响应体，不伪造回调原文。
- 天气统一结果不暴露高德原始 JSON。
- WxPusher 原始响应受官方 SDK 暴露信息限制。

原始响应和解密明文用于受控诊断 / 审计，可能包含敏感信息，不能直接当作业务接口返回或无差别记录日志。
