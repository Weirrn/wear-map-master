# 高德导航 SDK Wear OS 兼容性报告

检查日期：2026-07-23；Pixel Watch 2 真机验证：2026-07-24、2026-07-27

## 结论摘要

高德导航 SDK 可以应用在本次测试的 Pixel Watch 2 上，但必须锁定仍提供32位 ARM 原生库的官方版本 11.1.200；最新 11.2.000 不能用于该设备。

- Pixel Watch 2（设备代号 `aurora`）只暴露 `armeabi-v7a,armeabi` 应用 ABI。
- 高德官方明确说明导航 SDK 11.2.000 不支持32位；实际制品也只有 `arm64-v8a`，安装返回 `INSTALL_FAILED_NO_MATCHING_ABIS`。
- 高德官方 Maven 上的 11.1.200 同时包含 `armeabi-v7a` 和 `arm64-v8a`，不是博客包或手工修改包。
- 11.1.200 双 ABI APK 已在 Pixel Watch 2 上安装成功。
- 真机收到 `onInitNaviSuccess`，`AMapNaviView` 成功渲染地图。
- 固定示例坐标步行算路收到 `onCalculateRouteSuccess`，地图出现路线折线。
- 用户授权精确定位后，导航 SDK 持续返回真实 GPS 位置；室内/窗边实测精度约30至45米。
- 以真实当前位置生成附近步行测试路线成功，正式 GPS 导航进入“导航中”状态，并收到剩余约101米和预计时间更新。
- 运行期间未出现 `UnsatisfiedLinkError`、`NoClassDefFoundError` 或 JNI 加载错误。
- 高德默认手机导航控件在 384×384 圆屏上明显重叠和裁切；当前实现已隐藏默认布局并改用 Compose 圆屏 UI。

## 设备实测信息

| 项目 | Pixel Watch 2 实测值 |
| --- | --- |
| 型号 | Google Pixel Watch 2 |
| 产品/设备代号 | `aurora` |
| 屏幕 | 384×384 圆屏 |
| Android release | 17 |
| Android SDK | 37 |
| `ro.product.cpu.abi` | `armeabi-v7a` |
| `ro.product.cpu.abilist` | `armeabi-v7a,armeabi` |
| `uname -m` | `armv8l` |

处理器硬件属于 ARMv8 不代表 Android 应用层一定接受 `arm64-v8a`。本机 Wear OS 用户空间明确只接受32位 ARM 应用原生库，应以 `ro.product.cpu.abilist` 为准。

## SDK 版本选择

当前工程锁定：

```text
com.amap.api:navi-3dmap-location-search:11.1.200_3dmap11.1.200_loc11.1.200_sea9.7.4
```

| 项目 | 结果 |
| --- | --- |
| 导航 SDK | 11.1.200，官方发布日期 2026-04-24 |
| 3D 地图 SDK | 合包内 11.1.200 |
| 定位 SDK | 合包内 11.1.200 |
| 搜索 SDK | 合包内 9.7.4 |
| Maven 制品形式 | 86,252,401 bytes 的 JAR 容器 |
| Maven 制品 SHA-256 | `3D9F1F739B0850B9D82C8176736C5C5D8EDEAC5D2705E68616D26EFC009E4E13` |

选择理由：11.1.200 是 Maven Central 元数据列出的 11.2.000 前一个官方发布版本，实际含 Pixel Watch 2 所需的 `armeabi-v7a` JNI，并已通过本次真机核心门禁。没有使用动态版本号、非官方博客包或伪造接口。

## 11.2.000 对比结果

官方导航 SDK 下载页明确写明：

```text
Android导航SDK V11.2.000版本不支持32位。
```

11.2.000 实际 Maven 制品 SHA-256：

```text
3D46752C03EA6EDB0D59EC352211E54E2684E84B30278256B23AEB787E33FA18
```

该制品实际只包含 `arm64-v8a` `.so`。使用 11.2.000 构建的 APK 在 Pixel Watch 2 上安装失败：

```text
INSTALL_FAILED_NO_MATCHING_ABIS
```

因此结论不是“所有高德导航 SDK 都不能用于 Pixel Watch 2”，而是“高德导航 SDK 11.2.000 不能用于当前32位 Wear OS 用户空间；11.1.200 可以”。

## 11.1.200 实际 JNI/ABI

实际下载并解包的官方制品包含：

```text
lib/armeabi-v7a/libapssdk.so
lib/armeabi-v7a/libopenssl.so
lib/armeabi-v7a/libAMapSDK_NAVI_v11_1_200.so
lib/armeabi-v7a/libneonui_shared.so
lib/armeabi-v7a/libnui.so
lib/armeabi-v7a/libneonuijni_public.so
lib/armeabi-v7a/libc++_shared.so

lib/arm64-v8a/libapssdk.so
lib/arm64-v8a/libopenssl.so
lib/arm64-v8a/libAMapSDK_NAVI_v11_1_200.so
lib/arm64-v8a/libneonui_shared.so
lib/arm64-v8a/libnui.so
lib/arm64-v8a/libneonuijni_public.so
lib/arm64-v8a/libc++_shared.so
```

最终 APK 的 `aapt dump badging` 结果：

```text
native-code: 'arm64-v8a' 'armeabi-v7a'
```

11.1.200 不含 x86/x86_64 JNI，因此常见 Windows x86_64 Wear 模拟器仍不能用于高德动态验证。

## 实际 API 检查

通过 JDK `javap` 检查 11.1.200 官方制品，确认工程使用的签名存在：

```text
AMapNavi.getInstance(Context)
AMapNavi.setApiKey(Context, String)
AMapNavi.destroy()
AMapNavi.addAMapNaviListener(AMapNaviListener)
AMapNavi.removeAMapNaviListener(AMapNaviListener)
AMapNavi.calculateWalkRoute(NaviLatLng, NaviLatLng)
AMapNavi.startGPS(long)
AMapNavi.startNavi(int)
AMapNavi.stopNavi()
AMapNavi.stopGPS()

AMapNaviListener.onLocationChange(AMapNaviLocation)
AMapNaviListener.onStartNavi(int)
AMapNaviListener.onNaviInfoUpdate(NaviInfo)
AMapNaviListener.onReCalculateRouteForYaw()

AMapNaviView(Context)
AMapNaviView.onCreate(Bundle)
AMapNaviView.onResume()
AMapNaviView.onPause()
AMapNaviView.onDestroy()
AMapNaviView.onSaveInstanceState(Bundle)
AMapNaviViewOptions.setLayoutVisible(boolean)

NaviSetting.updatePrivacyShow(Context, Boolean, Boolean)
NaviSetting.updatePrivacyAgree(Context, Boolean)
```

工程没有使用更新日志中已废弃的 `setIsNaviTravelView`。

## 隐私合规

当前实现只在用户同意应用隐私说明且 Key 非空之后执行：

```text
NaviSetting.updatePrivacyShow(context, true, true)
NaviSetting.updatePrivacyAgree(context, true)
AMapNavi.setApiKey(context, key)
AMapNavi.getInstance(context)
```

拒绝隐私说明或缺少 Key 时不会初始化高德 SDK。首次安装后的完整拒绝/重新同意流程仍需按测试清单人工复测。

## 真机验证矩阵

| 验证项 | 结果 | 证据/限制 |
| --- | --- | --- |
| 11.1.200 依赖解析 | 通过 | 官方 Maven 制品下载完成 |
| 项目编译 | 通过 | `assembleDebug` 成功 |
| APK ABI | 通过 | 同时包含 `armeabi-v7a`、`arm64-v8a` |
| Pixel Watch 2 安装 | 通过 | `adb install -r` 返回 `Success` |
| 应用进程启动 | 通过 | `com.stillecho.wearmap` 进程持续运行 |
| SDK 初始化 | 通过 | Logcat：`WearMapCompat: onInitNaviSuccess` |
| `AMapNaviView` 创建 | 通过 | 真机创建成功，无崩溃 |
| 地图渲染 | 通过 | 384×384 真机截图可见高德底图 |
| 步行算路回调 | 通过 | Logcat 两次收到 `onCalculateRouteSuccess` |
| 路线绘制 | 通过 | 算路后地图出现红色路线折线 |
| `UnsatisfiedLinkError` | 通过 | 启动、地图和算路期间均未出现 |
| 定位权限允许 | 通过 | Wear OS 系统权限弹窗授权成功 |
| 真实当前位置 | 通过 | `onLocationChange` 持续回调，精度约30至45米；日志不记录坐标 |
| 真实起点步行算路 | 通过 | 首个有效定位后 `calculateWalkRoute` 成功 |
| 正式 GPS 导航 | 通过 | 只有收到 `onStartNavi` 后 UI 才进入“导航中”；随后显示剩余约101米和预计时间 |
| 导航信息更新 | 通过 | `onNaviInfoUpdate` 驱动剩余距离、时间与道路名状态 |
| 圆屏默认控件 | 已规避 | `setLayoutVisible(false)` 隐藏手机布局，Compose 自定义 UI 已编译；最终新版截图待复测 |
| 偏航重算 | 未测试 | 回调已接入，仍需实际偏离路线验证 |
| 息屏/ambient/功耗 | 未测试 | 不声明未经测量的数据 |

## 最终构建结果

```text
clean                 成功
assembleDebug         成功
testDebugUnitTest     成功（9 tests，0 failures）
lintDebug             成功（0 errors，4 warnings）
```

Pixel Watch 2 单 ABI debug APK：

```text
路径：app/build/outputs/apk/debug/app-armeabi-v7a-debug.apk
大小：125,119,658 bytes（119.32 MiB）
SHA-256：F076C7A3C96279FDAE136B76BD0616BCCE742ED3330A8A9DB36937BF88FCC4A3
ABI：armeabi-v7a
```

双 ABI debug APK：

```text
路径：app/build/outputs/apk/debug/app-universal-debug.apk
大小：206,008,093 bytes（196.46 MiB）
SHA-256：EFBABEAA96A7DBDCD55EC683977B9230F3B1979E975E3FD5ED92CF09CC3EE4F6
ABI：arm64-v8a、armeabi-v7a
```

## 已知限制

1. 11.1.200 是为 Pixel Watch 2 32位 ABI 做出的明确兼容性锁定，不应自动升级到 11.2.000。
2. 后续升级高德 SDK 时必须重新检查实际 Maven 制品的 JNI，而不能只看版本号。
3. 双 ABI debug APK 为196.46 MiB；`-PwearMapAbi=armeabi-v7a` 生成的 Pixel Watch 2 安装包为119.32 MiB，正式发布仍应使用 ABI split。
4. 高德默认导航 UI 面向手机且圆屏裁切严重；当前已隐藏默认布局并使用 Compose 自定义 UI，仍需41mm/45mm设备复测。
5. x86_64 Wear 模拟器不兼容 11.1.200 原生库。
6. debug 原生库无法 strip，Gradle 会原样打包，不影响调试 APK。
7. 真实定位和正式导航已经动态验证；偏航实走、振动、轨迹、息屏与功耗尚未完成。

## 是否建议继续开发

建议继续，但保持 11.1.200 版本锁定，并按以下顺序推进：

1. 最后一轮安装新版圆屏 UI，截图复测地图主界面、导航状态和轨迹页。
2. 实走一条路线，验证道路名、转弯提示和偏航重算。
3. 增加转弯、偏航和到达振动反馈。
4. 验证息屏行为和30分钟功耗。
5. 接入轨迹定位、前台服务、Room 持久化和历史回看。

如果高德停止维护 11.1.200 服务端兼容性，备用方案仍是 Android 原生定位、高德 Web 服务步行算路和应用自行绘制简化导航，不创建手机端 module。

## 官方依据

- [高德 Android 导航 SDK 更新日志](https://lbs.amap.com/api/android-navi-sdk/changelog)
- [高德 Android 导航 SDK 下载](https://lbs.amap.com/api/android-navi-sdk/download)
- [Maven Central 版本元数据](https://repo.maven.apache.org/maven2/com/amap/api/navi-3dmap-location-search/maven-metadata.xml)
- [高德导航隐私合规配置](https://lbs.amap.com/api/android-navi-sdk/guide/create-project/configuration-considerations#t3)
- [高德骑行/步行路线规划](https://lbs.amap.com/api/android-navi-sdk/guide/route-plan/ride-route-plan)
- [Android Gradle Plugin 9.3.0 说明](https://developer.android.google.cn/build/releases/agp-9-3-0-release-notes?hl=zh-cn)
