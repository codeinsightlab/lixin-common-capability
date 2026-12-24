# E10 第四轮 API 收口与 dev 工单只读验收

**SDK 架构 GO，KTG-MES 接入 CONDITIONAL GO。** 建议结束主动架构优化。可以开始适配仓储调用及已验证的工单查询。越界深分页读取超时，不能依赖它取得空页。仓储写入、复合键绑定及真实库存变化均未验收。未修改外部项目，未提交、推送或发布。

## 1. 最终结构

相对 com.lixin.capability.digiwin.e10 的目录如下。

```
gateway/Oapi*Gateway → gateway/{group}/*Gateway
request/E10QueryRequest
request/{group}/*Request、*Detail 及按路径命名的子项
response/{group}/*QueryRow、*ResponseData 及明细
response/E10Item、E10BusinessResponse、E10QueryBusinessResponse、E10OperationBusinessResponse
E10Gateway、E10GatewayRegistry、E10GatewayFactories、E10OapiClient、E10OapiProtocol
```

删除全部 183 个业务聚合类，包括 MoContract、PurchaseArrivalContract、PurchaseReturnContract、TransactionDocContract 和 MfgQcResultContract。销售合同仍有官方业务类 ContractGateway。官方 ZIP、DCXML 和索引保留。生成的单项方法委托同名 List 重载，E10Gateway 在调用时将业务项映射成一个数组并填入项目，Client 继续处理信封。列表顺序不变，空列表发送 []，null 列表或项拒绝发送。可变明细在调用完成前不得并发修改。部分成功仍抛 E10Exception，按 getResponse() 核对成功和错误项，UNKNOWN 不自动重试。

| 指标 | 旧工作区 JAR | 最终 JAR |
|---|---:|---:|
| 聚合容器 / 仅装集合的操作包装 | 183 / 803 | 0 / 0 |
| 业务请求根 / 输入明细 | 803 / 122 | 803 / 122 |
| 交换成功根 / 响应明细路径 | 803 / 324 | 803 / 324 |
| Query 行模型 | 207 | 207 |
| 分组 / 业务 Gateway / 服务 | 18 / 211 / 1022 | 18 / 211 / 1022 |
| 业务 Gateway 公共操作签名 | 1022 | 1825，含 803 个批量重载 |
| 公开类型 / 公开构造器 | 3503 / 1965 | 2517 / 1162 |
| 公开类型声明的 public 方法，不含合成方法及继承项 | 47605 | 47605 |
| JAR 内 class 文件 | 3509 | 2523 |

方法总数持平，原 803 个集合 setter 换成了 803 个批量方法。新增独立请求文件 925 个，交换响应文件 1127 个。446 条明细路径含 13 条未绑定路径。成功 DTO 持有行快照和元数据，未增加完整响应引用。异常及通用 execute 保留原诊断。未重做内存压测。

## 2. 迁移对照

[最终可编译的方法](../../skills/digiwin-e10-client-usage-skill.md)包含工单、仓储单项与批量、库存和制造质检。下表为实际迁移片段。g 代表对应 registry.get(XxxGateway.class)，old 为旧包装，r 为新请求。计数只含业务请求对象，不计列表、JsonNode、Builder 和响应。

| 业务 | 原调用片段 | 最终调用片段 | 对象数 |
|---|---|---|---|
| 工单 Query | `g.query(q).getRows()` | `g.query(q).getRows()` | 1 → 1 |
| 到货审核 | `old.setKeys(singletonList(key)); g.confirm(old)` | `PurchaseArrivalConfirmRequest r = new PurchaseArrivalConfirmRequest(); r.setDocNo(no); g.confirm(r)` | 2 → 1 |
| 采购退货审核 | `old.setKeys(singletonList(key)); g.confirm(old)` | `PurchaseReturnConfirmRequest r = new PurchaseReturnConfirmRequest(); r.setDocNo(no); g.confirm(r)` | 2 → 1 |
| 普通出库创建 | `data.setStockInDetail(lines); old.setRecords(singletonList(data)); g.create(old)` | `TransactionDocCreateRequest r = new TransactionDocCreateRequest(); r.setDocTypeNo(type); r.setOmSiteId(plant); r.setStockInDetail(lines); g.create(r)` | 2+n → 1+n |
| 普通出库审核 | `old.setKeys(singletonList(key)); g.confirm(old)` | `TransactionDocConfirmRequest r = new TransactionDocConfirmRequest(); r.setDocNo(no); g.confirm(r)` | 2 → 1 |
| 制造质检 Read | `old.setKeys(singletonList(key)); g.read(old)` | `MfgQcResultReadRequest r = new MfgQcResultReadRequest();` 在 r 设置父单号和序号后 `g.read(r).getRecords()` | 2 → 1 |
| 库存余额 | `g.query(q).getRows()` | `registry.get(ItemWarehouseBinGateway.class).query(q).getRows()` | 1 → 1 |

KTG-MES 将 `contract.po.PurchaseArrivalContract.ConfirmKey` 和外层请求合并到 `request.po.PurchaseArrivalConfirmRequest`。成功记录改导入 `response.po.PurchaseArrivalConfirmResponseData`。其余对象同规则。审核键 DOC_NO 与响应 doc_no 区分。库存交易创建保留 doc_type_no、om_site_id、stock_in_detail，明细类 TransactionDocCreateDetail。1100 的业务方向仍需目标账套核对。批量传同类型 List，一次发送。Base MES 的旧 Query setter 改用 `E10QueryRequest.builder().pageNo(1).pageSize(20).getCount(true).build()`。两项目按配置复用一个 Registry，由容器关闭。按页处理 getRows()，交换读 getRecords()。SDK 不处理落库、权限或幂等。

## 3. 本地证据

- 基于改造前实际 JAR 和生成清单冻结输入。旧版明确设置官方默认项目，新版自动设置。803 个操作分别发送空列表、单项和双项。双项含显式 null，单项以合成 JSON 检查嵌套、中文、空字符串、高精度小数、日期文本和扩展对象。比较回环收到的 digi-service.name 与完整 JSON，2409 对无差异。示例为两版工单审核实际捕获的合成输入，仅说明序列化，不能照此提交业务单据。

```json
{"std_data":{"parameter":{"dataExchangeProjectID":"Confirm_0001","data_keys":[{"DOC_NO":["中文",null,123456789.123456789123,"2026-01-01","",{"extension":true}]}]}}}
```

- 旧版省略项目编号与新 API 显式写默认项目存在区别。非默认项目、原始扩展参数走 registry.execute。缺少独立模型的 3 类共 12 项仍走公共请求与 JsonNode。没有为 8 个操作的 10 个未确认属性或 13 个缺少父集合 Alias 的路径猜绑定。
- 去除类名和列表元素类名差异后，全部清单相等，含输入 3432、交换响应 21409 个字段条目、项目、路径、绑定和警告。原 ZIP 校验覆盖所有服务、15835 个查询定义列。另有 7 个查询观察字段。源码、JAR 和 class 引用无旧 DTO 包。生成两次后 `python3 scripts/generate-e10-gateways.py --check` 通过。离线路由 1022 项及上述七个 --fields 检索通过。
- Java 8 执行 `mvn -q -pl lixin-common-capability-digiwin-e10 clean` 后 `mvn -q -pl lixin-common-capability-digiwin-e10 -am package` 通过。E10 常规 180 项，`mvn -q test` 全仓 387 项，失败、错误、跳过均 0。回环含 1022 个服务及 803 个批量签名，另测混合成功失败、完整原文、NOT_SENT 和 UNKNOWN。单独 `mvn -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10IdlePoolIT test` 两种连接约 30.16 秒和 60.02 秒回收。
- 注册表全量缓存 229，重复获取、分组与直接访问、并发关闭及旧引用拒绝通过。一个 Client 和池。回环 1000 次使用 1 个端口。Java 8 编译 README 6 个及 Skill 4 个示例，已移除方法的负例被拒绝。Spring Boot 2.7.18 YAML 加载器、README 占位符、本地 Spring 上下文、示例 Bean 和 Service 注入、审核回环及关闭后 CLOSED 均通过。SDK 运行时未引入 Spring。

## 4. 修改文件清单

- scripts 下 generate-e10-gateways.py、e10_contracts.py、find-e10.py、e10-generated-contracts.json、e10-mo-generated-contracts.json。
- E10 主源码 E10Gateway.java，生成目录 gateway/{group}、request/{group}、response/{group}，移除 contract/{group} 下全部聚合文件。具体类名按两份清单中的 className 和 group 定位。
- 测试 E10AllGatewayContractTest、E10GatewayCatalogTest、E10GatewayRequestTest、E10GatewaySuccessResultTest、E10MoDcxmlContractTest、E10MoGatewayChainTest、E10OapiMoReadProbeIT、E10OapiMoReadProbeSafetyTest、E10RegistryLifecycleTest、example/WarehouseService。
- README.md、skills/digiwin-e10-client-usage-skill.md、docs/reviews 下 e10-response-memory.md、e10-lifecycle.md 及本报告。

## 5. 真实 E10 dev 只读验收

指定读取 KTG-MES ktg-admin/src/main/resources/application-dev.yml 的 oapi.YWMS，按 DiGiHost、DiGiService 和 WarehouseE10Gateway 映射，保留时区符号，连接、借用、读取、整体超时为 5、5、15、25 秒。基础配置默认 prod，未启动 KTG-MES，显式锁定 dev。地址和端口与生产不同，与项目既有 dev 诊断记录对应。未改配置或环境变量。

实际加载模块 target 下 0.1.0-SNAPSHOT，核对 CodeSource，构建文件时间 2026-12-24 15:14:20 CST。SHA-256 为 `7549b701b09f5963b7bccfe722ceb907c04a07d7ba7ab3ef76e67c68f16fd55d`。只调 `registry.get(MoGateway.class).query(request)`，服务 e10.oapi.wo.list.data.query.get，显式 QPD_001，getCount(true)，空条件和排序。未访问其他业务操作。

### 请求与耗时

A 为同实例主测，B 为主测关闭后单独复核第二页和越界页。C、D 为后续 String 对照和字段定义精确核对，开启 getSchema(true)。均串行。每个独立进程仅一个 Registry、Client、Gateway 和池。总计 13 次，12 次成功，无写入。成功均 HTTP 200、execution 0、ItemStatus NOT_APPLICABLE。耗时为 Gateway 调用总时间，未单独测 DTO 解析或响应字节数。超时行没有取得响应或精确总耗时。

| 序号 | 页 / 页长 | 行数 | cnt | 毫秒 | correlationId |
|---|---|---:|---:|---:|---|
| A1 | 1 / 20 | 20 | 66145 | 3189.96 | e8590801-29be-452e-9d2f-7d81b17ff6bf |
| A2 | 1 / 20 | 20 | 66145 | 124.42 | 11c7458e-dcd3-4e3c-86e5-a828e63fccc5 |
| A3 | 1 / 20 | 20 | 66145 | 67.74 | d49f3e83-2f22-4c89-ab4c-6d1a229ac47b |
| A4 | 1 / 20 | 20 | 66145 | 106.99 | b9139ebf-3c3a-4c1e-a39a-cca0dea1a256 |
| A5 | 1 / 20 | 20 | 66145 | 99.72 | d48f819d-32dd-492e-b556-66f9c0ec4397 |
| A6 | 1 / 20 | 20 | 66145 | 87.85 | eb098f59-404e-4c13-915c-3eb82fa7e563 |
| A7 | 1 / 20 | 20 | 66145 | 243.04 | 7284b98d-3401-40be-9230-26726119ff96 |
| A8 | 1 / 5 | 5 | 66145 | 188.74 | 5303d826-a2b6-4a91-aa72-8fc3bfc5320a |
| A9 | 2 / 20 | 20 | 缺失 | 293.61 | 9b420564-99fc-41f8-8051-b5cae7ff8ab4 |
| B1 | 2 / 20 | 20 | 缺失 | 140.60 | d687010d-42f2-4bb7-b439-750d6eef9957 |
| B2 | 3309 / 20 | 未知 | 未知 | 读取超时 | 4806aab5-2271-47d2-bba7-90c5c43906da |
| C1 | 1 / 20 | 20 | 66145 | 195.11 | 89b49299-8ad9-414c-b519-c26e29ae8a89 |
| D1 | 1 / 1 | 1 | 66145 | 164.23 | 67dee42b-530a-4fff-9307-8e8ebdeda756 |

首次 3189.96 ms，预热 124.42 ms。正式 A3–A7 最小 67.74、最大 243.04、平均 121.07、中位数 99.72 ms，平均 20 行。重复首页七次内容一致，第二页内容不同。两次第二页均缺 cnt，出现整数扩展 DCMS_ROWNUM。未见 page_no、page_size 元数据。首页总数 66145，按 20 行计算末页为 3308。越界页发生 SocketTimeoutException，SDK 分类 TIMEOUT / UNKNOWN，未重试，不能判空。首次和越界耗时的原因无法归属网络、服务端或 SDK。

A 中逐次比对 Client、Gateway 和池身份，9 次均为同一连接池条目。每次成功后可用 1、借出 0、等待 0。各会话关闭后缓存、可用、借出和等待全部归零，超时调度器关闭。补测使用单独会话，未在超时后重放同一请求。

### JsonNode 与 String

> 本节记录隐藏列精简前的 JAR 实测。后续已从工单 Query DTO 移除下表 33 个 JsonNode 属性和另 28 个隐藏属性，表中的 getter 仅供追溯。当前模型保留 70 个属性。隐藏列若返回，使用 getSource().get(alias) 读取。调整后的验证为离线及回环测试。

共 206 行次，包含重复页。每行核对全部 131 个 getter 和原始行，61 列缺失。33 个直接声明的 JsonNode 都在原始 QueryProjectContainer.dcxml 中标记 Visible=False。逐项核对提取结果一致，31 个未显式声明 DataType，plan_picking_date 标 Date，process_instance_id 标 Guid。管理页面显示 String 的字段未提供具体清单，不能从缺少 DataType 推定 String 或认定提取错误。

两次打开 getSchema(true)，实际元数据键为 fields，均有 70 项。D 按 field_name 忽略大小写精确匹配，49 个 String 均对应 Java String，10 个 DateTime 和 1 个 Guid 对应字符串，4 个 Boolean 和 6 个 Decimal 对应 Boolean 和 BigDecimal。33 个 JsonNode 均不在这 70 项中。C、D 使用临时 Java String 字段按同一 Alias 映射，21 行 × 33 全部为 Java null，作为对照的 doc_no 有 21 个可读字符串。现有样本无法验证这 33 列有值时的真实类型。没有改 SDK 类型。

下表前 33 项均位于 rows[]，无嵌套业务 DTO。缺失时原始对象 get(alias) 为 Java null，生成 getter 使用 path，返回 MissingNode。未单独序列化 MissingNode，整行序列化保留键缺失。实际存在的节点和整行经 ObjectMapper 写出再 readTree 比较，未发现结构、数值或节点类型差异。

| Java 字段 | Alias | JSON / NodeType | 缺失 / 显式 null | 读取 | 整行回写 |
|---|---|---|---:|---|---|
| outputType | output_type | 无键 / MISSING | 206 / 0 | getOutputType() | 仍缺失 |
| woProductInfoItemNo | wo_product_info_item_no | 无键 / MISSING | 206 / 0 | getWoProductInfoItemNo() | 仍缺失 |
| woProductInfoItemName | wo_product_info_item_name | 无键 / MISSING | 206 / 0 | getWoProductInfoItemName() | 仍缺失 |
| woProductInfoItemSpec | wo_product_info_item_spec | 无键 / MISSING | 206 / 0 | getWoProductInfoItemSpec() | 仍缺失 |
| woProductInfoItemFeatureNo | wo_product_info_item_feature_no | 无键 / MISSING | 206 / 0 | getWoProductInfoItemFeatureNo() | 仍缺失 |
| woProductInfoItemFeatureSpec | wo_product_info_item_feature_spec | 无键 / MISSING | 206 / 0 | getWoProductInfoItemFeatureSpec() | 仍缺失 |
| woProductInfoUnitNo | wo_product_info_unit_no | 无键 / MISSING | 206 / 0 | getWoProductInfoUnitNo() | 仍缺失 |
| woProductInfoUnitName | wo_product_info_unit_name | 无键 / MISSING | 206 / 0 | getWoProductInfoUnitName() | 仍缺失 |
| woProductInfoRemark | wo_product_info_remark | 无键 / MISSING | 206 / 0 | getWoProductInfoRemark() | 仍缺失 |
| demandSource | demand_source | 无键 / MISSING | 206 / 0 | getDemandSource() | 仍缺失 |
| woDemandInfoRemark | wo_demand_info_remark | 无键 / MISSING | 206 / 0 | getWoDemandInfoRemark() | 仍缺失 |
| woDetailItemNo | wo_detail_item_no | 无键 / MISSING | 206 / 0 | getWoDetailItemNo() | 仍缺失 |
| woDetailItemName | wo_detail_item_name | 无键 / MISSING | 206 / 0 | getWoDetailItemName() | 仍缺失 |
| woDetailItemSpec | wo_detail_item_spec | 无键 / MISSING | 206 / 0 | getWoDetailItemSpec() | 仍缺失 |
| woDetailItemFeatureSpec | wo_detail_item_feature_spec | 无键 / MISSING | 206 / 0 | getWoDetailItemFeatureSpec() | 仍缺失 |
| woDetailItemFeatureNo | wo_detail_item_feature_no | 无键 / MISSING | 206 / 0 | getWoDetailItemFeatureNo() | 仍缺失 |
| woDetailUnitNo | wo_detail_unit_no | 无键 / MISSING | 206 / 0 | getWoDetailUnitNo() | 仍缺失 |
| woDetailUnitName | wo_detail_unit_name | 无键 / MISSING | 206 / 0 | getWoDetailUnitName() | 仍缺失 |
| planPickingDate | plan_picking_date | 无键 / MISSING | 206 / 0 | getPlanPickingDate() | 仍缺失 |
| operationNo | operation_no | 无键 / MISSING | 206 / 0 | getOperationNo() | 仍缺失 |
| operationName | operation_name | 无键 / MISSING | 206 / 0 | getOperationName() | 仍缺失 |
| warehouseNo | warehouse_no | 无键 / MISSING | 206 / 0 | getWarehouseNo() | 仍缺失 |
| warehouseName | warehouse_name | 无键 / MISSING | 206 / 0 | getWarehouseName() | 仍缺失 |
| storageSpacesNo | storage_spaces_no | 无键 / MISSING | 206 / 0 | getStorageSpacesNo() | 仍缺失 |
| storageSpacesName | storage_spaces_name | 无键 / MISSING | 206 / 0 | getStorageSpacesName() | 仍缺失 |
| lotNo | lot_no | 无键 / MISSING | 206 / 0 | getLotNo() | 仍缺失 |
| lotDescription | lot_description | 无键 / MISSING | 206 / 0 | getLotDescription() | 仍缺失 |
| replacedMode | replaced_mode | 无键 / MISSING | 206 / 0 | getReplacedMode() | 仍缺失 |
| feedingMode | feeding_mode | 无键 / MISSING | 206 / 0 | getFeedingMode() | 仍缺失 |
| woDetailRemark | wo_detail_remark | 无键 / MISSING | 206 / 0 | getWoDetailRemark() | 仍缺失 |
| demandNo | demand_no | 无键 / MISSING | 206 / 0 | getDemandNo() | 仍缺失 |
| apsDocNo | aps_doc_no | 无键 / MISSING | 206 / 0 | getApsDocNo() | 仍缺失 |
| processInstanceId | process_instance_id | 无键 / MISSING | 206 / 0 | getProcessInstanceId() | 仍缺失 |
| E10ObservedRecord.source | 整行 | 对象 / OBJECT | 0 / 0 | getSource() | 一致 |
| E10BusinessResponse.metadata | parameter 去 rows | 对象 / OBJECT | 0 / 0 | getMetadata() | 元数据往返一致 |
| 总数访问器 | cnt | 整数 / NUMBER 或 MISSING | 2 / 0，按 12 次成功计 | getCnt() | 一致 |
| 动态列定义 | fields | 数组 / ARRAY | 10 / 0，按 12 次成功计 | getMetadata().get("fields") | 一致 |
| 动态行字段 | DCMS_ROWNUM | 整数 / NUMBER | 第二页观察 40 行次 | getSource().get("DCMS_ROWNUM") | 一致 |

**SYNTHETIC** 逐个字段补测缺失、显式 null、对象、数组、字符串、整数、高精度小数和布尔，共 264 组。JsonNode 均保持语义。独立 String 模型可接字符串、数字和布尔，但后两类会转成文本。对象和数组均被拒绝，显式 null 映射为 Java null。字符串形式的 JSON 仍是字符串。

先判断 isMissingNode 和 isNull。对象按字段取值，数组迭代，文本用 textValue，布尔用 booleanValue，数字按类型使用 bigIntegerValue 或 decimalValue。对象或数组调用 asText() 会得到空串，完整 JSON 使用 toString() 或 ObjectMapper。无需增加访问器。

### 验收结论

| 项目 | 结论 |
|---|---|
| 真实网络 / SDK 初始化及生命周期 | GO |
| 工单 Query 常规页 / Request 映射 | GO |
| 已返回字段的 Response 映射 / JsonNode 缺失与动态字段处理 | GO |
| 33 个隐藏字段实际值可读 / 统一换为 String | NO-GO，当前响应没有这些键 |
| 越界空页 | NO-GO，未取得成功空结果 |
| 性能 | 常规小页可用，首次偏慢，越界页存在超时异常，缺少长期基线 |
| KTG-MES | 可开始接入，保存首页总数并限制翻页。仓储验证按[验收清单](e10-lifecycle.md)另行授权 |
