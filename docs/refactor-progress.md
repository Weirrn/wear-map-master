# 2026-10-09 重构阶段交付与验证

本报告只描述在用户原有未提交成果上新增的重构。高德依赖、密钥配置、定位、搜索、步行规划、导航引擎、轨迹存储均保留；没有重新创建项目，没有执行 Git reset、stash、清理或提交。旧成果可由 `.artifacts/refactor-baseline/source-before.zip` 和 `working-tree.patch` 回退。

## 阶段交付

| 阶段 | 本轮实施与主要文件 | 实际验证与差异 |
| --- | --- | --- |
| P0 地图主页 | `feature/home/HomeScreen.kt`：全屏地图入口、时间、矢量搜索／定位按钮、功能菜单、120/90ms淡入淡出；`ui/map/JourneyMapHost.kt` 与 `ui/WearMapApp.kt`：固定地图宿主；`MapInteractionController.kt`、`RealWearMap.kt`：拖动阈值、缩放回写、重新居中、渲染暂停。 | 模拟器安装启动、首页／搜索／返回／菜单／设置／居中／表冠输入／熄屏恢复已采集。修复 Wear OS 6 预测返回背景遮挡地图。高德 SDK 无 x86 JNI，真实拖动、双指和渲染需 ARM 设备。 |
| P1 搜索与详情 | `feature/destination/PlaceDetailScreen.kt`、`DestinationScreens.kt`、`JourneyViewModel.kt`、`JourneyModels.kt`：选择地点先加载真实详情，再明确请求步行路线；加载反馈、返回取消、搜索请求序号防止旧任务关闭新加载状态。 | 实际应用搜索入口及异常流程可运行；独立页面测试验证长地址、点击回调与规划反馈。没有将参考 Safeway 或合成测试地点注入项目真实搜索列表。高德搜索成功流程尚未在真机复测。 |
| P2 路线预览 | `DestinationScreens.kt`、共享地图宿主：保持路线覆盖、镜头适配、距离与时间、记录选项、明确步行开始入口。 | 圆屏边界断言发现按钮超出安全区域，已收窄至屏宽58%、底部上移18dp并通过复测。仅步行；驾驶／公交切换尚未实现。路线计算和 SDK 画线需 ARM 回归。 |
| P3 导航 | `feature/navigation/JourneyNavigationMapScreen.kt`、`WearMapApp.kt`：开始导航直接进入地图；顶部剩余时间／ETA、左右退出／定位、底部指令；退出确认；任务结束清理旧返回栈。 | 独立 UI 测试覆盖指令、定位等待、重算提示、退出／定位回调与圆屏控件边界。保留真实路线投影引擎，未测试沿路移动。顶部为直线胶囊，未复刻弧形文字；路径点样式、音频仍有差异。 |
| P4 体验与回归 | `WearComponents.kt`、页面焦点处理：页面激活后请求表冠焦点；`WearMapTheme.kt`：统一浅青／浅蓝与深蓝灰配色；两份 PowerShell 采集与回归脚本；版本目录中的官方 AndroidX 测试依赖。 | 主页表冠注入后缩放状态从16.0变为20.0；系统返回和熄屏恢复通过。尚未验证真机地图内存、长时间导航、后台持续定位、AOD活动恢复、断网重连；不宣称60 FPS。 |

## 真实参考资料

用户提供 Google Maps Wear OS `26.40.00.989881100.W` APK，验证 watch 清单、Google 签名后安装。官方 Wear OS 6 / API36 圆屏模拟器，384×384、320dpi。代理配置后实际加载地图瓦片、分类搜索结果、交通方式和静止位置下导航；坐标由 ADB 注入，非真实 GPS。

主要证据：`artifacts/google-maps-reference/20261009/05-map.png`、`10-category.png`、`13-travel-stable.png`、`21-navigation.png`、`22-navigation-close.png`。完整证据等级、失效采集与尚未观察行为见 [参考规格](google-maps-wear-reference.md)。

## 可重复验证

```powershell
$env:JAVA_HOME='F:\IDE\Android Studio\jbr'
$env:GRADLE_USER_HOME='C:\Users\wei\.gradle'
.\gradlew.bat -PwearMapAbi=armeabi-v7a testDebugUnitTest lintDebug assembleDebug
.\scripts\Test-WearScreens.ps1
.\scripts\Observe-WearApp.ps1 -Regression
```

`Test-WearScreens.ps1` 构建并运行模拟器版独立页面测试，默认业务 Provider 不参与；截图上显式标注“UI 测试数据／非真实导航”。`Observe-WearApp.ps1` 操作实际项目主页和搜索等页面，拒绝无效 XML，记录操作、截图、运行日志和 gfxinfo。脚本不卸载应用，不在真机执行合成页面测试。

已通过30项单元测试（原28项＋镜头状态回归2项），独立页面回归4项。Lint 在引入测试依赖时出现4条版本目录提示，已按工程约定迁入 `libs.versions.toml`；其余既有11条警告包含依赖更新、同步录制快照写入等，未为消除提示而更改核心业务或升级高德。

最终 ARM 构建、单元测试与 Lint 通过：0错误、11警告。调试 APK 保存于忽略目录 `.artifacts/refactor-builds/20261009/app-arm-debug.apk`；模拟器仍运行单独安装的 x86_64 UI 验证版，不安装该 ARM APK。

最终完整 UI 回归已到达 `10-wake-map`，限定日志未见 AndroidRuntime 崩溃。SwiftShader 模拟器本轮 gfxinfo：273帧、30个卡顿帧（10.99%），帧耗时P50为22ms、P90为40ms。统计包含启动与页面切换，只代表当前软件渲染的 UI 流程，不代表高德原生地图性能，也不能宣称60 FPS。原始数据保存在 `gfxinfo.txt`，汇总在 `validation-summary.json`。

## 当前验收边界

模拟器回归目录：`artifacts/refactor-validation/20261009/`；独立页面截图：`ui-fixtures/ui-regression/`。已确认当前可构建、安装、启动，地图 UI 入口与搜索／详情／路线／导航控件的代码和布局可验证，圆屏按钮的边界缺陷已修复。

现有高德合包只有 ARM 原生库。Pixel Watch 2 已通过无线 ADB 连接，ARM32 APK 覆盖安装成功，真实高德瓦片和主页控件已验证。定位实际出现错误码4、8，旧位置仍按过期处理；真实 POI 搜索、路线计算及连续导航尚未完成验收。真实交通方式扩展、弧形导航标题、语音播放和完整前后台恢复仍待后续实施或验证。真机截图包含位置，仅保存在忽略目录 `.artifacts/pixel-watch-validation/20261009/`。

## 真机更多菜单性能优化

用户报告更多菜单卡顿后，增加 `scripts/Measure-WearMenu.ps1`，在384×384、320dpi的同一 Pixel Watch 2 上重复5次开关，采集应用 gfxinfo。基线统计取 `menu-before-gfxinfo.txt` 的第二段（reset之后）：167帧、26个超时帧（15.57%），P90为57ms。不能使用该文件第一段历史累计数据作为本次基线。

第一轮暂停／恢复地图生命周期，得到205帧、21个超时帧（10.24%），但P90升至77ms、P95升至300ms，没有据此宣称流畅度改善。第二轮改为高德公开 `setDisableRender` 开关，菜单短暂覆盖不切换地图生命周期；菜单列表保留组合与滚动状态，隐藏时不放置、不接收手势或表冠，动画只更新图层透明度与位移。菜单项直接打开目的页，避免先关菜单再导航造成地图闪现。主要改动为 `HomeScreen.kt`、`WearMapApp.kt`、`JourneyMapHost.kt`、`RealWearMap.kt`、`WearComponents.kt`。

第二轮同一真机5次开关采样：247帧、12个超时帧（4.86%），P90为40ms、P95为57ms、P99为101ms。原始数据 `menu-retained-gfxinfo.txt`、截图 `menu-retained.png` 均保存在上述忽略目录。与基线相比本次采样改善，但动画帧数、后台负载和单次样本均有限，不能推断稳定60 FPS。ARM32 `testDebugUnitTest lintDebug assembleDebug` 通过，30项单元测试无失败，Lint无错误。

真机已验证菜单滚动进入设置、系统返回恢复真实地图，分别保存 `settings-after-menu.png/xml` 与 `menu-back.png/xml`。最终日志采集时无线 ADB 变为 offline，已中止等待；不能声称本轮最终崩溃日志完整。已验证 APK 保存在 `.artifacts/refactor-builds/20261009/app-arm-debug.apk`。

## 手表充电期间的功能与性能完善

- `RealNavigationEngine.kt`：修复 `restore` 接口忽略进度的问题；新路线启动清除旧转向和偏航提示；暂停时取消重规划，取消后迟到的结果不能重新启动导航；停止后调用继续不会产生空导航。应用冷启动仍沿用“等待新定位后重新规划目的地”的恢复策略，未将不持久化的旧路线冒充已恢复。
- `GeoMath.kt`：路线和各指令段缓存线段长度与后缀距离，定位更新复用投影结构，减少重复球面距离计算和临时列表。`RealWearMap.kt`：仅在交互状态改变时提交手势开关，避免定位与倒计时更新重复调用 SDK。此次未测量真机速度提升。
- `JourneyViewModel.kt`：最近目的地与搜索使用同一请求序号，避免较旧加载覆盖新搜索；被取消的路线任务不再关闭新任务的规划反馈。
- `JourneyModels.kt`、`AmapLocationProvider.kt`、`HomeScreen.kt`：保留定位错误码并提供点按重试，重启定位服务而不更新旧位置时间；错误4、8的真实网络或设备原因仍需真机排查。
- `JourneyNavigationMapScreen.kt`：补充明确暂停标题和选项入口提示。这是项目自身的异常／暂停反馈完善，不声称其与未观察到的 Google Maps 暂停页面一致。

新增5项导航与投影单元回归；圆屏模拟器独立 UI 回归扩展为5项，实际通过，采集8张显式标注测试数据的截图。暂停、重规划、定位错误重试回调和更多菜单滚动位置恢复已验证。证据位于 `.artifacts/refactor-validation/20261009/charging-ui/`，不代表高德真实搜索、定位或沿路导航成功。

最终 ARM32 `testDebugUnitTest lintDebug assembleDebug` 成功：35项单元测试、0失败，Lint 0错误／11条既有警告，`git diff --check` 通过。新包保存为 `.artifacts/refactor-builds/20261009/app-arm-charging-debug.apk`；手表关机充电期间未安装此包，前一轮真机验证的菜单优化包仍单独保留。

## 2026-10-10 定位协议配置与连接复查

SDK 公共常量确认错误4为 `ERROR_CODE_FAILURE_CONNECTION`，错误8为 `ERROR_CODE_UNKNOWN`。应用清单禁止明文网络，定位客户端此前未显式指定协议，因此在初始化前补充 `AMapLocationClientOption.setLocationProtocol(HTTPS)`，保持搜索与定位都使用 HTTPS；此配置差异不能单独证明此前错误的根因。35项单元测试、Lint 和 ARM32 构建通过，新包保存为 `.artifacts/refactor-builds/20261010/app-arm-https-debug.apk`。

真机曾广播两个不同无线端口，但连接被拒绝／超时。用户说明 Wi-Fi 曾断开；复查时主机仍在原网段，ADB 仅有模拟器在线，未再发现手表调试服务。新包尚未安装，定位和真实业务回归尚未执行，不将发现广播视为连接成功。

随后使用用户提供的临时配对信息完成重新配对，Pixel Watch 2 连接成功，`app-arm-https-debug.apk` 已通过 `install -r` 覆盖安装成功，保留应用数据。只读检查确认系统定位开启且精确／粗略定位权限均已授权。界面采集得到的是0%充电表盘（`01-home.png/xml`），不是应用页面；再次启动等待返回 timeout，随后 ADB 变为 offline。未取得有效应用截图，限定日志没有足够信息确认新定位结果，不将空日志视为无崩溃证明。此次尚未验证定位、搜索、路线和导航，须待电量及无线连接稳定后继续。临时配对码未写入项目文件。

## 2026-10-10 轨迹记录功能与界面完善

记录和历史地图新增共享场景，复用已有高德地图宿主；记录面板和历史详情不再创建缩略地图，改为清晰的指标与全屏地图入口。轨迹线按分段复用 Polyline，新增点更新坐标，不再全部删除并重建。保留暂停和定位丢失后的断点，禁止跨段累计距离；标记点随历史轨迹存储，旧记录缺少标记字段仍兼容。

记录页统一浅青／深蓝灰配色、状态与距离／时长层级，表冠累计阈值减少数据面板误切换；全屏地图左右标记／定位、底部数据／暂停按钮与首页使用同类布局。圆屏断言验证记录页操作区域，小按钮改为单行文字；保存页有明确禁用状态和反馈。没有实际观察到 Google Maps 的轨迹记录页面，此处是沿用已观察地图布局原则的项目自有功能设计，不宣称逐像素复刻。

保存入口增加进行中状态，阻止重复写入及保存期间继续／放弃操作；记录快照写入串行化。暂停、继续、添加标记和准备结束后立即持久化；结束或放弃轨迹不会清除仍在进行的导航恢复摘要。标记仅接受新鲜且精度不超过40米的位置，失败时不再误报已添加。活动说明删除了尚未实现的更高频采样和骑行提前转弯提醒承诺。

新增3项采样器单元回归：低精度标记拒绝、暂停前后亚秒计时、空闲结束保护。模拟器回归扩展为8项并通过，其中包含真实内存 Room 数据库的轨迹断点及标记存取测试；截图显式标注 UI 测试数据，不代表真实移动采样。截图与结果在 `.artifacts/refactor-validation/20261010/recording-ui/`。手表仍关机充电，本轮没有真机帧率、长轨迹采样或后台耗电结论。

最终 ARM32 构建、38项单元测试与 Lint 通过，`git diff --check` 通过；本轮安装包位于 `.artifacts/refactor-builds/20261010/app-arm-recording-debug.apk`，尚未安装至真机。
