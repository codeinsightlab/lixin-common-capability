# E10 接口定义和工单只读验收

2026-12-24，基于 `fba6b3d`。范围为全部归档定义和 KTG-MES dev 工单 Query、Read。没有调用写接口，没有采集管理页面、生产环境或其他业务对象的运行报文。此报告只保存结构、类型和计数。

## 修复后复验

定位键已改按 DCXML Alias 生成。重新打包后，使用 KTG-MES dev 配置执行一次工单 Query 和一次 MoGateway.read，返回一条记录，单号与 Query 一致。以下 28 次及原有失败结论均属于修复前的历史数据。其他操作未进行真实调用。

## 修复前的接入阻塞

**修复前 MoGateway.read 在 dev 无法按已知有效单号读取工单。** [MoReadRequest](../../lixin-common-capability-digiwin-e10/src/main/java/com/lixin/capability/digiwin/e10/request/mo/MoReadRequest.java) 发送 `DOC_NO`。5 次均收到 HTTP 200 且业务失败。后 4 次核实错误为“未找到对应的数据”，首次只统计了错误结构。

[工单 DCXML 归档](../contracts/digiwin-e10/contracts/OAPI_MO_MO.json) 的 Read_0001 根定位器使用 BusinessKeyLocator，内部属性 DOC_NO，交换 Alias 为 doc_no。[生成器 exchange_nodes](../../scripts/e10_contracts.py) 对定位器直接取 property，忽略已解析的 exchangeAlias。

保持服务 `e10.oapi.wo.details.data.read.get`、项目 Read_0001、单据和数组结构相同，3 组同单对照全部表现一致。大写键走现有 Gateway，失败。小写键通过同一 Registry.execute 调用，成功且返回单号逐一匹配。另有 13 次小写键成功。以下只展示参数结构，值为占位符。

```json
{"dataExchangeProjectID":"Read_0001","data_keys":[{"doc_no":"<本次 Query 返回的单号>"}]}
```

16 次成功项均通过 MoReadResponseData.from 解析。现有强类型 Read 入口仍未通过。建议先修正工单 Read 的键并增加报文断言，重新走 Gateway 验收。不要自动换键重试，也不要把结果推广至 Confirm、Delete、复合键或其他对象。

## 21,225 个 JsonNode 的来源

按生成清单中的字段出现次数统计，Query 仅计可见列，交换方向只计标量。覆盖 18 组、211 类型、1,022 个服务，其中 208 个类型仍有 JsonNode。重复出现在不同操作的字段分别计数。

| 范围 | 数量 | 原始定义和生成规则 |
|---|---:|---|
| Query | 4,522 | 无 DataType。3,213 列路径含点，1,001 列为单段路径，308 列无直接 PropertyValue.Path |
| Query | 9 | 仅声明 Auto |
| Request | 1,164 | 找到实体属性，只有名称、别名及说明，未匹配可用类型 |
| Request | 888 | 未找到属性，877 项所在实体引用基类，11 项无法定位目标实体 |
| Request | 122 | 已知 Boolean，生成器保留未核实的请求表示。118 项来自 Query，3 项同时有临时表定义，1 项仅有临时表定义 |
| Response | 6,628 | 找到实体属性，只有名称、别名及说明，未匹配可用类型 |
| Response | 7,890 | 未找到属性，7,863 项所在实体引用基类，27 项无法定位目标实体 |
| Response | 2 | OAPI_PO_PURCHASE_ISSUE、OAPI_PO_PURCHASE_RETURN 的 Read 根属性 PIECES 关联 Query 仅得到 Auto |

### 原始资料核对

- [原始 ZIP](../contracts/digiwin-e10/source/IntegrationObjects.zip) SHA-256 为 `7fe9dad5000e86c7a9323760a5bc0b7a27a74aa382a6c78e07c9de913c5573e8`。直接扫描默认语言 XML。23,208 个 PropertyMapping 子节点名仅见 Id、Property、Description、Alias。交换容器内未找到名称含 Type 的元素。本地化文件也未找到 DataType、DbType 或 PropertyMapping 元素。
- 归档全部查询项目有 9,141 列未写 DataType，58 列为 Auto。这个口径包括隐藏列及非默认项目。生成器已识别 42 个小写 string。剩余 4,531 个可见 JsonNode 中未发现被漏读的显式具体 DataType。
- [类型解析器](../../scripts/e10_field_types.py) 按实体、子路径和属性匹配。剩余请求和响应中分别有 564、7,656 个字段能匹配同名 Query Alias，却匹配不到相同属性路径。只按别名套类型会跨越不同实体或明细层次。基类引用也不能直接证明字段一定继承自该类。
- 当前材料能证明服务端 Query 另有运行时类型信息。管理页面具体调用哪个接口尚未核实。建议优先按对象、项目、别名归档 Query 的 fields，再单独核对交换方向的路径与样本。

### 逐组统计

| 分组 | Query | Request | Response |
|---|---:|---:|---:|
| OAPI_AM | 204 | 100 | 602 |
| OAPI_AP | 296 | 146 | 1526 |
| OAPI_AR | 160 | 35 | 794 |
| OAPI_BM | 94 | 62 | 318 |
| OAPI_BPM | 6 | 0 | 0 |
| OAPI_CMS | 692 | 187 | 774 |
| OAPI_CNNM | 76 | 37 | 196 |
| OAPI_CP | 32 | 13 | 210 |
| OAPI_CST | 69 | 14 | 174 |
| OAPI_EP | 62 | 0 | 107 |
| OAPI_EQT | 168 | 0 | 965 |
| OAPI_GL | 63 | 19 | 109 |
| OAPI_IM | 927 | 358 | 2131 |
| OAPI_MO | 110 | 132 | 632 |
| OAPI_PO | 555 | 412 | 2332 |
| OAPI_QM | 190 | 0 | 610 |
| OAPI_SD | 676 | 508 | 2369 |
| OAPI_SF | 151 | 151 | 671 |
| 合计 | 4,531 | 2,174 | 14,520 |

## dev 工单实测

使用 KTG-MES application-dev.yml 的 oapi.YWMS，确认主机和端口与 prod 不同。Java 8 直接加载模块 target 的 JAR，SHA-256 为 `e1e4e284bd5aadc5d28da97bed1abc12ddc86ef96224ad85e1cefc92d9730ef8`。四轮串行探测，每轮复用同一个 Registry，结束时关闭。共 28 次请求，7 次 Query、5 次现有 Read、16 次交换别名 Read。

Query 使用 QPD_001，页长 20，页码 1、2、3、4、5、51、501，开启 getCount 和 getSchema。第 1、2 页所在轮次留存的最后一份非空 fields 有 70 列，后续轮次未取得非空 fields。SDK 可见列与这 70 列完全匹配。49 个 String、10 个 DateTime、1 个 Guid 映射为 String，6 个 Decimal 映射为 BigDecimal，4 个 Boolean 映射为 Boolean。50 个依赖样本的列里有 49 个原定义没写 DataType，另一个为扩展列 sys_MainId。61 个隐藏列在行与已取得的 schema 中都未出现。另有 120 行带动态列 DCMS_ROWNUM。

| 节点 | 样本行数 | 每行定义字段 | 缺键次数 | 显式 null | 空字符串 | 空数组 |
|---|---:|---:|---:|---:|---:|---:|
| Query | 140 | 70 | 0 | 0 | 2180 | 0 |
| Read | 16 | 74 | 0 | 0 | 276 | 12 |
| wo_demand_info | 4 | 12 | 0 | 0 | 12 | 0 |
| wo_product_info | 25 | 20 | 0 | 0 | 82 | 0 |
| wo_detail | 16 | 37 | 0 | 0 | 196 | 0 |

Read 的根包含 71 个标量、3 个数组。wo_demand_info 有 12 个空数组和 4 个非空数组。wo_detail、wo_product_info 每次均非空。样本中没有额外的 Read 字段。数量列同时出现整数和小数，不能按某一页的整数值缩窄类型。

### Read 的全部 JsonNode

30 个字段都出现过，均为 JSON 字符串。19 个观察到非空文本，11 个只观察到空串。空串无法证明有值时的数据类型。下表按路径分开统计。

| 节点 | 字段 | 非空字符串 | 空字符串 |
|---|---|---:|---:|
| Read | demand_no | 4 | 12 |
| Read | source_type_key | 16 | 0 |
| Read | om_site_id | 16 | 0 |
| Read | plant_name | 16 | 0 |
| Read | workstation_no | 16 | 0 |
| Read | workstation_name | 16 | 0 |
| Read | process_item_no | 0 | 16 |
| Read | process_item_feature_no | 0 | 16 |
| wo_demand_info | customer_no | 0 | 4 |
| wo_demand_info | customer_name | 0 | 4 |
| wo_product_info | item_name | 25 | 0 |
| wo_product_info | item_spec | 18 | 7 |
| wo_product_info | item_feature_no | 0 | 25 |
| wo_product_info | item_feature_spec | 0 | 25 |
| wo_product_info | unit_no | 25 | 0 |
| wo_product_info | unit_name | 25 | 0 |
| wo_detail | item_name | 16 | 0 |
| wo_detail | item_spec | 16 | 0 |
| wo_detail | item_feature_no | 0 | 16 |
| wo_detail | item_feature_spec | 0 | 16 |
| wo_detail | unit_no | 16 | 0 |
| wo_detail | unit_name | 16 | 0 |
| wo_detail | operation_name | 0 | 16 |
| wo_detail | warehouse_name | 16 | 0 |
| wo_detail | storage_spaces_no | 16 | 0 |
| wo_detail | storage_spaces_name | 16 | 0 |
| wo_detail | lot_description | 0 | 16 |
| wo_detail | upper_level_item_name | 4 | 12 |
| wo_detail | upper_level_item_spec | 4 | 12 |
| wo_detail | upper_level_item_feature_spec | 0 | 16 |

### 逐字段核对

数字按 JSON 表示区分整数与小数，非空数组计为 ARRAY，空数组计为 []。Query 的服务端类型来自 fields，Read 未使用 Query 类型替代自身定义。

#### Query

| 字段 | Java | Query 服务端类型 | 实测类型与次数 |
|---|---|---|---|
| doc_type_name | `String` | String | STRING 140 |
| doc_no | `String` | String | STRING 140 |
| workstation_source_type_key | `String` | String | STRING 140 |
| is_emergency | `Boolean` | Boolean | BOOLEAN 140 |
| doc_date | `String` | DateTime | STRING 140 |
| item_no | `String` | String | STRING 140 |
| item_name | `String` | String | STRING 140 |
| item_spec | `String` | String | STRING 140 |
| item_feature_no | `String` | String | EMPTY 140 |
| item_feature_spec | `String` | String | EMPTY 140 |
| bom_version | `String` | String | STRING 140 |
| bom_date | `String` | DateTime | STRING 140 |
| status | `String` | String | STRING 140 |
| is_wo_batch | `Boolean` | Boolean | BOOLEAN 140 |
| plan_qty | `BigDecimal` | Decimal | DECIMAL 140 |
| stock_in_application_qty | `BigDecimal` | Decimal | DECIMAL 19、INTEGER 121 |
| stock_in_qty | `BigDecimal` | Decimal | DECIMAL 31、INTEGER 109 |
| scrap_qty | `BigDecimal` | Decimal | INTEGER 140 |
| damage_qty | `BigDecimal` | Decimal | INTEGER 140 |
| wo_batch_qty | `BigDecimal` | Decimal | INTEGER 140 |
| workstation_name | `String` | String | STRING 140 |
| production_department_name | `String` | String | EMPTY 20、STRING 120 |
| op_control | `String` | String | STRING 140 |
| process_name | `String` | String | EMPTY 140 |
| stock_in_application | `Boolean` | Boolean | BOOLEAN 140 |
| plan_start_date | `String` | DateTime | STRING 140 |
| plan_complete_date | `String` | DateTime | STRING 140 |
| actual_start_date | `String` | DateTime | STRING 140 |
| actual_complete_date | `String` | DateTime | STRING 140 |
| plan_no | `String` | String | EMPTY 120、STRING 20 |
| source_wo_no | `String` | String | EMPTY 140 |
| upper_level_wo_no | `String` | String | STRING 140 |
| mother_wo_no | `String` | String | STRING 140 |
| production_control_department_name | `String` | String | EMPTY 70、STRING 70 |
| production_control_name | `String` | String | EMPTY 40、STRING 100 |
| remark | `String` | String | EMPTY 140 |
| approve_status | `String` | String | STRING 140 |
| picking_by_op_seq | `Boolean` | Boolean | BOOLEAN 140 |
| project_no | `String` | String | EMPTY 140 |
| project_name | `String` | String | EMPTY 140 |
| om_site_id | `String` | String | STRING 140 |
| plant_name | `String` | String | STRING 140 |
| workstation_no | `String` | String | STRING 140 |
| production_control_no | `String` | String | EMPTY 40、STRING 100 |
| doc_type_no | `String` | String | STRING 140 |
| unit_no | `String` | String | STRING 140 |
| unit_name | `String` | String | STRING 140 |
| process_no | `String` | String | EMPTY 140 |
| production_control_department_no | `String` | String | EMPTY 70、STRING 70 |
| production_department_no | `String` | String | EMPTY 20、STRING 120 |
| stock_in_warehouse_no | `String` | String | STRING 140 |
| stock_in_warehouse_name | `String` | String | STRING 140 |
| plot_no | `String` | String | EMPTY 140 |
| teamwork_no | `String` | String | EMPTY 140 |
| teamwork_name | `String` | String | EMPTY 140 |
| create_date | `String` | DateTime | STRING 140 |
| last_modify_date | `String` | DateTime | STRING 140 |
| modify_date | `String` | DateTime | STRING 140 |
| create_user_name | `String` | String | STRING 140 |
| last_modify_user_name | `String` | String | STRING 140 |
| modify_user_name | `String` | String | STRING 140 |
| approver_no | `String` | String | STRING 140 |
| approver_name | `String` | String | STRING 140 |
| approve_date | `String` | DateTime | STRING 140 |
| create_user_no | `String` | String | STRING 140 |
| last_modify_user_no | `String` | String | STRING 140 |
| modify_user_no | `String` | String | STRING 140 |
| plan_lot_no | `String` | String | EMPTY 120、STRING 20 |
| process_item_no | `String` | String | EMPTY 140 |
| sys_MainId | `String` | Guid | STRING 140 |

#### Read

| 字段 | Java | Query 服务端类型 | 实测类型与次数 |
|---|---|---|---|
| doc_no | `String` | — | STRING 16 |
| doc_date | `String` | — | STRING 16 |
| item_name | `String` | — | STRING 16 |
| item_spec | `String` | — | STRING 16 |
| bom_version | `String` | — | STRING 16 |
| bom_date | `String` | — | STRING 16 |
| is_emergency | `Boolean` | — | BOOLEAN 16 |
| status | `String` | — | STRING 16 |
| is_wo_batch | `Boolean` | — | BOOLEAN 16 |
| plan_qty | `BigDecimal` | — | DECIMAL 16 |
| stock_in_application_qty | `BigDecimal` | — | DECIMAL 4、INTEGER 12 |
| stock_in_qty | `BigDecimal` | — | DECIMAL 5、INTEGER 11 |
| scrap_qty | `BigDecimal` | — | INTEGER 16 |
| damage_qty | `BigDecimal` | — | INTEGER 16 |
| plan_start_date | `String` | — | STRING 16 |
| plan_complete_date | `String` | — | STRING 16 |
| actual_start_date | `String` | — | STRING 16 |
| actual_complete_date | `String` | — | STRING 16 |
| plan_lot_no | `String` | — | EMPTY 12、STRING 4 |
| remark | `String` | — | EMPTY 16 |
| wo_batch_qty | `BigDecimal` | — | INTEGER 16 |
| stock_in_application | `Boolean` | — | BOOLEAN 16 |
| demand_no | `JsonNode` | — | EMPTY 12、STRING 4 |
| op_control | `String` | — | STRING 16 |
| picking_by_op_seq | `Boolean` | — | BOOLEAN 16 |
| source_type_key | `JsonNode` | — | STRING 16 |
| om_site_id | `JsonNode` | — | STRING 16 |
| plant_name | `JsonNode` | — | STRING 16 |
| doc_type_no | `String` | — | STRING 16 |
| doc_type_name | `String` | — | STRING 16 |
| item_feature_no | `String` | — | EMPTY 16 |
| item_feature_spec | `String` | — | EMPTY 16 |
| item_no | `String` | — | STRING 16 |
| unit_no | `String` | — | STRING 16 |
| unit_name | `String` | — | STRING 16 |
| process_no | `String` | — | EMPTY 16 |
| process_name | `String` | — | EMPTY 16 |
| production_control_no | `String` | — | EMPTY 8、STRING 8 |
| production_control_name | `String` | — | EMPTY 8、STRING 8 |
| production_control_department_no | `String` | — | EMPTY 10、STRING 6 |
| production_control_department_name | `String` | — | EMPTY 10、STRING 6 |
| workstation_source_type_key | `String` | — | STRING 16 |
| workstation_no | `JsonNode` | — | STRING 16 |
| workstation_name | `JsonNode` | — | STRING 16 |
| production_department_no | `String` | — | EMPTY 4、STRING 12 |
| production_department_name | `String` | — | EMPTY 4、STRING 12 |
| source_wo_no | `String` | — | EMPTY 16 |
| upper_level_wo_no | `String` | — | STRING 16 |
| mother_wo_no | `String` | — | STRING 16 |
| project_no | `String` | — | EMPTY 16 |
| project_name | `String` | — | EMPTY 16 |
| approve_status | `String` | — | STRING 16 |
| stock_in_warehouse_no | `String` | — | STRING 16 |
| stock_in_warehouse_name | `String` | — | STRING 16 |
| plot_no | `String` | — | EMPTY 16 |
| teamwork_no | `String` | — | EMPTY 16 |
| teamwork_name | `String` | — | EMPTY 16 |
| approver_no | `String` | — | STRING 16 |
| approver_name | `String` | — | STRING 16 |
| approve_date | `String` | — | STRING 16 |
| create_user_no | `String` | — | STRING 16 |
| create_user_name | `String` | — | STRING 16 |
| create_date | `String` | — | STRING 16 |
| last_modify_user_no | `String` | — | STRING 16 |
| last_modify_user_name | `String` | — | STRING 16 |
| last_modify_date | `String` | — | STRING 16 |
| modify_user_no | `String` | — | STRING 16 |
| modify_user_name | `String` | — | STRING 16 |
| modify_date | `String` | — | STRING 16 |
| process_item_no | `JsonNode` | — | EMPTY 16 |
| process_item_feature_no | `JsonNode` | — | EMPTY 16 |
| wo_detail | `List<MoReadResponseDataMoD>` | — | ARRAY 16 |
| wo_demand_info | `List<MoReadResponseDataMoDemand>` | — | ARRAY 4、[] 12 |
| wo_product_info | `List<MoReadResponseDataMoProduct>` | — | ARRAY 16 |

#### wo_demand_info

| 字段 | Java | Query 服务端类型 | 实测类型与次数 |
|---|---|---|---|
| seq | `BigInteger` | — | INTEGER 4 |
| demand_qty | `BigDecimal` | — | DECIMAL 4 |
| remark | `String` | — | STRING 4 |
| is_lock | `Boolean` | — | BOOLEAN 4 |
| aps_doc_no | `String` | — | EMPTY 4 |
| demand_source | `String` | — | STRING 4 |
| demand_doc_no | `String` | — | STRING 4 |
| demand_seq | `BigInteger` | — | INTEGER 4 |
| demand_sub_seq | `BigInteger` | — | INTEGER 4 |
| demand_distribution_list_seq | `BigInteger` | — | INTEGER 4 |
| customer_no | `JsonNode` | — | EMPTY 4 |
| customer_name | `JsonNode` | — | EMPTY 4 |

#### wo_product_info

| 字段 | Java | Query 服务端类型 | 实测类型与次数 |
|---|---|---|---|
| seq | `BigInteger` | — | INTEGER 25 |
| item_no | `String` | — | STRING 25 |
| item_name | `JsonNode` | — | STRING 25 |
| item_spec | `JsonNode` | — | EMPTY 7、STRING 18 |
| output_type | `String` | — | STRING 25 |
| plan_qty | `BigDecimal` | — | DECIMAL 8、INTEGER 17 |
| stock_in_application_qty | `BigDecimal` | — | DECIMAL 4、INTEGER 21 |
| stock_in_qty | `BigDecimal` | — | DECIMAL 22、INTEGER 3 |
| remark | `String` | — | EMPTY 25 |
| scrap_qty | `BigDecimal` | — | INTEGER 25 |
| damage_qty | `BigDecimal` | — | INTEGER 25 |
| plan_output_second_qty | `BigDecimal` | — | INTEGER 25 |
| stock_in_application_second_qty | `BigDecimal` | — | INTEGER 25 |
| stock_in_second_qty | `BigDecimal` | — | INTEGER 25 |
| scrap_second_qty | `BigDecimal` | — | INTEGER 25 |
| damage_second_qty | `BigDecimal` | — | INTEGER 25 |
| item_feature_no | `JsonNode` | — | EMPTY 25 |
| item_feature_spec | `JsonNode` | — | EMPTY 25 |
| unit_no | `JsonNode` | — | STRING 25 |
| unit_name | `JsonNode` | — | STRING 25 |

#### wo_detail

| 字段 | Java | Query 服务端类型 | 实测类型与次数 |
|---|---|---|---|
| seq | `BigInteger` | — | INTEGER 16 |
| item_name | `JsonNode` | — | STRING 16 |
| item_spec | `JsonNode` | — | STRING 16 |
| replaced_mode | `String` | — | STRING 16 |
| plan_qty | `BigDecimal` | — | DECIMAL 16 |
| required_qty | `BigDecimal` | — | DECIMAL 16 |
| picking_qty | `BigDecimal` | — | DECIMAL 13、INTEGER 3 |
| feeding_mode | `String` | — | STRING 16 |
| plan_picking_date | `String` | — | STRING 16 |
| remark | `String` | — | EMPTY 16 |
| over_picking_rate | `BigDecimal` | — | INTEGER 16 |
| lack_picking_rate | `BigDecimal` | — | INTEGER 16 |
| required_second_qty | `BigDecimal` | — | INTEGER 16 |
| picking_second_qty | `BigDecimal` | — | INTEGER 16 |
| application_qty | `BigDecimal` | — | INTEGER 16 |
| application_second_qty | `BigDecimal` | — | INTEGER 16 |
| least_required_qty | `BigDecimal` | — | DECIMAL 16 |
| item_no | `String` | — | STRING 16 |
| item_feature_no | `JsonNode` | — | EMPTY 16 |
| item_feature_spec | `JsonNode` | — | EMPTY 16 |
| unit_no | `JsonNode` | — | STRING 16 |
| unit_name | `JsonNode` | — | STRING 16 |
| operation_no | `String` | — | EMPTY 16 |
| operation_name | `JsonNode` | — | EMPTY 16 |
| warehouse_no | `String` | — | STRING 16 |
| warehouse_name | `JsonNode` | — | STRING 16 |
| storage_spaces_no | `JsonNode` | — | STRING 16 |
| storage_spaces_name | `JsonNode` | — | STRING 16 |
| lot_no | `String` | — | EMPTY 16 |
| lot_description | `JsonNode` | — | EMPTY 16 |
| replaced_qty | `BigDecimal` | — | DECIMAL 16 |
| upper_level_item_no | `String` | — | EMPTY 12、STRING 4 |
| upper_level_item_name | `JsonNode` | — | EMPTY 12、STRING 4 |
| upper_level_item_spec | `JsonNode` | — | EMPTY 12、STRING 4 |
| upper_level_item_feature_no | `String` | — | EMPTY 16 |
| upper_level_item_feature_spec | `JsonNode` | — | EMPTY 16 |
| subop_no | `String` | — | EMPTY 16 |
