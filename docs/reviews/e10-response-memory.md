# E10 第二轮响应与内存审查

> 历史测量保留第二轮类名。第四轮已移除聚合容器，交换请求与响应改为独立类。当前用法见[接入示例](../../skills/digiwin-e10-client-usage-skill.md)。

## 结论与迁移

保留独立 Java 8 JAR、分组 Gateway、原始 execute 及操作专用 DTO。让类型化成功结果与底座响应脱离。保留行快照支持未知字段和原样序列化。未引入缓存、额外线程池或运行依赖。下列对照使用上一轮未提交的工作区 JAR，不能用 Git HEAD 替代。

| 对象 | 调整前持有 | 调整后持有 |
|---|---|---|
| E10OapiClient | 配置、连接池、截止任务、进行中的 POST、协议实例 | 同前。不存在按历史请求存储结果的集合 |
| E10OapiProtocol | 两个只在初始化配置的 ObjectMapper、身份与时钟 | 同前。解析时创建 execution，从新解析的根对象中取出 parameter |
| E10Response | HTTP 状态、execution、两维状态、关联 ID、原文、完整 parameter 树 | 同前。通用 execute 直接返回。Gateway 成功后可释放 |
| E10QueryResult | 引用一个 E10Response，检查 rows 并映射 | 同前。类型化构造结束后不再保留这个提取器 |
| E10OperationResult | 引用 E10Response 和逐项错误模型 | 仍供通用及异常路径使用。映射时逐项复制，避免额外复制整个 success 数组 |
| E10BusinessResponse | 引用 E10Response 并转发 getter | 抽象成功基类，持有 HTTP 状态、关联 ID、execution、逐项状态及去掉已映射数组的 metadata |
| E10QueryBusinessResponse | 继承的 source 和 result.response 指向同一个底座对象，另有 DTO 列表 | rows 列表和基类元数据。cnt 来自 metadata |
| E10OperationBusinessResponse | 底座对象和 DTO 列表 | records 列表和基类元数据 |
| QueryRow、E10Item、Contract 响应 | E10ObservedRecord.source 行快照、类型字段、嵌套 DTO | 保留。未知字段和显式 null 可从 getSource 取出，JsonValue 用于重新序列化。明细子对象和原始行仍可能重复持有局部子树 |
| E10Exception | 原因、投递结果、HTTP、关联 ID、原文、可用时含 E10Response 和 cause | 增加已知服务名。异常和底座共享原文字符串，不复制整份文本 |

原来成功结果可达路径为 `业务结果 → source → 原文 + parameter` 和 `业务结果 → rows/records → DTO → source 行`。查询另有 `业务结果 → result → 同一个 E10Response`。后者是重复引用，不算第二棵树。现在只保留行路径和 `业务结果 → metadata`。HTTP 缓冲、解码字符、原文、解析树、映射中的单行副本在处理期间仍会产生，不能将分配量当成泄漏量。响应字节缓冲直接解码有效区间，去掉 toByteArray 整体复制，已知长度初始容量至多 64 KiB，读取时仍逐块检查实际长度。

- 业务侧读取 getRows / getRecords、getCnt、getMetadata、getHttpStatus、getCorrelationId、getItemStatus、getExecution。getMetadata 返回独立副本，Query 排除 rows，交换排除 result.success。动态行字段通过 getSource 或原始 JsonNode 访问。成功 DTO 不再提供 getRawResponse、getTransportResponse、getParameter、isSuccess、getStatus、getExecutionStatus。不要把序列化后的业务 DTO 当作完整报文。
- 需要完整响应时预先选择 execute。通用 E10Response 和显式提取器由调用方持有，生命周期随调用方引用。原始提取器新增 getMetadata。业务异常、混合成功、映射错误仍保留完整可用诊断。E10Exception.getServiceName 可为空，禁止记录身份、签名、完整请求、原文或远端堆栈。超限和非法编码无完整原文。超时或断连按 Outcome 判断，UNKNOWN 不能自动重放。
- 客户端按完整 endpoint 和身份复用，单实例总连接和单路由默认均为 20，借连接和建连各 3 秒，读取 10 秒、请求网络截止 30 秒。正文默认上限 4 MiB，错误正文同限。正常关闭响应及输入流，超限先 abort，finally 取消截止任务并移出 active。close 中止未完成请求、关闭调度器和连接池。可变交换请求不要并发修改。建议从小页开始，限制同时在途的页数，逐页处理后释放。不要缓存整个响应或异常。20 × 4 MiB 不能作为堆配置依据。

## 交换模型与接入

统计依据为 scripts/e10-generated-contracts.json，按每个节点的有序 (alias, kind) 计数，忽略路径和业务含义，仅用于发现结构重复。803 个交换操作的 925 个请求节点有 285 种结构，1127 个响应节点有 541 种。171 个同时具备 Query 和 Read 的类型中，查询列与 Read 根节点的 Alias 集合完全相同的为 0。工单分别为 131 和 74 项，交集 69。库存交易单分别为 97 和 58 项，交集 56。

- 重复字段不足以证明可互换。例如 Create 的 om_site_id 在库存交易单对应 Owner_Org_PLANT_PLANT_CODE，采购退货对应 PLANT_ID_PLANT_CODE。Contract 是静态类型容器，调用时不实例化外层对象。按操作保留 Key、Data、ResponseData，避免误用交换方案和明细结构。生成器与生成文件本轮均未改。
- 13 条响应明细缺少父集合 Alias，不能沿父级类型 getter 直接访问，需查看父行原始字段。另有 8 个操作共 10 个额外属性绑定未确认，3 个缺独立模型的类型共 12 个操作保留 JsonNode。生成覆盖不等于字段必填规则、部署版本或服务权限已核实。
- [接入示例与检索](../../skills/digiwin-e10-client-usage-skill.md)覆盖工单、到货审核、采购退货审核、普通出库创建与审核、库存余额明细。分组入口可用 IDE 补全，操作签名使用公共键值或数据请求，不直接提示具体 Contract，因此检索同时返回叶子类、方法签名、具体模型、项目和字段。业务方仍决定单据类型、库存口径、审批权限和跨请求一致性。
- 只读检查 KTG-MES 的 WarehouseE10Gateway 已使用采购退货及库存交易单的 getRecords。未据此认定到货审核已接入。Base MES 的 DigiwinE10SyncPreview、DigiwinE10SyncService 和 DigiwinE10MoQueries 仍依赖上一轮移除的 Query 构造器或 getter。升级时改用 Builder，并在客户请求入参处保留页码、页长等业务限制。两个客户项目均未修改或构建。

## 测量方法

本机 Corretto 8u504，单 JVM 同时运行本地 HTTP 服务和真实 Java Client，127.0.0.1 随机端口，20 个调用线程和 20 个服务线程。服务端按 8192 字节写出。预实验整块写出大响应后 GC 堆约 173 MB，关闭 Client 和调用线程后仍约 171 MB，停止 Mock 后约 5 MB。改为分块后约 7.7 MB。正式对照两版均分块。

每版三次独立进程交替执行，表中各指标分别取中位数，前 → 后。20、100、1000 行均为 20 字段，doc_no、plan_qty 和 18 个额外字符串。末组 1000 行加长字符串，正文 4,143,873 字节。每个并发度每线程预热 3 次再测 12 次，末组为 1 次和 3 次。各规模另做一次单请求对象图遍历。每组测前显式请求 GC，表内 GC 不含测前请求。

- alloc 使用 ThreadMXBean 调用线程分配字节除以次数，包含请求构造后的发送、接收、解析、映射和读取结果，不含服务线程。与上一轮仅测映射的 2.81 MB 口径不同。
- graph 使用独立 Java agent 的 Instrumentation.getObjectSize 递归遍历从单个成功结果可达的对象，按身份去重，跳过静态字段、Class 和枚举。含共享值，不是独占 Retained Heap，未作 heap dump 支配树分析。只持有业务行时的占用不同。
- peak 为 MemoryMXBean 每 1 ms 采样及结束时的 JVM 已用堆最大值，包含 Mock、同时在途的字节、字符串、树、DTO 和未回收对象。不能精确隔离每个阶段或保证捕获瞬时最大值。GC 为各收集器次数与耗时差值。延迟含回环和结果检查，不含预热。MB 按 10⁶ 字节。

| 正文字节 | 并发 | alloc MB/次 | graph MB | peak MB | GC 次 | GC ms | P50 ms | P95 ms | 次/秒 |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 4631 | 1 | 0.185 → 0.180 | 0.090 → 0.059 | 22.8 → 21.5 | 0 → 0 | 0 → 0 | 1.50 → 1.43 | 2.91 → 2.20 | 498 → 648 |
| 4631 | 5 | 0.183 → 0.178 | 0.090 → 0.059 | 28.7 → 27.3 | 0 → 0 | 0 → 0 | 1.15 → 1.18 | 3.30 → 3.67 | 3473 → 3008 |
| 4631 | 10 | 0.180 → 0.175 | 0.090 → 0.059 | 41.3 → 38.9 | 0 → 0 | 0 → 0 | 1.50 → 1.51 | 2.60 → 2.97 | 5548 → 5491 |
| 4631 | 20 | 0.180 → 0.176 | 0.090 → 0.059 | 61.7 → 60.6 | 0 → 0 | 0 → 0 | 2.50 → 3.89 | 5.29 → 8.23 | 6074 → 4123 |
| 23672 | 1 | 0.820 → 0.763 | 0.439 → 0.287 | 20.2 → 19.9 | 0 → 0 | 0 → 0 | 0.86 → 0.92 | 1.33 → 1.27 | 1148 → 1022 |
| 23672 | 5 | 0.820 → 0.763 | 0.439 → 0.287 | 61.5 → 58.4 | 0 → 0 | 0 → 0 | 2.00 → 1.47 | 3.59 → 3.11 | 2206 → 2872 |
| 23672 | 10 | 0.816 → 0.759 | 0.439 → 0.287 | 114.3 → 107.9 | 0 → 0 | 0 → 0 | 1.87 → 1.99 | 3.20 → 3.35 | 4825 → 4449 |
| 23672 | 20 | 0.816 → 0.759 | 0.439 → 0.287 | 219.7 → 206.2 | 0 → 0 | 0 → 0 | 2.56 → 3.19 | 4.52 → 5.44 | 6674 → 5268 |
| 255873 | 1 | 7.937 → 7.627 | 4.410 → 2.853 | 107.3 → 103.7 | 0 → 0 | 0 → 0 | 3.04 → 3.19 | 3.50 → 4.31 | 319 → 290 |
| 255873 | 5 | 7.938 → 7.627 | 4.410 → 2.853 | 274.1 → 270.7 | 1 → 1 | 2 → 4 | 3.95 → 3.80 | 7.86 → 10.58 | 1004 → 1028 |
| 255873 | 10 | 7.937 → 7.627 | 4.410 → 2.853 | 521.7 → 518.5 | 1 → 1 | 5 → 6 | 7.32 → 5.56 | 12.51 → 13.65 | 1278 → 1360 |
| 255873 | 20 | 7.937 → 7.628 | 4.410 → 2.853 | 508.5 → 520.2 | 4 → 3 | 16 → 14 | 5.54 → 7.78 | 48.08 → 23.98 | 1367 → 1682 |
| 4143873 | 1 | 42.979 → 38.819 | 19.962 → 10.629 | 141.4 → 129.8 | 0 → 0 | 0 → 0 | 9.45 → 9.21 | 9.83 → 9.70 | 105 → 107 |
| 4143873 | 5 | 42.990 → 38.819 | 19.962 → 10.629 | 468.2 → 463.3 | 1 → 1 | 1 → 1 | 17.65 → 16.29 | 19.48 → 24.47 | 285 → 283 |
| 4143873 | 10 | 42.980 → 38.819 | 19.962 → 10.629 | 493.3 → 462.5 | 4 → 3 | 15 → 12 | 29.08 → 29.03 | 42.74 → 40.31 | 307 → 324 |
| 4143873 | 20 | 42.982 → 38.819 | 19.962 → 10.629 | 558.3 → 461.1 | 15 → 13 | 111 → 93 | 74.66 → 55.98 | 115.92 → 125.57 | 249 → 268 |

20 并发小页短测出现退化，追加每线程预热 100 次、测 250 次的 5000 次复验，每版三轮。20 行吞吐中位数 10007 → 9349 次/秒，P95 为 4.69 → 4.89 ms。100 行吞吐 9995 → 8519 次/秒，P95 为 4.81 → 3.27 ms。100 行三轮吞吐范围分别为 4461–10792 和 7332–13444 次/秒，波动较大。不能认定普遍提速或把差异归因于某一行代码。大页 20 并发的 P95 同样有退化。上线前按目标环境、页面宽度和并发复测。

每个矩阵进程再连续调用 3000 次，100 行、10 并发，每 500 次请求 GC 后记录一次。三轮基线约 7.73–7.77 MB，调整后约 7.72–7.74 MB，连接来源端口在持续调用阶段为 10 个。停止 Mock 后约 5.17 MB，截止线程为 0。结合连接池借用、超限回收及关闭在途请求测试，未观察到持续增长或资源未释放，不能排除长时间生产运行问题。

## 复现

使用 Java 8，在仓库根目录执行。对照基线为上一轮未发布 JAR，SHA-256 为 `91cf469eae94669072e8915e8086bfb3772a9f6864fe2baf1af44d5db7cfe94f`。实测优化版为 `d2d7bac6b951aa1a18d6a64ea8983a5505f67559937c332a2950d321b01ef655`。两份本地样品、原始 CSV 与资源检查日志放在忽略的 target/e10-round2，清理构建目录前另存。源码仓库不包含二进制基线。其他机器需提供对应 JAR。探针位于 scripts，不进入产品。

```bash
set -e
D=lixin-common-capability-digiwin-e10
W="$PWD/target/e10-round2"
mkdir -p "$W"
mvn -q -pl "$D" -am package
mvn -q -pl "$D" dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile="$W/runtime.cp"
for version in before after; do
    cp="$W/$version.jar:$(cat "$W/runtime.cp")"
    "$JAVA_HOME/bin/javac" -cp "$cp" -d "$W" scripts/E10MemoryProbe.java
    echo 'Premain-Class: E10MemoryProbe' > "$W/manifest"
    "$JAVA_HOME/bin/jar" cfm "$W/probe.jar" "$W/manifest" -C "$W" E10MemoryProbe.class
    "$JAVA_HOME/bin/java" -Xms256m -Xmx1536m -XX:+UseParallelGC -javaagent:"$W/probe.jar" -cp "$W:$cp" E10MemoryProbe
    "$JAVA_HOME/bin/java" -Xms256m -Xmx1536m -XX:+UseParallelGC -javaagent:"$W/probe.jar" -cp "$W:$cp" E10MemoryProbe steady
done
```

实际测量用 Surefire 测试类路径中的依赖 JAR，排除了 target/classes 和 test-classes。上例只使用运行依赖。每版重复三次，保留 stdout 和 stderr。协议、示例和单元测试均未调用真实 ERP。

## 复验与文件清单

- Java 8 下 `mvn -q -pl lixin-common-capability-digiwin-e10 -am package` 和 `mvn -q test` 均通过。E10 模块 172 项，失败、错误、跳过均为 0。全目录本地回环覆盖 18 组、211 类型、1022 项，含 Create、Read、Query、Confirm。额外测试覆盖成功 metadata 的隔离、未知字段、错误身份和原文保留。
- `python3 scripts/generate-e10-gateways.py --check` 通过。检索脚本对全部 1022 个服务均能解析 Java 路径。六个场景逐一读取 ZIP 定义并核对项目，两个 Query 为 QPD_001，三个审核为 Confirm_0001，一个创建为 Create_0001。
- Maven dependency:build-classpath 取 runtime 依赖后，`scripts/check-e10-doc-examples.py --self-test` 编译通过 README 5 个、Skill 4 个示例，并拒绝旧 isHttpSuccess。另以本地服务执行其中六个业务方法，按请求核对操作名、DOC_NO、stock_in_detail、分页和返回值。性能样品与最终包 3507 个 class 内容相同。没有验证客户项目编译或真实 ERP。
- 本轮生产文件为 E10ContractSupport.java、E10Exception.java、E10Gateway.java、E10OapiClient.java、E10OperationResult.java、E10QueryResult.java、response/E10BusinessResponse.java、response/E10OperationBusinessResponse.java、response/E10QueryBusinessResponse.java。
- 本轮测试文件为 E10GatewayCatalogTest.java、E10GatewayResultTest.java、E10GatewaySuccessResultTest.java、E10MoDcxmlContractTest.java、E10MoGatewayChainTest.java、E10MoObservedResponseTest.java、E10OapiMoReadProbeIT.java。最后一项只更新成功样本的结构提取，不启用真实调用。
- 文档和工具为 README.md、skills/digiwin-e10-client-usage-skill.md、本报告、scripts/E10MemoryProbe.java、scripts/find-e10.py、.gitignore。上轮已有工作区改动保留，未进行提交、推送或发布。
