# AeroLoc-Fork 项目级 Agent 说明

本文件优先级高于全局 `AGENTS.md`；冲突时以本文件为准。每次在本仓库工作时先读一遍。

## 1. 构建与验证（最重要）

- **禁止在用户本机执行任何 Android / Gradle 构建或编译**，包括但不限于 `./gradlew`（含 `tasks`、`assemble*`、`test*`、`compile*`）、安装本地 Android SDK 平台包、本地跑 `kotlinc` 等。用户已明确要求“禁止在本地构建”。
- 本机只做纯静态检查：`git diff --check`、括号配对脚本、YAML / Bash (`bash -n`) / Python (`ast.parse`) 语法解析等不触发编译的检查。
- **单元测试与编译验证一律交给 GitHub Actions**：
  - 推送 `main` 会自动触发 `Build: Debug`（跑单元测试 + 双 ABI Debug 构建）。
  - 需要 Release 签名测试包但不发版时，用 `gh workflow run build-release.yml --ref main` 手动触发（只跑单测、构建、上传 Artifacts，**不会**创建 GitHub Release）。

## 2. 产物下载与交付

- **不要把 CI Artifact 或 Release APK 下载到用户本机**。用户会自己去 GitHub 下载。
- 构建完成后直接给链接即可：
  - Actions 测试包：给对应 `gh run` 的网页链接（`https://github.com/YuleBest/AeroLoc-Fork/actions/runs/<run_id>`）和 Artifact 名称，说明下载页面下方的 Artifacts。
  - 正式发布：给 Release 页面链接 `https://github.com/YuleBest/AeroLoc-Fork/releases/tag/<tag>`。
- APK 内 ABI 检查、签名等自动校验优先放在 CI 步骤里完成（两个 workflow 已内置按 ABI 检查 `lib/<abi>` 且排除其他 ABI 的步骤）。

## 3. 仓库、包名与关键版本

- `origin`：`https://github.com/YuleBest/AeroLoc-Fork.git`；`upstream`：`Tomorisuki2333/AeroLoc`（仅作参考，不往上推，Release 说明不提上游对比）。
- **应用包名（`applicationId`）是 `com.yule.aeroloc`**（自 v1.1.0 起，原为 `io.github.tomorisuki2333.fakelocation`）。
  - Kotlin `namespace` / 源码包名仍是 `io.github.aeroloc.xposed`；`namespace` 不要跟 `applicationId` 混为一谈，Hook 入口 `META-INF/xposed/java_init.list` 用全限定类名 `io.github.aeroloc.xposed.hook.AeroLocModule`，改 `applicationId` 不影响它。
  - 换 `applicationId` 后安装属于全新应用（不覆盖旧包名），需在 LSPosed/Vector 中重新启用模块、勾选 `system` 与 `com.android.phone` 作用域（**不要勾选第三方应用**）并重启。配置可通过应用内「设置 → 备份与恢复」导出/导入迁移。
- 技术栈：`minSdk 31`（Android 12+）、`compileSdk 37.2`（`release(37) { minorApiLevel = 2 }`）、`targetSdk 37`、libxposed API 102、Miuix `0.9.5-rc06`、Kotlin `2.5.0`、JVM 21。
- 仅支持固定签名覆盖升级：本地签名文件 `~/.android/aeroloc-release.jks`；GitHub Secrets 已配置 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`、`DEBUG_KEYSTORE_BASE64`。

## 4. ABI 与 CI 打包规则

- **CI 必须并行打出 `arm64-v8a` 和 `armeabi-v7a` 两个独立 APK，不要合并成一个多 ABI 大包。**
- 实现方式：
  - `app/build.gradle.kts` 读取 Gradle 属性 `abi`（`-Pabi=arm64-v8a` 或 `-Pabi=armeabi-v7a`）设置单个 `abiFilter`；不传 `-Pabi` 时默认 `arm64-v8a`。
  - `build-debug.yml` 与 `build-release.yml` 的构建 Job 均使用 `matrix.abi: ["arm64-v8a", "armeabi-v7a"]`、`fail-fast: false` 并行执行，产物重命名为 `app-<abi>-release.apk` / `app-<abi>-debug.apk`。
  - Release tag 触发时，两个矩阵 Job 都成功后由单独的 `publish-release` Job 下载全部 APK 并统一发布到同一个 GitHub Release（避免并发创建 Release 冲突）。
  - Release 构建保留固定 Release 签名与 DEX / JNI legacy 压缩配置。

## 5. Release 发版规范

- 递增 `versionName` / `versionCode`、打 tag、推送和发布前需用户明确要求（用户说“发 X.Y.Z”即为授权该次发版全流程）。
- 版本号历史参考：`1.0.9 (10901)`、`1.0.10 (11001)`、`1.1.0 (11101)`；保持 `versionCode` 单调递增。
- tag 使用 annotated tag：`git tag -a vX.Y.Z -m "AeroLoc vX.Y.Z"`，推送 tag 触发 `Build: Release`。
- **Release 更新日志写本项目自身的更新内容**，不要写“基于上游 vX”“相比上游”之类的对比话术；说明适用系统（Android 12–17 / libxposed API 102）、两个 ABI 分包的选择建议与升级注意事项。
- 发版后给用户 Release 链接即可，**不要下载 APK 到本机校验或交付**。

## 6. 代码与业务约定（避免踩坑）

- 用中文交流；改动沿用现有代码结构与命名风格，最小化外科手术式修改，不顺手重构无关代码、注释或格式。
- 配置同步：引擎配置必须走 `AeroLocRepository.updateConfig { ... }`（内部递增 `revision` 并同步 RemotePreferences + 本地 fallback 快照），不要绕过 `revision` 单调保护直接写快照。纯本地 UI 配置走对应 setter（写入 `aeroloc_local_ui` prefs 与 StateFlow）。
- 「设置 → 备份与恢复」（`ConfigBackupCodec` / `exportConfigBackup` / `importConfigBackup`）：
  - JSON 带 `format = "aeroloc-config-backup"`、`version = 1`，导入前校验格式、版本、坐标与数值范围。
  - 三个可选范围（默认全选）：`favorites`（收藏地点、收藏应用、路线航点）、`apiKeys`（高德、腾讯搜索、腾讯地图 SDK Key）、`settings`（UI 偏好 + `MockConfig` 引擎配置）。已安装应用缓存不导出。
  - 轨迹模拟运行期间（`RouteSimulator.state.value.isRunning`，含暂停）禁止导入。
- 轨迹模拟状态统一看 `RouteSimulator.state`（`isRunning` 包含暂停态）；模拟期间定位页地图/坐标与轨迹页航点编辑均锁定。
- 应用列表缓存存于 `aeroloc_local_ui` 的 `installed_apps_cache_json`，图标缓存在 `cacheDir/app_icons`；除首次无缓存外仅手动/下拉刷新才重新扫描，不要在 `ON_RESUME` 自动扫描。
- **腾讯原生地图（`TextureMapView`）帧率问题不要再折腾**：
  - 已实测确认腾讯地图 SDK `6.17.0` 的 `setMapFrameRate` 只改 Java GL 线程的休眠间隔（且 `VectorMap.setMapFrameRate` 父类仅打日志、不更新 `mapOptions`），完全不传 native；native 层另有 `limitFrame` / `MapLogicThread` / `BaseFpsController` 动态帧率控制（官方 Javadoc 也只建议 30–60 FPS），再加上 `TextureView` 与 `layerBackdrop` 合成限制，实测无法突破 60 FPS。
  - 用户已表示“算了，不管他了”。相关试验改动已回退到 v1.1.0 状态；除非用户主动重提，否则保持现状即可。
