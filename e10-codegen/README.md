# E10 ERP CodeGen

离线开发工具，按真实 E10 SDK 签名、目标项目 JSON 和 Java 定义生成标准单据源码。目标是使用 Spring MVC、Spring Security、Java 8、Vue 2 和 ErpDocumentV2 或等价契约的工程。生成结果在目标项目编译运行。生成阶段无需启动业务应用、登录 ERP 或访问数据库。

- [从空白定义生成一张单据](skills/erp-document-generation/SKILL.md)
- [独立项目配置](examples/independent/project.json) 与 [Java 单据定义](examples/independent/Transactions.java)
- [SDK 注解](../lixin-common-capability-digiwin-e10/src/main/java/com/lixin/capability/digiwin/e10/annotation/Schema.java) 与[默认模板](templates)

## 安装与第一次使用

分发整个 e10-codegen 目录，包括 helpers、模板、索引与 codegen 可执行文件。使用方无需公共仓库其他源码。准备 Python 3.10+、JDK 8 或支持 --release 8 的本机 JDK、Node.js 18+，并准备目标项目实际使用的 SDK、Jackson 和编译依赖。自行设置 JAVA、JAVAC 时指向匹配的可执行文件。仅使用可信模板、Java 定义及本机依赖。

在工具目录运行以下命令。E10_M2 应为 Maven 的实际 localRepository。独立示例锁定 SDK 0.1.0-SNAPSHOT 和配置内列出的 Jackson、Spring 依赖；需预先装好相同构件。

```sh
set -eu
export E10_CODEGEN_HOME="$PWD"
export E10_M2="${E10_M2:-$HOME/.m2/repository}"
python3 -m venv "$HOME/.venvs/e10-codegen"
. "$HOME/.venvs/e10-codegen/bin/activate"
python3 -m pip install -r "$E10_CODEGEN_HOME/requirements.txt"
tool="$E10_CODEGEN_HOME/codegen"
config="$E10_CODEGEN_HOME/examples/independent/project.json"
out="$(mktemp -d)"
out="$(cd "$out" && pwd -P)"
"$tool" inspect -c "$config" --code Transactions > "$out/contract.json"
for action in validate preview generate check; do
  "$tool" "$action" -c "$config" --code Transactions -o "$out/generated"
done
find "$out/generated" -type f
```

核对结果后清理本次新建的 `$out`。该示例使用不同的包、接口路径、视图目录、模型目录和项目模板。support 与前端组件是演练夹具，不提供真实账号、授权、网关实例或生产 UI。将示例复制到临时目录后，去掉 `-o` 可演练写入独立前后端工程。示例中的 TransactionDoc 只读。不要在未授权的正式工程执行直接写入。

## 命令

统一命令格式为 `codegen <命令> -c project.json [--code 编码]... [--side both|backend|frontend] [--skip-business] [-o 隔离根]`。不传 --code 时处理所有配置单据。可将命令放进团队显式执行的开发脚本。未提供 Maven Goal，禁止将生成自动绑定至 compile 或 package。运行期不需要 Python、Jinja2、模板或 Schema 注解。

|命令|作用|
|---|---|
|list|从 Java 注解读取编码和标题|
|inspect|打印选中对象的真实 Gateway、操作、请求、响应、可见字段、类型及 SDK 元数据|
|init|初始化可生成的 Java 定义，拒绝覆盖。支持 -o|
|validate|校验配置、契约、字段、模板、导入、目标和维护策略，在临时目录检查候选 Java 编译|
|preview|显示新增、保留、更新和差异，冲突时失败，不写目标源码|
|generate|完成整批验证后写目标源码和清单|
|check|检查重生成差异、输入变化、人工冲突及所需扩展。ONCE 接管后允许源码与初始模板不同|

实际写入和隔离预览分别有各自清单。在同一个目标依次执行 validate、preview、generate、check。隔离成功后要直接落地时，重新对正式目标验证和预览。不要将隔离文件拷贝覆盖目标工程。

在自动发现模式下，可在首次 inspect 或 init 时使用 `--code MyIssue --source OAPI_IM TRANSACTION_DOC wm` 指定分组、业务对象和模块。完成定义后直接使用 --code，操作和查询范围从 Java 注解读取。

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

|参数|适用范围|
|---|---|
|`-c / --config`|所有命令必填，项目 JSON|
|`--code`|重复指定编码，省略处理全部。未知或重复编码报错。多单据同批预检、写入及异常回滚|
|`--source GROUP OBJECT [MODULE]`|inspect、init 的单个新定义|
|`--side`|validate、preview、generate、check，默认 both。backend 跳过前端渲染和 Node，frontend 跳过后端渲染和候选工程编译，仍使用 JDK 读取注解并核对公共能力|
|`--skip-business`|上述四个命令，禁建人工骨架，保留必要依赖检查|
|`-o / --out`|init 写入隔离根/definitions，其余生成命令输出到 隔离根/编码/backend 和 frontend。省略使用实际工程|
|`-h / --help`|显示帮助|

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

清单位于后端根的 `.e10-codegen/<Code>.json`。files 和 manual 合并保留另一端，inputs.backend 与 inputs.frontend 各自记录生成时的输入及模板摘要。分端只核对选中端的产物，公共配置、Java 定义和契约仍以完整输入摘要记录。共享输入改变后，另一端保留原摘要，完整 check 可能提示需复核。旧清单首次生成按端迁移，旧端摘要保留至该端生成。旧清单直接 check 会报告格式差异，先预览确认。仅前端生成也可能更新这份清单。ONCE 仅允许 both。

## 项目 JSON

配置、定义与模板均由开发者维护，不从业务请求动态获取。工程根、definitions、templates、sdk.jar、sdk.index、sdk.classpath 路径相对于配置文件，可用绝对路径、用户主目录或已定义的环境变量。backend.classpath 相对于后端根。模块、源码、视图、API 和能力文件路径均为相应工程内的相对路径。命令行 -c、-o 相对当前工作目录解析。不要用父级穿越或符号链接作为工程内输出路径。

|配置项|字段和默认值|
|---|---|
|sdk|version、jar、sha256、classpath。可指定 index 替换内置 helpers/contracts.zip。classpath 列出 Jackson annotations、core、databind 等实际 JAR|
|backend|已有 root 和 basePackage。module 默认为空，sourceDirectory 默认 src/main/java。packages 可分别覆盖 Controller、Service、DTO、VO、Business 的完整包名|
|backend.groupByOapi|默认关闭。开启后 definitions 指向根包目录，init 生成的单据直接导入 SDK 的 com.lixin.capability.digiwin.e10.annotation.Schema，生成清单记录相对于后端的工程路径。Java 定义和源码共用 basePackage.分组.编码，分组与编码转小写。前端文件含 api.js 统一放到 viewsDirectory/分组/编码，不改变 API 或权限。不可混用自定义包名及单据文件路径。|
|后端依赖|classpath 指向项目编译目录或依赖。bootArchive 可指定本地 Spring Boot JAR 读取 BOOT-INF/lib。pom 可用来检查直接声明的 SDK 版本，不负责解析继承属性或依赖树|
|frontend|已有 root。viewsDirectory 默认 src/views，apiDirectory 默认 src/api。aliasRoot 默认 src。imports 配置 components、store、factory、request 和更新时的 permission 模块|
|templates|可选自定义模板根目录，相同相对路径覆盖默认模板|
|definitions|定义根目录，默认配置文件所在目录|
|documents|开启 groupByOapi 后可省略整个数组，按定义目录中的 oapi_分组/编码小写/编码.java 自动发现单据。显式配置时使用数组。每项填 code、group、object。module 默认 erp，definition 默认 Code.java，类名、文件名及 code 必须相同|
|路径与权限|pagePath 和 permission 用于初稿，指定后须与注解一致。apiPath 为后端 URI 前缀，默认取注解 path。路径不加开头斜杠。权限前缀与每个操作独立后缀通过冒号连接。新单据按 OAPI 模块命名，例如前缀 `erp:oapi_im:issue` 与新增后缀 `add` 组成 `erp:oapi_im:issue:add`。已有权限按声明保留|
|前端文件|view 相对 viewsDirectory，apiFile 相对 apiDirectory 且不带 .js，默认都用 path。files 可按 index、model、api、business 覆盖相对前端根的完整文件名|
|mode|顶层默认 REGENERATE，单个 document 可覆盖为 ONCE|
|capabilities|可填写相对于项目配置的 JSON 文件名或内联对象。外部文件直接以能力名为键，生成清单跟踪内容摘要|
|documents[].writeContracts|已有项目可沿用。新定义使用 @Op.requiredInputs 声明已核实的 ERP 必填路径，同一操作不能重复声明|

例如独立配置中，Transactions 的 Java 基包为 demo.erp，Controller 独立放在 demo.web.inventory。逻辑页面是 reports/transactions，实际视图在 client/app/src/screens/stock/history，API 前缀是 /v1/transactions。工具不写路由表、菜单、权限数据或 SDK 连接配置。

## 从契约开始

在已配好 SDK 和输出路径的工程，单据只需 `code`、`group`、`object`。模块默认 erp。init 从 Read 单字符串键推导身份及降序，启用可绑定的标准操作。用 inspect 查询完整路径及类型。缺少可靠身份、复合键、未绑定类型须独立处理，不能填猜测值。完整定义仍用 SDK 的 Schema，init 代填必要成员。

- `fields={}` 按 Query、Read、Create、Update 分别投影列表、详情和编辑字段。不自动生成搜索、选择器、程序号或业务必填。字符串默认普通文本，数值用数字，LocalDate 用日期，布尔编辑使用选择。SDK 的 default.String 不能证明日期语义。
- 非空 fields 默认保持显式字段范围。若要保留契约投影再只覆盖个别字段，在显式 `documents[]` 对应项增加 `"contractFields": true`，以 area 和 path 替换整条字段声明或追加搜索，例如 `@Field(area="search", path="doc_no", label="单号", type="input", operator="like")`。OAPI like 为前缀匹配，传普通文本 W，生成 W%，不要自行拼通配符。布局、Picker、required 和默认值按需配置。`@Op.requiredInputs` 可省略，填写时按 SDK 输入路径检查映射，不代替运行时校验。
- 每个操作的页面只取契约首个一级明细。其余一级集合在基础 Java 投影保留为 SDK 强类型列表，嵌套读集合仅后端映射，嵌套写入不自动展开。检查 WARNING，尤其要核对读写集合语义。控件、导入或能力暂缺时可先用 `--side backend`，随后单独验收前端。
- `site=""` 时不推断工厂、采购域或公司。Business.scopeKey 在 ERP 调用前校验访问并返回非空范围键，scopeFilters 返回真实非空限制条件，checkReadScope 校验原单，before 方法落实写权限、组织赋值和业务必填。骨架默认拒绝。不要相信客户端提交的组织字段。保留显式 site 的既有约束。宿主决定菜单、按钮、角色和业务规则，前端通过 configure 增强。生成通过不代表可开放访问。
- `init -o "$out"` 只写隔离根下的 definitions。后续沿用同一个 -o，目录存在时优先读取该目录。正式接入时人工核对声明并按目标工程重新预览，禁止覆盖现有声明。

独立工程从 examples/independent 复制适配层，按 [Skill 演练](skills/erp-document-generation/SKILL.md) 执行。无需 KTG-MES 源码。

### 可选的业务声明

- 在只读表头名称字段声明 `@Field(area="header", path="plant_name", label="工厂", type="text", currentFactoryName=true)`。新增由 ErpDocumentV2 展示当前工厂名称，不向 Create 传递名称。修改、详情照常读取原单。不要同时声明同名 editHeader。
- Op 要求 query 和 read。可同时声明 create 和 update。还支持 confirm、disConfirm、delete、void 和 print。每项独立声明权限与标签。列表提供新增，详情提供修改、删除、审核、撤审、作废和打印。角色按需分配查询、详情和各操作权限。后端逐项鉴权。默认 POST /操作名，默认前端读取 response.data。缺少单键、必要投影或权限契约时停止生成。
- Field 的 search、list 查 Query 输出；header、line 查 Read 输出；新增使用 editHeader、editLine。两种编辑同时启用时修改使用 updateHeader、updateLine，身份只读。仅修改时可沿用 editHeader、editLine。使用序列化别名，明细只映射一个一级集合。列表声明 documentNo 详情入口。搜索用 eq、like、range，区间配 dateRange。按钮 saveLabel、continueLabel 只供编辑操作。
- 列表通过 Query 参数限定授权范围、已配置的单别及搜索条件，直接映射返回行。详情和打印直接 Read，原单写入前只读一次详情核对身份与归属。requiredInputs 用于生成期检查映射，额外业务校验由 Business 按需实现。
- 显式工厂方案创建以服务端工厂和必要固定单别赋值。更新声明只读身份和可回填的同类型详情字段。审核类单键操作在 @Op 上登记真实身份，例如确认仅需单号时使用 `requiredInputs="doc_no"`。生成器能核对声明的字段是否可映射，无法推断未提供的业务必填规则。
- 写入首次生成 Business。已声明 site 及写入约束时保留原扩展点，否则骨架默认拒绝写入。必要校验由生成 Service 承担。不得把更复杂的幂等、审批版本、库存校验、未知结果处理或业务流水交给空方法。需要这些能力时，排除相应标准操作，由项目独立实现。`@Op.source` 仅允许默认 SDK，`@Op.hook` 必须为空。旧 DB、CUSTOM、BUSINESS、hook 模式只保留迁移诊断，不能生成占位方法。保留原有人工文件及调用路径。

### 作废与打印

`@Op(value="void", permission="void", label="作废", requiredInputs="doc_no")` 对应 /void 和 SDK voidOperation。先核实该对象的真实服务及单键契约。作废和删除分别授权，互不替代。

`@Op(value="print", permission="print", label="打印", templateName="普通出库单", detailField="issueLines")` 使用独立 /print 鉴权后按授权范围重读详情，无需写契约。前端使用 ErpDocumentV2/printDocument.js，按详情字段预览，不要求预置数据库模板。

业务可在 business.js 的 configure 中按单据状态设置 list.detail.actions 对应操作的 disabled。写入条件仍由后端和 ERP 校验。未配置的操作不会因分配权限自动生成。

## 公共查询

按实现、验证、登记、使用的顺序接入。控件由 Field.type 决定，能力键取 Picker.source，省略时使用控件名。品号必须指定来源，示例见下表。

|Field.type|Picker.source|能力配置|
|---|---|---|
|employeeSelector、warehouseSelector、supplierSelector、supplyCenterSelector、docTypeSelector|可省略|默认同名能力，也可指定已登记的键|
|itemSelector|material 或 stock|物料或库存查询|
|itemSelector|自定义键|在对应能力中提供 itemSource，值为 material 或 stock|

例如 `type="itemSelector", picker=@Picker(source="stock")`。字典用 dictType，单位用 optionSource="unit"。固定参数、行键、可选字段与库存身份必须来自实际接口。

|字段|用途|
|---|---|
|import、export|真实客户端模块和导出函数|
|url、method、permission|核实后的路由、方法和权限。只有确实仅需登录时才用 authenticated|
|clientFile、controllerFile|前后端源码相对路径。请求另经模块转发时用 transportFile 指定实际请求源码|
|fields、valueField、displayField|真实响应行字段、取值字段和显示字段|
|rowKey、filters、pageSizeMax、pagination|选择器的唯一行键、支持筛选、分页上限和 rows-total 契约。字典与单位使用各自已验证的选项接口|

例如已登记员工能力时，编辑字段可写 `@Field(area="editHeader", path="employee_no", label="员工", type="employeeSelector", picker=@Picker(fill={"adminUnitCode=departmentNo"}))`。回填左侧是选中行字段，右侧是已声明的 Java 字段。新增表头可回填详情表头，编辑明细可回填详情明细的展示字段。仅展示的名称不随草稿提交。库存行键不等于物料号。静态校验检查绑定和源码证据，不能证明现场角色、返回数据、工厂范围或查询可用性。

## 模板维护与分发

cli.validate 绑定操作、权限、编辑区域与字段，frontend.validate 解析选择器和选项。backend.model 与 frontend.model 只读取已绑定的声明，分别生成模板上下文。模板只负责呈现。默认模板采用 RuoYi 风格的权限、响应和工厂契约。项目覆盖 [backend/profile.j2](examples/independent/templates/backend/profile.j2) 可调整 ajaxResult、exception、factory、security、permission、registry、gatewayMethod。若方法签名、返回包装或交互不同，在项目模板根按原目录覆盖对应 .j2。模板使用 Jinja2 StrictUndefined；缺失必要变量或模板将中止。

|模板位置|可用内容|
|---|---|
|backend/Controller、Service、DTO、VO、Business.java.j2|d、packages、name、gateway、sdkImports、hooks、fields、ops、writes、edit、edits、query、read、direction|
|frontend/index.vue.j2、model.js.j2、api.js.j2、business.js.j2|d、imports、ops、edit、editors、buttons、fields、defaults、multi、clients、selectors、option_groups、js|
|helpers/draft.java.j2|生成基础定义，独立于项目输出模板|

分发更新 SDK 时，在公共仓库先核对官方 IntegrationObjects 归档、各分组索引、e10-generated-contracts.json 与真实 JAR，再由维护者重新打包。例子从公共工具目录执行。

```sh
python3 -B helpers/pack_contracts.py .. "$SDK_JAR" helpers/contracts.zip
export E10_CODEGEN_CONFIG="$E10_CODEGEN_HOME/examples/independent/project.json"
python3 -B -m unittest discover -s tests -v
```

索引打包校验官方归档和索引中的来源摘要。消费者使用匹配的便携索引，通过 Maven 元数据、版本、JAR SHA-256 和反射核对所选操作及字段。SNAPSHOT 重建后即使版本名相同也可能需要重新分发。更新锁定值前先验证实际项目依赖，不能静默套用其他版本。SDK 运行时不读取此索引。

## 维护策略与验收

REGENERATE 按后端根 .e10-codegen/Code.json 清单检查归属和哈希。自动文件有人工变更、旧自动文件不再生成、跨单据路径重叠或必要扩展签名缺失时整批停止。先人工核对差异，保留必要逻辑，修正定义、模板或人工方法后再预览。Business.java 和前端 business.js 属于首建人工文件，使用声明式 export function configure。修改操作时需人工补全签名，不自动合并自定义源码。

ONCE 首次生成后由人工维护。REGENERATE 改为 ONCE 再 generate 会保留现有源码并记录接管。改回配置不能恢复覆盖。需要重新纳管时先在新隔离目录生成、比对当前源码并明确移交目标文件。没有强制覆盖选项。生产工程清单记录实际根路径，移动目录后须重新核对归属。

双仓写入采用统一预检、各文件同目录暂存、替换前复查和正常异常回滚。并发外部写入、进程中止、断电或磁盘错误可能需要人工核对，不提供跨文件系统事务。避免同时运行多个写入任务。

交付前核对重复生成、Java 8 编译、前端类型与构建、浏览器、权限及工厂隔离。SDK 写入先用本地回环验证。真实 ERP 写入和正式上线须另行授权验收。

## 工具维护者回归

在本目录激活环境后执行下列命令。E10_M2 必须指向已安装示例所列依赖的仓库。独立工程故意分开 server 和 client/app，使用自身 Java 支持类与组件转发入口。其 Vue 运行时由宿主提供 @host/document-v2 组件与权限服务。示例用于生成、编译与路径验证，不是可直接部署的独立应用。

```sh
export E10_CODEGEN_HOME="$PWD"
export E10_CODEGEN_CONFIG="$PWD/examples/independent/project.json"
python3 -B -m unittest discover -s tests -v
```

KTG 预设集成验收另需两个已构建的业务工程、Node、TypeScript、Playwright 和本机 Chrome。设置 E10_CODEGEN_CONFIG 为后端 ktg-mes/src/main/java/com/ktg/mes/erp/generated/project.json 绝对路径，UI 为前端根目录，TSC 为 typescript/bin/tsc。回环使用 tests/fixtures/ui/Issue.java 的固定契约，写入仅发送至测试服务器。adapters.py 使用宿主 Issue。历史 browser.py 需要 WorkOrder 与 Issue 样例及对应目录布局，不能直接使用当前 MES 的三单输出。

```sh
python3 -B tests/integration/loopback.py
python3 -B tests/integration/ui/adapters.py
./codegen generate -c "$E10_CODEGEN_CONFIG" -o "$OUT"
./codegen check -c "$E10_CODEGEN_CONFIG" -o "$OUT"
```

当列表缺少工厂编码、详情有已核实的工厂编码时，可仅在 query 的 @Op 设置 implementation="BUSINESS_SCOPE"。site 指向详情工厂编码。可配合新增、删除、审撤、作废与打印。未固定 kind 时，可在新增表头显式声明 doc_type_no，业务要求必填时再登记 requiredInputs。工厂仍由服务端赋值。Business.scopeFilters 默认按声明的工厂字段过滤。Query 无此字段时须提供实际的工厂条件映射，避免生成无范围的查询。详情和审撤前仍按单号及当前工厂编码核验 SDK 详情。禁止把营运域当作工厂。

### 标准操作缺失

定义中的 @Op 决定生成范围。SDK 未提供已声明的标准操作时，保留独立权限、前端入口、API、Controller 和 Service。Service 直接抛出明确的 OAPI 缺失异常，不调用 ERP 或 Business。缺失的新增和修改直接调用报错入口，不生成虚构编辑字段。缺少详情时阻断依赖原单核验的操作。打印复用详情。单头或明细的 @Field 可设置 print=false，仅从打印排版排除，默认 true。同一区域同名字段任一模式关闭即不打印。未知操作、契约未绑定、SDK 和索引不一致仍阻止生成。SDK 补齐后重新核对写入契约及字段，再生成并验收。

打印操作沿用独立权限，templateName 可省略，默认使用单据标题。打印传入配置后的 list.detail，按 headerFields 和 detailColumns 及原顺序渲染已授权记录。生成的编辑保存请求设置 erpSave，接入方应把明确拒绝标记为 saveStatus=failed，其他不确定异常保留 unknown 并核对原单。

### 统一单据弹窗

前端宿主提供 List.vue 的 openDetail 和 Document.vue。每张单据只挂载一个 Document，通过 view、add、edit 切换。生成器按表头和明细分别归并 Java 注解中的同名字段，顺序、标签优先采用 Read，然后是 Create、Update。各操作保留自己的控件、必填项、选择器、权限和提交契约。仅查看可用的字段不进入写请求。business.js 的 configure 扩展接收对应模式的字段投影。

### 单据类型选择器

在 Java 定义设置 `@Document(program="PURCHASE_ARRIVAL.I01", ...)`，新增表头的 doc_type_no 使用
`type="docTypeSelector", required=true, picker=@Picker(fixedFilters={"approve_status=Y","source_type_key=SUPPLY_CENTER","om_region_id=$header.omRegionId"}, fill="docTypeName=docTypeName")`。
回填名称须在 header 声明，纯展示名称不随新增提交。工厂范围改用 `om_site_id=$factory`，交易类别按需指定 `transaction_type=3`。
接口按 documentCode 和 fieldPath 定位 @Document 与 @Picker，按声明顺序接收 $header.<字段名> 对应的 headerValues 和搜索分页条件。MES 从已部署的 Java 定义读取固定条件，通过 GP_MOULD 获取性质，逐项调用 DocGateway。
更换 SDK 后同步更新索引和项目摘要，重新编译业务定义。使用查询和详情 BUSINESS_SCOPE 时，在手工 Business 中实现 scopeFilters 和 checkReadScope。

单选字段按公共能力 displayField 取名称，与 valueField 编码组合展示。通过 @Picker.fill 将名称映射到详情字段可用于回显，未映射时名称只保留在选择控件中。请求标记 erpDocument，宿主拦截器已提示的异常可用 erpNotified 标识。

审核、撤审成功后调用 `refresh({ operation: key, deferList: true })` 回读当前详情，关闭时合并刷新一次列表。只查看或仅操作失败不触发列表刷新。删除成功用 close({ skipList: true })，由删除操作刷新列表。

编辑操作可在 @Op 配置 lineTools={"bom","workOrder","stock"}，按需启用 BOM、工单选料和直接分配库存。quantityField 指定数字明细字段，warehouseField 可选，指定限用仓库表头字段。均使用前端模型名。需要库存来源的行内 itemSelector 和支持 picking 的 Document，权限及查询由项目提供。

品号字段统一使用 type="itemSelector"，通过 @Picker(source="material") 查物料，或 source="stock" 查库存。两者都用 fill 配置回填，库存必须保留库存行身份。自定义数据源需在能力登记中声明 itemSource。
