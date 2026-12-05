# 剧集文件版本与缺失提示

2026-12-05 · 已实施 · 基线 `a73012eb`

快扫会保留已确认缺失文件的季集关联和观看记录。修复前的版本弹窗直接使用这些关联，删掉的文件也会一直占一行。现在播放选项只显示当前可播的文件。[现有快扫设计](2026-11-30-series-episode-scan-design.md#缺失改名和恢复) · [版本选择逻辑](../../../local_component/src/main/java/com/xyoye/local_component/ui/metadata/MetadataDetailActivity.kt#L691)

## 剧集卡和版本选择

| 同一集的状态 | 页面表现 | 遥控器确认集卡 |
| --- | --- | --- |
| 有两份或更多可播版本 | 卡片按可播文件计数，例如「2 个版本」。 | 打开版本选择，只列可播文件。每一行显示该文件的来源、名称和自己的观看进度。 |
| 只剩一份可播版本 | 显示普通可播卡片，省去版本数量。 | 直接从保留文件自己的进度播放。 |
| 所有已知版本都已确认缺失 | 保留原集卡及上次观看信息，标注「文件缺失」。本季统计为一集缺失。 | 提示本集文件缺失，焦点移到可用的「扫描剧集」入口。 |

本季可播数和缺失数按季集去重。一个文件覆盖多集时，每一集根据自己的可播版本判断状态。新创建的整剧队列也使用当前可播版本。[整剧播放队列设计](2026-11-01-series-playback-queue-design.md)

## 续播和观看记录

- 上次观看的文件仍可播时，主操作从该文件的原进度续播。
- 上次观看的文件已缺失、同集还有可播版本时，主操作显示「选择可用版本」。续播区说明「上次版本缺失」，并显示上次的观看进度。弹窗仅列出可播版本，即使只有一份替代文件，也由用户确认后从它自己的进度播放。
- 上次观看的整集已缺失时，续播区保留集号、缺失原因和原观看记录。其他剧集照常选播。

例如第 8 集原有 A、B、C 三份文件，上次看的 A 播到了 42%，B 播到了 18%。扫描确认 A 和 C 已缺失后，点第 8 集直接从 B 的 18% 播放。从续播区进入则先确认 B，A 的 42% 只作为上次观看记录显示。

## 扫描结果和恢复

- 只有成功读完该文件所在目录，并确认目录清单里没有该文件，才把它记为缺失。来源离线、权限失败或清单不完整时，沿用该目录的上次确认结果，反馈「未能核对」。同一次扫描里，成功核对的其他目录可以提交结果。
- 确认缺失后，已入库的版本从播放选项和版本数中消失。扫描摘要反馈本次确认缺失的文件数量，每个新确认缺失的文件计一次。此前已标记缺失的文件在打开详情时应用同一套规则。
- 保留缺失文件的季集关联、所在目录和观看记录，旧版本可在「管理资料」中查看。再次核对到同一文件身份时，把该版本及原进度恢复到播放选项。不同文件匹配到同一集时，使用它自己的观看记录。
- 目录核对结果更新时，如果版本弹窗正打开，就刷新其中的可播列表。当前焦点对应的文件还在时，焦点留在原项。该项消失时，焦点落到第一个可播版本，等用户确认。扫描确认整集缺失时，关闭弹窗并提示原因，焦点回到可达的集卡或扫描入口。

## 验收场景

| 操作 | 验收结果 |
| --- | --- |
| 第 8 集有三份文件，删除两份并扫描 | 卡片恢复为普通单版本状态，确认集卡直接播放保留文件。摘要反馈本次确认缺失两份，本季可播集数保持原值。 |
| 第 8 集有三份文件，删除一份并扫描 | 卡片显示「2 个版本」，弹窗恰有两个选项，两份剩余文件各自展示自己的进度。 |
| 删除上次观看的文件，保留同集另一份 | 续播区保留原进度。弹窗里仅有保留文件，确认后按该文件的进度播放。取消弹窗返回续播按钮。 |
| 删除最后一份文件后扫描，再恢复原文件并扫描 | 首次显示「文件缺失」并保留集卡。第二次恢复该版本、原进度和可播计数。 |
| 同一集中一个来源完整核对后确认缺失，另一个来源离线 | 只更新已核对来源。离线来源保留上次状态，摘要说明核对失败。 |
| 打开弹窗时扫描刚好确认当前聚焦的文件缺失 | 缺失项消失，焦点落到可播项。全部缺失时返回缺失集卡或扫描入口。 |
| 打开已经有缺失记录的剧集，连续两次扫描均无变化 | 打开时直接使用可播列表。两次摘要均显示无变化。 |

## 架构与改动

```mermaid
flowchart LR
    scan[完整目录核对] --> room[Room 文件状态]
    room --> detail[剧集详情的每集版本状态]
    detail --> ui[集卡、续播、版本弹窗]
    ui --> play[提交所选文件和季集]
    room --> play
```

**扫描写入、页面订阅。** `MetadataRepository.reconcileSeriesDirectory` 已在事务中验证目录完整性、来源代次和资产版本，只对本剧范围内的文件更新 `available` 和修订号。标记缺失时保留季集关联和历史，缺失文件的目录也能继续参加扫描。`MetadataLibraryViewModel.state` 已订阅 Room 的资产、作品绑定、季集关联与历史，详情应随每个目录的已提交结果刷新。`seriesScans` 提供任务进度和摘要。[目录对账](../../../core_metadata_component/src/main/java/com/xyoye/common_component/metadata/MetadataRepository.kt#L194) · [详情的数据订阅](../../../local_component/src/main/java/com/xyoye/local_component/ui/metadata/MetadataLibraryViewModel.kt#L33)

**详情统一计算每集可播版本。** 在 `local_component` 的详情逻辑内，从同一份 `MetadataLibraryState` 按 `(季号, 集号)` 生成每集的已知文件和可播文件。所有已知文件都已确认缺失时，才标记整集缺失。可播文件复用当前的可播性判定，供集卡计数、点播和续播选项共同使用。分组覆盖各季，集卡渲染时取当前季，续播按上次观看的季集定位。集卡只剩一个可播版本时直接播，续播换文件时显式打开同一集的版本弹窗。「管理资料」使用完整文件记录，电影与季集待确认的普通文件使用各自的入口。[详情页分组](../../../local_component/src/main/java/com/xyoye/local_component/ui/metadata/MetadataDetailActivity.kt#L244)

**让弹窗接收更新。** `BottomActionDialog.updateActions` 按 `actionId` 更新列表，重算视口高度。详情页持有打开的弹窗和季集键，随 Room 提交的数据刷新。焦点按 `assetId` 恢复，该行消失则聚焦首个可播项。焦点在「取消」时保持原位。选项变空后，详情页关闭弹窗、提示原因并引导到扫描入口。点击用最新版本列表查找 `assetId`，再交给现有播放请求。[通用弹窗列表和测量](../../../core_ui_component/src/main/java/com/xyoye/common_component/weight/BottomActionDialog.kt#L90)

**按所选文件校验和续播。** `MetadataPlaybackRequests` 在 Room 事务内重读文件和来源，整剧队列已由 `playbackAssets` 排除缺失、来源代次过期或资料已变化的文件。进入播放器前，存储层再次验证所选文件，并按文件键与来源读取它自己的进度。详情提交 `assetId` 与用户所选的季集，合并文件也能从正确集位进入队列。[播放请求](../../../core_metadata_component/src/main/java/com/xyoye/common_component/metadata/MetadataPlaybackRequests.kt#L19) · [队列资产查询](../../../core_database_component/src/main/java/com/xyoye/common_component/database/dao/MetadataDao.kt#L64) · [来源校验与进度回读](../../../core_storage_component/src/main/java/com/xyoye/common_component/source/handoff/PlaybackSourceResolver.kt#L214)

扫描摘要复用 `SeriesScanState.missing`，文案为「本次确认 2 个文件缺失」。该计数包含持有本剧关联、仍待确认季集的文件，所以数量描述的是目录核对结果。剧集详情和扫描任务页使用同一计数。[扫描摘要](../../../core_metadata_component/src/main/java/com/xyoye/common_component/metadata/SeriesEpisodeScanner.kt#L35)

## 本地验证

- 最终 Debug 和仪器 APK 构建、JVM 测试、Lint、模块依赖检查与改动范围 Kotlin 格式检查通过。Gradle 日志以 `BUILD SUCCESSFUL in 11m 28s` 结束。JVM 共 625 项，623 项通过，FTP 和 SMB 的两个既有集成用例跳过。[Gradle 日志](../../../.tmp/episode-version-picker/acceptance-final-build.log)
- 修复前的 Debug APK 复现三项回归，分别是删除至单版本后仍展示版本计数、弹窗保留已确认缺失的行，以及续播弹窗显示旧文件。修复后的实际文件扫描确认三份删至一份后直接播放保留文件。Room 状态提交验证打开的弹窗由三项变两项再变一项，保留或迁移焦点，全部缺失时关闭并聚焦扫描入口。[修复前用例](../../../.tmp/episode-version-picker/red-device-confirmed.log) · [详情和播放仪器测试](../../../app/src/androidTest/java/com/okamihoro/ddplaytv/ui/tv/WatchHistoryInstrumentedTest.kt)
- API 34 模拟器通过 31 项剧集详情、Media3/mpv、整剧队列与通用弹窗测试。全程 DPAD 冒烟覆盖冷启动、进入媒体库、BACK 返回顶栏并退出到桌面。两份已安装 APK 的 SHA-256 与本地包一致。已查看最终版的单选续播弹窗和扫描结果截图，并确认任务模拟器和独立 ADB 已退出。[仪器测试日志](../../../.tmp/episode-version-picker/acceptance-device-suite.log) · [DPAD 冒烟](../../../.tmp/episode-version-picker/dpad-cold-smoke.log) · [单选续播](../../../.tmp/episode-version-picker/available-version-picker.png) · [扫描结果](../../../.tmp/episode-version-picker/episode-scan-result.png)
- 首次整组仪器测试发现不同场景复用了同一作品 ID 和进程内快扫摘要。为每个用例分配独立作品 ID 后整组通过。Windows 本地 Room 迁移测试通过缩短 Robolectric 临时目录解决首次 SQLite 打开文件失败。实体电视和真实远程来源待验证。
