# 剧集详情 A 原生实施与验证

日期：2026-11-08。用户明确「采用 A，开始实施」。基线：`20c14c17`，进入时工作区干净。**原生实施与本地验证完成；实体电视／用户最终视觉验收尚未进行。** 原生实施阶段没有提交、Release、版本递增或实体电视操作；后续用户授权的 [4.2.8 Release 打包](#release-428) 已完成。

权威稿：[详情大画面设计](../designs/2026-11-08-series-cinema-design.md)，`series-detail-prototype.html?review=cinema&variant=hero`。实施前实际查看了 A 的已渲染截图及 1440×810 几何记录；本次 A 替代旧详情 B 的视觉结构。

## 实现

- `activity_metadata_detail.xml`：顶部到选集区的连续大背景、完整标题、两行简介、主续播及独立进度；整页可垂直滚动，横向剧集列表按实际文本测量高度。加载骨架与空作品分开。常规首屏四张完整剧照及第五张提示。
- `SeriesBackdropView`：按 A 的横向／纵向分段渐变保护文字；使用真实作品横图。横图缺失或加载失败时显示正置海报及弱化背景，海报失败后使用中性色。API 31 以下不应用 RenderEffect 模糊，仍保留低透明度回退。
- `item_metadata_episode.xml`：300×169px 图区，焦点框仅围绕图片；观看标记与进度独立。保持已有 RoundedArtworkLayout 的 Canvas 圆角裁剪，未给它替换 selector 背景。
- `MetadataDetailActivity`：多季时主动作向下先到当前季，再到剧集；切季不改变续播来源；简介、管理资料、版本选择、重建与失败返回保留原有流程。按图片地址变化加载，不随历史更新反复刷新背景。
- `SheetActionBean.enabled` 默认 `true`，`BottomActionDialog` 支持不可用行。此详情的播放版本选择会显示失效文件及原进度，但跳过其焦点；资料管理仍能访问失效文件。其他调用保持默认行为。
- 保留真实来源／文件身份、每个物理文件的进度、原续播目标、跨季整剧队列和合并集逻辑。示例素材、分集、历史数据没有进入生产资源或数据代码。

## 页面／状态覆盖

下表的设计均来自 A。截图目录为 `document/prototypes/tv-ui/previews/series-cinema-native-2026-11-08/`；[verification.json](../../../document/prototypes/tv-ui/previews/series-cinema-native-2026-11-08/verification.json) 保存实际尺寸、字号与 APK SHA-256。PNG 是已查看的本地产物，按仓库策略不入 Git。

| 范围 | 原生实现与本地行为验证 | 已查看的视觉证据 | 实体电视／用户验收 |
| --- | --- | --- | --- |
| SC01 常规／新作品 | 主续播／开始观看、四张完整卡、向下到最近剧集 | `normal`、`first-card`、`fresh` | 未进行 |
| SC02 多季／特别篇 | 季焦点与选中分离；浏览季、原续播与重建恢复互不覆盖；两内核跨季及自动下一集通过 | `seasons`、`season-focused-selected`、`season-selection-away`、`recreated-season`、`specials-merged-unknown` | 未进行 |
| SC03 长标题／1.3 字号 | 完整标题无省略，操作与卡片通过滚动完全可见；大字号六项回归通过 | `long-title`、`long-title-episodes`、`font130-*`；字号差异见下节 | 未进行 |
| SC04 横图／海报／无图／无剧照 | 横图加载成功、失败转海报、坏海报转中性背景；无剧照保留集号 | `artwork-backdrop`、`artwork-poster`、`artwork-none`、`artwork-no-still` | 未进行 |
| SC05 首次加载 | 骨架显示；播放与管理不可用，滚动容器不抢焦点 | `initial-detail` | 未进行 |
| SC06 空作品／无缓存 | 保留可用资料；默认媒体库入口，BACK 可退出 | `empty`、`invalid` | 未进行 |
| SC07 失效文件 | 禁用原续播，默认可用集；版本窗口保留 42% 并将焦点放到可用副本 | `missing`、失效版本用例与原始 `unavailable-version.png` | 未进行 |
| SC08 播放准备失败 | 错误常驻、触发焦点与原进度不丢失 | `playback-failure` | 未进行 |
| SC09 时长未知／合并集 | 显示真实时间，隐藏不可靠百分比与迷你进度 | `specials-merged-unknown` | 未进行 |
| SC10 实际版本／电影 | 不同文件独立进度；版本取消回到调用者；电影返回同一作品 | `versions`、`movie`、`movie-versions` | 未进行 |
| SC11 简介／资料管理 | 完整简介可读；打开实际管理 Activity 并 BACK 恢复管理按钮 | `synopsis` 与主路径用例 | 未进行 |
| SC12 横向滚动／返回 | 首集到第八集完整可见；UP 回主动作；两内核实际播放后返回首页作品；纯 DPAD 冷启动冒烟通过 | `scrolled`、播放回归原始截图、`smoke-*` | 未进行 |
| SC13 网页评审壳 | 不进入原生；原型状态文字更新为 A 已确认／已实施，旧 B 保留历史稿 | 既有 66 项 HTML 观察；状态文字修改后 JS 语法检查通过 | 不适用 |

## 视觉比较与明确差异

使用 API 34、1440×810、240dpi（960×540dp），同一作品、前四张剧照、12 集、第三集 42% 和正常稿的两个实际版本。背景比较夹具将官方竖主视觉按网页的 930×720 区域、28% 纵向裁切和左侧 mask 合成为 1440×720 横图，仅推送到测试包外部文件目录。生产应用仍使用作品实际 backdrop，不假设所有 TMDB 作品都有这种构图。

普通字号的实测结果：

| 元素 | 网页 | 原生 |
| --- | --- | --- |
| Hero `(x,y,w,h)` | `0,82,1440,400` | 完全一致 |
| 标题框 | `60,135,760,108.219` | `60,136,760,108` |
| 主按钮可见填充 | `60,369.219,202.203,54` | `60,369,201,54`；外圈矩形 `54,363,213,66` |
| 前四张剧照 | x=`60,382,704,1026`；y=`559`；`300×169` | 完全一致，第五张 x=`1348` |
| 背景渐隐范围 | `1440×670` | 完全一致，底部像素已检查无亮色接缝 |
| 海报回退 | `1144,95,194,291`，正置 | 完全一致、旋转为零 |

文字使用 Android 系统字体；年份／类型保持行内真实元数据，右上角显示实际来源与当前季。简介与管理使用现有原生弹窗／页面，没有把网页模拟弹窗当成新的管理页实现。

**130% 的系统差异已测量，不按截图猜测。** API 34 的 `fontScale=1.3` 下，标题实际为 `43px`、行高 `54px`；网页的线性倍率为 `53.3px`、`70.356px`。按钮的 sp 高度也不会线性增长。原生保留系统的非线性字号行为，没有全局覆盖字体策略；使用与网页完全相同的长标题重新采集并查看了初始／向下选集截图，完整文字、焦点可见与上下返回均通过。依据：[Android 14 非线性字体缩放说明](https://developer.android.com/about/versions/14/features#non-linear-font-scaling)。因此大字号不能宣称逐像素匹配；待实体电视用户验收实际阅读感受。

## 构建、回归与失败修复

环境使用 `scripts/dev-env/gradlew-local.bat`，经 `.tmp/watch-history/gradle.ps1` 设置本地 JVM 临时目录；测试 init 仅设置离线 Robolectric 依赖，不注入其他任务的临时测试源。Kotlin 检查限定在本次改动文件。

- 最终联合命令：`:app:assembleDebug :app:assembleDebugAndroidTest testDebugUnitTest lint verifyModuleDependencies`，并执行 app/local/core_ui/data 的 scoped `ktlintCheck`。`.tmp/series-cinema-native/verified-build.log` 尾部为 **`BUILD SUCCESSFUL in 33s`**。最后增加字号证据／同文案测试夹具后，测试 APK 构建及 scoped app 检查也分别 **BUILD SUCCESSFUL**。
- 本轮 JVM XML 汇总 **568 项：566 通过、2 个既有跳过、0 失败／错误**，其中播放器 178 项通过。历史其他任务的 570 项统计不替代本轮报告。
- 模拟器累计 **24 个不同用例通过**：`WatchHistoryInstrumentedTest` 的 23 个及 `GlobalSettingsInstrumentedTest.retainedSettingsPersistByDpadAndPcGroupingIsAbsent`。覆盖 Media3/mpv 的首页→详情→播放→分层返回、跨季、来源缺失选择／重建／取消、自动下一集及合并特别篇。
- 第一轮完整 23 项为 22 通过、加载态 1 失败；修复后复验加载态及相关页面通过。最后普通字号的 10 项截图／交互复验全部通过（`accepted-normal.log`），1.3 字号 6 项通过（`font130.log`），换用与 Web 一致的长标题后再次通过（`accepted-font130.log`）。这些是多轮累积证据，不声称一次完整 23 项全绿。
- 最终包纯 DPAD 冒烟：冷启动→首页→浏览媒体库→添加来源→BACK 恢复添加来源焦点→返回导航→退出到 Launcher。XML 与 `smoke-home/library/return` 截图已实际检查，退出 Activity 已读回。

过程中实际发现并修复：

1. 首次构建 `BUILD FAILED`：不存在 `android:smoothScrollingEnabled` XML 属性，改为 NestedScrollView 运行时属性。
2. 横图失败回退测试失败：隐藏海报尚无布局尺寸，Coil 请求等待尺寸；改为提供其已知容器尺寸，回退测试与图片验证通过。
3. 加载焦点测试失败：NestedScrollView 的运行时默认可聚焦覆盖 XML 意图；初始化时显式禁止容器自身焦点，加载与后续主动作焦点复验通过。
4. 初次视觉比较发现标题行距、按钮默认 start/end padding、图片焦点范围及渐隐不同，已按相同 viewport 修正。447dp 在 240dpi 产生的末行亮色接缝改成实际 670px 的高度后，以背景边缘像素验证消失。
5. 截图读取到尚未提交的 GPU 画面时，截图辅助函数在 API 29+ 等待 frame commit；之后实际查看回退海报，避免将布尔可见标记当成视觉成功。

构建仍有既有编译／lint 警告；`fallbackLineSpacing` 在 API 28 以下被忽略属于兼容提示，未宣称零警告。此次没有模拟旧 Android 版本、真实 TMDB 网络失败或实体电视性能。

## 环境与清理

任务只读 AVD：`Pixel_5_API_34`，`emulator-5584`；私有 ADB：5099。原始日志、所有测试轮次及截图在 `.tmp/series-cinema-native/`。模拟器和私有 ADB 已关闭；2026-11-08 15:01:34 +08:00 复查任务进程与 5584／5585／5099 监听均为零。保留本地网页评审服务 4191。

<a id="release-428"></a>

## 4.2.8 Release 打包（2026-11-08）

用户随后明确要求「版本号+1打包release」。`buildSrc/src/main/java/Versions.kt` 的 `versionName` 从 `4.2.7` 增至 `4.2.8`，`versionCode` 从 `74` 增至 `75`；保留当前工作区的 A 详情页及其他已集成实现。

- 使用 `.tmp/watch-history/gradle.ps1 :app:assembleRelease --console=plain`，日志 `.tmp/release-4.2.8/assemble-release.log` 尾部确认 **`BUILD SUCCESSFUL in 3m 45s`**，689 项任务（687 执行、2 项最新），含 `lintVitalRelease`。
- 三个 APK 均检查实际 manifest：包名 `com.okamihoro.ddplaytv`、版本 `4.2.8 / 75`、非 debuggable、ABI 正确；签名验证、ZIP 完整性及 `zipalign -c -p 4` 全部通过。
- 签名证书与上一版 4.2.7 一致，SHA-256 为 `e1b82b2732cb93db0c809d21e2f0c90ef3bdd4958c2fc89ef217c082a070cdc6`。
- 从 Release 资源表解析缩短后的布局路径，确认详情布局含 `SeriesBackdropView` 与 `NestedScrollView`，DEX 含新背景类；原生 libass 存在，测试类与网页示例资源未打入 APK。首次校验因使用原始布局路径而失败，改为资源表定位后，三个包全部通过；未更改生产资源或打包策略。
- 独立脚本及详细校验结果：`.tmp/release-4.2.8/verify.py`、`.tmp/release-4.2.8/verification.json`。本次仅递增版本并打包，未重复前述模拟器测试，未安装或操作实体电视，未暂存、提交或远端发布；视觉验收仍独立待定。

产物目录：`app/build/outputs/apk/release/`。

| APK | 大小（字节） | SHA-256 |
| --- | ---: | --- |
| `ddplaytv_v4.2.8_arm64-v8a-release.apk` | 68,381,257 | `d5f4fe409ef310dc92adb4ae0f2accbc658807a0b71df9f504779b27ca42996b` |
| `ddplaytv_v4.2.8_armeabi-v7a-release.apk` | 64,617,591 | `c36caa910b8b502e69155790167f64714f0b5b223c832d9eb6266eb970a0ee95` |
| `ddplaytv_v4.2.8_universal-release.apk` | 102,451,112 | `7637ddbe6ad1c9c5dd467601aa9e57662551b5fc06f23481706c86998e31c474` |

<a id="release-428-tv-install"></a>

## 4.2.8 电视安装（2026-11-08）

用户追加要求「连接tv安装」。通过专用 ADB 端口 `5101` 连接 `192.168.31.70:5555`，现场确认 `device` 状态、Hisense / VIDAA_TV / Android 11 及 ARM64 支持；核对本地 APK 哈希后执行 `adb install -r`，返回 **Success**。

安装后读回 **4.2.8 / 75**，电视记录更新时间 **16:15:58**；已安装 `base.apk` 的 SHA-256 与上表 ARM64 包一致。UID `10111`、首次安装时间 `2026-02-12 10:47:55` 保持不变，未卸载或清空数据。安装与读回证据保存在 `.tmp/release-4.2.8/tv-install.log`、`tv-package-before.log`、`tv-package-after.log`、`tv-installed-apk.sha256` 和 `tv-install-verification.json`。

**16:16:36 +08:00** 已断开连接并关闭专用 ADB，确认 5101 无监听，记录为 `tv-cleanup-verification.json`。未启动应用、导航、播放、截图或修改设置；安装成功不替代上述独立的实体电视视觉／行为验收。未暂存、提交或发布。
