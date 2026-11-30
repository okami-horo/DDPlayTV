# 字幕处理链路修复设计与任务（2026-11-15）

**状态：用户于 2026-11-15 授权开始实施；R01–R08 已实施并完成本地验证。** 本文覆盖 [2026-11-14 字幕审计](E:/Project/DDPlayTV/document/player/subtitle-pipeline-audit-2026-11-14.md) 的 S01–S08。下文保留设计契约，文末执行账本记录实际实现、失败尝试及验证边界；实体电视验收另计。

源码核对基线：HEAD `5d5c23880f9118ca703edbcda3399784f102011f` 加当前工作区，Media3 `1.11.1`。工作区已有防御性编程修复、测试、文档和字幕审计变更；后续实施须保留这些内容，重新核对受影响文件，不能把旧审计的干净基线或测试结果视作当前修复结果。

## 目标与范围

修复后的核心结果是：字幕来自正确文件，只有成功加载才改变已提交选轨与历史；失败、取消、切片后的晚到结果不能破坏当前字幕；已维护格式可以从实际入口使用；文字编码与显示内容一致；可安全隔离的坏压缩字幕不阻断音视频。

保留 Media3 原生 Cue、ASS/SSA 的 libass、mpv 原生字幕及 SCC/STL 兼容路径。保留现有 Off、全局偏移、实际格式样式、外部 URI 身份、源/轨道隔离、字体和资源上限。方案不包含字幕菜单重设计、简繁转换、依赖升级、GPU 优化、版本/Release 发布或重新排查已关闭的 115 原片问题。

实施选择：优先复用现有回调、缓存和解析边界；编码采用自动兼容与明确失败提示，本轮不新增编码设置页；旧缓存来源不明确时保留历史记录并尝试可靠恢复，不自动使用可能串片的内容。

## 设计决策

| 决策 | 推荐方案与理由 |
| --- | --- |
| 修复落点 | 在现有模块内修正已确认的边界，继续让格式决定渲染器。统一全部导入和渲染会扩大已验证主链路的变更范围，现有职责足以承载修复 |
| 添加完成 | Boolean 表示请求是否受理；现有 onAdded 回调表示实际加载成功且请求仍有效。选轨和历史只在成功提交后更新 |
| mpv 选轨 | 明确 mpv 后端与内核共享原生字幕选择。控制器提交已加载的原生外挂时，不再执行会关闭新 sid 的通用取消操作；同时修复 native replace 的先删旧轨行为 |
| 远程缓存 | 使用来源和完整文件身份生成 v2 路径，同键写入有完整提交边界；旧文件按来源重新获取后迁移 |
| XML | `.xml` 仅是候选扩展名，先确认是 TTML 再参与字幕发现；弹幕 XML 继续保持其原有用途 |
| SRT 编码 | BOM/严格 UTF 优先，复用现有 juniversalchardet，严格解码并生成同一份 UTF-8 数据供校验与播放。识别不出时明确失败 |
| 压缩坏块 | 在调用上游块解析前隔离确定属于字幕的内容错误。先验证公开扩展点和 BlockGroup 状态，再实现局部跳过；真实 IO/容器错误继续传播 |

## 成功提交契约

下列状态只属于一次当前来源内的字幕加载，不建立全局任务框架：

```mermaid
stateDiagram-v2
    [*] --> Committed: 当前已提交字幕或无字幕
    Committed --> Pending: 接受新请求，保存当前状态
    Pending --> Committed: 读取/解析失败或取消，保留原状态
    Pending --> Ready: 加载成功且来源/请求仍有效
    Ready --> Committed: 一次提交选轨、完成通知和历史
    Pending --> Invalidated: 来源切换、释放或被新请求替代
    Invalidated --> [*]: 只清理本请求资源
```

在 Pending 阶段保留原字幕数据、可见画面、选轨和历史；候选轨不成为菜单的成功选项。原来为 Off 时继续保持 Off。若期间用户显式切到其他轨道，旧请求失效，取消清理不能把用户切换回去。

每次加载携带来源代际和请求版本；成功只能提交一次。失败不发 onAdded，不写新历史。取消只清理本请求拥有的候选资源；普通取消不恢复已被较新操作改变的状态。复用当前取消/代际机制补齐缺口即可。

## 任务顺序与依赖

| 任务 | 对应发现 | 产出 | 依赖 | 状态 |
| --- | --- | --- | --- | --- |
| R01 | S03 | 控制器成功回调、两阶段替换、mpv 原生选轨与资源所有权一致 | 无 | 已实施；成功/失败/取消、真实 mpv 与历史 DAO 回归通过 |
| R02 | S02 | 解析错误在加载边界受控，取消传播，失败保留旧字幕 | R01 | 已实施；损坏 SCC、缺字段、读取失败及取消回归通过 |
| R03 | S01 | 来源隔离的原子缓存及旧历史恢复 | 无；提交历史遵守 R01 | 已实施；跨库/目录、同键提交、旧绑定及投屏发送端隔离回归通过 |
| R04 | S05、S06 | 格式发现一致、集数边界正确、XML 与弹幕区分 | R03 的候选缓存提交规则 | 已实施；发现/优先级/XML 单测与 SSA/VTT/DFXP/XML 实际 DPAD 导入通过 |
| R05 | S08 | Media3 外挂 SRT 编码规范化 | R01 的失败契约 | 已实施；中文编码逐字、原文件保留与最终播放器回归通过 |
| R06 | S07 | SCC/STL 正确的活动区间查询 | R02 的加载数据提交规则 | 已实施；长字幕、边界/重叠/倒退与万条字幕查询回归通过 |
| R07 | S04 | 可恢复压缩字幕错误隔离及音视频连续性 | 独立技术验证门槛；见下文 | 已实施；真实 EBML 状态、音视频前进/后续字幕及 seek/选轨回归通过 |
| R08 | 全部 | 全链路回归、构建/静态检查、任务模拟器验收和记录 | R01–R07 | 已完成本地验证与证据归档；实体电视未验证 |

建议依次实施 R01 → R02 → R03 → R04 → R05 → R06 → R07 → R08。R07 的公开接口核对和最小状态验证可提前进行；若证明现有接口无法安全恢复，继续完成其他任务并明确保留 S04，不以吞异常替代修复。本计划不指定多代理并发。

### R01：只有真正加载成功才替换字幕

修改落点：[InterVideoTrack](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/wrapper/InterVideoTrack.kt)、[InterSubtitleController](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/wrapper/InterSubtitleController.kt)、[ControlWrapper](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/wrapper/ControlWrapper.kt)、[SubtitleController](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/controller/subtitle/SubtitleController.kt)、[ExternalSubtitleView](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/controller/subtitle/ExternalSubtitleView.kt)、[ExternalSubtitleManager](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/subtitle/ExternalSubtitleManager.kt)、[MpvNativeBridge](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/kernel/impl/mpv/MpvNativeBridge.kt) 及其字幕后端适配。

1. SubtitleController 覆盖现有带回调的 addTrack，ExternalSubtitleView 将已提交轨道与待加载请求分开。ControlWrapper 把字幕完成回调交给控制器，不再收到 true 就立即 complete；弹幕和音频保持各自现有契约。
2. 旧兼容文字先解析到候选数据，成功后才替换 manager 的已提交数据。去掉“开始加载即 release 旧 manager/清屏”的顺序；失败、取消保留原字幕。
3. mpv 串行原生命令中保留旧 external id、原 sid 和所有权版本；先添加并验证候选，再提交新 sid，最后移除旧外挂。候选添加必须经锁定版本实验确认不切走当前 sid；失败只移除候选，回退不得覆盖更新的用户选择。
4. 显式承载“后端共享内核字幕选轨”这一差异，能力判断放在已有字幕控制器/后端边界，ControlWrapper 不直接依赖 mpv 实现。mpv 成功提交后不能再通用 deselect 内核；应用绘制的 SCC/STL 成功提交时仍应取消原生字幕，避免双画。
5. 旧 backend owner 的 release/clear 不能清掉刚替换的新轨。优先保留同一 manager 内的已提交状态并转移所有权，不创建两个持有同一 renderer 的 manager 后再全局 clear。
6. 加载成功后只发一次完成通知，复用现有 PlayerActivity → PlayerViewModel 历史写入。来源切换、清空/释放、切内嵌轨、新请求均使旧请求失效；重复添加保留既有 URI 去重。

验收：受理时原选轨/历史不变；失败无完成通知；成功一次通知并持久化一次；A 慢 B 快、切源/释放、选其他轨及 Off 期间完成均无串写。真实 mpv 成功后新字幕仍可见；替换失败旧内嵌和旧外挂分别仍可显示；返回内嵌轨能清掉本次外挂且无重复行。

### R02：收敛损坏字幕的失败边界

修改落点：R01 的 manager/异步加载边界及 [FormatSCC](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/subtitle/format/FormatSCC.java)。

把 IO、FatalParsingException 和已确认由字幕输入触发的数字/字段解析异常转为受控加载失败；在实际外部解析调用边界处理，保留诊断原因。CancellationException 原样传播，不捕获 Throwable 或把内部契约错误一概改成成功/空字幕。一个明确的加载边界负责错误提示与日志，避免多层重复 Toast。

验收：审计 SCC 样本 `Scenarist_SCC V1.0\n\n00:00:01:00\tZZZZ\n`、缺少字段、读取失败、空内容和取消均有对应断言；普通错误不逃出 UI 协程、不改变旧选轨/历史，取消无失败提示。修复后的测试断言 false/失败结果和保留状态，不再断言异常逃逸。

### R03：来源隔离缓存与旧绑定恢复

修改落点：[AbstractStorage](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/AbstractStorage.kt)、[SubtitleUtils](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/utils/subtitle/SubtitleUtils.kt)、[StorageVideoSourceFactory](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/source/factory/StorageVideoSourceFactory.kt)。

- 在现有保存入口增加远程缓存的完整身份参数；v2 布局形如 `<subtitle-root>/remote-v2/<identity-hash>/<原扩展名保留的安全文件名>`。身份包含媒体库/来源及字幕的稳定文件身份；核对各保留来源的 uniqueKey 语义，不使用临时签名播放 URL 或请求头作身份。
- 下载到同目录临时文件，通过完整读取、必要校验和取消检查后原子提交。同键写入串行化；写失败/取消只清理临时文件，已提交文件仍完整。输入流关闭明确；远程导入沿用有界读取原则，禁止无限写入。
- 播放历史继续绑定最终可用路径；新缓存的身份隔离不改变手动绑定、视频进度和媒体库身份，也不要求 Room 表升级。
- 外部手选本地路径、file URI 和 content URI 保留现有身份语义。对能识别为应用旧生成缓存的历史路径，不仅凭“文件存在”就确认来源；在当前来源重新定位原绑定文件并获取到 v2 后才更新路径。
- 历史记录未保存旧缓存的完整来源凭证，已经被覆盖的内容无法靠复制到新目录纠正。恢复必须能唯一确定文件；失败时保留记录/旧文件并提示重新添加，不自动加载来源不明的缓存。恢复已有绑定按绑定目标进行，不因自动发现开关关闭而改选其他字幕；无法区分的应用托管旧路径按来源未验证处理。

验收：跨库、同库不同完整目录、相同文件名分别不碰撞；相同身份结果稳定；失败/取消/并发读取不产生半文件；重新打开第一部影片仍为第一份内容。旧自动缓存可可靠重取、来源不可用、目标不唯一、关闭自动发现和手动绑定分别验证，不清空历史或做批量盲迁移。

### R04：可达格式、集数边界与 XML 分类

修改落点：[MediaUtils](E:/Project/DDPlayTV/core_system_component/src/main/java/com/xyoye/common_component/utils/MediaUtils.kt)、[SubtitleFinder](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/utils/subtitle/SubtitleFinder.kt)、[VideoStorage](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/impl/VideoStorage.kt)、AbstractStorage、[SwitchSourceView](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/controller/setting/SwitchSourceView.kt)、[Media3ExternalSubtitle](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/kernel/impl/media3/Media3ExternalSubtitle.kt)。

- 对齐已有 ASS/SSA/SRT/VTT/TTML/DFXP 支持及保留的 SCC/STL；扩展名是候选能力，真实内容仍需解析校验。共享候选格式集合保持在现有低层工具中，不引入新的跨模块注册服务。
- XML 还用于弹幕，必须与 TTML XML 区分。对 XML 做有界根元素检查，接受当前 TTML 解析器维护的文档类型；禁止外部实体/网络解析，超出探测界限或损坏时跳过，保留完整导入校验。
- XML 文件内容检查和候选读取放 IO 线程；现有选择器同步列目录不能直接叠加逐文件读取。仅为本次目录枚举增加取消/目录版本保护，旧目录结果不回填新目录，焦点/BACK 保持现有语义。
- SubtitleFinder 在视频完整基名后要求明确边界。默认允许 `.`, `_`, `-`, 空白及紧接的 `[`/`(` 等已列入测试的后缀分隔符；纯集数字符继续相邻不成立。保持现有大小写策略，候选经过基名边界过滤后继续按现有字幕优先级排序。
- 为 XML 内容排除提供有序候选迭代：高优先候选被判为非字幕时继续下一项，不能一个弹幕 XML 抢占整个匹配结果。本地与远程使用同一排序/边界规则，避免各写一套。

验收：SSA/VTT/DFXP 从自动发现和手动入口实际导入；有效 TTML XML 可用，普通/弹幕 XML 不被当作字幕且不会挡住其他有效候选；Episode1 不匹配 Episode10/100，支持 Episode1.chs.srt 等语言后缀；目录切换和仅 DPAD 文件选择可达、焦点不丢。

### R05：只对 Media3 外挂 SRT 规范化编码

修改落点：Media3ExternalSubtitle；必要的小型字节解码辅助函数留在当前 player 模块。已核对 player 使用现有 `juniversalchardet:2.4.0`，无需新增依赖；现有 FormatSRT 也使用该库的 ReaderFactory。

处理顺序：有界读取原文件 → 识别 BOM/严格 UTF 解码 → 非 UTF 输入交给现有检测器 → 对识别出的维护编码严格解码 → 统一 UTF-8 字节 → 用该字节解析校验并写会话文件。UTF-8、UTF-8 BOM、UTF-16 LE/BE BOM 保持正确，GBK/GB18030/GB2312 与 Big5 按检测结果及严格解码验证。

解码使用 REPORT 处理损坏字节，不静默插入替代字符；原始与规范化后的数据都受大小上限约束。识别不出、编码不支持或严格解码失败时，保留旧字幕并提示转存 UTF-8。检测属于启发式，极短或可被多种编码合法解释的文本不能保证自动判断正确；测试须记录该限制，不承诺覆盖任意文件。

稳定轨道 ID 继续按原 URI 生成。ASS/SSA、XML/VTT 和 mpv 本身的编码处理保持各自契约，避免把统一 SRT 转码扩展成所有格式的重写。

验收：真实中文 UTF-8/带 BOM/UTF-16/GBK/Big5 字节通过实际 prepare 与整文件播放；文字逐字匹配，不只看存在 Cue。损坏/不确定编码、规范化后超限、暂停和正负偏移验证；缓存内字节与预校验字节相同，原用户文件不改写。

### R06：SCC/STL 按真实活动区间查询

修改落点：ExternalSubtitleManager 的加载结果提交及查询函数，扩展 [ExternalSubtitleManagerTest](E:/Project/DDPlayTV/player_component/src/test/java/com/xyoye/subtitle/ExternalSubtitleManagerTest.kt)。

按已提交字幕数据建立排序开始点及前缀最大结束时间：查询先定位开始边界，再回看至不可能存在活动事件的边界，保留所有重叠字幕；去掉固定 10 秒窗口和最后开始点的排除。索引只在加载成功时重建，seek/倒退查询不依赖前一次位置；空内容和清屏有明确结果。保留现有 1ms 起点容差与结束时刻语义，并用边界断言固定。

验收：单条、最后一条、超过 10 秒、长短交错/重叠、起止边界、空列表、seek 前后和负偏移。验证具体文本及结束后的空字幕。额外记录较长实际字幕集合的查询开销，避免把每次 500ms 查询变成无界全量扫描。

### R07：压缩字幕局部恢复

修改落点：[LibassMatroskaExtractor](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/kernel/impl/media3/LibassMatroskaExtractor.kt)、[ZlibSubtitleExtractionTest](E:/Project/DDPlayTV/player_component/src/test/java/com/xyoye/player/kernel/impl/media3/ZlibSubtitleExtractionTest.kt)、[Media3SubtitleCompatibilityTest](E:/Project/DDPlayTV/player_component/src/androidTest/java/com/xyoye/player_component/ui/Media3SubtitleCompatibilityTest.kt)。保留 [既有容错范围](E:/Project/DDPlayTV/docs/superpowers/plans/2026-11-04-media3-subtitle-hardening.md#compressed-subtitle-error-tolerance-todo-2026-11-04)。

**前置验证门槛**：对锁定版本的 MatroskaExtractor 确认 SimpleBlock、Block、BlockGroup 及 BlockAdditions/时长/引用处理的状态和输入消费。当前自定义层在交给 super 前处理压缩内容，适合在该边界隔离；但不能仅据此认定任意跳过都安全。先用真实 EBML 输入证明坏块后下一组音视频及字幕的时间戳、样本元数据正确，过程不依赖私有字段反射。

实现采用分级处理：

| 情形 | 行为 |
| --- | --- |
| 轨道身份明确、元素边界完整的字幕内容错误 | 完整消费/跳过本块，保留上游块状态，记录受控诊断；不输出损坏事件；后续合法字幕继续 |
| 压缩/解压超限或当前不支持的文字 lacing，且边界明确 | 在分配大缓冲前跳过，保留原有资源防线；按同样状态要求继续后续块 |
| 轨道归属/块边界不明、EBML 结构损坏、真实读取失败 | 继续传播真实错误，不猜测应跳过的字节数 |
| 已进入上游块解析后发生未证明可恢复的异常 | 不做兜底吞异常或调用全局 seek 伪装恢复，保留错误并记录尚未覆盖的场景 |

采样记录来源/轨道、原因和跳过计数，避免每个坏事件都弹提示或打印正文。重复坏块不能突破输入、内存或解压比例限制。每次新媒体/seek 的局部状态清理明确，正常轨道、字体附件和时间映射保持现状。

验收：含真实音视频的“好字幕 → 坏字幕 → 好字幕”样本中，音视频时间继续前进，坏事件无损坏输出、后续好字幕恢复；覆盖 SimpleBlock 和 BlockGroup、选中/未选中坏字幕轨、显式/缺省 zlib、header stripping、超限/lacing、seek/切轨。既有正常压缩提取回归继续通过；损坏与超限测试改为断言受控丢弃和后续正确输出，保留资源上限本身的断言。

若安全恢复需要超出当前公开接口，保留本任务的失败证据与未完成状态，另行说明最小缺失接口；不能为了勾选完成而移除上限、透传压缩二进制或重写整个解复用器。

### R08：验证与交付证据

将旧审计的临时探针转换为正式的期望行为回归，先确认原代码失败，再做对应修复。旧探针中“确认缺陷存在”的断言不进入成功统计，也不直接拿旧的 188 项结果当作修复验证。

| 验证组 | 主要证明内容 |
| --- | --- |
| JVM：加载/失败/并发 | 受理与完成分离、仅一次提交、取消/代际、旧状态保留、SCC 错误与查询边界 |
| JVM：存储/发现 | 身份隔离、原子缓存、旧历史恢复、格式候选排序、前缀边界、XML 排除 |
| JVM：编码/提取 | 中文严格解码和规范化、上限、坏块消费及后续样本/时间戳正确 |
| 播放仪器测试 | Media3 与 mpv 真实字幕替换成功/失败、SRT/ASS/新增入口、源切换、暂停/偏移、Surface 恢复；压缩坏块下真实音视频继续 |
| 应用集成 | 实际历史 DAO/重进播放路径与菜单选中一致；失败/取消不落错误路径，设置和返回栈保持 |
| TV 交互 | 纯 DPAD 启动 → 媒体库 → 播放 → 字幕添加/切换/Off → 设置/返回 → 退出；焦点可见且可达，错误后可继续操作 |

实施时使用现有本机 wrapper 和任务临时验证配置。建议先按任务运行相关模块的 `testDebugUnitTest`；最终至少运行：

```powershell
& 'E:/Project/DDPlayTV/scripts/dev-env/gradlew-local.bat' testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest lint verifyModuleDependencies
```

改动 Kotlin 再执行项目现有的限定文件格式检查；不借机全仓格式化。若仍需 JVM Unix-domain/temp-directory 规避，沿用已验证的进程级方式并记入日志。Gradle 命令结束后必须读尾部，分别记录 BUILD SUCCESSFUL/BUILD FAILED、实际用例与跳过数及基线问题。

仪器测试使用 task-owned 模拟器且先确认 adb 状态为 device，按测试类定向运行，不直接假设全部历史设备用例仍有可用现场数据。图片/OSD、实际字幕文字、焦点和错误反馈须查看实际截图/日志；JVM 不能代替这些结论。实体电视测试独立按当前授权记录。

## 完成判定

R01–R07 各项正式回归及对应集成证据满足，R08 构建、静态检查、字幕实际画面和纯 DPAD 验收完成后，才能报告本轮修复完成。若压缩恢复或编码边界仍未满足，逐项保留未完成状态和原因；不将部分成功写成 8 项全部修复。

实施账本分别记录源码、JVM、仪器测试、已查看画面、实体电视/用户验收，更新维护文档和必要记忆。

## 实施与验证账本（2026-11-15）

实施基于上文 HEAD 加未提交工作区；保留并发防御性编程修复。证据目录为 `.tmp/subtitle-repairs-2026-11-15/`。使用项目 `scripts/dev-env/gradlew-local.bat` 的 JDK 17、离线 Robolectric 配置和进程级 `.tmp/sr15` 临时目录规避；不更改全局环境。

- R01–R07 已实施。R07 核对锁定版本 `MatroskaExtractor` 的 START/DATA、BlockGroup、ReferenceBlock、DiscardPadding 和 BlockAdditional 消费，额外隔离被丢弃字幕组的附加数据；不反射私有解复用状态。
- 红测：`r01-r02-r06.log` 确认区间查询缺陷；`r04-red-verified2.log` 确认格式/集数边界缺陷；`r07-red.log` 确认坏压缩字幕中断后续提取。早期 `r01-red.log` 存在源码与测试执行竞态，不能作为先红证据。`controlled-red.log` 对本任务四个文件临时恢复原缺陷，正式测试出现七项预期行为失败后逐字节恢复，补证 R01/R02/R03/R05；这属于受控缺陷检测，并非最初先红。其前一次运行因新测试缺少协程测试依赖编译失败，保留 `controlled-red-harness.log`，不计作行为红测。
- 阶段绿测：`r01-r06-green2.log` 三模块 JVM `BUILD SUCCESSFUL in 1m 41s`；`r07-green.log` 原八项提取回归 `BUILD SUCCESSFUL in 28s`。`full-validation.log` 全仓 JVM、Debug/仪器 APK、lint/依赖治理 `BUILD SUCCESSFUL in 17m 1s`；mpv AAR Kotlin metadata 的既有 lint 诊断未令本次命令失败。之后仍有源码/测试增补，以上均非最终状态证明。
- 首轮设备：任务独占只读 AVD `emulator-5592`、私有 ADB `5131`。播放器四项中三项通过，压缩恢复样本因合法 SimpleBlock 缺少时长而失败，修正样本后 `recovery-device-second.log` 通过；最终 17 项播放器回归再次通过。应用两项中双内核 DPAD Quick/Off 通过，失败保留/DAO 用例因未先创建播放历史行而超时，改用真实记录入口后 `app-history-second.log` 及最终应用回归通过。最初缺少封面夹具导致的准备问题亦已补齐。
- 后续补测确认并修复投屏库 ID 为 0 时的发送端缓存隔离，以及 mpv 候选已经加载、协程结果尚未交付时取消会删除旧外挂的竞态。对应 `cast-red-result.xml` 和 `mpv-delivery-red.log` 保留失败证据，最终 JVM/真实 mpv 均通过。旧绑定恢复测试补齐优先级、XML 跳过和关闭自动发现；初次 file URI 夹具为空且带 Windows 路径，修正夹具并先规范化 URI 再检查文件。
- 最终应用五项运行中，四项通过，文件导入测试错误要求关闭全部面板，实际行为是返回上一级播放设置。修正测试等待条件，显式用 BACK 关闭父面板；没有改动生产返回栈。重建测试 APK 后仅重测该用例通过，复用其余四项未受影响的证据。`final-app-device.log` 保留原失败，`final-picker-device.log` 为修正后的结果。
- 收尾补查曾仅据 SCC 首行读取推测空文件会逃逸空指针；完整源码及正式测试确认，既有解析器已转换该异常，manager 按空字幕返回失败，因此没有新增生产修复。补充空 SCC、仅 BOM/声明 SCC、空 STL 的旧正文保留断言，以及真实应用的空 SCC 选轨/DAO 保留断言。`empty-scc-red.log` 虽名含 red，实际直接通过，不计为缺陷红测。完整 player JVM、应用测试 APK 和限定格式检查在 `empty-final-validation.log` 成功，扩充的应用用例在 `empty-app-device.log` 通过；其余未改变输入的有效验证继续复用。

### 最终验证结果

| 层次 | 命令/证据 | 实际结果 |
| --- | --- | --- |
| 构建与静态检查 | `final-validation.log`；全仓 `testDebugUnitTest`、`:app:assembleDebug`、app/player 仪器 APK、`lint verifyModuleDependencies`、六个受影响模块限定文件 `ktlintCheck` | 已读尾部：**BUILD SUCCESSFUL in 13m 46s**，1172 个任务。沿用离线 init script、进程级临时目录及 `-Pkotlin.incremental=false -Pkotlin.compiler.execution.strategy=in-process` |
| JVM | `final-test-summary.json`、`final-jvm-results/` | **617 项，615 通过、0 失败/错误、2 项既有 FTP/SMB 环境用例跳过**；包含 player 195 项、storage 173 项和 mpv 包装模块 2 项。player 为补充空文件用例后的完整重跑，其余为未受影响的最终结果；不是旧审计的探针统计 |
| 查询开销 | `ExternalSubtitleManagerTest` 的 JUnit 输出 | 10000 条字幕、1000 次随机查询及正文断言，最终补测 9ms；仅代表本次宿主 JVM 和该集合，不代表电视性能 |
| 播放器设备 | `final-player-device.log`；整个 `Media3SubtitleCompatibilityTest` 加两项 `MpvSurfaceLifecycleTest` | **17 项通过**。覆盖中文 SRT 逐字/原文件、真实外挂/重复/取消/偏移与暂停倍速队列、压缩/未压缩轨道、libass/GPU 像素、来源字体隔离、时钟/seek、mpv 原生像素/Surface 和取消交付回滚 |
| 应用设备 | `final-app-device.log` 四项通过 + `final-picker-device.log` 一项通过；空文件扩充用例另见 `empty-app-device.log`；`final-device-summary.json` | **5 项不同应用用例通过，合计 22 项不同设备回归通过**。包含损坏/缺失/空 SCC 失败保留选轨/DAO/重建、双内核 Quick/Off/偏移/样式、倍速持久化，以及 SSA/VTT/DFXP/TTML XML 的实际 DPAD 导入与弹幕 XML 排除。同名扩充用例只计一次 |
| 测试 APK 补建 | `final-app-test-build.log`；`:app:assembleDebugAndroidTest :app:ktlintCheck` | 修正断言后 **BUILD SUCCESSFUL in 2m 20s**；仅改变仪器测试，不改变上述应用/播放器生产输入和 JVM 结果 |
| 空文件补充验证 | `empty-final-validation.log`；`:player_component:testDebugUnitTest :app:assembleDebugAndroidTest :app:ktlintCheck :player_component:ktlintCheck` | 已读尾部：**BUILD SUCCESSFUL in 45s**；补充的 JVM 测试与应用空 SCC 回归通过，生产输入未改变 |
| 已查看画面 | `screenshots/`、`subtitle-imports-contact.png`、`smoke-*.png` 和 `dpad-smoke.jsonl` | 实际查看四种格式的选中文件与正文、mpv 快捷选轨、中文 SRT 自动加载/Off、底栏焦点、设置及返回画面。快捷菜单截图用于 UI 状态；mpv 字幕像素由原生设备测试另证 |
| 冷启动冒烟 | 最终安装的 Debug APK，从真实导出的 `TvSplashActivity` 冷启动 | 在预置存储权限后，仅用 DPAD 完成首页 → 本地媒体库/Download → 播放及自动中文字幕 → 字幕 Off/播放设置 → 字幕设置页 → BACK/Launcher；焦点可见、可达、可返回 |
| 包身份与任务清理 | `final-package-identity.json`、`empty-package-identity.json`、`final-source-hashes.json`、`device-cleanup.json` | 两轮安装包与本地 SHA-256 同为 `4276BD57AA064167D215486CF872CDB35093B726845B907F9819A0F4BB3004B9`。空文件补测后只读 AVD/私有 ADB 再次关闭，**13:53:08 +08:00** 核对任务进程与监听均为 0；首轮清理记录保留在 `device-initial-cleanup.json` |

冒烟准备时直接启动未导出的主 Activity 被系统拒绝，已改用真实启动入口；额外尝试预授未声明的图片权限亦被拒绝，实际只预置已声明的音视频/全文件访问。未据此改动 Manifest，也未把系统权限对话框计为 DPAD 验收。读取截图的首次本地目录缺失已修正；这些属于验证准备问题。

R07 的真实音视频样本包含 SimpleBlock 与 BlockGroup；损坏块后视频输出时间超过 4.5 秒、AAC 已渲染超过 100 个缓冲、4 秒处后续字幕正确，并验证 seek 和禁用字幕后仍前进。JVM 另覆盖默认/显式 zlib、header stripping、超限/lacing、附加数据隔离和真实截断 IO 继续失败。恢复只适用于可证明边界的字幕内容错误。

上述实现与验证阶段没有访问实体电视、升级版本、构建 Release 或提交。真实云账号/多协议现场下载故障注入、PGS 等位图几何、HDR/长期性能和实体电视验收不由这些本地结果证明。自动编码检测仍有短文本/多种编码均合法时的启发式限制；来源无法确认的旧缓存保留历史并要求重新添加。原 115 视频问题继续保持用户确认关闭。

用户随后调用 git-commit 授权提交本轮字幕修复。提交范围包括字幕源码、回归与媒体夹具、专项审计及执行/维护记录；共享文档仅暂存字幕相关段落，防御性编程修复及其文档继续保留在工作区。上述验证针对已记录的完整工作区，不另称为移除并发改动后的独立构建。

<a id="release-429"></a>

## 4.2.9 Release 打包（2026-11-15）

用户在字幕提交 `f3023abf5c40f6d12a3e939a77f36403ad1cf8d3` 后明确要求「版本号+1打包release」。`buildSrc/src/main/java/Versions.kt` 的 `versionName` 从 `4.2.8` 增至 `4.2.9`，`versionCode` 从 `75` 增至 `76`。以当前工作区打包，包含已提交字幕修复及原有未提交的防御性编程修复；没有回退或另行提交这些内容。

- 使用 `scripts/dev-env/gradlew-local.bat :app:assembleRelease --offline --console=plain --max-workers=2`，附加以字符串数组传递的 `-Pkotlin.incremental=false`、`-Pkotlin.compiler.execution.strategy=in-process`。沿用进程级 JVM Unix-domain/临时目录规避，目录为 `.tmp/r429-jvm`；精确参数见 `.tmp/release-4.2.9/build-command.json`。
- 首轮未引用的点号参数被 PowerShell 拆分，报 `Task '.incremental=false' not found`，**BUILD FAILED in 1m 21s**；保存 `assemble-release-argument-failure.log`。修正参数传递后，`assemble-release.log` 尾部确认 **BUILD SUCCESSFUL in 10m 54s**，689 项任务（686 执行、3 项最新），包含 `lintVitalRelease`。既有 mpv Kotlin metadata 的 lint 诊断没有令最终命令失败。
- 三个实际 APK 的 manifest 和输出 metadata 均确认 `com.okamihoro.ddplaytv`、`4.2.9 / 76`、非 debuggable 和对应 ABI；签名验证、ZIP 完整性、`zipalign -c -p 4` 全部通过。
- 当前 Release 凭据未配置，依现有构建逻辑回退到调试签名。三个包的证书与上一版 4.2.8 一致，SHA-256 为 `e1b82b2732cb93db0c809d21e2f0c90ef3bdd4958c2fc89ef217c082a070cdc6`；没有修改签名配置。
- DEX 中核对来源缓存、TTML 分类、SCC/STL 索引、SRT 规范化和坏字幕组恢复的代码标记；每个 ABI 的 libass、字幕桥接与 mpv 原生库均存在。字幕测试类和压缩字幕测试媒体没有打入 Release。
- 校验脚本与结果见 `.tmp/release-4.2.9/verify.py`、`verification.json`。`source-hashes-before.json`、`source-verification.json` 核对构建及 APK 校验期间源码未变化；构建后仅补写本节和记忆记录。

产物目录：`app/build/outputs/apk/release/`。

| APK | 大小（字节） | SHA-256 |
| --- | ---: | --- |
| `ddplaytv_v4.2.9_arm64-v8a-release.apk` | 68,380,262 | `1929593fd1d5167cdf998f07a64984cf1bcb688ca12ccceec1f8e026a6e0d49c` |
| `ddplaytv_v4.2.9_armeabi-v7a-release.apk` | 64,616,606 | `3812e96f54c50a13bb983077bf9810da7605ab9c0473f7fb097480036e913839` |
| `ddplaytv_v4.2.9_universal-release.apk` | 102,450,122 | `b4b91e7a79904e167339a358d3b24e8fc819fe1c12b845ea2eee4cbf3da98fed` |

本阶段递增版本并验证 Release 构建与 APK，没有重复前述 JVM/模拟器验证，没有安装或操作实体电视，也没有新增提交、推送或远端发布。前文无 Release/版本变更的表述属于此前字幕实施阶段，不否定本节后续授权的打包结果；实体电视验收继续独立记录。

<a id="release-429-tv-install"></a>

## 4.2.9 电视安装（2026-11-15）

用户随后要求「连接到tv然后安装」。使用私有 ADB 端口 `5133` 连接已有记录的 `192.168.31.70:5555`，现场确认 `device`、Hisense / VIDAA_TV / Android 11、已完成启动及 ARM64 支持。安装前实际版本为 `4.2.8 / 75`。

核对 ARM64 APK 仍与本节打包校验的哈希一致后，执行 `adb install -r`，返回 **Success**。安装后实际读回 **4.2.9 / 76**，更新时间为 **16:04:00**；已安装 `base.apk` 的 SHA-256 与本地 ARM64 包一致，均为 `1929593fd1d5167cdf998f07a64984cf1bcb688ca12ccceec1f8e026a6e0d49c`。UID `10111`、首次安装时间 `2026-02-12 10:47:55` 保持不变；未卸载或清空数据。

证据位于 `.tmp/release-4.2.9/`：`tv-device.json`、`tv-connect.log`、`tv-install.log`、`tv-package-before.log`、`tv-package-after.log`、`tv-installed-apk.sha256` 和 `tv-install-verification.json`。

**16:05:02 +08:00** 已断开本次 TV 连接并关闭私有 ADB，核对任务 PID 与 5133 监听均为 0，见 `tv-cleanup-verification.json`。本阶段未主动启动应用、导航、播放、截图或修改设置；安装及包身份验证不代表实体电视运行/视觉验收。本次没有新增提交、推送或远端发布。
