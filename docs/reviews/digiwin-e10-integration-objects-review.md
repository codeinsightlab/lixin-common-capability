# IntegrationObjects OAPI 定义包分析

日期：2026-10-17。范围：用户要求先停止新增实现，分析并将定义包按需解析到项目。**本报告阶段不修改Java实现、不继续ERP调用。** 前一阶段尚未完成的MO DTO增量保留，不能把本次资料导入当作其验收。

## 1. 结论

压缩包包含丰富的请求/响应定义，应作为接口定义的主来源。现有CSV/JSON是它的摘要；运行响应用于补充实际表示和环境差异。主来源入口：[docs/contracts/digiwin-e10](../contracts/digiwin-e10/README.md)。

确认范围：

- 2658个DCXML，全部可解析；未压缩总量43,665,794字节。
- 18个OAPI分组、1022个唯一服务名，与根目录catalog完全一致；逐项比对操作、中文描述和顶层参数name/alias/default，差异为0。
- 211个逻辑服务类型；208个同名类型目录。OAPI_MO的11个类型均有目录。
- 包内有Request/Response配置、字段白名单、交换Alias、业务键定位器、Query列、实体/集合关系、部分DataType/DbType/MaxLength和公式。
- 未发现包含std_data文本的文件，没有发现完整HTTP JSON请求/成功失败报文样例。定义可以还原业务字段契约，但不能当作运行抓包。

原文件来自用户Downloads/IntegrationObjects.zip，已原样保存到项目source目录。SHA-256：`7fe9dad5000e86c7a9323760a5bc0b7a27a74aa382a6c78e07c9de913c5573e8`。部分容器标注ProductVersion=6.0.0、FileVersion=6.0.0.16/6.0.0.18，不据此断定当前服务器部署版本。

## 2. 各文件负责什么

| 包内文件 | 可以确认的内容 | 不能单独推定的内容 |
| --- | --- | --- |
| OAPI_MO/StdRestfulInfoContainer.dcxml | TypeKey、MethodName、ServiceNameAlias、顶层参数Name/Alias/DefaultValue；共68个MO操作 | 完整datas/data_keys内部结构、认证身份、所有响应JSON表示 |
| 各类型/DataExchangeProjectContainer.dcxml | Read/Create/Delete/Confirm等项目；每层Request/Response字段；Property→Alias映射；DataLocator业务键；子项Path | 字段白名单中的每项是否必填；所有外部键如何经过运行框架绑定 |
| 各类型/QueryProjectContainer.dcxml | QPD_001等查询项目，列Alias/Path/DisplayName/DataType/Visible | 所有列一定同时返回、运行框架增加的sys_MainId等字段 |
| 各类型/MetadataContainer.dcxml | 实体、BaseTypeName、属性、CollectionProperty及ItemDataEntityTypeName，部分DbType | 未随包提供的基础实体类型及服务器校验逻辑 |
| 各类型/ShareDataContainer.dcxml | 模型、关系、引用与路径，可辅助串联嵌套字段 | 真实单据数据、执行成功、完整业务规则 |
| FunctionPackage/IntegrationResource等 | 模块和服务配置、程序集引用 | 被引用DLL的业务实现源码 |

只读解析了XML及字符串配置，没有执行公式/脚本、加载程序集或导入任何ERP配置。

## 3. 工单Create与Read的明确证据

以下来自 `IntegrationObjects/OAPI_MO_MO/DataExchangeProjectContainer.dcxml`：

- `Projects/DataExchangeProject[Id=Create_0001]`：根Request声明27个字段，根Response声明DOC_NO。
- 根PropertyMappings将DOC_NO映射为doc_no，MO_D映射为wo_detail，MO_PRODUCT映射为wo_product_info，MO_DEMAND映射为wo_demand_info。
- Create项目还有Path=MO_D/MO_PRODUCT/MO_DEMAND的子项，Request分别声明18/6/9个字段，能还原明细层级与交换别名。
- Read_0001根Response声明71个属性，另有需求、产出、单身等Response子项。
- Read/Delete/Confirm根Request引用BusinessKeyLocator，定位器Properties为内部DOC_NO。这里的内部键与交换Alias需要区分，不直接把任一层的名称推广成所有操作的HTTP键。

Create根Request交换别名为：

```text
extract_mode, om_site_id, doc_type_no, doc_date, item_no, item_feature_no,
bom_version, bom_date, production_department_no, is_emergency, op_control,
process_no, production_control_department_no, production_control_no,
plan_qty, plan_start_date, plan_complete_date, picking_by_op_seq, plot_no,
stock_in_warehouse_no, project_no, stock_in_application,
workstation_source_type_key, workstation_no, remark, upper_level_wo_no,
mother_wo_no
```

这是配置字段集合，**不是27项全部必填的声明**。Create根的DOC_NO定位器配置也不能被解读为创建时必须由调用方传DOC_NO。

## 4. 业务键存在复合情况

用户先前确认的DOC_NO单据键不能推广到整个MO域。包中根BusinessKeyLocator存在如下配置；右侧是同一交换映射中的Alias，不等同于已经验证的data_keys报文：

| 类型 | 内部业务定位字段 | 交换映射Alias | 涉及的项目边界 |
| --- | --- | --- | --- |
| OAPI_MO_MO_CHANGE | MO_ID_DOC_NO, CHANGE_VERSION | doc_no, change_version | Read、Delete、Confirm等项目引用该定位器 |
| OAPI_MO_SF_DATA_COLLECT | SF_DATA_COLLECT_DATE, WORK_CENTER_ID_WORK_CENTER_CODE, Owner_Org_PLANT_PLANT_CODE, SF_DATA_PATTERN_ID_DATA_PATTERN_CODE, TIMES | collection_date, workstation_no, om_site_id, template_no, collect_times | Read、Delete、Confirm等 |
| OAPI_MO_MFG_QC_RESULT | 来源入库申请单号、来源序号两项内部属性 | stock_in_no, seq | Read、Delete、Confirm等 |
| OAPI_MO_MO_SPLIT | MO_ID_DOC_NO, SPLIT_SEQ | wo_no, split_seq | 当前只有Query/Read，没有审核删除入口 |

其余7类根定位器为DOC_NO。实际外部绑定还需结合项目和运行验证；此结论不足以把此前Read失败直接归因为大小写或缺某个参数。

## 5. 已发现现有DTO差异

### 5.1 单条样本不能收窄Decimal

先前观察工单Query第一行时，以下JSON值呈整数形式，生成器据此用了BigInteger；Query列定义均明确为Decimal：

```text
wo_batch_qty
stock_in_application_qty
stock_in_qty
scrap_qty
damage_qty
```

这是需要修正的证据：Query DTO应保留小数能力，不能因为某次返回0就把Decimal收窄为整数。当前保留的Java增量仍待后续修正；本阶段未改实现。已有合成测试通过不能证明符合DCXML类型契约。

### 5.2 Query列与运行字段可以交叉核对

本次6类真实Query的字段集合，均精确等于各自配置中Visible不为False的列Alias，再加运行时sys_MainId：

| 类型 | Query配置全部列 | 本次运行字段 | 类型显式DataType的列 |
| --- | ---: | ---: | ---: |
| MO | 130 | 70 | 50 |
| MO_CHANGE | 120 | 53 | 44 |
| MO_RECEIPT | 73 | 29 | 31 |
| ISSUE_RECEIPT | 94 | 34 | 21 |
| MO_RECEIPT_REQUISTION | 91 | 31 | 37 |
| MO_SPLIT | 69 | 56 | 22 |

这是这6次查询的交叉证据，不推广成所有版本的固定输出规则。其余5类本次空rows，但包中已有Query列定义，不必再依赖有业务记录才能分析字段。

Date类型在JSON中可能表示为字符串；数据交换失败中plan_qty也曾是字符串。应按具体操作的wire表示处理，不能把所有DataType直接转成同一种Java字段。

## 6. 7个创建接口不必再手工收集全部字段名

包中7个Create_0001项目都有请求/响应配置，根Response也并非都只有doc_no：

| 类型 | 根Request声明字段数 | 根Response交换Alias |
| --- | ---: | --- |
| MO | 27 | doc_no |
| MO_CHANGE | 22 | doc_no, change_version |
| MO_RECEIPT | 9 | doc_no |
| ISSUE_RECEIPT | 10 | doc_no |
| ISSUE_RECEIPT_REQ | 9 | doc_no |
| SF_DATA_COLLECT | 2 | collection_date, workstation_no, om_site_id, template_no, collect_times |
| MFG_QC_RESULT | 2 | om_site_id, stock_in_no, seq |

应先从包内整理字段、Alias和明细层级。用户后续主要补充现成的真实成功/失败报文、必填业务规则、环境版本差异即可，不必重复手工抄录包中已有字段。未执行任何Create获取样例。

## 7. 完整性边界

- 本包覆盖当前catalog全部1022服务，但三个逻辑类型没有同名独立目录：OAPI_AP_EXP_PAYABLE_DOC、OAPI_BPM_GP_SIGN_INFO、OAPI_CP_MDS；其服务索引存在，完整独立模型尚不能从同名目录读取。
- MO基础实体BaseTypeName=MO，但包内没有Name=MO的基础DataEntityType定义；部分类型需从未随包导出的基础模型/服务器程序集补证。
- MO定义中找到DataType/DbType/MaxLength，没有完整的统一required/nullable约束。字段白名单、业务键与必填规则必须分别处理。
- 未发现完整std_data JSON样例，公共HTTP信封/鉴权和执行/逐项错误语义仍需结合既有成功响应、Client证据与官方运行框架。
- 导出配置版本与部署环境是否一致、服务权限、业务校验、默认项目的运行行为、写入幂等及实际类型表示未由本次静态解析证明。

## 8. 已导入项目的内容与按需使用

新增：

- `docs/contracts/digiwin-e10/source/IntegrationObjects.zip`：原文件，不改变字节。
- `index.json`：18分组/211类型索引，标记独立目录缺失。
- `groups/*.json`：全部18组服务/顶层参数定义。
- `contracts/OAPI_MO_*.json`：11个MO类型的完整默认语言定义及Query/Exchange/Metadata摘要。
- 资料入口README，解释读取顺序、Alias层次、白名单/必填区别及未解析项。
- `scripts/import-e10-integration-objects.py`：Python标准库离线导入、只读查看和重复性检查；不执行公式、不生成Java、不发HTTP。

工具示例：

```bash
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show exchange --operation Read
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show query
python3 scripts/import-e10-integration-objects.py --group OAPI_MO --check
```

其他分组暂未完整展开，可按需生成单类型或分组。1324个本地化文件仍完整保留在原ZIP，可通过member入口读取。

README、E10 Skill及AGENTS第17节已同步资料主来源和离线工具边界；没有把资料脚本描述成Java运行时DCXML能力。现有Java生成器尚未切换为此资料驱动，不能声称实现已经按包校正。

## 9. 验证与本轮影响

- 原包哈希与项目副本一致；2658个XML均可解析。
- 1022个服务及操作/描述/顶层参数逐项比对catalog，差异0。
- 导入器`--group OAPI_MO --check`通过；按需Create视图核对根请求27字段、响应doc_no通过。
- 全部11份规范化类型JSON可读；只读摘要不写项目文件。
- 额外核对Query的stock_in_qty=Decimal、Create根27项/4层、Read定位器与未声明Properties的区别、三处缺独立目录标记；按需读取前后文件时间戳一致。`git diff --check`通过。
- 本资料阶段不再执行Maven或ERP请求。用户叫停新增实现之前已启动的模块回归完成，145/145；它只验证此前Java增量，不是本包契约验收，也不是本资料阶段新增的测试结果。
- 当前阶段只新增参考资料、脚本和文档；前阶段Java/测试等未提交改动全部保留，未回滚、提交、推送或修改ktg-mes。

**结论：资料导入可用，后续实现必须先按DCXML重新核对。现有MO DTO已知5个Decimal差异，尚不能宣称全域契约完成。** 下一步应先形成逐操作契约差异，再决定Java修正；暂不继续生成业务代码或访问ERP。

## 10. 2026-10-17 后续实现状态

用户随后授权“执行生成mo”。基于本次资料完成MO的11类Query及57个交换操作契约生成，5个工单数量字段已改为BigDecimal；本报告前文“尚未修正”是资料审查时点状态。复合定位键、两条缺少Alias的采集明细路径、响应Alias尾随空格、目标ERP版本与真实写入仍未验收。实现文件、API兼容性、离线验证及边界见[Gateway实现报告第10节](digiwin-e10-oapi-gateway-implementation.md#10-2026-10-17-追加按integrationobjects生成oapi_mo)。本次实现没有新增ERP调用。
