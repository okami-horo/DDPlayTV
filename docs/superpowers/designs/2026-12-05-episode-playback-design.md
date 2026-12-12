# 剧集播放队列与播放器标题

2026-12-05 · 已批准并实施 · 源码基线 `b93ce559` 加本次改动（4.2.11 / 78）

从媒体库、观看历史或文件目录点开已识别的一集时，播放器用同一套整剧队列。遥控器「选集」、上一集、下一集和自动续播都按季集定位。切到有多个同库版本的下一集时，播放器自动挑一份续播。用户随时可以打开「本集版本」换文件。

例如第 3–5 集都在 115 库里，第 3 集有 1080p 和 2160p。选 1080p 开始播放，第 4 集只有 2160p 就播这份，第 5 集两份都齐时回到 1080p。同一集的不同版本共用一行，进度、字幕和弹幕随实际文件读取。

首版复用已有的整剧描述、会话切集与文件解析。实际改动集中在文件浏览接入整剧队列、同库版本选择、播放器展示标题。目录中尚未识别的文件仍可立即播放，后台识别结果在下次发起播放时生效。

## 改动前的播放路径

1. **文件浏览绕过了已有的整剧队列。** 详情、首页续播和已识别历史已经通过 `MetadataPlaybackRequests` 按季集归组。文件浏览则直接提交 `PlaybackReferenceFactory.fromFile()` 生成的目录队列，导致同一集的多个文件可能连续播放。如今文件入口也优先读取已确认的季集绑定。[队列归组](../../../core_metadata_component/src/main/java/com/xyoye/common_component/metadata/MetadataPlaybackRequests.kt) · [文件入口](../../../storage_component/src/main/java/com/xyoye/storage_component/ui/activities/storage_file/StorageFileViewModel.kt)
2. **播放器顶部读了文件名。** 普通切集与 Media3 原生切集曾分别通过 `source.getVideoTitle()` 更新顶部。现在两条路径都读取会话发布的展示标题，文件名称继续服务于真实文件记录和相关媒体匹配。[播放页](../../../player_component/src/main/java/com/xyoye/player_component/ui/activities/player/PlayerActivity.kt) · [文件历史写入](../../../player_component/src/main/java/com/xyoye/player_component/utils/PlayRecorder.kt)

## 入口、顺序与版本

| 入口或资料状态 | 播放内容与定位 |
| --- | --- |
| 剧集详情点一集 | 采用明确的季集和所点的可播文件。详情的版本弹窗按现有规则处理，多份供选择，剩一份直接播放。 |
| 首页、详情续播、已识别历史 | 从真实文件和来源定位整剧，读取该文件自己的进度。原文件已缺且同集仍可定位时，各入口复用详情的替代版本确认规则。历史里没有合并文件的集位提示时采用首个已关联集位。 |
| 文件浏览打开已识别单集 | 用来源 ID、当前内容代次和稳定文件引用查本地 Room。绑定可信且季集明确时，用所点文件作为整剧队列的起点。该查询只读本地缓存。 |
| 文件浏览打开季集待确认或未识别文件 | 立即播放所点文件，目录列表保留原排序和手动切换。自动下一集在明确季集关系的下次点播生效。 |
| 电影、普通单文件历史、投屏 | 电影从媒体库沿用单片及详情版本入口。普通单文件历史按其文件恢复。投屏使用发送端给定的条目、顺序和标题。 |

- **一集按一个固定身份入队。** 使用 `(TMDB 作品 ID, 季号, 集号)`，整剧正片按季号、集号递增，支持跨季。第 0 季特别篇单独成队。队列只纳入快照建立时至少有一个可用文件的集。缺集仍由详情页显示，下一项是快照中的下一个可播集。已发现的整剧队列直接使用完整结果，目录的 200 项回退限制继续只适用于目录。
- **同库自动择版，跨库确认。** 首个文件由点播或续播意图确定。手动切集和自动连播都优先在当前存储库选择，多个有效候选按下述顺序自动决定。当前库无可用候选且其他库有可播版本时，打开目标集的版本选择，即使只剩一份也需确认。用户确认换库后，新库成为后续优先来源。[原整剧决策](2026-11-01-series-playback-queue-design.md#目标与已确认决策) · [当前缺失版本规则](2026-12-05-series-file-version-visibility-design.md)
- **合并集按实际文件的覆盖范围推进。** 若用一份合并文件播放第 3–4 集，自动下一集和上下集按钮越过该文件已经覆盖的集位，下一集指向第 5 集，即使第 4 集有独立版本。选集列表仍可显式点第 4 集并选择它的独立版本。命中当前合并文件时显示「当前文件已包含本集」，保留播放和位置。如果下一集只剩会连带播放之前集数的重叠合并文件，连播先请求确认并说明覆盖范围。原文件的播放仍是一段连续时间轴，标题和进度按实际文件覆盖表达。
- **待选版本、找不到文件和队列结束有不同结果。** 队列启动后冻结已发现的集和候选，择版前现有校验会排除来源代次、文件修订或可用性失效的候选。每次切集准备一份实际文件，打开失败沿用现有错误与重试流程。若目标集已无可用版本，提示该集不可用并停在原位置，用户仍可手动选别集。真正到末尾或关闭全局「自动下一集」时自然结束。

### 同库多版本的自动选择

1. **先兑现明确的播放意图。** 用户点中了一个文件，或点「继续观看」指向已有历史时，优先打开原文件，并读取这份文件的进度。跨库替代仍走已有确认。
2. **切集时按已知规格选同库版本。** 从目标集当前库的有效候选中，优先匹配本次手选文件的「分辨率、视频编码、封装」，依次退到「分辨率、视频编码」和「分辨率」。只用已有的明确值，例如已缓存文件名中的 `1080p`、`H.265` 和扩展名 `mkv`。缺失的值跳过对应匹配层。临时选用备用版本时继续保留手选偏好。
3. **用有序列表提供默认版本。** 缺少匹配项或同档仍有多个时，取版本列表按文件名自然排序后的第一份。重名按稳定文件引用排序，`assetId` 只裁决剩余并列。选版弹窗沿用同一默认顺序并标记正在播放的文件，便于用户理解和手动覆盖。

只给目标集的候选排一次序，选出文件后按已有路径读取它自己的进度。规格匹配的层级参考 Plezy，稳定默认项参考 Jellyfin 已公开的版本列表约定。DDPlayTV 使用 Room 已确认的季集绑定归组，文件名标记只参与选版排序。[Plezy 规格匹配](https://github.com/edde746/plezy/blob/2.26.0/lib/media/media_version.dart#L116-L159) · [Jellyfin 剧集版本与默认顺序](https://jellyfin.org/docs/general/server/media/shows/#multiple-versions)

如果默认候选是会带回前面集数的合并文件，连播优先采用同库的非重叠版本。只剩重叠版本时展示覆盖范围并等待确认。

## 标题与 TV 交互

| 位置或状态 | 展示与操作 |
| --- | --- |
| 播放器顶部 | 现有单行标题用会话已有的展示标题，例如「第 1 季 · 第 3 集 · 旧城来信」。缺集名时显示季集号，未识别时用文件名。合并文件沿用覆盖集数提示，长标题继续用顶部的焦点滚动。 |
| 「选集」面板 | 按季集顺序显示，每集的版本归在同一行。初始焦点落在正在播放的集。正在播放标记与遥控器焦点相互独立，浏览一行时可读完整集名。 |
| 当前集有多个可播版本 | 当前集行提供「换版本」提示，确认进入现有底部选择弹窗，标出正在播的文件。单集且多版本时也可打开「选集」。确认当前文件时原位返回。成功切到另一文件时，读取该文件的进度与轨道状态，并更新本次连播偏好。 |
| 切到另一集需要确认文件 | 跨库或仅剩重叠合并版本时，弹窗以目标集为标题。有效候选显示来源、实际文件名、合并覆盖范围及已有进度。同库同名的条目补充可区分的目录。确认后准备该文件，BACK 返回原集行、上下集按钮或完播控件。 |
| 状态变化期间 | 加载目标文件时保留当前标题与选中集，激活成功后一起更新。确认沿用现有的候选与会话版本校验，关闭弹窗时把焦点交回唤起位置。 |

版本选择复用当前弹窗样式、B 底栏、选集面板和遥控器 BACK。[现有选集布局](../plans/2026-11-11-player-episode-button.md) · [详情与版本弹窗](2026-12-05-series-file-version-visibility-design.md) · [当前播放器列表](../../../player_component/src/main/java/com/xyoye/player/controller/setting/SwitchVideoSourceView.kt)

## 模块分工

```mermaid
flowchart LR
    Entry["详情、历史、文件浏览"] --> Builder["MetadataPlaybackRequests"]
    Room["Room 的作品、季集、文件绑定"] --> Builder
    Builder --> Descriptor["播放描述：季集队列和所选文件"]
    Descriptor --> Session["ActivePlaybackSession"]
    Session --> Resolve["PlaybackSourceResolver"]
    Resolve --> Backend["Media3 / mpv 播放实际文件"]
    Session --> View["顶部标题、选集、上下集与完播"]
    Backend --> History["按来源与文件记进度"]
```

| 模块 | 设计职责 |
| --- | --- |
| `local_component`、`storage_component` | 接收详情、续播、历史和文件点播意图。文件页沿用现有异步请求提交流程，把存储层已有的稳定引用传给构建器。点了哪个文件由用户意图决定。 |
| `core_metadata_component`、`core_database_component` | 扩展 `MetadataPlaybackRequests`，让文件入口与详情、历史共享一条 Room 一致性读取路径。用唯一有效绑定复用现有整剧描述。 |
| `core_contract_component` | 整剧描述与已有季集条目继续用于定位队列。可选的手选规格随既有 `SeriesPlaybackDescriptor` 交接，旧快照按同样方式读入。 |
| `core_storage_component` | 在现有 `PlaybackSourceResolver.resolveSeries()` 内使用一套本地排序。只读取已有候选的索引资料，选定后沿用文件解析、租约和历史读取。 |
| `player_component` | 沿用 `ActivePlaybackSession` 切集、预加载和快照。现有选集面板复用版本选择弹窗，普通切集和 Media3 原生切集都读取已解析的展示标题。 |

沿用已有模块依赖、Room 表和会话。现有整剧投影按季集定位，从实际选择的文件计算合并集覆盖范围，择版由文件解析入口统一处理。手动切集、Media3 预加载和 mpv 完播共用该入口，预加载与完播使用相同的自动连播条件。预加载只有在可保留目标文件的恢复位置时使用。跨库确认继续走已有的受控切集和会话版本校验。[依赖治理](../../../document/architecture/module_dependency_governance.md) · [当前会话切集](../../../player_component/src/main/java/com/xyoye/player_component/playback/session/ActivePlaybackSession.kt#L560) · [Media3 预加载入口](../../../player_component/src/main/java/com/xyoye/player_component/playback/session/ActivePlaybackSession.kt#L670)

### 首播识别与恢复

首次以文件方式播放时，由现有开播回调触发后台识别，下一次点播读取已提交的识别结果。当前会话中原地改标题和队列属于后续体验优化，需要单独验证它与播放进度、预加载和遥控器选择的并发关系。

加密交接继续恢复所选文件、当前位置及整剧描述。新快照顺带保存可选的手选规格，旧快照无偏好时采用稳定候选顺序。原文件失效时走现有恢复失败和同集替代路径。

## 同类项目参考

核对日期为 2026-12-05。下面依据官方说明和固定版本源码。

| 项目 | 已核对的行为与 DDPlayTV 采用的做法 |
| --- | --- |
| Jellyfin Server 12.4、Android TV 0.20.1 | Server 12.0 开始支持剧集版本和逐版本续播。服务端把次版本 ID 映射到主剧集再定位队列。Android TV 从剧集列表获取后续集，用剧集元数据展示剧名和集名，并提供版本选择入口。DDPlayTV 用同样的剧集与版本关系，由既有 Room 绑定跨目录归组。[剧集多版本](https://jellyfin.org/posts/jellyfin-release-12.0/#multiple-versions-for-episodes) · [开始集定位](https://github.com/jellyfin/jellyfin/blob/v12.4/Jellyfin.Api/Controllers/TvShowsController.cs#L259-L289) · [TV 队列](https://github.com/jellyfin/jellyfin-androidtv/blob/v0.20.1/app/src/main/java/org/jellyfin/androidtv/util/sdk/SdkPlaybackHelper.kt#L69-L113) · [TV 标题](https://github.com/jellyfin/jellyfin-androidtv/blob/v0.20.1/app/src/main/java/org/jellyfin/androidtv/ui/playback/CustomPlaybackOverlayFragment.java#L1239-L1255) · [TV 版本入口](https://github.com/jellyfin/jellyfin-androidtv/blob/v0.20.1/app/src/main/java/org/jellyfin/androidtv/ui/itemdetail/FullDetailsFragment.java#L846-L860) |
| Jellyfin 的默认源 | 剧集文档和扫描源码都采用有序默认项。普通版本按名称排序，带分辨率标记的版本采用分辨率排序。Server 12.4 的播放信息优先保留请求所指的版本，以保护该文件的续播记录，其他候选再按直放、直接串流和码率等条件排序。DDPlayTV 借用有序默认项和精确版本续播，同库回退沿用本地稳定文件顺序。[版本列表约定](https://jellyfin.org/docs/general/server/media/shows/#multiple-versions) · [扫描排序](https://github.com/jellyfin/jellyfin/blob/v12.4/Emby.Naming/Video/VideoListResolver.cs#L274-L311) · [播放信息排序](https://github.com/jellyfin/jellyfin/blob/v12.4/Jellyfin.Api/Helpers/MediaInfoHelper.cs#L364-L418) |
| Plezy 2.26.0 | 切集会把正在播放版本的规格带给下一集，用「分辨率、编码、封装」逐层匹配。同集换源保留队列位置，处理 Plex 合并文件时按实际文件身份跳过共用项。DDPlayTV 采用同样的规格层级，并在一次连续播放里记住最近的手选规格，临时回退时继续保留。[切集传递规格](https://github.com/edde746/plezy/blob/2.26.0/lib/screens/video_player/parts/episode_navigation.dart#L154-L160) · [分级匹配](https://github.com/edde746/plezy/blob/2.26.0/lib/media/media_version.dart#L116-L159) · [同集换源](https://github.com/edde746/plezy/blob/2.26.0/lib/services/episode_navigation_service.dart#L131-L163) · [合并文件导航](https://github.com/edde746/plezy/blob/2.26.0/lib/providers/playback_state_provider.dart#L287-L357) |
| Plex、Emby | Plex 官方剧集文档允许客户端对同集多版本自动选择或提供手动选择。Emby 也为同一季集提供版本列表，团队确认下一集由设备适用性决定自动版本。DDPlayTV 让同库多版本自动衔接，同时保留一个可随时打开的版本入口。[Plex 剧集版本](https://support.plex.tv/articles/multiple-editions-tv-shows/) · [Emby 多版本剧集](https://emby.media/support/articles/TV-Naming.html#multi-version-episodes) · [Emby 团队说明](https://emby.media/community/topic/84831-choice-of-version-of-episode-or-movie/) |

同库存储优先、跨库存储确认以及首次识别后下次点播生效，是 DDPlayTV 针对本地和多协议直连存储的决定。各内核的真实连播结果由下列验收用例验证。

## 实施顺序与验收

1. **接通队列与标题。** 先复现文件目录中同集两份导致自动重复，以及详情入口顶部读到文件名。复用现有构建器、以已选文件锚定剧集，双内核验证标题与实际当前集同步。
2. **统一切集与版本。** 让 UI、手动切集、完播和预加载共用会话投影。扩展现有 `SeriesPlaybackDescriptorTest`、`MetadataPlaybackRequestsTest`、`SeriesPlaybackSessionTest` 和版本 DPAD 用例，覆盖多集连续同库自动择版、缺失版本回退、合并集及取消。
3. **验证首播、恢复和 TV 操作。** 验证识别结果用于下次打开，检查旧记录、旧快照与快扫缺失规则。运行对应模块 JVM、Debug 构建、Lint、依赖治理和 API 34 AVD 双内核遥控回归。用同数据截图核对顶部和两层选集流程，真实 TV 验收独立记录。

| 场景 | 通过条件 |
| --- | --- |
| 本地/网络文件浏览、详情、首页与历史分别从同一集进入 | 同一个季集身份、整剧顺序与集名。选中的实际文件和进度分别正确。 |
| 第 3 集有两份，第 4 集和第 2 季首集可播 | 选集各只有一行。手动前后和自动连播均进入正确邻集，关自动连播仍可手动切。 |
| 当前库多集均有 1080p 和 2160p | 手选 1080p 起播，后续集直接匹配 1080p。相同分辨率有多个文件时优先匹配已知编码与封装。中间只有 2160p 时照常续播，之后回到可匹配的手选规格。两内核全程自动选择同库版本。 |
| 标签缺失、候选同档、存在文件观看历史 | 打乱候选读出顺序或重新扫描后，默认版本仍按文件名和稳定引用可预测地选出。自动连播从所选文件自己的进度开始，明确的历史续播定位原文件。 |
| 跨来源单候选、同集手动换版本 | 选择只覆盖目标集。确认后读取该文件的进度，取消后游标、焦点、播放或完播状态正确。手动确认的版本成为本次后续择版偏好。 |
| 第 3–4 集合并，第 4 集另有独立版 | 播完合并文件到第 5 集。显式选第 4 集可播独立版。重叠合并需确认，标题和历史能识别文件覆盖。 |
| 快扫缺失、来源故障、全剧末尾 | 已确认缺失的文件在择版前排除。所选文件发生读取错误时提示重试，末尾自然结束。 |
| 首播前尚未识别，随后重新点播 | 首播立即播放文件，目录列表可手动切。识别完成后重新点播即可显示集名并以整剧连播。 |
| 重建、进程恢复、旧快照 | 恢复已选集、原文件和独立进度。旧记录仍可读，过期队列、弹窗和预加载回调无法修改新状态。 |
| TV 纯 DPAD、普通和放大字体 | 单集多版本可达，长集名可读，BACK 逐层返回到正确按钮或行；Media3/mpv 各覆盖手动与自动衔接。 |

## 本地验证

- 2026-12-05 使用项目本地 JDK、SDK 和 Gradle 缓存构建 Debug 与测试 APK，运行全量 Debug JVM、Android Lint、模块依赖治理和本次 Kotlin 文件的格式检查。最终日志为 `BUILD SUCCESSFUL in 5m 31s`。JVM 结果为 629 项通过，2 项既有 FTP/SMB 协议测试跳过。[Gradle 日志](../../../.tmp/episode-playback/verification-final-green.log)
- 同库多版本的回归在基线上复现了请求选版。通过后的 JVM 用例覆盖已知规格匹配、无标签时的稳定默认顺序、选中版本的进度、跨库与重叠合并确认、已确认缺失的历史版本和会话恢复。[基线复现](../../../.tmp/episode-playback/red-resolver.log)
- API 34 模拟器上的两个安装包与本地 Debug APK 的 SHA-256 一致。`WatchHistoryInstrumentedTest` 验证了 30 个不同用例，首轮 29 项通过，清理旧文件浏览用例残留的一条测试历史后，空首页用例单独通过。新增文件目录用例验证了未识别时的手动文件列表，以及绑定集数后重新打开、按所点版本进入整剧队列。Media3 和 mpv 均验证了跨季自动择版、集名和跨库确认。[安装校验](../../../.tmp/episode-playback/installed-green-hashes.txt) · [回归日志](../../../.tmp/episode-playback/device-green.log) · [空首页补测](../../../.tmp/episode-playback/device-empty-history-retry.log)
- 130% 字号的双内核连播与单集换版共 3 项通过。实际查看了选集和换版截图，确认当前集、版本与各自的进度可辨认。冷启动后只用 DPAD 进入媒体库、返回并退出至桌面。验证后关闭任务模拟器及独立 ADB。[大字号日志](../../../.tmp/episode-playback/device-font130.log) · [选集截图](../../../.tmp/episode-playback/normal-queue-auto-next-2.png) · [换版截图](../../../.tmp/episode-playback/font130-single-episode-version-picker.png) · [DPAD 日志](../../../.tmp/episode-playback/dpad-smoke-final.log) · [模拟器清理](../../../.tmp/episode-playback/avd-cleanup.json)
- 两个额外的旧文件浏览兼容用例在弹幕步骤超时。基线 `b93ce559` 的弹幕底栏按钮已用于显隐切换，用例仍在等待添加弹幕面板。[旧兼容用例日志](../../../.tmp/episode-playback/device-browser.log)
- 实体电视及真实远程存储库待验收。本次 Android 验证使用模拟器内的媒体夹具和独立的存储库记录。
