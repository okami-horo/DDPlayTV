# 播放底栏 B：原生实施与验证

日期：2026-11-08。用户明确「开始实施」，授权一同实施 B 七项布局、播放键仅焦点提亮及上下集正圆。工作区 `codex/player-bottom-simplification`，基线 `92c2a8d1`；实施期间主工作区独立修复。后续用户要求合并 master，集成与复验见文末。**原生实施和本地验证完成；实体电视／用户视觉验收待进行。**

设计权威：[已确认设计](../designs/2026-11-08-player-remote-simplification-design.md)，`player-bottom-refinement-prototype.html?review=remote&variant=open&layout=retain&playstyle=focus`。实施前已实际查看 `episode-next-round-font1.png`，继承前轮四态、正圆与大字号 Web 检查。侧栏示意不属于重设计范围。

## 实施步骤

1. 删除屏幕 ±15 秒按钮和孤立逻辑；三个传输按钮统一 38.667dp，播放键复用底栏焦点材质。验证：资源引用与差异检查。
2. 更新七项导航回归，覆盖圆形边界、播放状态独立于焦点、按压、隐藏控制条的 10 秒跳转。验证：构建、JVM、lint、模块治理及仪器测试。
3. 同画面 1440×810 / 240dpi 下比较原型与原生普通/1.3 字号截图，验证 DPAD、返回和持久化。分别记录本地验证及实体电视验收。

## 覆盖账本

| 编号 | 状态及设计 | 原生实现 | 构建/行为 | 原生视觉 |
| --- | --- | --- | --- | --- |
| R01 | B 七项、播放/暂停 | 已改布局、焦点链和图标 tint | 七项 DPAD 遍历、展开默认播放通过 | 已查看普通及大字号原生图 |
| R02 | 首/末/单文件 | 保留动态显隐、禁用及回退 | 首末集跳过、前后换集、选集、单文件四项通过 | 首末/单文件图已生成；断言无裁切 |
| R03 | 隐藏、跳转、恢复 | RemoteKeyDispatcher / 延迟提交未改 | 展开移焦不跳转；隐藏右 +10s、连续左 -20s；恢复原焦点通过 | 结合实际播放位置验证 |
| R04 | 选集/字幕/音轨及返回 | 保留真实面板及队列 | Media3/mpv 真实播放、菜单确认、BACK 恢复入口通过 | 已查看字幕和音轨面板 |
| R05 | 弹幕开/关、持久化 | 保留既有开关所有权 | 四态、侧栏详细设置、重新创建播放器保留偏好通过 | 已查看开关截图 |
| R06 | 无轨道 | 字幕空态及音轨入口沿用既有实现 | 空字幕保留 Off/返回通过；音轨本轮用真实单轨，未增加零音轨面板专项 | 已查看空字幕；音轨面板不属本轮重设计 |
| R07 | 不可跳转/缓冲/失败 | 保留播放能力及状态反馈 | 不可跳转进度条禁用、缓冲仍可移焦、错误按下键后退出通过 | 已查看受控缓冲、错误及不可跳转图 |
| R08/P06 | 明暗、1.3 字号 | 保留上方时间轴与字幕位置；大字号按稿加宽胶囊及轨道间距 | 普通/1.3 字号均无裁切，最终大字号三项通过 | 已查看明暗图、1.3 对照图 |
| P01–P04 | 播放/暂停 × 聚焦/未聚焦 | 仅图标使用 selected；背景/tint 使用 focused | 背景像素一致性、实际播放状态和动作说明断言通过 | 已查看四态拼图 |
| P05 | 按下/释放/移焦/面板 | 共用焦点样式，按下回落 | 按压即时变色，释放还原，打开面板不残留播放白底通过 | 已查看按压与面板截图 |
| P07 | 上下集正圆 | 两键与播放键同宽同高、28px 图标 | 58×58px、无裁切；首末集和正反换集通过 | 普通/1.3 分别聚焦前后集，28 处控件边界与原型完全一致 |

## 环境和证据

- 任务专用 API 34 模拟器 `emulator-5580`，私有 ADB `5098`，1440×810 / 240dpi，支持 ARM64 translation；未访问实体电视。
- worktree `.dev-env` 指向现有工具缓存；`W:` 是本 worktree 的短路径映射，避免 Windows 原生编译路径过长。构建使用 JDK 17、现有 SDK、独立 JVM 临时目录及离线 Robolectric init；不改系统环境。
- 原始日志及任务环境：`.tmp/remote-bottom/`。Web 的 57 项观察与下面原生结果分别记录。
- 实体电视与用户视觉验收：尚未进行。

## 实现与验证结果

- 删除底栏 ±15 秒按钮、监听、焦点项、动态禁用辅助方法以及三个失去引用的旧资源；遥控器 10 秒逻辑不变。
- 播放键改用 `cinema_bottom_track_button` / `cinema_bottom_icon`；仍以 `isSelected` 选择播放/暂停图标，背景不读取 selected。播放、上一集、下一集统一 38.667dp，在本画布为 58px。按压共用短暂压暗与回落。
- 初次大字号看图发现胶囊及轨道间距比稿件更紧，已在 fontScale ≥ 1.3 时使用 76dp 胶囊、25.333dp 轨道间距，分别对应 114px 和 38px。

| 验证 | 命令/证据 | 结果 |
| --- | --- | --- |
| 首轮全量 Debug 构建、测试、lint、治理 | `:app:assembleDebug :app:assembleDebugAndroidTest testDebugUnitTest lint verifyModuleDependencies`，`build.log` | 尾部 **BUILD SUCCESSFUL in 7m 8s**；534 项 JVM，532 通过、2 项既有跳过，0 失败 |
| 最终大字号调整后的构建与检查 | `:app:assembleDebug :app:assembleDebugAndroidTest :player_component:testDebugUnitTest lint verifyModuleDependencies`，`build-large-final.log` | 尾部 **BUILD SUCCESSFUL in 2m**；178 项播放器 JVM 全通过 |
| 普通字号仪器回归 | `instrument-normal-permission.log`、`instrument-error-final.log` | 16 个不同用例最终通过：主轮 15/16；错误退出用例修订后单独 **OK (1 test)** |
| 最终包 1.3 字号 | `instrument-large-final.log` | **OK (3 tests)**，覆盖四态/按压、七项/前后换集及明暗/标签/返回 |
| 几何及实际看图 | [原生证据](../../../document/prototypes/tv-ui/previews/player-remote-native-2026-11-08/verification.json)、[原型/原生对照](../../../document/prototypes/tv-ui/previews/player-remote-native-2026-11-08/prototype-native-comparison.png)、[播放四态](../../../document/prototypes/tv-ui/previews/player-remote-native-2026-11-08/play-states-native.png) | 普通/1.3 字号 × 前后集焦点 × 七项 = 28 处矩形逐一完全匹配；图片已实际查看 |
| 最终包冒烟 | `smoke-core-final.png/xml`、`smoke-return-final.png/xml`、`smoke-exit.txt` | 冷启动 → 媒体库 → 新增来源菜单 → BACK 恢复“添加来源”焦点 → 返回顶部后双 BACK 退出；最终前台为 NexusLauncher。全程 DPAD，无触摸 |

初轮仪器测试因新 AVD 未授予 `READ_MEDIA_VIDEO` 而无法读取测试视频；授予任务包权限后重跑。错误状态新增测试最初假设退出按钮立即聚焦，但既有弹窗需按下键进入操作区；改为实际验证 DPAD 可达和确认退出后通过，未修改弹窗产品行为。首轮大字号测试虽通过边界检查，但看图仍发现间距差异，因此补齐设计尺寸并重建、重跑。构建现有 Kotlin/注解处理弃用与元数据提示未导致失败。

## 视觉边界与剩余验收

实际比较使用同一背景、时间文本、焦点、1440×810 和 240dpi；普通及大字号前后集位置、三个圆键尺寸、选集与右侧轨道坐标匹配。焦点材质复用原生底栏共同资源，Web 的外侧阴影/描边与 Android shape 内描边存在栅格差别。

保留既有字幕渲染和用户设置：原生字幕位置、大小、透明度与 HTML 固定展示文字不同，沿用 [11 月 3 日已记录差异](2026-11-03-player-bottom-open.md)。本轮截图用同样文本注入原有渲染链，未为截图修改字幕设置；无真实字幕轨时入口显示关闭斜线。SeekBar 沿用 max=100，09:42/24:00 的 40.42% 取整至 40%，竖标与 HTML 相差约 6px。原生大字号还会放大标题和时间，网页只模拟底部字号。这些均不属于本轮三项结构/焦点修改。

缓冲和错误图是受控状态注入，用于底栏交互/退出验证；真实来源准备、取消及两种内核另由既有仪器用例验证。明暗对照使用静帧亮度模拟，不能替代实体电视动态画面验收。实体电视未操作，最终视觉及遥控器手感仍待用户在电视上确认。

实施阶段的任务模拟器 5580 与私有 ADB 5098 已关闭，2026-11-08 13:45:08 +08:00 核查相关进程和监听均为 0（`cleanup-status.json`）。保留 worktree、预览服务及本地构建短路径映射，便于后续验收；该阶段未改动共享修复工作区。

## 合并 master（2026-11-08）

用户明确要求合并到 master。底栏实现已提交为 `871d9022`，待集成的 master 为 `84c21cbf`，进入时主工作区干净。先在任务 worktree 合入 master 并验证，再将验证后的提交同步到主工作区。

原生生产代码没有文本冲突，播放器仪器测试自动保留 master 的格式整理。五处冲突为设计文档、原型状态文案、预览路由及两份记忆文件；采用已实施设计状态、完整保留两套预览路由，以 master 的最新记忆为基础加入底栏记录，保留存储修复、115 字幕问题关闭、停止亮度追踪及未确认的剧集详情提案。合并树中的网络、存储及系统模块与 master 一致，针对 master 的差异仅有本任务的 20 个文件。

合并树验证证据位于任务工作区 `.tmp/remote-bottom/merge/`：

| 检查 | 实际结果 |
| --- | --- |
| `:app:assembleDebug :app:assembleDebugAndroidTest testDebugUnitTest lint verifyModuleDependencies` | `build.log` 尾部 **BUILD SUCCESSFUL in 5m 42s** |
| 全量 JVM XML 汇总 | `jvm-results.json`：570 项，568 通过、2 项既有跳过，0 失败/错误；其中播放器 178 项通过 |
| 合并包仪器回归 | `instrument.log`：**OK (8 tests)**，覆盖播放/焦点分离、隐藏快进与焦点恢复、缓冲/错误退出、七项及面板返回、单集/不可快进、弹幕持久化、两种真实内核与凭据恢复 |
| 预览兼容性 | JavaScript 语法检查通过；`preview-routes.json` 中底栏与剧集详情的 6 条页面/资源路由均返回 200，包含 CSS/WebP 类型 |
| 合并包视觉复核 | 已实际查看 `native-previous.png`：上一集圆形焦点、播放中性底色及七项布局保留；此前的完整矩形/大字号对照仍适用于未变更的原生实现 |
| Git 内容检查 | `git diff --cached --check` 通过，无未解决冲突；主分支现有修复完整保留 |

验证时 Kotlin daemon 连接失败后自动使用回退编译并成功完成，无构建失败。集成方式为在任务分支创建同时包含 `871d9022` 与 `84c21cbf` 的合并提交，然后在干净的主工作区以 `--ff-only` 更新 master；不推送远端，保留任务分支和 worktree。最终提交号以 Git 历史为准。

本轮仅重新启用任务模拟器。回归后已关闭模拟器 5580 和私有 ADB 5098，`cleanup-status.json` 在 **2026-11-08 14:08:16 +08:00** 确认相关进程与监听均为 0。实体电视验收状态不变。
