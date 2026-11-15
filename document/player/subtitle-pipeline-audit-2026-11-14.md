# 字幕处理链路排查（2026-11-14）

后续状态（2026-11-15）：用户已授权修复，S01–S08 已实施并完成本地验证，见 [R01–R08 执行账本](../../docs/superpowers/plans/2026-11-15-subtitle-pipeline-repairs.md)。下文保留修复前的审计事实与证据，不表示这些缺陷仍未处理。

普通 UTF-8 SRT 已接入 Media3 的解析、真实轨道、完整 Cue 和显示链路；ASS/SSA 使用 libass，mpv 使用原生字幕。当前链路仍有 8 项缺口，集中在文件发现、缓存身份、失败处理和旧格式兼容。以下 7 项是本轮确认的问题，S04 是此前已经登记、目前仍未实现的恢复 TODO。

本轮仅排查并记录，未修改生产代码。基线为 `5d5c23880f9118ca703edbcda3399784f102011f`，Media3 `1.11.1`、Kotlin `2.2.10`；版本分别核对自 [gradle.properties](E:/Project/DDPlayTV/gradle.properties:22) 和 [build.gradle.kts](E:/Project/DDPlayTV/build.gradle.kts:19)。

## 发现

P1 表示应优先处理的内容串用、异常逃逸或播放中断风险；P2 表示特定格式、文件名或时间区间下的功能错误。严重程度按触发后的影响判断，不代表已测出发生频率。

| 编号 | 优先级 | 问题 | 影响范围 | 证据 |
| --- | --- | --- | --- | --- |
| S01 | P1 | 不同来源的同名字幕缓存互相覆盖 | 使用公共远程缓存路径的来源；重新播放时可能串用其他影片字幕 | 实际缓存写入复现，历史复用后果由源码确认 |
| S02 | P1 | 损坏 SCC 的解析异常逃出加载协程 | Media3 旧控制器兼容路径 | 实际 manager 调用抛出 NumberFormatException；应用崩溃风险为源码推断 |
| S03 | P1 | 控制器把“请求已接受”当作“加载成功” | mpv 外挂字幕及 Media3 SCC/STL | 实际 ControlWrapper 调用时序复现，选轨与历史后果由源码确认 |
| S04 | P1 | 压缩字幕错误上升为整个播放错误 | Media3 的 MKV 压缩文字轨 | 现有提取测试与异常传播源码；已有恢复 TODO |
| S05 | P2 | 解析层支持的格式被入口过滤 | SSA/VTT/DFXP/XML 的手动选择与自动发现 | 实际 MIME 分类、入口谓词和匹配函数复现 |
| S06 | P2 | 自动匹配仅检查视频名的字符串前缀 | 同目录的集数名称相互包含 | Episode1.mkv 错配 Episode10.srt 的实际调用复现 |
| S07 | P2 | 旧时间查询漏掉单条、最后一条及长字幕 | Media3 SCC/STL 的兼容文字显示 | 实际查询函数的三个边界复现 |
| S08 | P2 | GBK/Big5 SRT 有 Cue 但中文字乱码 | Media3 外挂 SRT | 实际 Media3 默认解析器字节输入复现，UTF-8 对照通过 |

### S01：远程字幕缓存没有完整来源身份

- **触发与影响**：两个来源分别含有 `ShowA/Season01/Episode01.srt` 和 `ShowB/Season01/Episode01.srt`。缓存只保留 `Season01/Episode01.srt`，第二次下载覆盖第一次的内容。此前影片的播放历史仍指向这个存在的文件，重新打开时会复用被替换的字幕。
- **源码证据**：[AbstractStorage.cacheSubtitle](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/AbstractStorage.kt:83) 只传入直接父目录名和文件名；[SubtitleUtils.saveSubtitle](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/utils/subtitle/SubtitleUtils.kt:25) 用这两部分创建目标路径，并删除已有文件；[历史字幕恢复](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/source/factory/StorageVideoSourceFactory.kt:187) 仅检查路径存在。
- **复现**：调用生产 `saveSubtitle` 两次，仅用 Robolectric shadow 将缓存根目录指向测试目录。两次返回路径相同，读取第一次返回的路径已得到第二份文本。没有发起真实远程请求；来源到目录名的映射已经核对源码。
- **最小修复方向**：缓存键包含媒体库/来源及字幕完整文件身份，保留旧绑定的恢复策略。可以在当前保存入口生成稳定键，无需引入新缓存框架。正确性要求是不同文件的绑定始终读取各自内容。

### S02：损坏 SCC 的解析异常缺少加载边界兜底

- **触发与影响**：用户选择结构损坏的 `.scc` 文件时，加载应失败并保留可用状态。当前 `NumberFormatException` 等异常可以逃出解析入口，进入没有异常处理的主线程生命周期协程。
- **源码证据**：[FormatSCC](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/subtitle/format/FormatSCC.java:95) 直接拆分字段并解析十六进制；内部只捕获 NullPointerException。[parserSource](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/subtitle/ExternalSubtitleManager.kt:152) 只捕获 FatalParsingException；[loadSubtitleAsync](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/controller/subtitle/ExternalSubtitleView.kt:177) 只有 try/finally。
- **复现输入**：文件内容为 `Scenarist_SCC V1.0\n\n00:00:01:00\tZZZZ\n`，实际调用 `ExternalSubtitleManager.loadSubtitle` 抛出 NumberFormatException。已验证异常逃逸；没有在设备上触发并观察应用进程崩溃，崩溃风险依据协程调用链推断。
- **最小修复方向**：在文件加载/解析边界接住可预期的 IO 和内容解析异常，保持协程取消传播，返回明确失败。与 S03 配合，在失败时保留原字幕及绑定。边界收敛即可，无需逐个重写旧解析器。

### S03：控制器提前发送添加完成、取消原轨并保存路径

- **触发与影响**：加载一个不存在或内容无效的外挂字幕。控制器先接受请求，实际读取随后失败，但调用方已经取消原生字幕、选中新轨、通知历史观察者。字幕菜单和历史路径可能因此记录一个未成功加载的文件。
- **源码证据**：[ExternalSubtitleView.addTrack](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/controller/subtitle/ExternalSubtitleView.kt:124) 先记录轨道、启动异步加载并返回 true；[ControlWrapper.addTrack](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/wrapper/ControlWrapper.kt:54) 随即执行 complete；[selectTrack](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/wrapper/ControlWrapper.kt:107) 取消内核字幕选中。完成通知经 [PlayerActivity](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player_component/ui/activities/player/PlayerActivity.kt:633) 到 [PlayerViewModel](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player_component/ui/activities/player/PlayerViewModel.kt:252)，可以更新历史字幕路径。
- **复现与范围**：使用真实 ControlWrapper，协作者仅接受请求、从未报告加载完成，仍观察到“接受请求 → 取消内核选轨 → 选中控制器轨 → 发布历史观察通知 → 完成回调”。数据库落盘和真实页面后果未做集成复现。mpv 的 [字幕添加分流](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/kernel/impl/mpv/MpvVideoPlayer.kt:412) 经过该控制器；Media3 的 SCC/STL 也经过这里。Media3 普通 SRT/ASS 等真实轨道导入已有独立异步完成回调。
- **最小修复方向**：沿用现有内核回调方式，在控制器真实加载成功后再选轨、通知完成和持久化；失败/取消保留原选择。统一已有完成语义可以减少两条入口的行为差异，不需要新任务框架。

### S04：压缩字幕出错仍会中断 Media3 播放（已有 TODO）

- **触发与影响**：MKV 压缩文字轨包含损坏 zlib、超限解压、尾随数据或当前未支持的 lacing。提取阶段直接抛出 ParserException，缺少只跳过可恢复字幕错误并保留音视频的路径。处理发生在提取阶段，源码没有按当前选中的字幕轨隔离这类块。
- **源码与测试**：[块处理](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/kernel/impl/media3/LibassMatroskaExtractor.kt:146) 和 [inflate](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/kernel/impl/media3/LibassMatroskaExtractor.kt:246) 抛出容器异常；[播放器错误出口](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/kernel/impl/media3/Media3VideoPlayer.kt:648) 转交播放错误。现有 [ZlibSubtitleExtractionTest](E:/Project/DDPlayTV/player_component/src/test/java/com/xyoye/player/kernel/impl/media3/ZlibSubtitleExtractionTest.kt:138) 明确预期损坏与超限输入抛异常，本轮执行通过；未新增设备上的损坏 MKV 播放实验。
- **既有约束**：[压缩字幕容错 TODO](E:/Project/DDPlayTV/docs/superpowers/plans/2026-11-04-media3-subtitle-hardening.md#compressed-subtitle-error-tolerance-todo-2026-11-04) 已登记此缺口。原 115 视频问题在 2026-11-08 已由用户确认关闭，本条不重新打开原片排查。
- **最小修复方向**：校验 Block/BlockGroup 消费与状态恢复后，只隔离可恢复的字幕块错误，保留大小/比例上限。不能直接吞掉所有容器异常；复用当前 extractor 的局部恢复比另建解复用链更易维护。

### S05：格式支持列表在入口和解析层不一致

- **触发与影响**：同名 `.vtt` 或 `.ssa` 等字幕存在，但自动加载找不到，播放器文件选择器也不显示。底层能识别格式的能力无法从常规入口使用。
- **源码证据**：[MediaUtils 白名单](E:/Project/DDPlayTV/core_system_component/src/main/java/com/xyoye/common_component/utils/MediaUtils.kt:25) 只有 ASS/SCC/STL/SRT/TTML；[Media3 MIME 分类](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/kernel/impl/media3/Media3ExternalSubtitle.kt:68) 还支持 SSA/VTT/DFXP/XML。[文件选择器](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/controller/setting/SwitchSourceView.kt:341)、[本地同目录查找](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/storage/impl/VideoStorage.kt:114) 和 SubtitleFinder 使用前一份列表。
- **复现**：分别向实际 Media3 分类函数、`isSubtitleFile` 和 `SubtitleFinder.preferred` 输入 SSA/VTT/DFXP/XML；前者返回 MIME，后两者拒绝。XML 的实际内容仍需按 TTML 校验，扩展名本身不保证有效。
- **最小修复方向**：对齐已维护格式的入口列表并覆盖发现到导入的测试。当前集合规模很小，修正现有列表即可，无需构建通用能力注册系统。

### S06：集数前缀导致自动字幕误配

- **触发与影响**：播放 `Episode1.mkv`，目录中只有 `Episode10.srt` 时，系统自动选了后者。自动发现应保留视频文件身份，同时允许 `.chs` 等语言后缀。
- **源码与复现**：[候选判断](E:/Project/DDPlayTV/core_storage_component/src/main/java/com/xyoye/common_component/utils/subtitle/SubtitleFinder.kt:79) 直接 `startsWith`，实际 `preferred(listOf("Episode10.srt"), "Episode1.mkv")` 返回 Episode10.srt。
- **最小修复方向**：在完整视频基名后要求文件名结束或允许的分隔符，保留语言/版本后缀。只收紧现有匹配边界即可，不引入剧集识别依赖。

### S07：SCC/STL 兼容时间轴会漏字幕

- **触发与影响**：查询把最后一条的“开始时间”作为最大结束边界，并调用右端不包含的 subMap，同时只回看 10 秒，导致本应显示的字幕被漏掉。
- **源码证据**：[findSubtitle](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/subtitle/ExternalSubtitleManager.kt:104) 的 `lastKey`、10 秒窗口和 `subMap(startMs, endMs)` 共同造成遗漏。
- **实际查询复现**：注入普通 TimedTextObject 后调用生产 getSubtitle：仅一条 0–30 秒字幕，在第 1 秒返回空文字；存在 0–3 秒和 20–30 秒两条时，第 21 秒漏最后一条；存在 0–30 秒和 60–65 秒两条时，长字幕在第 1 秒出现、第 15 秒消失。这些是查询层复现，没有使用 SCC/STL 文件做像素测试。
- **影响边界**：当前 Media3 普通 SRT 走原生 Cue，mpv 走原生字幕，均不经过这个查找函数；主要影响 Media3 的 SCC/STL 兼容文字路径。现有 [ordinaryTextSubtitle 测试](E:/Project/DDPlayTV/player_component/src/test/java/com/xyoye/subtitle/ExternalSubtitleManagerTest.kt:38) 只断言对象非 null，空文字也能通过。
- **最小修复方向**：按实际活动区间查询，覆盖最后开始点及持续超过 10 秒的事件；测试断言具体文字和清屏时间。修正已有查询算法即可，无需更换渲染器。

### S08：GBK/Big5 SRT 缺少编码兼容

- **触发与影响**：中文外挂 SRT 使用 GBK 或 Big5 时，能解析时间戳并产生非空 Cue，导入校验因此通过，但显示内容已损坏。
- **源码证据**：[Media3ExternalSubtitle.prepare](E:/Project/DDPlayTV/player_component/src/main/java/com/xyoye/player/kernel/impl/media3/Media3ExternalSubtitle.kt:102) 将原始字节直接交给默认解析器，仅验证存在 Cue，随后仍保存原始字节；缓存保存入口也未转码。固定版本的 [Media3 SubripParser](https://github.com/androidx/media/blob/1.11.1/libraries/extractor/src/main/java/androidx/media3/extractor/text/subrip/SubripParser.java#L174) 使用 BOM 检查，未检测到时采用 UTF-8。
- **复现**：相同中文 SRT 文本分别编码为 UTF-8、GBK、Big5，输入生产 DefaultSubtitleParserFactory；UTF-8 文本完整，GBK/Big5 产生包含 U+FFFD 的非空字幕。此处验证的是解析器字节输入及校验条件；未声称完成 Android 整文件导入或设备渲染。
- **最小修复方向**：在现有有界导入步骤规范化文本编码，或提供明确编码选择，保留 UTF/BOM 的正确行为。修复应同时覆盖预校验与实际缓存字节，避免“校验正确、播放仍乱码”；无需修改渲染层。

## 当前链路与覆盖

外挂入口依次涉及历史路径恢复、同目录匹配/远程缓存、手动文件选择，再进入 ControlWrapper。内嵌轨直接由播放器提取。具体维护契约继续以 [subtitle-rendering.md](E:/Project/DDPlayTV/document/player/subtitle-rendering.md) 为准。

| 路径 | 当前处理链 | 本轮覆盖 |
| --- | --- | --- |
| Media3 内嵌普通文字/位图 | 默认提取/解析 → TextRenderer → MixedSubtitle 完整 Cue → SubtitleController → SubtitleImageView 内的 SubtitleView | 源码、现有 JVM 回归；未新做像素/真实位图几何验证 |
| Media3 外挂 SRT/VTT/TTML 等 | Media3ExternalSubtitle 读取与预校验 → SubtitleConfiguration → 重建当前 source → 实际轨道出现后选中 → 原生 Cue 显示 | 格式/编码探针、源码及现有身份/轨道/Cue/偏移测试；未新做设备导入 |
| Media3 内嵌/外挂 ASS/SSA | 提取阶段输入或完整外挂文档 → source 独立的 Media3SubtitleInput → libass → 独立 GPU overlay | 提取、轨道/来源隔离、输入/资源测试与源码；JNI/GLES 仅抽查 |
| Media3 外挂 SCC/STL | ExternalSubtitleView → ExternalSubtitleManager/FormatFactory → 定时查询 → 旧文字视图 | 解析异常、接受/完成时序和活动区间探针 |
| mpv 内嵌/外挂 | 内嵌由原生解复用；外挂经控制器及 MpvSubtitleRendererBackend/native bridge 加载 → 原生字体/时钟/OSD Surface | 应用层分流、加载/取消/清除及所有权源码；未新运行 mpv 原生播放 |
| 选轨、设置与生命周期 | 快捷面板 → 控制器/内核；统一持久化偏移、按实际格式显示样式、源切换清理、释放缓存 | 关键调用链、现有 JVM 测试；未新做 TV DPAD/重建/长期资源测试 |

模块职责按当前架构核对：core_storage 负责来源发现/缓存，core_system 提供格式列表与设置，player 负责内核适配/字幕显示，PlayerActivity/ViewModel 连接历史持久化。本轮建议都落在现有责任边界，未要求新增模块或跨 feature 直接依赖。

## 已核对的合理行为

- 普通文字/位图传递完整原生 Cue，包含样式和定位信息；没有发现整条普通 SRT 路径被错误送入 libass。
- ASS/SSA 按格式分流到 libass，内嵌和外挂共用渲染能力；source、轨道与字体有隔离/代际控制。
- Media3 已维护格式的外挂预校验、大小上限、取消、实际轨道完成回调和稳定 URI 身份已有实现。S03 的问题范围是控制器兼容入口及 mpv 外挂入口。
- 2026-11-04 修复的偏移状态、按当前格式展示样式、外挂重复添加问题保持现有修复状态；历史比较文档中的旧缺陷不计入本次发现。
- Off 隐藏输出并保留已选轨道，属于既定产品语义。普通 Cue 改偏移时重建 source 用于恢复已消费 Cue，保留位置/暂停/倍速/队列；短暂缓冲属于已记录限制。
- 压缩块/字体/外挂文件的大小限制是必要资源边界；S04 关注可恢复错误的隔离，不建议取消限制。Atlas、帧失效与 Surface 恢复已有实现，物理电视性能仍需独立证据。

## 验证记录

针对本轮发现编写了临时探针，使用 init script 将其加入 player 的测试源集，未改动正式 Gradle 配置或生产源码。探针**断言当前问题确实存在**，通过表示观察结果稳定，不表示软件已修复。

最终运行（2026-11-14，JDK 17，离线依赖）：

```powershell
$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=E:/Project/DDPlayTV/.tmp/subtitle-audit-jvm -Djava.io.tmpdir=E:/Project/DDPlayTV/.tmp/subtitle-audit-jvm'
& 'E:/Project/DDPlayTV/scripts/dev-env/gradlew-local.bat' :player_component:testDebugUnitTest --offline --console=plain --max-workers=2 --init-script 'E:/Project/DDPlayTV/.tmp/subtitle-pipeline-audit-2026-11-14/audit.init.gradle'
```

已读取输出尾部：**BUILD SUCCESSFUL in 43s**。逐个汇总 JUnit XML 得到 **188 项、0 失败、0 错误、0 跳过**，其中原有用例 178 项，本轮探针 10 项。原有 ZlibSubtitleExtractionTest 的损坏/超限异常用例也在此范围。

| 尝试 | 结果 | 说明 |
| --- | --- | --- |
| player-tests.log | BUILD FAILED，2m 57s | 临时探针错误使用 RuntimeEnvironment 泛型，编译失败；修正探针。日志还含 Kotlin daemon 临时目录问题及回退 |
| player-tests-rerun.log | BUILD FAILED，1m 6s；187 项中 2 项失败 | 探针将 Windows 路径直接交给 Android URI，盘符被当成 scheme；改为直接验证实际解析器字节输入，缩小声明范围 |
| player-tests-final.log | BUILD FAILED，36s；188 项中 1 项失败 | 时序探针缺 Robolectric，Android Uri mock 导致构造轨道失败；补齐 runner 后重跑 |
| player-tests-verified.log | BUILD SUCCESSFUL，43s；188 项全部通过 | 本轮最终结果，XML 已保存到审计目录 |

这些失败发生在临时验证代码和宿主环境适配中，未据此判定为生产缺陷。最终时序探针仍有“JDK 17 默认不运行 SDK 36”的 Robolectric 提示，本次执行没有跳过项；本报告不声明 Android 36 实机兼容。

本地证据目录（忽略产物，不纳入版本控制）：[subtitle-pipeline-audit-2026-11-14](E:/Project/DDPlayTV/.tmp/subtitle-pipeline-audit-2026-11-14)。其中保留 `audit.init.gradle`、`audit-src/`、四次 Gradle 日志、`test-summary.json` 和完整 `test-results/`。核心复现输入与结果已在各发现中记录。

### 结构搜索与工具边界

ast-grep `0.40.5` 用于 Kotlin 调用结构核对，搜索结果均回到源文件读取；规则作用域限制到相应文件。

| 规则/模式 | 作用域 | 命中与核对 |
| --- | --- | --- |
| native_external_parser：`$R.prepare($$$ARGS)` | Media3VideoPlayer.kt | 2 处语法匹配，其中 1 处为外挂 prepare，另一处为 player.prepare |
| ui_format_filter：`isSubtitleFile($$$ARGS)` | SwitchSourceView.kt | 1 处 |
| candidate_prefix：`$R.startsWith($$$ARGS)` | SubtitleFinder.kt | 1 处 |
| compatibility_submap：`$R.subMap($$$ARGS)` | ExternalSubtitleManager.kt | 1 处 |
| compatibility-parse-catch：catch_block 且位于 parserSource | ExternalSubtitleManager.kt | 1 处，只捕获 FatalParsingException |
| track_publication：`$R.setTrackAdded($$$ARGS)` | ControlWrapper.kt | 1 处 |
| decompression_failure：`throw malformed($$$ARGS)` | LibassMatroskaExtractor.kt | 7 处 |
| cache_save：`SubtitleUtils.saveSubtitle($$$ARGS)` | AbstractStorage.kt | 1 处 |

AST 输出保留为 `ast-evidence.json`、`ast-supplement.json` 和 `parser-catch.json`。早期 catch 文本模式未命中，以及不受支持的 `run --kind` 调用，均已用 scan 的节点类型规则补证；未把工具模式失败解释为源码没有 catch。

Claude Context 不可用，使用 rg 文件定位、定向读取和 AST 核对继续；未安装工具或初始化索引。本轮未执行 jscpd/semgrep，未作重复率或安全规则扫描结论。没有生产补丁，未重新执行全仓 lint、打包或全模块测试。

## 尚未建立的证据

本轮没有新运行 Android 仪器测试、TV DPAD、原生/GPU 像素、PGS/VobSub/DVB 实片几何、HDR 合成、长时间性能和多协议现场下载测试；历史设备结果维持各自日期与范围。JNI/GLES、SevenZip/下载辅助及各存储协议只按字幕调用边界抽查。

本报告的确定结论适用于所列源码和复现输入；无法据此保证任意编码、容器或字幕文件都可正常显示。原 115 视频问题继续保持用户确认关闭，字幕亮度以及其他已撤回/延期方案保持原状态。后续修复应以具体发现和回归场景为范围。
