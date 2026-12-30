---
name: erp-document-generation
description: 通过 E10 SDK 离线契约、项目 JSON 和 Java 单据定义生成或复核兼容工程的标准 ERP 单据源码。适用于 inspect、init、预览、持续生成和一次生成。
---

# E10 ERP 单据生成

先读[公共工具说明](../../README.md)和目标项目约束。只处理原生 SDK 单据。项目已有接口保持原调用链。业务记录、库存锁定、跨单据编排、未知结果恢复和无确定 SDK 映射的操作由项目正常编码。禁止生成业务专用脚本、未实现的 DB/CUSTOM 占位入口或 OAPI 失败切换来源。

启用 groupByOapi 并省略 documents 时，使用 list 查看注解单据。新单据首次 inspect 或 init 指定 `--code 编码 --source 分组 对象 [模块]`。公共能力可通过 capabilities 引用同目录 JSON 文件。控件、能力键与 itemSource 按[公共查询声明表](../../README.md#公共查询)核对。新单据按 OAPI 模块命名权限，例如 `erp:oapi_im:issue:add`，保留已有声明的权限。

## 从契约开始

在已配好 SDK 和输出路径的工程，单据只需 `code`、`group`、`object`。模块默认 erp。init 从 Read 单字符串键推导身份及降序，启用可绑定的标准操作。用 inspect 查询完整路径及类型。缺少可靠身份、复合键、未绑定类型须独立处理，不能填猜测值。完整定义仍用 SDK 的 Schema，init 代填必要成员。

- `fields={}` 按 Query、Read、Create、Update 分别投影列表、详情和编辑字段。不自动生成搜索、选择器、程序号或业务必填。字符串默认普通文本，数值用数字，LocalDate 用日期，布尔编辑使用选择。SDK 的 default.String 不能证明日期语义。
- 非空 fields 默认保持显式字段范围。若要保留契约投影再只覆盖个别字段，在显式 `documents[]` 对应项增加 `"contractFields": true`，以 area 和 path 替换整条字段声明或追加搜索，例如 `@Field(area="search", path="doc_no", label="单号", type="input", operator="like")`。OAPI like 为前缀匹配，传普通文本 W，生成 W%，不要自行拼通配符。布局、Picker、required 和默认值按需配置。`@Op.requiredInputs` 可省略，填写时按 SDK 输入路径检查映射，不代替运行时校验。
- 每个操作的页面只取契约首个一级明细。其余一级集合在基础 Java 投影保留为 SDK 强类型列表，嵌套读集合仅后端映射，嵌套写入不自动展开。检查 WARNING，尤其要核对读写集合语义。控件、导入或能力暂缺时可先用 `--side backend`，随后单独验收前端。
- `site=""` 时不推断工厂、采购域或公司。Business.scopeKey 在 ERP 调用前校验访问并返回非空范围键，scopeFilters 返回真实非空限制条件，checkReadScope 校验原单，before 方法落实写权限、组织赋值和业务必填。骨架默认拒绝。不要相信客户端提交的组织字段。保留显式 site 的既有约束。宿主决定菜单、按钮、角色和业务规则，前端通过 configure 增强。生成通过不代表可开放访问。
- `init -o "$out"` 只写隔离根下的 definitions。后续沿用同一个 -o，目录存在时优先读取该目录。正式接入时人工核对声明并按目标工程重新预览，禁止覆盖现有声明。

## AI 如何选择生成范围

先看改动影响哪些产物，直接选最小范围。项目已提供的配置、目录和单据编码由 AI 读取，无需用户逐次提供。

|任务|执行方式|
|---|---|
|新单据|先 inspect，再 init 定义，核实注解、权限和契约后首次生成两端|
|单据布局、交互、选择器显示或回填声明|只生成 frontend。只改共享运行时组件且生成内容不变时直接测试组件|
|Controller、Service、请求映射|只生成 backend。涉及前端请求形状时一起生成 frontend|
|公共模板升级|按模板影响端批量处理实际消费者|
|共享字段、权限、SDK 或契约变化|对照 DTO、页面及 API，影响两端或无法确定时预览 both|
|Business.java、business.js|直接人工或 AI 维护。用对应端 validate 检查依赖，无需重新生成|

```sh
tool="$E10_CODEGEN_HOME/codegen"
config=ktg-mes/src/main/java/com/ktg/mes/erp/generated/project.json
"$tool" list -c "$config"
# 新定义示例，仅在获得新增定义授权后执行 init
"$tool" inspect -c "$config" --code MyIssue --source OAPI_IM TRANSACTION_DOC wm
"$tool" init -c "$config" --code MyIssue --source OAPI_IM TRANSACTION_DOC wm
# 已有定义，先隔离验证
for action in validate preview generate check; do
  "$tool" "$action" -c "$config" --side frontend --code ArrivalAudit --code ReturnAudit -o target/erp-preview || break
done
"$tool" generate -c "$config" --side backend --code Issue -o target/erp-preview
"$tool" check -c "$config" --side backend --code Issue -o target/erp-preview
"$tool" generate -c "$config" --code Issue --skip-business -o target/erp-preview
```

首次生成按单据、按端判断。目标已有人工文件直接校验。Java 定义与对应 Java 产物同目录时，全新隔离目录优先复制工程已有的人工扩展。外置定义不按同名编码借用宿主扩展，可预置人工文件。已有目标不覆盖。该端既没有清单记录也没有自动产物时才允许创建缺少的骨架。使用 `--skip-business` 禁止创建骨架。前端须提供导出 configure 的 business.js，后端写操作或业务范围须提供可编译的 Business.java，标准只读后端可以不需要它。Query 缺少范围字段时必须在开放访问前人工实现 scopeFilters。缺少依赖会在写入前报错。

日常生成不渲染已有 Business 模板，不替人工补方法。所需文件缺失时从版本库恢复或手工补齐，再校验。新增操作后按签名提示补方法，删除操作后原人工代码留待审查。仅改骨架模板不影响已初始化项目。

分端检查只覆盖所选端。旧清单首次生成升级，另一端保留历史。ONCE 只用 both。init 支持 -o。命令参数见公共 README。

## 生成前核对

1. 设置 `E10_CODEGEN_HOME` 为公共工具目录，激活安装 requirements.txt 的 Python 环境。设置 `E10_M2` 为本机 Maven 仓库目录，确认 `java`、`javac` 可用，推荐 JDK 8。后续检查已有前端扩展还需 Node.js。仅使用可信的配置、模板、定义与已授权工程根目录。
2. 参考[独立配置](../../examples/independent/project.json)。单据定义统一导入 `import com.lixin.capability.digiwin.e10.annotation.Schema.*;`。注解由 SDK JAR 提供，不在项目内复制 Schema.java。确认 sdk.version、jar、sha256、classpath 及配套索引与项目一致。不得为通过校验任意替换版本或摘要。核对 backend 和 frontend 根、独立包路径、组件和请求工具、模板覆盖以及维护模式。相对根路径按 JSON 所在目录解析。
3. 在 documents 指定 group、object、code，module 选填。配置可用短对象名，Java 定义使用 inspect 返回的完整 type。先选定业务对象与每个操作。inspect 复核 Gateway、方法、Request、Response、序列化字段、子集合、类型及未绑定警告。新定义才执行 init，已有定义直接编辑。新定义可直接生成，无需先补齐业务配置。

## 可复现的新单据离线演练

以下在独立示例副本增加 InventoryView，避免触碰已有定义与目标工程。示例使用 OAPI_IM 交易单据的 doc_no，生成 SDK 标准读写入口，默认拒绝访问。以 POSIX shell 执行，并先设置上述环境变量。

```sh
set -eu
tool="$E10_CODEGEN_HOME/codegen"
work="$(mktemp -d)"
work="$(cd "$work" && pwd -P)"
cp -R "$E10_CODEGEN_HOME/examples/independent" "$work/demo"
cd "$work/demo"
python3 - <<'PY'
import json
from pathlib import Path
p = Path('project.json')
cfg = json.loads(p.read_text())
cfg['documents'] = [dict(code='InventoryView', group='OAPI_IM', object='TRANSACTION_DOC')]
p.write_text(json.dumps(cfg, indent=2))
PY
"$tool" inspect -c project.json --code InventoryView > "$work/inspect.json"
"$tool" init -c project.json --code InventoryView -o "$work/output"
for action in validate preview generate check; do
  "$tool" "$action" -c project.json --code InventoryView -o "$work/output"
done
find "$work/output/InventoryView" -type f
```

检查 Java 包、权限、Business 默认拒绝访问、单号和明细投影、前端调用路径及生成清单。例子只验证生成与编译，独立工程中的支持类和组件为离线夹具。演练后离开临时目录，核对并清理本次新建的 `$work`，不要删除已有项目目录。

## 实际工程操作

- 调查业务身份、组织和工厂隔离、稳定排序、单别、权限、字段名称与业务含义。按操作独立核实字段。默认 String 只表明 SDK 当前类型，不能推断日期、精度或必填。填写 Document、Op、Field、Picker。确认表头、明细、查询条件、日期范围、展示格式、回填、行键和分页。
- 支持的候选操作为 query、read、create、update、confirm、disConfirm、delete、void 和可选的本地打印 print。create 和 update 共存时分别用 editHeader/editLine 和 updateHeader/updateLine，修改身份只读。void 核对 SDK voidOperation。print 单独授权并复用 read，指定 templateName、可选 detailField，检查项目打印适配及模板，不登记为 SDK 写入。定义必须有 query 和 read，及各自独立权限。标准读要求唯一身份可校验。已确认的写入参数优先使用 @Op.requiredInputs，已有 JSON writeContracts 不得与同操作注解重复，核实必填参数及防越权条件。缺少授权时保留拒绝逻辑。不能用空扩展代替业务保障。@Op.source 保持 SDK，@Op.hook 留空。旧 source=DB、CUSTOM、implementation=BUSINESS 或 hook 仅用于迁移诊断，交回业务层，保留已有人工实现。
- 列表通过 Query 参数限定授权范围、已配置的单别及搜索条件，直接映射返回行。详情和打印直接 Read，原单写入前只读一次详情核对身份与归属。requiredInputs 用于生成期检查映射，额外业务校验由 Business 按需实现。
- 只引用目标项目已验证并登记的能力。按需确认员工、仓库、物料、库存、字典、单位的实际接口、权限、过滤范围、行键和回填。确认目标 UI 的 List 和 Document 契约。工程差异优先使用配置或 templates 覆盖，不写新生成器。
- 先在同一隔离目录按上面四条命令执行。检查隔离结果后，要写入授权工程时去掉 `-o` 重跑 validate、preview、generate、check。省略 `--code` 会处理全部定义。隔离目录与实际工程有各自清单，正式写入前必须单独预览。不要手工复制覆盖冲突文件。
- REGENERATE 按清单保护自动文件。修改定义后重跑，人工扩展 Business.java 和前端 business.js 保留。缺少方法时在人工文件补签名或修正 import 后重试。ONCE 首次生成后全部归人工，切换至 ONCE 时保留源码，禁止直接改回覆盖。新参考代码用未使用的隔离目录生成。
- 按受影响端验收重复生成、Java 8 编译或目标前端类型检查和构建、浏览器交互、真实权限与范围检查。写操作只在隔离模拟或本地回环测试。真实 ERP 验收需要单独授权，报告生成结果、失败项、人工归属及未验证事项。生成成功不代表生产可用。

当列表缺少工厂编码、详情有已核实的工厂编码时，可仅在 query 的 @Op 设置 implementation="BUSINESS_SCOPE"。site 指向详情工厂编码。可配合新增、删除、审撤、作废与打印。未固定 kind 时，可在新增表头显式声明 doc_type_no，业务要求必填时再登记 requiredInputs。工厂仍由服务端赋值。Business.scopeFilters 默认按声明的工厂字段过滤。Query 无此字段时须提供实际的工厂条件映射，避免生成无范围的查询。详情和审撤前仍按单号及当前工厂编码核验 SDK 详情。禁止把营运域当作工厂。

### 标准操作缺失

定义中的 @Op 决定生成范围。SDK 未提供已声明的标准操作时，保留独立权限、前端入口、API、Controller 和 Service。Service 直接抛出明确的 OAPI 缺失异常，不调用 ERP 或 Business。缺失的新增和修改直接调用报错入口，不生成虚构编辑字段。缺少详情时阻断依赖原单核验的操作。打印复用详情。未知操作、契约未绑定、SDK 和索引不一致仍阻止生成。SDK 补齐后重新核对写入契约及字段，再生成并验收。

打印操作沿用独立权限，templateName 可省略，默认使用单据标题。打印传入配置后的 list.detail，按 headerFields 和 detailColumns 及原顺序渲染已授权记录。生成的编辑保存请求设置 erpSave，接入方应把明确拒绝标记为 saveStatus=failed，其他不确定异常保留 unknown 并核对原单。

单选字段按公共能力 displayField 取名称，与 valueField 编码组合展示。通过 @Picker.fill 将名称映射到详情字段可用于回显，未映射时名称只保留在选择控件中。请求标记 erpDocument，宿主拦截器已提示的异常可用 erpNotified 标识。

审核、撤审成功后调用 `refresh({ operation: key, deferList: true })` 回读当前详情，关闭时合并刷新一次列表。只查看或仅操作失败不触发列表刷新。删除成功用 close({ skipList: true })，由删除操作刷新列表。

编辑操作可在 @Op 配置 lineTools={"bom","workOrder","stock"}，按需启用 BOM、工单选料和直接分配库存。quantityField 指定数字明细字段，warehouseField 可选，指定限用仓库表头字段。均使用前端模型名。需要库存来源的行内 itemSelector 和支持 picking 的 Document，权限及查询由项目提供。

品号字段统一使用 type="itemSelector"，通过 @Picker(source="material") 查物料，或 source="stock" 查库存。两者都用 fill 配置回填，库存必须保留库存行身份。自定义数据源需在能力登记中声明 itemSource。
