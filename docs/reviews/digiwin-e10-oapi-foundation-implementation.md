# 鼎捷 E10 OAPI 通用 Client 底座 Phase 1 实现报告

日期：2026-10-17。范围：通用 Java HTTP 底座及离线验收；不包含任何具体 OAPI 业务接口或真实 ERP 联调。

## 1. 执行前审查与接口设计

- 当前仓库 Maven reactor 原有 core、按能力拆分的 starter、all-starter；父 POM 目标 Java 1.8，Boot 2.7.18 BOM 管理依赖，Surefire 2.22.2，已有 Jackson 和 JUnit 5。
- core 当前没有可复用实现。已有网易云信 JDK HTTP transport 属于能力内部接口，无法提供本次所需的明确连接池、禁用重试和总网络时限；未为复用而引入该 starter 或 MES 依赖。
- 协议来源为上一阶段 [协议审查](digiwin-e10-oapi-protocol-audit.md) 与用户本轮给定的 Header/查询响应事实。未重新请求 ktg-mes、未运行其 IntegrationTest，未读取真实 ERP 凭据。
- 在实现前确认 API：不可变 E10Host/E10Service + E10OapiClient.Builder；`execute(serviceName, JsonNode parameter)`；成功返回 E10Response，其他情况统一 E10Exception；批量部分成功通过异常的结构化 response 保留。
- 依用户明确范围新增独立模块 `lixin-common-capability-digiwin-e10`；不创建 Spring Boot Starter、不进入 all-starter、不扩展 core。
- 新模块运行时依赖树确认：Apache HttpClient 4.5.14 / HttpCore 4.4.16、Jackson 2.13.5、SLF4J API/JCL bridge 1.7.36；无 Spring 运行时依赖。

## 2. 修改文件清单

| 文件 | 职责/变更 |
| --- | --- |
| `pom.xml` | 注册独立 E10 reactor 模块 |
| `AGENTS.md` | 按第16节同步模块清单、用户授权的 Phase 1 独立 JAR 范围及第17节能力边界；未降低错误处理、业务隔离或发布门槛 |
| `lixin-common-capability-digiwin-e10/pom.xml` | 独立 JAR 及最小运行/测试依赖，无自动装配 |
| `.../src/main/java/com/lixin/capability/digiwin/e10/E10Host.java` | 不可变调用方身份；显式空 host.id 可用，无 timestamp 缓存 |
| `.../src/main/java/com/lixin/capability/digiwin/e10/E10Service.java` | 不可变服务身份，逻辑标识和最终 service.id 原样保存 |
| `.../src/main/java/com/lixin/capability/digiwin/e10/E10OapiClient.java` | 通用 JSON/Header/摘要、单次 POST、连接池/时限/资源释放、解析和错误分类 |
| `.../src/main/java/com/lixin/capability/digiwin/e10/E10Execution.java` | code/sql_code/description/token_id 不可变响应字段 |
| `.../src/main/java/com/lixin/capability/digiwin/e10/E10Response.java` | HTTP 状态、execution、完整 parameter、原文、关联 ID 和结果状态 |
| `.../src/main/java/com/lixin/capability/digiwin/e10/E10Exception.java` | 单一异常族，Reason 与 Outcome 正交；保留适用的 cause/状态/原文/部分成功响应 |
| `.../src/test/java/com/lixin/capability/digiwin/e10/E10OapiClientTest.java` | 本地回环 HTTP Server 合同测试，50个执行用例 |
| `README.md` | 新增 Phase 1 Maven、配置、使用/释放、异常/未知结果、假设和验证边界 |
| `skills/digiwin-e10-client-usage-skill.md` | 新增外部 AI 接入契约，与实际 API/错误/资源/不支持范围同步 |
| `docs/reviews/digiwin-e10-oapi-foundation-implementation.md` | 本实现/验证报告 |

表中 `.../src` 均属于 `lixin-common-capability-digiwin-e10/`。共13个任务文件：3个已有文件更新，10个新增文件。README：受影响且已同步。Skill：受影响且已新增上述 E10 Skill。

已有 WxPusherRealSendIT 修改、catalog CSV/JSON、log/ 及上一阶段协议报告保留；未将它们纳入实现改动。`ktg-mes` 工作区完成时仍干净。

## 3. 已实现行为与错误语义

### 请求与身份

完整 endpoint 直接用于 POST，不拼接 serviceName；接口名只在 digi-service.name，不改 namespace。不提供任何 ERP 默认身份，也不追加 `_External`。不做 IP 格式校验以允许逻辑 service identifier。

Header JSON 各序列化一次；UTF-8 编码 H+S 的 MD5 转大写后作为 digi-key。Header 非 ASCII 字符 JSON Unicode 转义，解析后身份值保持；Body 和响应使用 UTF-8。摘要未额外拼 secret、Body、URL。MD5 只是历史协议证据，不宣称安全签名。

每次调用独立读取 Clock.instant，并按 host.timezone UTC offset 格式化 timestamp。默认 Clock.systemUTC 可替换；同毫秒时间戳可能相同，不靠共享缓存或人为加毫秒伪造唯一性。

parameter 支持 Object/Array JsonNode；只包装 std_data.parameter。保留原字段名、Null、空字符串、空数组、数值与中文。顶层含 std_data、null、标量和非法 serviceName 本地拒绝。调用时取防御性快照，调用方不得同时修改输入节点。

### 响应与失败

- 正常返回要求 HTTP 2xx、execution.code 严格为字符串0、无非空 result.error。
- 非零/未知 execution code 抛 EXECUTION；error非空抛RESULT_ERROR；同时success非空时Status=PARTIAL_SUCCESS，完整parameter保留在异常的getResponse。
- 非2xx直接HTTP_STATUS，不重定向、不刷新认证；空204/205或缺少std_data/execution/code等为PROTOCOL。
- JSON_PARSE区分语法错误、重复键、多根JSON、非法UTF-8；不能把无效编码静默替换为成功响应。
- parameter不要求rows、cnt、result；缺失为MissingNode，不伪造空对象；未知字段/结构保留。响应浮点数按BigDecimal精确保留。
- 原始响应 getter 仅在完整读取并成功解码时提供；超限/编码错误没有伪造或截断原文。上限默认4MiB，可配置。
- Reason：CONFIGURATION、INVALID_REQUEST、CLOSED、CONNECTION、TIMEOUT、HTTP_STATUS、JSON_PARSE、PROTOCOL、EXECUTION、RESULT_ERROR。单一异常族避免庞大继承树。
- Outcome=NOT_SENT用于本地错误/关闭/可证明未发送的连接失败；UNKNOWN用于超时/断连等不确定结果；RESPONSE_RECEIVED仅表明完整响应已到达，不保证ERP无副作用。三者均不得被调用方直接当作业务单据状态机。

### 可靠性与日志

自有线程安全连接池，最大连接默认20；连接池等待/连接/响应Socket/整体网络阶段超时默认3000/3000/10000/30000ms。整体网络时限通过独立调度器abort当前请求，不包含构造JSON及解析CPU时间。不尝试在未知结果后自动恢复或重放。

显式调用disableAutomaticRetries、disableRedirectHandling，RequestConfig也禁用跳转和自动认证；无自定义重试策略/凭据/Cookie。相关开关含义由 [Apache HttpClientBuilder官方API](https://hc.apache.org/httpcomponents-client-4.5.x/current/httpclient/apidocs/org/apache/http/impl/client/HttpClientBuilder.html) 交叉核对，实际行为由本地断连/3xx/503测试证明。

Client close会中止进行中的请求，关闭连接池和deadline线程；幂等关闭，关闭后拒绝新请求。响应try-with-resources关闭，池连接可复用；响应参数getter返回副本。

只DEBUG输出本地UUID、校验后的serviceName、耗时、HTTP状态及限制字符的execution code；不打印endpoint、账号、摘要、Header/Body或远端description。rawResponse/parameter/tokenId/cause等诊断数据可能敏感，应由调用方控制访问；禁止默认序列化到外部或开启第三方wire/header日志。

## 4. 构建与测试记录

Maven 3.9.10；最终编译、测试、打包使用本机 Amazon Corretto 8u504，未仅依赖高版本JDK的source/target兼容声明。

| 命令/检查 | 结果 |
| --- | --- |
| `mvn -q -pl lixin-common-capability-digiwin-e10 -am test -DskipTests`（初始JDK21） | 编译成功；明确未执行测试，不作为验收结果 |
| `JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-8.jdk/Contents/Home mvn -q -pl lixin-common-capability-digiwin-e10 -am test`（第一次） | 47例中46例因缺Commons Logging运行依赖报错；Boot BOM排除commons-logging，独立模块缺桥接；已增加jcl-over-slf4j修正，未加入Spring |
| 同命令修正后 | 47/47通过 |
| `JAVA_HOME=... mvn -q test`（首轮整体） | 256/256通过，包含当时47例E10测试 |
| `JAVA_HOME=... mvn -q -pl lixin-common-capability-digiwin-e10 -am package`（增加编码/精度等测试后） | 50/50通过并生成JAR |
| `mvn -pl lixin-common-capability-digiwin-e10 dependency:tree -Dscope=runtime` | 成功，无Spring依赖；版本见第1节 |
| `mvn -q -pl lixin-common-capability-digiwin-e10 dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=/private/tmp/e10-phase1-classpath.txt` | 成功，供独立编译验证 |
| Java 8 `javac` 编译README方法示例，classpath仅打包JAR和runtime依赖 | 成功；未依赖本模块target/classes或Spring |
| JAR全部class字节码版本检查 | major version 52（Java8），通过 |
| `JAVA_HOME=... mvn -q test`（最终整体） | 结果见下方最终验收记录 |
| `git diff --check` | 通过；新增源码和文档另查尾空白/冲突标记 |

测试不安装SLF4J日志后端，因此单模块有SLF4J缺binding提示并使用NOP，这是库将日志后端留给调用方的预期行为，不是测试失败。没有运行WxPusherRealSendIT（Surefire默认不选择IT类），没有运行任何ktg-mes测试。

### 离线验收覆盖

50个执行用例均仅使用127.0.0.1随机端口；其中32次并发HTTP投递核对双Client身份、不同endpoint路径、serviceName和Body对应关系。

| 验收项 | 对应测试方法 |
| --- | --- |
| Header JSON、MD5原字符串一致、完整URL及POST、无新增关联Header | postsExactEndpointWithHeaderIdentityAndDigest |
| JSON类型/中文/Null/空值/数组与独立信封 | preservesArraysNumbersNullEmptyStringsChineseAndNames、acceptsArrayParameterWithoutInferringAnOperation |
| Header非ASCII转义后身份及MD5不失真 | escapesNonAsciiHeaderValuesWithoutLosingTheirIdentity |
| 每次取Clock、时区偏移、无旧timestamp缓存 | obtainsFreshTimeOnEveryCallAndUsesConfiguredOffset |
| 多实例并发、Builder后改动不影响Client、多endpoint | isolatesConcurrentClientsServicesAndMutableBuilders |
| 200/201/202、execution字段、rows无cnt、未知parameter及缺parameter | preservesExecutionAndRowsWithoutCountAndReturnsDetachedData、acceptsOther2xxStatusesWhenProtocolIsSuccessful、retainsUnknownParameterStructuresAndMissingParameter |
| execution=-1/未知值与未知结构保留 | rejectsEveryNonzeroExecutionCode |
| 部分成功/全部item失败/空或畸形error | retainsBatchPartialSuccessAndNeverReturnsAllSuccess、rejectsBatchErrorsWithoutSuccess、emptyBatchErrorsAllowSuccessButMalformedErrorsAreNotIgnored |
| 缺外壳/缺execution/code/数字code、空204/205 | rejectsMissingOrMalformedRequiredStructure、empty2xxIsNotOapiSuccess |
| JSON错误/重复键/多根JSON、非法UTF-8/精确小数 | reportsJsonParsingFailuresWithCause、rejectsInvalidUtf8WithoutInventingRawText、preservesDecimalPrecisionAndUnknownNestedResponseFields |
| HTTP非2xx/所有常见跳转状态/503 Retry-After=0，最多一次请求 | neverRedirectsOrRetriesNon2xxEvenWithLocationAndRetryAfter |
| 断连不重试、响应超时未知、整体deadline、建连拒绝/池等待未发送 | neverRetriesAnAbruptlyDisconnectedRequest、responseTimeoutAfterSendIsUnknownAndNotRetried、overallDeadlineAbortsEvenWhenResponseTimeoutIsLonger、connectionRefusalIsDistinctAndDefinitelyNotSent、poolLeaseTimeoutDoesNotClaimTheRequestWasSent |
| 响应大小边界、响应关闭/连接复用、关闭中止调用及后续拒绝 | responseLimitStopsUnboundedBodyWithoutPretendingTruncationIsRawResponse、releasesConnectionsForReuseAndClosesIdempotently、closeAbortsInFlightRequestAndRejectsFutureRequests |
| 配置/参数错误本地拒绝，异常message不泄露输入 | rejectsInvalidConfigurationBeforeHttp、rejectsWrappedScalarNullAndInvalidServiceWithoutSending |

## 5. 已确认、假设与遗留风险

**本地已确认：** 独立JAR、真实Java8运行、Mock HTTP协议构造/摘要/解析、并发及资源、分类错误与未知结果、禁止重试和跳转。未修改任何MES业务代码、配置或数据库；未请求真实ERP。

**实现假设：** 摘要/Body/响应UTF-8；非ASCII Header用JSON转义；timestamp按显式host.timezone offset；必要身份字段本地要求显式配置；execution.code严格字符串0；error若存在且非null必须是数组。它们可被离线测试证明“实现一致”，不能据此证明“目标网关兼容”。本阶段不开放任意摘要算法/认证Header或复杂SPI，以免自创协议。

**待官方或测试环境确认：** 目标External/CROSS入口版本、身份权限与字段必填、Header顺序/空白/转义及UTF-8摘要兼容性、时间戳时区/容差、防重放、code/sql_code/token_id语义全集、分页/schema/各业务结果结构、写入幂等/超时后核对方式、HTTPS证书及代理环境。没有取得新的官方ERP原始规范或完整真实响应，不宣称生产可用。

未实现Starter/AutoConfiguration、业务Client/DTO/方法、DCXML解析/生成器、MES Adapter、FactoryContext适配、模式路由、Token、数据库、重试中心、业务状态或业务幂等。后续业务接入仍需显式设计审核。

## 6. 回滚与交付状态

只需撤销第2节任务文件：删除新增模块/Skill/本报告，移除父POM模块项，并回退README/AGENTS对应增量；不处理已有catalog、WxPusher修改、log/或上一阶段协议审查。无数据迁移、无部署、无tag、无发布。

制品：`lixin-common-capability-digiwin-e10/target/lixin-common-capability-digiwin-e10-0.1.0-SNAPSHOT.jar`。未执行Maven install/deploy；交付本地JAR与源码，后续仓库发布独立授权。

### 最终验收记录

最终 Java 8 reactor 回归：259例，0失败、0错误、0跳过。其中 E10 50、微信131、OSS21、网易云信29、天气13、WxPusher14、all-starter1。命令退出码0。

独立模块package、README示例独立javac、无Spring运行依赖、Java8字节码及静态检查通过。所有证据为本地编译/离线HTTP，未访问真实ERP；完成后停止，等待下一阶段。
