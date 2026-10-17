# 项目不足与接入可靠性审查

审查日期：2026-10-17。目标：从个人能力沉淀及 AI 复用的角度，检查已有实现能否可靠复用。本次不实现修复、不修改公共契约、不访问真实第三方。

## 1. 范围与证据

- 静态扫描：父子 POM、五个 Starter 的入口与自动装配、Provider、错误转换、测试、README、Skill，以及 E10 通用传输实现。
- 本地验证：五个 Starter + all-starter 的既有测试，以及 `/private/tmp/CapabilityReviewProbe.java`、`/private/tmp/CapabilityNetworkProbe.java` 中的合成输入和回环 HTTP 探针。
- 未验证：真实微信、阿里云、网易云信、高德、WxPusher、ERP；生产部署；Boot 3/4 与其他 JDK 组合；依赖漏洞和第三方最新协议。
- 环境：macOS / aarch64，Amazon Corretto 21.0.4，Maven 3.9.10。Java 8 source/target 不等于本轮在 Java 8 运行。
- 初始工作区已有 README、六份 Skill 的修改，以及未跟踪的 E10 Gateway / Request / Response / 测试 / 生成脚本。扫描期间 E10 文件和测试报告仍有外部变化；不将这部分开发中内容判为稳定版本缺陷，不改动它们。
- 已检索 docs/ 内容与文件名；doc/、knowledge/ 不存在。现有报告专注 E10，本报告记录跨模块质量问题，避免混入其历史联调时间线。

以下“已复现”均为本地合成输入或回环实验，不代表观察到真实第三方曾返回这些异常报文。

## 2. 优先修复的问题

### F1 · P1 · 天气解析把畸形数据包装为成功【已复现】

位置：[AmapWeatherParser.java](../../lixin-common-capability-weather-spring-boot-starter/src/main/java/com/lixin/capability/weather/parser/AmapWeatherParser.java#L24)，重点第24–40行。

只校验 lives 是非空数组，不校验第一项是否为对象，也不校验任何天气关键字段。`clean()` 把缺失值变为空字符串，随后固定 success=true。

探针输入：

```json
{"status":"1","lives":[{}]}
{"status":"1","lives":[null]}
{"status":"1","lives":[42]}
```

三者均得到 success=true、city 为空。Service 还会把这些结果作为成功数据缓存。现有 `missingFieldsDoNotProduceNullDirtyValues` 测试明确允许部分字段缺失，没有覆盖整项无效的情况。

建议：明确最小有效响应字段，首先校验 live 为对象；关键结构或字段缺失抛 WeatherParseException，经现有 Service 转为失败结果。可选字段可以继续为空，但不能把“没有天气数据”标成查询成功。

### F2 · P1 · WxPusher 缺少发送明细仍返回成功【已复现】

位置：[OfficialWxPusherProvider.java](../../lixin-common-capability-wxpusher-spring-boot-starter/src/main/java/com/lixin/capability/wxpusher/provider/OfficialWxPusherProvider.java#L66) 第66–82行；[DefaultWxPusherService.java](../../lixin-common-capability-wxpusher-spring-boot-starter/src/main/java/com/lixin/capability/wxpusher/service/DefaultWxPusherService.java#L148) 第148–174行。

Provider 把 null data 转为空列表，并跳过 null 明细；Service 先依顶层 code/success 标为成功，再仅检查现存明细里的非空失败码，没有检查明细缺失或无法分类。

用假的 SDK Gateway 返回 `new Result<>(1000, "fixture success without data")`，请求包含一个明确 UID，实际结果 success=true，并输出发送成功日志。

建议：区分“顶层接受”“可确认的发送任务结果”和“响应结构不完整”，按 UID/Topic 的实际协议分别校验结果，不能统一套用不适合 Topic 的条数规则。先补 null/空明细、缺失状态码、部分失败的反例，再调整成功判断。这里的成功也只能表示服务端接受/任务创建，不能提升为用户已收到。

### F3 · P2 · OSS 返回的 objectKey 无法直接用于后续操作【已复现】

位置：[DefaultLixinOssClient.java](../../lixin-common-capability-oss-spring-boot-starter/src/main/java/com/lixin/capability/oss/client/DefaultLixinOssClient.java#L150)，以及第59、65、92行。

上传返回物理 key，所有后续输入又无条件拼接 object-key-prefix：

```text
配置前缀 dev/
上传输入 file.png → 返回 dev/file.png
将返回 key 用于 generateUrl → dev/dev/file.png
```

同样会影响 deleteObject：调用方可能拿返回 key 删除错误位置，却未删除原对象。这是“逻辑 key / 物理 key 未区分”的契约问题，不能只靠让调用方记住去掉前缀。

建议：明确输入输出 key 的统一语义；需要兼容时显式区分逻辑 key 与完整 key，并同步 DTO、README、Skill。不要简单用 startsWith 去前缀，否则可能改变合法业务 key。

### F4 · P2 · 网易云信响应缺账号标识时使用请求值补齐【已复现】

位置：[NeteaseImHttpAccountProvider.java](../../lixin-common-capability-netease-im-spring-boot-starter/src/main/java/com/lixin/capability/netease/im/provider/netease/NeteaseImHttpAccountProvider.java#L95) 第95–109行。

创建账号的合成响应 `{"code":200,"info":{"token":"fixture"}}` 缺少 accid，Provider 用请求里的 accid 填入，然后正常返回。调用方无法分辨账号标识来自响应还是本地推断；Skill 第191行却声明 missing accountId 抛解析异常。

建议：分别明确 create/update/refresh 的实际响应要求。对于必须返回账号标识的接口，缺失即失败；若某个官方接口本就不返回账号字段，应显式说明“请求账号”来源，不能用统一兜底伪装成已解析响应字段。未在本轮查询最新官方协议，因此不宣称三个接口必须使用完全相同的要求。

### F5 · P2 · 天气缓存暴露可变对象，调用方能污染后续结果【已复现】

位置：[LocalWeatherCache.java](../../lixin-common-capability-weather-spring-boot-starter/src/main/java/com/lixin/capability/weather/cache/LocalWeatherCache.java#L22) 第22–39行；WeatherResult 提供所有字段的 setter。

put/get 直接存取同一个 WeatherResult 实例。探针通过一次 get 修改 city，下一次 get 得到的也是被修改后的值。真实 Service 同样把刚缓存的原对象返回给调用方，因此业务层修改返回 DTO 就会修改共享缓存。

建议：缓存不可变快照，或在读写边界防御性复制。还应关注容量：当前 Map 没有上限，过期项仅在同 key 被再次访问时清理；大量不同 key 的成功查询可能长期保留过期项【静态风险，未做内存压力测试】。

### F6 · P2 · 部分 HTTP 传输缺少整体预算与响应大小限制【源码 + 回环复现】

位置：[JdkAmapWeatherHttpTransport.java](../../lixin-common-capability-weather-spring-boot-starter/src/main/java/com/lixin/capability/weather/provider/JdkAmapWeatherHttpTransport.java#L16)、[JdkNeteaseImHttpTransport.java](../../lixin-common-capability-netease-im-spring-boot-starter/src/main/java/com/lixin/capability/netease/im/provider/netease/JdkNeteaseImHttpTransport.java#L16)。

两个实现只设置 connect/read timeout，响应通过 ByteArrayOutputStream 一直读到 EOF，无总字节上限或整体截止时间。

回环服务器每150ms返回1字节：天气配置 timeoutMillis=250 时，请求在约619ms后仍正常完成。这证明该配置不是整体时限；持续滴流可能长期占用调用线程【持续无限滴流未运行】。

网易云信也未显式设置重定向策略；回环 POST 遇到302时实际访问了第二个回环服务器。这里只证明自动跟随，没有证明凭据被转发。对于固定 API 接入，应明确是否允许改变目的地及方法，而非继承 JVM 默认行为。

建议：分别声明连接/读等待/整体调用预算，限制响应大小并明确重定向策略。E10 已有整体截止时间、响应上限和禁止重试/重定向的实现，可参考其边界设计；不要求为此提前抽象统一框架。

### F7 · P2 · 结果化失败时丢失诊断链【源码事实】

位置：[DefaultWeatherService.java](../../lixin-common-capability-weather-spring-boot-starter/src/main/java/com/lixin/capability/weather/service/DefaultWeatherService.java#L60) 第60–63行；[DefaultWxPusherService.java](../../lixin-common-capability-wxpusher-spring-boot-starter/src/main/java/com/lixin/capability/wxpusher/service/DefaultWxPusherService.java#L85) 第85–99行。

天气捕获 RuntimeException 后仅返回固定 message，无日志、稳定错误分类或 cause；WxPusher 仅记录 e.getMessage()，将异常链折叠为失败结果。返回 success=false 本身是已约定语义，问题在于无法追溯网络故障、协议异常还是编程错误。

建议：保留失败结果语义，补充稳定分类和关联 ID，在受控日志中保留必要异常链。不能直接把含凭据/原始响应的异常堆栈或 message 无差别输出；需要先明确脱敏边界。

### F8 · P2 · 真实推送测试带有固定收件人默认值【源码事实】

位置：[WxPusherRealSendIT.java](../../lixin-common-capability-wxpusher-spring-boot-starter/src/test/java/com/lixin/capability/wxpusher/integration/WxPusherRealSendIT.java#L18) 第18–33行及 getTargetUid。

显式选择真实 IT、提供启用开关和 Token 后，即使未配置收件 UID，也会回退到源码中的固定 UID。复制到另一个环境后，操作者可能意外向原收件人发送真实消息。

建议：移除真实目标默认值，要求操作者明确提供收件目标，缺失则发送前失败或跳过。普通 mvn test 不选择该 IT，本次没有执行真实发送，也不在报告中复制目标值。

## 3. 对“个人沉淀 + AI 复用”更关键的工程缺口

### G1 · 验证记录尚未形成统一索引

已有 README、Skill、Mock 测试和部分真实联调报告，但缺少按模块统一维护的“版本/环境/验证层级/对应测试命令/真实验证范围”索引。E10 的证据记录较详细，其他模块缺少同等可发现的入口。

建议维护一张小表，让 AI 明确看到哪些仅 Mock 通过、哪些有真实成功证据、哪些仍未知。不能因为存在 Skill 或历史使用经验就默认所有能力都完成了真实验收。

### G2 · 测试数量不等于契约覆盖

五个 Starter + all-starter 的207项测试通过，但本次合成反例仍复现 F1–F5。天气现有测试甚至把缺字段结果作为成功样例；WxPusher Provider 测试仅覆盖正常映射和顶层失败码。

建议优先补异常响应、输入输出往返、返回对象隔离等契约反例，再增加正常路径样例。不要为了扩大数字重复测试 getter/setter 或镜像实现。

### G3 · Boot 兼容性与持续验证不足

源码保留两种自动装配注册入口，但父 POM 的测试基线仍是 Boot 2.7.18；仓库扫描未发现 CI 工作流、Boot 3/4 测试矩阵或独立消费样例。当前“注册机制存在”与“消费项目能运行”之间仍有验证空档。

建议明确实际维护的 Boot/JDK 组合，先建立最小消费应用的自动装配验证，再按实际需要扩展矩阵。未查询最新版本/漏洞，不据版本号直接认定现有依赖有漏洞。

### G4 · 部分配置是兼容占位，容易形成错误预期

WxPusher 的 base-url/connect-timeout-ms/read-timeout-ms 当前不参与官方 SDK 构造。README 和 Skill 已披露此限制，因此这是可运维性不足，不能再次算成未披露缺陷。将来可删除/弃用无效配置，或采用支持这些配置的内部传输实现；取舍应以实际接入需求为准。

## 4. 本次测试记录

| 检查 | 结果 | 边界 |
| --- | --- | --- |
| `mvn -o -q test` | 首次运行退出1；E10 当次98项中1项 ClassNotFoundException：OapiAmGateway | 未跟踪的 Gateway 测试正在开发；reactor在E10停止，不能称全量通过，也不能据此断言已提交底座回归失败 |
| `mvn -o -q -pl lixin-common-capability-wechat-spring-boot-starter,lixin-common-capability-oss-spring-boot-starter,lixin-common-capability-netease-im-spring-boot-starter,lixin-common-capability-weather-spring-boot-starter,lixin-common-capability-wxpusher-spring-boot-starter,lixin-common-capability-all-spring-boot-starter test` | 退出0，共207项：微信131、OSS21、网易29、天气13、WxPusher12、all1 | 本轮所运行六模块；没有选择真实IT |
| CapabilityReviewProbe | F1–F5均复现 | 合成JSON、SDK/HTTP替身、本地对象；没有真实第三方请求 |
| CapabilityNetworkProbe | 302跟随、250ms读等待不限制619ms总耗时均复现 | 仅127.0.0.1随机端口 |

Maven 日志：`/private/tmp/common-capability-review-maven.log`、`/private/tmp/common-capability-review-starters.log`。探针与日志为临时诊断产物，不是项目公共 API 或正式回归用例。

由于扫描期间存在并行编辑，E10 target 测试报告后来发生变化；报告目录中的最新计数不能冒充本次 Maven 命令的执行结果。未再次运行全量来追逐变化中的工作区。

## 5. 建议顺序与本轮交付

1. 先修 F1/F2 的假成功，再修 F3 的 key 契约。
2. 明确 F4 的逐接口响应规则，处理 F5/F6 的状态隔离及资源边界。
3. 补齐 F7/F8 的诊断与真实测试目标约束。
4. 最后建立验证索引、消费应用检查和自动化一致性检查，让 Skill 有持续验证的依据。

本轮只新增本报告，未修改实现代码、配置、README 或 Skill；未提交、推送、打 tag、发布或进行真实第三方验证。本次不影响 Skill，无需更新。所有发现均待修复；后续若修改公共语义或示例，必须同步对应 README/Skill。E10 正在变化的 Gateway/DTO 与当前 Phase 1 文档边界，应在其所属任务完成时重新核对，本轮不作最终合规结论。
