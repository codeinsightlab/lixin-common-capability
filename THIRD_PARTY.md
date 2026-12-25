# 授权范围与第三方资料

本项目按 [Apache License 2.0](LICENSE) 授权项目方自主开发且有权许可的代码，包括 Java 实现、脚本、生成器和运行时工具中的原创部分。个人和企业均可按条款使用、修改、商业集成和分发。分发时请参照[许可证第 4 条](https://www.apache.org/licenses/LICENSE-2.0)随附许可证副本，标明修改，保留适用的版权、专利、商标、归属及 NOTICE 声明。

根目录 LICENSE、README 徽章和 Maven 元数据均不重新许可第三方依赖、资料、商标或来源于第三方的内容，也不授予访问第三方服务或客户数据的权限。此清单记录当前可查的证据，不能替代原始授权文件。

## 鼎捷 E10

**尚未确认以下资料的公开再分发权。** 在核实前，请勿仅凭项目许可证对外分发这些资料，也不要将包含这些内容的完整仓库、源码包或制品视为已完成授权核查。

| 内容 | 资料位置及证据 | 分发前需要确认 |
|---|---|---|
| 原始归档和官方定义 | 本地 `IntegrationObjects.zip` 含 2,658 个 DCXML，其中 1,108 个文件含 `CopyRight@2013,Digiwin`。未找到随包许可证或明确的再分发条款 | 查阅实际软件许可、采购合同及保密约定，核实能否向公众或客户提供 ZIP、解压文件、语言包及文档节选 |
| 目录与规范化资料 | [CSV](digiwin_e10_oapi_catalog.csv)、[JSON](digiwin_e10_oapi_catalog.json)、[索引](docs/contracts/digiwin-e10/index.json)、[分组](docs/contracts/digiwin-e10/groups/)、本地展开的 `docs/contracts/digiwin-e10/contracts/*.json` | 核实是否允许导出、转换、摘录及再分发。格式转换本身不能证明取得了这些权利 |
| 生成清单和代码 | [全量清单](scripts/e10-generated-contracts.json)、[MO 清单](scripts/e10-mo-generated-contracts.json)、[SDK 源码](lixin-common-capability-digiwin-e10/src/main/java/com/lixin/capability/digiwin/e10/)中根据 DCXML 生成的 Gateway、请求、响应及注释 | 生成器的原创实现与输入资料分开判断。核对服务和字段编排、说明文字、映射等来源内容的使用范围，分别评估源码、生成文档和二进制制品 |
| 运行观察与响应节选 | [工单观察](scripts/e10-mo-read-observed-schema.json)、[品号字段](scripts/e10-item-response-fields.json)、[脱敏样本](lixin-common-capability-digiwin-e10/src/test/resources/e10/)、[审查记录](docs/reviews/)中的第三方内容 | 核对来源方及客户对样本、报文片段和环境信息的披露许可。脱敏与只读调用授权不能代替公开分发许可 |

原包及其完整展开副本仅供授权环境本地使用。忽略规则不清除既有 Git 历史。归档校验值见[资料入口](docs/contracts/digiwin-e10/README.md)。[鼎捷网站用户协议](https://www.digiwin.com/213/)未提供可据以确认本份 E10 导出包再分发权的条款。应以适用合同或权利方书面授权为准。上述清单不认定每个字段名均受版权保护，也不将资料授权问题扩大到独立编写的通用调用代码。

## Maven 依赖

以下为 `0.1.0-SNAPSHOT` 的依赖核查摘要。依据各模块 `mvn -o -B dependency:tree`、本地依赖 POM 及其父 POM、JAR 随附声明，按坐标和分类器去重共 97 项外部依赖，其中 60 项在至少一个模块为编译或运行范围（含可选依赖），37 项仅用于测试。未计入 Maven 自身、构建插件及下游应用另行引入的依赖。

| 直接依赖 | 核对版本 | 上游许可声明 |
|---|---|---|
| Spring Boot 自动配置、配置处理器 | 2.7.18 | Apache-2.0 |
| WxJava MiniApp、微信支付 Java | 4.6.0、0.2.17 | Apache-2.0 |
| 阿里云 OSS SDK、WxPusher client-sdk | 3.17.4、3.0.2 | Apache-2.0 |
| Jackson Databind、Apache HttpClient | 2.13.5、4.5.14 | Apache-2.0 |
| SLF4J API、jcl-over-slf4j | 1.7.36 | 分别为 MIT、Apache-2.0 |
| 测试直接依赖 Spring Context、Spring Boot Starter Test、JUnit Jupiter | 5.3.31、2.7.18、5.8.2 | 前两项 Apache-2.0，JUnit 为 EPL-2.0 |

### 传递依赖与分发检查

- **元数据缺口**　阿里云 OSS 引入的 [core 4.5.10](https://repo.maven.apache.org/maven2/com/aliyun/aliyun-java-sdk-core/4.5.10/)、[RAM 3.1.0](https://repo.maven.apache.org/maven2/com/aliyun/aliyun-java-sdk-ram/3.1.0/) 和 [KMS 2.11.0](https://repo.maven.apache.org/maven2/com/aliyun/aliyun-java-sdk-kms/2.11.0/) 的 POM 许可字段为空。[上游仓库](https://github.com/aliyun/aliyun-openapi-java-sdk#license)声明 Apache-2.0。对应源码包带 Apache 2.0 许可头的 Java 文件分别为 14/112、198/198、145/145。分发这些旧版本时需留存对应版本的许可依据，尤其要核实 core 未标头文件的适用范围。
- **不同许可**　XStream、dom4j、Checker Qual 等含 BSD 或 MIT 类声明。Bouncy Castle、JDOM、MXParser 等各有独立条款。`javax.activation-api`、`jaxb-api` 声明 CDDL 与带例外的 GPL 许可选项。阿里云依赖链中的 `org.jacoco:org.jacoco.agent:jar:runtime:0.8.5` 属编译范围，其 `about.html` 列有 EPL-2.0 和 ASM 声明。按实际随附版本核对适用选项、归属和源码提供要求。
- **交付物**　检查本次构建的 8 个模块主 JAR，未发现嵌套依赖 JAR、原始 ZIP 或 DCXML。这些 JAR 未内嵌根目录 LICENSE，单独分发时需随附许可证副本。E10 JAR 仍包含编译后的生成类。下游重新打包、制作镜像、离线依赖包或源码包时，应按最终内容重新核对，包括 Jackson、HttpComponents、Spring 等组件随附的 LICENSE 和 NOTICE。测试依赖如随包交付也需检查。

本文件用于说明授权边界，不替代任何上游许可证或 NOTICE。未发现需要单独转录到本项目根 NOTICE 的随附上游声明，未另设项目 NOTICE。
