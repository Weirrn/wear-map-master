# 现有项目分析报告

检查日期：2026-10-09。以当前工作区代码为依据，历史 README 和截图不作为本次动态验证。

## 基线与保护

- HEAD：`f1d8304`，分支 `master`。已有 14 个已跟踪文件修改，以及真实服务代码和截图等未跟踪成果。
- 修改前的源码归档、完整差异、Git 状态、HEAD、ARM APK、测试结果和 Lint 报告保存在 `.artifacts/refactor-baseline/`。不执行 reset、stash、清理或覆盖旧成果。
- `-PwearMapAbi=armeabi-v7a testDebugUnitTest lintDebug assembleDebug` 成功；现有测试报告共 28 项、0 失败；Lint 0 error、11 warning。构建使用缓存，后续变更重新触发相关任务。
- 基线检查时 ADB 没有设备连接；后续已建立官方 Wear OS 圆屏模拟器，真机启动尚未验证。

## 已实现能力

单 app 模块，AGP 9.3 / Kotlin 2.2.10 / Wear Compose Material 3，入口 MainActivity → WearMapApp → SwipeDismissableNavHost。JourneyViewModel 汇集不可变 JourneySession、StateFlow、Room 历史与 DataStore 设置。高德合包 11.1.200 提供 ARM 32/64 位原生库，必须保留 Pixel Watch 2 的 armeabi-v7a 支持。

当前 ViewModel 已接入 AmapLocationProvider（GCJ-02、2 秒更新、定位过期监测）、AmapPlaceProvider（附近真实 POI、最近地点缓存）、AmapRouteService（真实步行路线）、RealNavigationEngine（定位投影、偏航重算、到达判断）、RealTrackRecorder。实际地图由 RealWearMap 中 MapView 渲染。旧 CompatibilityViewModel / AMapNaviView 是独立兼容性验证路径，不是当前主流程。

## 保留与重构范围

| 范围 | 结论 |
| --- | --- |
| 高德依赖、密钥读取、GCJ-02 定位、POI、步行路线 | 保留，禁止输出密钥 |
| Room、轨迹过滤和持久化、前台服务、AOD | 保留并回归 |
| 双操作按钮首页、Unicode 图标、极小字号 | 重写为地图主页、标准绘制图标和圆屏操作区 |
| 选择地点直接算路 | 改为地点详情 → 明确请求路线，增加可取消的加载与错误反馈 |
| 页面专属 MapView | 改为应用内连续地图宿主，页面切换保留镜头和 SDK 对象 |
| FakeMapController | 当前只有镜头状态、没有假地图数据；演进为独立镜头控制器 |

## 基线问题与风险

1. RealWearMap 在组件离开组合时销毁，路线预览、概览和导航地图之间反复初始化；无定位时整个地图组件退出组合也会重建。
2. 触摸任意 MOVE 即解除跟随，没有系统触摸阈值；SDK 双指缩放不回写应用缩放级别，后续表冠容易跳变；镜头适配依赖路线列表变化，会重复适配。
3. 搜索取消的旧任务 finally 可能清掉新任务加载状态；路线加载未呈现在页面中；地点没有独立详情页。
4. 真正实现的是步行导航。交通方式切换尚未实现；语音开关只修改状态，当前 RealNavigationEngine 没有 TTS；不能宣称完整高德原生导航能力或已验证室外导航。
5. SDK 无 x86_64 JNI，Windows Wear 模拟器只能验证界面、输入、状态转换和异常呈现。真实高德渲染和定位必须在 ARM 真机验证。
6. MainActivity 已接 ambient / 前后台定位，但地图 pause/resume 需要统一；后台导航服务、定位撤权、恢复算路与路线状态之间存在并发风险。
7. 当前高德隐私同意在 Provider 中直接设置，旧兼容入口的隐私界面不在主流程；应另行梳理真实用户告知流程。

## 执行依赖

先准备官方 Wear 镜像并观察参考应用，建立有证据等级的参考规格；再实现 P0 地图主页和镜头状态，随后接地点详情、路线及导航。模拟器截图不作为真实地图与室外导航成功的证据，性能只报告实际测量。

## 后续实施记录

本轮已重构主页、共享地图宿主、镜头状态、地点详情与导航地图，并建立自动截图和独立页面回归。具体修复、真实参考与仍未验证部分见 [阶段交付记录](refactor-progress.md)；基线问题条目用于保留修改前的分析，不代表每项问题仍然存在。
