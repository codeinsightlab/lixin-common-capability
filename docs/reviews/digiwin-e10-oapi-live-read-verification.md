# 鼎捷 E10 OAPI Phase 2 只读协议联调记录

日期：2026-10-17，Asia/Shanghai。当前结论：**NO-GO（已执行一次真实只读请求，HTTP 200但execution.code=-1）**。最初配置阻塞记录保留于第1–9节，后续真实证据与最终结果见第10节。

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
