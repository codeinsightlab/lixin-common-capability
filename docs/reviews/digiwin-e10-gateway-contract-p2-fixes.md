# 鼎捷 E10 Gateway 契约 P2 / P3 修复记录

阶段性收尾（2026-10-17）：当前暂停进一步开发和协议研究；8项已转为`DEFERRED / CONTRACT_UNVERIFIED`，不改变既有调用能力。最新状态、Known Limitations、验证及恢复条件见[阶段性收尾报告](digiwin-e10-stage-closeout.md)。以下内容保留为历史证据。

日期：2026-10-17。源包SHA-256：`7fe9dad5000e86c7a9323760a5bc0b7a27a74aa382a6c78e07c9de913c5573e8`。起始HEAD：`e71670b`；已跟踪工作树开始干净，保留本地被忽略的7份既有生成工具/输入资料，不执行提交、推送、发布或ERP调用。

## 1. 结论与证据修正

**NO-GO：8个操作的真实输入绑定尚未闭合，不能宣称全量Gateway契约修复完成。**

完成README旧API修正、JAR文档编译检查、P3确定性恢复，并修复生成器/清单对额外Request.Properties的静默丢失：现在逐项保留源属性、交换Alias及未知JSON路径，显式告警。未把未知路径猜成可发送字段，未更改既有请求/响应公开API或实际服务路由。

上一轮只读审查证明的是“项目声明属性没有进入生成契约”，尚不能证明这些属性应直接放入外部data_keys。此次按用户要求进一步读取服务索引与Server.FunctionPackage.dcxml后，修正该证据边界：包内只给出.NET服务/处理器程序集类型引用，没有实现或这8项的官方报文。不得仅凭Request方向和Properties白名单认定外部可写位置，也不得擅自把10个属性并入定位键。所有8项因此保持未闭合，等待官方绑定说明或测试环境脱敏请求证据；本轮不联调。

## 2. P2-1根因与逐项矩阵

原`exchange_nodes`在key_mode下一律用businessKeyProperties覆盖declaredProperties，清单和生成类型只剩定位键；原合同测试使用相同替换规则，没有独立记录差集。修改后分开保留项目声明、既有定位键及未确认绑定的额外属性，后者写入`unresolvedRequestProperties`，`jsonPath=null`、`reason=WIRE_BINDING_UNCONFIRMED`；组清单发出`REQUEST_PROPERTY_WIRE_BINDING_UNRESOLVED`。Java Key仅增加说明注释，不添加没有位置证据的序列化字段。

以下均为默认项目根Path（空字符串），方向Request；8个服务索引均声明dataKeys/Alias=data_keys及dataExchangeProjectID，没有datas或额外顶层参数。矩阵中data_keys仅表示已确认的服务参数容器，不表示额外属性已经绑定其中。定位键保留现有内部属性拼写，不提升为已联调的外部复合键证明。标量JSON类型与必填性不作推断。

| 操作 | Request.Properties额外声明 → 交换Alias | 保留既有定位键 | 容器及额外属性路径证据 | 状态 |
| --- | --- | --- | --- | --- |
| OAPI_AP_EMP_CLAIM_DOC / ReqConfirm | `REQ_CONFIRM_DATE` → `application_confirm_date` | `Owner_Org_COMPANY_COMPANY_CODE`, `DOC_NO` | `std_data.parameter.data_keys`；额外属性逐项路径未知 | 未闭合 |
| OAPI_AP_EMP_LOAN_DOC / ReqConfirm | `REQ_CONFIRM_DATE` → `application_confirm_date` | `Owner_Org_COMPANY_COMPANY_CODE`, `DOC_NO` | `std_data.parameter.data_keys`；额外属性逐项路径未知 | 未闭合 |
| OAPI_PO_SUPPLIER / ReqApproval | `Owner_Org_SUPPLY_CENTER_SUPPLY_CENTER_CODE` → `om_region_id`<br>`Owner_Org_COMPANY_COMPANY_CODE` → `om_company_id` | `SUPPLIER_CODE` | `std_data.parameter.data_keys`；额外属性逐项路径未知 | 未闭合 |
| OAPI_PO_SUPPLIER_FI / ReqConfirm | `ApproveStatus` → `approve_status` | `Owner_Org_COMPANY_COMPANY_CODE`, `SUPPLIER_ID_SUPPLIER_CODE` | `std_data.parameter.data_keys`；额外属性逐项路径未知 | 未闭合 |
| OAPI_PO_SUPPLIER_PURCHASE / ReqConfirm | `ApproveStatus` → `approve_status` | `SUPPLIER_ID_SUPPLIER_CODE`, `Owner_Org_SUPPLY_CENTER_SUPPLY_CENTER_CODE` | `std_data.parameter.data_keys`；额外属性逐项路径未知 | 未闭合 |
| OAPI_SD_CUSTOMER / ReqApproval | `Owner_Org_SALES_CENTER_SALES_CENTER_CODE` → `om_region_id`<br>`Owner_Org_COMPANY_COMPANY_CODE` → `om_company_id` | `CUSTOMER_CODE`, `BP_CLUSTER_ID_BP_CLUSTER_CODE` | `std_data.parameter.data_keys`；额外属性逐项路径未知 | 未闭合 |
| OAPI_SD_CUSTOMER_FI / ReqConfirm | `ApproveStatus` → `approve_status` | `Owner_Org_COMPANY_COMPANY_CODE`, `CUSTOMER_ID_CUSTOMER_CODE` | `std_data.parameter.data_keys`；额外属性逐项路径未知 | 未闭合 |
| OAPI_SD_CUSTOMER_SALES / ReqConfirm | `ApproveStatus` → `approve_status` | `CUSTOMER_ID_CUSTOMER_CODE`, `Owner_Org_SALES_CENTER_SALES_CENTER_CODE` | `std_data.parameter.data_keys`；额外属性逐项路径未知 | 未闭合 |

证据成员：`IntegrationObjects/{OAPI_AP,OAPI_PO,OAPI_SD}/StdRestfulInfoContainer.dcxml` 的TypeKey/MethodName/Parameters；各类型的`DataExchangeProjectContainer.dcxml`中`Projects/DataExchangeProject[Id=ReqConfirm_0001或ReqApproval_0001]/Items/DataExchangeProjectItem/Request/Request`、`DataExchangeInfos/DataExchangeInfo/DataLocators`及PropertyMappings；同类型`Server.FunctionPackage.dcxml`仅提供AssemblyQualifiedName引用。没有执行公式、程序集或业务请求。

## 3. 独立合同测试与横向检查

新增`everyKeyOperationPreservesProjectPropertiesAndExplicitlyMarksEightUnclosedBindings`：直接解析原ZIP，按原服务参数识别键值操作并读取默认项目；分别提取Request.Properties、DataLocator.Properties和PropertyMapping，不调用Python生成器函数。检查所有709个有项目定义的键值操作，独立比较额外声明差集、已有键及Alias、jsonPath未知标记；冻结8操作/10属性回归集合。序列化类型化Key并断言准确的data_keys容器及无额外datas/顶层字段，嵌套路径仍由既有全量803合同及快照测试覆盖。

旧清单没有unresolvedRequestProperties，新增差集断言会失败；此测试防止原来的声明静默丢失，但不证明未知字段位置已闭合。已有定位字段之外没有发现第9个同根因操作。独立属性检查不把所有Request.Properties当必填，不复制响应字段作为输入，不执行真实写入。

## 4. P2-2文档与编译检查

README原示例残留已删除的operationResponse.isHttpSuccess()，与直接成功DTO/异常契约冲突。E10章节5个Java代码块全部改为完整类；Skill3段Java示例也改为完整类。正常调用直接getRows/getRecords；显式部分成功提取在异常处理路径中使用E10OperationResult，诊断提取失败附加为suppressed后继续抛原调用异常，不替换原分类。全部示例只在明确调用方法时才发HTTP，检查工具仅编译。

新增`scripts/check-e10-doc-examples.py`：要求真正Java8 javac，使用当前模块打包JAR和runtime依赖JAR，拒绝target/classes目录类路径；自动提取README E10章节及整个Skill的全部Java代码块，逐段编译。`--self-test`额外证明旧isHttpSuccess例子编译失败。只使用临时输出目录，无需运行示例、Spring或ERP。

## 5. P3根因及生成影响

三份资产Gateway源码与模板的Java token一致，差异为手工格式化/注释展开；源ZIP、CSV、JSON一致，无生成非确定性证据。重新按现有模板生成恢复格式，不忽略文件、不关闭检查、不改路由/签名。比对生成前后文件，仅8份Contract注释、3份资产Gateway格式和全量manifest发生预期变化；其余生成文件内容不变。

额外发现原.gitignore把scripts目录整体忽略，7份生成器/清单输入未跟踪。改为精确白名单，仅开放这些复现必需文件及新文档编译脚本；保留其他脚本忽略规则，不自动git add。生成资料不含真实身份或ERP报文；本轮不发布制品。

## 6. 修改文件清单及兼容性

- `scripts/e10_contracts.py`：保留未闭合声明及告警，不猜wire字段；`scripts/e10-generated-contracts.json`记录8项/10字段及来源Alias。`generate-e10-gateways.py`自身生成模板/检查规则未变。
- 8份生成Contract，仅注释提示未闭合：`contract/ap/EmpClaimDocContract.java`, `contract/ap/EmpLoanDocContract.java`, `contract/po/SupplierContract.java`, `contract/po/SupplierFiContract.java`, `contract/po/SupplierPurchaseContract.java`, `contract/sd/CustomerContract.java`, `contract/sd/CustomerFiContract.java`, `contract/sd/CustomerSalesContract.java`.
- `gateway/am/AssetAdjustGateway.java`、`AssetImpairmentGateway.java`、`AssetRevalueGateway.java`：恢复确定模板格式。
- `E10AllGatewayContractTest.java`：新增独立源定义差集与键值容器合同。
- `README.md`、`skills/digiwin-e10-client-usage-skill.md`：完整可编译示例、未闭合范围、编译检查指令；新增`scripts/check-e10-doc-examples.py`。
- `.gitignore`：精确开放8份工具/资料；本报告记录修复与未闭合证据。既有Gateway实现报告补充指向本次NO-GO的最新验收说明，保留旧阶段时间线。

未修改通用Client、POM、其他能力模块、ktg-mes、Base-MES、数据库或部署配置。公开Java方法/字段及请求路由无变化，不更换data_keys/datas，不新增自动重试、Token或Starter。不能把清单完整性修复当成8个真实业务契约已修复。

## 7. 实际验证

环境：Corretto OpenJDK 1.8.0_504，Maven离线；E10_IT_ENABLED=false、E10_MO_IT_ENABLED=false、WXPUSHER_REAL_TEST=false。所有网络用例仅访问本地回环；没有选择真实IT，没有ERP或实际业务写请求。

| 实际命令/检查 | 本轮结果 |
| --- | --- |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10AllGatewayContractTest test` | 独立合同专项8/8通过 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test` | E10 168/168，零失败/错误/跳过 |
| `mvn -o -q clean test` | reactor 375/375，其中E10 168，零失败/错误/跳过 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am package` | 通过；E10 168项再次通过，仅本地打包，无发布 |
| `python3 scripts/generate-e10-gateways.py --check` | 连续两次均通过；最终额外复查也通过，18组/1022路由一致 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=/private/tmp/e10-runtime-classpath.txt` | 通过；类路径仅运行时依赖JAR，无JUnit或target/classes |
| `python3 scripts/check-e10-doc-examples.py --classpath-file /private/tmp/e10-runtime-classpath.txt --self-test` | 当前打包JAR下README 5段+Skill 3段均由Java8独立编译通过；旧isHttpSuccess示例按预期编译失败；未执行示例 |
| 原遗漏状态变异验证 | 独立Java进程仅在内存移除8个unresolvedRequestProperties，再调用新增ZIP测试，按预期断言失败；不修改磁盘清单、不发HTTP |
| 公开API/路由及生成范围 | 11份生产Java变更去掉注释/格式后的token与起始HEAD一致；8份Contract仅注释、3份Gateway仅格式。其余生成Java文件哈希不变 |
| JAR字节码/回归范围 | 3506个class全部major52；测试核对1022路由、207个Query/15835定义列、803交换操作、709键值操作和8项未闭合声明，保留部分成功/异常完整响应 |
| `git diff --check`及文档链接检查 | 通过 |

本轮没有新增其他同根因操作；并未验证未知属性的真实HTTP位置或业务效果。测试通过仅证明确定部分及未闭合项不会静默消失，不能把NO-GO改成GO。

## 8. 尚未确认与放行条件

需要官方提供这8项的请求绑定说明/处理器实现或脱敏工具请求，确认：额外Properties是外部输入还是处理器内部赋值；若为外部输入，其逐项容器、内部键或交换Alias及值类型。不得凭本地序列化自证。

此外既有3类型/12操作缺少独立定义、13条集合路径缺Alias、复合键外部绑定、MO_RECEIPT尾随空格Alias、自定义项目与目标版本、真实写入均未验收。本轮真实ERP请求0。未闭合前维持NO-GO，收到证据后另轮补生成字段和独立路径断言；不自动推进下一阶段。


## 9. 2026-10-17追加：字段中文含义与访问方法注释补齐

### 根因与来源

用户发现调用处仍只能看到英文Alias。核对Downloads与项目源包SHA-256完全一致，未发现“使用旧ZIP”；根因是生成器只把已解析说明写在private字段声明上，getter/setter仍使用“读取/设置Alias”的通用文字。IDE在方法调用处主要展示方法Javadoc，所以已有中文未显示。另有6处字段出现次数的交换PropertyMapping没有Description，原实现没有关联相同属性路径的Query显示名。

### 修改文件与实际变化

- `scripts/e10_contracts.py`：字段声明及getter/setter共用已知说明；新增严格同类型、相同完整内部Path的Query DisplayName补充规则，只有候选含义唯一才采用，冲突或缺失不猜测。没有修改字段筛选、Alias、类型或请求绑定。
- `scripts/generate-e10-gateways.py`：公共Base请求字段及datas/data_keys访问方法同步现有中文说明。
- 全部207份Query行模型、183份Contract及3份公共请求源文件（共393份生成Java）更新注释。具体生成文件可由本节对应变更及生成清单定位；不手改生成文件，不修改网关或Client逻辑。
- `scripts/e10-generated-contracts.json`补齐6处原空说明：ITEM_LOT Create的remark=备注；SCRAP_DOC Create/Read明细的business_qty=报废明细_业务数量、remark=报废明细_备注；ITEM_SUPPLIER_PRICE Create的tax_included=含税。均来自同类型QueryProjectContainer的完整内部Path，不因Alias不同而猜映射。
- `README.md`与`skills/digiwin-e10-client-usage-skill.md`同步注释来源和“不影响协议”的规则；本报告追加第9节，保留前一阶段证据和NO-GO结论。

### 验证与边界

- 本轮生成清单统计Query 15842、交换请求3432、交换响应21409次字段声明，均有已知说明；这些是字段出现次数，包含不同项目的重复字段，不是独立业务字段数量。
- 393份受影响生产Java文件去掉注释/格式后的token与起始HEAD相同；本轮之前的未提交P2/P3修改均保留，运行时逻辑、公开方法、属性、Alias与类型未变。
- Java8、E10_IT_ENABLED=false、E10_MO_IT_ENABLED=false、WXPUSHER_REAL_TEST=false下，`mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test`通过168/168，零失败/错误/跳过；含1022条路由、原ZIP模型和独立未闭合项合同。
- `python3 scripts/generate-e10-gateways.py --check`、`git diff --check`通过。未为纯注释再新增措辞匹配测试；未重复运行reactor/package，前一节375项等结果保留为前一阶段证据。
- 真实ERP请求0。注释含义得到补齐，不证明8项未闭合JSON绑定已确认，不改变报告原NO-GO状态。
