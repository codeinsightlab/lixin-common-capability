# 鼎捷 E10 OAPI Phase 2 只读协议联调记录

日期：2026-10-17，Asia/Shanghai。当前结论：**GO（仅本次OAPI_IM_ITEM品号查询，Java真实只读HTTP200/code0/5条rows及最终离线回归通过）**。最新成功证据与归因见第13节；以下保留早期NO-GO时间线。最初配置阻塞记录保留于第1–9节，后续真实证据见第10节；本轮Phase 2.1离线归因与诊断增强见第11节，未新增真实请求。

## 1. 范围、环境与证据等级

本轮授权仅限一次 `e10.oapi.picking.return.list.data.query.get` 只读查询；有本地配置错误证据并修复后才可另做一次受控复验。未授权其他接口、写入、翻页或压力测试。

本轮执行中首次终端时间记录为11:32:09 CST，最终检查时间为11:35:39 CST；运行环境macOS 27.0/aarch64、Maven3.9.10、Amazon Corretto Java8 `1.8.0_504`。Surefire XML确认测试进程java.home为Corretto8的jre，不仅是source/target=1.8。

- **源码事实：** 独立IT入口、配置校验、单次execute和安全输出已实现。
- **离线测试事实：** 原有协议/资源测试及新增入口安全检查通过；显式关闭IT时跳过。
- **真实运行事实：** 本轮未发送ERP HTTP请求，未验证网络连通性、身份权限或网关协议接受情况。
- **用户提供参考：** 官方工具曾成功调用该查询的说明；未取得完整工具Header、原始Body和完整响应文件，不能据此认定当前Java调用成功。

不访问MES数据库、不修改ktg-mes、不实现业务Client/DTO、不增加认证字段或Token流程、不部署发布。AGENTS第17节的默认离线边界继续适用于普通测试；本轮用户Phase 2指令仅授权单独显式启用的有界只读IT。未修改AGENTS。

## 2. Git与工作区保护

分支 `main`，起始HEAD `703477db2f1c90bfc4458fb56aa6f23d885d2f48`。

开始时已有：AGENTS.md、README.md、父pom.xml、WxPusherRealSendIT修改；catalog CSV/JSON、docs/reviews/、E10模块、log/、E10 Skill未跟踪。它们不是本轮新建的Phase 1交付，不覆盖或重置。

本轮前后哈希验证：AGENTS、父POM、WxPusherRealSendIT、两份catalog、全部E10 main Java源文件保持不变。README/Skill仅追加本轮入口说明和修正“默认离线”措辞。构建清理仅针对Maven生成的target；未提交、暂存、推送或打tag。

## 3. 配置来源与阻塞项

目标来自用户任务，路径为 `http://<已指定内网主机>:<端口>/External`；IT以TARGET常量限制精确目标，不拼API路径，不接受其他endpoint。未将身份值或完整配置写入Git。

当前进程12个 `E10_IT_*` 变量全部缺失：ENABLED、ENDPOINT、HOST_VER/PROD/TIMEZONE/IP/ID/LANG/ACCT、SERVICE_PROD/IP/ID。变量只检查存在性，不打印值。检查项目文档、测试/源码、可见配置/样例文件名及log相关匹配，未找到可用于本次目标的已确认完整配置或官方工具Body。历史协议报告中的其他环境配置、离线测试身份及catalog不作为目标身份配置。

已请求用户提供已确认配置的本地路径/注入方式及最终service.id；尚未取得确认。尤其不能推导host.ip、host.id、service.ip或为service.id追加后缀。权限也未确认。因此在发送前停止，**不是网络失败，更不是ERP拒绝**。

唯一配置机制是环境变量，无默认身份、配置文件加载器或第二套HTTP Client。HOST_ID必须存在，可以显式空字符串；其余非空。只有精确 `E10_IT_ENABLED=true` 及显式选中IT后才可能调用，完整配置校验在创建Client前完成。

## 4. 入口与请求Body

新增测试源 `E10OapiLiveReadIT.readsOnlyFirstPageOnce`：使用真实 `E10OapiClient.execute`，固定服务名；一次入口只有一次execute，无循环和复验逻辑。普通Surefire默认命名规则不选择 `*IT`，类级环境条件再保护显式执行。

本轮未取得官方工具Body，以下仅为任务明确允许的一次候选探测结构，**未发送、未获网关验证**：

```json
{
  "std_data": {
    "parameter": {
      "pageSize": 5,
      "pageNo": 1,
      "isGetSchema": false,
      "isGetCount": false,
      "conditions": [],
      "orders": []
    }
  }
}
```

IT只构造parameter，公共std_data信封由Client添加。无service或Body环境覆盖项；不扩页获取非空数据。超时连接/借连接/读取/整体网络为3000/3000/10000/15000ms，响应上限1MiB、连接数1，try-with-resources关闭连接池及deadline线程。继承底座禁用重试、跳转和自动认证。

## 5. Header核对矩阵与摘要

下表是源码/回环测试证据，**不是本次真实ERP发送抓包证据**。

| Header/字段 | 当前构造规则与证据 | 本次真实验证 |
| --- | --- | --- |
| Content-Type | 固定application/json；Client execute及postsExactEndpointWithHeaderIdentityAndDigest | 未发送 |
| digi-type | 固定sync，同上 | 未发送 |
| digi-data-exchange-protocol | 固定1.0，同上 | 未发送 |
| digi-host | ver/prod/timezone/ip/id/lang/acct来自显式配置，timestamp每次生成 | 身份配置缺失 |
| digi-host.timestamp | clock.instant按host.timezone offset生成yyyyMMddHHmmssSSS；obtainsFreshTimeOnEveryCallAndUsesConfiguredOffset | 目标时区/容差未验证 |
| digi-service | prod/ip/id显式原样，name固定本次查询名；不追加后缀 | 最终id与ip未确认 |
| digi-key | 对实际发送的H和S各序列化一次，UPPER_HEX(MD5(UTF8(H+S))) | 网关是否接受未验证 |
| Authorization/appKey/额外认证 | 未添加；没有新证据要求这些字段 | 是否需要额外认证未知 |

`E10OapiClient.execute`同一份JSON字符串用于发送和摘要，无secret/Body/URL追加；非ASCII Header字符作JSON Unicode转义。已有postsExactEndpointWithHeaderIdentityAndDigest与escapesNonAsciiHeaderValuesWithoutLosingTheirIdentity回环测试通过，证明客户端实现一致性；不能代替目标网关的字符集/转义/摘要兼容性证明。未输出完整身份Header或digi-key。

## 6. 实际HTTP、execution、rows与工具对照

| 指标 | 本轮结果 |
| --- | --- |
| 正式真实HTTP请求数 / 复验次数 | 0 / 0 |
| HTTP状态 / 网络耗时 | NOT_RUN / NOT_RUN |
| 网络异常类型 / 连接阶段 | 不适用，未尝试连接 |
| execution.code / sql_code / description / token_id | 未取得，不伪造值 |
| rows解析 / 数量 / schema | NOT_RUN / 未取得 / 未取得 |
| 与官方工具响应逐字段比较 | 未执行；只有任务文字提供的参考结构 |
| Header/摘要被目标网关接受 | 未验证 |
| ERP业务写入 | 未执行任何ERP调用 |

已实现的未来验收：2xx及code=字符串0；rows须数组且数量≤5，空数组允许，不要求cnt；rawResponse按精确小数规则重新读取后与完整parameter树比较，execution已知sql_code/description/token_id在内存逐字段比较，token_id不作认证。只输出状态、耗时、数量和保留检查结果，不保存/打印报文。未知字段保留证据还来自原有离线测试；真实样本没有出现的中文、日期、数字、空值等不能宣称真实验证。

失败时IT隔离敏感cause/原文，仅输出Reason、Outcome、HTTP状态、耗时及cause类型。configuration校验提示只含缺失键名；协议断言只含固定节点路径。需进一步定位OAPI错误时在受控内存查看脱敏内容，禁止开启wire/header日志、自动输出异常对象或盲目更换多个身份字段。本轮没有远端错误可供脱敏记录。

## 7. 本轮修改与兼容性

| 文件 | 职责 |
| --- | --- |
| E10模块test包 `E10OapiLiveReadIT.java` | 默认禁用、显式环境注入、固定单次小页只读入口及安全验收 |
| 同包 `E10OapiLiveReadSafetyTest.java` | 4项纯离线安全检查：禁用、缺失身份、目标限制、候选分页参数 |
| README.md | Phase 2入口、变量清单、命令、限制和证据边界 |
| skills/digiwin-e10-client-usage-skill.md | 同步测试入口契约和不可宣称的兼容性 |
| 本报告 | 配置阻塞、静态/离线证据与真实未验证项 |

**未修改通用Client/公开API/依赖；未修改业务代码。** README受影响已同步；Skill受影响已同步指定文件。回滚仅删除两个新增test文件和本报告，撤销README/Skill本轮追加，不撤销既有Phase 1/其他修改。

## 8. 实际验证命令与结果

以下Maven均使用 `JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-8.jdk/Contents/Home`，`-o`禁下载；本轮未启用真实IT。注意Maven的-o并不阻止测试自身HTTP。

| 实际命令 | 结果 |
| --- | --- |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test` | 80/80通过：原76项与新增4项 |
| `E10_IT_ENABLED=false mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10OapiLiveReadIT test` | 1项跳过，0执行；未初始化Client/发请求 |
| `mvn -o -q test` | 退出0；发现target残留报告/类，追加clean验证，计数以下一行为准 |
| `mvn -o clean test` | 287/287，0失败/错误/跳过；E10 80、微信131、OSS21、网易29、天气13、WxPusher12、all1 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 package` | 80项通过并打包成功（clean全量后再次执行） |
| `git diff --check`及新增文件空白/冲突检查 | 通过 |
| 已保护文件SHA-256 | 一致；通用源码和无关修改未变 |

本轮clean后的WxPusher为12项，历史报告曾记14项；不把历史数当成本轮结果，不为匹配旧计数修改无关测试。普通clean test未选择E10OapiLiveReadIT或WxPusherRealSendIT；新增IT未被打入运行JAR。模块SLF4J无binding提示是库使用调用方日志后端的既有行为，不是失败。

## 9. 验收结论及下一次前置条件

**BLOCKED，不能判为GO。** 独立入口与离线回归准备完成；完整Header身份/最终账套/权限缺少确认，因此真实请求为0。未消耗一次正式请求预算；本报告不能作为真实ERP协议兼容验收或生产可用证明。

继续真实联调前必须取得完整显式配置及权限确认，确认service.id最终原值，优先取得官方Body/响应；若仍无Body样例，可按本轮授权候选结构进行一次有界只读探测。随后记录安全HTTP/耗时、execution字段、rows结构及与官方工具差异；失败立即停止，只在证实本地配置错误并修复后做一次受控复验。

仍未验证：目标网关身份/权限/额外认证、UTF-8摘要及Unicode转义、timestamp时区与容差、候选查询分页/条件schema、实际execution与rows结构、真实中文/日期/数字/null保留。写接口、其他账套/接口、幂等及未知结果核对、HTTPS证书与代理均不在本次实证范围。没有具体业务API、Starter、数据库/Redis/Token、Base-MES或部署发布工作。到此停止，等待配置或下一阶段指令。


## 10. 2026-10-17：按用户指定dev配置执行一次真实只读查询

### 10.1 配置阻塞解除与来源选择

用户后续明确指示“参考ktg-mes”“用ktg-mes的dev”，替代此前仅有截图参考的配置来源。只读读取 `ktg-admin/src/main/resources/application-dev.yml:137–152` 的 `oapi.YWMS`，未修改该仓库，未启动MES、未读取数据库或执行旧项目测试。ktg-mes仍为master/14f486d24c0162758ee10dc05aa69253760be89e，最终git status为空。

dev有两组指向相同目标网关的ERP配置，身份不同；源码 `DiGiHost:15`、`DiGiService:13` 分别绑定 `oapi.ywms.host/service`，业务网关 `OapiWorkorderErpGateway:25` 读取 `oapi.YWMS.url`，据此选择现有主调用链的YWMS，不试探YLWMS。YWMS的endpoint与用户指定目标精确一致，全部Host/Service字段存在。最终service.id与截图参考不相同，遵循用户最新指定的dev配置，原样传递，未拼后缀、未尝试其他账套。配置可用不等于服务端权限已经证实。

本机Python无PyYAML，改用已有Ruby标准YAML库读取；未安装依赖。临时进程从源文件读取后仅通过环境变量传给Maven，未生成含身份值的配置文件/命令行或日志。YAML将未加引号的timezone `+8`解析为整数会丢失正号，因此从同一YWMS块读取字面量 `+8`，保持原UTC offset拼写；不是从截图补全或猜测时区。版本标量按Spring目标String语义转字符串。身份字段和摘要均未输出。

### 10.2 单次执行结果

执行时间：2026-10-17约12:34 CST（结果终端记录12:34:56 CST）。请求服务、候选Body、第一页5条、1MiB/15秒网络上限与第4节完全一致。只调用新Client，无替代HTTP客户端。

| 指标 | 真实结果 |
| --- | --- |
| 正式调用 / 受控复验 | 1 / 0 |
| HTTP状态 | 200 |
| 调用耗时 | 647ms（IT的构造、执行及关闭边界计时，不是纯网络RTT） |
| execution.code | 字符串 `-1` |
| execution.sql_code | 空字符串 |
| execution.description | WITHHELD；未输出/保存远端原文，无法据本轮留存证据进一步归因 |
| execution.token_id | 缺失或null；非认证Token |
| 主要异常分类 | Reason.EXECUTION，Outcome.RESPONSE_RECEIVED，cause无 |
| ExecutionStatus | FAILURE（当前Client对-1的映射） |
| rows及数量 | 未完成验收；execute抛异常后没有把错误响应当成功rows读取 |
| 正文/响应结构 | 完整收到且通过UTF-8/JSON与必要std_data/execution结构解析，否则不会进入EXECUTION分支 |
| Maven IT结果 | 1项执行、1项断言失败、0错误/跳过，退出码1；这是实际查询验收失败，不是离线回归退化 |

请求执行命令：从dev/YWMS临时注入 `E10_IT_*`，Java8下运行 `mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10OapiLiveReadIT test`。未打印环境值，未保存请求/响应正文；Surefire只保留安全元数据。普通测试仍未启用此入口。

Header矩阵更新：digi-host来自dev/YWMS各字段，timestamp按显式+8生成；digi-service.name固定目标查询名，id/ip按dev原值；摘要仍基于实际H+S的UTF-8 MD5。真实结果证明已连接目标并获得可解析OAPI响应；**HTTP 200、code=-1不能证明身份权限正确、摘要校验已通过或候选Body有效**。网关拒绝原因仍待进一步证据。

### 10.3 失败停止与诊断边界

没有网络/HTTP层失败；失败在OAPI执行层。没有明确证据证明是客户端本地配置错误，故不满足一次受控复验条件；未再次调用、未改账套或尝试额外认证。正式请求预算已消耗，不能为补抓description或rows再调用一次。

执行前为避免丢失所有execution证据，IT增加安全元数据输出：仅最多12位可带负号的数字code/sql_code，空/缺失分别标记EMPTY/MISSING，其他内容WITHHELD；description只有精确固定成功文本映射SUCCESS_TEXT，其余隐藏；token_id只记存在性。增加1项离线脱敏检查。安全优先导致本次未保留可归因的远端description，报告明确作为诊断限制，不虚构“无权限”“签名错误”或“参数错误”。后续需要取得官方工具在相同dev身份下的脱敏拒绝详情，或另行授权可保留安全摘要的诊断，不在本轮自动执行。

通用Client和公开API未修改；README/Skill同步了这项安全诊断行为。第7节文件清单仍适用，安全检查由4项增为5项。

### 10.4 最终离线回归与验收

最终Maven命令和结果在完成后记录于下表；所有均为Java8并禁用真实IT，不再发送ERP请求。

| 检查 | 结果 |
| --- | --- |
| 执行前 `mvn -o -q -pl lixin-common-capability-digiwin-e10 test` | 81/81通过（原76+安全5） |
| `mvn -o clean test` | 288/288通过，0失败/错误/跳过；E10 81、微信131、OSS21、网易29、天气13、WxPusher12、all1；未选中真实IT |
| 独立模块 `mvn -o -q -pl lixin-common-capability-digiwin-e10 package` | 成功，81/81通过，未执行真实IT |
| `git diff --check`、受保护文件哈希 | 通过；E10通用源码、父POM、AGENTS、WxPusher既有修改及catalog与初始哈希一致 |

**NO-GO：目标真实只读查询未执行成功。** 已确认Java Client能到达指定HTTP入口并解析该次失败响应、保留正确失败类别；尚不能确认Header/摘要认证接受、候选Body正确或成功rows解析。与官方工具只有历史成功描述的对照，不能在身份/Body未对齐情况下推定Client协议缺陷。没有ERP写入操作、自动重试、翻页、其他账套探测或通用协议补丁。完成离线回归及本报告后停止。


## 11. Phase 2.1 — 失败归因与诊断增强

日期：2026-10-17，Asia/Shanghai。本轮只读历史配置/元数据、修改test诊断辅助代码、执行离线回放。**真实ERP请求新增0次；此前真实查询仍NO-GO，根因BLOCKED；本轮诊断交付的GO仅代表离线功能验收，不代表授权真实调用。**

### 11.1 版本、保护与证据来源

检查时仓库main，HEAD `388b8e83d89eb84042e2816344ff8ba51d8874ab`。任务开始时Phase 1/2交付处于暂存状态，后续只读观察到HEAD已更新到上述提交且这些文件不再暂存；本Agent未执行git add/commit/reset。WxPusherRealSendIT的既有修改保留。对任务开始后的文件快照计算SHA-256，最终只允许本节清单中的任务文件变化；通用main源码、既有测试、POM、AGENTS、catalog及无关修改保持不变。

证据来源：

- **S（源码）**：ktg-mes的dev/YWMS配置、DiGiHost/DiGiService、HeaderUtils、OApiHttpUtils、OApiRequestUtils/Parameter/Condition/Order，以及本仓库Client/test源码。ktg-wheel不作为依据。
- **C（用户指定的catalog）**：根目录 `digiwin_e10_oapi_catalog.csv:611` 与 `digiwin_e10_oapi_catalog.json:15077` 对应目标领退料Query。CSV参数单元格反序列化后，与JSON参数数组逐项完全一致。
- **H（历史真实结果）**：第10节及Phase 2留存的安全输出，仅HTTP200、647ms、code=-1、空sql_code、description=WITHHELD等，不含远端原始描述。
- **T（本轮离线证据）**：127.0.0.1随机端口合成响应，不能作为ERP拒绝原因或新网关兼容性证据。
- **U（未取得）**：官方工具原始Header字节、完整Body/响应及原始IntegrationObjects.zip；用户随后提供了Header视图截图，新增图像事实见11.8。本地可见仓库/附件/Downloads/Documents/Desktop文件名检索与Spotlight未找到ZIP；用户明确允许使用根目录CSV/JSON。本轮据此使用catalog，不将其摘要冒充原始DCXML必填/type规范。

没有执行curl/端口探测、MES/ERP启动、真实IT或数据库访问；也没有为补抓旧description再请求ERP。历史原文未保存，无法通过新增诊断功能恢复。

### 11.2 官方工具参考、dev与当前Client字段对照

官方列最初采用Phase 2任务文字中转述的参考；用户随后提供实际Header视图截图，本表已按可见字段更新（11.8），仍无工具原始字节导出。敏感值只比较一致性，不列原值。dev来源为 `ktg-admin/src/main/resources/application-dev.yml:137–152`；当前Client列描述上一次临时环境注入及当前源码行为，不代表本轮真实发送。

| 字段 | 官方工具已有参考 | ktg-mes dev/YWMS | 当前Client/Phase 2 IT |
| --- | --- | --- | --- |
| endpoint | 已知目标External入口 | 与目标精确一致 | 由环境显式提供并精确限制同一TARGET；不拼路径 |
| host.ver | 有参考 | 与参考一致 | dev标量转String注入，无默认值 |
| host.prod | 有参考 | **与参考不同** | dev原值注入，不混入截图值 |
| host.timezone | 有UTC offset参考 | 文件字面量+8，时区语义一致 | timezone显式注入；Clock只生成timestamp，再按该offset格式化 |
| host.ip | 新截图可见 | 与截图一致 | dev原值注入 |
| host.id | 新截图可见为空字符串 | 一致，显式空字符串 | 保留空字符串；不生成新ID |
| host.lang | 有参考 | 与参考一致 | dev原值 |
| host.acct | 有参考 | 与参考一致 | dev原值；相同账号不证明跨账套权限 |
| service.prod | 有参考 | 与参考一致 | dev原值 |
| service.ip | 新截图为逻辑服务标识 | **与截图不同**，dev值形状为IPv4 | dev原值；Client允许逻辑标识，不强制IPv4 |
| service.id | 工具显示值有连续两个_External后缀 | **与显示值不同**；已带一个_External后缀，没有连续双后缀 | 完整dev原值，不追加、不删除后缀 |
| service.name | 本次目标e10领退料Query | 身份配置本身不固定接口名；由调用时枚举选择 | Phase 2固定完整e10目标名；不替换namespace |

绑定和构造证据：DiGiHost:15绑定 `oapi.ywms.host`，DiGiService:13绑定 `oapi.ywms.service`；其getQualifiedName:66只改写ywms/ytest服务，e10原名保留，id普通getter不补后缀。OApiHttpUtils.buildHeaders:149–155与HeaderUtils.addMd5Header:69–89使用两份Header字符串；旧MD5使用JVM默认字符集，新Client固定UTF-8，并使用同一份实际Header字符串计算/发送。旧DiGiHost.getTimestamp:105使用JVM本地LocalDateTime，新Client显式Clock+offset；两者时间格式相同，旧JVM实际时区、服务端容差并无本轮证据。

结论：**工具参考与dev属于产品、service.ip、最终service.id不同的身份配置组合**，不能混用部分字段；不能认定工具账号天然有dev账套权限，也不能认定单/双后缀哪一个正确。两套配置差异是事实，差异导致本次失败仍是未验证假设。

### 11.3 Query Body来源、差异与最小候选

源码链：OApiHttpUtils.queryService:252–267 → OApiRequestUtils.createParameter:21及createQuery:50–62 → Query.addConditionAll/addOrderAll:183–195 → Fastjson序列化 → POST。Parameter:8–24使用Integer pageSize/pageNo、Boolean getSchema/getCount（JSONField分别为isGetSchema/isGetCount）与List conditions/orders。createQuery先创建空列表，addAll逐项加入；空集合不会生成额外条件。Condition:10把fieldName映射field_name；Order:10–13把字段映射field_name/order_type。

**服务边界：** 旧OApiService:39中的领退料枚举为 `ywms.issue_receipt.query`，不是本次 `e10.oapi.picking.return.list.data.query.get`。上述通用构造代码是历史实现证据，不能据此断言官方e10接口接受相同字段名或默认值。

| 参数 | ktg-mes源码/候选值 | 根目录CSV/JSON记录 | 已知与未知 |
| --- | --- | --- | --- |
| queryProjectID | 旧Parameter没有此字段；Phase 2候选未传 | name=alias=queryProjectID，default记录为带引号QPD_001文本 | **存在差异**；无required/type标记，不能证明必须传或省略会使用默认 |
| pageSize | Integer；候选JSON数值5 | name=pageSize，alias=page_size | 实际HTTP应采用name还是alias未知 |
| pageNo | Integer；候选JSON数值1 | name=pageNo，alias=page_no | 页码基数/允许范围未由catalog证明 |
| isGetSchema | Boolean；候选false | name=isGetSchema，alias=is_get_schema | HTTP字段名与布尔语义仍待官方完整Body |
| isGetCount | Boolean；候选false | name=isGetCount，alias=is_get_count | 同上；不要求成功响应必须含cnt |
| conditions | List；候选空数组 | name=alias=conditions，default空文本 | 旧源码支持空数组；catalog未证明服务端允许为空 |
| orders | List；候选空数组 | name=alias=orders，default空文本 | 同上 |

CSV/JSON参数摘要没有数据类型、required、校验规则、DCXML上下文或HTTP映射说明；default为空不等于可选。alias与name不同也不等于当前camelCase已经被证明错误。本轮不擅自添加queryProjectID、不切换snake_case、不减少分页约束，也不修改协议底座。

Client.execute只在输入parameter外添加一次std_data.parameter；已有顶层std_data会被拒绝。新增回环测试抓取实际HTTP Body，确认输入等于std_data.parameter且无二次std_data包装，数值/布尔/空数组未改写。完整候选Body仍见第4节，来源等级为用户授权候选+旧源码，不是官方工具已确认Body。本轮未找到官方工具导出的实际Body。

**用户后续要求找无业务必填Query：** 本地共有210个method=Query记录，全部列出相同的7个通用参数名（参数元数据数组有2种，不能将所有默认值一概而论），没有找到“参数数组为空”的Query。选 `e10.oapi.item.list.data.query.get`（查询通用品号信息）作为下一次候选：catalog没有列单据号、品号等业务键；这不构成通用参数全部可省略的证明。没有权限证据证明更换接口一定成功。本轮仅选择并记录候选，IT仍固定原领退料Query，未扩展任意service入口、未实际调用新接口；下一次授权须明确目标/Body/调用预算。

### 11.4 原因矩阵与证据排序

排序按**已有差异证据强弱**，不代表根因概率。

| 层级/假设 | 支持证据 | 反对或限制证据 | 下一步验证方式 |
| --- | --- | --- | --- |
| 已证实差异：Host身份不匹配 | 工具参考与dev的host.prod不同 | acct/ver/lang/时区参考一致；不能把不同产品直接认定为无效身份 | 取得同一环境官方工具完整Header，逐字段核对；不混配置 |
| 已证实差异：Service身份不匹配 | 工具显示ID与dev不同，连续后缀次数不同；新截图service.ip为逻辑标识，与dev的IPv4不同 | dev已显式带后缀且Client未追加；无官方证据指明哪个账套适用 | 官方确认最终ID、账套存在性和授权；禁止猜测后缀或探测 |
| 已证实差异：Body不符合schema | catalog列queryProjectID且别名与候选camelCase不同；旧领退料枚举是自定义服务 | catalog没有required/type/HTTP映射；没有官方Body证明哪项被拒绝 | 取得相同目标的工具Body/DCXML映射；只改有证据的一项 |
| 未区分：服务权限不足 | code=-1与权限拒绝并不矛盾 | 无原description，HTTP200不证明认证/权限成功，也没有权限拒绝专属码 | 新授权后启用安全诊断；或获取官方工具同身份拒绝的脱敏证据 |
| 未区分：MD5不兼容 | 旧默认字符集与新UTF-8、JSON库/转义策略存在实现差异 | 回环测试证明实际发送H/S与UTF-8摘要一致；不证明网关接受 | 使用官方明确H/S字节与预期digest做固定向量比对；不先改算法 |
| 未区分：Timestamp不符合要求 | 旧本地JVM时间与新显式offset取时方式不同 | 格式均yyyyMMddHHmmssSSS，候选offset语义相同；无真实时间戳和容差证据 | 工具时间格式/时区/服务器时间容差对照；不伪造旧timestamp |
| 未区分：ERP内部执行错误 | HTTP200+code=-1可以由执行阶段失败产生 | sql_code为空既不能支持某种SQL故障也不能排除内部错误，原description缺失 | 取得安全错误摘要/官方诊断码，由ERP方核对；不用模拟场景冒充真实归因 |

对**那一次请求**可以排除“没有获得HTTP响应”“主要错误是HTTP非2xx”“无法解析必要JSON结构”“把非零execution当成功”。不能排除身份/授权、摘要、时间、参数或ERP内部错误，也不能推定请求已经进入业务查询SQL。Outcome.RESPONSE_RECEIVED只表示客户端完整收到响应。

模拟A/B两种描述在同一HTTP200/code=-1下得到不同安全摘要，说明只有code不足以区分原因；并不说明真实失败属于A或B。历史原始description已丢失，本轮没有事后恢复。

### 11.5 显式本地诊断的实现与安全边界

仅修改test范围，新增 `E10OapiLiveDiagnostics`。IT失败路径通过E10Exception.getResponse取得结构化execution和状态，不从message反解析；异常仍转换为无cause的安全AssertionError，不打印原始异常或堆栈中的远端内容。Library公共API/默认日志完全不变。

`E10_IT_DIAGNOSTICS=true`与 `E10_IT_ENABLED=true` 必须**同时精确小写true**才放开错误描述摘要；开关本身没有I/O，不能单独选中IT或发送HTTP。默认错误描述仍为WITHHELD，正常执行成功仍可显示固定SUCCESS_TEXT。

安全处理：输入超过1024个UTF-16代码单元整段隐藏，不打印前缀；控制/格式/代理及行分隔字符过滤；替换已知环境身份值、IP/URL/疑似Token/Key/Secret/Password凭据；最终只允许输出固定最长96字符的摘要。因为未知单据号/人员/混淆凭据无法靠正则可靠识别，**不输出任何远端自由文本子串**。JSON/HTTP描述、未知和无法分类内容继续隐藏。known identity若恰好等于一个可识别词组，会先被移除；数值code与已知身份完全相同也隐藏。

固定摘要如 `SUMMARY_PARAMETER_REJECTION_MENTION`、`SUMMARY_PERMISSION_REJECTION_MENTION` 只表示清理后文字命中，不是官方错误码映射，不保证否定句/复合描述中的因果含义。无法安全归类时保守隐藏，未来即使启用也可能无法给出根因，需要ERP官方诊断支持，不可为绕开隐藏而打印原文。

统一输出字段：HTTP状态（未取得时null）、elapsedMs、Reason、Outcome、executionCode、sqlCode、description安全摘要、ExecutionStatus、ItemStatus、tokenIdPresent布尔值。无结构化response时状态UNAVAILABLE；空/缺失code有EMPTY/MISSING标记。无完整Header、digi-key、请求、原始响应、账号/IP/账套、Token值、人员/单据，也不保存或上传报文。

### 11.6 离线回放、Maven与默认禁用

新增 `E10OapiLiveDiagnosticsTest` 15项执行用例，只绑定127.0.0.1随机端口，使用真实E10OapiClient和合成JSON。显式构造回环Client，不调用IT.configuredClient、不读取真实环境身份。每次测试关闭Client、deadline调度器及HttpServer。模拟描述仅用于断言，不打印真实报文。

| 场景 | 断言 |
| --- | --- |
| A 参数拒绝 | HTTP200/-1/空sql_code、EXECUTION/RESPONSE_RECEIVED、FAILURE/NOT_APPLICABLE与固定参数摘要保留 |
| B 权限拒绝 | 同样执行码得到不同固定权限摘要，无法仅靠code归因 |
| C 敏感与超长 | IP/URL/账号/账套/Token/Key/Secret/Password/控制换行/IPv6/未知人名与单号/混淆凭据无泄漏；超长整段隐藏 |
| D 正常查询 | code0、空rows、不含cnt仍成功；实际发出的Body没有重复包装 |
| E 默认禁用 | 两开关缺失/false/大小写不匹配均不放开；format本身不新增HTTP；IT环境注解保留 |
| 其他 | JSON/HTTP/未知描述隐藏；身份与词组重合、数值身份保护；无结构响应或HTTP状态；0/-1混合success/error保持独立状态且不输出业务条目 |

所有下列Maven使用Java8 `JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-8.jdk/Contents/Home`，并显式 `E10_IT_ENABLED=false E10_IT_DIAGNOSTICS=false`（唯一例外为专门验证禁用时DIAGNOSTICS=true）。-o只禁下载，真实ERP未访问的依据是只选离线测试/显式关闭真实入口。

| 实际命令 | 结果 |
| --- | --- |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test` | 96/96通过：原76、入口安全5、诊断15，0失败/错误/跳过 |
| `E10_IT_ENABLED=false E10_IT_DIAGNOSTICS=true mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10OapiLiveReadIT test` | 1项跳过、0实际执行；诊断开关单独不能启用入口 |
| `mvn -o clean test` | 303/303通过：E10 96、微信131、OSS21、网易29、天气13、WxPusher12、all1；0失败/错误/跳过，结果目录没有任何IT报告 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am package` | 成功，96/96通过；测试进程XML确认Java 1.8.0_504；测试辅助代码不进入运行JAR |
| `git diff --check`、新增文件空白/冲突检查、受保护文件哈希 | 通过；只有本节6个文件增量，保护文件保持不变 |

### 11.7 修改文件、兼容性与下一次前置条件

| 本轮文件 | 改动 |
| --- | --- |
| E10 test包 `E10OapiLiveReadIT.java` | 调用安全格式化器输出完整分类维度，默认不放开原文 |
| 同包新增 `E10OapiLiveDiagnostics.java` | 双开关、身份清理、固定安全摘要、结构化格式化，纯本地无I/O |
| 同包新增 `E10OapiLiveDiagnosticsTest.java` | 15项回环/安全用例 |
| README.md | 追加Phase 2.1诊断开关/限制/不自动调用说明 |
| skills/digiwin-e10-client-usage-skill.md | 同步实际诊断契约、候选接口与元数据边界 |
| 本报告 | 追加本节，保留历史失败事实及旧交付时间线 |

README与Skill受影响且均已同步。未修改通用Client/main源码、协议/错误分类/公开API/依赖，未修改MES业务代码或ktg-mes、catalog、父POM、AGENTS及既有WxPusher改动。日志行格式属于测试工具的兼容性变化；仅增加测试级环境开关，不影响Library配置。

下一次真实联调仍须**新的明确授权**：确认原领退料目标或通用品号候选、同一整套身份/最终service.id与只读权限、最终Body字段映射及queryProjectID处理、第一页≤5条与一次请求预算，再决定是否双开关启用安全摘要。固定当前IT目标未改，不能假定已切换为品号查询；不自动尝试另一账套/Body，也不以诊断开关视作调用授权。

本轮回滚：仅撤销上述6个文件本轮增量，删除两个新增test辅助文件，保留已提交/已有Phase 1/2交付与用户无关修改。没有迁移、业务接口、Starter、Base-MES、Token、数据库、ERP写入、发布或部署。

**结论：本轮诊断准备与离线验收GO；历史真实查询继续NO-GO，根因BLOCKED。** 已知差异已列出但不足以断言因果。真实ERP新增请求0次，完成后停止，等待新的明确授权。


### 11.8 用户新增实际Header截图对比

本轮用户随后提供官方工具的实际请求Header与服务名截图。已查看原图并在本地只比较dev字段相等性，未复制图片到仓库、未转录完整Header/摘要/身份值。以下补充取代本节早期“host.ip、host.id、service.ip无像素证据”的未知状态；不改变第10节真实调用事实。

| 对比项 | 新截图与dev/Phase 2临时注入的比较 | 结论边界 |
| --- | --- | --- |
| endpoint、service.name | 相同目标网关；相同完整领退料e10查询服务名 | 可排除“截图选中另一查询服务”的差异；不能证明身份权限 |
| host.ver/ip/id/lang/acct | 逐字段一致，id均为空 | 账号相同不代表整套调用身份一致 |
| host.timezone | +8的语义一致 | Client每次生成timestamp；旧Spring绑定后字符串未运行复核 |
| host.prod | **不同** | 配置来源差异，未证明谁适用于当前账套 |
| service.prod | 一致 | 仅产品字段一致 |
| service.ip | **不同**：截图为逻辑服务标识（带命名空间），dev为IPv4 | Client传原值且允许两种形状；禁止把它当作必须等于网关IP的字段 |
| service.id | **不同**：截图显示连续两个_External后缀，dev仅一个 | 截图输入账套与最终Header的值也不相同；禁止自行按工具规则补后缀 |
| Content-Type / digi-type / digi-data-exchange-protocol | 均与Client固定值一致 | 不证明digi-key校验通过 |
| digi-key | 图中显示摘要，未输出/复用/按OCR字符复算 | 身份、timestamp或JSON字符串变化后摘要变化是正常结果；不能仅比较digest值认定算法错误 |
| timestamp | 截图可见2018旧日期前缀，与界面2026历史条目不同 | 不将它当作新请求的可复用timestamp，也不据小图猜测完整位数/格式错误；需确认工具是否动态生成、服务端容差 |

截图顶端“E10 API服务IP”输入控件与Header中service.ip应分别核对，发包依据是Header原值；其名称不意味着必须为数字IP。截图仅展示Header页，没有提供本轮所缺的Body或execution.description，无法补回真实失败原因。

新增图像证据把已确认身份差异收敛为 **host.prod、service.ip、service.id三项**。它们都来自Phase 2采用dev整套身份，而不是Client自动改写。仍不能从差异直接断言本次-1是认证、签名或权限问题；需要同一身份下官方工具成功证据或后续另行授权的安全诊断。本轮没有混合配置、修改IT身份或发起任何真实请求。


## 12. 后续明确授权：受控只读尝试与实际Header捕获

2026-10-17约12:52–13:01 CST，用户明确要求“尝试直到调用成功”，此为Phase 2.1禁止真实调用之后的新授权，未把之前的禁止访问阶段改写为已调用。本轮仍只读、第一页≤5、无写入/账套猜测/自动重试；每次IT仅一个execute，由人工逐次记录。HEAD仍388b8e83d89eb84042e2816344ff8ba51d8874ab，前述未提交增量保护保留。

### 12.1 当前服务与请求

用户允许选任一不需要业务键的Query，因此当前IT固定为 `e10.oapi.item.list.data.query.get`（查询通用品号信息）。根目录catalog归属：**OAPI_IM → OAPI_IM_ITEM → Query**。原截图领退料服务归属OAPI_MO/OAPI_MO_ISSUE_RECEIPT，两者不混淆。

三次请求采用用户实际Header截图的整套身份字段，除动态timestamp/摘要及选定service.name之外按截图值；相同字段从dev读取前验证一致，三处差异按截图原值覆盖。没有新增身份或推导后缀，没有输出完整Header。endpoint仍为指定External入口。三次真实请求均为通用品号Query，**没有在本轮重调领退料服务**。

| 本轮人工尝试 | 相对前次改动 | 真实结果 |
| --- | --- | --- |
| 1 | 新选品号Query；截图整套身份；原6项camelCase候选Body | HTTP200，483ms，code=-1，sql_code空，EXECUTION/RESPONSE_RECEIVED，FAILURE/NOT_APPLICABLE，描述未分类 |
| 2 | 请求不变，仅增强固定词典诊断 | HTTP200，228ms，其他分类相同；描述命中SERVICE,RUNTIME，无参数/权限等根因证明 |
| 3 | 仅增加catalog默认queryProjectID=QPD_001 | HTTP200，419ms，其他分类相同；仍命中SERVICE,RUNTIME |

最后实际发送的完整Body：

```json
{"std_data":{"parameter":{"queryProjectID":"QPD_001","pageSize":5,"pageNo":1,"isGetSchema":false,"isGetCount":false,"conditions":[],"orders":[]}}}
```

曾准备按catalog alias改为snake_case，只进行本地代码/测试准备，用户随后要求优先核对Header，**未将该变体发给ERP**，已恢复为上面的最后真实Body，供官方工具逐项复现。当前真实请求新增3次，连同历史Phase 2一次累计4次，均失败。没有扩大页码/页大小、读其他页或输出业务数据。

### 12.2 摘要与实际Header核对

用户进一步要求比较实际生成的Header和截图，而不只是配置。因此新增显式选择的 `E10OapiHeaderParityIT`，在**回环HTTP服务**捕获真实E10OapiClient实际发送的6个业务Header。采用截图已确认字段，分别为截图领退料服务和当前品号服务各做一次本地捕获。成功Fixture仅为本地响应，不计ERP成功。

实际命令：Java8、E10_IT_ENABLED=true（仅用于显式选中的本地Header测试），`mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10OapiHeaderParityIT -Dsurefire.forkedProcessTimeoutInSeconds=20 test`，2项通过。该类硬编码回环endpoint，不读取E10_IT_ENDPOINT作为发送目标，两个请求均未访问ERP。

核对结果：host/service各字段与截图配置/选定服务一致；JSON原字符串与构造预期一致；Content-Type/digi-type/交换协议一致；timestamp由显式Clock按offset生成，17位；**以服务端实际收到的H、S原字符串拼接的UTF-8字节计算MD5，再转大写，与实际digi-key完全一致**。只输出布尔结论和服务名，JUnit断言也不打印expected/actual身份值。

截图digest依赖其自身H/S/timestamp，不能拿新timestamp下的digest与旧截图逐字符强行要求相等；截图没有提供可无损复制的原始Header字节，本轮不按OCR猜测空格/字符后复算截图digest。尝试本机Vision OCR未成功取得可靠文本，不据此推断截图timestamp位数。现有证据证明当前客户端发送与摘要自洽，**尚未证明目标ERP接受摘要或身份**。三次失败也不能反推出MD5必然错误。

### 12.3 本地验证异常及当前等待状态

在准备未发送的alias变体时，一次模块回归挂在既有E10OapiClientTest.teardown的JDK8 HttpServer关闭路径。线程栈显示主线程等待HttpConnection锁，工作线程停在SocketChannel preClose0；没有在此路径访问ERP。仅结束本轮拥有的两个测试JVM/Maven进程，没有修改Client/旧测试或停止其他应用。该次退出143，不能计为测试通过或认定Client协议故障；此前97项离线测试通过记录保留；恢复最后实际发送的camelCase候选Body后，Java8模块最终复验97/97通过（76+5+16），0失败/错误/跳过。命令 `E10_IT_ENABLED=false E10_IT_DIAGNOSTICS=false mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test -Dsurefire.forkedProcessTimeoutInSeconds=30`，退出0。

新增本地diagnostics固定词典indicators及1项回放测试；当前源码测试总数预期97（原76+入口安全5+诊断16）。新增HeaderParityIT默认不由普通Surefire选择；README、Skill同步了当前品号服务、queryProjectID、Header捕获和固定标签语义。通用Client/main源码、依赖、ktg-mes未改；没有ERP成功实证。

用户表示会在OAPI工具中验证当前服务。已告知其准确模块OAPI_IM、类型OAPI_IM_ITEM、Query方法、完整service.name以及最后实际Body。**当前暂停追加真实调用，等待官方工具的执行码和脱敏描述/Body对照；本地Header/MD5自洽已确认。** 根因与真实调用结论仍为NO-GO/待对照，不能声称已达到“调用成功”。


### 12.4 用户提供原始Header文本后的精确MD5核对

用户随后提供了官方工具请求的原始digi-host、digi-service和digi-key文本（对应OAPI_IM_ITEM品号Query）。仅在内存使用原文，未把实际身份Header或digest复制进仓库。

直接计算 `UPPER_HEX(MD5(UTF8(原digi-host字符串 + 原digi-service字符串)))`，与用户给出的digi-key**完全一致**，没有附加secret、Body、URL或分隔符。两份原字符串均为ASCII，所以这份向量不能区分UTF-8与其他ASCII兼容编码；它支持当前MD5拼接/大小写规则，不能证明非ASCII场景编码。

本次文本也消除了截图OCR不确定性：用户提供的timestamp确为16位数字；当前Client生成yyyyMMddHHmmssSSS格式的17位新timestamp。相同的其余字段与字段顺序、紧凑JSON序列化在12.2实际回环捕获中已核对；新timestamp会使H及digest随之改变，不应要求与用户这份旧向量digest相等。不能据此认定16位或17位哪一种为服务端必填格式，也未擅自修改Client或重放旧timestamp。

当前等待这次官方工具对应的execution.code、脱敏description及Body参数，以确认该向量对应的执行结果，并按同条件继续受控联调。此前真实三次请求仍失败，未因MD5自洽就改判成功。新增请求数仍为3（本授权轮），本节无ERP请求。


## 13. 官方成功Body到Java真实成功：问题闭环

### 13.1 新增官方工具成功证据

用户提供同一品号Query的实际工具Body和成功响应：HTTP Body字段为 `page_size/page_no/is_get_schema/is_get_count/conditions/orders`，未包含queryProjectID；execution.code为字符串0、sql_code为空、description为固定成功文本，parameter.rows为对象数组。用户样例使用page_size20并包含真实业务内容/人员信息，本仓库**没有复制或保存这些业务行、人员、token_id值或完整响应**。

这份证据将此前catalog name/alias歧义收敛：对本次 `e10.oapi.item.list.data.query.get`，工具成功使用alias形式的snake_case字段。不能扩展成所有OAPI自动改名策略，也不把未传queryProjectID的成功推定为其他接口的可选性规则。

### 13.2 最小修正和真实复验

只修改显式IT的parameter结构，和用户成功Body保持一致，page_size从20降为本轮规定上限5，仍只查询第一页。更新入口安全测试，明确断言6个字段、snake_case名、数值/布尔/数组类型及不传queryProjectID。通用Client不变：仍是JsonNode原值、std_data.parameter一次包装、当前Clock生成17位timestamp、实际Header H+S的UTF-8大写MD5，不提供额外认证或重试。

最终发送的完整Body（不含敏感业务数据）：

```json
{
  "std_data": {
    "parameter": {
      "page_size": 5,
      "page_no": 1,
      "is_get_schema": false,
      "is_get_count": false,
      "conditions": [],
      "orders": []
    }
  }
}
```

目标仍为用户指定External网关；完整身份为已核对的截图/原始Header组合，原值传入，不猜测账套或后缀。服务固定OAPI_IM / OAPI_IM_ITEM / Query → `e10.oapi.item.list.data.query.get`。

执行时间2026-10-17约13:04 CST（终端记录13:04:25）；Java8显式单次IT命令为 `mvn -o -q -pl lixin-common-capability-digiwin-e10 -Dtest=E10OapiLiveReadIT test`，本轮第4次人工调用，退出0。环境身份只在进程内传递，不输出Header/摘要/正文。

| 实际观察 | 成功结果 |
| --- | --- |
| HTTP | 200 |
| 时间 | execute返回时元数据259ms，全部内存校验完成261ms；非纯网络RTT |
| execution.code / sql_code | 字符串0 / 空字符串 |
| description | 固定成功文本（仅输出SUCCESS_TEXT） |
| token_id | 存在，值未输出/保存；不是认证Token |
| Reason / Outcome | 正常返回NONE / RESPONSE_RECEIVED |
| ExecutionStatus / ItemStatus | SUCCESS / NOT_APPLICABLE |
| rows | 数组，5条，5个对象；未要求cnt存在 |
| 保留校验 | 完整parameter树与原始JSON解码树相同；sql_code/description/token_id与原文节点值相同 |
| 资源/行为 | 一次execute，try-with-resources关闭；没有重试/跳转/后续翻页或写操作 |

本授权轮累计4次真实查询，前三次失败、第4次成功；加历史Phase 2一次，跨阶段累计5次。成功后停止ERP请求，没有为额外证明再运行负例或重取数据。

### 13.3 对“之前为何失败”的证据结论

**最近本授权轮的关键原因是IT入参使用了错误的wire字段名。** 截图身份下，品号Query使用camelCase候选（无queryProjectID）失败；增加catalog默认queryProjectID后仍失败；改用用户官方成功报文的snake_case且不传queryProjectID后成功。字段名及queryProjectID的实际处理应以具体服务成功Body为准，不能照搬旧自定义ywms查询的Java DTO属性名。

Header身份、MD5公式、17位新timestamp和通用Client协议没有在成功前改变，因此当前品号服务接受这套Header与摘要，17位当前时间戳也没有阻断此次成功。用户16位旧工具向量仍只作为其自身摘要自洽的样本，不需要为了匹配旧digest修改SDK。

不作过度归因：没有ERP端失败堆栈，不能声称已证实具体空指针/反序列化内部异常；此前描述只有SERVICE/RUNTIME文字命中，也不是官方错误码。最早Phase 2使用的是另一套dev身份和领退料服务，存在host.prod/service.ip/service.id差异；本次成功不能证明那一次只有同一Body原因，也没有对原领退料服务做新的成功验收。

### 13.4 最终离线验收与文件边界

所有离线命令使用Java8 Corretto1.8.0_504，显式E10_IT_ENABLED=false、E10_IT_DIAGNOSTICS=false；-o禁下载，测试只用回环。默认命名规则不选任何IT。

| 实际命令/检查 | 最终结果 |
| --- | --- |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am test -Dsurefire.forkedProcessTimeoutInSeconds=30` | 97/97，0失败/错误/跳过；真实调用前通过 |
| `mvn -o clean test -Dsurefire.forkedProcessTimeoutInSeconds=30` | 304/304，0失败/错误/跳过；E10 97、微信131、OSS21、网易29、天气13、WxPusher12、all1；没有IT报告 |
| `mvn -o -q -pl lixin-common-capability-digiwin-e10 -am package -Dsurefire.forkedProcessTimeoutInSeconds=30` | 成功，97/97通过；JAR所有class major52，不含真实IT/诊断辅助类 |
| `git diff --check`、保护文件哈希、JAR不含测试入口 | 通过；main源码/POM/AGENTS/catalog及用户WxPusher修改哈希一致，ktg-mes仍干净 |

本授权轮修改：E10OapiLiveReadIT（固定品号服务及成功Body）、E10OapiLiveReadSafetyTest（wire schema/5条限制）、E10OapiLiveDiagnostics及其Test（固定indicators及1项测试），新增E10OapiHeaderParityIT（仅本地捕获），同步README、E10 Skill与本报告。之前Phase 2.1增量和用户WxPusher未提交修改全部保留，不重置任何文件。

未修改通用Client/main源码、公开API、依赖、POM、AGENTS、catalog或ktg-mes；未新增业务Client/DTO、Starter、Token、数据库、MES Adapter或写接口。README与skills/digiwin-e10-client-usage-skill.md已同步当前事实，没有把试验旧候选当作当前成功协议。

### 13.5 验收结论

**GO，仅限该身份、该External入口、该品号Query的一次有界只读成功，以及最终离线回归。** HTTP/code/rows/保留校验及Header/摘要获得本次目标网关的成功运行证据；原始业务响应不落盘。任务“尝试直到调用成功”已达到，不再请求ERP。

仍未验证：原领退料Query和其他接口/账套；生产权限/版本全集；非ASCII Header摘要和字符转义；timestamp容差/防重放；完整业务错误码全集；HTTPS/代理；写入幂等、重试与未知结果核对。不能将本次成功泛化为所有OAPI协议、写操作或生产发布批准。无commit、push、tag、install/deploy或发布。


命名规则补充：本次已验证的Query中，catalog的name是元数据参数名，alias对应外部HTTP JSON字段名，例如pageSize→page_size、pageNo→page_no、isGetSchema→is_get_schema、isGetCount→is_get_count。应按alias原值构造parameter，而非机械按命名风格转换；alias不变的字段仍用原名。default表示元数据中的默认记录，不代表必须强制发送。此结论由用户成功Body与Java真实复验共同支持，其他接口需对应wire schema确认；Library仍保持JsonNode字段不变。
