# 播放器选集按钮：图标下标签

日期：2026-11-11。用户明确选择「图标下标签」并授权实施。进入时 `001b255a`，工作区干净。原生实施与本地验证完成；实体电视及用户视觉验收待确认。

## 确认设计与范围

- 直接设计依据：对话中的 `episode-button-label-designs.html`，**「图标下标签」**。原型位于本次对话的 `.codex/visualizations/2026/11/11/01a1c880-e3e5-72d1-b591-aa98568545d3/`。实施前已实际查看普通、聚焦和底栏与弹幕的对照图。
- 仓库中的完整底栏参考同步到 [B 七项原型](../../../document/prototypes/tv-ui/player-bottom-refinement-prototype.html?review=remote&variant=open&layout=retain&playstyle=focus)，对应 `player-remote-simplification-prototype.js` 的 `retain` 分支。其他比较稿保留。
- 圆按钮与前后集、弹幕共用 38.667dp（240dpi 下 58px）尺寸和已有焦点材质；叠层图标为 17.333dp（26px），「选集」使用 `Cinema.BottomControlLabel`，常态、聚焦和打开面板时均保留，下方文字不随圆形上浮。
- 保留 B 七项动作、上方时间轴、真实队列与面板、现有 BACK/焦点恢复、单视频显隐、右侧弹幕及字幕行为。仅为选集更换图标和布局；不实施集数状态或聚焦显名方案。
- 旧横排胶囊内部混用图标与文字，存在居中像素取整；新按钮由对称 padding 居中图标，文字独立布局，不以固定偏移补偿。

## 实施步骤

1. 替换选集按钮及图标、移除旧胶囊和大字号加宽配置；验证资源引用与布局差异。
2. 更新已有播放器仪器回归；验证圆形尺寸、标签基线/常显、单视频隐藏、选集与 BACK、纯 DPAD。
3. 构建、JVM/lint 和本地模拟器验证；用同场景普通/1.3 字号截图核对选中设计，分别记录原生视觉和实体电视验收。

## 覆盖账本

| 编号 | 状态 | 实现 | 构建/行为验证 | 视觉验证 |
| --- | --- | --- | --- | --- |
| E01 | 普通/聚焦/按压 | 圆形叠卡与共用焦点资源 | 圆形尺寸、图标状态及现有按压行为回归通过；按压选择器/动画已检查 | 已查看常态/聚焦；两种字号下图标墨迹中心相对圆心均为 `(0,0)`；选集按压未独立截图 |
| E02 | 标签常显、与弹幕对齐、不随焦点上浮 | 独立标签与共用样式 | 七项导航期间验证标签常显，位置/字体大小/颜色与弹幕一致 | 已查看普通/大字号；标签顶部始终为 767px，焦点仅使圆形上浮 2px |
| E03 | 首集/末集/单视频 | 保留边界；容器与按钮一起显隐 | 首/末集禁用边界、单视频容器/图标/标签全部隐藏、不可拖动播放源通过 | 已查看单视频；保留「单个视频」和可用焦点 |
| E04 | 七项 DPAD、选集面板与 BACK | 保留原有按钮 ID 与监听 | 纯 DPAD 七项往返、打开选集、切换到中间/末集/上一集、字幕/音轨面板 BACK 恢复调用焦点通过 | 普通/大字号共 28 个控件矩形与原型逐坐标一致 |
| E05 | 1.3 字号、明暗背景 | 圆按钮不再加宽，标签跟随字体 | 三项相关测试在 1.3 字号下复跑通过，文字完整且在视口内 | 普通/大字号与明亮画面已查看；Web/原生文字行框差异见下文 |
| E06 | 隐藏/恢复、设置持久化、启动/返回/退出 | 复用现有行为 | 隐藏控制条快进/恢复、缓冲/错误退出、弹幕开关/侧栏编辑及播放器重建后设置保持通过；启动/本地浏览/BACK 自动与手动冒烟通过 | 已查看错误退出、本地空目录及返回后的来源焦点；最终 BACK 返回系统桌面 |

## 构建与自动验证

使用项目 JDK 17/私有依赖和离线 Robolectric。最终命令：

```powershell
./scripts/dev-env/gradlew-local.bat :app:assembleDebug :app:assembleDebugAndroidTest testDebugUnitTest lint verifyModuleDependencies :player_component:ktlintMainSourceSetCheck :app:ktlintAndroidTestSourceSetCheck -I .tmp/episode-label-native/verification.init.gradle --no-daemon --console=plain --continue
```

- 已读取输出尾部：**`BUILD SUCCESSFUL in 6m 51s`**，1116 个任务；Debug/test APK、lint、依赖治理和两份改动 Kotlin 文件的限定格式检查通过。临时 init 脚本只配置离线 Robolectric、测试 CPU 上限及限定格式范围，不修改仓库构建配置。
- 全部 Debug JVM XML 汇总：**568 项，566 通过、2 项既有跳过、0 失败/错误**；其中播放器 178 项全部通过。
- 首次命令使用了不存在的 `ktlintDebugAndroidTestSourceSetCheck`，任务选择失败。改正任务名后，两项 Room 测试又因 Windows 临时数据库路径达到 **261 字符**而失败；改用本次进程的短临时目录 `E:/ddep11` 后 14 项迁移测试及完整验证通过。失败记录保留于 `.tmp/episode-label-native/`；未修改数据库代码。
- lint 日志包含 mpv 依赖 Kotlin 元数据版本诊断；其 lint 任务及完整命令最终成功，未屏蔽该诊断。
- 本地 API 34、1440×810、240dpi 的只读模拟器 `emulator-5586`，私有 ADB 5111；安装当前构建的 `com.okamihoro.ddplaytv.debug` 与对应测试包，未覆盖电视上的 Release。
- `PlayerPanelLayersInstrumentedTest` 普通字号 **8 项**通过：七项动作与真实选集切换、单视频/不可拖动、明暗背景、隐藏快进/恢复、缓冲/错误退出、播放状态与焦点、弹幕侧栏编辑、弹幕设置跨播放器重建保持。前三项在 **1.3 字号下复跑 3 项**通过。
- `MediaSourcePermissionNavigationTest#grantingLocalPermissionRestoresLocalLibraryAccess` **1 项**通过。另从真实 `TvSplashActivity` 冷启动，纯 DPAD 进入媒体库/本地浏览、BACK 恢复来源卡焦点、返回导航并退出，最终恢复 `com.google.android.apps.nexuslauncher`。直接从 shell 启动非导出的 `TvMainActivity` 被正常拒绝，随后使用实际启动入口完成验证。
- 完整 Web 原型：两种字号、三个焦点状态，共 **6 状态，0 浏览器错误**；选集打开/BACK 恢复、单视频隐藏通过。

## 原生截图与比较

证据目录：[player-episode-label-native-2026-11-11](../../../document/prototypes/tv-ui/previews/player-episode-label-native-2026-11-11/)，其中 [verification.json](../../../document/prototypes/tv-ui/previews/player-episode-label-native-2026-11-11/verification.json) 保存测量、结果汇总与截图/APK 哈希；`native-normal/`、`native-large/` 保存原生截图，`web/` 保存同逻辑视口原型截图。原始几何/页面 XML 位于本地 `.tmp/episode-label-native/evidence/`，构建与仪器日志位于 `.tmp/episode-label-native/`。文字记录继续维护，截图按项目策略留在本地。

- 实际查看了普通常态、选集聚焦、大字号聚焦、单视频、明亮背景、错误退出、本地空目录与来源焦点恢复截图。
- 普通和大字号的选集圆形均为 **58×58px**：常态 `(276,701)-(334,759)`，聚焦 `(276,699)-(334,757)`；26px 图标画布对称居中。聚焦墨迹为 `(294,716)-(316,740)`，与圆心 `(305,728)` 完全重合。
- 两种字号、下一集/选集两种焦点，共 **28 个控件矩形**与同步原型一致。选集标签中心 x=305，顶部 y=767 不随焦点变化。选集/弹幕文字墨迹顶部普通均为 773，大字号均为 775；大字号底部 796，未裁切。
- 原生与 Web 标签的字形及行框有已测量差别：普通墨迹顶部相差 1px，大字号相差 5px；Web 固定 22px 行高，原生 TextView 高度随字体为 26/29px。原生保留现有 `Cinema.BottomControlLabel`，使选集与弹幕/字幕/音轨一致；没有为追平 Web 而单独抬高选集标签。
- 原型/原生仍保留既有字幕样式/位置、进度量化和共用焦点材质差别，本次未调整这些范围。

## 验证边界与清理

原生实施、构建/静态检查、自动行为和本地视觉检查分别完成。**实体电视显示效果及用户最终验收尚未进行**；未更改版本、打包 Release 或提交 Git。选集按压使用已检查的共用资源，未单独采集其按压截图。

只读任务模拟器与 ADB 已关闭；**2026-11-11 11:43:33 +08:00** 检查为 0 个本次进程、0 个 5111/5586/5587 监听，未操作其他设备。工作区保留实现与验证记录。
