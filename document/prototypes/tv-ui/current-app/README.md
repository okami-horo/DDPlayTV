# DDPlayTV 当前界面与交互检查

将当前维护的 TV 界面、弹窗和播放器面板整合到一个 HTML 应用中，用键盘模拟遥控器，便于逐页检查交互。页面以当前 Android 源码和已选设计为依据；这是使用本地示例数据的交互复现。

## 打开

推荐直接打开打包后的 **`dist/DDPlayTV.html`**。样式、脚本和图片全部内嵌，可复制到其他电脑离线打开。

开发预览在项目根目录运行：

```powershell
node document/prototypes/tv-ui/current-app/server.cjs
```

然后访问 [本地预览](http://127.0.0.1:4193/current-app/)。服务器仅监听本机。也可直接打开 `index.html`，但需保留上级目录中的样式和图片。

## 操作

| 按键 / 操作 | 行为 |
| --- | --- |
| 方向键 | 移动焦点；列表自动滚动；输入框内左右移动光标 |
| Enter | 确认；输入框内完成当前步骤 |
| Esc / 非输入时 Backspace | 逐层关闭弹窗、面板或返回上页，恢复原焦点 |
| M | 播放设置、目录工具或当前页面的菜单入口 |
| 右键 / Shift+F10 / 鼠标长按 | 来源编辑、删除或文件操作菜单 |
| 播放控制条隐藏时左右键 | 后退 / 前进 10 秒 |
| 播放页面空格 | 暂停 / 继续 |
| F1 | 页面目录，可搜索并直达全部 74 个页面和面板入口 |

鼠标也可操作。应用内返回遵循遥控器 BACK；目录和帮助属于检查工具。顶部可切换常规、空、加载、失败、授权过期、长标题、缺图、多季、首末集等场景，以及 100% / 130% 字号。场景按页面能力生效，不表示每页都有独立的全部状态。

舞台按 1440×810 等比例显示，对应当前原生 960×540dp、240dpi 的主要参考尺寸；全屏可隐藏检查工具。浏览器字号与 Android 的非线性字体缩放不完全相同。

修改的示例设置、来源、进度、头像、绑定和目录保存在当前浏览器。按 **F1 → 重置本地示例数据** 可恢复初始状态。来源密码、Token、登录密码、开发者密钥仅用于当前表单或会话，不写入浏览器持久存储；示例投屏密码会随示例设置保存。

## 覆盖范围

| 界面组 | 可检查的主要交互 |
| --- | --- |
| 首页、媒体库、搜索 | 继续播放、作品详情、来源切换、分类、搜索结果与返回恢复 |
| 作品详情 | 电影 / 剧集、季与特别篇、选集、多版本、管理实际文件、重新识别、独立进度 |
| 文件浏览 | 进入目录、列表预览、筛选与排序、文件菜单、播放、字幕弹幕绑定、目录扫描与字体缓存 |
| 九类来源 | 本地、设备存储、FTP、WebDAV、SMB、Alist、百度网盘、115 Open、115 Cloud；表单校验、匿名、自动保存、授权和删除确认 |
| 播放器与 13 类面板 | 七项底栏、选集、字幕 Off / 轨道、音轨、视频轨、弹幕开关与轨道 / 配置 / 样式、字幕样式、时间同步、倍速、比例 |
| 设置与工具 | 四类设置、Media3 / mpv 条件项、扫描 / 屏蔽目录、扩展名、缓存、常用文件夹、投屏、开发者、主题 |
| 账户与番剧 | 登录与鉴权前置、资料、密码校验、20 个原生头像、追番、云历史、番剧详情和标签 |
| 弹幕与字幕 | 本地文件选择 / 绑定 / 解绑、搜索、候选词、下载与取消、字幕压缩包选择、密钥设置 |
| 公共界面 | 确认、文本编辑、加载、文件选择、启动、关于、16 份完整开源许可和网页阅读示例 |

逐入口的源码映射、截图和验证状态见 [COVERAGE.md](COVERAGE.md)。页面目录也显示对应源码路径。目录中的公共组件可独立打开，不代表 Android 额外增加了导航入口。

不恢复已退役的 Bilibili、PC 媒体库、磁力 / Thunder、VLC、移动 UI 和旧番剧发现页面。

## 还原依据与边界

当前 Android XML / Kotlin 定义业务、字段、选项、保存和返回语义；`sync-native.py` 导出实际字符串、设置项、布局摘要、完整许可和头像。

主要视觉依据是现有已选原型：

- 首页 Cinema：`../index.html?variant=cinema`
- 文件浏览 C：`../files-prototype.html?variant=preview`
- 详情 A：`../series-detail-prototype.html?review=cinema&variant=hero`
- 播放器 B：`../player-bottom-refinement-prototype.html?review=remote&variant=open&layout=retain`，包括 2026-11-11 的圆形叠卡选集按钮与下方常驻文字。
- 深层页面和侧栏：现有深页稿，以及当前源码中的 A02 焦点、A03 层级、A06 面板材质。

**联网、登录、扫码、元数据、文件系统、投屏和下载结果为可操作的本地模拟。播放器用静态示例画面和计时进度演示控件，不解码真实视频；字幕和弹幕演示不等同于 Media3 / mpv / libass 实际渲染。网页内容为本地阅读示例。**

本次浏览器检查与选定设计的视觉检查，不能建立每个原生页面、所有状态的逐像素一致性。尚未完成全量同数据原生截图对照，也未进行本次 Android / 实体 TV 验收。不要把这里的示例登录、授权或通过状态当成真实服务验证结果。

## 维护与验证

在项目根目录执行：

```powershell
python document/prototypes/tv-ui/current-app/sync-native.py
node --check document/prototypes/tv-ui/current-app/app.js
node document/prototypes/tv-ui/current-app/build-standalone.cjs
node document/prototypes/tv-ui/current-app/verify.cjs
```

浏览器验证使用本机已有的 Playwright 与 Edge，需要先启动上述预览服务器。它检查 74 个入口的渲染、默认焦点、资源 / 动作映射、普通与异常状态，以及核心 DPAD 路径、逐层返回、浏览器前进后退、设置持久化、表单校验、下载取消、绑定身份、多季进度和离线文件。具体结果写入 `../previews/current-ui-review/verification.json`，截图保留在同目录。

2026-11-11 已运行项目 `lint verifyModuleDependencies`。首次因 Gradle 守护进程 `Unable to establish loopback connection` 启动失败；使用已有的进程级短临时目录配置重试，实际输出尾部为 **`BUILD SUCCESSFUL in 30s`**。记录位于 `../previews/current-ui-review/gradle-validation-retry.log`。Android 源码没有因本 HTML 任务而修改。

后续首页简化（2026-11-11）：已按用户要求同步移除观看足迹右侧的“浏览媒体库 ›”，顶部导航及空库主按钮仍可进入媒体库。Android 也已实施此次局部修改；与上述纯 HTML 建立任务分开记录，见[实施与验证](../../../../docs/superpowers/plans/2026-11-01-home-watch-history.md#首页重复入口移除2026-11-11)。

打包产物 `dist/` 和生成的截图不加入版本控制。修改 HTML 源文件后须重新打包；独立文件不会自动同步后续源码变化。
