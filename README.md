# lixin-common-capability

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

lixin-common-capability 是面向 Java 应用的公共能力库。它把第三方服务接入和通用技术能力封装成独立模块，方便多个项目复用同一套 SDK 初始化、签名和响应解析逻辑。

各接入模块配有 [Skill](skills/)，方便 Codex 等 AI Agent 查找现有接口、配置和使用限制，与开发者按同一份接入契约协作。

## 核心特性
- **按需引入**　五个 Spring Boot Starter 可单独启用，也可聚合引入。鼎捷 E10 提供独立 Java SDK。
- **类型化调用**　通过 Client、Service 或 Gateway 调用已建模的接口，按模块契约处理响应与异常。
- **业务边界清晰**　公共模块处理外部交互，业务项目负责数据落库、权限、幂等和状态流转。

## 能力模块

| 模块（artifactId） | 核心能力 | 接入方式 | 文档 |
|---|---|---|---|
| `lixin-common-capability-wechat-spring-boot-starter` | 微信小程序、订阅消息、普通商户支付 | Starter | [微信](docs/starters.md#微信) |
| `lixin-common-capability-oss-spring-boot-starter` | 阿里云 OSS 上传、删除、签名 URL | Starter | [OSS](docs/starters.md#阿里云-oss) |
| `lixin-common-capability-netease-im-spring-boot-starter` | 网易云信账号管理、回调验签 | Starter | [IM](docs/starters.md#网易云信-im) |
| `lixin-common-capability-weather-spring-boot-starter` | 高德实况天气、本地缓存 | Starter | [天气](docs/starters.md#高德天气) |
| `lixin-common-capability-wxpusher-spring-boot-starter` | 按 UID 或 Topic 推送消息 | Starter | [WxPusher](docs/starters.md#wxpusher) |
| `lixin-common-capability-digiwin-e10` | 鼎捷 E10 OAPI 查询、读取及单据操作 | 独立 JAR | [E10](docs/digiwin-e10.md) |
| `lixin-common-capability-core` | 通用基础模块，当前无独立 API | 基础 JAR | [POM](lixin-common-capability-core/pom.xml) |
| `lixin-common-capability-all-spring-boot-starter` | 聚合上述五个 Starter，不含 E10 | 依赖聚合 | [依赖清单](lixin-common-capability-all-spring-boot-starter/pom.xml) |

独立孵化的[大屏自动滚动](docs/big-screen-auto-scroll.md)、[大屏运行时](skills/big-screen-runtime-usage-skill.md)和[工业产品扩图](docs/industrial-product-outpainting.md)不参与 Maven 聚合。

## 环境要求
- [父 POM](pom.xml) 使用 Java 8 源码和字节码目标。本仓库使用 JDK 8、Maven 3.9.10 验证构建。E10 可在 Java 8 中独立运行。
- Spring Boot 依赖管理基线为 `2.7.18`。Starter 提供两种自动配置注册文件，Boot 3.x、4.x 与目标 JDK 的兼容性仍需单独验证。

## 安装

各模块的 `groupId` 为 `com.lixin`，版本为 `0.1.0-SNAPSHOT`。尚未确认有正式发布的 Maven 制品，请在仓库根目录执行 `mvn -q install` 安装到本地仓库。

## 快速开始

### Spring Boot Starter · 阿里云 OSS

按上表选择 `artifactId`，例如在应用的 `pom.xml` 中引入 OSS。
```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-oss-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

在 `application.yml` 中启用 OSS，通过环境变量提供地域端点、Bucket 名和凭据。
```yaml
lixin.capability.oss:
  enabled: true
  provider: aliyun
  endpoint: ${ALIYUN_OSS_ENDPOINT}
  bucket-name: ${ALIYUN_OSS_BUCKET}
  access-key-id: ${ALIYUN_OSS_ACCESS_KEY_ID}
  access-key-secret: ${ALIYUN_OSS_ACCESS_KEY_SECRET}
```

将以下类放入应用扫描路径。调用方传入对象键和 PNG 字节。其他配置见 [Starter 接入指南](docs/starters.md)。
```java
import com.lixin.capability.oss.client.LixinOssClient;
import com.lixin.capability.oss.dto.*;
import org.springframework.stereotype.Service;

@Service
public class ImageStorage {
    private final LixinOssClient oss;
    public ImageStorage(LixinOssClient oss) { this.oss = oss; }

    public UploadObjectResponse upload(String objectKey, byte[] png) {
        UploadBytesRequest request = new UploadBytesRequest();
        request.setObjectKey(objectKey);
        request.setBytes(png);
        request.setContentType("image/png");
        return oss.uploadBytes(request);
    }
}
```

### 鼎捷 E10

单独引入 SDK。以下示例用调用方提供的完整地址和身份查询一页工单。长驻应用按地址和身份复用 Registry，退出时由创建方关闭。
```xml
<dependency>
    <groupId>com.lixin</groupId>
    <artifactId>lixin-common-capability-digiwin-e10</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

```java
import com.lixin.capability.digiwin.e10.*;
import com.lixin.capability.digiwin.e10.gateway.mo.MoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.mo.MoQueryRow;
import java.util.List;

public final class E10JavaApplication {
    public static List<MoQueryRow> run(String endpoint, E10Host host, E10Service service) {
        try (E10GatewayRegistry registry = E10OapiClient.builder()
                .endpoint(endpoint).host(host).service(service).buildRegistry()) {
            E10QueryRequest request = E10QueryRequest.builder().pageSize(20).build();
            return registry.get(MoGateway.class).query(request).getRows();
        }
    }
}
```

参阅 [Spring 配置](docs/digiwin-e10.md#spring-配置)、[E10 Skill](skills/digiwin-e10-client-usage-skill.md) 和[已知限制与验收记录](docs/digiwin-e10.md#已知限制与验收记录)。操作目录只表示契约覆盖，真实 ERP 验收按操作和环境区分。

## AI Skills

在 [skills/](skills/) 中按模块选择接入契约。例如，向 Codex 提出以下需求。
> 先读 `skills/oss-starter-usage-skill.md`，复用现有上传接口，核对配置、请求字段和失败处理。对象键由业务方提供。

写入契约可用 `@Op.requiredInputs` 声明已核实的 ERP 必填路径。E10 SDK 内置单据生成注解 [com.lixin.capability.digiwin.e10.annotation.Schema](lixin-common-capability-digiwin-e10/src/main/java/com/lixin/capability/digiwin/e10/annotation/Schema.java)。[E10 CodeGen](e10-codegen/README.md) 直接使用项目指定的 SDK JAR 编译定义。

E10 DTO 可用类级 `@E10ManualMapping` 保护人工映射，维护流程见 [E10 文档](docs/digiwin-e10.md#人工维护-dto)。调拨与库存交易单 Read 明细、采购退货 Read 表头和明细的手工映射字段保留 String 接口及原始 JSON 类型。采购订单 Read 明细的 `direct_supply` 接受布尔或文本，`getDirectSupply()` 返回 String，`getSource()` 保留原始类型。Query 翻页时总数可能缺失，参见[响应字段与分页说明](docs/digiwin-e10.md)。

查找 E10 接口时，可在仓库根目录离线运行 `python3 scripts/find-e10.py PURCHASE_RETURN -o Confirm --fields`。

## 开发与测试
- 全工程测试用 `mvn -q test`
- 单模块测试用 `mvn -q -pl lixin-common-capability-oss-spring-boot-starter -am test`
- 备妥[本地授权原包](docs/contracts/digiwin-e10/README.md#本地资料准备)后检查 E10 生成结果，运行 `python3 scripts/generate-e10-gateways.py --check`

本地测试不代表第三方环境验收。维护约束见 [AGENTS.md](AGENTS.md)，专项记录见 [docs/reviews/](docs/reviews/)。

## License

本项目中由项目方自主开发且有权授权的代码采用 [Apache License 2.0](LICENSE)，允许个人和企业按许可条款使用、修改、商业集成及分发。

第三方依赖、鼎捷 E10 原始资料及衍生内容中的第三方权利不在本项目授权范围内。再分发前请查阅[第三方许可与风险清单](THIRD_PARTY.md)。

### E10 单据提交和字段诊断

`E10Exception.isDefinitiveFailure()` 仅在未发送或 ERP 明确全部拒绝时返回 true。其他写入异常须核对原单。类型化 Query 和操作结果映射按响应聚合字段类型错误，`getErrorMessage()` 按行和明细路径列出每类冲突的首个位置，不含字段值。有冲突仍抛 PROTOCOL，不返回部分 DTO。JSON 语法或信封损坏时无法继续遍历。
