# lixin-common-capability

`lixin-common-capability` is a Spring Boot 2.x, 3.x, and 4.x compatible common capability starter project.

V1 focuses on generic WeChat capability boundaries, Aliyun OSS basic gateway capability, Netease IM account gateway plus callback signature verification, Amap current weather query capability, and WxPusher standard message sending capability. Business projects decide when to call these clients and how to handle their own domain state.

## Incubating Runtime Notes

- Big screen auto-scroll and fixed-height virtual-list runtime notes are documented in `docs/big-screen-auto-scroll.md`.
- Industrial product outpainting and showroom wide-screen asset production rules are documented in `docs/industrial-product-outpainting.md`.
- Minimal headless helper functions are kept in `runtime/big-screen-runtime.mjs`.
- This runtime area is not a Spring Boot starter, not a Vue component package, and not a business dashboard implementation.
- It records reusable front-end/runtime and asset-production rules such as rAF loops, loop offset normalization, fixed virtual windows, row chunking, placeholder padding, product subject locking, and wide-screen showroom outpainting boundaries.

## V1 Supported Capabilities

- Mini Program `code2Session`
- Mini Program phone number parsing
- Mini Program `access_token` access
- Mini Program unlimited code generation through `getwxacodeunlimit`
- Subscribe message sending
- WeChat Pay normal merchant JSAPI prepay
- WeChat Pay normal merchant refund request
- Payment notify signature verification, decryption, and parsing
- Refund notify signature verification, decryption, and parsing
- Aliyun OSS upload from `InputStream`
- Aliyun OSS upload from `byte[]`
- Aliyun OSS object deletion
- Aliyun OSS signed URL generation
- Netease IM account creation
- Netease IM account profile update
- Netease IM token refresh
- Netease IM callback signature verification
- Amap current weather query
- WxPusher standard message sending to UID
- WxPusher standard message sending to multiple UIDs
- WxPusher standard message sending to Topic

## Explicitly Not Supported In V1

- WeChat ecommerce/commerce pay, also known as Shoufutong (微信收付通)
- WeChat service provider mode
- `subMchId`, `spMchId`, `subAppId`
- Merchant onboarding
- Profit sharing
- Transfer to user balance
- Order state handling
- Member handling
- Wallet balance handling
- Business transaction ledger handling
- Business notify idempotency handling
- Controller examples as a default business implementation
- Admin pages
- Mini Program code scene business token generation
- Mini Program code scan landing business flow
- Invite, family, baby, or member business state handling
- Multi payment channel SPI
- OSS multi provider SPI
- Tencent COS, MinIO, Qiniu, or other OSS providers
- Public URL assembly by `base-url + objectKey`
- Automatic objectKey generation
- Local file upload handling
- File table persistence
- User avatar binding
- Order image relation handling
- File permission, audit, or risk-control handling
- Business objectKey directory rules such as `avatar/{userId}` or `order/{orderId}`
- Image compression, watermarking, or cropping
- WeChat onboarding media upload or other business-specific file upload flows
- Netease IM user registration or login
- Binding `SysUser`, `LoginUser`, or business user IDs to Netease IM `accountId`
- IM token persistence
- Conversation lists, message records, read/unread state, or conversation deletion
- Historical chat synchronization
- IM event persistence or event dispatch
- Order chat relation handling
- Business rules such as `conversationId = from + "|1|" + to`
- Weather auto location
- Weather geocode or reverse geocode
- Multi-city management
- Weather forecast
- Hourly weather forecast
- Weather business dashboard APIs such as `/bigdatadashboard/weather`
- MES dashboard integration or frontend integration
- WxPusher simple push token (SPT) sending
- WxPusher UID binding table or binding workflow
- WxPusher parameter QR code creation
- WxPusher callback handling
- WxPusher send status query or message deletion
- Using WxPusher delivery result as business state transition basis
- Retry center, queue, async executor, or compensation workflow for WxPusher sending

## Maven Dependency

This is a local/internal module. Business projects are recommended to import capability starters on demand.

Use the WeChat starter when the project only needs WeChat capabilities:

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-wechat-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Use the OSS starter when the project only needs Aliyun OSS gateway capabilities:

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-oss-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Use the Netease IM starter when the project only needs Netease IM account gateway and callback signature verification:

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-netease-im-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Use the Weather starter when the project only needs current weather query capability:

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-weather-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Use the WxPusher starter when the project only needs WxPusher standard message sending capability:

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-wxpusher-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Use the all-starter when the project wants to import every capability starter provided by this project:

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-all-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

The all-starter is only an aggregation package. It currently aggregates the WeChat starter, OSS starter, Netease IM starter, Weather starter, and WxPusher starter. The current WeChat, OSS, Netease IM, Weather, and WxPusher configuration prefixes, usage examples, and error handling rules remain valid.

## Auto Configuration Compatibility

Each capability starter supports Spring Boot 3/4 auto configuration through:

```text
META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

Each line in that file is the fully qualified auto configuration class name for the starter. The starters also keep:

```text
META-INF/spring.factories
```

`spring.factories` is retained for Spring Boot 2.x compatibility. Business projects must not add long-term `@Import` bridge classes for these starters.

## Configuration Example

The WeChat configuration prefix is `lixin.capability.wechat`.

```yaml
lixin:
  capability:
    wechat:
      miniapp:
        enabled: true
        app-id: wx_xxx
        secret: xxx
        token: xxx
        aes-key: xxx
        storage:
          type: memory
          key-prefix: lixin:wechat:miniapp
      subscribe:
        enabled: true
        default-mini-program-state: formal
        default-lang: zh_CN
      pay:
        enabled: true
        app-id: wx_xxx
        mch-id: xxx
        private-key-path: /path/to/apiclient_key.pem
        merchant-serial-number: xxx
        api-v3-key: xxx
        notify-url: https://example.com/pay/notify
        refund-notify-url: https://example.com/pay/refund/notify
```

V1 only supports Mini Program `storage.type: memory`.

The OSS configuration prefix is `lixin.capability.oss`. `enabled` defaults to `false`; when it is `true`, `provider`, `endpoint`, `bucket-name`, `access-key-id`, and `access-key-secret` are required. OSS V1 only supports `provider: aliyun`.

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

`object-key-prefix` is only an environment-level common prefix such as `dev/`, `test/`, or `prod/`. Business projects must still pass the `objectKey` and own business directory strategy outside the starter.

The Netease IM configuration prefix is `lixin.capability.netease.im`. `enabled` defaults to `false`; when it is `true`, `app-key` and `app-secret` are required. `base-url` defaults to the official server API base URL `https://api.yunxinapi.com/nimserver`.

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

Do not add business fields such as `userId`, `sysUser`, `tokenStorage`, `order`, or `conversation` to Netease IM starter configuration.

The Weather configuration prefix is `lixin.capability.weather`. `enabled` defaults to `false`; when it is `true`, `provider`, `amap.key`, `amap.city-code`, `amap.extensions`, and positive timeout/cache settings are validated. Weather V1 only supports `provider: amap` and `amap.extensions: base`.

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

`AMAP_WEATHER_KEY` is the Amap Web Service API key. Do not hardcode it in source code or tests. `city-code` is an Amap city adcode such as Hangzhou `330100`. `cache-minutes` controls local in-memory cache TTL for `provider + cityCode`; default is `10`. Weather V1 is a public capability only and does not expose MES dashboard APIs or frontend behavior.

The WxPusher configuration prefix is `lixin.capability.wxpusher`. `enabled` defaults to `false`. When disabled, `WxPusherService` skips sending and returns `success=false`. `app-token` must come from backend configuration and must not be hardcoded or logged. The starter uses the official `wxpusher-sdk-java` dependency internally. Business projects must inject `WxPusherService` and must not import or call official SDK types directly.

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

WxPusher V1 uses the official standard POST API `/send/message` with JSON fields `appToken`, `content`, `summary`, `contentType`, `uids`, `topicIds`, and `url`. `title` in `WxPusherService` maps to the official `summary` field. Official limits applied by the starter include `content <= 40000`, `summary <= 100`, `url <= 1000`, `uids <= 2000`, and `topicIds <= 5`.

WxPusher V1 currently delegates sending to official SDK `com.smjcco.wxpusher:client-sdk:3.0.2`. In SDK mode, `base-url`, `connect-timeout-ms`, and `read-timeout-ms` are retained for configuration compatibility but are not applied by the official SDK. The official SDK fixes its base URL and timeout internally. Because SDK `MessageResult` exposes the deprecated `messageId` but not the newer `messageContentId` / `sendRecordId`, `messageContentId` and `sendRecordIds` in `WxPusherSendResult` may be empty when the SDK does not expose those values.

## WxPusher Usage

```java
import com.lixin.capability.wxpusher.dto.WxPusherSendResult;
import com.lixin.capability.wxpusher.service.WxPusherService;

public class ReminderExample {
    private final WxPusherService wxPusherService;

    public ReminderExample(WxPusherService wxPusherService) {
        this.wxPusherService = wxPusherService;
    }

    public WxPusherSendResult sendReminder(String uid) {
        return wxPusherService.sendToUid(
                uid,
                "待办提醒",
                "你有一条新的待办，请及时处理。",
                1,
                "https://example.com/todo");
    }
}
```

`WxPusherSendResult` contains:

- `success`
- `message`
- `providerCode`
- `providerMessage`
- `messageContentId`
- `sendRecordIds`
- `rawResponse`

Business projects should treat WxPusher as notification enhancement only. Business state must be guaranteed by the business system's own todo, transfer, receive, order, or workflow state. WxPusher send failure is returned as `success=false` and should not be used as a reason to roll back the main business transaction.

## Mini Program Usage

```java
import com.lixin.capability.wechat.miniapp.client.WechatMiniappClient;
import com.lixin.capability.wechat.miniapp.dto.Code2SessionRequest;
import com.lixin.capability.wechat.miniapp.dto.Code2SessionResponse;
import com.lixin.capability.wechat.miniapp.dto.PhoneNumberRequest;
import com.lixin.capability.wechat.miniapp.dto.PhoneNumberResponse;
import com.lixin.capability.wechat.miniapp.dto.WxaCodeUnlimitRequest;
import com.lixin.capability.wechat.miniapp.dto.WxaCodeUnlimitResponse;

public class MiniappExample {
    private final WechatMiniappClient wechatMiniappClient;

    public MiniappExample(WechatMiniappClient wechatMiniappClient) {
        this.wechatMiniappClient = wechatMiniappClient;
    }

    public Code2SessionResponse code2Session(String code) {
        Code2SessionRequest request = new Code2SessionRequest();
        request.setCode(code);
        return wechatMiniappClient.code2Session(request);
    }

    public PhoneNumberResponse getPhoneNumber(String phoneCode) {
        PhoneNumberRequest request = new PhoneNumberRequest();
        request.setCode(phoneCode);
        return wechatMiniappClient.getPhoneNumber(request);
    }

    public String getAccessToken() {
        return wechatMiniappClient.getAccessToken();
    }

    public WxaCodeUnlimitResponse createInviteCode(String scene) {
        WxaCodeUnlimitRequest request = new WxaCodeUnlimitRequest();
        request.setScene(scene);
        request.setPage("pages/baby/collaboration-invite");
        request.setCheckPath(false);
        request.setEnvVersion("trial");
        request.setWidth(430);
        return wechatMiniappClient.createWxaCodeUnlimit(request);
    }
}
```

`createWxaCodeUnlimit` uses the Mini Program SDK instead of handwritten HTTP. `scene` and `page` are required. `scene` must not be blank and must not exceed 32 characters. `page` must not start with `/` and must not contain query or fragment text. `envVersion` supports `release`, `trial`, and `develop`; blank values default to `release`. `checkPath` defaults to `true`, and `width` defaults to `430`.

The response returns PNG bytes, `contentType=image/png`, and Base64 text. WeChat SDK failures are converted to `WechatCapabilityApiException` with WeChat error code and raw error details when available. The starter does not log or expose access tokens, app secrets, or full business scene tokens. Business projects remain responsible for generating scene values, storing invite state, handling scanned users, and converting bytes/Base64 into their own API response shape.

## Subscribe Message Usage

```java
import com.lixin.capability.wechat.subscribe.client.WechatSubscribeClient;
import com.lixin.capability.wechat.subscribe.dto.SubscribeMessageData;
import com.lixin.capability.wechat.subscribe.dto.SubscribeMessageSendRequest;
import com.lixin.capability.wechat.subscribe.dto.SubscribeMessageSendResponse;

import java.util.Collections;

public class SubscribeExample {
    private final WechatSubscribeClient wechatSubscribeClient;

    public SubscribeExample(WechatSubscribeClient wechatSubscribeClient) {
        this.wechatSubscribeClient = wechatSubscribeClient;
    }

    public SubscribeMessageSendResponse send(String openId, String templateId) {
        SubscribeMessageData data = new SubscribeMessageData();
        data.setName("thing1");
        data.setValue("notification");

        SubscribeMessageSendRequest request = new SubscribeMessageSendRequest();
        request.setToUser(openId);
        request.setTemplateId(templateId);
        request.setPage("pages/index/index");
        request.setData(Collections.singletonList(data));
        return wechatSubscribeClient.send(request);
    }
}
```

## WeChat Pay JSAPI Usage

```java
import com.lixin.capability.wechat.pay.client.WechatPayClient;
import com.lixin.capability.wechat.pay.dto.JsapiPrepayRequest;
import com.lixin.capability.wechat.pay.dto.JsapiPrepayResponse;

public class JsapiPayExample {
    private final WechatPayClient wechatPayClient;

    public JsapiPayExample(WechatPayClient wechatPayClient) {
        this.wechatPayClient = wechatPayClient;
    }

    public JsapiPrepayResponse prepay(String openId, String outTradeNo) {
        JsapiPrepayRequest request = new JsapiPrepayRequest();
        request.setDescription("Product description");
        request.setOutTradeNo(outTradeNo);
        request.setAmountTotal(100);
        request.setCurrency("CNY");
        request.setPayerOpenId(openId);
        return wechatPayClient.jsapiPrepay(request);
    }
}
```

## Refund Usage

```java
import com.lixin.capability.wechat.pay.client.WechatPayClient;
import com.lixin.capability.wechat.pay.dto.RefundRequest;
import com.lixin.capability.wechat.pay.dto.RefundResponse;

public class RefundExample {
    private final WechatPayClient wechatPayClient;

    public RefundExample(WechatPayClient wechatPayClient) {
        this.wechatPayClient = wechatPayClient;
    }

    public RefundResponse refund(String outTradeNo, String outRefundNo) {
        RefundRequest request = new RefundRequest();
        request.setOutTradeNo(outTradeNo);
        request.setOutRefundNo(outRefundNo);
        request.setReason("Requested by user");
        request.setRefundAmount(100);
        request.setTotalAmount(100);
        request.setCurrency("CNY");
        return wechatPayClient.refund(request);
    }
}
```

## Payment Notify Usage

```java
import com.lixin.capability.wechat.pay.client.WechatPayNotifyClient;
import com.lixin.capability.wechat.pay.notify.PaymentNotifyResponse;
import com.lixin.capability.wechat.pay.notify.WechatNotifyRequest;

public class PaymentNotifyExample {
    private final WechatPayNotifyClient wechatPayNotifyClient;

    public PaymentNotifyExample(WechatPayNotifyClient wechatPayNotifyClient) {
        this.wechatPayNotifyClient = wechatPayNotifyClient;
    }

    public PaymentNotifyResponse parse(String serialNumber, String nonce,
                                       String timestamp, String signature, String body) {
        WechatNotifyRequest request = new WechatNotifyRequest();
        request.setSerialNumber(serialNumber);
        request.setNonce(nonce);
        request.setTimestamp(timestamp);
        request.setSignature(signature);
        request.setBody(body);

        PaymentNotifyResponse response = wechatPayNotifyClient.parsePaymentNotify(request);
        // Business projects handle outTradeNo and tradeState after parsing.
        return response;
    }
}
```

## Refund Notify Usage

```java
import com.lixin.capability.wechat.pay.client.WechatPayNotifyClient;
import com.lixin.capability.wechat.pay.notify.RefundNotifyResponse;
import com.lixin.capability.wechat.pay.notify.WechatNotifyRequest;

public class RefundNotifyExample {
    private final WechatPayNotifyClient wechatPayNotifyClient;

    public RefundNotifyExample(WechatPayNotifyClient wechatPayNotifyClient) {
        this.wechatPayNotifyClient = wechatPayNotifyClient;
    }

    public RefundNotifyResponse parse(String serialNumber, String nonce,
                                      String timestamp, String signature, String body) {
        WechatNotifyRequest request = new WechatNotifyRequest();
        request.setSerialNumber(serialNumber);
        request.setNonce(nonce);
        request.setTimestamp(timestamp);
        request.setSignature(signature);
        request.setBody(body);

        RefundNotifyResponse response = wechatPayNotifyClient.parseRefundNotify(request);
        // Business projects handle outRefundNo and refundStatus after parsing.
        return response;
    }
}
```

## OSS Usage

```java
import com.lixin.capability.oss.client.LixinOssClient;
import com.lixin.capability.oss.dto.DeleteObjectRequest;
import com.lixin.capability.oss.dto.GenerateUrlRequest;
import com.lixin.capability.oss.dto.GenerateUrlResponse;
import com.lixin.capability.oss.dto.UploadBytesRequest;
import com.lixin.capability.oss.dto.UploadObjectResponse;

public class OssExample {
    private final LixinOssClient lixinOssClient;

    public OssExample(LixinOssClient lixinOssClient) {
        this.lixinOssClient = lixinOssClient;
    }

    public UploadObjectResponse upload(byte[] bytes, String objectKey) {
        UploadBytesRequest request = new UploadBytesRequest();
        request.setObjectKey(objectKey);
        request.setBytes(bytes);
        request.setContentType("image/png");
        return lixinOssClient.uploadBytes(request);
    }

    public GenerateUrlResponse generateUrl(String objectKey) {
        GenerateUrlRequest request = new GenerateUrlRequest();
        request.setObjectKey(objectKey);
        request.setExpireSeconds(600L);
        return lixinOssClient.generateUrl(request);
    }

    public void delete(String objectKey) {
        DeleteObjectRequest request = new DeleteObjectRequest();
        request.setObjectKey(objectKey);
        lixinOssClient.deleteObject(request);
    }
}
```

`LixinOssClient.uploadInputStream` accepts an `InputStream`, required `objectKey`, positive `contentLength`, optional `contentType`, and optional `Map<String, String>` metadata. `uploadBytes` wraps bytes into an input stream internally. `generateUrl` creates an Aliyun OSS signed URL; it does not assemble a public URL from a base URL.

## Netease IM Usage

```java
import com.lixin.capability.netease.im.callback.NeteaseImCallbackVerifier;
import com.lixin.capability.netease.im.client.NeteaseImAccountClient;
import com.lixin.capability.netease.im.dto.CreateImAccountRequest;
import com.lixin.capability.netease.im.dto.CreateImAccountResponse;
import com.lixin.capability.netease.im.dto.RefreshImTokenRequest;
import com.lixin.capability.netease.im.dto.RefreshImTokenResponse;
import com.lixin.capability.netease.im.dto.UpdateImAccountRequest;
import com.lixin.capability.netease.im.dto.VerifyImCallbackRequest;
import com.lixin.capability.netease.im.dto.VerifyImCallbackResponse;

public class NeteaseImExample {
    private final NeteaseImAccountClient accountClient;
    private final NeteaseImCallbackVerifier callbackVerifier;

    public NeteaseImExample(NeteaseImAccountClient accountClient,
                            NeteaseImCallbackVerifier callbackVerifier) {
        this.accountClient = accountClient;
        this.callbackVerifier = callbackVerifier;
    }

    public CreateImAccountResponse create(String accountId) {
        CreateImAccountRequest request = new CreateImAccountRequest();
        request.setAccountId(accountId);
        return accountClient.createAccount(request);
    }

    public void updateProfile(String accountId, String name, String avatar) {
        UpdateImAccountRequest request = new UpdateImAccountRequest();
        request.setAccountId(accountId);
        request.setName(name);
        request.setAvatar(avatar);
        accountClient.updateAccountProfile(request);
    }

    public RefreshImTokenResponse refreshToken(String accountId) {
        RefreshImTokenRequest request = new RefreshImTokenRequest();
        request.setAccountId(accountId);
        return accountClient.refreshToken(request);
    }

    public VerifyImCallbackResponse verify(String appKey, String curTime,
                                           String bodyMd5, String checkSum, String body) {
        VerifyImCallbackRequest request = new VerifyImCallbackRequest();
        request.setAppKey(appKey);
        request.setCurTime(curTime);
        request.setBodyMd5(bodyMd5);
        request.setCheckSum(checkSum);
        request.setBody(body);
        return callbackVerifier.verify(request);
    }
}
```

`accountId` is provided by the business project. The starter does not know whether it equals a business user ID, does not persist IM tokens, and does not create conversation, message, event, order, or user-binding records. `VerifyImCallbackResponse.verified=false` is the expected result for signature mismatch; missing callback parameters still throw an invalid request exception.

## Weather Usage

```java
import com.lixin.capability.weather.dto.WeatherQuery;
import com.lixin.capability.weather.dto.WeatherResult;
import com.lixin.capability.weather.service.WeatherService;

public class WeatherExample {
    private final WeatherService weatherService;

    public WeatherExample(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    public WeatherResult currentWeather() {
        WeatherQuery query = new WeatherQuery();
        query.setCityCode("330100");
        return weatherService.getCurrentWeather(query);
    }
}
```

`WeatherService.getCurrentWeather` returns a unified `WeatherResult` and does not expose the Amap raw JSON. Business projects decide how to map the result into their own Controller response, dashboard DTO, cache strategy, or error display. The starter does not return `AjaxResult`.

## Error Handling Rules

- Configuration errors throw `WechatCapabilityConfigException`.
- Invalid input throws `WechatCapabilityInvalidRequestException`.
- WeChat API or SDK call failures throw `WechatCapabilityApiException`.
- Notify signature verification failures throw `WechatCapabilityNotifyVerifyException`.
- Notify decryption failures throw `WechatCapabilityNotifyDecryptException`.
- Protocol or response parsing failures throw `WechatCapabilityParseException`.
- The starter does not silently fall back, swallow exceptions, or report fake success.
- SDK `null` responses and missing required response fields are exposed as exceptions.
- OSS configuration errors throw `OssCapabilityConfigException`.
- OSS invalid input throws `OssCapabilityInvalidRequestException`.
- Aliyun OSS SDK call failures throw `OssCapabilityApiException`.
- OSS SDK `null` responses, empty signed URLs, missing ETag, or missing critical response fields throw `OssCapabilityParseException`.
- Netease IM configuration errors throw `NeteaseImConfigException`.
- Netease IM invalid input throws `NeteaseImInvalidRequestException`.
- Netease IM HTTP failures or provider failure codes throw `NeteaseImApiException`.
- Netease IM empty responses, missing `accountId`, missing required `token`, or parse failures throw `NeteaseImParseException`.
- Netease IM callback algorithm failures throw `NeteaseImCallbackVerifyException`; signature mismatch returns `verified=false`.
- Weather startup configuration errors throw `WeatherConfigException`.
- Weather invalid input can throw `WeatherInvalidRequestException`.
- Amap HTTP failures throw `WeatherApiException`.
- Amap response parse or protocol failures throw `WeatherParseException`.
- `WeatherService.getCurrentWeather` returns `success=false` for disabled capability, missing Amap key, unsupported provider, unavailable provider, or provider exceptions; it does not return fake success.

## Raw Response Semantics

- The WeChat Mini Program SDK subscribe message send API does not expose a response body on success, so `SubscribeMessageSendResponse.rawResponse` is `null`.
- If the refund SDK does not expose a raw response body, `RefundResponse.rawResponse` is `null`.
- The starter does not synthesize `OK`, `rawResponse`, or `rawPlaintext` values.
- Notify `rawPlaintext` is the plaintext notification content, or its serialized representation, after SDK signature verification and decryption.
- `rawPlaintext` is intended for troubleshooting and audit. Business decisions should use structured fields such as `outTradeNo`, `tradeState`, `outRefundNo`, and `refundStatus`.
- OSS `UploadObjectResponse.rawResponse` is only populated from real Aliyun OSS SDK response information when the SDK exposes it. It is not synthesized.
- Netease IM `rawResponse` stores the real HTTP response body returned by Netease IM server APIs. It is not synthesized. Callback verification responses do not fabricate raw payload fields.
- Weather V1 does not expose Amap raw JSON through `WeatherResult`.

## Auto Configuration

- `miniapp.enabled=true` registers `WechatMiniappClient` and the default `WxMaService`.
- `subscribe.enabled=true` registers `WechatSubscribeClient` and requires a `WxMaService`.
- `pay.enabled=true` registers `WechatPayClient` and `WechatPayNotifyClient`.
- Missing required configuration fails explicitly at startup or client invocation.
- Spring Boot 3/4 `AutoConfiguration.imports` auto configuration is supported by every capability starter.
- Spring Boot 2.x `spring.factories` auto configuration is retained for compatibility.
- Default beans use `@ConditionalOnMissingBean`, so business projects can provide custom beans to override the defaults.
- `lixin.capability.oss.enabled=true` registers `LixinOssClient` for Aliyun OSS.
- `lixin.capability.oss.enabled=false` or missing does not register OSS beans.
- OSS V1 rejects any provider other than `aliyun`.
- `lixin.capability.netease.im.enabled=true` registers `NeteaseImAccountClient` and `NeteaseImCallbackVerifier`.
- `lixin.capability.netease.im.enabled=false` or missing does not register Netease IM beans.
- Missing Netease IM `app-key`, `app-secret`, blank `base-url`, or invalid `timeout-millis` fails explicitly at startup.
- `lixin.capability.weather.enabled=true` registers `WeatherService`, `AmapWeatherProvider`, `AmapWeatherParser`, and local `WeatherCache`.
- `lixin.capability.weather.enabled=false` or missing does not register Weather beans.
- Weather V1 rejects any provider other than `amap` and any Amap extension other than `base`.
- Missing Weather `amap.key`, blank `amap.city-code`, blank `base-url`, negative `cache-minutes`, or invalid `timeout-millis` fails explicitly at startup.

## Business Boundary

Business projects decide which openId to use, which trade or refund number to use, where the amount comes from, which OSS objectKey to use, which Netease IM `accountId` to use, where IM tokens are stored, which weather city code to query, which WxPusher UID or Topic to target, and how to handle business state after payment, refund, upload, deletion, URL generation, IM account operations, callback verification, weather query, or WxPusher sending. This starter only owns generic WeChat request building, OSS SDK calls, Netease IM HTTP API calls, Amap current weather API calls, official WxPusher SDK invocation, response mapping, notify or callback verification, signed URL generation, local weather cache, and exception boundaries.

## Version Suggestion

The recommended first WeChat V1 release tag is `v0.1.0-wechat`.

## 鼎捷 E10 OAPI 通用 Client（Phase 1）

`lixin-common-capability-digiwin-e10` 是 Java 8 独立 JAR，无 Spring 运行时依赖，不包含在 all-starter 中。仅提供 `serviceName + parameter` 通用 HTTP 底座，不实现工单、领料、入库等业务接口，也没有自动装配、配置前缀、Token、业务状态或数据库逻辑。

```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-digiwin-e10</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

以下方法片段可直接放入业务项目，身份和完整 endpoint 均由调用方传入。`serviceName` 必须由调用方按实际接口文档提供；不根据名称推断读写、不替换 namespace、不拼入 URL。

```java
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lixin.capability.digiwin.e10.E10Exception;
import com.lixin.capability.digiwin.e10.E10Host;
import com.lixin.capability.digiwin.e10.E10OapiClient;
import com.lixin.capability.digiwin.e10.E10Response;
import com.lixin.capability.digiwin.e10.E10Service;

public E10Response callE10(String endpoint, E10Host host, E10Service service,
                          String serviceName) throws java.io.IOException {
    ObjectMapper json = new ObjectMapper();
    JsonNode parameters = json.readTree("{\"pageSize\":20,\"pageNo\":1}");
    try (E10OapiClient client = E10OapiClient.builder()
            .endpoint(endpoint) // 完整 HTTP(S) URL，例如本地 Mock 的 http://localhost:8080/External
            .host(host)
            .service(service)
            .connectTimeoutMillis(3000)
            .connectionRequestTimeoutMillis(3000)
            .responseTimeoutMillis(10000)
            .requestTimeoutMillis(30000)
            .maxConnections(20)
            .maxResponseBytes(4 * 1024 * 1024)
            .build()) {
        try {
            return client.execute(serviceName, parameters);
        } catch (E10Exception e) {
            // 可安全记录 reason、outcome、correlationId、httpStatus；不记录请求和 rawResponse。
            // EXECUTION / RESULT_ERROR，以及可解析的逐项结构错误，通过 getResponse() 保留完整结果。
            // getExecutionStatus() 判断整体执行；getItemStatus() 独立识别逐项部分成功。
            // HTTP_STATUS 的诊断正文失败保留在 cause；UNKNOWN 时交业务方核对，不得自动重发。
            throw e;
        }
    }
}
```

通常在应用生命周期内复用一个 Client，在应用关闭时调用 `close()`；上例 try-with-resources 演示资源所有权。多个 Client 独立持有连接池，线程安全，Builder 仅用于单线程初始化。关闭会中止进行中的调用、关闭连接池和超时调度器；再次关闭无副作用，关闭后新请求抛 `CLOSED`。

身份对象无真实默认值：

```java
E10Host host = new E10Host(ver, callerProduct, timezoneOffset, callerIp,
                          callerId, language, erpAccount);
E10Service service = new E10Service(serviceProduct, serviceIdentifier, finalServiceId);
```

- 所有身份字段显式传入；`host.id` 可显式为空字符串；`service.ip` 可为逻辑标识；service.id 原样发送，不追加 `_External`。
- `host.timezone` 是 `+8`、`+7` 等 UTC offset；每次调用用 `clock.instant()` 转换到此 offset，生成 `yyyyMMddHHmmssSSS`。默认时钟为 `Clock.systemUTC()`，可用 `.clock(Clock)` 注入测试时钟。调用独立取时，不承诺同毫秒内字符串唯一，也不人为增加时间以伪造唯一性。
- 每次 POST 固定发送 Content-Type、digi-type=sync、digi-data-exchange-protocol=1.0、digi-host、digi-service、digi-key。无新增业务关联 Header，日志关联 ID 仅在本地。
- Header JSON 各序列化一次，用实际发送字符串 `H + S` 的 **UTF-8** 字节计算大写 MD5，不加 secret、Body 或 URL。非 ASCII Header 值使用 JSON `\uXXXX` 转义，避免 HTTP/1 Header 字符编码丢失；JSON 解析后的值保持原样。此算法来自历史源码证据，不宣传为安全签名。
- Body 仅包裹 `std_data.parameter`；支持 Object/Array，不固化 datas/dataKeys/conditions。拒绝顶层已含 `std_data` 的参数，防止重复包装；不接受顶层 null 或标量。字段名、Null、空字符串、空数组和数值均保留。调用时不要并发修改传入的 JsonNode。
- 响应以 UTF-8 解码，保留 HTTP Status、execution 的 code/sql_code/description/token_id、完整 parameter 和 rawResponse。缺少 parameter 用 MissingNode 表示；不要求 rows/cnt/result。响应 JSON 拒绝重复键和多根值；浮点数用 BigDecimal 保留精度。rawResponse 仅为完整解码原文，不伪造、不把截断文本冒充原文；超过大小上限或编码无效时不提供原文。超限立即 abort 当前请求、丢弃连接，不通过实体流 close 继续下载尾部；正常读到 EOF 的连接仍可复用。
- `getExecutionStatus()` 与 `getItemStatus()` 是两个独立维度：execution.code=`"0"` 为 SUCCESS，已知失败 `"-1"` 为 FAILURE，其余非零/未知值为 UNKNOWN；FAILURE/UNKNOWN 都抛 EXECUTION。success/error 均非空为 PARTIAL_SUCCESS，仅 error 非空为 ALL_FAILED，仅 success 非空为 ALL_SUCCESS；无 result 为 NOT_APPLICABLE。逐项部分成功不因 execution 失败而丢失，也不能把整体失败提升为成功。
- present result 必须是对象；success/error 若非 null 必须是数组，缺失/null 按无该类条目处理。result 为 null/标量/数组、条目类型错误，或 result 对象没有任何已分类条目（包括两个空数组），ItemStatus=UNKNOWN 并抛 PROTOCOL，保留可解析的 execution、parameter 和原文。只有 HTTP 2xx + ExecutionStatus.SUCCESS + ItemStatus.ALL_SUCCESS/NOT_APPLICABLE 才正常返回；缺必要外壳/code 和空204/205仍抛 PROTOCOL。
- 兼容保留 `getStatus()`、`isSuccess()`、既有枚举值和异常 Reason；新增两个状态 getter 与枚举，legacy Status 新增 PROTOCOL_FAILURE，表示逐项未知/畸形。legacy 优先级为 PROTOCOL_FAILURE → EXECUTION_FAILURE → PARTIAL_SUCCESS/RESULT_ERROR → SUCCESS；旧调用方的 enum switch 应兼容新值。execution=-1 的混合结果仍保持旧 getStatus()=EXECUTION_FAILURE，但 getItemStatus()=PARTIAL_SUCCESS；这次不删除或重命名任何公开方法。
- 一旦取得非 2xx HTTP 状态，主要 Reason 固定为 HTTP_STATUS，优先于诊断正文的 UTF-8/读取/超限问题，状态码始终保留。正文仅在限制内读取，不尝试 JSON 解析；完整解码时提供 rawResponse，失败时原文为 null，cause 保留 E10Exception（如 JSON_PARSE/PROTOCOL）或 IOException。诊断未读全时 Outcome=UNKNOWN，完整收到时为 RESPONSE_RECEIVED。HTTP 2xx 继续严格校验正文，非法 UTF-8 仍为 JSON_PARSE；无已知 HTTP 状态的网络/超时分类不变。
- `E10Exception.Reason` 区分 CONFIGURATION、INVALID_REQUEST、CLOSED、CONNECTION、TIMEOUT、HTTP_STATUS、JSON_PARSE、PROTOCOL、EXECUTION、RESULT_ERROR；cause、状态、完整原文和结构化响应在适用时保留。异常 message 不包含请求、身份或远端业务消息。诊断 getter 可能含敏感数据，不要把异常附带诊断对象自动序列化给前端或日志。
- Outcome=NOT_SENT 表示本地校验/关闭/确定的建连或连接池失败未投递；UNKNOWN 表示超时/断连等无法确认结果；RESPONSE_RECEIVED 仅表示收到完整响应，不承诺业务无副作用或已落库。解析失败、业务拒绝也不能据此盲目重放。
- 显式禁用自动重试、重定向及自动认证；不根据401/403获取 Token。超时包括连接池等待、建连、Socket 读等待和请求整体网络阶段（从登记发送至响应读取），不包含调用前 JSON 构造及解析 CPU 时间；各阶段受整体网络时限约束。默认分别为3000/3000/10000/30000ms。
- Client 仅输出 DEBUG 元数据（serviceName、耗时、状态、经过限制的 execution code、本地 UUID），不输出 Header/Body/账号/digi-key。应用不要开启 Apache HttpClient 的 wire/header 调试日志，否则第三方库会自行输出敏感报文。

离线验证：`mvn -q -pl lixin-common-capability-digiwin-e10 -am test`。新模块测试只使用 `127.0.0.1` 随机端口，默认不访问真实 ERP。详细实现与验证边界见 [实现报告](docs/reviews/digiwin-e10-oapi-foundation-implementation.md)，AI 接入契约见 [E10 Skill](skills/digiwin-e10-client-usage-skill.md)。UTF-8/JSON 转义/时区、目标网关字段要求与真实错误码仍需测试环境确认，Phase 1 未做 ERP 联调；Phase 2 的当前证据见下文。


### E10 Phase 2：显式启用的单次只读联调

独立测试入口 `E10OapiLiveReadIT` 默认禁用，Surefire 默认命名规则也不选择 `*IT`；普通 `mvn test` 仍只运行离线测试。真实 ERP 验收状态见 [只读联调报告](docs/reviews/digiwin-e10-oapi-live-read-verification.md)。新增入口不代表联调已通过。

只接受本轮指定网关（完整 URL 必须与 IT 中 TARGET 一致），当前固定调用 `e10.oapi.item.list.data.query.get`，第一页5条；当前 parameter 为 `page_size=5, page_no=1, is_get_schema=false, is_get_count=false, conditions=[], orders=[]`，不包含queryProjectID。字段名/结构来自用户提供的官方工具成功报文，并已由本次Java只读调用验证；不是所有业务接口的统一schema；入口不提供其他 service 或 Body 覆盖参数，不实现业务 Client/DTO。

唯一配置来源为进程环境变量，全部由操作者按已确认配置注入：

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

HOST_ID 允许显式空字符串，其余字段必须非空；不从截图、旧配置或环境推导身份，不追加 service.id 后缀。设置开关前须确认完整身份、最终账套和只读权限；不要把配置值写进命令历史或 Git。不要开启 Apache wire/header 日志。缺配置或 endpoint 不匹配时发送前失败，不静默跳过。

仅在另行确认授权和配置后显式运行一次（Maven `-o` 禁止下载依赖，但**不阻止此 IT 的真实 HTTP**）：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-8.jdk/Contents/Home \
mvn -o -q -pl lixin-common-capability-digiwin-e10 \
  -Dtest=E10OapiLiveReadIT test
```

每次入口执行只有一次 `execute`，不重试、不重定向、不循环翻页；连接/借连接/读取/整体网络超时为3000/3000/10000/15000ms，响应上限1MiB，连接数1，try-with-resources关闭 Client。失败后先记录和定位，禁止自动重跑；本轮最多一次正式调用，仅证实本地配置错误并修复后才允许一次受控复验。

输出只含HTTP状态、耗时、稳定分类、受限数字execution/sql_code（其他值隐藏）、固定成功描述分类、token_id存在性、rows数量/对象数量和保留校验结果，不输出原始Header、digi-key、原始远端description、token_id值或业务正文。完整parameter与execution已知字段在内存中对照rawResponse验证，不保存真实报文；空rows允许通过，不要求cnt。真实样本未包含的中文/日期/Null等类型不能据此宣称实证兼容。未启用时显示跳过，不代表真实验收成功。


### E10 Phase 2.1：本地诊断（等待新的真实调用授权）

Phase 2.1交付阶段仅完成离线重放和诊断增强；后续重新授权的真实成功实证见下文及报告第13节。`E10_IT_DIAGNOSTICS=true` **不能单独触发HTTP**：真实IT仍须被显式选择且 `E10_IT_ENABLED=true`；下一次真实请求须另获明确授权，之前的调用预算不续用。

该开关仅属于test源码，不是Library公开配置或API。不开启时错误description仍为WITHHELD。两个开关均精确为小写true时，仅输出受限的安全摘要；不回显远端自由文本：

- 输入最多1024个UTF-16代码单元，超过则整段WITHHELD_OVERSIZE，不输出截断前缀。
- 过滤控制/格式字符，移除已知环境身份、IP、URL和疑似凭据；只允许固定摘要输出（最长96字符）。未知人员/单据或混淆凭据无法靠正则保证删除，因此清理后仍不输出原文。
- 参数、权限、签名、时间戳、服务不存在、内部执行错误的已知词组可输出 `SUMMARY_*_MENTION`；它仅表示文字命中，不是对服务端根因的判定。未知描述、JSON或HTTP报文继续隐藏；描述中没有可识别词组时诊断仍可能不足。
- 输出HTTP状态、耗时、Reason、Outcome、受限execution.code/sql_code、脱敏description摘要、ExecutionStatus和ItemStatus。异常通过getResponse读取，不反向解析message；无结构化响应时状态UNAVAILABLE，不打印异常cause、堆栈或rawResponse。数值code若与已知身份完全相同也隐藏。

仅使用现有环境身份配置脱敏，不加载第二套配置；不自动保存/上传报文，不改通用Client默认日志。15项新增离线用例只访问127.0.0.1随机端口，覆盖模拟参数/权限拒绝、敏感/超长描述、双开关、成功空rows与部分成功等。详细来源差异和未确认协议见[Phase 2.1报告](docs/reviews/digiwin-e10-oapi-live-read-verification.md#11-phase-21--失败归因与诊断增强)。


### 后续授权复验与实际Header核对

用户另行授权继续只读尝试后，IT目标已固定切换为 `e10.oapi.item.list.data.query.get`（catalog：OAPI_IM / OAPI_IM_ITEM / Query），早期曾在候选Body增加catalog记录的queryProjectID默认值但仍失败；用户提供成功报文后已删除它，改为snake_case参数。最终真实调用HTTP200/code=0、rows=5，已停止ERP调用。新一轮授权和历史调用预算、结果以联调报告第12节为准；SDK仍没有自动重试。

诊断新增 `indicators`：双开关下仅输出固定词典标签（SERVICE、RUNTIME等），无任意原文。标签是词语命中，不能作为根因判定。未开启时继续隐藏。

`E10OapiHeaderParityIT`是另一个显式选择的test入口，使用同一 `E10_IT_ENABLED` 和已确认身份环境变量，但**只向127.0.0.1随机端口发送**。它捕获真实Client生成的Header，校验字段、JSON原字符串、17位新timestamp和 `UPPER_HEX(MD5(UTF8(H+S)))`；输出只有布尔结果和服务名。普通Maven测试不选择此IT。不输出/保存身份Header、摘要或报文；本地校验通过不等于ERP验证签名通过，不复用截图旧timestamp/digi-key。


用户原始Header文本已在内存验证：给出的digi-key精确等于原H+S的MD5大写值。样本timestamp为16位；Client生成17位新timestamp的最终请求已成功，不修改生成格式或复用旧timestamp。原始完整业务响应不落盘，当前只读成功的实证范围和限制见联调报告第13节。


### 当前已验证的品号查询参数

```json
{"std_data":{"parameter":{"page_size":5,"page_no":1,"is_get_schema":false,"is_get_count":false,"conditions":[],"orders":[]}}}
```

这是显式IT中的一次有界只读查询示例，不是Library的具体业务接口；execute只接收内层parameter。相同截图身份下，camelCase候选失败，采用工具成功报文的snake_case后Java调用成功，说明调用方必须按目标接口的实际wire schema提供字段。SDK保持字段原值，不自动把camelCase改名，也不自动补queryProjectID。MD5、timestamp、公共信封和通用Client未修改；不能将这次成功推广到其他接口/账套或写入幂等。


对本次已验证的Query，catalog中的 `alias` 对应HTTP JSON字段名：pageSize→page_size、pageNo→page_no、isGetSchema→is_get_schema、isGetCount→is_get_count。构造parameter应使用alias原值；通用Client不负责自动映射，default记录也不等于必填。
