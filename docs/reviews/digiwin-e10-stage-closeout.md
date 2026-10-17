# 鼎捷 E10 OAPI 阶段性收尾报告

日期：2026-10-17。阶段状态：**暂停进一步开发与协议研究**。本轮只固化已有结论、标记Known Limitations并执行离线回归，不研究新DCXML细节，不尝试修复未知绑定，不访问ERP，不发布JAR或推进下一阶段。

## 1. 已完成能力及证据等级

- 保留Java8独立Client、连接池、显式身份配置、digi-* Header/MD5、唯一std_data.parameter信封、超时/响应大小限制、资源释放及无自动重试/重定向的边界。
- 保留HTTP、execution、item两维业务检查及E10Exception分类/Outcome。成功Gateway直接返回getRows/getRecords；异常和部分成功保留完整parameter、成功/失败项及适用的原始响应。
- 保留18组、211类型、1022个Gateway操作；208个有独立定义的类型对应207份Query行模型和803个交换操作契约。缺少定义的3类型/12操作继续保留JsonNode，不宣称完整业务DTO。
- 保留官方ZIP及离线索引/生成器、DTO和全部测试；保留已知字段/方法中文含义及Alias。所有正常接口保留，没有增加运行时拦截或编译限制。
- **离线证据**仅证明源定义中确定部分的路由、字段、序列化、状态/部分结果、并发与资源行为。历史指定身份下的只读实证见[只读联调报告](digiwin-e10-oapi-live-read-verification.md)，不扩大为其他接口/账套或写入验收。本轮真实ERP请求0。

## 2. 八项延期操作与十个属性完整差异清单

八项操作均采用两个独立元数据字段：`lifecycleStatus=DEFERRED`、`contractStatus=CONTRACT_UNVERIFIED`。已有`unresolvedRequestProperties`、`jsonPath=null`、`reason=WIRE_BINDING_UNCONFIRMED`及原告警/定位键/响应信息保持不变。

这些操作的**类型化请求不完整**。Gateway方法、具体Request和Key的Javadoc同步`DEFERRED / CONTRACT_UNVERIFIED`；仅说明契约状态，不新增异常、Deprecated标记、签名/字段变更或执行拦截，不阻止既有调用。不得把可调用等同于契约已验收。

| 操作 | 属性数 | 尚未确认外部绑定的内部属性 → 交换Alias | 保留既有定位键 | 默认项目 |
| --- | ---: | --- | --- | --- |
| `OAPI_AP_EMP_CLAIM_DOC.ReqConfirm` | 1 | `REQ_CONFIRM_DATE` → `application_confirm_date` | `Owner_Org_COMPANY_COMPANY_CODE`, `DOC_NO` | `ReqConfirm_0001` |
| `OAPI_AP_EMP_LOAN_DOC.ReqConfirm` | 1 | `REQ_CONFIRM_DATE` → `application_confirm_date` | `Owner_Org_COMPANY_COMPANY_CODE`, `DOC_NO` | `ReqConfirm_0001` |
| `OAPI_PO_SUPPLIER.ReqApproval` | 2 | `Owner_Org_SUPPLY_CENTER_SUPPLY_CENTER_CODE` → `om_region_id`<br>`Owner_Org_COMPANY_COMPANY_CODE` → `om_company_id` | `SUPPLIER_CODE` | `ReqApproval_0001` |
| `OAPI_PO_SUPPLIER_FI.ReqConfirm` | 1 | `ApproveStatus` → `approve_status` | `Owner_Org_COMPANY_COMPANY_CODE`, `SUPPLIER_ID_SUPPLIER_CODE` | `ReqConfirm_0001` |
| `OAPI_PO_SUPPLIER_PURCHASE.ReqConfirm` | 1 | `ApproveStatus` → `approve_status` | `SUPPLIER_ID_SUPPLIER_CODE`, `Owner_Org_SUPPLY_CENTER_SUPPLY_CENTER_CODE` | `ReqConfirm_0001` |
| `OAPI_SD_CUSTOMER.ReqApproval` | 2 | `Owner_Org_SALES_CENTER_SALES_CENTER_CODE` → `om_region_id`<br>`Owner_Org_COMPANY_COMPANY_CODE` → `om_company_id` | `CUSTOMER_CODE`, `BP_CLUSTER_ID_BP_CLUSTER_CODE` | `ReqApproval_0001` |
| `OAPI_SD_CUSTOMER_FI.ReqConfirm` | 1 | `ApproveStatus` → `approve_status` | `Owner_Org_COMPANY_COMPANY_CODE`, `CUSTOMER_ID_CUSTOMER_CODE` | `ReqConfirm_0001` |
| `OAPI_SD_CUSTOMER_SALES.ReqConfirm` | 1 | `ApproveStatus` → `approve_status` | `CUSTOMER_ID_CUSTOMER_CODE`, `Owner_Org_SALES_CENTER_SALES_CENTER_CODE` | `ReqConfirm_0001` |

合计8项、10个属性，均为既有项目根Path（空字符串）的Request.Properties与定位字段差集，**不是必填清单**。服务参数容器已知为`std_data.parameter.data_keys`，但额外属性是否由外部输入、用内部键或交换Alias、逐项JSON位置及值类型仍未知；没有把这些属性猜入data_keys或datas，也没有反向复制响应字段。

## 3. 保留的来源证据与已知结论

源包：`docs/contracts/digiwin-e10/source/IntegrationObjects.zip`；SHA-256 `7fe9dad5000e86c7a9323760a5bc0b7a27a74aa382a6c78e07c9de913c5573e8`。本轮不替换、不重新研究源包。

沿用已保存证据：各组`IntegrationObjects/OAPI_AP|OAPI_PO|OAPI_SD/StdRestfulInfoContainer.dcxml`中的TypeKey/MethodName/参数Alias及默认项目；各类型`DataExchangeProjectContainer.dcxml`中对应默认项目根Request.Properties、DataLocator和PropertyMappings；同类型`Server.FunctionPackage.dcxml`只有.NET程序集/处理器类型引用，未包含实际绑定代码或这8项的官方请求报文。此前的逐项分析与证据修正完整保留于[P2/P3报告第2节](digiwin-e10-gateway-contract-p2-fixes.md#2-p2-1根因与逐项矩阵)。

机器可读证据保留于`scripts/e10-generated-contracts.json`各组/types/operations，8项标记可直接检索`DEFERRED`；每条未闭合属性仍含property、exchangeAlias、mappingResolved、description与未知jsonPath，节点保留原内部Path。恢复时从这些差异与来源继续，不重新把同一个缺口当作新发现。

## 4. Known Limitations

1. 上表8项/10属性延期，外部绑定契约未验证；当前类型化Key不表示完整输入，不通过新异常禁止既有调用。
2. OAPI_AP_EXP_PAYABLE_DOC、OAPI_BPM_GP_SIGN_INFO、OAPI_CP_MDS缺少独立定义，共12操作保留通用JSON边界。
3. 13条集合路径缺少父级Alias，继续保留原始JSON，不猜父集合字段；完整清单及来源见[P2/P3报告](digiwin-e10-gateway-contract-p2-fixes.md)和全量生成清单。
4. 复合定位键的部署绑定、MO_RECEIPT尾随空格Alias、自定义项目、目标部署版本及日期/数字/布尔实际表示，仍受既有证据限制。
5. 全网关及真实写入未验收；离线成功不能证明ERP接受或提交。超时/断连仍可能产生副作用，UNKNOWN及部分成功需业务方核对；暂停期间不自动联调或补偿重试。

这些限制不表示其他正常接口被删除或禁用。上一阶段“全量契约修复NO-GO”保留为历史证据；本轮只完成延期与阶段收尾，不将未闭合事项改称已解决。

## 5. 本轮修改文件与兼容性

- `scripts/e10_contracts.py`：对现有未闭合操作输出生命周期/契约状态，生成Request/Key状态说明；不改字段选择或绑定。
- `scripts/generate-e10-gateways.py`：在对应8个Gateway方法Javadoc输出状态说明，保留服务路由与公开签名。
- `scripts/e10-generated-contracts.json`：仅向8个操作追加2个状态字段；完整已有元数据与10项差异保持不变。
- 16份生成Java，仅API文档变化：`contract/ap/EmpClaimDocContract.java`、`gateway/ap/EmpClaimDocGateway.java`; `contract/ap/EmpLoanDocContract.java`、`gateway/ap/EmpLoanDocGateway.java`; `contract/po/SupplierContract.java`、`gateway/po/SupplierGateway.java`; `contract/po/SupplierFiContract.java`、`gateway/po/SupplierFiGateway.java`; `contract/po/SupplierPurchaseContract.java`、`gateway/po/SupplierPurchaseGateway.java`; `contract/sd/CustomerContract.java`、`gateway/sd/CustomerGateway.java`; `contract/sd/CustomerFiContract.java`、`gateway/sd/CustomerFiGateway.java`; `contract/sd/CustomerSalesContract.java`、`gateway/sd/CustomerSalesGateway.java`.
- `E10AllGatewayContractTest.java`：在既有独立ZIP合同中核对8项状态，保留709个键值操作、10属性及准确容器断言。
- `README.md`、`skills/digiwin-e10-client-usage-skill.md`：同步暂停状态、Known Limitations、类型化请求不完整、运行能力不变及恢复前置条件。
- 本报告；既有P2/P3报告、Gateway实现报告追加本次阶段状态入口，保留历史时间线。

未改Client运行时、POM、实际请求字段或响应映射，没有增加业务接口/依赖，没有删除接口、DTO、工具或测试。保留本轮之前所有暂存和未提交修改，不执行git add/commit/reset/push/tag。

## 6. 本轮验证

环境：Corretto OpenJDK 1.8.0_504；Maven离线，E10_IT_ENABLED=false、E10_MO_IT_ENABLED=false、WXPUSHER_REAL_TEST=false。未选择真实IT，E10 HTTP测试仅使用本地回环。

| 命令/检查 | 本轮实际结果 |
| --- | --- |
| `python3 scripts/generate-e10-gateways.py --check` | 两次检查均通过，18组/1022操作，未关闭或忽略任何检查 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test` | E10 168/168通过，零失败/错误/跳过；含新增阶段状态断言 |
| `mvn -o -q clean test` | 全量reactor 375/375，其中E10 168，零失败/错误/跳过 |
| 元数据及API文档核对 | 恰好8项DEFERRED / CONTRACT_UNVERIFIED，共10属性；原有契约内容去掉新增状态字段后与收尾前内容一致；对应Gateway/Request/Key文档均有不完整说明 |
| 运行时与资源保留检查 | 全部生产Java去注释后的token与起始工作区快照一致；仅16份Java的API文档变化；所有原有源文件、DTO、工具、测试保留 |
| `git diff --check`、文档相对链接检查 | 通过 |

模块及全量测试继续核对1022条路由、207个Query模型、803个交换操作以及异常和部分成功保留，阶段标记不改变已有能力。真实ERP请求0，未执行任何实际业务写操作；本轮没有package/deploy/install、制品发布或下一阶段开发。离线验证通过不等于全部真实ERP契约验收。

## 7. 恢复开发所需条件

- 用户明确给出恢复开发/研究的下一阶段指令；此报告与现有工具不构成持续授权。
- 如要解决这8项绑定，需取得官方绑定说明、处理器实现或对应脱敏工具请求，逐项确认是否外部输入、准确JSON路径、键名/交换Alias与值表示，再更新生成器及独立路径合同。现有10项清单是恢复起点，不重复无依据猜测。
- 若要进行真实验证，须另行确认测试环境、账套/服务身份、允许服务、只读/写入边界和请求预算；离线测试或历史授权不能代替该确认。未知写入副作用仍须业务方核对策略。

完成收尾后停止；本轮不开始上述工作。
