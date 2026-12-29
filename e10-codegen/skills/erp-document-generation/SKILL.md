---
name: erp-document-generation
description: 通过 E10 SDK 离线契约、项目 JSON 和 Java 单据定义生成或复核兼容工程的标准 ERP 单据源码。适用于 inspect、init、预览、持续生成和一次生成。
---

# E10 ERP 单据生成

先读[公共工具说明](../../README.md)和目标项目约束。只处理原生 SDK 单据。项目已有接口保持原调用链。业务记录、库存锁定、跨单据编排、未知结果恢复和无确定 SDK 映射的操作由项目正常编码。禁止生成业务专用脚本、未实现的 DB/CUSTOM 占位入口或 OAPI 失败切换来源。

启用 groupByOapi 并省略 documents 时，使用 list 查看注解单据。新单据首次 inspect 或 init 指定 `--code 编码 --source 分组 对象 模块`。公共能力可通过 capabilities 引用同目录 JSON 文件。控件、能力键与 itemSource 按[公共查询声明表](../../README.md#公共查询)核对。新单据按 OAPI 模块命名权限，例如 `erp:oapi_im:issue:add`，保留已有声明的权限。

## 生成前核对

1. 设置 `E10_CODEGEN_HOME` 为公共工具目录，激活安装 requirements.txt 的 Python 环境。设置 `E10_M2` 为本机 Maven 仓库目录，确认 `java`、`javac` 可用，推荐 JDK 8。后续检查已有前端扩展还需 Node.js。仅使用可信的配置、模板、定义与已授权工程根目录。
2. 参考[独立配置](../../examples/independent/project.json)。单据定义统一导入 `import com.lixin.capability.digiwin.e10.annotation.Schema.*;`。注解由 SDK JAR 提供，不在项目内复制 Schema.java。确认 sdk.version、jar、sha256、classpath 及配套索引与项目一致。不得为通过校验任意替换版本或摘要。核对 backend 和 frontend 根、独立包路径、组件和请求工具、模板覆盖以及维护模式。相对根路径按 JSON 所在目录解析。
3. 在 documents 指定 group、object、code、module。配置可用短对象名，Java 定义使用 inspect 返回的完整 type。先选定业务对象与每个操作。inspect 复核 Gateway、方法、Request、Response、序列化字段、子集合、类型及未绑定警告。新定义才执行 init，已有定义直接编辑。init 写入配置指定的定义文件，不受隔离输出参数影响。

## 可复现的只读新单据演练

以下在独立示例副本增加 InventoryView，避免触碰已有定义与目标工程。示例确认使用 OAPI_IM 交易单据的 doc_no、om_site_id 和只读查询，演练不具备业务授权。以 POSIX shell 执行，并先设置上述环境变量。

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
cfg['documents'] = [dict(code='InventoryView', module='inventory', group='OAPI_IM',
                         object='TRANSACTION_DOC', apiPath='v1/inventory-view',
                         pagePath='reports/inventory-view', permission='reports:inventoryView')]
p.write_text(json.dumps(cfg, indent=2))
PY
"$tool" inspect -c project.json --code InventoryView > "$work/inspect.json"
"$tool" init -c project.json --code InventoryView
cp InventoryView.java "$work/initial.java"
```

审阅生成的候选字段和真实契约，再采用示例中已经核实的只读投影。以下替换只针对刚刚初始化的临时演练文件。

```sh
sed -e 's/Transactions/InventoryView/g' -e 's@reports/transactions@reports/inventory-view@g' \
    -e 's/reports:transactions/reports:inventoryView/g' Transactions.java > InventoryView.java
for action in validate preview generate check; do
  "$tool" "$action" -c project.json --code InventoryView -o "$work/output"
done
find "$work/output/InventoryView" -type f
```

检查 Java 包、权限、工厂读取、单号和明细投影、前端调用路径及生成清单。例子只验证生成与编译，独立工程中的支持类和组件为离线夹具。演练后离开临时目录，核对并清理本次新建的 `$work`，不要删除已有项目目录。

## 实际工程操作

- 调查业务身份、组织和工厂隔离、稳定排序、单别、权限、字段名称与业务含义。按操作独立核实字段。默认 String 只表明 SDK 当前类型，不能推断日期、精度或必填。填写 Document、Op、Field、Picker。确认表头、明细、查询条件、日期范围、展示格式、回填、行键和分页。
- 支持的候选操作为 query、read、create、update、confirm、disConfirm、delete、void 和可选的本地打印 print。create 和 update 共存时分别用 editHeader/editLine 和 updateHeader/updateLine，修改身份只读。void 核对 SDK voidOperation。print 单独授权并复用 read，指定 templateName、可选 detailField，检查项目打印适配及模板，不登记为 SDK 写入。定义必须有 query 和 read，及各自独立权限。标准读要求工厂与唯一身份可校验。已确认的写入参数优先使用 @Op.requiredInputs，已有 JSON writeContracts 不得与同操作注解重复，核实必填参数及防越权条件。空 before 方法只供可选扩展。不能用空扩展代替业务保障。@Op.source 保持 SDK，@Op.hook 留空。旧 source=DB、CUSTOM、implementation=BUSINESS 或 hook 仅用于迁移诊断，交回业务层，保留已有人工实现。
- 列表通过 Query 参数限定工厂、单别及搜索条件，直接映射返回行。详情和打印直接 Read，原单写入前只读一次详情核对身份与归属。requiredInputs 用于生成期检查映射，额外业务校验由 Business 按需实现。
- 只引用目标项目已验证并登记的能力。按需确认员工、仓库、物料、库存、字典、单位的实际接口、权限、过滤范围、行键和回填。确认目标 UI 的 List 和 Document 契约。工程差异优先使用配置或 templates 覆盖，不写新生成器。
- 先在同一隔离目录按上面四条命令执行。检查隔离结果后，要写入授权工程时去掉 `-o` 重跑 validate、preview、generate、check。省略 `--code` 会处理全部定义。隔离目录与实际工程有各自清单，正式写入前必须单独预览。不要手工复制覆盖冲突文件。
- REGENERATE 按清单保护自动文件。修改定义后重跑，人工扩展 Business.java 和前端 business.js 保留。缺少方法时在人工文件补签名或修正 import 后重试。ONCE 首次生成后全部归人工，切换至 ONCE 时保留源码，禁止直接改回覆盖。新参考代码用未使用的隔离目录生成。
- 验收包括重复生成、Java 8 编译、目标前端类型检查和构建、浏览器交互、真实权限与范围检查。写操作只在隔离模拟或本地回环测试。真实 ERP 验收需要单独授权，报告生成结果、失败项、人工归属及未验证事项。生成成功不代表生产可用。

当列表缺少工厂编码、详情有已核实的工厂编码时，可仅在 query 的 @Op 设置 implementation="BUSINESS_SCOPE"。site 指向详情工厂编码。可配合新增、删除、审撤、作废与打印。未固定 kind 时，需在新增表头和 requiredInputs 显式声明必填 doc_type_no 才能输入单别。工厂仍由服务端赋值。Business.scopeFilters 默认按声明的工厂字段过滤。Query 无此字段时须提供实际的工厂条件映射，避免生成无范围的查询。详情和审撤前仍按单号及当前工厂编码核验 SDK 详情。禁止把营运域当作工厂。

### 标准操作缺失

定义中的 @Op 决定生成范围。SDK 未提供已声明的标准操作时，保留独立权限、前端入口、API、Controller 和 Service。Service 直接抛出明确的 OAPI 缺失异常，不调用 ERP 或 Business。缺失的新增和修改直接调用报错入口，不生成虚构编辑字段。缺少详情时阻断依赖原单核验的操作。打印复用详情。未知操作、契约未绑定、SDK 和索引不一致仍阻止生成。SDK 补齐后重新核对写入契约及字段，再生成并验收。

打印操作沿用独立权限，templateName 可省略，默认使用单据标题。打印传入配置后的 list.detail，按 headerFields 和 detailColumns 及原顺序渲染已授权记录。生成的编辑保存请求设置 erpSave，接入方应把明确拒绝标记为 saveStatus=failed，其他不确定异常保留 unknown 并核对原单。

单选字段按公共能力 displayField 取名称，与 valueField 编码组合展示。通过 @Picker.fill 将名称映射到详情字段可用于回显，未映射时名称只保留在选择控件中。请求标记 erpDocument，宿主拦截器已提示的异常可用 erpNotified 标识。

审核、撤审成功后调用 `refresh({ operation: key, deferList: true })` 回读当前详情，关闭时合并刷新一次列表。只查看或仅操作失败不触发列表刷新。删除成功用 close({ skipList: true })，由删除操作刷新列表。

编辑操作可在 @Op 配置 lineTools={"bom","workOrder","stock"}，按需启用 BOM、工单选料和直接分配库存。quantityField 指定数字明细字段，warehouseField 可选，指定限用仓库表头字段。均使用前端模型名。需要库存来源的行内 itemSelector 和支持 picking 的 Document，权限及查询由项目提供。

品号字段统一使用 type="itemSelector"，通过 @Picker(source="material") 查物料，或 source="stock" 查库存。两者都用 fill 配置回填，库存必须保留库存行身份。自定义数据源需在能力登记中声明 itemSource。
