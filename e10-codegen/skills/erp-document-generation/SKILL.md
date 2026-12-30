---
name: erp-document-generation
description: 开发或调整 E10 ERP 单据时使用。判断需求归属，基于 SDK 契约生成标准前后端、维护 Business 并按业务流程验收。
---

# E10 单据开发规则

**配置归配置，生成归生成，公共归公共，业务归业务。** 先读宿主项目约束和项目 Skill，确认业务人员要完成的操作、已有调用链和授权范围。命令、字段及模板细节查[工具 README](../../README.md)。

## 先决定改哪里

|层次|维护规则|
|---|---|
|配置|Java 单据声明由人或 AI 维护。已有配置能解决时，调整接口与操作、字段映射、搜索、布局、选择器、默认值、必填或只读，再生成受影响端。|
|生成|禁止直接编辑自动生成的后端 `Controller.java`、`Service.java`、`DTO.java`、`VO.java` 和前端 `index.vue`、`model.js`、`api.js`。声明正确而标准输出有缺陷时，修复公共生成规则并回归受影响的单据。|
|公共实现|单据窗口、列表及明细编辑、选择器、回填、打印和公共查询仅沉淀简单、稳定、有实际复用价值的能力。若共享需要更多配置、特殊分支或抽象，优先留在业务层。不要预设未来场景。|
|业务实现|后端 `Business.java` 和前端 `business.js` 是正式业务入口。数据范围、专项校验、字段联动、来源单据和编排可直接实现，也可调用独立业务组件、Service、Controller 或辅助方法。按宿主分层组织，无需挤进单个文件。|

按实际业务和整体维护成本选择，可组合使用，不强求所有单据配置化、公共化或实现一致。怀疑 SDK 映射错误时先核对真实 ERP 契约、SDK 版本与实际报文，确认后修 SDK 并同步索引。不要在模板里补偿错误契约。保留已有接口归属，不生成 DB/CUSTOM 占位实现，不在 OAPI 失败后切换来源。

## 从契约到基础代码

生成器只按 SDK 契约、声明、项目配置、模板和选项做确定性转换，不读取现场业务状态。工厂、采购域、公司、数据权限、单据性质、业务必填及办理资格由宿主和开发者决定。缺少增强配置允许基础生成，仍须检查技术契约、路径、类型、映射、编译和文件归属。

1. 核对 SDK JAR、版本、摘要和索引，不随意改摘要绕过检查。直接导入 SDK 的 `Schema.*`。用 `list` 查已有定义，`inspect` 核对操作、身份、别名及集合。已有定义直接维护，新定义才用 `init`。项目就绪后只需 code、group、object，模块默认 erp。自动发现时使用 `--code 编码 --source 分组 对象 [模块]`。
2. 默认按业务页面填写显式 `@Field`。空声明无法直接生成。仅在明确需要自动投影时，在对应 documents 项设置 `"contractFields": true`。不猜 default.String 的业务含义。核对多集合警告和首个页面明细。见[投影与增强](../../README.md#从契约开始)及[公共查询](../../README.md#公共查询)。
3. 保留已有权限，新单据按 OAPI 模块命名，如 `erp:oapi_im:issue:add`。按操作独立鉴权，按钮由宿主配置和权限决定。缺失 SDK 操作不得伪造成功。`@Op.requiredInputs` 可选，用于映射检查，与页面 required 和运行时校验分开。
4. 未配置 site 时保留默认拒绝。开放前在 Business 实现 scopeKey、有效的 scopeFilters、checkReadScope 和相应写入前校验。不得用空方法、客户端组织字段或全量查询替代授权。已有范围约束继续生效。

## 只生成受影响的端

- 前端展示、布局或选择器配置只影响页面时选 `--side frontend`。后端契约或映射只影响服务端时选 `--side backend`。
- 共享声明、权限或 SDK 变化时对照请求、响应和页面消费者，按实际影响选择。无法判断先预览 `--side both`。公共模板变化只重新生成受影响端的实际消费者。
- 仅改公共运行时组件或服务且调用契约不变，直接测试消费者。仅改 Business，直接维护并验证，不重新生成。Business 按端仅首次初始化骨架，之后不得重新渲染或覆盖。缺失文件或新增签名由维护者恢复或补齐。
- 用现有 CLI 在同一隔离根依次执行 `validate → preview → generate → check`。限定 `--code`，省略会处理全部定义。`init -o` 后沿用相同目录。实际工程有独立清单，获准写入后重新预览，不复制覆盖。遇到归属冲突先核对差异，禁止用 ONCE 绕过保护。见[维护策略](../../README.md#维护策略与验收)。

## 以页面业务闭环验收

按角色走完实际任务，核对范围、来源选择、回填与提交、保存结果、后续办理及失败提示。允许多轮调整声明和业务实现，直到业务人员能独立操作。按影响端检查重复生成、编译、构建和人工文件保护。真实 ERP 操作另需授权，未验证的页面步骤明确列出。生成、编译或单个接口成功均不能证明业务完成或可以上线。

归因须有证据。页面只能投影一个明细集合属于生成器技术边界，来源单据联动属于正常业务开发，权限接线与组件适配属于宿主成本，真实接口缺失或办理条件才归 ERP 契约或业务规则。不要把业务开发当生成缺陷，也不要把生成限制归给 ERP。

## 可复现的新单据离线演练

以下在独立示例副本增加 InventoryView，避免触碰已有定义与目标工程。示例使用 OAPI_IM 交易单据的 doc_no，生成 SDK 标准读写入口，默认拒绝访问。以 POSIX shell 执行，先按[安装说明](../../README.md#安装与第一次使用)设置 E10_CODEGEN_HOME、E10_M2 并激活 Python 环境。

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
cfg['documents'] = [dict(code='InventoryView', group='OAPI_IM', object='TRANSACTION_DOC', contractFields=True)]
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
