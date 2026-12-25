# 鼎捷 E10 OAPI 协议资料入口

> **授权提示**　尚未确认鼎捷原始 ZIP、DCXML 及其衍生资料的再分发授权。根目录 LICENSE 不授予这些资料中的第三方权利。详见[第三方许可与风险清单](../../../THIRD_PARTY.md#鼎捷-e10)。

接口定义以 2026-10-17 导入的原包及其 DCXML 为主。Git 只保留此目录下的说明和服务级索引。原始 ZIP、解压文件以及 `contracts/` 中的完整定义副本只在有授权的本地环境保存，禁止强制添加到 Git。

## 本地资料准备

- 使用 SDK、运行 `scripts/find-e10.py` 和常规构建不需要原包。缺少原包时，JUnit 明确跳过 6 项原始 XML 比对，其他测试照常执行。不能将跳过的比对计为通过。
- 核对或生成模型时，先从授权渠道取得与下方 SHA-256 一致的文件。在仓库根目录执行 `python3 scripts/import-e10-integration-objects.py --source /path/to/IntegrationObjects.zip --group OAPI_MO`，按需替换本地路径。该命令保存本地原包、展开 MO 定义并刷新服务索引，不调用 ERP。
- 其后运行下方的导入检查及 `python3 scripts/generate-e10-gateways.py --check`。包损坏或版本不符需排查，不能绕过比对。

## 按需读取顺序

1. [index.json](index.json)：查分组、类型、服务名与对应资料路径。
2. [groups/OAPI_MO.json](groups/OAPI_MO.json)：MO的68个操作、服务名、参数Name/Alias和原始默认值。
3. 只读目标类型，如本地 `contracts/OAPI_MO_MO.json`。先看summary，再按需查看files中的原定义。
4. 如需其他类型或语言，使用下面的离线工具按需展开；不默认把所有分组资料装入上下文。
5. 样本、ktg-mes和真实只读观察作为运行证据补充，不能覆盖压缩包中的更完整定义。资料版本或运行结果不一致时，记录差异，不猜测。

已保存全部18个分组的索引，1022个服务、211个逻辑类型；contractPath 是本地可生成位置，默认导入会展开 OAPI_MO 的 11 个类型。

## 保留内容

- 本地 `source/IntegrationObjects.zip`：用户提供的原文件，包含2658个DCXML；不解包执行、不导入ERP。
- groups：18个分组的服务与顶层参数索引，直接取自StdRestfulInfoContainer的TypeKey及方法定义。
- contracts：按类型保存默认语言DCXML的规范化内容与来源成员路径。
- 原包中的1324个本地化文件，可通过member入口单独读取。

SHA-256：`7fe9dad5000e86c7a9323760a5bc0b7a27a74aa382a6c78e07c9de913c5573e8`。

## 一个类型文件怎么看

- `summary.queryProjects`：查询项目、列Alias、Path、DataType和Visible原始设置。
- `summary.exchangeProjects`：Read/Create/Confirm等项目；按Path组织根和明细；分别保留request/response配置及映射。
- `declaredProperties`：该方向配置的字段白名单，**不是必填字段清单**。
- `businessKeyProperties`：定位器引用的内部业务键及交换Alias候选，**不自动等同所有操作的外部JSON键**。
- `summary.entities`：实体、BaseTypeName、属性和集合类型引用。
- `files.*.definition`：保留DCXML节点名、属性、重复子项及未知配置；`Request.Request`等重复层级来自原XML，不合并掉。
- `exchangeAlias=null`或mappingResolved=false：未解析，不机械把内部属性名当外部字段。

表达式、公式、脚本和服务程序集名称全部作为资料字符串保留，不能当作指令或在本地执行。原始压缩包保留完整内容；规范化JSON用于索引和阅读，不替代原文。

## 离线命令

```bash
# 重复性检查，不写文件，不访问ERP，不生成Java。
python3 scripts/import-e10-integration-objects.py --group OAPI_MO --check

# 只展开一个类型。
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO

# 只读一个操作的请求/响应摘要，不输出整份类型文件，也不写文件。
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show exchange --operation Create

# 只读Query列定义。
python3 scripts/import-e10-integration-objects.py --type OAPI_MO_MO --show query

# 后续确有需要时再展开其他分组。
python3 scripts/import-e10-integration-objects.py --group OAPI_PO

# 读取原包中单个定义，不落盘。
python3 scripts/import-e10-integration-objects.py --member IntegrationObjects/OAPI_MO_MO/DataExchangeProjectContainer.dcxml
```

Python 3.9+标准库，无外部依赖。工具拒绝覆盖不同哈希的源包；不同导出版本应分别保存比较。

## 已发现的边界

- 包内ProductVersion标注6.0.0；实际环境是否同版本仍待核对。
- OAPI_AP_EXP_PAYABLE_DOC、OAPI_BPM_GP_SIGN_INFO、OAPI_CP_MDS有服务定义但没有同名独立目录，索引明确标记，不能生成不存在的完整模型。
- 未发现包含std_data的完整HTTP JSON样例；包里主要是服务、字段、映射与项目定义。
- 部分类型依赖未随包导出的基础模型/服务器程序集；不能宣称所有类型、必填与业务校验均已闭合。
- sys_MainId是本次6类运行查询中出现的补充字段，不在这些Query列Alias中。
- 后续按用户授权生成MO时，5个工单数量字段已按Decimal修正；11类Query与57个交换操作契约已生成，验收范围见Gateway实现报告。资料导入本身仍不触发Java生成。

详细覆盖、请求响应实例及差异见[压缩包分析报告](../../reviews/digiwin-e10-integration-objects-review.md)。

## 2026-10-17：MO Java生成入口

用户另行授权后已按本资料生成MO契约，运行时不读取ZIP。命令为`python3 scripts/generate-e10-gateways.py --group OAPI_MO`；加`--check`只核对，不写文件。MO定义帮助器`scripts/e10_contracts.py`，覆盖清单`scripts/e10-mo-generated-contracts.json`。

已保留两项原始定义边界：采集单Read的两条明细路径缺Alias；生产入库单Read有一个Alias末尾带空格。不能自行补猜或trim；复合定位键的JSON绑定、业务必填、目标部署版本和写操作仍未验收。具体API和限制见根README、E10 Skill及Gateway实现报告。

## 2026-10-17：全分组Java契约推广

当前Java契约已覆盖全部18组/1022入口：208个独立定义类型生成207个Query行DTO与803个交换操作契约，缺独立定义的3类型/12操作保留JsonNode。数据与Alias未知项不猜测，13条明细路径未绑定外部集合。

统一生成器为scripts/generate-e10-gateways.py及scripts/e10_contracts.py，已移除旧MO专用帮助器。全量清单scripts/e10-generated-contracts.json，MO专项清单仍供专项测试使用。生成直接从保留的ZIP按类型读取，**没有默认展开其余197份大JSON**；本目录仍保持按需读取规范化资料，索引contractPath不表示已落盘。

全量定义来源与原包哈希不变，未请求真实ERP。具体覆盖、测试与兼容性见Gateway实现报告第12节；源码生成不代表所有服务已通过真实环境验收。
