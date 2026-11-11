# 页面与状态覆盖矩阵

此表由 verify.cjs 生成。最近浏览器验证：2026-11-11T06:59:27.383Z。共 74 个入口。

每行“通过”仅表示网页常规渲染、默认焦点、资源与动作映射通过，且独立离线 HTML 也可打开该入口。视觉参照列是还原依据，不代表逐页原生像素对照通过。原生完整状态对照和本次实体 TV 验收均未执行。

## 页面入口

| ID | 页面 / 面板 | 原生来源 | 视觉参照 | 网页 / 离线入口 | 原生全状态对照 |
| --- | --- | --- | --- | --- | --- |
| `home` | 首页 | [`local_component/src/main/res/layout/fragment_cinema.xml`](../../../../local_component/src/main/res/layout/fragment_cinema.xml) | 首页 Cinema | 通过 | 待核对 |
| `library` | 媒体库与来源 | [`local_component/src/main/res/layout/fragment_media.xml`](../../../../local_component/src/main/res/layout/fragment_media.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `search` | 搜索你的媒体 | [`local_component/src/main/res/layout/dialog_metadata_search.xml`](../../../../local_component/src/main/res/layout/dialog_metadata_search.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `works` | 已入库作品 / 分类 / 待识别 | [`local_component/src/main/res/layout/activity_metadata_library.xml`](../../../../local_component/src/main/res/layout/activity_metadata_library.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `detail` | 剧集详情 · 全景剧场 A | [`local_component/src/main/res/layout/activity_metadata_detail.xml`](../../../../local_component/src/main/res/layout/activity_metadata_detail.xml) | 详情 A | 通过 | 待核对 |
| `movie` | 电影详情 / 多版本 | [`local_component/src/main/res/layout/activity_metadata_detail.xml`](../../../../local_component/src/main/res/layout/activity_metadata_detail.xml) | 详情 A | 通过 | 待核对 |
| `files` | 文件浏览 · 列表与预览 C | [`storage_component/src/main/res/layout/activity_storage_file.xml`](../../../../storage_component/src/main/res/layout/activity_storage_file.xml) | 文件 C | 通过 | 待核对 |
| `add-source` | 新增网络媒体库 | [`local_component/src/main/java/com/xyoye/local_component/ui/fragment/media/MediaFragment.kt`](../../../../local_component/src/main/java/com/xyoye/local_component/ui/fragment/media/MediaFragment.kt) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `source-external` | 设备存储库配置 | [`storage_component/src/main/res/layout/dialog_external_storage_edit.xml`](../../../../storage_component/src/main/res/layout/dialog_external_storage_edit.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `source-ftp` | FTP媒体库配置 | [`storage_component/src/main/res/layout/dialog_ftp_login.xml`](../../../../storage_component/src/main/res/layout/dialog_ftp_login.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `source-webdav` | WebDav媒体库配置 | [`storage_component/src/main/res/layout/dialog_web_dav_login.xml`](../../../../storage_component/src/main/res/layout/dialog_web_dav_login.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `source-smb` | SMB媒体库配置 | [`storage_component/src/main/res/layout/dialog_smb_login.xml`](../../../../storage_component/src/main/res/layout/dialog_smb_login.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `source-alist` | Alist存储库配置 | [`storage_component/src/main/res/layout/dialog_alist_login.xml`](../../../../storage_component/src/main/res/layout/dialog_alist_login.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `source-baidu` | 百度网盘存储库配置 | [`storage_component/src/main/res/layout/dialog_baidu_pan_storage.xml`](../../../../storage_component/src/main/res/layout/dialog_baidu_pan_storage.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `source-open115` | 115 Open 存储库配置 | [`storage_component/src/main/res/layout/dialog_open115_storage.xml`](../../../../storage_component/src/main/res/layout/dialog_open115_storage.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `source-cloud115` | 115 Cloud 存储库配置 | [`storage_component/src/main/res/layout/dialog_cloud115_storage.xml`](../../../../storage_component/src/main/res/layout/dialog_cloud115_storage.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `qr-cloud115` | 115 扫码授权 / 设备来源 | [`storage_component/src/main/res/layout/dialog_cloud115_login.xml`](../../../../storage_component/src/main/res/layout/dialog_cloud115_login.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `qr-baidu` | 百度网盘扫码授权 | [`storage_component/src/main/res/layout/dialog_baidu_pan_login.xml`](../../../../storage_component/src/main/res/layout/dialog_baidu_pan_login.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `tasks` | 作品资料与扫描任务 | [`user_component/src/main/res/layout/activity_metadata_settings.xml`](../../../../user_component/src/main/res/layout/activity_metadata_settings.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `match` | 资料与识别问题 / 重新识别 | [`local_component/src/main/res/layout/activity_metadata_match.xml`](../../../../local_component/src/main/res/layout/activity_metadata_match.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `history` | 播放历史 | [`local_component/src/main/res/layout/activity_play_history.xml`](../../../../local_component/src/main/res/layout/activity_play_history.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `player` | 播放器 · 七项底栏 B | [`player_component/src/main/res/layout/layout_player_bottom.xml`](../../../../player_component/src/main/res/layout/layout_player_bottom.xml) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-settings` | 播放设置 | [`player_component/src/main/java/com/xyoye/player/controller/setting/PlayerSettingView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/PlayerSettingView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-picker` | 选集 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SwitchVideoSourceView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SwitchVideoSourceView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-subtitle` | 字幕单选快捷菜单 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SubtitleQuickView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SubtitleQuickView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-audio` | 音轨选择 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingTracksView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingTracksView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-video-track` | 视频轨选择 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingTracksView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingTracksView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-danmaku-tracks` | 弹幕轨道 / 添加轨道 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingTracksView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingTracksView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-danmaku-config` | 弹幕配置 / 关键词屏蔽 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingDanmuConfigureView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingDanmuConfigureView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-danmaku-style` | 弹幕样式 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingDanmuStyleView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingDanmuStyleView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-subtitle-style` | 字幕样式与位置 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingSubtitleStyleView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingSubtitleStyleView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-subtitle-time` | 字幕时间同步 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingOffsetTimeView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingOffsetTimeView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-danmaku-time` | 弹幕时间同步 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingOffsetTimeView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingOffsetTimeView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-speed` | 播放倍速 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingVideoSpeedView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingVideoSpeedView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `panel-aspect` | 画面比例 | [`player_component/src/main/java/com/xyoye/player/controller/setting/SettingVideoAspectView.kt`](../../../../player_component/src/main/java/com/xyoye/player/controller/setting/SettingVideoAspectView.kt) | 播放器 B / 当前原生侧栏 | 通过 | 待核对 |
| `settings` | 设置 · 四个分类 | [`user_component/src/main/res/layout/fragment_cinema_settings.xml`](../../../../user_component/src/main/res/layout/fragment_cinema_settings.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `player-settings` | 播放器高级设置 · 视频 | [`user_component/src/main/res/xml/preference_player_setting.xml`](../../../../user_component/src/main/res/xml/preference_player_setting.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `danmaku-settings` | 播放器高级设置 · 弹幕 | [`user_component/src/main/res/xml/preference_danmu_setting.xml`](../../../../user_component/src/main/res/xml/preference_danmu_setting.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `subtitle-settings` | 播放器高级设置 · 字幕 | [`user_component/src/main/res/xml/preference_subtitle_setting.xml`](../../../../user_component/src/main/res/xml/preference_subtitle_setting.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `app-settings` | 应用高级设置 | [`user_component/src/main/res/xml/preference_app_setting.xml`](../../../../user_component/src/main/res/xml/preference_app_setting.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `theme` | 外观 / 深浅色 | [`user_component/src/main/res/layout/activity_switch_themes.xml`](../../../../user_component/src/main/res/layout/activity_switch_themes.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `scan` | 扫描目录 / 屏蔽目录 | [`user_component/src/main/res/layout/activity_scan_manager.xml`](../../../../user_component/src/main/res/layout/activity_scan_manager.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `extensions` | 扫描文件扩展名 | [`user_component/src/main/res/layout/dialog_video_extension_support_setting.xml`](../../../../user_component/src/main/res/layout/dialog_video_extension_support_setting.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `cache` | 缓存目录管理 | [`user_component/src/main/res/layout/activity_cache_manager.xml`](../../../../user_component/src/main/res/layout/activity_cache_manager.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `folders` | 常用文件夹 | [`user_component/src/main/res/layout/activity_commonly_folder.xml`](../../../../user_component/src/main/res/layout/activity_commonly_folder.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `cast` | 投屏接收设置 | [`storage_component/src/main/res/layout-land/activity_screen_cast.xml`](../../../../storage_component/src/main/res/layout-land/activity_screen_cast.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `developer` | 开发者选项 | [`user_component/src/main/res/xml/preference_developer_setting.xml`](../../../../user_component/src/main/res/xml/preference_developer_setting.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `developer-auth` | 开发者鉴权 | [`user_component/src/main/res/layout/dialog_developer_authenticate.xml`](../../../../user_component/src/main/res/layout/dialog_developer_authenticate.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `about` | 关于我们 / TMDB 署名 | [`user_component/src/main/res/layout/activity_about_us.xml`](../../../../user_component/src/main/res/layout/activity_about_us.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `license` | 开源许可全文 | [`user_component/src/main/res/layout/activity_license.xml`](../../../../user_component/src/main/res/layout/activity_license.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `web` | 内置网页阅读 | [`user_component/src/main/res/layout/activity_web_view.xml`](../../../../user_component/src/main/res/layout/activity_web_view.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `account` | 账户与工具 | [`user_component/src/main/res/layout/fragment_personal.xml`](../../../../user_component/src/main/res/layout/fragment_personal.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `login` | 账户登录 | [`user_component/src/main/res/layout/activity_login.xml`](../../../../user_component/src/main/res/layout/activity_login.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `profile` | 账户资料 / 昵称 | [`user_component/src/main/res/layout/activity_user_info.xml`](../../../../user_component/src/main/res/layout/activity_user_info.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `password` | 修改密码 | [`user_component/src/main/res/layout/dialog_update_password.xml`](../../../../user_component/src/main/res/layout/dialog_update_password.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `cover` | 选择头像 | [`user_component/src/main/res/layout/dialog_user_cover.xml`](../../../../user_component/src/main/res/layout/dialog_user_cover.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `follow` | 追番记录 | [`anime_component/src/main/res/layout/activity_anime_follow.xml`](../../../../anime_component/src/main/res/layout/activity_anime_follow.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `cloud-history` | 云端历史 | [`anime_component/src/main/res/layout/activity_anime_history.xml`](../../../../anime_component/src/main/res/layout/activity_anime_history.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `anime` | 番剧详情 / 简介 / 剧集 | [`anime_component/src/main/res/layout/activity_anime_detail.xml`](../../../../anime_component/src/main/res/layout/activity_anime_detail.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `tags` | 番剧标签 | [`anime_component/src/main/res/layout/activity_anime_tag.xml`](../../../../anime_component/src/main/res/layout/activity_anime_tag.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `bind` | 弹幕 / 字幕绑定 | [`local_component/src/main/res/layout/activity_bind_extra_source.xml`](../../../../local_component/src/main/res/layout/activity_bind_extra_source.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `danmaku-search` | 弹幕搜索 / 候选词 | [`local_component/src/main/res/layout/dialog_search_danmu.xml`](../../../../local_component/src/main/res/layout/dialog_search_danmu.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `danmaku-download` | 下载弹幕 | [`local_component/src/main/res/layout/dialog_danmu_dowanload.xml`](../../../../local_component/src/main/res/layout/dialog_danmu_dowanload.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `subtitle-search` | 网络字幕搜索 | [`local_component/src/main/res/layout/activity_shooter_subtitle.xml`](../../../../local_component/src/main/res/layout/activity_shooter_subtitle.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `subtitle-detail` | 字幕详情 / 下载 | [`local_component/src/main/res/layout/dialog_subtitle_detail.xml`](../../../../local_component/src/main/res/layout/dialog_subtitle_detail.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `subtitle-files` | 字幕压缩包文件列表 | [`local_component/src/main/res/layout/dialog_subtitle_file_list.xml`](../../../../local_component/src/main/res/layout/dialog_subtitle_file_list.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `subtitle-secret` | 字幕搜索密钥 | [`local_component/src/main/res/layout/dialog_shooter_secret.xml`](../../../../local_component/src/main/res/layout/dialog_shooter_secret.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `segment` | 分词 / 搜索候选词 | [`local_component/src/main/res/layout/dialog_segment_word.xml`](../../../../local_component/src/main/res/layout/dialog_segment_word.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `font-cache` | 缓存目录字体 | [`storage_component/src/main/res/layout/dialog_font_cache_progress.xml`](../../../../storage_component/src/main/res/layout/dialog_font_cache_progress.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `file-picker` | 文件 / 目录选择 | [`core_ui_component/src/main/res/layout/dialog_file_manager.xml`](../../../../core_ui_component/src/main/res/layout/dialog_file_manager.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `confirm` | 确认 / 取消弹窗 | [`core_ui_component/src/main/res/layout/dialog_common.xml`](../../../../core_ui_component/src/main/res/layout/dialog_common.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `edit` | 文本编辑弹窗 | [`core_ui_component/src/main/res/layout/dialog_common_edit.xml`](../../../../core_ui_component/src/main/res/layout/dialog_common_edit.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `loading` | 加载弹窗 | [`core_ui_component/src/main/res/layout/dialog_base_loading.xml`](../../../../core_ui_component/src/main/res/layout/dialog_base_loading.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |
| `splash` | 启动页 | [`app/src/main/res/layout/activity_splash.xml`](../../../../app/src/main/res/layout/activity_splash.xml) | 当前 Android 源码 / 深层页面设计 | 通过 | 待核对 |

## 状态与交互

| 覆盖组 | 实现与浏览器验证 | 原生 / TV 验证 |
| --- | --- | --- |
| 首页、媒体库、详情、文件、播放器、设置、任务、追番、绑定、字幕搜索 | 常规 / 空 / 加载 / 失败 / 过期场景可渲染；并非每页独立实现所有状态 | 本次未执行 |
| 主导航和文件播放 | 真实键盘方向键 / Enter / BACK；目录层级和焦点恢复 | 本次未执行 |
| 播放器 | 七项控件与 58px 圆形、字幕 Off、音视频轨、弹幕、面板嵌套返回、Tab 范围、10 秒跳转 | 真实解码与字幕渲染未执行 |
| 详情和搜索 | 电影身份、多季 / 跨季、分季分文件进度、版本与管理文件选择、查询 / 焦点恢复、浏览器前进后退 | 本次未执行 |
| 来源 | 表单校验、匿名、自动保存、660px 弹窗、二维码过期 / 刷新 / 设备选择、保存 / 断开 / 删除确认 | 服务模拟 |
| 账户 | 鉴权前置、输入保持、昵称、密码规则与重新登录、20 个头像、追番清空仅清搜索词 | 服务模拟 |
| 设置 | Media3 / mpv 条件项与刷新保存、主题、扫描目录、缓存取消 / 确认 | 浏览器存储 |
| 绑定与下载 | 弹幕 / 字幕选择、目标作品身份、解绑确认、取消下载不绑定、字幕文件选择 | 文件与下载模拟 |
| 大字号 | 74 个入口 130% 下可渲染并有默认焦点；不代表全部滚动状态视觉一致 | Android 非线性字体缩放未比对 |
| 独立 HTML | 断网下 74 个入口、所有内嵌图片、DPAD 与 BACK、帮助打开 / 关闭；无外部依赖请求 | 不涉及 Android |

详细观察、源文件哈希和限制见 [verification.json](../previews/current-ui-review/verification.json)。本地截图 `../previews/current-ui-review/route-<ID>.png`，最终关键画面 `final-*.png`。

## 验证边界

74 个目录入口不等同于覆盖所有参数组合和每个原生运行状态。本任务未给原生 UI 或真实服务新增验收结论。所选稿的关键画面已供人工视觉检查；未逐页逐像素比较的部分继续保留为待核对。
