# WearMap 测试清单

测试日期：2026-07-30  
设备：Google Pixel Watch 2（`aurora`，384×384，`armeabi-v7a`）  
安装方式：ADB Wi-Fi 快速增量部署

## 自动化与静态检查

- [x] Kotlin 编译通过。
- [x] `assembleDebug` 通过。
- [x] Pixel Watch 2 单 ABI `assembleDebug` 通过。
- [x] 14 个单元测试通过。
- [x] 导航路线、步骤推进、偏航、重算和到达恢复测试。
- [x] 轨迹开始、暂停、继续、增长、结束、放弃和快照恢复测试。
- [x] 地图自由查看、缩放边界、方向切换和回到导航测试。
- [x] JourneySession 导航与记录组合状态测试。
- [x] Android Lint 0 error。
- [x] Compose Pixel Watch 2 圆屏 Preview 可编译。

## 真机主流程

- [x] APK 更新安装成功。
- [x] 冷启动无崩溃。
- [x] 首页圆屏布局正常。
- [x] 定位权限允许后权限卡片消失。
- [x] 首页表冠滚动可到达所有入口。
- [x] 目的地选择页正常。
- [x] 广州东站路线预览正常。
- [x] 路线预览地图不再触发错误页面操作。
- [x] 开始导航并同步记录轨迹。
- [x] 导航指令、道路名、距离和记录状态正常。
- [x] 导航地图保留下一步指令浮层。
- [x] 地图表冠缩放进入自由查看状态。
- [x] “回到路线”恢复跟随状态。
- [x] 左边缘右滑返回导航指令页。
- [x] 位置类型前台服务在活动任务中运行。
- [x] 冷启动直接恢复活动页面，不停留在首页。
- [x] 旧快照到达步骤兼容处理正常。
- [x] 到达页面提供保存并结束/继续记录。
- [x] 到达后继续记录正常。
- [x] 轨迹暂停和结束正常。
- [x] 保存确认页正常。
- [x] 保存后 Room 历史轨迹可查看。
- [x] 轨迹详情地图和统计数据正常。
- [x] 保存结束后前台服务停止。
- [x] 最终 Logcat 无 `AndroidRuntime` 崩溃。

## 基础系统能力

- [x] AOD 生命周期代码已接入，真机 Ambient UI 层级可见。
- [x] Ongoing Activity 通知和前台服务已创建。
- [x] Tile Service 清单、资源和圆/方预览通过 Lint。
- [x] 导航/记录震动调用不会崩溃。
- [x] GPS Good/Moderate/Weak/Lost 模拟状态可切换。
- [x] 危险的放弃轨迹和删除历史均需要二次确认。

## 尚待真实能力接入后测试

- [ ] 定位权限拒绝和“仅大致位置”完整人工弹窗流程。
- [ ] 真实 GPS 搜星、弱信号和丢失区间记录。
- [ ] 真实 POI 搜索和同名候选地点。
- [ ] 真实路线规划、偏航实走和重新规划失败。
- [ ] 真实逐向 TTS 语音播报。
- [ ] 基于速度、定位精度和转弯时间的震动提前量。
- [ ] Tile 动态数据和点击动作。
- [ ] Ongoing Activity 动态步骤/距离刷新。
- [ ] 45 mm 圆屏布局。
- [ ] 30 分钟以上功耗、发热和后台存活测试。
- [ ] 英制距离换算。

## 日志检查

```powershell
$appProcessId = adb shell pidof -s com.stillecho.wearmap
adb logcat --pid=$appProcessId
```

重点搜索：

```text
AndroidRuntime
SecurityException
ForegroundServiceStartNotAllowedException
SQLiteException
UnsatisfiedLinkError
NoClassDefFoundError
```
