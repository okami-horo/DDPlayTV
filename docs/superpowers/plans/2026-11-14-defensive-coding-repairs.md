# 防御性编程问题逐项修复计划

## 目标与范围

依据 [2026-11-14 审计报告](../../../document/architecture/defensive-coding-audit-2026-11-14.md)，按用户本轮授权修复 D01–D07。基线为 `5d5c23880f9118ca703edbcda3399784f102011f`；保留已有字幕审计与记忆变更。此计划同时记录执行和验证结果。

完成标准：真实外部失败能够传播或在现有动作边界明确失败，不再改写成成功数据；删除已证实冗余的异常包装和不可达兼容链；相关回归、Debug 构建、lint 和依赖治理通过，并完成任务模拟器上的设置/存储与纯 DPAD 冒烟。实体电视验证单独记录，不以历史授权占用用户电视。

## 执行顺序

| 任务 | 修改与约束 | 验证 | 状态 |
| --- | --- | --- | --- |
| R01 / D01 | 开发者 `CredentialCrypto` 复用 `KeystoreAesGcmCrypto`；保留 AES alias、`ddenc1` 密文格式、配置键。加载/读取失败不生成替代密钥 | 复用受控 Provider，将原审计探针改为正式回归：读取失败、加载失败后原密文仍可解密；新建时 256→128 回退继续有效 | 完成；6 项加密专项及全仓验证通过 |
| R02 / D06 | 删除两套不可达 Pre-M 密钥链；删除因此成为孤儿的 WrappedKeyStore、RSA 参数及调用点。保留实际数据，不清空旧键 | 核对最低 API 25 和全部调用点；现有加密及播放交接回归、编译 | 完成；加密及全仓 JVM、Debug/test APK 通过 |
| R03 / D02 | Cloud 搜索传播父目录解析失败；只有显式根目录返回空层级；缺失 paths 不猜测、不缓存，恢复后重新请求 | 正式回归覆盖 stat 失败、缺失 paths、恢复重试、合法根/嵌套目录及取消 | 完成；8 项 Cloud 回归及全仓验证通过 |
| R04 / D03 | `MappingPreferenceDataStore` 直接调用映射，暴露回调错误及缺失 writer；正常未映射读取沿用默认值契约。内部契约错误中止动作，不再正常返回 | Boolean/String/Int 映射和错误传播回归；真实 AndroidX 控件保存/失败验证；模拟器设置持久化与返回 | 完成；6 项映射、3 项真实控件 JVM 回归及设备设置回归通过 |
| R05 / D04 | 仅删除 Open115/Cloud115/BaiduPan/Alist 中已确认的 26 处 getter 异常包装；保留合法空名默认值，不改未确认的 WebDAV/通用工厂 | 核对每处 getter 与差异；存储现有播放传输/路径回归、静态检查 | 完成；替换数量为 9/9/5/3，存储 JVM、lint 与限定格式通过 |
| R06 / D05 | 比较器直接调用，保留不同类型和引用相同的正常规则；更新固化吞错行为的测试 | 比较器异常/AssertionError 原样传播；正常相等、差异、混合类型、DiffUtil 回调回归 | 完成；6 项比较器/回调回归及全仓验证通过 |
| R07 / D07 | 两个 repository 只在成功条件满足后返回响应；移除可空 success 和 Unreachable 检查；保留授权刷新、限流和错误返回 | 现有 repository/鉴权/存储回归与编译；核对重试控制流 | 完成；现有 JVM、编译与控制流核对通过 |
| R08 / 综合验证 | 自审全部差异，更新本账本及必要记忆。通过现有本机 wrapper 使用进程级临时目录；验证配置放任务临时目录 | 全仓 `testDebugUnitTest`、Debug/test APK、`lint verifyModuleDependencies`、改动文件 ktlint；任务 AVD 仪器回归与 DPAD 冒烟 | 完成；最终结果与范围见下文 |

行为修复优先使用先失败后通过的正式回归；纯删除项以已有行为测试和编译/静态检查验证，不增加镜像实现的测试。任务在当前工作区依次执行，不包含提交、版本升级或 Release 发布。

## 执行证据

验证材料位于 `.tmp/defensive-repairs-2026-11-14/`。原审计的 8 个临时探针断言的是当时的现状，不作为修复后的成功依据；本次 init 只配置现有离线 Robolectric，不注入审计探针。

- R01：正式测试先运行 6 项，读取/加载两项按预期失败，日志尾部 `BUILD FAILED in 1m 24s`；替换为通用 helper 后 6 项通过，`BUILD SUCCESSFUL in 17s`。随后移除通用 Pre-M 链时，加密 6 项仍通过。
- R03：原代码运行 8 项 Cloud 回归，6 项按预期失败；与 R02 合并命令尾部 `BUILD FAILED in 42s`。首次三模块综合中，161 项存储用例有 1 项合法根祖先用例失败、2 项既有跳过，尾部 `BUILD FAILED in 57s`；原因是移除伪造兜底后仍用 `last()` 读取可合法为空的非根祖先列表，改为 `lastOrNull()` 后，8 项 Cloud 回归及最终存储回归通过。
- R04/R06：原代码的 12 项专项中有 6 项按预期失败，`BUILD FAILED in 16s`；直接调用映射/比较器后，首次三模块运行中的 UI 专项通过。
- R04 决策：已读取当前 AndroidX Preference 1.2.0 的字节码。开关先改内部值再调用持久化；因此仅去掉 catch 不能声称“外部捕获异常后控件自动回滚”。本次修复针对内部回调/映射契约错误，保留原异常并中止动作；不新增广泛异常捕获、假成功或通用恢复框架。新增真实控件测试分别验证正常持久化/重开读取、writer 错误原样传播、缺失 writer 明确失败。真实硬件和 MMKV 底层故障不由这些假回调测试证明。
- R02 不删除 MMKV 中旧数据；仅删除不可达的包装密钥配置声明及执行代码。播放交接保留原 AES alias，去掉已不使用的 RSA 参数。
- 首次全构建因仪器测试仍传入已删除的 RSA 参数，尾部 `BUILD FAILED in 2m 18s`；同步 `PlaybackHandoffInstrumentedTest` 调用后编译通过。首次限定 ktlint 在 13s 失败；按项目既有风格仅格式化改动 Kotlin 后，9s 通过。

## 最终本地验证（2026-11-14）

最终生产源码基于上述 HEAD 加本任务未提交修改，新增 17 项 JVM 回归、1 项仪器回归。原审计探针未注入正式测试。本任务没有修改默认 wrapper、依赖、正式构建配置或版本号。

使用现有 `scripts/dev-env/gradlew-local.bat`；`JAVA_TOOL_OPTIONS` 仅在进程内指定 `-Djdk.net.unixdomain.tmpdir=E:\Project\DDPlayTV\.tmp\da-jvm -Djava.io.tmpdir=E:\Project\DDPlayTV\.tmp\da-jvm`。两个临时 init 分别配置现有离线 Robolectric 和改动文件 ktlint；后者仅按既有风格禁用两条 trailing-comma 规则，覆盖 app/system/storage/ui/player/user 六模块的改动 Kotlin，不代表全仓格式清理。

```powershell
& ./scripts/dev-env/gradlew-local.bat `
  --init-script .tmp/defensive-repairs-2026-11-14/verification.init.gradle `
  --init-script .tmp/defensive-repairs-2026-11-14/scoped-format.gradle `
  testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest `
  lint verifyModuleDependencies `
  :app:ktlintCheck :core_system_component:ktlintCheck `
  :core_storage_component:ktlintCheck :core_ui_component:ktlintCheck `
  :player_component:ktlintCheck :user_component:ktlintCheck
```

- `settings-final-validation.log` 尾部已读取：**`BUILD SUCCESSFUL in 32s`**。按 `settings.gradle.kts` 所有参与模块汇总 131 份 JUnit XML：**587 项，585 通过、2 项既有跳过，0 失败/错误**；跳过均为 `PlaybackTransportProtocolIntegrationTest`。包含 `:repository:mpv` 的 2 项测试，不能直接与原审计遗漏该模块的统计相减。
- 此后只调整新增仪器测试对合法保留天数降级的断言，生产源码未变。`:app:assembleDebugAndroidTest :app:lint :app:ktlintCheck` 尾部已读取：**`BUILD SUCCESSFUL in 14s`**，见 `device-test-validation.log`。最后源码散列与前次快照相比仅该仪器测试变化；未重复运行无关的已通过 JVM。
- `final-validation.log` 中更早的全套验证为 `BUILD SUCCESSFUL in 6m 51s`；随后设备回归发现开发者页控件持久化归属问题，因此最终生产版本依据为后续 32s 全套结果。
- 最终 Debug APK SHA-256：`5600d5a8602a690a44afb68d44c372fa1ae107b8220d76be85d445883cae0f76`；已安装包散列一致。最终 test APK SHA-256：`a1108b0507cc4af8ae09530b7e528efa8d9fbf1c3085f2bbb883f54467bd1680`。源码与 APK 清单保存在 `validated-source-hashes.json`、`validated-apk-hashes.json`。
- 已自审全部源码差异，确认旧 `WrappedKeyStore`、RSA 构造参数和 `devCredentialAesKeyWrapped` 无残留调用；最终 `git diff --check` 通过。

## 设备回归与 DPAD

仅使用任务私有 ADB `5127`、`emulator-5590`、Pixel_5_API_34 的只读副本，1440×810 / density 240；操作前设备状态为 `device`。安装和运行的是 `com.okamihoro.ddplaytv.debug` 及其 Debug test runner。

- 首轮 9 项中 8 项通过，开发者页因缺失 writer 在初始化时失败。该页 HTTP 服务、保留天数、明文回退三个控件本来由业务监听器手动保存；在 XML 初始化前标记 `persistent=false`，保留原保存动作，删除重复 reader/晚设置。没有补空 writer 隐藏契约错误。
- 第二轮 10 项中 9 项通过，新增测试错误要求 14 天必须生效。核对 `HttpLogServerManager.setRetentionDays`：14 天要求至少 2GB 可用空间，否则合法降级为 7 天且已有提示；保留该业务逻辑，测试改为核对实际生效值与重建后的显示一致。这次是测试假设修正，不另记为生产缺陷。
- 最终 `device-verified.log` 为 **`OK (10 tests)`**：`SettingsPageSmokeTest` 5 项、`DeveloperLoggingPreferenceTest` 1 项、`GlobalSettingsInstrumentedTest` 的 DPAD 设置持久化 1 项、`StorageBrowseRecoveryInstrumentedTest` 1 项、`StorageCredentialRecoveryInstrumentedTest` 1 项、`TvMainFocusSmokeTest` 的加载不抢导航焦点 1 项。覆盖页面重建/设置保存、目录错误返回恢复和不可解密凭据的安全失败出口。
- 最终包冷启动后，仅使用 DPAD/BACK：首页默认焦点 → 媒体库 → 设置 → 默认播放器弹窗 → BACK 恢复原设置项 → BACK 恢复分类 → BACK 恢复顶部导航 → 连续 BACK 退出 Launcher。已保存各状态 XML，并实际查看媒体库、弹窗、返回设置项和 Launcher 截图，焦点可见且可返回；没有执行真实视频播放。
- 已核实任务模拟器 PID/命令行再关闭模拟器与私有 ADB；**22:20:07 +08:00** 复查任务进程为 0，5127/5590/5591 监听为 0，见 `cleanup-verification.json`。未操作实体电视或原 AVD 可写数据。

## 完成边界

D01–D07 已逐项完成实施和上述本地验证。未进行真实云账号故障注入、真实 Keystore 破坏性故障实验或实体电视验证；受控 Provider/假服务结果不能替代这些硬件和线上验证。本次没有提交、发布 Release 或安装用户电视；原字幕专项审计及无关工作区修改保留。
