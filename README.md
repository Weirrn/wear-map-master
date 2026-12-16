# WearMap

面向 Google Pixel Watch 2 的 Wear OS 地图、步行导航与轨迹记录应用。工程沿用既有 `app` 模块和高德 SDK；默认业务已接入真实定位、POI 搜索、步行路线、路线投影导航及轨迹存储。

## 当前状态

- 地图作为主页，左右悬浮搜索／定位控件、顶部时间、底部功能菜单。UI 参考已在官方 Wear OS 模拟器运行的 Google Maps 手表版；不是所有页面均已完成准确复刻。
- 主页、定位、选点、路线预览、总览和导航地图共享地图宿主。覆盖页面暂停渲染，地图镜头状态独立管理；支持表冠缩放、自由查看、重新居中。
- 搜索支持键盘及设备可用时的语音识别；地点信息页使用高德真实数据，再显式请求步行路线。当前不提供驾驶、公交规划。
- 导航由 `RealNavigationEngine` 根据定位进行路线投影、偏航重算和到达判断，主流程不是原生 AMapNavi 引擎。语音开关尚未接入 TTS。
- 原有轨迹记录、Room 历史、DataStore 设置、活动快照、前台服务与 AOD 保留。
- `data/fake` 保留用于历史预览与测试，不作为默认真实业务结果。

## 代码入口

| 职责 | 位置 |
| --- | --- |
| 入口与权限 | `MainActivity.kt`、`ui/WearMapApp.kt` |
| 会话与任务编排 | `app/JourneyViewModel.kt` |
| 地图宿主／镜头状态 | `ui/map/`、`ui/components/RealWearMap.kt` |
| 真实定位 | `data/location/AmapLocationProvider.kt` |
| 搜索、路线、导航、轨迹 | `data/real/` |
| UI 页面 | `feature/` |
| 存储 | `data/local/`、`data/repository/` |

## 构建

本机 JDK：`F:\IDE\Android Studio\jbr`；SDK：`D:\ProgramSoftWare\AndroidSDK`。使用既有本地高德密钥配置，不将密钥提交或输出到报告。

Pixel Watch 2 的既有实测配置使用 ARM32：

```powershell
$env:JAVA_HOME='F:\IDE\Android Studio\jbr'
$env:GRADLE_USER_HOME='C:\Users\wei\.gradle'
.\gradlew.bat -PwearMapAbi=armeabi-v7a testDebugUnitTest lintDebug assembleDebug
```

圆屏 x86_64 模拟器只能验证 UI，因为现有高德合包 `11.1.200_3dmap11.1.200_loc11.1.200_sea9.7.4` 没有 x86 原生库：

```powershell
.\gradlew.bat -PwearMapEmulatorUi=true testDebugUnitTest assembleDebug
```

模拟器版明确显示“高德地图需 ARM 设备”，不注入假地点、路线或位置。两种构建输出到相同 APK 路径，安装前确认最近一次构建类型。请勿为了模拟器而替换高德 SDK。

## 截图与回归

```powershell
.\scripts\Observe-WearApp.ps1 -Regression
```

脚本支持 `-Serial`、`-Adb`、`-OutputDirectory`，自动授予测试设备定位权限，按实际控件语义操作主页、搜索、附近地点、重新居中、菜单、设置及返回。保存 PNG/XML、操作记录、限定标签日志和 gfxinfo；无效界面采集会失败，不复用旧 XML。

独立页面测试使用明确标记的 UI 测试数据，验证地点、路线开始按钮、导航控件圆屏边界、等待定位与重算反馈，不调用业务 Provider，也不代表真实导航成功：

```powershell
.\scripts\Test-WearScreens.ps1
```

该脚本只接受模拟器 serial，直接运行 AndroidJUnitRunner 并保留 APK 和截图。`connectedDebugAndroidTest` 也能执行断言，但本机 Gradle 测试结束后会卸载 APK，截图会随应用数据被删除。

参考采集可指定 Google Maps 包名和 Activity，但仅执行启动与截图，不执行项目专用回归：

```powershell
.\scripts\Observe-WearApp.ps1 -Package com.google.android.apps.maps -Activity com.google.android.apps.gmmwearable.main.ComposeMainActivity -OutputDirectory artifacts/google-maps-reference/manual
```

## 报告与验证边界

- [现有项目分析](docs/refactor-project-analysis.md)
- [Google Maps Wear OS 参考规格](docs/google-maps-wear-reference.md)
- 参考截图：`artifacts/google-maps-reference/20261009/`
- 项目回归：`artifacts/refactor-validation/20261009/`
- 用户原有工作区备份：忽略目录 `.artifacts/refactor-baseline/`，未丢弃、提交或覆盖原有未提交成果。

模拟器截图可以验证圆屏布局和操作衔接。Pixel Watch 2 已连接并验证真实高德地图渲染；当前定位错误码4、8仍待解决，真实搜索、连续导航和后台恢复尚未验收。更多菜单真机性能采集脚本为 `scripts/Measure-WearMenu.ps1`，应用 gfxinfo 不能单独证明地图达到60 FPS。
