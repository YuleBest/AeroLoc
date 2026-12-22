# AeroLoc

**AeroLoc** 是一款基于 **libxposed API 102** 的系统级虚拟定位模块，这是 [Tomorisuki2333/AeroLoc](https://github.com/Tomorisuki2333/AeroLoc) 的 Fork。

AeroLoc 仅在系统框架与电话服务中处理定位请求，不向第三方应用注入代码，也不修改 SELinux 状态。

## 主要功能

- **应用分流**：按目标应用启用虚拟定位，支持收藏置顶、批量操作、应用缓存与独立坐标。
- **系统级反纠偏**：可选过滤基站、Wi-Fi 与 GNSS 数据，并支持融合定位穿透与拟真微扰动。
- **地图选点**：支持高德、腾讯、百度与 OpenStreetMap，提供拖动缩放、地点搜索、收藏地点与长按收藏。
- **轨迹模拟**：支持多航点规划、速度预设、循环模式、撤销 / 清空航点、方向箭头与起终点标记。
- **悬浮摇杆**：实时控制移动方向与速度，可调节透明度与尺寸。
- **热重载**：可在设置页查看引擎状态，并执行单目标或全部热重载。

## 环境要求

- Android 12–17（API 31–37），`arm64-v8a`
- 支持 libxposed API 102 的框架（如 LSPosed / Vector）

## 安装与使用

1. 从 [Releases](https://github.com/YuleBest/AeroLoc-Fork/releases) 下载并安装 APK。
2. 在 Xposed 管理器中启用 AeroLoc，作用域勾选**系统框架** `system` 与**电话服务** `com.android.phone`，不要勾选第三方目标应用。
3. 首次启用后重启设备。
4. 在「定位」页选点并开启总开关，在「应用」页选择目标应用，在「轨迹」页规划路线，在「设置」页调整设置。

## 注意事项

- 共享 UID 或 GMS 合并的定位请求可能无法逐一区分。
- 开启基站反纠偏可能同时抑制基站状态回调。
- `system_server` 发生软重启时会自动暂停定位注入，切换总开关、修改配置或热重载即可恢复。
- 使用 Vector 的话建议升级至 `canary-3120+`。

## 权限与许可

- 应用列表仅用于选择目标应用；位置权限仅用于单次真实定位；悬浮窗、通知权限仅用于悬浮摇杆；网络权限仅用于地图与搜索，均不上传隐私数据。
- 项目以 GNU GPL v3.0 发布，第三方组件说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。仅供学习研究与合规测试使用。

## 免责声明

本项目仅供学习研究 Android 系统定位架构、LSPosed/libxposed API 102 开发与地理信息应用测试使用，请遵守当地法律法规及服务条款，切勿用于任何违规用途。

## 致谢

- 上游项目：[Tomorisuki2333/AeroLoc](https://github.com/Tomorisuki2333/AeroLoc) 
- [libxposed/api](https://github.com/libxposed/api) [libxposed/service](https://github.com/libxposed/service)：提供 libxposed API 102 与热重载基础设施。
- [Miuix](https://github.com/compose-miuix-ui/miuix)：提供 Compose 界面与玻璃模糊组件。
- OpenStreetMap、高德地图、腾讯地图、百度地图及相关搜索服务：提供地图数据支持。