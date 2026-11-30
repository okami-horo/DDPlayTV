# 防御性编程专项排查（2026-11-14）

**存在明确的过度防御。** 最直接的证据是 4 个存储实现中 26 处对内存属性 getter 的异常包装，以及最低支持 API 25 后仍保留的两套 API 23 以下密钥兼容链。另一些宽泛兜底已经产生错误行为：重建旧密钥、伪造目录层级、设置显示与持久化状态不一致、隐藏内部比较函数错误。

审计阶段仅排查，未修改生产源码、正式测试或构建配置。基线为 `5d5c23880f9118ca703edbcda3399784f102011f`。进入工作区时已有的字幕审计报告及 `activeContext.md` 变更均保留；该阶段增加此报告和对应记忆索引，验证材料留在被忽略的 `.tmp/defensive-audit-2026-11-14/`。

**后续修复（同日）**：用户随后授权创建计划并逐项修复，D01–D07 已实施且完成本地验证，见[修复计划与执行账本](../../docs/superpowers/plans/2026-11-14-defensive-coding-repairs.md)。下文保留审计基线的发现、源码行号和探针结果；当前源码及正式回归以修复账本为准。

## 发现概览

| 编号 | 优先级 | 问题 | 证据性质 |
| --- | --- | --- | --- |
| D01 | P1 | 开发者凭据实现把 Keystore 读取失败当成新密钥创建失败，可能覆盖旧密钥 | 真实生产辅助类 + 受控 Provider 复现；通用实现作为对照 |
| D02 | P2 | 115 Cloud 查询失败后编造根目录，缺失层级时缓存猜测路径 | 实际 search 调用 + 假服务复现 |
| D03 | P2 | 设置存储吞掉写入错误，使开关显示未保存的新值 | 实际 AndroidX SwitchPreference + 假 writer 复现 |
| D04 | P2 | 26 处纯属性读取被包装成可能抛异常的操作 | AST 定位 + getter 与调用链核对 |
| D05 | P2 | 列表比较器把程序错误和 AssertionError 变成“不同” | 实际 AdapterDiffCreator 调用复现 |
| D06 | P2 | 两套 Pre-M 密钥兼容链在当前最低系统版本下不可达 | Gradle 配置 + 唯一调用点证明 |
| D07 | P3 | 两处已经由循环保证非空的值再次检查 Unreachable | AST 定位 + 完整控制流证明 |

P1 按凭据不可恢复的潜在影响判断，P2 按功能错误或有意义的维护成本判断；不代表已测出线上发生频率。D07 是附带的小型清理项，不与前六类等量看待。

### D01：开发者凭据仍保留会重建旧密钥的宽泛恢复

- **位置**：[CredentialCrypto](E:/Project/DDPlayTV/core_system_component/src/main/java/com/xyoye/common_component/config/CredentialCrypto.kt:75) 的 `recoverCatching` 覆盖 `KeyStore.load`、`getKey`、256 位密钥生成整个过程，任何一步失败都会尝试在同一 alias 下生成 128 位密钥。
- **实际需求与触发**：本地保存的开发者 App ID/Secret 需要在临时 Keystore 故障后仍可恢复。读取/加载失败并不说明旧密钥不存在，也不说明当前错误是“不支持 256 位”。如果此时替代密钥生成成功，旧密文失去对应密钥。编译期注入凭据直接走 BuildConfig，不经过这条读取路径。
- **验证**：复用现有 `KeystoreAesGcmCryptoFailureTest` 的受控 Provider，先用真实 `CredentialCrypto.encrypt` 生成密文，分别令读取、加载失败。两次均观察到 128 位新密钥生成，故障解除后原密文仍无法解密。相同读取故障下，[KeystoreAesGcmCrypto](E:/Project/DDPlayTV/core_system_component/src/main/java/com/xyoye/common_component/crypto/KeystoreAesGcmCrypto.kt:75) 不生成新密钥，解除故障后可以解密。未在用户设备或真实 Android Keystore 上执行破坏性实验。
- **最小方向与复杂度**：让开发者凭据复用已修复的通用 helper，保留现有 alias、密文前缀和配置键；或仅把 128 位回退收窄到“确认没有旧密钥后的新建阶段”。已有两套真实实现且行为已经分叉，复用现有代码能减少维护量，无需新接口或加密框架。
- **与旧修复关系**：11 月 8 日修复的是通用 helper 及媒体库凭据链；本条是另一个仍在使用的开发者凭据实现，不表示原修复失效。

### D02：115 Cloud 把“不知道父目录”当成“位于根目录”

- **位置**：[Cloud115Storage.search](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/impl/Cloud115Storage.kt:499) 捕获所有 `Exception` 后返回空 breadcrumb；`buildParentPath` 把空列表解释为 `/`。[Cloud115FolderInfoCache](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/cloud115/path/Cloud115FolderInfoCache.kt:28) 又把缺失的 `paths` 改成 `listOf(folderId)`，随后缓存。
- **影响**：搜索结果的文件路径和目录层级失真；依赖父路径的字幕/弹幕同目录发现及后续路径使用存在风险。文件 ID 型 `fileUrl` 和 uniqueKey 并不因此改变，不能把本条扩大成已经观察到文件丢失或媒体身份串用。
- **验证**：假服务返回实际父目录应为 `/10/20/` 的文件 `30`。stat 抛 IOException 时，真实 search 返回 `/30`；服务恢复后返回 `/10/20/30`。另一个用例令 stat 缺少 paths，得到 `/20/30`；恢复服务后再次搜索仍为 `/20/30`，stat 调用数仍为 1，证明猜测路径被缓存。未使用真实 115 账号。
- **最小方向与复杂度**：缺失层级时保留失败或明确的未知状态；仅缓存已证实的层级。当前 [Open115Storage.search](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/impl/Open115Storage.kt:406) 已让目录解析失败向上传递，可对齐失败语义；两种 API 的数据组织不同，不需要强行合并它们。

### D03：设置写入错误被处理成无声成功

- **位置**：[MappingPreferenceDataStore.write](E:/Project/DDPlayTV/core_ui_component/src/main/java/com/xyoye/common_component/preference/MappingPreferenceDataStore.kt:116) 捕获所有 `Exception`、上报后正常返回；三个 put 方法还会对缺失 writer 直接返回。[读取方法](E:/Project/DDPlayTV/core_ui_component/src/main/java/com/xyoye/common_component/preference/MappingPreferenceDataStore.kt:99) 则把任意 reader 异常改为默认值。
- **实际需求与影响**：TV 设置要求修改生效并持久化。当前写入失败与成功没有可供调用方区分的结果，AndroidX 开关会显示新值，而存储仍是旧值；reader 的程序错误也可能显示成合法默认设置。
- **验证**：给真实 `SwitchPreference` 挂载真实 MappingPreferenceDataStore，通过假 writer 抛 IllegalStateException。点击后 `isChecked == true`，再次读取存储仍是 false。缺失 writer 的配置错误也产生同样结果。这是受控故障复现，不声称已观察到线上 MMKV 故障；本轮未发现现有生产页面必然遗漏 writer。
- **最小方向与复杂度**：内部映射/回调错误应暴露；需要恢复的实际持久化失败在设置动作边界处理，并恢复旧值或展示失败。未知的可写 key 不应静默成功。保留现有映射类即可，不需要再建通用“安全设置”层。

### D04：内存属性 getter 外有成批异常兜底

AST 找到 30 个仅调用 `filePath`、`fileName`、`fileLength` 的 runCatching 候选。其中以下 26 个位于已核对的 4 个存储实现中：

| 实现 | 数量 | 代表位置 | getter 的实际工作 |
| --- | --- | --- | --- |
| Open115Storage | 9 | [文件名读取](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/impl/Open115Storage.kt:257) | DTO 字段、字符串拼接，字段为空已在 getter 处理 |
| Cloud115Storage | 9 | [文件名读取](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/impl/Cloud115Storage.kt:309) | DTO 字段、trim、ID 选择和字符串拼接 |
| BaiduPanStorage | 5 | [文件名读取](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/impl/BaiduPanStorage.kt:211) | DTO 属性及文件名截取 |
| AlistStorage | 3 | [名称和大小读取](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/impl/AlistStorage.kt:128) | DTO 的 name 和 size 字段 |

例如 `runCatching { file.fileName() }.getOrNull().orEmpty().ifBlank { "video" }` 中，当前有效文件实现没有网络请求、磁盘读取或资源获取；缺失字段本身也不会通过异常表达。这里的异常只能来自程序不变量遭破坏等情况，变成空名称、空路径或 -1 并没有修复它。

- **证据边界**：没有把剩余 4 个候选一并判为可删除；WebDAV 有 Java 平台类型，通用 StorageVideoSourceFactory 接受多种文件实现，需要分别确认边界。也没有把“文件名确实为空时使用 video”判为错误。
- **最小方向与复杂度**：对已确认的具体实现直接读取，保留业务需要的空值/空白处理。删除包装即可，无需提取新的 safeGetter；尤其不应把同一包装再抽成公共函数。

### D05：内部比较函数错误被伪装成正常差异

- **位置**：[AdapterDiffCreator.isSameItem](E:/Project/DDPlayTV/core_ui_component/src/main/java/com/xyoye/common_component/adapter/AdapterDiffCreator.kt:47) 和 [isSameContent](E:/Project/DDPlayTV/core_ui_component/src/main/java/com/xyoye/common_component/adapter/AdapterDiffCreator.kt:65) 将整个内部 comparator 放进 runCatching，异常后返回 false，完全不保留诊断信息。
- **需求与影响**：比较函数是仓库内部代码，异常意味着回调或数据类型契约错误；false 则是合法的“不相同”。把两者混在一起会隐藏错误，并可能表现为反复重绑或删除/插入，增加列表刷新和焦点问题的定位成本。本轮未复现具体页面焦点丢失，不将其当成已观察结果。
- **验证**：实际调用两个方法，comparator 分别抛 AssertionError，两次都静默返回 false。现有 `AdapterDiffCreatorTest` 还明确要求 IllegalStateException 被吞掉；这说明当前测试固化了兜底策略，不能以测试通过证明该策略合理。
- **最小方向与复杂度**：保留不同 item 类型的显式比较规则，直接调用已配置 comparator，让契约错误可见。`oldData::class == newData::class` 只保证两者同类，并不保证它们符合某个 comparator 的预期类型；需要时在对应混合列表显式处理。删除通用吞错层即可，不需要重写适配器体系。

### D06：当前不可能运行到的旧系统密钥兼容链

- **不变量**：[Versions.minSdkVersion](E:/Project/DDPlayTV/buildSrc/src/main/java/Versions.kt:4) 为 25；[app 配置](E:/Project/DDPlayTV/app/build.gradle.kts:22) 和 [模块配置](E:/Project/DDPlayTV/buildSrc/src/main/java/setup/Module.kt:19) 都使用此值。
- **位置**：[CredentialCrypto](E:/Project/DDPlayTV/core_system_component/src/main/java/com/xyoye/common_component/config/CredentialCrypto.kt:67) 和 [KeystoreAesGcmCrypto](E:/Project/DDPlayTV/core_system_component/src/main/java/com/xyoye/common_component/crypto/KeystoreAesGcmCrypto.kt:67) 仍通过 SDK < M 路由到 Pre-M 实现，维护两套 RSA 包装 AES、OAEP/PKCS1 解包、迁移重包和失败捕获链。AST 核对两处 Pre-M 方法在生产代码中的调用均仅来自这个不可达分支。
- **影响**：这些路径服务的是当前 APK 无法安装的系统，增加了密码学代码、分支和维护负担。更旧版本留下的数据不会使当前恒真 SDK 判断自动进入 else；当前代码也没有把它作为 API 25+ 的显式旧数据迁移入口。
- **最小方向与复杂度**：删除不可达 Pre-M 执行链及因此成为孤儿的辅助代码，保留 API 25+ 的现有 alias、密文和设置，不清空历史存储。保留在新建阶段有实际意义的 256 → 128 回退。这里是减少不支持的兼容路径，不是建立新的密钥方案。

### D07：两处自己写明 Unreachable 的重复非空防御

[Open115Repository](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/network/repository/Open115Repository.kt:153) 和 [BaiduPanRepository](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/network/repository/BaiduPanRepository.kt:267) 都写了 `Result.success(success ?: throw IllegalStateException("Unreachable"))`。

`success` 是局部变量；循环条件是 `success == null`，唯一 break 紧跟非空 response 的赋值，其余分支只会重试或抛出。正常退出循环后不可能仍为 null。这是确定冗余，但规模只有两处，属于 P3。成功分支直接返回 Result.success(response) 即可减少可空状态和不可达异常；真实授权刷新、限流重试及外部错误处理仍有意义。

## 覆盖与判定边界

- 以当前 settings.gradle.kts 的 21 个模块为准：15 个应用/业务/基础模块、6 个 repository 包装模块。结构扫描清单覆盖非 repository 的 `src/main`，共 800 个 Kotlin、24 个 Java 文件，包含 buildSrc 的 Kotlin 构建代码；未把每个文件都声称为逐行审完。
- 深读范围集中在 storage/file → transport/source、Keystore/开发者与媒体库凭据、设置存储与 AndroidX 控件、Adapter/DiffUtil；抽查 metadata、网络、播放器回调/释放及各 feature 的捕获入口。与本题无关的业务流程仅做结构筛查。
- 按调用链判断“保护对象是否真的可能失败”“失败是否与成功可区分”“是否破坏真实状态”。265 个 Kotlin catch、228 个 runCatching 本身不是 493 个问题，也不能据此推断项目所有兜底都多余。
- 未改 UI 或播放行为，未运行模拟器、DPAD、物理 TV、真实账号故障注入或 GPU 验证。保留原字幕问题关闭状态；同日字幕审计中的待办不因本次排查自动进入实施。

## 工具与验证证据

- **ast-grep 0.40.5**：Kotlin `catch_block` 共 265 处，其中 Exception 151、Throwable 11；`runCatching { $$$BODY }` 共 228；Java `catch_clause` 共 24。getter 候选 30 处，核实其中 26 处；SDK < M 的两套密钥分流、Unreachable 两处另行做 AST 与源码控制流确认。早期无上下文 catch 模式和不支持的 `-g` 参数未作为结论，统计使用纠正后的 kind 规则和 `--globs`。
- **jscpd 4.0.9**：`--reporters=ai` 与独立的 `--reporters=json`，范围 `**/src/main/**/*.kt`，尊重 gitignore，阈值 15 行/120 tokens、最大 10000 行。JSON 报告统计 720 个有效源、14 个克隆对、重复行占比 0.63%。包括开发者/通用 crypto 的 47 行克隆、Cloud/Open 传输构建的 43 行克隆。克隆结果仅用于定位相似实现，不能证明整组都应抽象。首次组合 reporter 参数传递失败，改为单独 reporter 后完成；未安装工具或修改其配置。
- **语义检索**：Claude Context MCP 本会话不可调用，使用现有 ccc 索引辅助导航，结果均回读源码；未新建、清空或强制重建索引。没有为此专项运行远程 Semgrep 安全规则或依赖升级检查。
- **全仓 JVM 与依赖治理**：通过项目 `scripts/dev-env/gradlew-local.bat`，使用临时 init 注入最初 6 个探针和已有离线 Robolectric 依赖，执行 `testDebugUnitTest verifyModuleDependencies`；实际日志尾部 **BUILD SUCCESSFUL in 2m 45s**。JUnit XML 汇总 **574 个：572 通过、2 个既有跳过、0 失败/错误**。
- **存储补测**：追加 2 个 Cloud breadcrumb 探针后执行 `:core_storage_component:testDebugUnitTest`；实际日志尾部 **BUILD SUCCESSFUL in 47s**。该模块 **155 个：153 通过、2 个既有跳过、0 失败/错误**。这与前一次存储的 153 个用例有重叠，不能相加当成 729 个独立用例。
- **探针含义**：8 个临时探针中 7 个断言当前缺陷，1 个验证通用 crypto 的正确对照行为。探针通过表示现状被复现，不表示已修复。两个跳过均来自既有 PlaybackTransportProtocolIntegrationTest。没有新增正式的“应该继续吞错”测试，也未为纯清理项写镜像测试。
- **本机材料**：`.tmp/defensive-audit-2026-11-14/audit-src/`、`audit.init.gradle`、`jvm-validation.log`、`jvm-summary.json`、`storage-validation.log`、`storage-summary.json`、AST JSON 及 `jscpd/jscpd-report.json`。JVM 临时目录仅对验证进程设置；项目源码、默认 wrapper 和依赖版本未变。

## 不应一并删除的保护

- 已修复的直链缓存降级会检查 `isRecoverableNetworkFailure`；可恢复网络错误使用旧缓存，取消和不可恢复错误继续传播。真实网络边界的处理有业务作用。
- 文件/网络读取、外部 JSON/XML/字幕解析、Keystore 服务、native/GPU 资源和多步骤释放都有真实失败来源。需要审查捕获类型及错误结果，不能用“删除所有 try/catch”替代。
- 不同列表类型的比较、外部 DTO 缺字段、确实没有字幕/封面、空目录等都有合法业务状态。D04/D05 只针对无根据的异常包装和内部契约吞错，不要求移除这些正常状态判断。

建议先处理 D01，再处理 D02/D03 的错误结果语义；D04–D06 可以直接缩减现有代码，D07 随后清理。以上均为排查结论和最小修复方向，本轮未实施修复。
