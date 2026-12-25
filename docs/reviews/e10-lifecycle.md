# E10 生命周期验收与 KTG-MES 接入清单

**CONDITIONAL GO**。可以准备进入指定 E10 测试环境的只读验收。当前证据仅覆盖契约、Java 构建、进程内生命周期与本地回环。未向真实 ERP 发送请求，未验证目标服务开放、单据权限、1100 出库规则和库存影响。写入需单独取得环境、单据和操作授权。

## 本地验收

一次 `E10OapiClient.builder().endpoint(...).host(...).service(...).buildRegistry()` 创建一个普通 Registry 及其专用 Client、HTTP 池。配置先校验，构造不发 HTTP。每个 Client 只关联一份 Registry。应用只持有并关闭 Registry。旧独立 build 路径由调用方关闭 Client，最终走同一关闭流程。不要在同一应用用两种方式各建一个池。

- E10Gateway 仅保存 Client 和组名，负责调用与参数检查。以前每个分组构造器预建组内全部业务对象，重复调用访问器不会再建。现在访问器转给 Registry，生成的分组和业务类均无实例字段。没有 Gateway 级连接、业务状态或历史响应。
- `get(Class<T>)` 先检查关闭状态，再由 ConcurrentHashMap.computeIfAbsent 调生成的 E10GatewayFactories。仅允许固定 Class，未知类型或 null 抛 INVALID_REQUEST / NOT_SENT，失败不写缓存。分组入口和直接 Class 入口共享同一个子对象。强引用直到关闭，无扫描、淘汰或定时清除 Gateway。完整生成和检查才更新、验证跨组工厂，单独 --group 不替代全量检查。
- 获取、开始登记 HTTP 请求、关闭使用同一监视器。组装、网络等待与解析不占用锁。关闭先解除 Registry 的 Client 引用并清空缓存，然后中止登记中的 POST，终止截止调度器，关闭 Apache Client、连接清理线程和池。close 不等 ERP 返回，不等待业务线程跑完。已完整接收的请求可能正常结束。超时或关闭期间传输中断不能证明 ERP 没有执行。已发出且没有确定答复时为 UNKNOWN。已关闭后的有效新请求和 get 为 CLOSED / NOT_SENT。
- 默认总连接及单路由各 20。借连接、建立、读取、网络截止分别为 3、3、10、30 秒。默认 4 MiB 正文上限。池按 Keep-Alive 复用，闲置 2 秒以上再租用会检查连接。Apache 自带清理线程每 30 秒处理过期及空闲超过 30 秒的连接，实际回收可能跨两个周期。空闲 HTTP 连接和应用级 Gateway 缓存各有独立生命周期。

| 实测项目 | 结果 |
|---|---|
| Java 8 模块与全工程 | 模块常规 180 项通过，含新增 8 项。全工程通过 |
| 分类与构造 | JAR 内 18 分组 + 211 业务类。初始化缓存 0。首次只取分组为 1。全取 229，再获取 100 轮后仍创建 229 个。按对象身份统计 1 Client、1 池 |
| 并发 | 16 线程同取及混取，实际工厂成功调用 3 次对应 3 类。12 线程 get/close 竞争及重复关闭后缓存为 0，旧引用无法发送 |
| 失败路径 | 非法配置不启动后台线程。测试侧在 computeIfAbsent 映射入口注入一次失败，缓存为空，再取成功。构造计数为对真实工厂返回的计数，不从最终容量推测 |
| 连续调用 | 单池单槽 1000 次，含 20 次模拟 HTTP 503。客户端来源端口 1 个，leased、pending、活动 POST 及截止队列均为 0。缓存 1 个业务类 |
| 在途写请求 | 本地服务读完模拟 Create 后暂不回包，close 中止请求，返回 UNKNOWN，服务端只收到 1 次 |
| 实际空闲计时 | 独立 E10IdlePoolIT。服务端给出 1 秒 Keep-Alive 的连接约 30.1 秒清除，普通闲置连接约 60.1 秒清除。两个隔离用例各有独立池 |
| Spring | 隔离 ApplicationContext 中两个 Bean 注入同一 Registry。关闭后拒绝获取与旧引用发送，池拒绝借用，截止和清理线程退出。另用 Boot 2.7.18 和 README YAML、本地假配置、打包 JAR 验证四个仓储示例及 Service |
| 契约与示例 | 1022 项回环按 Registry 获取分组，逐个核对业务 Class 同一性和报文。Java 8 编译 6 个 README、4 个 Skill 示例。运行依赖无 Spring，示例未打入 SDK |

在公共包根目录使用 Java 8 执行。长周期池测试只访问回环地址，单独执行以免拖慢默认回归。

```bash
mvn -q -pl lixin-common-capability-digiwin-e10 -am package
mvn -q test
mvn -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10GatewayRegistryTest,E10RegistryLifecycleTest test
mvn -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10IdlePoolIT test
python3 scripts/generate-e10-gateways.py --check
mvn -q -pl lixin-common-capability-digiwin-e10 dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=/private/tmp/e10-runtime-classpath.txt
python3 scripts/check-e10-doc-examples.py --classpath-file /private/tmp/e10-runtime-classpath.txt --self-test
```

## KTG-MES 接入

- Maven 坐标为 `com.lixin:lixin-common-capability-digiwin-e10:0.1.0-SNAPSHOT`。从公共包根目录运行上述 package 可生成模块 target 下的 JAR。需要其他工程通过本机 Maven 仓库解析时使用 `mvn -q -pl lixin-common-capability-digiwin-e10 -am install`，同时安装父 POM。本轮未执行 install，未覆盖客户当前使用的本地快照。
- [首页的纯 Java 示例](../../README.md#鼎捷-e10)和[接入指南的 Spring 配置](../digiwin-e10.md#spring-配置)使用同一个 Builder。Spring Boot 2.x 应用显式注册 [E10Configuration](../../lixin-common-capability-digiwin-e10/src/test/java/com/lixin/capability/digiwin/e10/example/E10Configuration.java)，让 [WarehouseService](../../lixin-common-capability-digiwin-e10/src/test/java/com/lixin/capability/digiwin/e10/example/WarehouseService.java) 注入 Registry。两类复制到应用包并放在扫描范围内，或显式导入。SDK 本身没有 Starter。
- 现有 KTG-MES 的 WarehouseE10Gateway 自建并关闭 Client。迁移时应将创建职责移到一个 `@Bean(destroyMethod = "close")`，原业务类改为构造器注入 Registry。不要同时保留原有建池和关闭逻辑。现有属性可直接注入配置方法，无需新增第二套配置。

| 现有输入 | SDK 字段 |
|---|---|
| `oapi.YWMS.url` | endpoint，测试环境须确认完整地址，不拼接服务名 |
| DiGiHost | 按 ver、prod、timezone、ip、id、lang、acct 顺序构造 E10Host。时区用带符号的字符串，如 "+8"，保留原配置适配。host.id 可显式空字符串 |
| DiGiService | 按 prod、ip、id 构造 E10Service，id 使用最终值，不能从 OAPI 分组推断 |
| 原连接设置 | 需要延续原值时在 buildRegistry 前显式设置 connectTimeoutMillis(5000)、connectionRequestTimeoutMillis(5000)、responseTimeoutMillis(15000)、requestTimeoutMillis(25000) |

[四个独立可编译方法](../../skills/digiwin-e10-client-usage-skill.md)均接收 Registry。下表按第四轮 API 更新。

| 业务 | registry.get 传入类与方法 | 请求与明细 | getRecords 元素 |
|---|---|---|---|
| 到货单审核 | po.PurchaseArrivalGateway.confirm | PurchaseArrivalConfirmRequest | PurchaseArrivalConfirmResponseData |
| 采购退货审核 | po.PurchaseReturnGateway.confirm | PurchaseReturnConfirmRequest | PurchaseReturnConfirmResponseData |
| 1100 普通出库创建 | im.TransactionDocGateway.create | TransactionDocCreateRequest + TransactionDocCreateDetail | TransactionDocCreateResponseData |
| 普通出库审核 | im.TransactionDocGateway.confirm | TransactionDocConfirmRequest | TransactionDocConfirmResponseData |

SDK 负责 HTTP、签名、信封、协议校验、DTO、异常与资源。KTG-MES 保留 FactoryContext、ERP DB 实时查询、业务权限、参数组装、操作记录、审核前复核、防重复、创建审核编排、状态回读及 UNKNOWN 核对。

## 下一轮真实环境清单

只在已明确授权的测试环境执行。先记录目标地址别名、测试账套、身份权限范围、获准的服务和调用预算、测试单号与预期。日志只留本地关联 ID、服务别名、HTTP 状态、Reason、Outcome 和核对结论。禁止落入默认日志的内容包括密钥、签名、完整正文及个人信息。

### 1. 生命周期与只读

1. 以测试配置调用 buildRegistry，确认初始化期间无请求。两次 get(MoGateway.class) 及 get(OapiMoGateway.class).mo() 比较对象身份。取其他 Gateway，检查应用只配置一个 Registry。客户端和池的同一性用本地测试核验，目标环境不靠端口数量推断实例数。
2. 在批准预算内逐项执行下表。Query 从 `E10QueryRequest.builder().pageNo(1).pageSize(5).build()` 开始。Read 使用对应业务 ReadRequest.setDocNo 传入经核实的 String 单号，再调用 registry.get(业务Gateway.class).read(request).getRecords()。不得拿随意单号探测。
3. 对照 ERP 测试页面或获准的独立只读数据，核对单号、品号、仓库、数量及状态。记录空结果与权限失败的差别。连续只读后关闭，旧引用应在本地拒绝请求。再新建同配置 Registry，重做一次获准的只读请求并关闭。

| 目标 | 入口 | 核验 |
|---|---|---|
| 工单 | MoGateway.query | getRows、单号、计划量 |
| 到货单 | PurchaseArrivalGateway.read | PurchaseArrivalReadRequest，核对单头和明细 |
| 采购退货单 | PurchaseReturnGateway.read | PurchaseReturnReadRequest，核对单号与审核前状态 |
| ERP 仓库 | WarehouseGateway.query | 对照仓库编号和组织 |
| 库存 | ItemWarehouseBinGateway.query | 对照库存数量、仓库、储位和计量单位，不能推定等于实时可用量 |
| 普通出库 | TransactionDocGateway.read | TransactionDocReadRequest，核对交易类型、单号及明细 |

### 2. 另行授权的测试写入

1. 明确允许操作的测试单据、组织、仓库、储位、品号、批次、单位、数量、预期库存和恢复责任。保存变更前单据状态及独立库存快照，禁止生产单据。
2. 分别复核到货单、采购退货单的可审核状态。对每个指定单据只执行一次对应 Confirm。审核请求按 Alias 发送 doc_no，核对返回 doc_no，再回读单据及库存。Gateway 自动填入 Confirm_0001。
3. 先核实目标环境中 1100 的出库方向及字段类型。TransactionDocCreateRequest.setDocTypeNo 传入已确认的字符串 "1100"，明细用 TransactionDocCreateDetail 设置品号、仓库及核实后的 BigDecimal 类型 business_qty 等字段，setStockInDetail 对应 stock_in_detail，registry.get(TransactionDocGateway.class).create(request) 提交。默认项目 Create_0001。创建一次，核对实际返回单号、行级结果、审核状态和创建阶段库存变化。
4. 仅在新单也获准审核、已回读确认且业务前置检查通过后，使用该单 doc_no 单独 Confirm。对照每阶段预期，核实对应仓储维度的库存变化及无重复单据，不预设库存在哪个阶段扣减。
5. 使用明确批准、预期可控的失败样本核对 ERP 业务错误。通过 E10Exception 的 getServiceName、getReason、getOutcome、getHttpStatus、getCorrelationId 与可用的 getResponse 核对 execution 及 result 明细。部分成功逐项对账。UNKNOWN 立即停止后续写入，先回读状态及库存，禁止自动重试或自动补偿。写入后清理或恢复需另有明确授权。

## 本轮文件

- 生产代码为 E10GatewayRegistry、E10GatewayFactories、E10Gateway、E10OapiClient 和生成器更新的 18 个 Oapi*Gateway 分组根类。具体为 Am、Ap、Ar、Bm、Bpm、Cms、Cnnm、Cp、Cst、Ep、Eqt、Gl、Im、Mo、Po、Qm、Sd、Sf。未改 211 个业务类或 Contract。
- 测试及示例为模块 pom.xml 的 test 依赖、E10GatewayCatalogTest、E10GatewayRegistryTest、E10RegistryLifecycleTest、E10IdlePoolIT、example/E10Configuration 和 example/WarehouseService。
- 工具与文档为 scripts/generate-e10-gateways.py、scripts/find-e10.py、README.md、skills/digiwin-e10-client-usage-skill.md 和本清单。
